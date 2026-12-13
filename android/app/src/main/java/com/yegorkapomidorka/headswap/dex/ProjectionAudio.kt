package com.yegorkapomidorka.headswap.dex

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import com.yegorkapomidorka.headswap.AppLog
import com.yegorkapomidorka.headswap.BridgeService
import com.yegorkapomidorka.headswap.R

/**
 * Essa: звук «Простого главного» без активации. Захват воспроизведения (AudioPlaybackCapture) Android даёт только по
 * разрешению записи экрана: один тап «Начать» на телефоне за поездку. Разрешение живёт в [projection] до конца
 * проекции (Android снимает её сам, например при блокировке на части версий).
 */
object ProjectionAudio {
    @Volatile var projection: MediaProjection? = null
    val ready: Boolean get() = projection != null

    private const val CHANNEL = "projection_audio"
    private const val NOTIF_ID = 7731

    fun set(p: MediaProjection?) {
        projection = p
        AppLog.i("ESSA ЗВУК: разрешение записи экрана ${if (p != null) "есть - звук в машину по CarLife" else "снято"}", true)
    }

    /** Уведомление «Звук в машину»: тап открывает [ProjectionConsentActivity]. */
    fun ask(ctx: Context) {
        if (ready) return
        val app = ctx.applicationContext
        val nm = app.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Sound to the car", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(app, 77, Intent(app, ProjectionConsentActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = Notification.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_headswap)
            .setContentTitle("Tap to send sound to the car")
            .setContentText("Then tap “Start now”. Needed once per drive for music and YouTube sound.")
            .setStyle(Notification.BigTextStyle().bigText("Then tap “Start now”. Needed once per drive for music and YouTube sound."))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_ID, n)
    }

    fun cancelAsk(ctx: Context) {
        ctx.applicationContext.getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
    }
}

/** Прозрачная: сначала микрофон (без RECORD_AUDIO Android не даёт AudioRecord), потом окно «Начать запись экрана». */
class ProjectionConsentActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC)
        } else askProjection()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_MIC) askProjection()
    }

    private fun askProjection() {
        try {
            val mpm = getSystemService(MediaProjectionManager::class.java)
            @Suppress("DEPRECATION")
            startActivityForResult(mpm.createScreenCaptureIntent(), REQ_PROJECTION)
        } catch (e: Exception) {
            AppLog.e("ESSA ЗВУК: окно записи экрана не открылось", e)
            finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PROJECTION && resultCode == RESULT_OK && data != null) {
            try {
                startService(Intent(this, BridgeService::class.java).setAction(BridgeService.ACTION_PROJECTION)
                    .putExtra(BridgeService.EXTRA_PROJECTION_CODE, resultCode)
                    .putExtra(BridgeService.EXTRA_PROJECTION_DATA, data))
            } catch (e: Exception) {
                AppLog.e("ESSA ЗВУК: сервис не принял разрешение", e)
            }
        } else if (requestCode == REQ_PROJECTION) AppLog.i("ESSA ЗВУК: запись экрана не разрешили", true)
        finish()
    }

    private companion object {
        const val REQ_MIC = 1
        const val REQ_PROJECTION = 2
    }
}
