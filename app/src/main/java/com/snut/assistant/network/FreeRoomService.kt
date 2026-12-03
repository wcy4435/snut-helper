package com.snut.assistant.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.util.concurrent.TimeUnit

data class FreeRoomItem(
    val name: String,
    val building: String,
    val campus: String,
    val type: String,
    val seats: String
)

data class BuildingOption(
    val id: String,
    val label: String,
    val campusId: String // "" = all, "1" = 南区, "2" = 北区
)

data class FreeRoomQueryResult(
    val rooms: List<FreeRoomItem> = emptyList(),
    val error: String? = null
)

object FreeRoomService {
    private const val INDEX_URL = "http://jwgl.snut.edu.cn/eams/publicFree!index.action"
    private const val SEARCH_URL = "http://jwgl.snut.edu.cn/eams/publicFree!search.action"

    val campusOptions = listOf(
        "" to "全部校区",
        "2" to "北区",
        "1" to "南区"
    )

    val buildingOptions = listOf(
        BuildingOption("", "全部教学楼", ""),
        // 北区常用教学楼
        BuildingOption("15", "801楼", "2"),
        BuildingOption("16", "802楼", "2"),
        BuildingOption("36", "803楼", "2"),
        BuildingOption("43", "博艺楼", "2"),
        BuildingOption("38", "1号实验楼", "2"),
        BuildingOption("44", "2号实验楼", "2"),
        BuildingOption("45", "3号实验楼", "2"),
        // 南区常用教学楼
        BuildingOption("2", "1号楼", "1"),
        BuildingOption("3", "2号楼", "1"),
        BuildingOption("4", "3号楼", "1"),
        BuildingOption("5", "4号楼", "1"),
        BuildingOption("6", "5号楼", "1"),
        BuildingOption("7", "6号楼", "1"),
        BuildingOption("42", "9号楼", "1"),
        BuildingOption("11", "101楼", "1"),
        BuildingOption("14", "102楼", "1"),
        BuildingOption("25", "201楼", "1"),
        BuildingOption("12", "301南楼", "1"),
        BuildingOption("13", "301北楼", "1"),
        BuildingOption("26", "501楼", "1"),
        BuildingOption("27", "502楼", "1"),
        BuildingOption("9", "图书馆(南)", "1")
    )

    suspend fun queryFreeRooms(
        dateYmd: String,
        startSection: Int,
        endSection: Int,
        campusId: String = "",
        buildingId: String = "",
        keyword: String = ""
    ): FreeRoomQueryResult = withContext(Dispatchers.IO) {
        try {
            val cookieStore = mutableMapOf<String, MutableList<Cookie>>()
            val client = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .cookieJar(object : CookieJar {
                    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                        val list = cookieStore.getOrPut(url.host) { mutableListOf() }
                        for (c in cookies) {
                            list.removeAll { it.name == c.name }
                            list.add(c)
                        }
                    }

                    override fun loadForRequest(url: HttpUrl): List<Cookie> {
                        return cookieStore[url.host].orEmpty()
                    }
                })
                .build()

            // 1. Warm up session cookie on publicFree!index.action (public, no login needed)
            val initReq = Request.Builder()
                .url(INDEX_URL)
                .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                .get()
                .build()
            client.newCall(initReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext FreeRoomQueryResult(error = "教务空教室页面暂时无法访问（HTTP ${resp.code}）")
                }
                resp.body?.string()
            }

            // 2. Query publicFree!search.action
            val form = FormBody.Builder()
                .add("classroom.type.id", "")
                .add("classroom.campus.id", campusId)
                .add("classroom.building.id", buildingId)
                .add("seats", "")
                .add("classroom.name", keyword.trim())
                .add("cycleTime.cycleCount", "1")
                .add("cycleTime.cycleType", "1")
                .add("cycleTime.dateBegin", dateYmd)
                .add("cycleTime.dateEnd", dateYmd)
                .add("roomApplyTimeType", "0")
                .add("timeBegin", startSection.coerceIn(1, 12).toString())
                .add("timeEnd", endSection.coerceIn(startSection, 12).toString())
                .add("pageNo", "1")
                .add("pageSize", "120")
                .build()

            val searchReq = Request.Builder()
                .url(SEARCH_URL)
                .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                .header("Referer", INDEX_URL)
                .post(form)
                .build()

            client.newCall(searchReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext FreeRoomQueryResult(error = "查询失败（HTTP ${resp.code}）")
                }
                val html = resp.body?.string().orEmpty()
                if (html.contains("请不要过快点击")) {
                    return@withContext FreeRoomQueryResult(error = "教务系统提示点击过快，请等待 2 秒后重试")
                }
                val doc = Jsoup.parse(html)
                val rooms = mutableListOf<FreeRoomItem>()
                for (tr in doc.select("tbody tr, table tr")) {
                    val tds = tr.select("td")
                    if (tds.size < 6) continue
                    val idxText = tds[0].text().trim()
                    if (idxText.toIntOrNull() == null) continue
                    val name = tds[1].text().trim()
                    if (name.isBlank()) continue
                    rooms += FreeRoomItem(
                        name = name,
                        building = tds[2].text().trim(),
                        campus = tds[3].text().trim(),
                        type = tds[4].text().trim(),
                        seats = tds[5].text().trim()
                    )
                }
                FreeRoomQueryResult(rooms = rooms)
            }
        } catch (e: Exception) {
            FreeRoomQueryResult(error = "网络请求失败：${e.message ?: "请检查校园网或稍后重试"}")
        }
    }
}
