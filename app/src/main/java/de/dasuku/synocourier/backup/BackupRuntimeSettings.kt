package de.dasuku.synocourier.backup

import android.content.Context

/** Nicht geheime Laufzeitdaten: Zeitplan und Ergebnis des letzten Backups. */
object BackupRuntimeSettings {
    private const val PREFS = "backup_runtime"
    private const val KEY_AUTO_ENABLED = "auto_enabled"
    private const val KEY_SCHEDULE_TOGGLE = "schedule_toggle"
    private const val KEY_LAST_RUN_AT = "last_run_at"
    private const val KEY_LAST_RUN_OK = "last_run_ok"
    private const val KEY_LAST_RUN_MESSAGE = "last_run_message"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isAutoEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_ENABLED, false)

    fun setAutoEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_ENABLED, enabled).apply()
    }

    fun scheduleToggle(context: Context): Int =
        prefs(context).getInt(KEY_SCHEDULE_TOGGLE, 0)

    fun setScheduleToggle(context: Context, value: Int) {
        prefs(context).edit().putInt(KEY_SCHEDULE_TOGGLE, value).apply()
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
