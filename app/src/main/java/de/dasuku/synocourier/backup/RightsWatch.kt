package de.dasuku.synocourier.backup

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import java.util.concurrent.TimeUnit

/**
 * Stellt im Hintergrund fest, ob inzwischen erforderliche Rechte fehlen (inkl. blockierter
 * mobiler Hintergrunddaten) und meldet das einmal je Änderung. Ist die App sichtbar, wird nur
 * der Stand gemerkt, weil der Benutzer ihn dort selbst sieht. Blockiert bis zu 5 s.
 */
object RightsWatch {
    private const val PREFS = "diag_state"
    private const val KEY_PROBLEM = "rights_problem"
    private const val KEY_NOTIFIED_AT = "rights_notified_at"

    fun check(context: Context) {
        val app = context.applicationContext
        if (!BackupRuntimeSettings.isAutoEnabled(app) || !BackupRuntimeSettings.hasEnabledBackupModules(app)) return
        val missing = !BackupRuntimeSettings.areRequiredPermissionsGranted(app)
        val dataBlocked = app.getSystemService(ConnectivityManager::class.java)?.restrictBackgroundStatus ==
            ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
        val problem = listOfNotNull("rights".takeIf { missing }, "data".takeIf { dataBlocked }).joinToString("+")

        val p = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val before = p.getString(KEY_PROBLEM, "").orEmpty()
        if (problem == before) return
        p.edit().putString(KEY_PROBLEM, problem).apply()
        if (problem.isEmpty()) {
            Notifier.cancelRights(app)
            return
        }
        val process = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(process)
        if (process.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) return
        // Schwankende Werte sollen nicht mehrmals am Tag melden.
        val now = System.currentTimeMillis()
        if (now - p.getLong(KEY_NOTIFIED_AT, 0L) < TimeUnit.HOURS.toMillis(23)) return
        p.edit().putLong(KEY_NOTIFIED_AT, now).apply()

        val message = if (missing) {
            "Erforderliche Rechte fehlen. Bitte die App öffnen und die Seite „App-Berechtigungen“ prüfen."
        } else {
            "Erforderliches Recht fehlt: Mobile-Hintergrunddaten. Bitte die App öffnen und die Seite „App-Berechtigungen“ prüfen."
        }
        FlowLog.event(app, "WARNUNG", "$message (im Hintergrund festgestellt)")
        Notifier.showRights(app, message)
    }
}
