package com.yegorkapomidorka.headswap.essa

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import com.yegorkapomidorka.headswap.AppLog
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

/**
 * Essa: тёмная карта на лаунчере (плитки CARTO Dark Matter по данным OpenStreetMap) с точкой машины по GPS телефона.
 * Место в фоне Android даёт только с разрешением «Разрешить всегда» (просит главный экран Headswap).
 * GPS слушаем только пока лаунчер на экране ([start]/[stop]); перерисовка - на новую точку (раз в секунду) и пришедшую плитку.
 */
class MapView(context: Context, private val accent: () -> Int) : View(context) {
    private val lm = context.getSystemService(LocationManager::class.java)
    private var lat = 0.0
    private var lon = 0.0
    private var bearing = 0f
    private var speed = 0f
    var hasFix = false
        private set
    var zoom = 16
        private set
    private var listening = false
    var onFix: (() -> Unit)? = null

    private val tilePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val arrow = Path()
    private val dst = RectF()

    private val listener = LocationListener { l -> onLocation(l) }

    fun permitted(): Boolean = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun start() {
        if (listening || !permitted()) return
        try {
            val last = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, "fused")
                .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
                .maxByOrNull { it.time }
            last?.let { onLocation(it) }
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener, Looper.getMainLooper())
            runCatching { lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5000L, 0f, listener, Looper.getMainLooper()) }
            listening = true
        } catch (e: Exception) {
            AppLog.i("LAUNCHER карта: GPS не дали (${e.javaClass.simpleName})", true)
        }
    }

    fun stop() {
        if (!listening) return
        listening = false
        runCatching { lm.removeUpdates(listener) }
    }

    fun zoomBy(d: Int) {
        zoom = (zoom + d).coerceIn(11, 18)
        invalidate()
    }

    private fun onLocation(l: Location) {
        // сеть даёт грубую точку: после GPS её не берём
        if (hasFix && l.provider == LocationManager.NETWORK_PROVIDER && l.accuracy > 50f) return
        lat = l.latitude
        lon = l.longitude
        if (l.hasBearing() && l.hasSpeed() && l.speed > 1.5f) bearing = l.bearing
        speed = if (l.hasSpeed()) l.speed else 0f
        val first = !hasFix
        hasFix = true
        invalidate()
        if (first) onFix?.invoke()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean = false

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(BG)
        if (!hasFix) return
        val d = resources.displayMetrics.density
        val tile = 256f * d
        val n = 1 shl zoom
        val wx = (lon + 180.0) / 360.0 * n
        val latRad = Math.toRadians(lat)
        val wy = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
        // машина чуть ниже центра: впереди видно больше
        val cx = width / 2f
        val cy = height * 0.6f
        val x0 = floor(wx - cx / tile).toInt()
        val y0 = floor(wy - cy / tile).toInt()
        val x1 = floor(wx + (width - cx) / tile).toInt()
        val y1 = floor(wy + (height - cy) / tile).toInt()
        for (ty in y0..y1) {
            if (ty < 0 || ty >= n) continue
            for (tx in x0..x1) {
                val wrapped = ((tx % n) + n) % n
                val left = (cx + (tx - wx) * tile).toFloat()
                val top = (cy + (ty - wy) * tile).toFloat()
                val bmp = Tiles.get(zoom, wrapped, ty) { postInvalidate() }
                if (bmp != null) {
                    dst.set(left, top, left + tile, top + tile)
                    canvas.drawBitmap(bmp, null, dst, tilePaint)
                }
            }
        }
        // машина: стрелка по курсу
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(bearing)
        dot.style = Paint.Style.FILL
        dot.color = 0x33FFFFFF
        canvas.drawCircle(0f, 0f, 26 * d, dot)
        arrow.reset()
        arrow.moveTo(0f, -16 * d); arrow.lineTo(11 * d, 13 * d); arrow.lineTo(0f, 7 * d); arrow.lineTo(-11 * d, 13 * d); arrow.close()
        dot.color = accent()
        canvas.drawPath(arrow, dot)
        dot.style = Paint.Style.STROKE
        dot.strokeWidth = 2 * d
        dot.color = 0xFF0D0E10.toInt()
        canvas.drawPath(arrow, dot)
        canvas.restore()
    }

    /** Плитки: кеш в памяти, загрузка в 3 потока, одна попытка на плитку за минуту. */
    private object Tiles {
        private val io = Executors.newFixedThreadPool(3) { r -> Thread(r, "essa-tiles").apply { isDaemon = true } }
        private val cache = object : LinkedHashMap<Long, Bitmap>(128, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Bitmap>?) = size > 160
        }
        private val pending = HashSet<Long>()
        private val failedAt = HashMap<Long, Long>()

        @Synchronized
        fun get(z: Int, x: Int, y: Int, loaded: () -> Unit): Bitmap? {
            val key = (z.toLong() shl 48) or (x.toLong() shl 24) or y.toLong()
            cache[key]?.let { return it }
            if (key in pending) return null
            val failed = failedAt[key]
            if (failed != null && System.currentTimeMillis() - failed < 60_000) return null
            pending.add(key)
            val sub = "abcd"[(x + y) and 3]
            io.execute {
                val bmp = try {
                    val c = URL("https://$sub.basemaps.cartocdn.com/dark_all/$z/$x/$y.png").openConnection() as HttpURLConnection
                    try {
                        c.connectTimeout = 6000
                        c.readTimeout = 8000
                        c.setRequestProperty("User-Agent", "Headswap-Essa (personal car launcher)")
                        if (c.responseCode == 200) c.inputStream.use { BitmapFactory.decodeStream(it) } else null
                    } finally {
                        c.disconnect()
                    }
                } catch (e: Exception) {
                    null
                }
                synchronized(this) {
                    pending.remove(key)
                    if (bmp != null) cache[key] = bmp else failedAt[key] = System.currentTimeMillis()
                }
                if (bmp != null) loaded()
            }
            return null
        }
    }

    companion object {
        const val BG = 0xFF191A1A.toInt()
    }
}
