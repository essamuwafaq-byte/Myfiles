package com.yegorkapomidorka.headswap.essa

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.yegorkapomidorka.headswap.AppLog
import com.yegorkapomidorka.headswap.notify.HeadswapNotificationListener

/**
 * Essa: песня на лаунчере берётся из MediaSession, а их Android отдаёт только слушателю уведомлений. У APK не из магазина
 * доступ закрыт «ограниченными настройками», и в общем списке Headswap может не показываться. Открываем страницу доступа
 * именно Headswap: там переключатель, а после первой попытки в «О приложении» появляется ⋮ → «Разрешить ограниченные настройки».
 */
object NotifAccess {
    private var askedThisRun = false

    fun granted(a: Activity): Boolean = try {
        val flat = Settings.Secure.getString(a.contentResolver, "enabled_notification_listeners") ?: ""
        flat.split(':').any { ComponentName.unflattenFromString(it)?.packageName == a.packageName }
    } catch (_: Exception) {
        false
    }

    fun maybeAsk(a: Activity) {
        if (askedThisRun || granted(a)) return
        if (!EssaLauncher.prefs(a).getBoolean(EssaLauncher.KEY_ENABLED, true)) return
        askedThisRun = true
        AlertDialog.Builder(a)
            .setTitle("Song info on the car launcher")
            .setMessage("To show the song, artist, cover and progress on the car screen, Headswap needs notification access.\n\n" +
                "Tap Open, then turn Headswap on. If Android says it's a restricted setting: open App info for Headswap, " +
                "tap ⋮ at the top right, choose \"Allow restricted settings\", then come back here.")
            .setPositiveButton("Open") { _, _ -> open(a) }
            .setNeutralButton("App info") { _, _ -> appInfo(a) }
            .setNegativeButton("Not now", null)
            .show()
    }

    fun open(a: Activity) {
        val cn = ComponentName(a, HeadswapNotificationListener::class.java)
        val tries = buildList {
            if (Build.VERSION.SDK_INT >= 30) add(Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, cn.flattenToString()))
            add(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        for (i in tries) {
            try {
                a.startActivity(i)
                return
            } catch (e: Exception) {
                AppLog.i("LAUNCHER доступ к уведомлениям: ${i.action} не открылся (${e.javaClass.simpleName})", false)
            }
        }
        appInfo(a)
    }

    private fun appInfo(a: Activity) {
        runCatching { a.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.packageName))) }
    }
}
