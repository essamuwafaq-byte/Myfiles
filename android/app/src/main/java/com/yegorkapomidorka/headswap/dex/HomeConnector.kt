package com.yegorkapomidorka.headswap.dex

import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import com.yegorkapomidorka.headswap.AppLog
import com.yegorkapomidorka.headswap.aa.AaBridgeCore
import com.yegorkapomidorka.headswap.aa.AaLifecycle
import com.yegorkapomidorka.headswap.aa.AaPeer
import com.yegorkapomidorka.headswap.aa.AaState
import com.yegorkapomidorka.headswap.aa.DesktopSurfaceListener
import com.yegorkapomidorka.headswap.aa.SurfaceVideoInput
import com.yegorkapomidorka.headswap.aa.TerminalSource
import com.yegorkapomidorka.headswap.aa.TouchPoint
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Essa: «Простой главный» без активации. Свой приватный VirtualDisplay процесса (без прав shell) + Presentation с
 * экраном Headswap: музыка, YouTube, кнопка Android Auto. Чужие приложения на такой дисплей Android не пускает - только
 * своё окно, поэтому активация не нужна. Тач ГУ приходит в [sendTouch] и уходит в окно Presentation напрямую.
 * Порядок жизни как у [DelegatedDexConnector]: core.enableDesktopSurface -> onSurfaceAvailable (дисплей до возврата)
 * -> desktopSurfaceReady; onSurfaceClosing снимает дисплей до возврата; stop -> core.stopDesktopSurface.
 */
