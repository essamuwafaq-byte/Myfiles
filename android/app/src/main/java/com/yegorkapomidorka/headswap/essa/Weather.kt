package com.yegorkapomidorka.headswap.essa

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import com.yegorkapomidorka.headswap.AppLog
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Essa: погода на лаунчере - Open-Meteo (бесплатно, без ключа). Место - последнее известное телефону, если Android его
 * отдаёт приложению в фоне, иначе последнее сохранённое, иначе Багдад. Обновление не чаще раза в 20 минут.
 */
object Weather {
    class Now(val temp: Int, val high: Int, val low: Int, val code: Int, val day: Boolean) {
        val text: String get() = when (code) {
            0 -> if (day) "Sunny" else "Clear"
            1, 2 -> "Partly cloudy"
            3 -> "Cloudy"
            45, 48 -> "Fog"
            in 51..57 -> "Drizzle"
            in 61..67, in 80..82 -> "Rain"
            in 71..77, 85, 86 -> "Snow"
            in 95..99 -> "Thunderstorm"
            else -> "—"
        }
        /** Для значка: 0 солнце/луна, 1 облака с солнцем, 2 облака, 3 дождь, 4 гроза, 5 снег/туман. */
        val kind: Int get() = when (code) {
            0 -> 0
            1, 2 -> 1
            3 -> 2
            in 51..67, in 80..82 -> 3
            in 95..99 -> 4
            else -> 5
        }
    }

    private val io = Executors.newSingleThreadExecutor { r -> Thread(r, "essa-weather").apply { isDaemon = true } }
    private val main = Handler(Looper.getMainLooper())
    @Volatile var current: Now? = null
        private set
    private var fetchedAt = 0L
    private var loading = false

    fun refresh(ctx: Context, done: () -> Unit) {
        val now = System.currentTimeMillis()
        if (loading || (current != null && now - fetchedAt < 20 * 60_000L)) return
        loading = true
        val app = ctx.applicationContext
        io.execute {
            val w = try {
                val (lat, lon) = place(app)
                fetch(lat, lon)
            } catch (e: Exception) {
                AppLog.i("LAUNCHER погода: ${e.javaClass.simpleName}", false)
                null
            }
            main.post {
                loading = false
                if (w != null) {
                    current = w
                    fetchedAt = System.currentTimeMillis()
                    done()
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun place(ctx: Context): Pair<Double, Double> {
        val prefs = EssaLauncher.prefs(ctx)
        try {
            val lm = ctx.getSystemService(LocationManager::class.java)
            val loc = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, "fused")
                .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
                .maxByOrNull { it.time }
            if (loc != null) {
                prefs.edit().putFloat(KEY_LAT, loc.latitude.toFloat()).putFloat(KEY_LON, loc.longitude.toFloat()).apply()
                return loc.latitude to loc.longitude
            }
        } catch (_: Exception) {
        }
        return prefs.getFloat(KEY_LAT, BAGHDAD_LAT).toDouble() to prefs.getFloat(KEY_LON, BAGHDAD_LON).toDouble()
    }

    private fun fetch(lat: Double, lon: Double): Now? {
        val url = String.format(Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.3f&longitude=%.3f&current=temperature_2m,weather_code,is_day" +
                "&daily=temperature_2m_max,temperature_2m_min&forecast_days=1&timezone=auto", lat, lon)
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 8000
            c.readTimeout = 8000
            if (c.responseCode != 200) return null
            val j = JSONObject(c.inputStream.bufferedReader().readText())
            val cur = j.getJSONObject("current")
            val daily = j.getJSONObject("daily")
            return Now(
                temp = Math.round(cur.getDouble("temperature_2m")).toInt(),
                high = Math.round(daily.getJSONArray("temperature_2m_max").getDouble(0)).toInt(),
                low = Math.round(daily.getJSONArray("temperature_2m_min").getDouble(0)).toInt(),
                code = cur.optInt("weather_code", -1),
                day = cur.optInt("is_day", 1) == 1,
            )
        } finally {
            c.disconnect()
        }
    }

    private const val KEY_LAT = "weather_lat"
    private const val KEY_LON = "weather_lon"
    private const val BAGHDAD_LAT = 33.315f
    private const val BAGHDAD_LON = 44.366f
}
