package com.yegorkapomidorka.headswap.essa

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import com.yegorkapomidorka.headswap.AppLog
import com.yegorkapomidorka.headswap.VideoSource
import com.yegorkapomidorka.headswap.aa.AaBridgeCore
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Essa: свой лаунчер в режиме Android Auto (без активации). Экран - Presentation на приватном VirtualDisplay процесса,
 * дисплей рисует прямо в Surface энкодера заглушки CarLife ([sink]). AA при этом жива, но в VideoFocus NATIVE: телефон
 * не кодирует её видео. Кнопка «Android Auto» - PROJECTED, первый IDR AA забирает экран; «Выйти» в AA - назад сюда.
 *
 * Дисплей и экран живут между переключениями (состояние экрана не теряется), без Surface дисплей ничего не рисует.
 * Всё, что трогает дисплей и экран, - на главной нити.
 */
object EssaLauncher : AaBridgeCore.LauncherUi {
    private val main = Handler(Looper.getMainLooper())
    /** Вызовы ядра (MediaCodec лаунчера создаётся на вызывающей нити) - не на главной. */
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "essa-launcher").apply { isDaemon = true } }
    private var app: Context? = null
    @Volatile private var core: AaBridgeCore? = null

    // только главная нить
    private var display: VirtualDisplay? = null
    private var screen: LauncherScreen? = null
    private var displayW = 0
    private var displayH = 0
    private var area = Rect()
    private var downTime = 0L
    private var touching = false

    fun prefs(ctx: Context): SharedPreferences = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Новое ядро моста (BridgeService.createHost). */
    fun bind(context: Context, core: AaBridgeCore) {
        val ctx = context.applicationContext
        app = ctx
        this.core = core
        core.launcherUi = this
        core.launcherEnabledProvider = { prefs(ctx).getBoolean(KEY_ENABLED, true) }
        core.launcherStartProvider = {
            val p = prefs(ctx)
            when (p.getString(KEY_START, START_LAUNCHER)) {
                START_AA -> false
                START_LAST -> p.getString(KEY_LAST, START_LAUNCHER) != START_AA
                else -> true
            }
        }
    }

    /** Энкодер заглушки CarLife рисует этот экран. */
    val sink = object : VideoSource.SurfaceSink {
        override fun attach(surface: Surface, width: Int, height: Int, area: Rect?) {
            val a = area ?: Rect(0, 0, width, height)
            main.post { attachMain(surface, width, height, Rect(a)) }
        }

        override fun detach(surface: Surface) {
            onMainBlocking { detachMain(surface) }
        }
    }

    private fun attachMain(surface: Surface, w: Int, h: Int, a: Rect) {
        val ctx = app ?: return AppLog.i("LAUNCHER: нет контекста, экран не создан", true)
        try {
            var vd = display
            if (vd != null && (w != displayW || h != displayH || a != area)) {
                releaseMain()
                vd = null
            }
            if (vd == null) {
                // 1 dp = 1 px макета 1920x720: плотность по высоте видимой части
                val dpi = (160f * a.height() / DESIGN_H).toInt().coerceIn(80, 640)
                val dm = ctx.getSystemService(DisplayManager::class.java)
                // флаги 0: приватный дисплей процесса, прав не нужно
                vd = dm.createVirtualDisplay("essa-launcher", w, h, dpi, surface, 0)
                display = vd
                displayW = w
                displayH = h
                area = a
                val s = LauncherScreen(ctx, vd.display, a, Actions)
                s.show()
                screen = s
                AppLog.i("LAUNCHER экран ${w}x$h, видимая часть $a, dpi=$dpi", true)
            } else {
                vd.surface = surface
                screen?.redraw()
            }
        } catch (e: Exception) {
            AppLog.e("LAUNCHER: экран не создался", e)
            releaseMain()
        }
    }

    private fun detachMain(surface: Surface) {
        val vd = display ?: return
        try {
            if (vd.surface === surface) vd.surface = null
        } catch (e: Exception) {
            AppLog.e("LAUNCHER: отключение Surface", e)
        }
    }

    private fun releaseMain() {
        runCatching { screen?.dismiss() }
        screen = null
        runCatching { display?.release() }
        display = null
        displayW = 0
        displayH = 0
    }

    /** Сервис моста остановлен: экран и дисплей больше не нужны. */
    fun release() {
        main.post { releaseMain() }
    }

    // --- ядро -> экран ---

    override fun touch(action: Int, x: Int, y: Int, outW: Int, outH: Int) {
        main.post {
            val s = screen ?: return@post
            val a = area
            val now = SystemClock.uptimeMillis()
            val act = when (action) {
                ACT_DOWN -> {
                    downTime = now
                    touching = true
                    MotionEvent.ACTION_DOWN
                }
                ACT_MOVE -> if (touching) MotionEvent.ACTION_MOVE else return@post
                ACT_UP -> if (touching) MotionEvent.ACTION_UP.also { touching = false } else return@post
                ACT_CANCEL -> if (touching) MotionEvent.ACTION_CANCEL.also { touching = false } else return@post
                else -> return@post   // второй палец лаунчеру не нужен
            }
            val fx = a.left + x.coerceIn(0, outW - 1) * a.width().toFloat() / outW.coerceAtLeast(1)
            val fy = a.top + y.coerceIn(0, outH - 1) * a.height().toFloat() / outH.coerceAtLeast(1)
            val ev = MotionEvent.obtain(downTime, now, act, fx, fy, 0)
            ev.source = InputDevice.SOURCE_TOUCHSCREEN
            try {
                s.dispatchTouchEvent(ev)
            } catch (e: Exception) {
                AppLog.i("LAUNCHER тач: ${e.javaClass.simpleName}", false)
            }
            ev.recycle()
        }
    }

    override fun key(code: Int): Boolean = when (code) {
        KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_MEDIA_PLAY,
        KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
            main.post { screen?.mediaKey(code) }
            true
        }
        KeyEvent.KEYCODE_BACK -> {
            main.post { screen?.back() }
            true
        }
        KEYCODE_AA_NAVIGATION -> {
            // NAVI на руле: в AA, и AA сама откроет навигатор этой же клавишей
            Actions.openAa("кнопка NAVI")
            false
        }
        KeyEvent.KEYCODE_HOME, KeyEvent.KEYCODE_MUSIC -> true
        else -> false   // звонок, голос - в AA как обычно
    }

    override fun onScreen(launcher: Boolean, note: String?) {
        app?.let { prefs(it).edit().putString(KEY_LAST, if (launcher) START_LAUNCHER else START_AA).apply() }
        main.post { screen?.onScreenChanged(launcher, note) }
    }

    /** Что экран лаунчера просит у моста. */
    object Actions {
        val aaReady: Boolean get() = core?.peer != null

        fun openAa(why: String) {
            worker.execute { runCatching { core?.showAa(why) }.onFailure { AppLog.e("LAUNCHER -> AA", it) } }
        }

        /** Waze: в AA и попросить телефон открыть Waze (AA показывает навигатор на экране машины). */
        fun openWaze(uri: String = "waze://", why: String = "кнопка Waze") {
            openAa(why)
            val ctx = app ?: return
            main.postDelayed({
                try {
                    val i = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    i.setPackage(WAZE)
                    ctx.startActivity(i)
                    AppLog.i("LAUNCHER: Waze открыт", true)
                } catch (e: Exception) {
                    AppLog.i("LAUNCHER: Waze не открылся (${e.javaClass.simpleName})", true)
                }
            }, 300)
        }

        val wazeInstalled: Boolean
            get() = app?.let { runCatching { it.packageManager.getPackageInfo(WAZE, 0); true }.getOrDefault(false) } ?: false
    }

    private fun onMainBlocking(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            runCatching(block)
            return
        }
        val done = CountDownLatch(1)
        main.post {
            runCatching(block)
            done.countDown()
        }
        done.await(1, TimeUnit.SECONDS)
    }

    const val PREFS = "essa_launcher"
    const val KEY_ENABLED = "enabled"
    const val KEY_START = "start"
    const val KEY_LAST = "last"
    const val KEY_ACCENT = "accent"
    const val KEY_CLOCK24 = "clock24"
    const val KEY_CLOCK_STYLE = "clock_style"
    const val KEY_NAV_SIZE = "nav_size"
    const val KEY_RIGHT = "right"
    const val START_LAUNCHER = "launcher"
    const val START_AA = "aa"
    const val START_LAST = "last"
    const val DESIGN_H = 720f
    private const val WAZE = "com.waze"
    private const val KEYCODE_AA_NAVIGATION = 65538
    private const val ACT_DOWN = 0
    private const val ACT_UP = 1
    private const val ACT_MOVE = 2
    private const val ACT_CANCEL = 3
}
