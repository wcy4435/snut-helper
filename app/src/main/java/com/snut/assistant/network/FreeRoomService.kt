package com.snut.assistant.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
    val seats: String,
    val continuousEndSection: Int = 0,
    val continuousBlocks: Int = 1
)

data class BuildingOption(
    val id: String,
    val label: String,
    val campusId: String // "" = all, "1" = 南区, "2" = 北区
)

data class FreeRoomQueryParams(
    val dateBegin: String,
    val dateEnd: String = dateBegin,
    val cycleCount: Int = 1,
    val cycleType: String = "1",       // "1" = 天, "2" = 周
    val timeMode: String = "0",        // "0" = 按小节, "1" = 按使用时间(HH:mm)
    val timeBegin: String = "1",       // 小节号("1".."11") 或 时间("08:00")
    val timeEnd: String = "2",         // 小节号("1".."11") 或 时间("10:00")
    val campusId: String = "",
    val buildingId: String = "",
    val roomTypeId: String = "",
    val minSeats: String = "",
    val keyword: String = ""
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

    val roomTypeOptions = listOf(
        "" to "全部类型",
        "2" to "一般教室",
        "6" to "多媒体教室",
        "61" to "智慧教室",
        "81" to "轻量智慧教室",
        "8" to "计算机房",
        "4" to "实验室",
        "5" to "语音室",
        "3" to "制图室",
        "21" to "视听教室",
        "10" to "网络教室",
        "9" to "琴房",
        "11" to "练功房",
        "12" to "画室",
        "22" to "音乐教室",
        "41" to "舞蹈教室",
        "13" to "体育场地"
    )

    val buildingOptions = listOf(
        BuildingOption("", "全部教学楼", ""),
        // 北区教学楼
        BuildingOption("15", "801楼", "2"),
        BuildingOption("16", "802楼", "2"),
        BuildingOption("36", "803楼", "2"),
        BuildingOption("43", "博艺楼", "2"),
        BuildingOption("38", "1号实验楼", "2"),
        BuildingOption("44", "2号实验楼", "2"),
        BuildingOption("45", "3号实验楼", "2"),
        BuildingOption("61", "体育场(北区)", "2"),
        // 南区教学楼
        BuildingOption("2", "1号楼", "1"),
        BuildingOption("3", "2号楼", "1"),
        BuildingOption("4", "3号楼", "1"),
        BuildingOption("5", "4号楼", "1"),
        BuildingOption("6", "5号楼", "1"),
        BuildingOption("7", "6号楼", "1"),
        BuildingOption("42", "9号楼", "1"),
        BuildingOption("11", "101楼", "1"),
        BuildingOption("14", "102楼", "1"),
        BuildingOption("30", "105楼", "1"),
        BuildingOption("25", "201楼", "1"),
        BuildingOption("39", "202楼", "1"),
        BuildingOption("40", "203楼", "1"),
        BuildingOption("41", "204楼", "1"),
        BuildingOption("12", "301南楼", "1"),
        BuildingOption("13", "301北楼", "1"),
        BuildingOption("26", "501楼", "1"),
        BuildingOption("27", "502楼", "1"),
        BuildingOption("34", "东西阶", "1"),
        BuildingOption("9", "图书馆(南)", "1"),
        BuildingOption("28", "计算中心", "1"),
        BuildingOption("33", "培训楼", "1"),
        BuildingOption("10", "体育场", "1")
    )

    suspend fun queryFreeRooms(
        params: FreeRoomQueryParams,
        probeContinuous: Boolean = true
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

            fun executeSearch(tBegin: String, tEnd: String): Pair<List<FreeRoomItem>?, String?> {
                val form = FormBody.Builder()
                    .add("classroom.type.id", params.roomTypeId)
                    .add("classroom.campus.id", params.campusId)
                    .add("classroom.building.id", params.buildingId)
                    .add("seats", params.minSeats.filter(Char::isDigit))
                    .add("classroom.name", params.keyword.trim())
                    .add("cycleTime.cycleCount", params.cycleCount.coerceIn(1, 30).toString())
                    .add("cycleTime.cycleType", if (params.cycleType == "2") "2" else "1")
                    .add("cycleTime.dateBegin", params.dateBegin.trim())
                    .add("cycleTime.dateEnd", params.dateEnd.trim().ifBlank { params.dateBegin.trim() })
                    .add("roomApplyTimeType", if (params.timeMode == "1") "1" else "0")
                    .add("timeBegin", tBegin)
                    .add("timeEnd", tEnd)
                    .add("pageNo", "1")
                    .add("pageSize", "150")
                    .build()

                val searchReq = Request.Builder()
                    .url(SEARCH_URL)
                    .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                    .header("Referer", INDEX_URL)
                    .post(form)
                    .build()

                client.newCall(searchReq).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return null to "查询失败（HTTP ${resp.code}）"
                    }
                    val html = resp.body?.string().orEmpty()
                    if (html.contains("请不要过快点击")) {
                        return null to "RATE_LIMIT"
                    }
                    val doc = Jsoup.parse(html)
                    val parsed = mutableListOf<FreeRoomItem>()
                    for (tr in doc.select("tbody tr, table tr")) {
                        val tds = tr.select("td")
                        if (tds.size < 6) continue
                        val idxText = tds[0].text().trim()
                        if (idxText.toIntOrNull() == null) continue
                        val name = tds[1].text().trim()
                        if (name.isBlank()) continue
                        parsed += FreeRoomItem(
                            name = name,
                            building = tds[2].text().trim(),
                            campus = tds[3].text().trim(),
                            type = tds[4].text().trim(),
                            seats = tds[5].text().trim()
                        )
                    }
                    return parsed to null
                }
            }

            val baseStart = params.timeBegin.trim()
            val baseEnd = params.timeEnd.trim()
            val (baseRooms, baseErr) = executeSearch(baseStart, baseEnd)
            if (baseRooms == null) {
                val msg = if (baseErr == "RATE_LIMIT") "教务系统提示点击过快，请等待 2 秒后重试" else baseErr
                return@withContext FreeRoomQueryResult(error = msg)
            }

            val startSec = baseStart.toIntOrNull()
            val endSec = baseEnd.toIntOrNull()
            val canProbe = probeContinuous &&
                params.timeMode == "0" &&
                params.dateBegin.trim() == params.dateEnd.trim().ifBlank { params.dateBegin.trim() } &&
                baseRooms.isNotEmpty() &&
                startSec != null && endSec != null && endSec < 10

            if (!canProbe) {
                val annotated = baseRooms.map {
                    it.copy(continuousEndSection = endSec ?: 0, continuousBlocks = 1)
                }
                return@withContext FreeRoomQueryResult(rooms = annotated)
            }

            val standardBlocks = listOf(1 to 2, 3 to 4, 5 to 6, 7 to 8, 9 to 10)
            val futureBlocks = standardBlocks.filter { (s, _) -> s > endSec!! }.take(2)
            val endSecMap = baseRooms.associate { it.name to endSec!! }.toMutableMap()
            val blocksMap = baseRooms.associate { it.name to 1 }.toMutableMap()
            var stillContinuous = baseRooms.map { it.name }.toMutableSet()

            for ((nextS, nextE) in futureBlocks) {
                if (stillContinuous.isEmpty()) break
                delay(350L)
                var (nextRooms, nextErr) = executeSearch(nextS.toString(), nextE.toString())
                if (nextRooms == null && nextErr == "RATE_LIMIT") {
                    delay(1200L)
                    val retry = executeSearch(nextS.toString(), nextE.toString())
                    nextRooms = retry.first
                }
                if (nextRooms == null) break
                val nextNames = nextRooms.map { it.name }.toSet()
                val survived = stillContinuous.intersect(nextNames)
                for (name in survived) {
                    endSecMap[name] = nextE
                    blocksMap[name] = (blocksMap[name] ?: 1) + 1
                }
                stillContinuous = survived.toMutableSet()
            }

            val enriched = baseRooms.map { room ->
                room.copy(
                    continuousEndSection = endSecMap[room.name] ?: endSec!!,
                    continuousBlocks = blocksMap[room.name] ?: 1
                )
            }.sortedWith(
                compareByDescending<FreeRoomItem> { it.continuousEndSection }
                    .thenBy { it.name }
            )
            FreeRoomQueryResult(rooms = enriched)
        } catch (e: Exception) {
            FreeRoomQueryResult(error = "网络请求失败：${e.message ?: "请检查校园网或稍后重试"}")
        }
    }
}
