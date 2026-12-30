package com.snut.assistant.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import kotlin.math.roundToInt

import java.time.LocalDate

data class DailyWeather(val condition: String, val lowC: Int, val highC: Int)

data class WeatherInfo(
    val location: String = "汉中·汉台区",
    val temperatureC: Int,
    val conditionText: String,
    val emoji: String,
    val highC: Int,
    val lowC: Int,
    val humidity: Int,
    val daily: Map<LocalDate, DailyWeather> = emptyMap(),
    val fetchedAt: Long = System.currentTimeMillis()
)

object WeatherService {
    // 中国天气直连 CDN（汉中市 citykey=101110801，国内秒开免 Key）
    private const val CHINA_WEATHER_URL = "http://t.weather.itboy.net/api/weather/city/101110801"
    // 备用：Open-Meteo 汉中市汉台区坐标 (33.07°N, 107.03°E)
    private const val OPEN_METEO_URL =
        "https://api.open-meteo.com/v1/forecast?latitude=33.07&longitude=107.03" +
            "&current=temperature_2m,relative_humidity_2m,weather_code" +
            "&daily=temperature_2m_max,temperature_2m_min,weather_code&timezone=Asia%2FShanghai&forecast_days=14"

    suspend fun fetchHantaiWeather(): WeatherInfo? = withContext(Dispatchers.IO) {
        fetchFromChinaWeather() ?: fetchFromOpenMeteo()
    }

    private fun fetchFromChinaWeather(): WeatherInfo? = runCatching {
        val req = Request.Builder()
            .url(CHINA_WEATHER_URL)
            .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
            .get()
            .build()
        HttpClients.shared.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val json = JSONObject(resp.body?.string().orEmpty())
            if (json.optInt("status", 0) != 200) return null
            val data = json.getJSONObject("data")
            val temp = data.optString("wendu", "0").toDoubleOrNull()?.roundToInt() ?: 0
            val humidity = data.optString("shidu", "0").replace("%", "").toIntOrNull() ?: 0
            val forecast = data.optJSONArray("forecast") ?: return null
            val degrees = Regex("""-?\d+""")
            val days = mutableMapOf<LocalDate, DailyWeather>()
            fun addDay(item: JSONObject?) {
                if (item == null) return
                val date = runCatching { LocalDate.parse(item.optString("ymd")) }.getOrNull() ?: return
                val low = degrees.find(item.optString("low"))?.value?.toIntOrNull() ?: return
                val high = degrees.find(item.optString("high"))?.value?.toIntOrNull() ?: return
                val condition = item.optString("type")
                if (condition.isNotBlank() && low <= high) days[date] = DailyWeather(condition, low, high)
            }
            addDay(data.optJSONObject("yesterday"))
            for (i in 0 until forecast.length()) addDay(forecast.optJSONObject(i))
            val forecast0 = forecast.optJSONObject(0) ?: return null
            if (forecast0.optString("ymd") != LocalDate.now(java.time.ZoneId.of("Asia/Shanghai")).toString() || days.isEmpty()) return null
            val type = forecast0.optString("type", "多云").orEmpty().ifBlank { "多云" }
            val high = Regex("""-?\d+""").find(forecast0.optString("high").orEmpty())?.value?.toIntOrNull() ?: temp
            val low = Regex("""-?\d+""").find(forecast0.optString("low").orEmpty())?.value?.toIntOrNull() ?: temp
            WeatherInfo(
                location = "汉中·汉台",
                temperatureC = temp,
                conditionText = type,
                emoji = mapChineseWeatherEmoji(type),
                highC = high,
                lowC = low,
                humidity = humidity,
                daily = days
            )
        }
    }.getOrNull()

    private fun fetchFromOpenMeteo(): WeatherInfo? = runCatching {
        val req = Request.Builder()
            .url(OPEN_METEO_URL)
            .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
            .get()
            .build()
        HttpClients.shared.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val json = JSONObject(resp.body?.string().orEmpty())
            val current = json.getJSONObject("current")
            val daily = json.getJSONObject("daily")
            val temp = current.optDouble("temperature_2m", 0.0).roundToInt()
            val humidity = current.optInt("relative_humidity_2m", 0)
            val code = current.optInt("weather_code", 0)
            val high = (daily.optJSONArray("temperature_2m_max")?.optDouble(0) ?: temp.toDouble()).roundToInt()
            val low = (daily.optJSONArray("temperature_2m_min")?.optDouble(0) ?: temp.toDouble()).roundToInt()
            val dates = daily.getJSONArray("time")
            val days = mutableMapOf<LocalDate, DailyWeather>()
            for (i in 0 until dates.length()) {
                val date = runCatching { LocalDate.parse(dates.optString(i)) }.getOrNull() ?: continue
                val min = daily.optJSONArray("temperature_2m_min")?.optDouble(i)?.takeIf { it.isFinite() } ?: continue
                val max = daily.optJSONArray("temperature_2m_max")?.optDouble(i)?.takeIf { it.isFinite() } ?: continue
                val wmo = daily.optJSONArray("weather_code")?.optInt(i, -1) ?: continue
                if (wmo >= 0 && min <= max) days[date] = DailyWeather(mapWmoCode(wmo).first, min.roundToInt(), max.roundToInt())
            }
            if (days.isEmpty()) return null
            val (label, emoji) = mapWmoCode(code)
            WeatherInfo("汉中·汉台", temp, label, emoji, high, low, humidity, days)
        }
    }.getOrNull()

    private fun mapChineseWeatherEmoji(type: String): String = when {
        type.contains("雷") -> "⛈️"
        type.contains("雪") -> "❄️"
        type.contains("雨") -> "🌧️"
        type.contains("雾") || type.contains("霾") -> "🌫️"
        type.contains("阴") -> "☁️"
        type.contains("多云") -> "⛅"
        type.contains("晴") -> "☀️"
        else -> "🌤️"
    }

    private fun mapWmoCode(code: Int): Pair<String, String> = when (code) {
        0 -> "晴" to "☀️"
        1 -> "大部晴朗" to "🌤️"
        2 -> "多云" to "⛅"
        3 -> "阴" to "☁️"
        45, 48 -> "雾" to "🌫️"
        51, 53, 55, 80, 81, 82 -> "阵雨" to "🌦️"
        56, 57, 61, 63, 65, 66, 67 -> "雨" to "🌧️"
        71, 73, 75, 77, 85, 86 -> "雪" to "❄️"
        95, 96, 99 -> "雷阵雨" to "⛈️"
        else -> "多云" to "⛅"
    }
}
