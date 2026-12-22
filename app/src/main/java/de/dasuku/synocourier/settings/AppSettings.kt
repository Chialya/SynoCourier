package de.dasuku.synocourier.settings

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

/**
 * Einzige Stelle für Nutzereinstellungen (Module, Modus, Ordner, Berechtigungsanfragen, Signal-Sync-Stand).
 * Datei- und Schlüsselnamen sind unverändert gegenüber früheren Versionen, damit keine Migration nötig ist.
 * Zugangsdaten bleiben im CredentialVault (ohne Zeitplan), Laufzeitdaten des Zeitplans in BackupRuntimeSettings.
 */
object AppSettings {
    const val MODE_WORK = "work"
    const val MODE_EXACT = "exact"

    private const val MODULE_PREFS = "module_settings"
    private const val PERMISSION_PREFS = "permission_state"
    private const val SIGNAL_SYNC_PREFS = "signal_sync_state"
    private const val WHATSAPP_SYNC_PREFS = "whatsapp_sync_state"

    private const val KEY_SMS_ENABLED = "sms_enabled"
    private const val KEY_CALL_LOG_ENABLED = "call_log_enabled"
    private const val KEY_SIGNAL_ENABLED = "signal_enabled"
    private const val KEY_WHATSAPP_ENABLED = "whatsapp_enabled"
    private const val KEY_EXECUTION_MODE = "backup_execution_mode"
    private const val KEY_SIGNAL_FOLDER_URI = "signal_folder_uri"
    private const val KEY_SIGNAL_FOLDER_DISPLAY = "signal_folder_display"
    private const val KEY_WHATSAPP_FOLDER_URI = "whatsapp_folder_uri"
    private const val KEY_WHATSAPP_FOLDER_DISPLAY = "whatsapp_folder_display"
    private const val KEY_REQUESTED_RUNTIME_PERMISSIONS = "requested_runtime_permissions"
    private const val KEY_LAST_SYNCED_SIGNAL_PREFIX = "last_synced_backup:"
    private const val KEY_SIGNAL_LAST_SUCCESS_PREFIX = "last_success_at:"
    private const val KEY_SIGNAL_RETRY_SCHEDULED_AT = "busy_retry_scheduled_at"
    private const val KEY_LAST_SYNCED_WHATSAPP_PREFIX = "last_synced_backup:"
    private const val KEY_WHATSAPP_LAST_SUCCESS_PREFIX = "last_success_at:"
    private const val KEY_WHATSAPP_RETRY_SCHEDULED_AT = "busy_retry_scheduled_at"
    private const val KEY_NAS_TARGET_STATE = "nas_target_state"
    private const val KEY_SCHEDULE_HOUR = "schedule_hour"
    private const val KEY_SCHEDULE_MINUTE = "schedule_minute"
    private const val KEY_SCHEDULE_CHARGING = "schedule_require_charging"

