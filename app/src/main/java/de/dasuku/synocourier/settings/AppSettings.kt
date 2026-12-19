package de.dasuku.synocourier.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * Einzige Stelle für Nutzereinstellungen (Module, Modus, Ordner, Berechtigungsanfragen, Signal-Sync-Stand).
 * Datei- und Schlüsselnamen sind unverändert gegenüber früheren Versionen, damit keine Migration nötig ist.
 * Zugangsdaten bleiben im CredentialVault, Laufzeitdaten des Zeitplans in BackupRuntimeSettings.
 */
object AppSettings {
    const val MODE_WORK = "work"
    const val MODE_EXACT = "exact"

    private const val MODULE_PREFS = "module_settings"
    private const val PERMISSION_PREFS = "permission_state"
    private const val SIGNAL_SYNC_PREFS = "signal_sync_state"

    private const val KEY_SMS_ENABLED = "sms_enabled"
    private const val KEY_CALL_LOG_ENABLED = "call_log_enabled"
    private const val KEY_SIGNAL_ENABLED = "signal_enabled"
    private const val KEY_CONTINUOUS_BACKUP = "continuous_backup_enabled"
    private const val KEY_EXECUTION_MODE = "backup_execution_mode"
    private const val KEY_SIGNAL_FOLDER_URI = "signal_folder_uri"
    private const val KEY_SIGNAL_FOLDER_DISPLAY = "signal_folder_display"
    private const val KEY_WHATSAPP_FOLDER_URI = "whatsapp_folder_uri"
    private const val KEY_REQUESTED_RUNTIME_PERMISSIONS = "requested_runtime_permissions"
    private const val KEY_LAST_SYNCED_SIGNAL_PREFIX = "last_synced_backup:"

    private fun modules(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(MODULE_PREFS, Context.MODE_PRIVATE)

    private fun permissions(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PERMISSION_PREFS, Context.MODE_PRIVATE)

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

    fun hasEnabledModules(context: Context): Boolean =
        isCallLogEnabled(context) || isSmsEnabled(context) || isSignalEnabled(context)

    // Backup-Verhalten
    fun isContinuousBackup(context: Context): Boolean = modules(context).getBoolean(KEY_CONTINUOUS_BACKUP, false)
    fun setContinuousBackup(context: Context, enabled: Boolean) =
        modules(context).edit().putBoolean(KEY_CONTINUOUS_BACKUP, enabled).apply()

    /** [MODE_WORK] (WorkManager) oder [MODE_EXACT] (AlarmManager). */
    fun executionMode(context: Context): String =
        modules(context).getString(KEY_EXECUTION_MODE, MODE_WORK) ?: MODE_WORK
    fun setExecutionMode(context: Context, mode: String) {
        require(mode == MODE_WORK || mode == MODE_EXACT) { "Unbekannter Ausführungsmodus: $mode" }
        modules(context).edit().putString(KEY_EXECUTION_MODE, mode).apply()
    }
    fun isExactMode(context: Context): Boolean = executionMode(context) == MODE_EXACT

    // Ordner (SAF)
    fun signalFolderUri(context: Context): String? = modules(context).getString(KEY_SIGNAL_FOLDER_URI, null)
    fun signalFolderDisplay(context: Context): String? = modules(context).getString(KEY_SIGNAL_FOLDER_DISPLAY, null)
    fun setSignalFolder(context: Context, uri: String, display: String) =
        modules(context).edit()
            .putString(KEY_SIGNAL_FOLDER_URI, uri)
            .putString(KEY_SIGNAL_FOLDER_DISPLAY, display)
            .apply()

    fun whatsappFolderUri(context: Context): String? = modules(context).getString(KEY_WHATSAPP_FOLDER_URI, null)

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
}
