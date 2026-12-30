package de.dasuku.synocourier.backup

import android.content.Context
import java.util.concurrent.TimeUnit
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

/**
 * Stellt im Hintergrund fest, ob inzwischen erforderliche Rechte fehlen, und meldet das einmal je
 * Änderung (gesperrte mobile Daten meldet der wartende Lauf im [BackupScheduler]). Ist die App sichtbar, wird nur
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
        val problem = if (missing) "rights" else ""

        val p = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val before = p.getString(KEY_PROBLEM, "").orEmpty()
        if (problem == before) return
        p.edit().putString(KEY_PROBLEM, problem).apply()
        if (problem.isEmpty()) {
            Notifier.cancelRights(app)
            return
        }
        if (RunConditions.isInForeground()) return
        // Schwankende Werte sollen nicht mehrmals am Tag melden.
        val now = System.currentTimeMillis()
        if (now - p.getLong(KEY_NOTIFIED_AT, 0L) < TimeUnit.HOURS.toMillis(23)) return
        p.edit().putLong(KEY_NOTIFIED_AT, now).apply()

        val message = tr(R.string.erforderliche_rechte_fehlen_bitte_die_app)
        FlowLog.event(app, "WARNUNG", "$message (im Hintergrund festgestellt)")
        Notifier.showRights(app, message)
    }
}
