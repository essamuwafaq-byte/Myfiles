package com.yegorkapomidorka.headswap.essa

import android.app.Presentation
import android.content.ComponentName
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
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
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.yegorkapomidorka.headswap.AppLog
import com.yegorkapomidorka.headswap.notify.HeadswapNotificationListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Essa: экран лаунчера «L2» (макет на холсте Headswap launcher): слева узкая рейка (Android Auto, Waze, настройки),
 * в центре большой плеер телефона, справа часы. Настройки (стартовый экран, акцент, часы) - на самом экране машины.
 * Только View-код (Presentation без Activity), размеры в dp = px макета 1920x720.
 * Перерисовка только по делу: часы раз в минуту, полоса трека раз в секунду и только пока играет.
 */
class LauncherScreen(
    context: Context,
    display: Display,
    private val area: Rect,
    private val actions: EssaLauncher.Actions,
) : Presentation(context, display, android.R.style.Theme_DeviceDefault_NoActionBar_Fullscreen) {

    private val ui = Handler(Looper.getMainLooper())
    private val prefs = EssaLauncher.prefs(context)
    private var accent = prefs.getInt(EssaLauncher.KEY_ACCENT, ACCENTS[0])

    private lateinit var content: FrameLayout
    private lateinit var homeView: View
    private var settingsView: View? = null

    // плеер
    private lateinit var art: ImageView
    private lateinit var artNote: IconView
    private lateinit var status: TextView
    private lateinit var title: TextView
    private lateinit var artist: TextView
    private lateinit var playIcon: IconView
    private lateinit var progress: ProgressLine
    private lateinit var timeAt: TextView
    private lateinit var timeLeft: TextView
    // часы и рейка
    private lateinit var clock: TextView
    private lateinit var date: TextView
    private lateinit var aaState: TextView
    private lateinit var aaDot: View
    private lateinit var aaBtn: View
    private lateinit var toast: TextView

    private var controller: MediaController? = null
    private var lastArt: Bitmap? = null
    private var lastMinute = -1L
    private var shownSecond = -1L
    private var shownAa: Boolean? = null

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { pickController() }
    private val mediaCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = refreshMusic()
        override fun onMetadataChanged(metadata: MediaMetadata?) = refreshMusic()
        override fun onSessionDestroyed() = pickController()
    }
    private val tick = object : Runnable {
        override fun run() {
            onTick()
            ui.postDelayed(this, 1000)
        }
    }
    private val hideToast = Runnable { toast.visibility = View.GONE }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window?.addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
        window?.setBackgroundDrawable(ColorDrawable(BG))
        val outer = FrameLayout(context).apply { setBackgroundColor(BG) }
        val root = FrameLayout(context)
        outer.addView(root, FrameLayout.LayoutParams(area.width(), area.height()).apply {
            leftMargin = area.left
            topMargin = area.top
        })
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        row.addView(buildRail(), LinearLayout.LayoutParams(dp(92), -1).apply { rightMargin = dp(24) })
        content = FrameLayout(context)
        homeView = buildHome()
        content.addView(homeView, FrameLayout.LayoutParams(-1, -1))
        row.addView(content, LinearLayout.LayoutParams(0, -1, 1f))
        root.addView(row, FrameLayout.LayoutParams(-1, -1))
        toast = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20f)
            setTextColor(BG)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            background = round(TEXT, 28f)
            setPadding(dp(28), dp(14), dp(28), dp(14))
            visibility = View.GONE
        }
        root.addView(toast, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(48) })
        setContentView(outer)
        applyAccent()
        try {
            context.getSystemService(MediaSessionManager::class.java)
                .addOnActiveSessionsChangedListener(sessionsListener, listenerComponent(), ui)
        } catch (e: Exception) {
            AppLog.i("LAUNCHER: нет доступа к уведомлениям, плеер по медиаклавишам (${e.javaClass.simpleName})", true)
        }
        pickController()
        onTick()
        ui.postDelayed(tick, 1000)
    }

    override fun onStop() {
        ui.removeCallbacksAndMessages(null)
        runCatching { context.getSystemService(MediaSessionManager::class.java).removeOnActiveSessionsChangedListener(sessionsListener) }
        controller?.unregisterCallback(mediaCallback)
        controller = null
        super.onStop()
    }

    /** Surface энкодера сменился: дать дисплею свежий кадр. */
    fun redraw() {
        window?.decorView?.invalidate()
        content.invalidate()
    }

    fun onScreenChanged(launcher: Boolean, note: String?) {
        if (launcher) {
            showHome()
            refreshMusic()
            onTick()
        }
        if (note != null) showToast(note)
    }

    fun back() {
        if (settingsView != null) showHome()
    }

    // --- вид ---

    private fun buildRail(): View {
        val rail = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL or Gravity.CENTER_VERTICAL
            background = card(SURFACE, 26f)
        }
        aaBtn = iconButton(IconView.AA, BG, accent, 62, 18f) { openAa() }
        rail.addView(aaBtn, LinearLayout.LayoutParams(dp(62), dp(62)).apply { bottomMargin = dp(14) })
        if (actions.wazeInstalled) {
            rail.addView(iconButton(IconView.WAZE, WAZE, BUTTON, 62, 18f) { openWaze() },
                LinearLayout.LayoutParams(dp(62), dp(62)).apply { bottomMargin = dp(14) })
        }
        rail.addView(View(context).apply { setBackgroundColor(LINE) }, LinearLayout.LayoutParams(dp(40), dp(1)).apply {
            topMargin = dp(6); bottomMargin = dp(20)
        })
        rail.addView(iconButton(IconView.GEAR, MUTED_HI, BUTTON, 62, 18f) { toggleSettings() },
            LinearLayout.LayoutParams(dp(62), dp(62)))
        return rail
    }

    private fun buildHome(): View {
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(buildPlayer(), LinearLayout.LayoutParams(0, -1, 1f).apply { rightMargin = dp(24) })
        row.addView(buildClock(), LinearLayout.LayoutParams(dp(320), -1))
        return row
    }

    private fun buildPlayer(): View {
        val cardView = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            background = card(PLAYER, 30f)
            setPadding(dp(48), 0, dp(48), 0)
        }
        val top = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val artBox = FrameLayout(context).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF2F5F57.toInt(), 0xFF1B2F3A.toInt())).apply {
                cornerRadius = dp(24).toFloat()
            }
            clipToOutline = true
            outlineProvider = roundOutline(24f)
            elevation = dp(12).toFloat()
            setOnClickListener { mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }
        }
        artNote = IconView(context, IconView.NOTE, 0xB3E6E8EB.toInt())
        artBox.addView(artNote, FrameLayout.LayoutParams(dp(90), dp(90), Gravity.CENTER))
        art = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP; visibility = View.GONE }
        artBox.addView(art, FrameLayout.LayoutParams(-1, -1))
        top.addView(artBox, LinearLayout.LayoutParams(dp(248), dp(248)).apply { rightMargin = dp(40) })

        val info = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        status = label("NOTHING PLAYING", 15f, accent).apply { letterSpacing = 0.2f }
        info.addView(status)
        title = label("Play music on your phone", 56f, TEXT, "sans-serif-medium").apply { letterSpacing = -0.02f }
        info.addView(title, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        artist = label("", 24f, MUTED_HI)
        info.addView(artist, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        val controls = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        controls.addView(iconButton(IconView.PREV, TEXT, BUTTON, 60, 30f) { mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) },
            LinearLayout.LayoutParams(dp(60), dp(60)).apply { rightMargin = dp(16) })
        val play = FrameLayout(context)
        tappable(play, TEXT, 38f) { mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }
        playIcon = IconView(context, IconView.PLAY, BG)
        play.addView(playIcon, FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER))
        controls.addView(play, LinearLayout.LayoutParams(dp(76), dp(76)).apply { rightMargin = dp(16) })
        controls.addView(iconButton(IconView.NEXT, TEXT, BUTTON, 60, 30f) { mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) },
            LinearLayout.LayoutParams(dp(60), dp(60)))
        info.addView(controls, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(26) })
        top.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        cardView.addView(top)

        progress = ProgressLine(context)
        progress.onSeek = { f -> seekTo(f) }
        cardView.addView(progress, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(21); bottomMargin = dp(-13) })
        val times = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        timeAt = label("", 15f, MUTED)
        timeLeft = label("", 15f, MUTED).apply { gravity = Gravity.END }
        times.addView(timeAt, LinearLayout.LayoutParams(0, -2, 1f))
        times.addView(timeLeft, LinearLayout.LayoutParams(0, -2, 1f))
        cardView.addView(times, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
        return cardView
    }

    private fun buildClock(): View {
        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = card(SURFACE, 30f)
            setPadding(dp(24), dp(40), dp(24), dp(32))
        }
        clock = label("", 92f, TEXT, "sans-serif-thin").apply { gravity = Gravity.CENTER; letterSpacing = -0.03f }
        col.addView(clock, LinearLayout.LayoutParams(-1, -2))
        date = label("", 19f, MUTED_HI).apply { gravity = Gravity.CENTER }
        col.addView(date, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
        col.addView(View(context), LinearLayout.LayoutParams(1, 0, 1f))
        val chip = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = round(BUTTON, 20f)
            setPadding(dp(18), dp(14), dp(18), dp(14))
        }
        tappable(chip, BUTTON, 20f) { openAa() }
        aaDot = View(context)
        chip.addView(aaDot, LinearLayout.LayoutParams(dp(10), dp(10)).apply { rightMargin = dp(12) })
        aaState = label("", 16f, MUTED_HI)
        chip.addView(aaState, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(chip, LinearLayout.LayoutParams(-1, -2))
        return col
    }

    private fun buildSettings(): View {
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = card(PLAYER, 30f)
            setPadding(dp(40), dp(28), dp(40), dp(28))
        }
        val head = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(iconButton(IconView.BACK, TEXT, BUTTON, 60, 30f) { showHome() },
            LinearLayout.LayoutParams(dp(60), dp(60)).apply { rightMargin = dp(20) })
        head.addView(label("Settings", 32f, TEXT, "sans-serif-medium"))
        box.addView(head)

        val start = prefs.getString(EssaLauncher.KEY_START, EssaLauncher.START_LAUNCHER)
        box.addView(settingRow("Start screen", listOf(
            "Launcher" to EssaLauncher.START_LAUNCHER, "Android Auto" to EssaLauncher.START_AA, "Last used" to EssaLauncher.START_LAST,
        ), start) { v ->
            prefs.edit().putString(EssaLauncher.KEY_START, v).apply()
            showToast("Start screen saved")
        }, LinearLayout.LayoutParams(-1, dp(96)).apply { topMargin = dp(20) })

        val clock24 = prefs.getBoolean(EssaLauncher.KEY_CLOCK24, true)
        box.addView(settingRow("Clock", listOf("24-hour" to "24", "12-hour" to "12"), if (clock24) "24" else "12") { v ->
            prefs.edit().putBoolean(EssaLauncher.KEY_CLOCK24, v == "24").apply()
            lastMinute = -1
            onTick()
        }, LinearLayout.LayoutParams(-1, dp(96)))

        val accentRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        accentRow.addView(label("Accent colour", 22f, TEXT), LinearLayout.LayoutParams(0, -2, 1f))
        for (c in ACCENTS) {
            val sw = View(context)
            val ring = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(c)
                if (c == accent) setStroke(dp(4), TEXT)
            }
            sw.background = ring
            sw.setOnClickListener {
                accent = c
                prefs.edit().putInt(EssaLauncher.KEY_ACCENT, c).apply()
                applyAccent()
                rebuildSettings()
            }
            accentRow.addView(sw, LinearLayout.LayoutParams(dp(56), dp(56)).apply { leftMargin = dp(16) })
        }
        box.addView(accentRow, LinearLayout.LayoutParams(-1, dp(96)))
        box.addView(View(context), LinearLayout.LayoutParams(1, 0, 1f))
        box.addView(label("Tip: in Android Auto, tap Exit to come back here.", 16f, MUTED))
        return box
    }

    private fun settingRow(name: String, options: List<Pair<String, String>>, selected: String?, pick: (String) -> Unit): View {
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(label(name, 22f, TEXT), LinearLayout.LayoutParams(0, -2, 1f))
        val seg = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            background = round(BUTTON, 30f)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        for ((text, value) in options) {
            val on = value == selected
            val b = label(text, 19f, if (on) BG else TEXT, if (on) "sans-serif-medium" else null).apply {
                gravity = Gravity.CENTER
                setPadding(dp(26), 0, dp(26), 0)
            }
            tappable(b, if (on) accent else BUTTON, 26f) {
                pick(value)
                rebuildSettings()
            }
            seg.addView(b, LinearLayout.LayoutParams(-2, dp(56)))
        }
        row.addView(seg)
        return row
    }

    private fun toggleSettings() {
        if (settingsView != null) showHome() else {
            val v = buildSettings()
            settingsView = v
            content.removeAllViews()
            content.addView(v, FrameLayout.LayoutParams(-1, -1))
        }
    }

    private fun rebuildSettings() {
        if (settingsView == null) return
        val v = buildSettings()
        settingsView = v
        content.removeAllViews()
        content.addView(v, FrameLayout.LayoutParams(-1, -1))
    }

    private fun showHome() {
        if (settingsView == null && homeView.parent === content) return
        settingsView = null
        content.removeAllViews()
        content.addView(homeView, FrameLayout.LayoutParams(-1, -1))
    }

    private fun applyAccent() {
        status.setTextColor(accent)
        progress.color = accent
        (aaBtn as? FrameLayout)?.let { tappable(it, accent, 18f) { openAa() } }
        progress.invalidate()
    }

    private fun showToast(text: String) {
        toast.text = text
        toast.visibility = View.VISIBLE
        ui.removeCallbacks(hideToast)
        ui.postDelayed(hideToast, 2500)
    }

    private fun openAa() {
        showToast(if (actions.aaReady) "Opening Android Auto…" else "Starting Android Auto…")
        actions.openAa("кнопка Android Auto")
    }

    private fun openWaze() {
        showToast("Opening Waze…")
        actions.openWaze()
    }

    // --- музыка ---

    private fun listenerComponent() = ComponentName(context, HeadswapNotificationListener::class.java)

    private fun pickController() {
        val list = try {
            context.getSystemService(MediaSessionManager::class.java).getActiveSessions(listenerComponent())
                .filter { it.packageName != context.packageName }
        } catch (_: Exception) {
            emptyList()
        }
        val pick = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
        if (pick?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(mediaCallback)
            controller = pick
            pick?.registerCallback(mediaCallback, ui)
        }
        refreshMusic()
    }

    private fun refreshMusic() {
        val c = controller
        if (c == null) {
            status.text = "NOTHING PLAYING"
            title.text = "Play music on your phone"
            artist.text = ""
            setArt(null)
            playIcon.kind = IconView.PLAY
            progress.fraction = 0f
            timeAt.text = ""
            timeLeft.text = ""
            shownSecond = -1
            return
        }
        val md = c.metadata
        val playing = c.playbackState?.state == PlaybackState.STATE_PLAYING
        val app = appLabel(c.packageName).uppercase(Locale.getDefault())
        status.text = (if (playing) "NOW PLAYING" else "PAUSED") + if (app.isNotEmpty()) " · $app" else ""
        title.text = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: "Unknown"
        artist.text = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
        setArt(md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART))
        playIcon.kind = if (playing) IconView.PAUSE else IconView.PLAY
        shownSecond = -1
        updateProgress()
    }

    private fun setArt(b: Bitmap?) {
        if (b === lastArt) return
        lastArt = b
        art.setImageBitmap(b)
        art.visibility = if (b != null) View.VISIBLE else View.GONE
        artNote.visibility = if (b != null) View.GONE else View.VISIBLE
    }

    private fun updateProgress() {
        val c = controller ?: return
        val st = c.playbackState ?: return
        val dur = c.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        var pos = st.position
        if (st.state == PlaybackState.STATE_PLAYING && st.lastPositionUpdateTime > 0) {
            pos += ((SystemClock.elapsedRealtime() - st.lastPositionUpdateTime) * st.playbackSpeed).toLong()
        }
        if (dur > 0) pos = pos.coerceIn(0, dur) else pos = pos.coerceAtLeast(0)
        durationMs = dur
        if (progress.dragging) return
        val sec = pos / 1000
        if (sec == shownSecond) return
        shownSecond = sec
        progress.fraction = if (dur > 0) pos.toFloat() / dur else 0f
        timeAt.text = fmt(pos)
        timeLeft.text = if (dur > 0) "-" + fmt(dur - pos) else ""
    }

    private var durationMs = 0L

    /** Полоса трека: касание/перетаскивание - перемотка, если плеер умеет. */
    private fun seekTo(f: Float) {
        val c = controller ?: return
        val dur = durationMs
        if (dur <= 0 || c.playbackState?.actions?.and(PlaybackState.ACTION_SEEK_TO) == 0L) {
            showToast("This player can't seek")
            shownSecond = -1
            updateProgress()
            return
        }
        val pos = (dur * f.coerceIn(0f, 1f)).toLong()
        c.transportControls.seekTo(pos)
        timeAt.text = fmt(pos)
        timeLeft.text = "-" + fmt(dur - pos)
        shownSecond = -1
        ui.postDelayed({ updateProgress() }, 500)
    }

    private val labels = HashMap<String, String>()
    private fun appLabel(pkg: String): String = labels.getOrPut(pkg) {
        try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) {
            ""
        }
    }

    /** Кнопки на экране и медиаклавиши руля. Без доступа к уведомлениям - медиаклавиша в систему. */
    fun mediaKey(keycode: Int) {
        val c = controller
        if (c != null) {
            val t = c.transportControls
            val playing = c.playbackState?.state == PlaybackState.STATE_PLAYING
            when (keycode) {
                KeyEvent.KEYCODE_MEDIA_NEXT -> t.skipToNext()
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> t.skipToPrevious()
                KeyEvent.KEYCODE_MEDIA_PLAY -> t.play()
                KeyEvent.KEYCODE_MEDIA_PAUSE -> t.pause()
                else -> if (playing) t.pause() else t.play()
            }
        } else {
            val am = context.getSystemService(AudioManager::class.java)
            val now = SystemClock.uptimeMillis()
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keycode, 0))
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keycode, 0))
            ui.postDelayed({ pickController() }, 600)
        }
    }

    private fun onTick() {
        val now = System.currentTimeMillis()
        val minute = now / 60_000
        if (minute != lastMinute) {
            lastMinute = minute
            val h24 = prefs.getBoolean(EssaLauncher.KEY_CLOCK24, true)
            clock.text = SimpleDateFormat(if (h24) "HH:mm" else "h:mm", Locale.getDefault()).format(Date(now))
            date.text = SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(Date(now))
        }
        val ready = actions.aaReady
        if (ready != shownAa) {
            shownAa = ready
            aaState.text = if (ready) "Android Auto ready" else "Android Auto connecting…"
            aaDot.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (ready) READY else MUTED) }
        }
        if (controller?.playbackState?.state == PlaybackState.STATE_PLAYING) updateProgress()
    }

    // --- мелочи вида ---

    private fun iconButton(kind: Int, fg: Int, bg: Int, sizeDp: Int, radius: Float, click: () -> Unit): FrameLayout {
        val f = FrameLayout(context)
        tappable(f, bg, radius, click)
        f.addView(IconView(context, kind, fg), FrameLayout.LayoutParams(dp(sizeDp * 28 / 62), dp(sizeDp * 28 / 62), Gravity.CENTER))
        return f
    }

    private fun label(s: String, sizeDp: Float, color: Int, family: String? = null) = TextView(context).apply {
        text = s
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, sizeDp)
        setTextColor(color)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        includeFontPadding = false
        if (family != null) typeface = Typeface.create(family, Typeface.NORMAL)
    }

    private fun tappable(v: View, color: Int, radiusDp: Float, click: () -> Unit) {
        v.background = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), round(color, radiusDp), null)
        v.isClickable = true
        v.setOnClickListener { click() }
    }

    private fun round(color: Int, radiusDp: Float) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    private fun card(color: Int, radiusDp: Float) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
        setStroke(dp(1), LINE)
    }

    private fun roundOutline(radiusDp: Float) = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setRoundRect(0, 0, view.width, view.height, dp(radiusDp).toFloat())
        }
    }

    private fun dp(v: Int): Int = (v * context.resources.displayMetrics.density + 0.5f).toInt()
    private fun dp(v: Float): Int = (v * context.resources.displayMetrics.density + 0.5f).toInt()

    private fun fmt(ms: Long): String {
        val s = ms / 1000
        return if (s >= 3600) String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) else String.format(Locale.US, "%d:%02d", s / 60, s % 60)
    }

    /** Полоса трека: тонкая линия, заливка акцентом, белая точка. */
    private inner class ProgressLine(context: Context) : View(context) {
        var color = ACCENTS[0]
        var fraction = 0f
            set(v) {
                val c = v.coerceIn(0f, 1f)
                if (c != field) {
                    field = c
                    invalidate()
                }
            }
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        var onSeek: ((Float) -> Unit)? = null
        var dragging = false
            private set

        private fun at(x: Float): Float {
            val r = dp(9).toFloat()
            return ((x - r) / (width - 2 * r).coerceAtLeast(1f)).coerceIn(0f, 1f)
        }

        override fun onTouchEvent(e: android.view.MotionEvent): Boolean {
            when (e.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    dragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                    fraction = at(e.x)
                }
                android.view.MotionEvent.ACTION_MOVE -> if (dragging) fraction = at(e.x)
                android.view.MotionEvent.ACTION_UP -> if (dragging) {
                    dragging = false
                    fraction = at(e.x)
                    onSeek?.invoke(fraction)
                }
                android.view.MotionEvent.ACTION_CANCEL -> dragging = false
            }
            return true
        }

        override fun onDraw(canvas: Canvas) {
            val h = height / 2f
            val r = dp(9).toFloat()
            val left = r
            val right = width - r
            val x = left + (right - left) * fraction
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = dp(4).toFloat()
            p.color = TRACK
            canvas.drawLine(left, h, right, h, p)
            p.color = color
            canvas.drawLine(left, h, x, h, p)
            p.color = TEXT
            canvas.drawCircle(x, h, r, p)
        }
    }

    companion object {
        val BG = 0xFF0D0E10.toInt()
        val PLAYER = 0xFF16171A.toInt()
        val SURFACE = 0xFF18191C.toInt()
        val BUTTON = 0xFF24262A.toInt()
        val LINE = 0xFF26282C.toInt()
        val TRACK = 0xFF2A2C30.toInt()
        val TEXT = 0xFFE6E8EB.toInt()
        val MUTED_HI = 0xFFA2A7AF.toInt()
        val MUTED = 0xFF8B9099.toInt()
        val WAZE = 0xFF8FD3FF.toInt()
        val READY = 0xFF7FE08A.toInt()
        val ACCENTS = intArrayOf(0xFF7FD1C2.toInt(), 0xFF8FB8FF.toInt(), 0xFFF2C66D.toInt(), 0xFFFF8A7A.toInt(), 0xFFB79CFF.toInt())
    }
}

