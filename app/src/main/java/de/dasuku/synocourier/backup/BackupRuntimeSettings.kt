package de.dasuku.synocourier.backup

import android.app.AlarmManager
import android.content.Context
import android.os.Build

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

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isAutoEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_ENABLED, false)

    fun setAutoEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_ENABLED, enabled).apply()
    }

    fun isAutoSuspended(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_SUSPENDED, false)

    fun setAutoSuspended(context: Context, suspended: Boolean) {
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

    fun isAutoRunnable(context: Context): Boolean =
        isAutoEnabled(context) && !isAutoSuspended(context) &&
            isExactAlarmPermissionAvailable(context)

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

    fun lastRunMessage(context: Context): String {
        val p = prefs(context)
        val message = p.getString(KEY_LAST_RUN_MESSAGE, "").orEmpty()
        val diagnostics = p.getString(KEY_SIGNAL_DIAGNOSTICS, "").orEmpty().trim()
        return if (diagnostics.isBlank()) message else "$message\n\nSignal-Protokoll:\n$diagnostics"
    }
}