class HomeConnector(context: Context, private val core: AaBridgeCore) :
    AaLifecycle, AaPeer, DesktopSurfaceListener, TerminalSource {
    private val context = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val started = AtomicBoolean()
    private val stopping = AtomicBoolean()
    override val isTerminated: Boolean get() = stopping.get()
    private val ticker = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "home-tick").apply { isDaemon = true } }
    @Volatile private var generation = 0L
    @Volatile private var established = false
    @Volatile private var width = 0
    @Volatile private var height = 0
    // только главная нить
    private var display: VirtualDisplay? = null
    private var screen: HomePresentation? = null
    private var downTime = 0L

    override fun start() {
        if (!started.compareAndSet(false, true) || stopping.get()) return
        DexState.error = null
        DexState.running = false
        core.onAaConnecting()
        core.peer = this
        core.enableDesktopSurface(this)
        core.desktopMedia = DesktopMediaControl(context)
        status("Headswap: home screen")
        // звук в машину без активации - по разрешению записи экрана (один тап за поездку)
        // Essa 13.12: никаких нажатий на телефоне - уведомление «Звук в машину» не показываем сами
        // (звук: Bluetooth-мультимедиа машины или активация); ProjectionAudio остаётся на будущее
        try {
            ticker.scheduleWithFixedDelay({ if (!stopping.get()) runCatching { core.tick() } }, 500, 500, TimeUnit.MILLISECONDS)
        } catch (_: java.util.concurrent.RejectedExecutionException) {
        }
    }

    override fun onSurfaceAvailable(generation: Long, input: SurfaceVideoInput) {
        if (stopping.get()) return
        this.generation = generation
        width = input.width
        height = input.height
        val ok = onMain(5) {
            val dm = context.getSystemService(DisplayManager::class.java)
            // флаги 0: приватный дисплей, видимый только этому процессу - разрешение не нужно
            val vd = dm.createVirtualDisplay("headswap-home", input.width, input.height, input.density, input.surface, 0)
            display = vd
            val p = HomePresentation(context, vd.display)
            p.show()
            screen = p
        }
        if (!ok) {
            AppLog.i("HOME: экран не создался", true)
            core.desktopSurfaceFailed(generation, "Home screen could not start")
            return
        }
        if (stopping.get() || !core.desktopSurfaceReady(generation)) {
            onSurfaceClosing(generation)
            return
        }
        DexState.displayId = display?.display?.displayId ?: -1
        AppLog.i("HOME: главный экран Headswap ${input.width}x${input.height} dpi=${input.density} (без активации)", true)
    }

    override fun onSurfaceClosing(generation: Long) {
        if (this.generation != generation) return
        onMain(5) { releaseScreen() }
        this.generation = 0
        DexState.running = false
        DexState.displayId = -1
    }

    override fun onFirstFrame(generation: Long) {
        if (stopping.get() || this.generation != generation) return
        established = true
        DexState.running = true
        status("Headswap home → CarLife · ${core.videoMode.outLabel}", placeholder = false)
    }

    override fun sendTouch(action: Int, actionIndex: Int, points: List<TouchPoint>) {
        if (points.isEmpty() || generation == 0L) return
        val outW = core.videoMode.outW.coerceAtLeast(1)
        val outH = core.videoMode.outH.coerceAtLeast(1)
        val w = width
        val h = height
        main.post {
            val p = screen ?: return@post
            val now = SystemClock.uptimeMillis()
            val masked = action and MotionEvent.ACTION_MASK
            if (masked == MotionEvent.ACTION_DOWN) downTime = now
            val props = Array(points.size) { i -> MotionEvent.PointerProperties().apply { id = points[i].id; toolType = MotionEvent.TOOL_TYPE_FINGER } }
            val coords = Array(points.size) { i ->
                MotionEvent.PointerCoords().apply {
                    x = points[i].x.coerceIn(0, outW - 1) * w.toFloat() / outW
                    y = points[i].y.coerceIn(0, outH - 1) * h.toFloat() / outH
                    pressure = 1f; size = 1f
                }
            }
            val act = if (masked == MotionEvent.ACTION_POINTER_DOWN || masked == MotionEvent.ACTION_POINTER_UP)
                masked or (actionIndex shl MotionEvent.ACTION_POINTER_INDEX_SHIFT) else masked
            val ev = MotionEvent.obtain(downTime, now, act, points.size, props, coords, 0, 0, 1f, 1f, 0, 0,
                InputDevice.SOURCE_TOUCHSCREEN, 0)
            try { p.dispatchTouchEvent(ev) } catch (e: Exception) { AppLog.i("HOME тач: ${e.javaClass.simpleName}", false) }
            ev.recycle()
        }
    }

    override fun sendKey(keycode: Int) {
        main.post { screen?.onCarKey(keycode) }
    }

    override fun requestKeyFrame() { /* CarLife просит IDR у своего энкодера сам */ }

    override fun stop(onDone: () -> Unit) {
        if (stopping.compareAndSet(false, true)) {
            ticker.shutdownNow()
            core.stopDesktopSurface {
                onMain(5) { releaseScreen() }
                if (core.peer === this) core.peer = null
                core.onAaEnded(established, null)
                DexState.running = false
                DexState.displayId = -1
                status("Home screen stopped")
                onDone()
            }
        } else {
            Thread({ onDone() }, "home-stop").start()
        }
    }

    private fun releaseScreen() {
        runCatching { screen?.dismiss() }
        screen = null
        runCatching { display?.release() }
        display = null
    }

    /** Выполнить на главной нити и дождаться; true - успело и без исключения. */
    private fun onMain(seconds: Long, block: () -> Unit): Boolean {
        if (Looper.myLooper() == Looper.getMainLooper()) return runCatching(block).onFailure { AppLog.e("HOME", it) }.isSuccess
        val done = CountDownLatch(1)
        var ok = false
        main.post {
            ok = runCatching(block).onFailure { AppLog.e("HOME", it) }.isSuccess
            done.countDown()
        }
        return done.await(seconds, TimeUnit.SECONDS) && ok
    }

    private fun status(text: String, placeholder: Boolean = true) {
        DexState.status = text
        AaState.status = text
        if (placeholder) core.showStatus(text)
        AppLog.i("HOME: $text")
    }
}