/** Значки лаунчера линиями в квадрате 24x24, как на макете. */
class IconView(context: Context, kind: Int, private val color: Int) : View(context) {
    var kind: Int = kind
        set(v) {
            if (v != field) {
                field = v
                invalidate()
            }
        }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val path = Path()

    override fun onDraw(canvas: Canvas) {
        val s = minOf(width, height) / 24f
        canvas.save()
        canvas.translate((width - 24 * s) / 2, (height - 24 * s) / 2)
        canvas.scale(s, s)
        stroke.color = color
        fill.color = color
        stroke.strokeWidth = 1.8f
        path.reset()
        when (kind) {
            AA -> {
                stroke.strokeWidth = 2f
                path.moveTo(12f, 3f); path.lineTo(19.5f, 20f); path.lineTo(12f, 15.5f); path.lineTo(4.5f, 20f); path.close()
                canvas.drawPath(path, stroke)
            }
            WAZE -> {
                stroke.strokeWidth = 1.6f
                path.moveTo(5f, 15.5f)
                path.cubicTo(3.5f, 14.6f, 3f, 13f, 3f, 11.5f)
                path.cubicTo(3f, 7f, 7f, 4f, 12f, 4f)
                path.cubicTo(17f, 4f, 21f, 7f, 21f, 11.5f)
                path.cubicTo(21f, 15.5f, 17.7f, 18f, 13.5f, 18f)
                path.lineTo(10f, 18f)
                canvas.drawPath(path, stroke)
                canvas.drawCircle(7.5f, 18f, 1.6f, stroke)
                canvas.drawCircle(15f, 18.2f, 1.6f, stroke)
                canvas.drawCircle(10f, 10f, 0.8f, fill)
                canvas.drawCircle(14.5f, 10f, 0.8f, fill)
                path.reset()
                path.moveTo(10f, 13f); path.quadTo(12.25f, 14.5f, 14.5f, 13f)
                canvas.drawPath(path, stroke)
            }
            GEAR -> {
                canvas.drawCircle(12f, 12f, 3.2f, stroke)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    val c = Math.cos(a).toFloat()
                    val sn = Math.sin(a).toFloat()
                    canvas.drawLine(12 + c * 6.2f, 12 + sn * 6.2f, 12 + c * 9f, 12 + sn * 9f, stroke)
                }
            }
            PLAY -> {
                path.moveTo(7f, 4f); path.lineTo(20f, 12f); path.lineTo(7f, 20f); path.close()
                canvas.drawPath(path, fill)
            }
            PAUSE -> {
                canvas.drawRect(6f, 5f, 10f, 19f, fill)
                canvas.drawRect(14f, 5f, 18f, 19f, fill)
            }
            PREV -> {
                path.moveTo(18f, 5f); path.lineTo(8f, 12f); path.lineTo(18f, 19f); path.close()
                canvas.drawPath(path, fill)
                stroke.strokeWidth = 2.4f
                canvas.drawLine(6f, 5f, 6f, 19f, stroke)
            }
            NEXT -> {
                path.moveTo(6f, 5f); path.lineTo(16f, 12f); path.lineTo(6f, 19f); path.close()
                canvas.drawPath(path, fill)
                stroke.strokeWidth = 2.4f
                canvas.drawLine(18f, 5f, 18f, 19f, stroke)
            }
            NOTE -> {
                stroke.strokeWidth = 1f
                path.moveTo(9f, 18f); path.lineTo(9f, 5f); path.lineTo(21f, 3f); path.lineTo(21f, 16f)
                canvas.drawPath(path, stroke)
                canvas.drawCircle(6f, 18f, 3f, stroke)
                canvas.drawCircle(18f, 16f, 3f, stroke)
            }
            BACK -> {
                stroke.strokeWidth = 2f
                path.moveTo(15f, 5f); path.lineTo(8f, 12f); path.lineTo(15f, 19f)
                canvas.drawPath(path, stroke)
            }
        }
        canvas.restore()
    }

    companion object {
        const val AA = 0
        const val WAZE = 1
        const val GEAR = 2
        const val PLAY = 3
        const val PAUSE = 4
        const val PREV = 5
        const val NEXT = 6
        const val NOTE = 7
        const val BACK = 8
    }
}
