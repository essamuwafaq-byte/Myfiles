package com.yegorkapomidorka.headswap.essa

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.os.Handler
import android.os.Looper
import android.service.notification.StatusBarNotification

/**
 * Essa: подсказки Waze для лаунчера из уведомления Waze (без карты: место телефона в фоне Android приложению не даёт).
 * Что Waze кладёт в уведомление - то и показываем: значок манёвра (крупная картинка), заголовок, текст, подзаголовок.
 * Только главная нить для слушателей; [onPosted]/[onRemoved] зовёт слушатель уведомлений с любой нити.
 */
object NavFeed {
    data class Nav(val title: String, val text: String, val sub: String, val icon: Bitmap?)

    private val main = Handler(Looper.getMainLooper())
    @Volatile var current: Nav? = null
        private set
    private var key: String? = null
    var listener: (() -> Unit)? = null

    fun isWaze(pkg: String?) = pkg == WAZE

    fun onPosted(ctx: Context, sbn: StatusBarNotification) {
        if (!isWaze(sbn.packageName)) return
        val n = sbn.notification ?: return
        val navigating = n.category == Notification.CATEGORY_NAVIGATION ||
            (n.flags and Notification.FLAG_ONGOING_EVENT != 0 && n.getLargeIcon() != null)
        if (!navigating) return
        val ex = n.extras
        val title = ex?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val text = (ex?.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty().trim()
        val sub = (ex?.getCharSequence(Notification.EXTRA_SUB_TEXT) ?: ex?.getCharSequence(Notification.EXTRA_INFO_TEXT))?.toString().orEmpty().trim()
        val icon = runCatching {
            n.getLargeIcon()?.loadDrawable(ctx)?.let { d ->
                if (d is BitmapDrawable && d.bitmap != null) d.bitmap else {
                    val w = d.intrinsicWidth.takeIf { it > 0 } ?: 96
                    val h = d.intrinsicHeight.takeIf { it > 0 } ?: 96
                    Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
                        val c = Canvas(b); d.setBounds(0, 0, w, h); d.draw(c)
                    }
                }
            }
        }.getOrNull()
        val nav = Nav(title, text, sub, icon)
        main.post {
            key = sbn.key
            current = nav
            listener?.invoke()
        }
    }

    fun onRemoved(sbn: StatusBarNotification) {
        if (!isWaze(sbn.packageName)) return
        val k = sbn.key
        main.post {
            if (k == key) {
                key = null
                current = null
                listener?.invoke()
            }
        }
    }

    const val WAZE = "com.waze"
}
