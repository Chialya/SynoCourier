package de.dasuku.synocourier.backup

import android.Manifest
import android.app.ActivityManager
import android.app.AlarmManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.PackageManagerCompat
import androidx.core.content.UnusedAppRestrictionsConstants
import java.util.concurrent.TimeUnit

/** Grund, aus dem ein automatisches Backup derzeit nicht freigegeben ist. */
enum class AutoBackupUnavailableReason {
    NO_ACTIVE_MODULES,
    REQUIRED_PERMISSIONS_MISSING
}

/** Einheitliches Ergebnis der Freigabeprüfung für automatische Backups. */
data class AutoBackupAvailability(
    val isAvailable: Boolean,
    val reason: AutoBackupUnavailableReason?
)

/** Nicht geheime Laufzeitdaten: Zeitplan und Ergebnis des letzten Backups. */
object BackupRuntimeSettings {
    private const val PREFS = "backup_runtime"
    private const val KEY_AUTO_ENABLED = "auto_enabled"
    private const val KEY_AUTO_SUSPENDED = "auto_suspended"
    private const val KEY_SCHEDULE_TOGGLE = "schedule_toggle"
    private const val KEY_LAST_RUN_AT = "last_run_at"
    private const val KEY_LAST_RUN_OK = "last_run_ok"
    private const val KEY_LAST_RUN_MESSAGE = "last_run_message"
    private const val KEY_SIGNAL_DIAGNOSTICS = "signal_diagnostics"
    private const val KEY_NOTICE_AT = "notice_at"
    private const val KEY_NOTICE_TEXT = "notice_text"
    private const val KEY_BACKGROUND_LAST_KNOWN = "background_last_known"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isAutoEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_ENABLED, false)

    fun setAutoEnabled(context: Context, enabled: Boolean) {
        if (isAutoEnabled(context) != enabled) {
            FlowLog.event(context, "EINSTELLUNG", "Automatisches Backup ${if (enabled) "eingeschaltet" else "ausgeschaltet"}")
        }
        prefs(context).edit().putBoolean(KEY_AUTO_ENABLED, enabled).apply()
    }

    fun isAutoSuspended(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_SUSPENDED, false)

    fun setAutoSuspended(context: Context, suspended: Boolean) {
        if (isAutoSuspended(context) != suspended) {
            FlowLog.event(context, "ZEITPLAN", if (suspended) "Zeitplan ausgesetzt (Voraussetzung fehlt)" else "Zeitplan fortgesetzt")
        }
        prefs(context).edit().putBoolean(KEY_AUTO_SUSPENDED, suspended).apply()
    }

    fun isExactAlarmPermissionAvailable(context: Context): Boolean {
        val app = context.applicationContext
        val executionMode = app.getSharedPreferences("module_settings", Context.MODE_PRIVATE)
            .getString("backup_execution_mode", "work")
        if (executionMode != "exact" || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        return alarmManager?.canScheduleExactAlarms() == true
    }

    /**
     * Prüft alle für automatische Backups verpflichtenden Voraussetzungen.
     * Benachrichtigungen sind ausdrücklich optional.
     */
    fun areRequiredPermissionsGranted(context: Context): Boolean {
        val app = context.applicationContext

        val modulePreferences = app.getSharedPreferences("module_settings", Context.MODE_PRIVATE)
        val smsModuleEnabled = modulePreferences.getBoolean("sms_enabled", false)
        val callLogModuleEnabled = modulePreferences.getBoolean("call_log_enabled", false)

        if (smsModuleEnabled &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.READ_SMS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        if (callLogModuleEnabled &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.READ_CALL_LOG) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        if (Build.VERSION.SDK_INT >= 37 &&
            ContextCompat.checkSelfPermission(app, "android.permission.ACCESS_LOCAL_NETWORK") !=
            PackageManager.PERMISSION_GRANTED
        ) return false

        // Nicht ermittelbar (null, z. B. Timeout im Doze-Modus) ist kein definitives Nein:
        // dann gilt der zuletzt sicher ermittelte Wert.
        val backgroundGranted = areBackgroundRequirementsGranted(app) ?: lastKnownBackgroundRequirements(app).also {
            FlowLog.event(app, "PRÜFUNG", "Hintergrundvoraussetzungen nicht ermittelbar, letzter sicherer Wert: ${if (it) "erfüllt" else "fehlen"}")
        }
        if (!backgroundGranted) return false

        return isExactAlarmPermissionAvailable(app)
    }

    /**
     * Prüft die drei verpflichtenden Hintergrundvoraussetzungen.
     * null bedeutet, dass mindestens ein Status nicht zuverlässig ermittelt werden konnte.
     */
    fun areBackgroundRequirementsGranted(context: Context): Boolean? {
        val result = readBackgroundRequirements(context)
        if (result != null) {
            val previous = if (prefs(context).contains(KEY_BACKGROUND_LAST_KNOWN)) prefs(context).getBoolean(KEY_BACKGROUND_LAST_KNOWN, false) else null
            if (previous != result) {
                FlowLog.event(context, "PRÜFUNG", "Hintergrundvoraussetzungen: ${if (result) "erfüllt" else "fehlen"}")
            }
            prefs(context).edit().putBoolean(KEY_BACKGROUND_LAST_KNOWN, result).apply()
        }
        return result
    }

    /**
     * Zuletzt sicher ermittelter Wert. Ohne gespeicherten Wert gilt: Ein aktives, nicht
     * ausgesetztes automatisches Backup setzt voraus, dass die Voraussetzungen erfüllt waren.
     */
    private fun lastKnownBackgroundRequirements(context: Context): Boolean {
        val p = prefs(context)
        return if (p.contains(KEY_BACKGROUND_LAST_KNOWN)) {
            p.getBoolean(KEY_BACKGROUND_LAST_KNOWN, false)
        } else {
            isAutoEnabled(context) && !isAutoSuspended(context)
        }
    }

    private fun readBackgroundRequirements(context: Context): Boolean? {
        val app = context.applicationContext

        val activityManager = app.getSystemService(ActivityManager::class.java) ?: return null
        val backgroundRestricted = runCatching {
            activityManager.isBackgroundRestricted
        }.getOrNull() ?: return null
        if (backgroundRestricted) return false

        val connectivityManager = app.getSystemService(ConnectivityManager::class.java) ?: return null
        val backgroundDataStatus = runCatching {
            connectivityManager.restrictBackgroundStatus
        }.getOrNull() ?: return null
        if (backgroundDataStatus != ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED &&
            backgroundDataStatus != ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED
        ) return false

        val unusedRestrictionsStatus = runCatching {
            PackageManagerCompat.getUnusedAppRestrictionsStatus(app).get(5, TimeUnit.SECONDS)
        }.getOrNull() ?: return null
        return unusedRestrictionsStatus == UnusedAppRestrictionsConstants.DISABLED ||
            unusedRestrictionsStatus == UnusedAppRestrictionsConstants.FEATURE_NOT_AVAILABLE
    }

    fun hasEnabledBackupModules(context: Context): Boolean {
        val modulePreferences = context.applicationContext.getSharedPreferences("module_settings", Context.MODE_PRIVATE)
        return modulePreferences.getBoolean("call_log_enabled", false) ||
            modulePreferences.getBoolean("sms_enabled", false) ||
            modulePreferences.getBoolean("signal_enabled", false)
    }

    /**
     * Zentrale fachliche Freigabe für automatische Backups.
     * UI, Scheduler und Laufzeitschutz verwenden dieselbe Auswertung.
     */
    fun evaluateAutoBackupAvailability(
        hasEnabledModules: Boolean,
        requiredPermissionsGranted: Boolean
    ): AutoBackupAvailability = when {
        !hasEnabledModules -> AutoBackupAvailability(
            isAvailable = false,
            reason = AutoBackupUnavailableReason.NO_ACTIVE_MODULES
        )
        !requiredPermissionsGranted -> AutoBackupAvailability(
            isAvailable = false,
            reason = AutoBackupUnavailableReason.REQUIRED_PERMISSIONS_MISSING
        )
        else -> AutoBackupAvailability(isAvailable = true, reason = null)
    }

    fun getAutoBackupAvailability(context: Context): AutoBackupAvailability =
        evaluateAutoBackupAvailability(
            hasEnabledModules = hasEnabledBackupModules(context),
            requiredPermissionsGranted = areRequiredPermissionsGranted(context)
        )

    fun isAutoRunnable(context: Context): Boolean =
        isAutoEnabled(context) && !isAutoSuspended(context) &&
            getAutoBackupAvailability(context).isAvailable

    fun scheduleToggle(context: Context): Int =
        prefs(context).getInt(KEY_SCHEDULE_TOGGLE, 0)

    fun setScheduleToggle(context: Context, value: Int) {
        prefs(context).edit().putInt(KEY_SCHEDULE_TOGGLE, value).apply()
    }

    fun beginSignalDiagnostics(context: Context) {
        prefs(context).edit().putString(KEY_SIGNAL_DIAGNOSTICS, "").apply()
    }

    fun appendSignalDiagnostic(context: Context, line: String) {
        val p = prefs(context)
        val old = p.getString(KEY_SIGNAL_DIAGNOSTICS, "").orEmpty()
        p.edit().putString(KEY_SIGNAL_DIAGNOSTICS, (old + line + "\n").takeLast(12000)).apply()
    }

    /**
     * Hinweis auf Auffälligkeiten im Hintergrund (z. B. kurzzeitig nicht erkannte Voraussetzung).
     * Wird von einem späteren erfolgreichen Backup NICHT überschrieben, sondern nur vom Nutzer gelöscht.
     */
    fun recordNotice(context: Context, text: String) {
        prefs(context).edit()
            .putLong(KEY_NOTICE_AT, System.currentTimeMillis())
            .putString(KEY_NOTICE_TEXT, text)
            .apply()
    }

    fun noticeText(context: Context): String =
        prefs(context).getString(KEY_NOTICE_TEXT, "").orEmpty()

    fun noticeAt(context: Context): Long = prefs(context).getLong(KEY_NOTICE_AT, 0L)

    fun clearNotice(context: Context) {
        prefs(context).edit().remove(KEY_NOTICE_AT).remove(KEY_NOTICE_TEXT).apply()
    }

    fun recordRun(context: Context, ok: Boolean, message: String) {
        prefs(context).edit()
            .putLong(KEY_LAST_RUN_AT, System.currentTimeMillis())
            .putBoolean(KEY_LAST_RUN_OK, ok)
            .putString(KEY_LAST_RUN_MESSAGE, message)
            .apply()
    }

    fun lastRunAt(context: Context): Long =
        prefs(context).getLong(KEY_LAST_RUN_AT, 0L)

    fun lastRunOk(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LAST_RUN_OK, false)

    fun lastRunMessage(context: Context): String =
        prefs(context).getString(KEY_LAST_RUN_MESSAGE, "").orEmpty()
}