    private fun modules(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(MODULE_PREFS, Context.MODE_PRIVATE)

    private fun permissions(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PERMISSION_PREFS, Context.MODE_PRIVATE)

    private fun whatsappSync(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(WHATSAPP_SYNC_PREFS, Context.MODE_PRIVATE)

    private fun signalSync(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(SIGNAL_SYNC_PREFS, Context.MODE_PRIVATE)

    // Module
    fun isSmsEnabled(context: Context): Boolean = modules(context).getBoolean(KEY_SMS_ENABLED, false)
    fun setSmsEnabled(context: Context, enabled: Boolean) =
        modules(context).edit().putBoolean(KEY_SMS_ENABLED, enabled).apply()

    fun isCallLogEnabled(context: Context): Boolean = modules(context).getBoolean(KEY_CALL_LOG_ENABLED, false)
    fun setCallLogEnabled(context: Context, enabled: Boolean) =
        modules(context).edit().putBoolean(KEY_CALL_LOG_ENABLED, enabled).apply()

    fun isSignalEnabled(context: Context): Boolean = modules(context).getBoolean(KEY_SIGNAL_ENABLED, false)
    fun setSignalEnabled(context: Context, enabled: Boolean) =
        modules(context).edit().putBoolean(KEY_SIGNAL_ENABLED, enabled).apply()

    fun isWhatsAppEnabled(context: Context): Boolean = modules(context).getBoolean(KEY_WHATSAPP_ENABLED, false)
    fun setWhatsAppEnabled(context: Context, enabled: Boolean) =
        modules(context).edit().putBoolean(KEY_WHATSAPP_ENABLED, enabled).apply()

    /** Gemerkter Stand der SMS-Wiederherstellung (JSON), solange SynoCourier Standard-SMS-App ist. */
    fun restoreState(context: Context): String? = modules(context).getString("restore_state", null)
    fun setRestoreState(context: Context, json: String?) {
        // commit: Android kann die App beim Wechsel der Standard-SMS-App sofort beenden.
        modules(context).edit().putString("restore_state", json).remove("restore_result").commit()
    }

    // Benachrichtigungen (Schalter auf der Seite App-Berechtigungen)
    fun notifySuccess(context: Context): Boolean = modules(context).getBoolean("notify_success", false)
    fun setNotifySuccess(context: Context, on: Boolean) = modules(context).edit().putBoolean("notify_success", on).apply()
    fun notifyFailure(context: Context): Boolean = modules(context).getBoolean("notify_failure", true)
    fun setNotifyFailure(context: Context, on: Boolean) = modules(context).edit().putBoolean("notify_failure", on).apply()
    fun notifyRights(context: Context): Boolean = modules(context).getBoolean("notify_rights", true)
    fun setNotifyRights(context: Context, on: Boolean) = modules(context).edit().putBoolean("notify_rights", on).apply()
    fun notifyStale(context: Context): Boolean = modules(context).getBoolean("notify_stale", true)
    fun setNotifyStale(context: Context, on: Boolean) = modules(context).edit().putBoolean("notify_stale", on).apply()

    fun hasEnabledModules(context: Context): Boolean =
        isCallLogEnabled(context) || isSmsEnabled(context) || isSignalEnabled(context) || isWhatsAppEnabled(context)

    // Backup-Verhalten

    /** [MODE_WORK] (WorkManager) oder [MODE_EXACT] (AlarmManager). */
    fun executionMode(context: Context): String =
        modules(context).getString(KEY_EXECUTION_MODE, MODE_WORK) ?: MODE_WORK
    fun setExecutionMode(context: Context, mode: String) {
        require(mode == MODE_WORK || mode == MODE_EXACT) { "Unbekannter Ausführungsmodus: $mode" }
        modules(context).edit().putString(KEY_EXECUTION_MODE, mode).apply()
    }
    fun isExactMode(context: Context): Boolean = executionMode(context) == MODE_EXACT

    /** Täglicher Zeitplan (früher Teil der verschlüsselten BackupConfig). */
    data class Schedule(val hour: Int = 3, val minute: Int = 0, val requireCharging: Boolean = false) {
        fun validate() {
            require(hour in 0..23) { "Die Stunde muss zwischen 0 und 23 liegen." }
            require(minute in 0..59) { "Die Minute muss zwischen 0 und 59 liegen." }
        }
    }
    fun schedule(context: Context): Schedule = modules(context).let {
        Schedule(it.getInt(KEY_SCHEDULE_HOUR, 3), it.getInt(KEY_SCHEDULE_MINUTE, 0), it.getBoolean(KEY_SCHEDULE_CHARGING, false))
    }
    fun setSchedule(context: Context, schedule: Schedule) {
        schedule.validate()
        modules(context).edit()
            .putInt(KEY_SCHEDULE_HOUR, schedule.hour)
            .putInt(KEY_SCHEDULE_MINUTE, schedule.minute)
            .putBoolean(KEY_SCHEDULE_CHARGING, schedule.requireCharging)
            .commit()
    }
    /** Zustand des NAS-Zielordners: nie gewählt / bestätigt / nach neuen Zugangsdaten erneut zu bestätigen. */
    enum class NasTargetState { NONE, CONFIRMED, NEEDS_CONFIRM }
    /** Ohne gespeicherten Wert gilt [fallback] (bestehende Installation mit Zugang = bestätigt). */
    fun nasTargetState(context: Context, fallback: NasTargetState): NasTargetState =
        modules(context).getString(KEY_NAS_TARGET_STATE, null)
            ?.let { runCatching { NasTargetState.valueOf(it) }.getOrNull() } ?: fallback
    fun setNasTargetState(context: Context, state: NasTargetState) {
        modules(context).edit().putString(KEY_NAS_TARGET_STATE, state.name).apply()
    }

    fun clearSchedule(context: Context) {
        modules(context).edit().remove(KEY_SCHEDULE_HOUR).remove(KEY_SCHEDULE_MINUTE).remove(KEY_SCHEDULE_CHARGING).commit()
    }
    /** Einmalige Übernahme aus dem alten Vault-JSON (backupHour/backupMinute/requireCharging), nur wenn noch kein Zeitplan gespeichert ist. */
    fun migrateLegacySchedule(context: Context, vaultJson: JSONObject) {
        if (modules(context).contains(KEY_SCHEDULE_HOUR) || !vaultJson.has("backupHour")) return
        val legacy = Schedule(
            vaultJson.optInt("backupHour", 3),
            vaultJson.optInt("backupMinute", 0),
            vaultJson.optBoolean("requireCharging", false)
        )
        runCatching { setSchedule(context, legacy) }
    }

    // Ordner (SAF)
    fun signalFolderUri(context: Context): String? = modules(context).getString(KEY_SIGNAL_FOLDER_URI, null)
    fun signalFolderDisplay(context: Context): String? = modules(context).getString(KEY_SIGNAL_FOLDER_DISPLAY, null)
    fun whatsappFolderUri(context: Context): String? = modules(context).getString(KEY_WHATSAPP_FOLDER_URI, null)
    fun whatsappFolderDisplay(context: Context): String? = modules(context).getString(KEY_WHATSAPP_FOLDER_DISPLAY, null)
    fun setWhatsAppFolder(context: Context, uri: String, display: String) =
        modules(context).edit()
            .putString(KEY_WHATSAPP_FOLDER_URI, uri)
            .putString(KEY_WHATSAPP_FOLDER_DISPLAY, display)
            .apply()
    fun setSignalFolder(context: Context, uri: String, display: String) =
        modules(context).edit()
            .putString(KEY_SIGNAL_FOLDER_URI, uri)
            .putString(KEY_SIGNAL_FOLDER_DISPLAY, display)
            .apply()


    // Berechtigungsanfragen (für „noch anfragbar“)
    fun requestedRuntimePermissions(context: Context): Set<String> =
        permissions(context).getStringSet(KEY_REQUESTED_RUNTIME_PERMISSIONS, emptySet()).orEmpty().toSet()
    fun setRequestedRuntimePermissions(context: Context, permissions: Set<String>) =
        permissions(context).edit().putStringSet(KEY_REQUESTED_RUNTIME_PERMISSIONS, permissions.toSet()).apply()

    // Signal-Synchronisierungsstand je NAS-Basispfad
    fun lastSyncedSignalBackup(context: Context, basePath: String): String? =
        signalSync(context).getString(KEY_LAST_SYNCED_SIGNAL_PREFIX + basePath, null)
    fun setLastSyncedSignalBackup(context: Context, basePath: String, backupName: String) =
        signalSync(context).edit().putString(KEY_LAST_SYNCED_SIGNAL_PREFIX + basePath, backupName).apply()

    /** Startzeit des letzten vollständig erfolgreichen Signal-Abgleichs (Referenz für „geänderte Unterordner“), null = unbekannt. */
    fun signalLastSuccessAt(context: Context, basePath: String): Long? =
        signalSync(context).getLong(KEY_SIGNAL_LAST_SUCCESS_PREFIX + basePath, 0L).takeIf { it > 0L }
    fun setSignalLastSuccessAt(context: Context, basePath: String, timeMillis: Long) =
        signalSync(context).edit().putLong(KEY_SIGNAL_LAST_SUCCESS_PREFIX + basePath, timeMillis).apply()

    /** Zeitpunkt, zu dem wegen „Signal schreibt gerade“ ein Nachlauf geplant wurde (0 = keiner offen). */
    fun signalRetryScheduledAt(context: Context): Long =
        signalSync(context).getLong(KEY_SIGNAL_RETRY_SCHEDULED_AT, 0L)
    fun setSignalRetryScheduledAt(context: Context, timeMillis: Long) =
        signalSync(context).edit().putLong(KEY_SIGNAL_RETRY_SCHEDULED_AT, timeMillis).apply()

    // WhatsApp-Synchronisierungsstand je NAS-Basispfad
    fun lastSyncedWhatsAppBackup(context: Context, basePath: String): String? =
        whatsappSync(context).getString(KEY_LAST_SYNCED_WHATSAPP_PREFIX + basePath, null)
    fun setLastSyncedWhatsAppBackup(context: Context, basePath: String, backupName: String) =
        whatsappSync(context).edit().putString(KEY_LAST_SYNCED_WHATSAPP_PREFIX + basePath, backupName).apply()

    /** Startzeit des letzten vollständig erfolgreichen WhatsApp-Abgleichs (Referenz für „geänderte Unterordner“), null = unbekannt. */
    fun whatsappLastSuccessAt(context: Context, basePath: String): Long? =
        whatsappSync(context).getLong(KEY_WHATSAPP_LAST_SUCCESS_PREFIX + basePath, 0L).takeIf { it > 0L }
    fun setWhatsAppLastSuccessAt(context: Context, basePath: String, timeMillis: Long) =
        whatsappSync(context).edit().putLong(KEY_WHATSAPP_LAST_SUCCESS_PREFIX + basePath, timeMillis).apply()

    /** Zeitpunkt, zu dem wegen „WhatsApp schreibt gerade“ ein Nachlauf geplant wurde (0 = keiner offen). */
    fun whatsappRetryScheduledAt(context: Context): Long =
        whatsappSync(context).getLong(KEY_WHATSAPP_RETRY_SCHEDULED_AT, 0L)
    fun setWhatsAppRetryScheduledAt(context: Context, timeMillis: Long) =
        whatsappSync(context).edit().putLong(KEY_WHATSAPP_RETRY_SCHEDULED_AT, timeMillis).apply()
}
