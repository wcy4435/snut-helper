package com.snut.assistant.network

import android.content.Context
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal object WeatherTiming {
    const val TTL = 30 * 60_000L
    private val zone = ZoneId.of("Asia/Shanghai")

    fun remaining(fetched: Long, now: Long): Long {
        if (fetched <= 0 || fetched > now) return 0
        val midnight = Instant.ofEpochMilli(fetched).atZone(zone).toLocalDate()
            .plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return (minOf(fetched + TTL, midnight) - now).coerceAtLeast(0)
    }
}

// Store one complete snapshot so the current reading and all calendar dates stay paired.
internal class WeatherCache(private val context: Context) {
    private val prefs by lazy { context.getSharedPreferences("hantai_weather", Context.MODE_PRIVATE) }

    suspend fun read(): WeatherInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val obj = JSONObject(prefs.getString("snapshot", null) ?: return@withContext null)
            val days = obj.getJSONObject("days")
            val daily = days.keys().asSequence().associate { key ->
                val day = days.getJSONObject(key)
                java.time.LocalDate.parse(key) to DailyWeather(day.getString("sky"), day.getInt("low"), day.getInt("high"))
            }
            WeatherInfo(obj.getString("place"), obj.getInt("temp"), obj.getString("sky"),
                obj.getString("icon"), obj.getInt("high"), obj.getInt("low"),
                obj.getInt("humidity"), daily, obj.getLong("at"))
        }.getOrNull()
    }

    suspend fun write(w: WeatherInfo) = withContext(Dispatchers.IO) {
        val days = JSONObject()
        w.daily.forEach { (date, day) ->
            days.put(date.toString(), JSONObject().put("sky", day.condition)
                .put("low", day.lowC).put("high", day.highC))
        }
        val obj = JSONObject().put("days", days).put("place", w.location).put("temp", w.temperatureC)
            .put("sky", w.conditionText).put("icon", w.emoji).put("high", w.highC)
            .put("low", w.lowC).put("humidity", w.humidity).put("at", w.fetchedAt)
        prefs.edit().putString("snapshot", obj.toString()).apply()
    }
}
