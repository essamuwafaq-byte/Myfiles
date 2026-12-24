package com.yegorkapomidorka.headswap.essa

import android.app.Presentation
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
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
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.TextUtils
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.yegorkapomidorka.headswap.AppLog
import com.yegorkapomidorka.headswap.notify.HeadswapNotificationListener
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Essa: экран лаунчера «L2» (макет на холсте Headswap launcher). Слева узкая рейка (Android Auto, Waze, настройки),
 * в центре большой плеер телефона со строкой текста песни, поиском и «Далее в очереди», справа часы с кнопками
 * «Домой/На работу» или подсказки Waze (карточка или половина экрана; «На весь экран» - Waze в Android Auto).
 * Только View-код (Presentation без Activity), размеры в dp = px макета 1920x720.
 * Перерисовка только по делу: часы раз в минуту, полоса трека и строка текста раз в секунду и только пока играет.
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

    private lateinit var root: FrameLayout
    private lateinit var content: FrameLayout
    private lateinit var homeView: View
    private var settingsView: View? = null
    private var overlay: View? = null

    // плеер
    private lateinit var playerCard: LinearLayout
    private lateinit var artBox: FrameLayout
    private lateinit var art: ImageView
    private lateinit var artNote: IconView
    private lateinit var status: TextView
    private lateinit var title: TextView
    private lateinit var artist: TextView
    private lateinit var lyric: TextView
    private lateinit var playIcon: IconView
    private lateinit var progress: ProgressLine
    private lateinit var timeAt: TextView
    private lateinit var timeLeft: TextView
    // справа и сверху
    private lateinit var clockBar: View
    private lateinit var barTime: TextView
    private lateinit var barDate: TextView
    private lateinit var rightPanel: FrameLayout
    private lateinit var clockCard: View
    private lateinit var clockFace: FrameLayout
    private lateinit var date: TextView
    private lateinit var aaState: TextView
    private lateinit var aaDot: View
    private lateinit var aaBtn: FrameLayout
    private lateinit var navPanel: View
    private lateinit var navIcon: ImageView
    private lateinit var navArrow: IconView
    private lateinit var navTitle: TextView
    private lateinit var navText: TextView
    private lateinit var navSub: TextView
    private lateinit var navSizeBtn: TextView
    private lateinit var mapCard: FrameLayout
    private lateinit var map: MapView
    private lateinit var mapNav: View
    private lateinit var mapNavIcon: ImageView
    private lateinit var mapNavArrow: IconView
    private lateinit var mapNavTitle: TextView
    private lateinit var mapNavText: TextView
    private lateinit var mapNavSub: TextView
    private lateinit var mapHint: TextView
    private lateinit var mapSizeBtn: TextView
    private var onLauncher = true
    private lateinit var weatherRow: View
    private lateinit var weatherIcon: IconView
    private lateinit var weatherTemp: TextView
    private lateinit var weatherText: TextView
    private lateinit var weatherHl: TextView
    private var mapMode = false
    private lateinit var toast: TextView

    private var controller: MediaController? = null
    private var lastArt: Bitmap? = null
    private var lastMinute = -1L
    private lateinit var phoneTemp: TextView
    private var lastTempAt = 0L
    private var shownSecond = -1L
    private var shownAa: Boolean? = null
    private var durationMs = 0L
    private var lyricKey = ""
    private var lyricLines: List<Lyrics.Line> = emptyList()
    private var metaLyric: String? = null
    private var navHidden = false
    private var navShown = false
    private var recognizer: SpeechRecognizer? = null
    private var queryView: TextView? = null
    private var query = StringBuilder()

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

    /**
     * Пульс: на статичном экране VirtualDisplay не даёт кадров, а энкодер qti не повторяет последний (repeat-previous не
     * работает с этим входом) - видео в ГУ замирает, через 30 с сторож рвёт сессию (лог 22.12 17:21). Точка 2x2 в углу
     * меняет цвет на неразличимый 5 раз в секунду: кадр крошечный, поток живой. Только пока лаунчер на экране.
     */
    private lateinit var pulseDot: View
    private var pulseOn = false
    private val pulse = object : Runnable {
        override fun run() {
            pulseOn = !pulseOn
            pulseDot.setBackgroundColor(if (pulseOn) PULSE_A else PULSE_B)
            ui.postDelayed(this, PULSE_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window?.addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
        window?.setBackgroundDrawable(ColorDrawable(BG))
        val outer = FrameLayout(context).apply { setBackgroundColor(BG) }
        root = FrameLayout(context)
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
        pulseDot = View(context).apply { setBackgroundColor(PULSE_A) }
        outer.addView(pulseDot, FrameLayout.LayoutParams(2, 2, Gravity.BOTTOM or Gravity.END))
        setContentView(outer)
        applyAccent()
        ui.postDelayed(pulse, PULSE_MS)
        try {
            context.getSystemService(MediaSessionManager::class.java)
                .addOnActiveSessionsChangedListener(sessionsListener, listenerComponent(), ui)
        } catch (e: Exception) {
            AppLog.i("LAUNCHER: нет доступа к уведомлениям, плеер по медиаклавишам (${e.javaClass.simpleName})", true)
        }
        NavFeed.listener = { refreshNav() }
        pickController()
        applyRightMode()
        onTick()
        ui.postDelayed(tick, 1000)
    }

    override fun onStop() {
        ui.removeCallbacksAndMessages(null)
        stopListening()
        map.stop()
        NavFeed.listener = null
        runCatching { context.getSystemService(MediaSessionManager::class.java).removeOnActiveSessionsChangedListener(sessionsListener) }
        controller?.unregisterCallback(mediaCallback)
        controller = null
        super.onStop()
    }

    /** Surface энкодера сменился: дать дисплею свежий кадр. */
    fun redraw() {
        ui.removeCallbacks(pulse)
        ui.post(pulse)
        window?.decorView?.invalidate()
        content.invalidate()
    }

    fun onScreenChanged(launcher: Boolean, note: String?) {
        onLauncher = launcher
        if (launcher && mapMode) map.start() else map.stop()
        ui.removeCallbacks(pulse)
        if (launcher) ui.postDelayed(pulse, PULSE_MS)
        if (launcher) {
            showHome()
            refreshMusic()
            refreshNav()
            onTick()
        } else {
            stopListening()
        }
        if (note != null) showToast(note)
    }

    /** «Назад» на руле: закрыть верхний слой. */
    fun back() {
        when {
            overlay != null -> closeOverlay()
            settingsView != null -> showHome()
        }
    }

    // --- вид: рейка ---

    private fun buildRail(): View {
        val rail = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL or Gravity.CENTER_VERTICAL
            background = card(SURFACE, 26f)
        }
        aaBtn = iconButton(IconView.AA, BG, accent, 62, 18f) { openAa() }
        rail.addView(aaBtn, LinearLayout.LayoutParams(dp(62), dp(62)).apply { bottomMargin = dp(14) })
        if (false) {   // Essa: без Waze на лаунчере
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

    // --- вид: главный ---

    private fun buildHome(): View {
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val left = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        clockBar = buildClockBar()
        left.addView(clockBar, LinearLayout.LayoutParams(-1, dp(96)).apply { bottomMargin = dp(16) })
        left.addView(buildPlayer(), LinearLayout.LayoutParams(-1, 0, 1f))
        row.addView(left, LinearLayout.LayoutParams(0, -1, 1f).apply { rightMargin = dp(24) })
        rightPanel = FrameLayout(context)
        clockCard = buildClockCard()
        navPanel = buildNavPanel()
        rightPanel.addView(clockCard, FrameLayout.LayoutParams(-1, -1))
        rightPanel.addView(navPanel, FrameLayout.LayoutParams(-1, -1))
        mapCard = buildMapCard()
        rightPanel.addView(mapCard, FrameLayout.LayoutParams(-1, -1))
        row.addView(rightPanel, LinearLayout.LayoutParams(dp(CLOCK_W), -1))
        clockBar.visibility = View.GONE
        return row
    }

    private fun buildClockBar(): View {
        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = card(SURFACE, 24f)
            setPadding(dp(30), 0, dp(30), 0)
        }
        barTime = label("", 54f, TEXT, "sans-serif")
        bar.addView(barTime, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(24) })
        barDate = label("", 18f, MUTED_HI)
        bar.addView(barDate, LinearLayout.LayoutParams(0, -2, 1f))
        return bar
    }

    private fun buildPlayer(): View {
        playerCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            background = card(PLAYER, 30f)
            setPadding(dp(48), 0, dp(48), 0)
        }
        val top = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        artBox = FrameLayout(context).apply {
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
        status = label("NOTHING PLAYING", 16f, accent, "sans-serif-medium").apply { letterSpacing = 0.15f }
        info.addView(status)
        title = label("Play music on your phone", 62f, TEXT, "sans-serif-medium").apply {
            letterSpacing = -0.02f
            maxLines = 2
            setLineSpacing(0f, 0.92f)
        }
        info.addView(title, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        artist = label("", 27f, MUTED_HI)
        info.addView(artist, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        lyric = label("", 24f, LYRIC).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            // строка лирики целиком: до трёх строк, без многоточия
            maxLines = 3
            ellipsize = null
            setLineSpacing(0f, 0.95f)
            visibility = View.GONE
        }
        info.addView(lyric, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        val controls = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        controls.addView(iconButton(IconView.PREV, TEXT, BUTTON, 68, 34f) { mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) },
            LinearLayout.LayoutParams(dp(68), dp(68)).apply { rightMargin = dp(16) })
        val play = FrameLayout(context)
        tappable(play, TEXT, 44f) { mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }
        playIcon = IconView(context, IconView.PLAY, BG)
        play.addView(playIcon, FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER))
        controls.addView(play, LinearLayout.LayoutParams(dp(88), dp(88)).apply { rightMargin = dp(16) })
        controls.addView(iconButton(IconView.NEXT, TEXT, BUTTON, 68, 34f) { mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) },
            LinearLayout.LayoutParams(dp(68), dp(68)).apply { rightMargin = dp(20) })
        controls.addView(View(context).apply { setBackgroundColor(LINE) }, LinearLayout.LayoutParams(dp(1), dp(44)).apply { rightMargin = dp(20) })
        controls.addView(iconButton(IconView.MIC, accent, BUTTON, 60, 30f) { openSearch(listen = true) },
            LinearLayout.LayoutParams(dp(60), dp(60)).apply { rightMargin = dp(12) })
        controls.addView(iconButton(IconView.SEARCH, TEXT, BUTTON, 60, 30f) { openSearch(listen = false) },
            LinearLayout.LayoutParams(dp(60), dp(60)).apply { rightMargin = dp(12) })
        controls.addView(iconButton(IconView.QUEUE, TEXT, BUTTON, 60, 30f) { openQueue() },
            LinearLayout.LayoutParams(dp(60), dp(60)))
        info.addView(controls, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(24) })
        top.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        playerCard.addView(top)

        progress = ProgressLine(context)
        progress.onSeek = { f -> seekTo(f) }
        playerCard.addView(progress, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(21); bottomMargin = dp(-13) })
        val times = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        timeAt = label("", 18f, MUTED_HI)
        timeLeft = label("", 18f, MUTED_HI).apply { gravity = Gravity.END }
        times.addView(timeAt, LinearLayout.LayoutParams(0, -2, 1f))
        times.addView(timeLeft, LinearLayout.LayoutParams(0, -2, 1f))
        playerCard.addView(times, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
        return playerCard
    }

    private fun buildClockCard(): View {
        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = card(SURFACE, 30f)
            setPadding(dp(20), dp(32), dp(20), dp(20))
        }
        clockFace = FrameLayout(context)
        col.addView(clockFace, LinearLayout.LayoutParams(-1, dp(230)))
        date = label("", 30f, MUTED_HI).apply { gravity = Gravity.CENTER }
        col.addView(date, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
        col.addView(View(context), LinearLayout.LayoutParams(1, 0, 1f))
        // погода
        val wx = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            visibility = View.INVISIBLE
        }
        weatherIcon = IconView(context, IconView.W_SUN, 0xFFF2C66D.toInt())
        wx.addView(weatherIcon, LinearLayout.LayoutParams(dp(80), dp(80)).apply { rightMargin = dp(14) })
        weatherTemp = label("", 76f, TEXT, "sans-serif-medium")
        wx.addView(weatherTemp, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(18) })
        val wcol = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        weatherText = label("", 22f, TEXT, "sans-serif-medium")
        wcol.addView(weatherText)
        weatherHl = label("", 18f, MUTED_HI)
        wcol.addView(weatherHl, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(4) })
        wx.addView(wcol)
        weatherRow = wx
        col.addView(wx, LinearLayout.LayoutParams(-1, dp(100)).apply { bottomMargin = dp(10) })
        // температура телефона
        val pt = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        pt.addView(label("PHONE", 16f, MUTED, "sans-serif-medium").apply { letterSpacing = 0.12f },
            LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(14) })
        phoneTemp = label("", 40f, TEXT, "sans-serif-medium")
        pt.addView(phoneTemp)
        col.addView(pt, LinearLayout.LayoutParams(-1, dp(56)).apply { bottomMargin = dp(10) })
        if (false) {
            col.addView(label("GO WITH WAZE", 13f, MUTED).apply { letterSpacing = 0.15f },
                LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8); leftMargin = dp(4) })
            col.addView(tripButton(IconView.HOME, "Home") { actions.openWaze(WAZE_HOME, "Waze: домой") },
                LinearLayout.LayoutParams(-1, dp(64)).apply { bottomMargin = dp(8) })
            col.addView(tripButton(IconView.WORK, "Work") { actions.openWaze(WAZE_WORK, "Waze: на работу") },
                LinearLayout.LayoutParams(-1, dp(64)).apply { bottomMargin = dp(12) })
        }
        val chip = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), 0, dp(18), 0)
        }
        tappable(chip, BUTTON, 18f) { openAa() }
        aaDot = View(context)
        chip.addView(aaDot, LinearLayout.LayoutParams(dp(10), dp(10)).apply { rightMargin = dp(12) })
        aaState = label("", 17f, MUTED_HI)
        chip.addView(aaState, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(chip, LinearLayout.LayoutParams(-1, dp(60)))
        buildClockFace()
        return col
    }

    private fun tripButton(kind: Int, name: String, click: () -> Unit): View {
        val b = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), 0, dp(14), 0)
        }
        tappable(b, BUTTON, 18f) {
            showToast("Waze: $name…")
            click()
        }
        val ic = FrameLayout(context).apply { background = round(0xFF1A2A33.toInt(), 12f) }
        ic.addView(IconView(context, kind, WAZE), FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
        b.addView(ic, LinearLayout.LayoutParams(dp(38), dp(38)).apply { rightMargin = dp(14) })
        b.addView(label(name, 19f, TEXT, "sans-serif-medium"), LinearLayout.LayoutParams(0, -2, 1f))
        return b
    }

    /** Часы по настройке: цифры, стрелки или крупно часы над минутами. */
    private fun buildClockFace() {
        clockFace.removeAllViews()
        when (prefs.getString(EssaLauncher.KEY_CLOCK_STYLE, CLOCK_DIGITAL)) {
            CLOCK_ANALOG -> clockFace.addView(AnalogClock(context), FrameLayout.LayoutParams(dp(320), dp(320), Gravity.CENTER))
            CLOCK_MINIMAL -> clockFace.addView(label("", 140f, TEXT, "sans-serif-medium").apply {
                maxLines = 2
                gravity = Gravity.CENTER
                setLineSpacing(0f, 0.85f)
                tag = CLOCK_MINIMAL
            }, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
            else -> clockFace.addView(label("", 156f, TEXT, "sans-serif-medium").apply {
                gravity = Gravity.CENTER
                letterSpacing = -0.03f
                tag = CLOCK_DIGITAL
            }, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        }
        lastMinute = -1
    }

    private fun buildMapCard(): FrameLayout {
        val box = FrameLayout(context).apply {
            background = card(MapView.BG, 30f)
            clipToOutline = true
            outlineProvider = roundOutline(30f)
            visibility = View.GONE
        }
        map = MapView(context) { accent }
        map.onFix = { mapHint.visibility = View.GONE }
        box.addView(map, FrameLayout.LayoutParams(-1, -1))
        mapHint = label("Finding your location…", 20f, MUTED_HI).apply {
            gravity = Gravity.CENTER
            maxLines = 3
        }
        box.addView(mapHint, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER).apply { leftMargin = dp(30); rightMargin = dp(30) })
        // Waze: следующий манёвр поверх карты
        val nav = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = round(0xF0151A20.toInt(), 22f)
            setPadding(dp(16), dp(14), dp(22), dp(14))
            visibility = View.GONE
        }
        val iconBox = FrameLayout(context).apply { background = round(0xFF22303B.toInt(), 16f) }
        mapNavArrow = IconView(context, IconView.TURN, WAZE)
        iconBox.addView(mapNavArrow, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER))
        mapNavIcon = ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_CENTER; visibility = View.GONE }
        iconBox.addView(mapNavIcon, FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER))
        nav.addView(iconBox, LinearLayout.LayoutParams(dp(76), dp(76)).apply { rightMargin = dp(16) })
        val texts = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        mapNavTitle = label("", 28f, TEXT, "sans-serif-medium").apply { maxLines = 2 }
        texts.addView(mapNavTitle)
        mapNavText = label("", 18f, MUTED_HI)
        texts.addView(mapNavText, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
        mapNavSub = label("", 18f, READY, "sans-serif-medium")
        texts.addView(mapNavSub, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
        nav.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        val close = FrameLayout(context)
        tappable(close, BUTTON, 22f) {
            navHidden = true
            refreshNav()
        }
        close.addView(IconView(context, IconView.CLOSE, MUTED_HI), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
        nav.addView(close, LinearLayout.LayoutParams(dp(44), dp(44)).apply { leftMargin = dp(10) })
        mapNav = nav
        box.addView(nav, FrameLayout.LayoutParams(-1, -2, Gravity.TOP).apply { setMargins(dp(16), dp(16), dp(16), 0) })
        // низ: домой/работа (Waze), размер, масштаб
        val bottom = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        if (actions.wazeInstalled) {
            bottom.addView(mapPill("Home") { showToast("Waze: Home…"); actions.openWaze(WAZE_HOME, "Waze: домой") },
                LinearLayout.LayoutParams(-2, dp(56)).apply { rightMargin = dp(10) })
            bottom.addView(mapPill("Work") { showToast("Waze: Work…"); actions.openWaze(WAZE_WORK, "Waze: на работу") },
                LinearLayout.LayoutParams(-2, dp(56)).apply { rightMargin = dp(10) })
        }
        bottom.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        mapSizeBtn = mapPill("Half") { toggleNavSize() }
        bottom.addView(mapSizeBtn, LinearLayout.LayoutParams(-2, dp(56)).apply { rightMargin = dp(10) })
        bottom.addView(mapPill("−") { map.zoomBy(-1) }, LinearLayout.LayoutParams(dp(56), dp(56)).apply { rightMargin = dp(10) })
        bottom.addView(mapPill("+") { map.zoomBy(1) }, LinearLayout.LayoutParams(dp(56), dp(56)))
        box.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(dp(16), 0, dp(16), dp(16)) })
        return box
    }

    private fun mapPill(text: String, click: () -> Unit): TextView = label(text, 19f, TEXT, "sans-serif-medium").apply {
        gravity = Gravity.CENTER
        setPadding(dp(18), 0, dp(18), 0)
        tappable(this, 0xE6202226.toInt(), 28f, click)
    }

    /** Карта справа: включена в настройках и есть разрешение на место. Иначе часы (и карточка Waze без карты). */
    private fun applyRightMode() {
        val want = false   // Essa: без карты, только музыка и часы
        mapMode = want
        val bg = context.checkSelfPermission(android.Manifest.permission.ACCESS_BACKGROUND_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        mapHint.text = if (map.permitted() && bg) "Finding your location…" else
            "Allow location “All the time” for Headswap on your phone to see the map"
        mapHint.visibility = if (map.hasFix && map.permitted()) View.GONE else View.VISIBLE
        if (mapMode && onLauncher) map.start() else map.stop()
        navShown = !navShown   // заставить refreshNav перестроить вид
        refreshNav(force = true)
    }

    private fun buildNavPanel(): View {
        val box = FrameLayout(context).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF1A2530.toInt(), 0xFF14181D.toInt())).apply {
                cornerRadius = dp(30).toFloat()
                setStroke(dp(1), LINE)
            }
            visibility = View.GONE
        }
        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(28), dp(28), dp(28), dp(24))
        }
        val head = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val iconBox = FrameLayout(context).apply { background = round(0xFF22303B.toInt(), 22f) }
        navArrow = IconView(context, IconView.TURN, WAZE)
        iconBox.addView(navArrow, FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER))
        navIcon = ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_CENTER; visibility = View.GONE }
        iconBox.addView(navIcon, FrameLayout.LayoutParams(dp(96), dp(96), Gravity.CENTER))
        head.addView(iconBox, LinearLayout.LayoutParams(dp(120), dp(120)).apply { rightMargin = dp(24) })
        val texts = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        navTitle = label("", 36f, TEXT, "sans-serif-medium").apply { maxLines = 2 }
        texts.addView(navTitle)
        navText = label("", 22f, MUTED_HI).apply { maxLines = 2 }
        texts.addView(navText, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        head.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(head)
        col.addView(View(context), LinearLayout.LayoutParams(1, 0, 1f))
        val bottom = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        navSub = label("", 24f, READY, "sans-serif-medium").apply {
            background = round(0xE60D0E10.toInt(), 18f)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), 0, dp(18), 0)
        }
        bottom.addView(navSub, LinearLayout.LayoutParams(0, dp(60), 1f).apply { rightMargin = dp(12) })
        navSizeBtn = pill("Half") { toggleNavSize() }
        bottom.addView(navSizeBtn, LinearLayout.LayoutParams(-2, dp(60)).apply { rightMargin = dp(12) })
        bottom.addView(pill("Full") { actions.openWaze("waze://", "Waze на весь экран") },
            LinearLayout.LayoutParams(-2, dp(60)).apply { rightMargin = dp(12) })
        val close = FrameLayout(context)
        tappable(close, 0xFFE5484D.toInt(), 30f) {
            navHidden = true
            refreshNav()
            showToast("Waze card hidden until the next trip")
        }
        close.addView(IconView(context, IconView.CLOSE, TEXT), FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER))
        bottom.addView(close, LinearLayout.LayoutParams(dp(68), dp(68)))
        col.addView(bottom)
        box.addView(col, FrameLayout.LayoutParams(-1, -1))
        return box
    }

    // --- навигация ---

    private fun refreshNav(force: Boolean = false) {
        val nav: NavFeed.Nav? = null   // Essa: без карточки Waze
        navHidden = false
        val navOn = nav != null && !navHidden
        if (nav != null) {
            val t = nav.title.ifEmpty { "Waze is navigating" }
            navTitle.text = t
            navText.text = nav.text
            navText.visibility = if (nav.text.isEmpty()) View.GONE else View.VISIBLE
            navSub.text = nav.sub
            navSub.visibility = if (nav.sub.isEmpty()) View.INVISIBLE else View.VISIBLE
            navIcon.setImageBitmap(nav.icon)
            navIcon.visibility = if (nav.icon != null) View.VISIBLE else View.GONE
            navArrow.visibility = if (nav.icon != null) View.GONE else View.VISIBLE
            mapNavTitle.text = t
            mapNavText.text = nav.text
            mapNavText.visibility = if (nav.text.isEmpty()) View.GONE else View.VISIBLE
            mapNavSub.text = nav.sub
            mapNavSub.visibility = if (nav.sub.isEmpty()) View.GONE else View.VISIBLE
            mapNavIcon.setImageBitmap(nav.icon)
            mapNavIcon.visibility = if (nav.icon != null) View.VISIBLE else View.GONE
            mapNavArrow.visibility = if (nav.icon != null) View.GONE else View.VISIBLE
        }
        mapNav.visibility = if (navOn) View.VISIBLE else View.GONE
        // справа большая панель: карта (всегда, если включена) или карточка Waze на время маршрута
        val show = mapMode || navOn
        if (!force && show == navShown) return
        navShown = show
        mapCard.visibility = if (mapMode) View.VISIBLE else View.GONE
        navPanel.visibility = if (!mapMode && navOn) View.VISIBLE else View.GONE
        clockCard.visibility = if (show) View.GONE else View.VISIBLE
        clockBar.visibility = if (show) View.VISIBLE else View.GONE
        applyNavSize()
        lastMinute = -1
        onTick()
    }

    private fun applyNavSize() {
        val half = navShown && prefs.getString(EssaLauncher.KEY_NAV_SIZE, NAV_CARD) == NAV_HALF
        val w = when {
            !navShown -> CLOCK_W
            half -> 980
            else -> 640
        }
        (rightPanel.layoutParams as LinearLayout.LayoutParams).width = dp(w)
        rightPanel.requestLayout()
        navSizeBtn.text = if (half) "Card" else "Half"
        mapSizeBtn.text = if (half) "Card" else "Half"
        // в половине экрана плеер уже: обложка и название меньше
        val artSize = if (half) 180 else 248
        (artBox.layoutParams as LinearLayout.LayoutParams).apply { width = dp(artSize); height = dp(artSize); rightMargin = dp(if (half) 28 else 40) }
        artBox.requestLayout()
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, if (half) 40f else 56f)
        playerCard.setPadding(dp(if (half) 32 else 48), 0, dp(if (half) 32 else 48), 0)
    }

    private fun toggleNavSize() {
        val half = prefs.getString(EssaLauncher.KEY_NAV_SIZE, NAV_CARD) == NAV_HALF
        prefs.edit().putString(EssaLauncher.KEY_NAV_SIZE, if (half) NAV_CARD else NAV_HALF).apply()
        applyNavSize()
    }

    // --- настройки ---

    private fun buildSettings(): View {
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = card(PLAYER, 30f)
            setPadding(dp(40), dp(24), dp(40), dp(20))
        }
        val head = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(iconButton(IconView.BACK, TEXT, BUTTON, 56, 28f) { showHome() },
            LinearLayout.LayoutParams(dp(56), dp(56)).apply { rightMargin = dp(20) })
        head.addView(label("Settings", 30f, TEXT, "sans-serif-medium"))
        box.addView(head)

        val rows = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        rows.addView(settingRow("Start screen", listOf(
            "Launcher" to EssaLauncher.START_LAUNCHER, "Android Auto" to EssaLauncher.START_AA, "Last used" to EssaLauncher.START_LAST,
        ), prefs.getString(EssaLauncher.KEY_START, EssaLauncher.START_LAUNCHER)) { v ->
            prefs.edit().putString(EssaLauncher.KEY_START, v).apply()
            showToast("Start screen saved")
        })
        rows.addView(settingRow("Clock style", listOf("Digital" to CLOCK_DIGITAL, "Analog" to CLOCK_ANALOG, "Minimal" to CLOCK_MINIMAL),
            prefs.getString(EssaLauncher.KEY_CLOCK_STYLE, CLOCK_DIGITAL)) { v ->
            prefs.edit().putString(EssaLauncher.KEY_CLOCK_STYLE, v).apply()
            buildClockFace()
            onTick()
        })
        rows.addView(settingRow("Clock", listOf("24-hour" to "24", "12-hour" to "12"),
            if (prefs.getBoolean(EssaLauncher.KEY_CLOCK24, true)) "24" else "12") { v ->
            prefs.edit().putBoolean(EssaLauncher.KEY_CLOCK24, v == "24").apply()
            lastMinute = -1
            onTick()
        })
        val accentRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        accentRow.addView(label("Accent colour", 22f, TEXT), LinearLayout.LayoutParams(0, -2, 1f))
        for (c in ACCENTS) {
            val sw = View(context)
            sw.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(c)
                if (c == accent) setStroke(dp(4), TEXT)
            }
            sw.setOnClickListener {
                accent = c
                prefs.edit().putInt(EssaLauncher.KEY_ACCENT, c).apply()
                applyAccent()
                rebuildSettings()
            }
            accentRow.addView(sw, LinearLayout.LayoutParams(dp(60), dp(60)).apply { leftMargin = dp(16) })
        }
        rows.addView(accentRow, LinearLayout.LayoutParams(-1, dp(84)))
        val scroll = ScrollView(context).apply { isVerticalScrollBarEnabled = false }
        scroll.addView(rows)
        box.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(8) })
        box.addView(label("Tip: in Android Auto, tap the top-left corner (or Exit) to come back here.", 16f, MUTED))
        return box
    }

    private fun settingRow(name: String, options: List<Pair<String, String>>, selected: String?, pick: (String) -> Unit): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(84)
        }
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
                setPadding(dp(24), 0, dp(24), 0)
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
        closeOverlay()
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
        closeOverlay()
        if (settingsView == null && homeView.parent === content) return
        settingsView = null
        content.removeAllViews()
        content.addView(homeView, FrameLayout.LayoutParams(-1, -1))
    }

    private fun applyAccent() {
        status.setTextColor(accent)
        progress.color = accent
        tappable(aaBtn, accent, 18f) { openAa() }
        progress.invalidate()
    }

    private fun showToast(text: String) {
        toast.text = text
        toast.visibility = View.VISIBLE
        toast.bringToFront()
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

    // --- слои: поиск и очередь ---

    private fun showOverlay(v: View) {
        closeOverlay()
        overlay = v
        root.addView(v, FrameLayout.LayoutParams(-1, -1))
        toast.bringToFront()
    }

    private fun closeOverlay() {
        stopListening()
        overlay?.let { root.removeView(it) }
        overlay = null
        queryView = null
    }

    private fun overlayBox(titleText: String): Pair<LinearLayout, LinearLayout> {
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BG)
            setPadding(dp(24), dp(24), dp(24), dp(24))
            isClickable = true
        }
        val head = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(iconButton(IconView.BACK, TEXT, BUTTON, 68, 34f) { closeOverlay() },
            LinearLayout.LayoutParams(dp(68), dp(68)).apply { rightMargin = dp(20) })
        head.addView(label(titleText, 30f, TEXT, "sans-serif-medium"), LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(24) })
        box.addView(head, LinearLayout.LayoutParams(-1, dp(64)))
        return box to head
    }

    private fun openSearch(listen: Boolean) {
        val (box, head) = overlayBox("Play a song")
        query = StringBuilder()
        val field = label("", 26f, TEXT).apply {
            background = round(SURFACE, 30f)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(26), 0, dp(26), 0)
            hint = "Say or type a song, artist or playlist"
            setHintTextColor(MUTED)
        }
        queryView = field
        head.addView(field, LinearLayout.LayoutParams(0, dp(60), 1f).apply { rightMargin = dp(12) })
        head.addView(iconButton(IconView.MIC, BG, accent, 60, 30f) { startListening() }, LinearLayout.LayoutParams(dp(68), dp(68)))
        val chips = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        for (q in QUICK) chips.addView(pill(q) { playSearch(q) }, LinearLayout.LayoutParams(-2, dp(56)).apply { rightMargin = dp(12) })
        box.addView(chips, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
        box.addView(Keyboard(context, accent) { key ->
            when (key) {
                Keyboard.DEL -> if (query.isNotEmpty()) query.setLength(query.length - 1)
                Keyboard.GO -> playSearch(query.toString())
                else -> query.append(key)
            }
            field.text = query
        }, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(16) })
        showOverlay(box)
        if (listen) startListening()
    }

    private fun startListening() {
        stopListening()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            showToast("Voice isn't available — type instead")
            return
        }
        val r = try {
            SpeechRecognizer.createSpeechRecognizer(context)
        } catch (e: Exception) {
            showToast("Voice isn't available — type instead")
            return
        }
        recognizer = r
        queryView?.text = "Listening…"
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onPartialResults(partial: Bundle?) {
                partial?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { queryView?.text = it }
            }
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                stopListening()
                if (text.isNullOrBlank()) {
                    queryView?.text = query
                    showToast("Didn't catch that — try again or type")
                } else {
                    query = StringBuilder(text)
                    queryView?.text = text
                    playSearch(text)
                }
            }
            override fun onError(error: Int) {
                AppLog.i("LAUNCHER голос: ошибка $error", false)
                stopListening()
                queryView?.text = query
                showToast("Didn't catch that — try again or type")
            }
        })
        try {
            r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1))
        } catch (e: Exception) {
            stopListening()
            showToast("Voice isn't available — type instead")
        }
    }

    private fun stopListening() {
        val r = recognizer ?: return
        recognizer = null
        runCatching { r.cancel() }
        runCatching { r.destroy() }
    }

    /** Песня/плейлист по словам - плееру (YouTube Music) через playFromSearch, как голос Android Auto. */
    private fun playSearch(q: String) {
        val text = q.trim()
        if (text.isEmpty()) return
        val c = musicController()
        if (c == null) {
            showToast("Open YouTube Music on your phone once, then try again")
            return
        }
        try {
            c.transportControls.playFromSearch(text, Bundle())
            AppLog.i("LAUNCHER поиск песни -> ${c.packageName}", true)
            showToast("Playing “$text”")
            closeOverlay()
            ui.postDelayed({ pickController() }, 1500)
        } catch (e: Exception) {
            showToast("The player didn't accept the search")
        }
    }

    private fun musicController(): MediaController? {
        val list = sessions()
        return list.firstOrNull { it.packageName.contains("youtube.music") || appLabel(it.packageName).contains("Music", true) }
            ?: controller ?: list.firstOrNull()
    }

    private fun openQueue() {
        val (box, _) = overlayBox("Up next")
        val c = controller
        val queue = c?.queue.orEmpty()
        if (c == null || queue.isEmpty()) {
            box.addView(label(if (c == null) "Nothing is playing." else "This player doesn't share its queue.", 22f, MUTED_HI),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(30); leftMargin = dp(8) })
            showOverlay(box)
            return
        }
        val active = c.playbackState?.activeQueueItemId ?: -1L
        val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        var activeRow: View? = null
        for ((n, item) in queue.withIndex()) {
            val d = item.description
            val on = item.queueId == active
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), 0, dp(16), 0)
            }
            tappable(row, if (on) SURFACE else BG, 16f) {
                c.transportControls.skipToQueueItem(item.queueId)
                closeOverlay()
                ui.postDelayed({ refreshMusic() }, 500)
            }
            row.addView(label("${n + 1}", 17f, MUTED).apply { gravity = Gravity.END }, LinearLayout.LayoutParams(dp(36), -2).apply { rightMargin = dp(16) })
            val img = ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = round(BUTTON, 10f)
                clipToOutline = true
                outlineProvider = roundOutline(10f)
                d.iconBitmap?.let { setImageBitmap(it) }
            }
            row.addView(img, LinearLayout.LayoutParams(dp(56), dp(56)).apply { rightMargin = dp(16) })
            val texts = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            texts.addView(label(d.title?.toString() ?: "", 21f, if (on) accent else TEXT, "sans-serif-medium"))
            texts.addView(label(d.subtitle?.toString() ?: "", 15f, MUTED), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(3) })
            row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
            list.addView(row, LinearLayout.LayoutParams(-1, dp(76)).apply { bottomMargin = dp(4) })
            if (on) activeRow = row
        }
        val scroll = ScrollView(context).apply { isVerticalScrollBarEnabled = false }
        scroll.addView(list)
        box.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(16) })
        showOverlay(box)
        activeRow?.let { r -> scroll.post { scroll.scrollTo(0, maxOf(0, r.top - dp(80))) } }
    }

    // --- музыка ---

    private fun listenerComponent() = ComponentName(context, HeadswapNotificationListener::class.java)

    private fun sessions(): List<MediaController> = try {
        context.getSystemService(MediaSessionManager::class.java).getActiveSessions(listenerComponent())
            .filter { it.packageName != context.packageName }
    } catch (_: Exception) {
        emptyList()
    }

    private fun pickController() {
        val list = sessions()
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
            lyricLines = emptyList()
            lyric.visibility = View.GONE
            shownSecond = -1
            return
        }
        val md = c.metadata
        val playing = c.playbackState?.state == PlaybackState.STATE_PLAYING
        val app = appLabel(c.packageName).uppercase(Locale.getDefault())
        status.text = (if (playing) "NOW PLAYING" else "PAUSED") + if (app.isNotEmpty()) " · $app" else ""
        val t = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: "Unknown"
        val a = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
        // YT Music (Morphe) с «текстом в уведомлении»: в TITLE текущая строка песни,
        // в ARTIST «Песня - Исполнитель». Разбираем обратно, строку показываем как лирику.
        var song = t
        var who = a
        metaLyric = null
        val dash = a.lastIndexOf(" - ")
        if (dash > 0 && dash < a.length - 3) {
            val s0 = a.substring(0, dash).trim()
            if (!t.equals(s0, ignoreCase = true)) {
                song = s0
                who = a.substring(dash + 3).trim()
                metaLyric = t
            }
        }
        if (title.text.toString() != song) title.text = song
        if (artist.text.toString() != who) artist.text = who
        setArt(md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART))
        playIcon.kind = if (playing) IconView.PAUSE else IconView.PLAY
        val key = "$who|$song"
        if (key != lyricKey && song != "Unknown") {
            lyricKey = key
            lyricLines = emptyList()
            lyric.visibility = View.GONE
            Lyrics.load(song, who, md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L) { k, lines ->
                if (k == lyricKey) {
                    lyricLines = lines
                    shownSecond = -1
                    updateProgress()
                }
            }
        }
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
        pos = if (dur > 0) pos.coerceIn(0, dur) else pos.coerceAtLeast(0)
        durationMs = dur
        if (progress.dragging) return
        val sec = pos / 1000
        if (sec == shownSecond) return
        shownSecond = sec
        progress.fraction = if (dur > 0) pos.toFloat() / dur else 0f
        timeAt.text = fmt(pos)
        timeLeft.text = if (dur > 0) "-" + fmt(dur - pos) else ""
        val line = metaLyric ?: Lyrics.at(lyricLines, pos + 300)
        if (line == null) {
            if (lyric.visibility != View.GONE) lyric.visibility = View.GONE
        } else {
            val shown = "♪ $line"
            if (lyric.text.toString() != shown) lyric.text = shown
            if (lyric.visibility != View.VISIBLE) lyric.visibility = View.VISIBLE
        }
    }

    /** Полоса трека: касание/перетаскивание - перемотка, если плеер умеет. */
    private fun seekTo(f: Float) {
        val c = controller ?: return
        val dur = durationMs
        val canSeek = (c.playbackState?.actions ?: 0L) and PlaybackState.ACTION_SEEK_TO != 0L
        if (dur <= 0 || !canSeek) {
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

    private var lastWeatherMinute = -1L

    private fun showWeather() {
        val w = Weather.current ?: return
        weatherRow.visibility = View.VISIBLE
        weatherTemp.text = "${w.temp}°"
        weatherText.text = w.text
        weatherHl.text = "H ${w.high}°  L ${w.low}°"
        weatherIcon.kind = when (w.kind) {
            0 -> if (w.day) IconView.W_SUN else IconView.W_MOON
            1 -> IconView.W_PARTLY
            2 -> IconView.W_CLOUD
            3 -> IconView.W_RAIN
            4 -> IconView.W_STORM
            else -> IconView.W_FOG
        }
    }

    /** Температура батареи телефона: липкий ACTION_BATTERY_CHANGED, без приёмника. */
    private fun showPhoneTemp() {
        val b = try {
            context.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Exception) { null }
        val t10 = b?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        if (t10 == Int.MIN_VALUE) { phoneTemp.text = "—"; return }
        val c = t10 / 10
        val s = "$c°C"
        if (phoneTemp.text.toString() != s) phoneTemp.text = s
        phoneTemp.setTextColor(when {
            c >= 45 -> 0xFFFF6B5E.toInt()
            c >= 40 -> 0xFFF2C66D.toInt()
            else -> TEXT
        })
    }

    private fun onTick() {
        val now = System.currentTimeMillis()
        val minute = now / 60_000
        if (minute != lastMinute) {
            lastMinute = minute
            val h24 = prefs.getBoolean(EssaLauncher.KEY_CLOCK24, true)
            val time = SimpleDateFormat(if (h24) "HH:mm" else "h:mm", Locale.getDefault()).format(Date(now))
            val day = SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(Date(now))
            date.text = day
            barTime.text = time
            barDate.text = day
            val face = clockFace.getChildAt(0)
            when {
                face is AnalogClock -> face.invalidate()
                face is TextView && face.tag == CLOCK_MINIMAL -> face.text =
                    SimpleDateFormat(if (h24) "HH\nmm" else "h\nmm", Locale.getDefault()).format(Date(now))
                face is TextView -> face.text = time
            }
        }
        if (minute != lastWeatherMinute) {
            lastWeatherMinute = minute
            showWeather()
            Weather.refresh(context) { showWeather() }
        }
        if (now - lastTempAt >= 15_000) {
            lastTempAt = now
            showPhoneTemp()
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

    private fun pill(text: String, click: () -> Unit): TextView = label(text, 19f, TEXT, "sans-serif-medium").apply {
        gravity = Gravity.CENTER
        setPadding(dp(22), 0, dp(22), 0)
        tappable(this, BUTTON, 28f, click)
    }

    private fun label(s: String, sizeDp: Float, color: Int, family: String? = null) = TextView(context).apply {
        text = s
        // ГУ 10" при 1920x720: мелкий текст не читается с водительского места
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, if (sizeDp < 40f) sizeDp * 1.3f else sizeDp)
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
        return if (s >= 3600) String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
        else String.format(Locale.US, "%d:%02d", s / 60, s % 60)
    }

    /** Полоса трека: тонкая линия, заливка акцентом, белая точка; касание - перемотка. */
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

        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                    fraction = at(e.x)
                }
                MotionEvent.ACTION_MOVE -> if (dragging) fraction = at(e.x)
                MotionEvent.ACTION_UP -> if (dragging) {
                    dragging = false
                    fraction = at(e.x)
                    onSeek?.invoke(fraction)
                }
                MotionEvent.ACTION_CANCEL -> dragging = false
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

    /** Часы со стрелками: перерисовка раз в минуту (вызывает onTick). */
    private inner class AnalogClock(context: Context) : View(context) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; style = Paint.Style.STROKE }

        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val r = minOf(cx, cy) - dp(2)
            p.style = Paint.Style.STROKE
            p.color = LINE
            p.strokeWidth = dp(2).toFloat()
            canvas.drawCircle(cx, cy, r, p)
            p.color = MUTED
            for (i in 0 until 12) {
                val a = Math.toRadians(i * 30.0)
                val o = r - dp(6)
                val inner = r - dp(if (i % 3 == 0) 18 else 12)
                canvas.drawLine(cx + (Math.sin(a) * inner).toFloat(), cy - (Math.cos(a) * inner).toFloat(),
                    cx + (Math.sin(a) * o).toFloat(), cy - (Math.cos(a) * o).toFloat(), p)
            }
            val cal = Calendar.getInstance()
            val m = cal.get(Calendar.MINUTE)
            val h = cal.get(Calendar.HOUR) + m / 60f
            p.color = TEXT
            p.strokeWidth = dp(6).toFloat()
            val ha = Math.toRadians(h * 30.0)
            canvas.drawLine(cx, cy, cx + (Math.sin(ha) * r * 0.5).toFloat(), cy - (Math.cos(ha) * r * 0.5).toFloat(), p)
            p.strokeWidth = dp(3).toFloat()
            val ma = Math.toRadians(m * 6.0)
            canvas.drawLine(cx, cy, cx + (Math.sin(ma) * r * 0.78).toFloat(), cy - (Math.cos(ma) * r * 0.78).toFloat(), p)
            p.style = Paint.Style.FILL
            p.color = accent
            canvas.drawCircle(cx, cy, dp(6).toFloat(), p)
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
        val LYRIC = 0xFFC9CDD3.toInt()
        val WAZE = 0xFF8FD3FF.toInt()
        val READY = 0xFF7FE08A.toInt()
        val ACCENTS = intArrayOf(0xFF7FD1C2.toInt(), 0xFF8FB8FF.toInt(), 0xFFF2C66D.toInt(), 0xFFFF8A7A.toInt(), 0xFFB79CFF.toInt())
        const val CLOCK_DIGITAL = "digital"
        const val CLOCK_ANALOG = "analog"
        const val CLOCK_MINIMAL = "minimal"
        const val NAV_CARD = "card"
        const val NAV_HALF = "half"
        const val RIGHT_MAP = "map"
        const val RIGHT_CLOCK = "clock"
        /** ширина карточки часов (dp макета 1920x720): часы крупно, плеер всё ещё главный */
        const val CLOCK_W = 540
        const val PULSE_MS = 200L
        val PULSE_A = 0xFF0D0E10.toInt()
        val PULSE_B = 0xFF0E0F11.toInt()
        const val WAZE_HOME = "https://waze.com/ul?favorite=home&navigate=yes"
        const val WAZE_WORK = "https://waze.com/ul?favorite=work&navigate=yes"
        val QUICK = listOf("My likes", "My supermix", "Discover mix", "Replay mix")
    }
}

