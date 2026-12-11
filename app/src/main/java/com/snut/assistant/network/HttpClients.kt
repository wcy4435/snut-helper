package com.snut.assistant.network

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class MemoryCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val key = url.host.lowercase()
        val list = store.getOrPut(key) { mutableListOf() }
        synchronized(list) {
            for (c in cookies) {
                list.removeAll { it.name == c.name && it.domain == c.domain && it.path == c.path }
                if (c.expiresAt > System.currentTimeMillis()) {
                    list.add(c)
                }
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val result = mutableListOf<Cookie>()
        for ((_, list) in store) {
            synchronized(list) {
                list.removeAll { it.expiresAt <= now }
                for (c in list) {
                    if (c.matches(url)) {
                        result.add(c)
                    }
                }
            }
        }
        return result
    }

    fun seedFromHeader(host: String, cookieHeader: String, path: String = "/") {
        if (cookieHeader.isBlank()) return
        val key = host.lowercase()
        val list = store.getOrPut(key) { mutableListOf() }
        val farFuture = System.currentTimeMillis() + 7L * 24L * 3600_000L
        synchronized(list) {
            cookieHeader.split(';').forEach { raw ->
                val part = raw.trim()
                val eq = part.indexOf('=')
                if (eq > 0) {
                    val name = part.substring(0, eq).trim()
                    val value = part.substring(eq + 1).trim()
                    if (name.isNotBlank()) {
                        val c = Cookie.Builder()
                            .name(name)
                            .value(value)
                            .domain(key)
                            .path(path)
                            .expiresAt(farFuture)
                            .build()
                        list.removeAll { it.name == c.name && it.domain == c.domain && it.path == c.path }
                        list.add(c)
                    }
                }
            }
        }
    }

    fun cookieHeaderForDomain(domainSuffix: String): String {
        val suffix = domainSuffix.lowercase()
        val now = System.currentTimeMillis()
        val merged = linkedMapOf<String, String>()
        for ((host, list) in store) {
            synchronized(list) {
                for (c in list) {
                    if (c.expiresAt > now && (host.endsWith(suffix) || c.domain.lowercase().endsWith(suffix))) {
                        merged[c.name] = c.value
                    }
                }
            }
        }
        return merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }
}

object HttpClients {
    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    val shared: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun newSessionClient(cookieJar: MemoryCookieJar): OkHttpClient {
        return shared.newBuilder()
            .cookieJar(cookieJar)
            .build()
    }
}
