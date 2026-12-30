package com.snut.assistant.network

import android.util.Base64
import com.snut.assistant.BuildConfig
import android.webkit.CookieManager
import com.snut.assistant.data.SessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import java.net.Inet4Address
import java.net.InetAddress
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.jsoup.Jsoup
import java.net.URLEncoder
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * SNUT Unified Identity Authentication (金智 CAS / authserver.snut.edu.cn) native client.
 * - Step 1: prepareLogin() fetches execution/pwdEncryptSalt/lt + graphic captcha image for user input.
 * - Step 2: submitLogin() encrypts password with encrypt.js AES-CBC-PKCS7, submits form + user captcha,
 *           follows CAS 302s (upgrading http://authserver.snut.edu.cn -> https://), and captures BOTH
 *           CAS cookies (CASTGC) and EAMS cookies (JSESSIONID/GSESSIONID).
 * - Silent SSO: silentSsoToEams() reuses saved CASTGC to renew expired EAMS sessions without captcha.
 * - Bidirectional WebView sync: syncCookiesToWebView() / captureCookiesFromWebView() shares CASTGC
 *   seamlessly with in-app 一网通办 / 图书馆 / 改密码 portals.
 */
object SnutCasAuthService {

    private const val AUTH_BASE = "https://authserver.snut.edu.cn/authserver"
    private const val AUTH_HOST = "authserver.snut.edu.cn"
    private const val EAMS_HOST = "jwgl.snut.edu.cn"
    private const val EAMS_SSO_SERVICE = "http://jwgl.snut.edu.cn/eams/ssoLogin.action"
    private const val AES_CHARS = "ABCDEFGHJKMNPQRSTWXYZabcdefhijkmnprstwxyz2345678"
    private const val DYNAMIC_DEFAULT_SALT = "rjBFAaHsNkKAhpoi"
    private val secureRandom = SecureRandom()

    sealed interface SmsCodeResult {
        data class Sent(val message: String, val cooldownSec: Int = 120) : SmsCodeResult
        data class Error(val message: String, val needRefreshCaptcha: Boolean = false) : SmsCodeResult
    }

    data class CasPreparedSession(
        val jar: MemoryCookieJar,
        val client: OkHttpClient,
        val execution: String,
        val pwdEncryptSalt: String,
        val lt: String,
        val cllt: String,
        val dllt: String,
        val captchaBytes: ByteArray?
    )

    sealed interface CasLoginResult {
        data object Success : CasLoginResult
        data class Error(val message: String) : CasLoginResult
    }

    // OkHttp 4 tries resolved addresses sequentially. Keep the system resolver
    // and both address families, but avoid a stalled IPv6 route on campus CAS.
    internal fun orderAddresses(host: String, addresses: List<InetAddress>): List<InetAddress> =
        if (host.equals(AUTH_HOST, ignoreCase = true)) addresses.sortedBy { it !is Inet4Address }
        else addresses

    private val casDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> =
            orderAddresses(hostname, Dns.SYSTEM.lookup(hostname))
    }

    // Share sockets and TLS sessions, never credentials or cookies.
    private val casTransport by lazy {
        val builder = OkHttpClient.Builder()
            .dns(casDns)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)

        // Campus authserver sometimes presents an incomplete intermediate cert chain on older Android devices
        runCatching {
            val trustAll = object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            }
            val sc = SSLContext.getInstance("TLS")
            sc.init(null, arrayOf<TrustManager>(trustAll), SecureRandom())
            builder.sslSocketFactory(sc.socketFactory, trustAll)
            builder.hostnameVerifier { host, _ ->
                host.endsWith("snut.edu.cn") || host.endsWith("libsp.com")
            }
        }
        builder.build()
    }

    private fun buildCasClient(jar: MemoryCookieJar): OkHttpClient =
        casTransport.newBuilder().cookieJar(jar).build()

    /**
     * Executes an HTTP request while manually following 301/302/303/307/308 redirects,
     * upgrading `http://authserver.snut.edu.cn` (unreachable port 80) to `https://` on every hop.
     */
    private fun executeFollowingCasRedirects(
        client: OkHttpClient,
        initialRequest: Request,
        maxHops: Int = 10
    ): Pair<String, String> {
        var currentReq = initialRequest
        repeat(maxHops) {
            client.newCall(currentReq).execute().use { resp ->
                val code = resp.code
                val location = resp.header("Location")
                if (code in listOf(301, 302, 303, 307, 308) && !location.isNullOrBlank()) {
                    var resolved = currentReq.url.resolve(location)?.toString() ?: location
                    if (resolved.startsWith("http://authserver.snut.edu.cn")) {
                        resolved = "https://" + resolved.removePrefix("http://")
                    }
                    val nextUrl = resolved.toHttpUrlOrNull()
                        ?: return currentReq.url.toString() to resp.body?.string().orEmpty()
                    currentReq = Request.Builder()
                        .url(nextUrl)
                        .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                        .header("Accept-Language", "zh-CN,zh;q=0.9")
                        .get()
                        .build()
                } else {
                    return resp.request.url.toString() to resp.body?.string().orEmpty()
                }
            }
        }
        return currentReq.url.toString() to ""
    }

    /**
     * When SNUT CAS detects an existing active session on another device/browser,
     * it returns a 4.8KB "单处登录提示" confirmation page instead of redirecting directly.
     * Automatically submits its confirmation form to replace the old session seamlessly.
     */
    private fun autoConfirmSingleLoginIfNeeded(
        client: OkHttpClient,
        currentUrl: String,
        html: String
    ): Pair<String, String> {
        if (!html.contains("单处登录") && !html.contains("已在其他")) {
            return currentUrl to html
        }
        val doc = Jsoup.parse(html, currentUrl)
        val form = doc.selectFirst("form") ?: return currentUrl to html
        val actionRaw = form.attr("action").trim()
        val actionUrl = if (actionRaw.isBlank()) {
            currentUrl
        } else {
            val base = currentUrl.toHttpUrlOrNull()
            var resolved = base?.resolve(actionRaw)?.toString() ?: actionRaw
            if (resolved.startsWith("http://authserver.snut.edu.cn")) {
                resolved = "https://" + resolved.removePrefix("http://")
            }
            resolved
        }

        val fb = FormBody.Builder()
        var hasEventId = false
        for (input in form.select("input[name]")) {
            val name = input.attr("name").trim()
            if (name.isBlank()) continue
            val type = input.attr("type").lowercase()
            if (type == "button" || type == "reset") continue
            val value = input.attr("value")
            if (name == "_eventId") hasEventId = true
            fb.add(name, value)
        }
        if (!hasEventId) {
            val fallbackEvent = when {
                html.contains("continue") -> "continue"
                else -> "submit"
            }
            fb.add("_eventId", fallbackEvent)
        }

        val confirmReq = Request.Builder()
            .url(actionUrl)
            .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
            .header("Origin", "https://$AUTH_HOST")
            .header("Referer", currentUrl)
            .post(fb.build())
            .build()
        return executeFollowingCasRedirects(client, confirmReq)
    }

    private fun randomAesString(length: Int): String {
        val sb = StringBuilder(length)
        repeat(length) {
            sb.append(AES_CHARS[secureRandom.nextInt(AES_CHARS.length)])
        }
        return sb.toString()
    }

    fun encryptCasPassword(password: String, salt: String): String {
        val cleanSalt = salt.trim()
        if (cleanSalt.isBlank()) return password
        val plaintext = randomAesString(64) + password
        val iv = randomAesString(16)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(cleanSalt.toByteArray(Charsets.UTF_8), "AES"),
            IvParameterSpec(iv.toByteArray(Charsets.UTF_8))
        )
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    suspend fun prepareLogin(): Result<CasPreparedSession> = prepareForm().mapCatching { form ->
        form.copy(captchaBytes = refreshCaptcha(form))
    }

    // No image request until the login window is open. The server binds the image
    // to this form's cookie jar, so never race two image requests for one session.
    internal suspend fun prepareForm(): Result<CasPreparedSession> = withContext(Dispatchers.IO) {
        runCatching {
            val jar = MemoryCookieJar()
            val client = buildCasClient(jar)
            val encodedService = URLEncoder.encode(EAMS_SSO_SERVICE, "UTF-8")
            val loginUrl = "$AUTH_BASE/login?service=$encodedService"
            val req = Request.Builder()
                .url(loginUrl)
                .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "zh-CN,zh;q=0.9")
                .get()
                .build()

            val (_, html) = timedLoginStep("form") { executeFollowingCasRedirects(client, req) }
            if (html.contains("过快点击")) {
                error("统一认证提示「请不要过快点击」，请稍等几秒再试")
            }

            val doc = Jsoup.parse(html)
            val execution = doc.selectFirst("input[name=execution]")?.attr("value").orEmpty()
            if (execution.isBlank()) {
                error("未能获取统一身份认证登录参数（请确认网络可访问 authserver.snut.edu.cn）")
            }
            val salt = doc.selectFirst("#pwdEncryptSalt, input#pwdEncryptSalt, input[name=pwdEncryptSalt]")?.attr("value").orEmpty()
                .ifBlank {
                    Regex("""pwdEncryptSalt["']?\s*[:=]\s*["']([^"']+)["']""").find(html)?.groupValues?.getOrNull(1).orEmpty()
                }
            val lt = doc.selectFirst("#lt, input[name=lt]")?.attr("value").orEmpty()
            // IMPORTANT: The CAS login page contains multiple hidden forms (fidoLogin / dynamicLogin / userNameLogin).
            // The first input[name=cllt] is "fidoLogin", which causes CAS to return "认证失败"!
            // Must lock cllt="userNameLogin" and dllt="generalLogin".
            val cllt = "userNameLogin"
            val dllt = "generalLogin"

            CasPreparedSession(
                jar = jar,
                client = client,
                execution = execution,
                pwdEncryptSalt = salt,
                lt = lt,
                cllt = cllt,
                dllt = dllt,
                captchaBytes = null
            )
        }
    }

    suspend fun refreshCaptcha(session: CasPreparedSession): ByteArray? = withContext(Dispatchers.IO) {
        try {
            timedLoginStep("image") { fetchCaptchaBytesInternal(session.client) }
        } catch (_: java.io.IOException) {
            null
        }
    }

    // Debug timings contain no URLs, tickets, account names or image data.
    private inline fun <T> timedLoginStep(step: String, request: () -> T): T {
        val start = System.nanoTime()
        try {
            return request()
        } finally {
            if (BuildConfig.DEBUG) android.util.Log.d("SnutCasTiming", "$step ${(System.nanoTime() - start) / 1_000_000} ms")
        }
    }

    private fun fetchCaptchaBytesInternal(client: OkHttpClient): ByteArray? {
        val url = "$AUTH_BASE/getCaptcha.htl?_t=${System.currentTimeMillis()}"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
            .header("Referer", "$AUTH_BASE/login")
            .header("Cache-Control", "no-cache")
            .get()
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful || resp.header("Content-Type")?.startsWith("text/") == true) return null
            resp.body?.bytes()?.takeIf { it.size > 100 }
        }
    }

    suspend fun submitLogin(
        session: CasPreparedSession,
        username: String,
        password: String,
        captcha: String,
        store: SessionStore
    ): CasLoginResult = withContext(Dispatchers.IO) {
        val cleanUser = username.trim()
        val cleanCaptcha = captcha.trim()
        if (cleanUser.isBlank() || password.isBlank()) {
            return@withContext CasLoginResult.Error("请输入学号和统一身份认证密码")
        }
        try {
            val encodedService = URLEncoder.encode(EAMS_SSO_SERVICE, "UTF-8")
            val loginUrl = "$AUTH_BASE/login?service=$encodedService"
            val encPwd = encryptCasPassword(password, session.pwdEncryptSalt)

            val formBuilder = FormBody.Builder()
                .add("username", cleanUser)
                .add("password", encPwd)
                .add("rememberMe", "true")
                .add("_eventId", "submit")
                .add("cllt", session.cllt)
                .add("dllt", session.dllt)
                .add("lt", session.lt)
                .add("execution", session.execution)
                .add("_encoded", "false")
            if (cleanCaptcha.isNotBlank()) {
                formBuilder.add("captcha", cleanCaptcha)
            }

            val req = Request.Builder()
                .url(loginUrl)
                .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                .header("Origin", "https://$AUTH_HOST")
                .header("Referer", loginUrl)
                .post(formBuilder.build())
                .build()

            val (rawUrl, rawHtml) = executeFollowingCasRedirects(session.client, req)
            val (finalUrl, html) = autoConfirmSingleLoginIfNeeded(session.client, rawUrl, rawHtml)
            val casCookies = session.jar.cookieHeaderForDomain(AUTH_HOST)
            val eamsCookies = session.jar.cookieHeaderForDomain(EAMS_HOST)

            val reachedEams = finalUrl.contains(EAMS_HOST, ignoreCase = true) &&
                !finalUrl.contains("login", ignoreCase = true) &&
                !html.contains("pwdEncryptSalt")

            if (reachedEams || (casCookies.contains("CASTGC") && eamsCookies.isNotBlank())) {
                store.snutUsername = cleanUser
                store.casPassword = password
                store.snutDirectMode = false
                if (casCookies.isNotBlank()) {
                    store.casCookies = casCookies
                }
                if (eamsCookies.isNotBlank()) {
                    store.snutCookies = eamsCookies
                }
                store.snutSessionExpired = false
                syncCookiesToWebView(store)
                return@withContext CasLoginResult.Success
            }

            // Extract specific CAS error message across ALL forms (multiple #showErrorTip exist on page!)
            val doc = Jsoup.parse(html)
            val errText = doc.select("#showErrorTip, .form-error, .auth_error, #msg, span.auth_error, #formErrorTip2")
                .map { it.text().trim() }
                .firstOrNull { it.isNotBlank() }
                .orEmpty()
            val friendly = when {
                errText.isNotBlank() -> errText
                html.contains("验证码") && !html.contains("请输入验证码") -> "图形验证码错误或已过期，请点击验证码刷新后重试"
                html.contains("用户名或密码") || html.contains("账号或密码") -> "学号或统一身份认证密码错误（注意：与教务直连密码可能不同）"
                html.contains("过快点击") -> "请求过快被学校限流，请稍等几秒再试"
                else -> "统一身份认证登录未通过，请确认输入的是「统一身份认证密码」与正确验证码"
            }
            CasLoginResult.Error(friendly)
        } catch (e: Exception) {
            CasLoginResult.Error("统一身份认证连接失败：${e.message ?: "网络异常"}")
        }
    }

    /**
     * Sends SMS dynamic verification code via CAS `/dynamicCode/getDynamicCode.htl`.
     * Requires the user-entered graphic captcha from the same prepared CAS session.
     */
    suspend fun sendSmsDynamicCode(
        session: CasPreparedSession,
        phoneOrStudentId: String,
        captcha: String
    ): SmsCodeResult = withContext(Dispatchers.IO) {
        val cleanAccount = phoneOrStudentId.trim()
        val cleanCaptcha = captcha.trim()
        if (cleanAccount.isBlank()) return@withContext SmsCodeResult.Error("请输入手机号或学号")
        if (cleanCaptcha.isBlank()) return@withContext SmsCodeResult.Error("请先输入右侧图形验证码再获取短信码")
        try {
            val encMobile = encryptCasPassword(cleanAccount, DYNAMIC_DEFAULT_SALT)
            val form = FormBody.Builder()
                .add("mobile", encMobile)
                .add("captcha", cleanCaptcha)
                .build()
            val req = Request.Builder()
                .url("$AUTH_BASE/dynamicCode/getDynamicCode.htl")
                .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Origin", "https://$AUTH_HOST")
                .header("Referer", "$AUTH_BASE/login?type=dynamicLogin")
                .post(form)
                .build()
            session.client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = runCatching { org.json.JSONObject(body) }.getOrNull()
                    ?: return@withContext SmsCodeResult.Error("短信接口返回异常（HTTP ${resp.code}）", needRefreshCaptcha = true)
                val code = json.optString("code")
                val msg = json.optString("message").ifBlank { "获取短信验证码失败" }
                when (code) {
                    "success" -> SmsCodeResult.Sent(msg, 120)
                    "timeExpire" -> {
                        val remain = json.optString("time").toIntOrNull() ?: 60
                        SmsCodeResult.Error(msg, needRefreshCaptcha = true).also {
                            if (remain > 0) Unit
                        }
                    }
                    "captchaError" -> SmsCodeResult.Error(msg, needRefreshCaptcha = true)
                    else -> SmsCodeResult.Error(msg, needRefreshCaptcha = true)
                }
            }
        } catch (e: Exception) {
            SmsCodeResult.Error("发送短信验证码失败：${e.message ?: "网络异常"}")
        }
    }

    /**
     * Submits CAS SMS dynamic login (`cllt=dynamicLogin`) and captures both CASTGC and EAMS cookies.
     */
    suspend fun submitSmsLogin(
        session: CasPreparedSession,
        phoneOrStudentId: String,
        smsCode: String,
        captcha: String,
        store: SessionStore
    ): CasLoginResult = withContext(Dispatchers.IO) {
        val cleanAccount = phoneOrStudentId.trim()
        val cleanSms = smsCode.trim()
        if (cleanAccount.isBlank() || cleanSms.isBlank()) {
            return@withContext CasLoginResult.Error("请输入手机号/学号和收到的短信验证码")
        }
        try {
            val encodedService = URLEncoder.encode(EAMS_SSO_SERVICE, "UTF-8")
            val loginUrl = "$AUTH_BASE/login?type=dynamicLogin&service=$encodedService"
            // NOTE: Graphic captcha was already consumed by /dynamicCode/getDynamicCode.htl;
            // submitting the consumed captcha again causes CAS to reject dynamicLogin!
            val formBuilder = FormBody.Builder()
                .add("username", cleanAccount)
                .add("dynamicCode", cleanSms)
                .add("_eventId", "submit")
                .add("cllt", "dynamicLogin")
                .add("dllt", "generalLogin")
                .add("lt", session.lt)
                .add("execution", session.execution)
            val req = Request.Builder()
                .url(loginUrl)
                .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                .header("Origin", "https://$AUTH_HOST")
                .header("Referer", loginUrl)
                .post(formBuilder.build())
                .build()

            val (rawUrl, rawHtml) = executeFollowingCasRedirects(session.client, req)
            val (finalUrl, html) = autoConfirmSingleLoginIfNeeded(session.client, rawUrl, rawHtml)
            val casCookies = session.jar.cookieHeaderForDomain(AUTH_HOST)
            val eamsCookies = session.jar.cookieHeaderForDomain(EAMS_HOST)
            val reachedEams = finalUrl.contains(EAMS_HOST, ignoreCase = true) &&
                !finalUrl.contains("login", ignoreCase = true) &&
                !html.contains("pwdEncryptSalt")

            if (reachedEams || (casCookies.contains("CASTGC") && eamsCookies.isNotBlank())) {
                store.snutDirectMode = false
                if (casCookies.isNotBlank()) store.casCookies = casCookies
                if (eamsCookies.isNotBlank()) store.snutCookies = eamsCookies
                store.snutSessionExpired = false
                syncCookiesToWebView(store)
                return@withContext CasLoginResult.Success
            }

            val doc = Jsoup.parse(html)
            val errText = doc.select("#showErrorTip, .form-error, .auth_error, #msg, #formErrorTip")
                .map { it.text().trim() }
                .firstOrNull { it.isNotBlank() }
                .orEmpty()
            CasLoginResult.Error(errText.ifBlank { "短信验证码错误或已失效，请重新获取" })
        } catch (e: Exception) {
            CasLoginResult.Error("手机验证码登录失败：${e.message ?: "网络异常"}")
        }
    }

    /**
     * Silently renews EAMS session using saved CAS ticket cookie (CASTGC) without password or captcha.
     * Returns true if EAMS session was successfully refreshed.
     */
    suspend fun silentSsoToEams(store: SessionStore): Boolean = withContext(Dispatchers.IO) {
        // Also pull any fresher CASTGC the user may have obtained inside in-app WebView portals
        captureCookiesFromWebView(store)
        val savedCas = store.casCookies.trim()
        if (savedCas.isBlank()) return@withContext false

        runCatching {
            val jar = MemoryCookieJar()
            jar.seedFromHeader(AUTH_HOST, savedCas, "/authserver")
            jar.seedFromHeader(AUTH_HOST, savedCas, "/")
            val client = buildCasClient(jar)
            val encodedService = URLEncoder.encode(EAMS_SSO_SERVICE, "UTF-8")
            val loginUrl = "$AUTH_BASE/login?service=$encodedService"
            val req = Request.Builder()
                .url(loginUrl)
                .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                .get()
                .build()

            val (finalUrl, html) = executeFollowingCasRedirects(client, req)
            val reachedEams = finalUrl.contains(EAMS_HOST, ignoreCase = true) &&
                !finalUrl.contains("login", ignoreCase = true) &&
                !html.contains("pwdEncryptSalt")

            if (reachedEams) {
                val newCas = jar.cookieHeaderForDomain(AUTH_HOST)
                val newEams = jar.cookieHeaderForDomain(EAMS_HOST)
                if (newCas.isNotBlank()) store.casCookies = newCas
                if (newEams.isNotBlank()) {
                    store.snutCookies = newEams
                    store.snutSessionExpired = false
                    syncCookiesToWebView(store)
                    return@runCatching true
                }
            }
            false
        }.getOrDefault(false)
    }

    /**
     * Injects saved CAS (CASTGC) and EAMS cookies into Android WebView CookieManager so
     * in-app portals (一网通办 / 图书馆 / 改密码) auto-SSO without re-entering credentials.
     */
    fun syncCookiesToWebView(store: SessionStore) {
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            val cas = store.casCookies.trim()
            if (cas.isNotBlank()) {
                cas.split(';').forEach { part ->
                    val kv = part.trim()
                    if (kv.contains('=')) {
                        cm.setCookie("https://$AUTH_HOST", "$kv; Path=/authserver; Secure")
                        cm.setCookie("https://$AUTH_HOST", "$kv; Path=/; Secure")
                    }
                }
            }
            val eams = store.snutCookies.trim()
            if (eams.isNotBlank()) {
                eams.split(';').forEach { part ->
                    val kv = part.trim()
                    if (kv.contains('=')) {
                        cm.setCookie("http://$EAMS_HOST", "$kv; Path=/eams")
                        cm.setCookie("http://$EAMS_HOST", "$kv; Path=/")
                    }
                }
            }
            cm.flush()
        }
    }

    /**
     * Captures fresh CAS (CASTGC) / EAMS cookies from Android WebView CookieManager back into SessionStore.
     * If the user logged into 一网通办 / 图书馆 / 改密码 after CASTGC expired, this immediately restores
     * SSO for EAMS and the other campus portals too!
     */
    fun captureCookiesFromWebView(store: SessionStore): Boolean {
        return runCatching {
            val cm = CookieManager.getInstance()
            val casRoot = cm.getCookie("https://$AUTH_HOST").orEmpty()
            val casAuth = cm.getCookie("https://$AUTH_HOST/authserver/login").orEmpty()
            val mergedCas = mergeCookieStrings(casRoot, casAuth)
            var updated = false
            if (mergedCas.contains("CASTGC") && mergedCas != store.casCookies) {
                store.casCookies = mergedCas
                store.snutSessionExpired = false
                updated = true
            }
            val eams = cm.getCookie("http://$EAMS_HOST/eams/").orEmpty()
            if (eams.contains("JSESSIONID") && eams != store.snutCookies) {
                store.snutCookies = eams
                updated = true
            }
            updated
        }.getOrDefault(false)
    }

    private fun mergeCookieStrings(a: String, b: String): String {
        val map = linkedMapOf<String, String>()
        listOf(a, b).forEach { raw ->
            raw.split(';').forEach { part ->
                val p = part.trim()
                val eq = p.indexOf('=')
                if (eq > 0) {
                    map[p.substring(0, eq).trim()] = p.substring(eq + 1).trim()
                }
            }
        }
        return map.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }
}
