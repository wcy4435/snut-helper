package com.snut.assistant.ui

import android.annotation.SuppressLint
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.snut.assistant.network.HttpClients

enum class LoginTarget(val title: String, val startUrl: String, val hint: String) {
    SNUT(
        title = "登录陕理工教务",
        startUrl = "http://jwgl.snut.edu.cn/eams/ssoLogin.action",
        hint = "通过统一身份认证登录成功后，进入「我的课表」再点右上角「保存」"
    ),
    CHAOXING(
        title = "登录超星学习通",
        startUrl = "https://passport2.chaoxing.com/login?fid=&newversion=true&refer=https%3A%2F%2Fi.chaoxing.com",
        hint = "支持手机号+密码或验证码登录，进入学习通首页后点「保存」"
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebLoginScreen(
    target: LoginTarget,
    onBack: () -> Unit,
    onCaptured: (cookies: String, currentUrl: String, pageHtml: String) -> Unit
) {
    var currentUrl by remember { mutableStateOf(target.startUrl) }
    var isLoading by remember { mutableStateOf(true) }
    var showHint by remember { mutableStateOf(false) }
    var serverErrorHint by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.White,
                    titleContentColor = Color(0xFF0F172A)
                ),
                title = {
                    Column {
                        Text(
                            text = target.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentUrl,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF64748B),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { showHint = !showHint }) {
                        Icon(Icons.Default.Info, contentDescription = "登录说明")
                    }
                    TextButton(
                        onClick = {
                            serverErrorHint = null
                            isLoading = true
                            webViewRef?.reload()
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("刷新", fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            val cm = CookieManager.getInstance()
                            cm.flush()
                            val rawCookies = if (target == LoginTarget.CHAOXING) {
                                collectChaoxingCookies(cm, currentUrl)
                            } else {
                                cm.getCookie(currentUrl).orEmpty()
                            }
                            val wv = webViewRef
                            if (target == LoginTarget.SNUT && wv != null) {
                                wv.evaluateJavascript("document.documentElement.outerHTML") { rawJson ->
                                    val unescaped = org.json.JSONTokener(rawJson ?: "\"\"").nextValue()?.toString().orEmpty()
                                    onCaptured(rawCookies, currentUrl, unescaped)
                                }
                            } else {
                                onCaptured(rawCookies, currentUrl, "")
                            }
                        },
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text("保存", style = MaterialTheme.typography.labelLarge)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF8FAFC))
                .padding(padding)
        ) {
            if (showHint) {
                Surface(
                    color = Color(0xFFEFF6FF),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = target.hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF1E40AF),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            if (!serverErrorHint.isNullOrBlank()) {
                Surface(
                    color = Color(0xFFFEF2F2),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = Color(0xFFDC2626)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = serverErrorHint!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF991B1B)
                        )
                    }
                }
            }

