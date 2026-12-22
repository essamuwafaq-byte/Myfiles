package com.yegorkapomidorka.headswap.essa

import android.os.Handler
import android.os.Looper
import com.yegorkapomidorka.headswap.AppLog
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

/**
 * Essa: строка текста песни под исполнителем. Синхронный текст (LRC) с lrclib.net - бесплатно, без ключа.
 * Один запрос на трек, ответ (и «нет текста») кешируется до конца процесса.
 */
object Lyrics {
    class Line(val ms: Long, val text: String)

    private val io = Executors.newSingleThreadExecutor { r -> Thread(r, "essa-lyrics").apply { isDaemon = true } }
    private val main = Handler(Looper.getMainLooper())
    private val cache = HashMap<String, List<Line>>()   // только главная нить

    /** Текст трека; done зовётся на главной нити (пустой список - текста нет). */
    fun load(title: String, artist: String, durationMs: Long, done: (String, List<Line>) -> Unit) {
        val key = "$artist|$title"
        cache[key]?.let { done(key, it); return }
        io.execute {
            val lines = try {
                fetch(title, artist, durationMs)
            } catch (e: Exception) {
                AppLog.i("LAUNCHER текст песни: ${e.javaClass.simpleName}", false)
                null
            }
            main.post {
                if (lines != null) cache[key] = lines
                done(key, lines ?: emptyList())
            }
        }
    }

    /** Строка, которая звучит в момент pos. */
    fun at(lines: List<Line>, pos: Long): String? {
        if (lines.isEmpty() || pos < lines[0].ms) return null
        var lo = 0
        var hi = lines.size - 1
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (lines[mid].ms <= pos) lo = mid else hi = mid - 1
        }
        return lines[lo].text.ifBlank { null }
    }

    private fun fetch(title: String, artist: String, durationMs: Long): List<Line> {
        val t = clean(title)
        val a = artist.trim()
        val dur = if (durationMs > 0) "&duration=${durationMs / 1000}" else ""
        get("https://lrclib.net/api/get?track_name=${enc(t)}&artist_name=${enc(a)}$dur")?.let { body ->
            parse(JSONObject(body).optString("syncedLyrics")).takeIf { it.isNotEmpty() }?.let { return it }
        }
        get("https://lrclib.net/api/search?q=${enc("$t $a")}")?.let { body ->
            val arr = JSONArray(body)
            for (i in 0 until arr.length()) {
                val lines = parse(arr.getJSONObject(i).optString("syncedLyrics"))
                if (lines.isNotEmpty()) return lines
            }
        }
        return emptyList()
    }

    private fun get(url: String): String? {
        val c = URL(url).openConnection() as HttpURLConnection
        return try {
            c.connectTimeout = 6000
            c.readTimeout = 8000
            c.setRequestProperty("User-Agent", "Headswap-Essa (personal car launcher)")
            if (c.responseCode != 200) null else c.inputStream.bufferedReader().readText()
        } finally {
            c.disconnect()
        }
    }

    private val TAG = Regex("""\[(\d+):(\d+)(?:[.:](\d+))?]""")

    private fun parse(lrc: String?): List<Line> {
        if (lrc.isNullOrBlank() || lrc == "null") return emptyList()
        val out = ArrayList<Line>()
        for (raw in lrc.lines()) {
            val tags = TAG.findAll(raw).toList()
            if (tags.isEmpty()) continue
            val text = raw.substring(tags.last().range.last + 1).trim()
            for (m in tags) {
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val frac = m.groupValues[3].let { if (it.isEmpty()) 0L else (it + "00").take(3).toLong() }
                out.add(Line(min * 60_000 + sec * 1000 + frac, text))
            }
        }
        out.sortBy { it.ms }
        return out
    }

    /** «Song (Official Video) [HD]» -> «Song»: YouTube добавляет мусор в названия. */
    private fun clean(title: String): String =
        title.replace(Regex("""\s*[(\[][^)\]]*(official|video|audio|lyrics?|visuali[sz]er|hd|4k|remaster)[^)\]]*[)\]]""", RegexOption.IGNORE_CASE), "")
            .trim()

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