/** Клавиатура лаунчера: система показала бы свою на телефоне, а не на экране машины. */
class Keyboard(context: Context, accent: Int, private val onKey: (String) -> Unit) : LinearLayout(context) {
    init {
        orientation = VERTICAL
        val rows = listOf("1234567890", "qwertyuiop", "asdfghjkl", "zxcvbnm")
        for ((i, r) in rows.withIndex()) {
            val row = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER }
            for (ch in r) row.addView(key(ch.toString(), ch.toString(), LauncherScreen.BUTTON, LauncherScreen.TEXT), LayoutParams(0, -1, 1f))
            if (i == rows.size - 1) row.addView(key("⌫", DEL, 0xFF30333A.toInt(), LauncherScreen.TEXT), LayoutParams(0, -1, 2f))
            addView(row, LayoutParams(-1, 0, 1f))
        }
        val last = LinearLayout(context).apply { orientation = HORIZONTAL }
        last.addView(key("space", " ", LauncherScreen.BUTTON, LauncherScreen.MUTED_HI), LayoutParams(0, -1, 6f))
        last.addView(key("Play", GO, accent, LauncherScreen.BG), LayoutParams(0, -1, 2f))
        addView(last, LayoutParams(-1, 0, 1f))
    }

    private fun key(label: String, value: String, bg: Int, fg: Int): View {
        val d = resources.displayMetrics.density
        val t = TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            setTextColor(fg)
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 26f)
            includeFontPadding = false
            background = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), GradientDrawable().apply {
                setColor(bg)
                cornerRadius = 12 * d
            }, null)
            isClickable = true
            setOnClickListener { onKey(value) }
        }
        val box = FrameLayout(context).apply { setPadding((4 * d).toInt(), (4 * d).toInt(), (4 * d).toInt(), (4 * d).toInt()) }
        box.addView(t, FrameLayout.LayoutParams(-1, -1))
        return box
    }

    companion object {
        const val DEL = "\u0008"
        const val GO = "\n"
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
            MIC -> {
                stroke.strokeWidth = 2f
                path.addRoundRect(9f, 3f, 15f, 14f, 3f, 3f, Path.Direction.CW)
                canvas.drawPath(path, stroke)
                path.reset()
                path.moveTo(5.5f, 11f); path.quadTo(5.5f, 17.5f, 12f, 17.5f); path.quadTo(18.5f, 17.5f, 18.5f, 11f)
                canvas.drawPath(path, stroke)
                canvas.drawLine(12f, 17.5f, 12f, 21f, stroke)
            }
            SEARCH -> {
                stroke.strokeWidth = 2f
                canvas.drawCircle(10.5f, 10.5f, 6f, stroke)
                canvas.drawLine(15f, 15f, 20f, 20f, stroke)
            }
            QUEUE -> {
                stroke.strokeWidth = 2f
                canvas.drawLine(4f, 6f, 16f, 6f, stroke)
                canvas.drawLine(4f, 11f, 16f, 11f, stroke)
                canvas.drawLine(4f, 16f, 11f, 16f, stroke)
                path.moveTo(15f, 14f); path.lineTo(21f, 17.5f); path.lineTo(15f, 21f); path.close()
                canvas.drawPath(path, fill)
            }
            HOME -> {
                path.moveTo(3f, 11f); path.lineTo(12f, 4f); path.lineTo(21f, 11f); path.lineTo(21f, 20f); path.lineTo(3f, 20f); path.close()
                canvas.drawPath(path, stroke)
                path.reset()
                path.moveTo(10f, 20f); path.lineTo(10f, 15f); path.lineTo(14f, 15f); path.lineTo(14f, 20f)
                canvas.drawPath(path, stroke)
            }
            WORK -> {
                path.addRoundRect(3f, 7f, 21f, 20f, 2f, 2f, Path.Direction.CW)
                canvas.drawPath(path, stroke)
                path.reset()
                path.moveTo(9f, 7f); path.lineTo(9f, 5f); path.lineTo(15f, 5f); path.lineTo(15f, 7f)
                canvas.drawPath(path, stroke)
            }
            TURN -> {
                stroke.strokeWidth = 2.2f
                path.moveTo(7f, 21f); path.lineTo(7f, 12f); path.quadTo(7f, 8f, 11f, 8f); path.lineTo(18f, 8f)
                canvas.drawPath(path, stroke)
                path.reset()
                path.moveTo(15f, 4.5f); path.lineTo(18.5f, 8f); path.lineTo(15f, 11.5f)
                canvas.drawPath(path, stroke)
            }
            W_SUN -> {
                canvas.drawCircle(12f, 12f, 4.2f, stroke)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    val c = Math.cos(a).toFloat()
                    val sn = Math.sin(a).toFloat()
                    canvas.drawLine(12 + c * 7f, 12 + sn * 7f, 12 + c * 9.5f, 12 + sn * 9.5f, stroke)
                }
            }
            W_MOON -> {
                path.moveTo(15f, 3.5f)
                path.cubicTo(9f, 4f, 6f, 9f, 7.5f, 14f)
                path.cubicTo(9f, 19f, 15f, 21.5f, 20f, 18f)
                path.cubicTo(14f, 17f, 11f, 10f, 15f, 3.5f)
                canvas.drawPath(path, stroke)
            }
            W_PARTLY, W_CLOUD, W_RAIN, W_STORM, W_FOG -> {
                if (kind == W_PARTLY) {
                    canvas.drawCircle(8f, 8f, 3.2f, stroke)
                    canvas.drawLine(8f, 2f, 8f, 3f, stroke)
                    canvas.drawLine(2f, 8f, 3f, 8f, stroke)
                    canvas.drawLine(3.8f, 3.8f, 4.5f, 4.5f, stroke)
                }
                path.moveTo(7f, 17f)
                path.cubicTo(4f, 17f, 3.5f, 12.5f, 7f, 12f)
                path.cubicTo(7.5f, 8f, 13f, 7f, 14.5f, 10.5f)
                path.cubicTo(17.5f, 9.5f, 20.5f, 12f, 19.5f, 15f)
                path.cubicTo(19f, 16.5f, 18f, 17f, 17f, 17f)
                path.close()
                canvas.drawPath(path, stroke)
                when (kind) {
                    W_RAIN -> {
                        canvas.drawLine(9f, 19.5f, 8f, 22f, stroke)
                        canvas.drawLine(13f, 19.5f, 12f, 22f, stroke)
                        canvas.drawLine(17f, 19.5f, 16f, 22f, stroke)
                    }
                    W_STORM -> {
                        path.reset()
                        path.moveTo(13f, 18f); path.lineTo(10.5f, 21f); path.lineTo(13.5f, 21f); path.lineTo(11f, 24f)
                        canvas.drawPath(path, stroke)
                    }
                    W_FOG -> {
                        canvas.drawLine(5f, 20f, 19f, 20f, stroke)
                        canvas.drawLine(7f, 22.5f, 17f, 22.5f, stroke)
                    }
                }
            }
            CLOSE -> {
                stroke.strokeWidth = 2.4f
                canvas.drawLine(6f, 6f, 18f, 18f, stroke)
                canvas.drawLine(18f, 6f, 6f, 18f, stroke)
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
        const val MIC = 9
        const val SEARCH = 10
        const val QUEUE = 11
        const val HOME = 12
        const val WORK = 13
        const val TURN = 14
        const val CLOSE = 15
        const val W_SUN = 20
        const val W_MOON = 21
        const val W_PARTLY = 22
        const val W_CLOUD = 23
        const val W_RAIN = 24
        const val W_STORM = 25
        const val W_FOG = 26
    }
}
