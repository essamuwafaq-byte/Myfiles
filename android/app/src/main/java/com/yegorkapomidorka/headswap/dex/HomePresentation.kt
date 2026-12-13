package com.yegorkapomidorka.headswap.dex

import android.annotation.SuppressLint
import android.app.Presentation
import android.content.ComponentName
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.yegorkapomidorka.headswap.BridgeService
import com.yegorkapomidorka.headswap.aa.BridgeMode
import com.yegorkapomidorka.headswap.notify.HeadswapNotificationListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Essa: экран «Простого главного» на приватном дисплее машины (без активации). Слева - музыка телефона (MediaSession через
 * доступ к уведомлениям Headswap; без доступа - медиаклавиши), справа - часы и плитки YouTube (WebView внутри Headswap) и
 * Android Auto (переключение режима на эту поездку). Только View-код: Presentation без Activity.
 */
@SuppressLint("SetJavaScriptEnabled")
class HomePresentation(context: Context, display: Display) :
    Presentation(context, display, android.R.style.Theme_DeviceDefault_NoActionBar_Fullscreen) {

    private val ui = Handler(Looper.getMainLooper())
    private lateinit var root: FrameLayout
    private lateinit var home: View
    private var web: WebView? = null
    private lateinit var clock: TextView
    private lateinit var title: TextView
    private lateinit var artist: TextView
    private lateinit var art: ImageView
    private lateinit var playBtn: TextView
    private var controller: MediaController? = null
    private val tick = object : Runnable {
        override fun run() {
            refresh()
            ui.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
        root = FrameLayout(context).apply { setBackgroundColor(BG) }
        home = buildHome()
        root.addView(home, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        ui.post(tick)
    }

    override fun onStop() {
        ui.removeCallbacks(tick)
        web?.destroy()
        web = null
        super.onStop()
    }

    /** Кнопки ГУ: «Домой»/«Назад» - на главный (или «назад» в YouTube). */
    fun onCarKey(keycode: Int) {
        when (keycode) {
            KeyEvent.KEYCODE_BACK -> if (web?.canGoBack() == true) web?.goBack() else showHome()
            KeyEvent.KEYCODE_HOME -> showHome()
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_PREVIOUS -> mediaKey(keycode)
        }
    }

    private fun buildHome(): View {
        val c = context
        val row = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        // музыка
        val music = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = round(CARD, 28f)
            setPadding(dp(22), dp(22), dp(22), dp(22))
        }
        art = ImageView(c).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = round(0xFF2B2830.toInt(), 20f)
            clipToOutline = true
        }
        music.addView(art, LinearLayout.LayoutParams(dp(150), dp(150)))
        val info = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), 0, 0, 0) }
        title = text("Nothing playing", 28f, TEXT, bold = true)
        artist = text("Start music on the phone, or tap ▶", 17f, MUTED)
        info.addView(title)
        info.addView(artist)
        val controls = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(18), 0, 0) }
        controls.addView(roundBtn("⏮", CARD_HI, TEXT) { mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) })
        playBtn = roundBtn("▶", ACCENT, ON_ACCENT, size = 76) { mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }
        controls.addView(playBtn)
        controls.addView(roundBtn("⏭", CARD_HI, TEXT) { mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) })
        info.addView(controls)
        music.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(music, LinearLayout.LayoutParams(0, -1, 1.35f).apply { rightMargin = dp(14) })

        // часы и плитки
        val side = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        clock = text("", 44f, TEXT, bold = true).apply { setPadding(dp(8), 0, 0, dp(8)) }
        side.addView(clock)
        side.addView(tile("YouTube", "Videos while parked", 0xFF3A1B1D.toInt(), 0xFFFF6B6B.toInt()) { openYoutube() },
            LinearLayout.LayoutParams(-1, 0, 1f).apply { bottomMargin = dp(14) })
        side.addView(tile("Android Auto", "Maps, music, calls", 0xFF163024.toInt(), 0xFF3DDC97.toInt()) {
            BridgeService.switchMode(context, BridgeMode.ANDROID_AUTO)
        }, LinearLayout.LayoutParams(-1, 0, 1f))
        row.addView(side, LinearLayout.LayoutParams(0, -1, 1f))
        return row
    }

    private fun openYoutube() {
        val c = context
        val box = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(BG) }
        val bar = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(8)) }
        bar.addView(pill("←  Home") { showHome() })
        bar.addView(View(c), LinearLayout.LayoutParams(dp(12), 1))
        bar.addView(pill("Back") { if (web?.canGoBack() == true) web?.goBack() })
        box.addView(bar)
        val w = web ?: WebView(c).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
            loadUrl("https://m.youtube.com/")
        }.also { web = it }
        (w.parent as? ViewGroup)?.removeView(w)
        box.addView(w, LinearLayout.LayoutParams(-1, 0, 1f))
        root.removeAllViews()
        root.addView(box, FrameLayout.LayoutParams(-1, -1))
    }

    private fun showHome() {
        (web?.parent as? ViewGroup)?.removeView(web)
        root.removeAllViews()
        root.addView(home, FrameLayout.LayoutParams(-1, -1))
    }

    private fun refresh() {
        clock.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val c = sessions()?.let { list ->
            list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
        }
        controller = c
        if (c == null) {
            if (!hasListenerAccess()) artist.text = "Allow notification access for Headswap to see the song"
            return
        }
        val md = c.metadata
        title.text = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: "Unknown"
        artist.text = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
        val bmp: Bitmap? = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        if (bmp != null) art.setImageBitmap(bmp) else art.setImageDrawable(null)
        playBtn.text = if (c.playbackState?.state == PlaybackState.STATE_PLAYING) "❚❚" else "▶"
    }

    private fun sessions(): List<MediaController>? = try {
        context.getSystemService(MediaSessionManager::class.java)
            .getActiveSessions(ComponentName(context, HeadswapNotificationListener::class.java))
            .filter { it.packageName != context.packageName }
    } catch (_: SecurityException) {
        null
    } catch (_: Exception) {
        null
    }

    private fun hasListenerAccess(): Boolean = try {
        val flat = android.provider.Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: ""
        flat.contains(context.packageName)
    } catch (_: Exception) {
        false
    }

    /** Через MediaController, если он есть; иначе медиаклавиша в систему (без разрешений). */
    private fun mediaKey(keycode: Int) {
        val c = controller
        if (c != null) {
            val t = c.transportControls
            when (keycode) {
                KeyEvent.KEYCODE_MEDIA_NEXT -> t.skipToNext()
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> t.skipToPrevious()
                else -> if (c.playbackState?.state == PlaybackState.STATE_PLAYING) t.pause() else t.play()
            }
        } else {
            val am = context.getSystemService(AudioManager::class.java)
            val now = SystemClock.uptimeMillis()
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keycode, 0))
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keycode, 0))
        }
        ui.postDelayed({ refresh() }, 400)
    }

    // --- вид ---

    private fun tile(label: String, sub: String, iconBg: Int, iconColor: Int, click: () -> Unit): View {
        val c = context
        val t = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(14))
        }
        tappable(t, CARD, 24f, click)
        val icon = TextView(c).apply {
            text = if (label == "YouTube") "▶" else "A"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
            setTextColor(iconColor)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = round(iconBg, 18f)
        }
        t.addView(icon, LinearLayout.LayoutParams(dp(68), dp(68)))
        val texts = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), 0, 0, 0) }
        texts.addView(text(label, 26f, TEXT, bold = true))
        texts.addView(text(sub, 15f, MUTED))
        t.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        return t
    }

    private fun roundBtn(label: String, bg: Int, fg: Int, size: Int = 60, click: () -> Unit): TextView =
        TextView(context).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            setTextColor(fg)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            tappable(this, bg, size / 2f, click)
            layoutParams = LinearLayout.LayoutParams(dp(size), dp(size)).apply { rightMargin = dp(14) }
        }

    private fun pill(label: String, click: () -> Unit): TextView = TextView(context).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        setTextColor(TEXT)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        minHeight = dp(52)
        setPadding(dp(22), 0, dp(22), 0)
        tappable(this, CARD, 26f, click)
    }

    private fun text(s: String, sp: Float, color: Int, bold: Boolean = false) = TextView(context).apply {
        text = s
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        setTextColor(color)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun tappable(v: View, color: Int, radiusDp: Float, click: () -> Unit) {
        v.background = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), round(color, radiusDp), null)
        v.isClickable = true
        v.isFocusable = true
        v.setOnClickListener { click() }
    }

    private fun round(color: Int, radiusDp: Float) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp.toInt()).toFloat()
    }

    private fun dp(v: Int): Int = (v * context.resources.displayMetrics.density + 0.5f).toInt()

    private companion object {
        val BG = 0xFF111014.toInt()
        val CARD = 0xFF1C1A20.toInt()
        val CARD_HI = 0xFF2B2830.toInt()
        val TEXT = 0xFFF7F3EE.toInt()
        val MUTED = 0xFFA69EA6.toInt()
        val ACCENT = 0xFFFF7A45.toInt()
        val ON_ACCENT = Color.rgb(0x11, 0x10, 0x14)
    }
}