            if (target == LoginTarget.SNUT) {
                Surface(color = Color.White, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp)) {
                        androidx.compose.material3.TextButton(onClick = { webViewRef?.loadUrl("http://jwgl.snut.edu.cn/eams/courseTableForStd.action") }) {
                            Text("课表页")
                        }
                        androidx.compose.material3.TextButton(onClick = { webViewRef?.loadUrl("http://jwgl.snut.edu.cn/eams/stdExamTable.action") }) {
                            Text("考试页")
                        }
                        androidx.compose.material3.TextButton(onClick = { webViewRef?.loadUrl("http://jwgl.snut.edu.cn/eams/teach/grade/course/person!historyCourseGrade.action?projectType=MAJOR") }) {
                            Text("成绩页")
                        }
                        androidx.compose.material3.TextButton(onClick = {
                            CookieManager.getInstance().removeAllCookies(null)
                            CookieManager.getInstance().flush()
                            webViewRef?.loadUrl("http://jwgl.snut.edu.cn/eams/ssoLogin.action")
                        }) {
                            Text("重登", color = Color(0xFFDC2626))
                        }
                    }
                }
            }

            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    @SuppressLint("SetJavaScriptEnabled")
                    WebView(context).apply {
                        webViewRef = this
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.setSupportZoom(true)
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        // SNUT EAMS requires Desktop PC UA & fresh CSS/images (avoid stale 500 cache)
                        settings.loadsImagesAutomatically = true
                        if (target == LoginTarget.SNUT) {
                            clearCache(true)
                            settings.cacheMode = WebSettings.LOAD_NO_CACHE
                            setInitialScale(0)
                            settings.userAgentString = HttpClients.DESKTOP_USER_AGENT
                        } else {
                            settings.userAgentString = HttpClients.USER_AGENT
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val u = request?.url?.toString().orEmpty()
                                if (target == LoginTarget.SNUT &&
                                    u.startsWith("http://jwgl.snut.edu.cn/eams/static/")
                                ) {
                                    return runCatching {
                                        val req = Request.Builder()
                                            .url(u)
                                            .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                                            .header("Referer", "http://jwgl.snut.edu.cn/eams/loginExt.action")
                                            .get()
                                            .build()
                                        HttpClients.shared.newCall(req).execute().use { resp ->
                                            if (!resp.isSuccessful) {
                                                Log.w("SnutWebView", "Static HTTP ${resp.code}: $u")
                                                null
                                            } else {
                                                val bytes = resp.body?.bytes() ?: ByteArray(0)
                                                val mime = when {
                                                    u.endsWith(".css", true) -> "text/css"
                                                    u.endsWith(".js", true) -> "application/javascript"
                                                    u.endsWith(".png", true) -> "image/png"
                                                    u.endsWith(".jpg", true) || u.endsWith(".jpeg", true) -> "image/jpeg"
                                                    u.endsWith(".gif", true) -> "image/gif"
                                                    u.endsWith(".woff2", true) -> "font/woff2"
                                                    u.endsWith(".woff", true) -> "font/woff"
                                                    u.endsWith(".ttf", true) -> "font/ttf"
                                                    else -> resp.header("Content-Type")?.substringBefore(";") ?: "application/octet-stream"
                                                }
                                                WebResourceResponse(mime, "UTF-8", ByteArrayInputStream(bytes))
                                            }
                                        }
                                    }.onFailure {
                                        Log.w("SnutWebView", "Static fetch err $u: ${it.message}")
                                    }.getOrNull()
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                Log.w("SnutWebView", "Err ${error?.errorCode} ${error?.description} url=${request?.url}")
                                super.onReceivedError(view, request, error)
                            }

                            override fun onReceivedHttpError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                errorResponse: WebResourceResponse?
                            ) {
                                Log.w("SnutWebView", "HTTP ${errorResponse?.statusCode} url=${request?.url}")
                                super.onReceivedHttpError(view, request, errorResponse)
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val u = request?.url?.toString().orEmpty()
                                // Block custom app scheme redirects (e.g. chaoxing://)
                                return !(u.startsWith("http://") || u.startsWith("https://"))
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isLoading = false
                                if (!url.isNullOrBlank()) currentUrl = url
                                view?.evaluateJavascript(
                                    "(function(){return document.body ? document.body.innerText.slice(0, 600) : '';})();"
                                ) { snippet ->
                                    val text = snippet.orEmpty()
                                    serverErrorHint = when {
                                        text.contains("ORA-00257") ->
                                            "学校教务服务器数据库异常（ORA-00257 归档日志已满），当前教务系统本身无法响应，请等待学校信息中心恢复后点右上角刷新重试。"
                                        text.contains("Error happened") || text.contains("出错了") ->
                                            "教务系统页面返回服务器错误，可尝试刷新或先进入统一身份认证页。"
                                        else -> null
                                    }
                                }
                            }
                        }
                        loadUrl(target.startUrl)
                    }
                }
            )
        }
    }
}

private fun collectChaoxingCookies(cm: CookieManager, currentUrl: String): String {
    val urls = listOf(
        currentUrl,
        "https://chaoxing.com",
        "https://passport2.chaoxing.com",
        "https://i.chaoxing.com",
        "https://mooc1.chaoxing.com",
        "https://mooc2-ans.chaoxing.com"
    )
    val merged = LinkedHashMap<String, String>()
    for (u in urls) {
        val raw = cm.getCookie(u).orEmpty()
        for (part in raw.split(";")) {
            val trimmed = part.trim()
            val eq = trimmed.indexOf('=')
            if (eq > 0) {
                val k = trimmed.substring(0, eq).trim()
                val v = trimmed.substring(eq + 1).trim()
                if (v.isNotEmpty()) {
                    merged[k] = v
                }
            }
        }
    }
    return merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
}
