package de.dasuku.synocourier.backup

import android.content.Context
import de.dasuku.synocourier.backup.modules.ModuleState
import de.dasuku.synocourier.backup.modules.ModuleStatus
import de.dasuku.synocourier.backup.modules.isPartial
import de.dasuku.synocourier.permissions.BackgroundState
import de.dasuku.synocourier.permissions.PermissionStatusManager
import de.dasuku.synocourier.permissions.Requirements
import de.dasuku.synocourier.settings.AppSettings
import org.json.JSONArray
import org.json.JSONObject

/** Grund, aus dem ein automatisches Backup derzeit nicht freigegeben ist. */
enum class AutoBackupUnavailableReason {
    NO_ACTIVE_MODULES,
    REQUIRED_PERMISSIONS_MISSING,
    /** Verbindungstest fehlt oder NAS-Zielordner ist (nach neuen Zugangsdaten) nicht bestätigt. */
    NAS_NOT_CONFIRMED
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
    private const val KEY_HANDLED_RUN = "handled_run_id"
    private const val KEY_LAST_RUN_AT = "last_run_at"
    private const val KEY_PLANNED_AT = "planned_at"
    private const val KEY_LAST_RUN_OK = "last_run_ok"
    private const val KEY_LAST_RUN_CANCELLED = "last_run_cancelled"
    private const val KEY_LAST_RUN_MESSAGE = "last_run_message"
    private const val KEY_LAST_RUN_MODULES = "last_run_modules"
    private const val KEY_NOTICE_AT = "notice_at"
    private const val KEY_NOTICE_TEXT = "notice_text"
    private const val KEY_BACKGROUND_LAST_KNOWN = "background_last_known"
    private const val KEY_DATA_STATUS_LAST = "data_status_last"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Meldet Änderungen der gespeicherten Laufdaten (z. B. Ergebnis eines Worker-Laufs) an die Oberfläche. */
    fun registerChangeListener(context: Context, listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs(context).registerOnSharedPreferenceChangeListener(listener)

    fun unregisterChangeListener(context: Context, listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs(context).unregisterOnSharedPreferenceChangeListener(listener)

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

    /**
     * Prüft alle für automatische Backups verpflichtenden Voraussetzungen (Regel: [PermissionStatusManager]).
     * Nicht ermittelbare Hintergrundwerte (z. B. Timeout im Doze-Modus) sind kein definitives Nein:
     * dann gilt der zuletzt sicher ermittelte Wert.
     */
    fun areRequiredPermissionsGranted(context: Context): Boolean {
        val app = context.applicationContext
        val backgroundGranted = areBackgroundRequirementsGranted(app) ?: lastKnownBackgroundRequirements(app).also {
            FlowLog.event(app, "PRÜFUNG", "Hintergrundvoraussetzungen nicht ermittelbar, letzter sicherer Wert: ${if (it) "erfüllt" else "fehlen"}")
        }
        return PermissionStatusManager.requiredGranted(Requirements.input(app, backgroundGranted))
    }

    /**
     * Prüft die drei verpflichtenden Hintergrundvoraussetzungen und merkt sich den letzten sicheren Wert.
     * null bedeutet, dass mindestens ein Status nicht zuverlässig ermittelt werden konnte.
     */
    fun areBackgroundRequirementsGranted(context: Context): Boolean? =
        rememberBackgroundState(context, Requirements.readBackground(context))

    /** Übernimmt einen bereits gelesenen Hintergrundstatus (z. B. aus der UI) und merkt sich den sicheren Wert. */
    fun rememberBackgroundState(context: Context, state: BackgroundState): Boolean? {
        val result = state.granted
        runCatching { SystemDiagnostics.logStandbyChange(context) }
        // Wechsel bei Hintergrunddaten/Datensparmodus (kein Pflichtwert, aber auffällig) immer protokollieren.
        state.backgroundDataStatus?.let { now ->
            val p = prefs(context)
            val before = if (p.contains(KEY_DATA_STATUS_LAST)) p.getInt(KEY_DATA_STATUS_LAST, now) else null
            if (before != null && before != now) {
                val metered = runCatching {
                    context.getSystemService(android.net.ConnectivityManager::class.java)?.isActiveNetworkMetered
                }.getOrNull()
                FlowLog.event(
                    context, "PRÜFUNG",
                    "Hintergrunddaten geändert: ${dataStatusName(before)} → ${dataStatusName(now)} (Datensparmodus $before → $now, Netz getaktet=$metered)"
                )
            }
            p.edit().putInt(KEY_DATA_STATUS_LAST, now).apply()
        }
        if (result == null && state.errors != null) {
            FlowLog.event(context, "PRÜFUNG", "Hintergrundprüfung unsicher: ${state.errors}")
        }
        if (result != null) {
            val previous = if (prefs(context).contains(KEY_BACKGROUND_LAST_KNOWN)) prefs(context).getBoolean(KEY_BACKGROUND_LAST_KNOWN, false) else null
            if (previous != result) {
                FlowLog.event(context, "PRÜFUNG", "Hintergrundvoraussetzungen: ${if (result) "erfüllt" else "fehlen"}")
                FlowLog.event(
                    context, "PRÜFUNG",
                    "Rohwerte: Akku-Einschränkung=${state.backgroundRestricted}, Hintergrunddaten=${state.backgroundDataStatus}, App pausieren=${state.unusedRestrictionsStatus}${state.errors?.let { ", Fehler: $it" }.orEmpty()}"
                )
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

    private fun dataStatusName(status: Int): String = when (status) {
        1 -> "erlaubt"
        2 -> "erlaubt (Ausnahme)"
        3 -> "eingeschränkt"
        else -> "unbekannt"
    }

    fun hasEnabledBackupModules(context: Context): Boolean {
        return AppSettings.hasEnabledModules(context)
    }

    /**
     * Zentrale fachliche Freigabe für automatische Backups.
     * UI, Scheduler und Laufzeitschutz verwenden dieselbe Auswertung.
     */
    fun evaluateAutoBackupAvailability(
        hasEnabledModules: Boolean,
        requiredPermissionsGranted: Boolean,
        nasConfirmed: Boolean = true
    ): AutoBackupAvailability = when {
        !hasEnabledModules -> AutoBackupAvailability(
            isAvailable = false,
            reason = AutoBackupUnavailableReason.NO_ACTIVE_MODULES
        )
        !requiredPermissionsGranted -> AutoBackupAvailability(
            isAvailable = false,
            reason = AutoBackupUnavailableReason.REQUIRED_PERMISSIONS_MISSING
        )
        !nasConfirmed -> AutoBackupAvailability(
            isAvailable = false,
            reason = AutoBackupUnavailableReason.NAS_NOT_CONFIRMED
        )
        else -> AutoBackupAvailability(isAvailable = true, reason = null)
    }

    fun getAutoBackupAvailability(context: Context): AutoBackupAvailability =
        evaluateAutoBackupAvailability(
            hasEnabledModules = hasEnabledBackupModules(context),
            requiredPermissionsGranted = areRequiredPermissionsGranted(context),
            nasConfirmed = isNasConfirmed(context)
        )

    /** Verbindungstest erfolgreich und Zielordner bestätigt (ältere Installationen ohne Merker gelten als bestätigt). */
    fun isNasConfirmed(context: Context): Boolean =
        de.dasuku.synocourier.security.CredentialVault.hasSuccessfulConnectionTest(context) &&
            de.dasuku.synocourier.settings.AppSettings.nasTargetState(
                context, de.dasuku.synocourier.settings.AppSettings.NasTargetState.CONFIRMED
            ) == de.dasuku.synocourier.settings.AppSettings.NasTargetState.CONFIRMED

    /** Zuletzt vollständig abgearbeiteter geplanter Lauf (WorkManager-ID); verhindert eine zweite Ausführung. */
    fun handledRunId(context: Context): String = prefs(context).getString(KEY_HANDLED_RUN, "").orEmpty()

    fun setHandledRunId(context: Context, id: String) {
        prefs(context).edit().putString(KEY_HANDLED_RUN, id).commit()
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

    /** Zeitpunkt des letzten erfolgreichen Backups (0 = noch keines bekannt). */
    fun lastSuccessAt(context: Context): Long {
        val p = prefs(context)
        val stored = p.getLong("last_success_at", 0L)
        // Stände vor Einführung dieses Werts: letzter Lauf, falls er erfolgreich war.
        return if (stored == 0L && lastRunOk(context)) lastRunAt(context) else stored
    }

    /** Beginn der Überwachung „kein Backup seit Tagen“ (greift, solange es noch keinen Erfolg gab). */
    fun staleWatchStart(context: Context): Long = prefs(context).getLong("stale_watch_start", 0L)

    fun setStaleWatchStart(context: Context, epochMillis: Long) {
        prefs(context).edit().putLong("stale_watch_start", epochMillis).apply()
    }

    fun staleWarnedAt(context: Context): Long = prefs(context).getLong("stale_warned_at", 0L)

    fun setStaleWarnedAt(context: Context, epochMillis: Long) {
        prefs(context).edit().putLong("stale_warned_at", epochMillis).apply()
    }

    fun recordRun(context: Context, ok: Boolean, message: String, cancelled: Boolean = false, modules: List<ModuleStatus> = emptyList()) {
        if (ok) prefs(context).edit().putLong("last_success_at", System.currentTimeMillis()).apply()
        prefs(context).edit()
            .putLong(KEY_LAST_RUN_AT, System.currentTimeMillis())
            .putBoolean(KEY_LAST_RUN_OK, ok)
            .putBoolean(KEY_LAST_RUN_CANCELLED, cancelled)
            .putString(KEY_LAST_RUN_MESSAGE, message)
            .putString(KEY_LAST_RUN_MODULES, modulesToJson(modules))
            .apply()
    }

    /** Geplanter Startzeitpunkt des nächsten Laufs (für die Verzögerungsanzeige im Log). */
    fun plannedAt(context: Context): Long = prefs(context).getLong(KEY_PLANNED_AT, 0L)

    fun setPlannedAt(context: Context, epochMillis: Long) {
        prefs(context).edit().putLong(KEY_PLANNED_AT, epochMillis).apply()
    }

    fun lastRunAt(context: Context): Long =
        prefs(context).getLong(KEY_LAST_RUN_AT, 0L)

    fun lastRunOk(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LAST_RUN_OK, false)

    fun lastRunCancelled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LAST_RUN_CANCELLED, false)

    fun lastRunMessage(context: Context): String =
        prefs(context).getString(KEY_LAST_RUN_MESSAGE, "").orEmpty()

    /** Modulergebnisse des letzten Laufs; leer, wenn er kein Modul erreicht hat. */
    fun lastRunModules(context: Context): List<ModuleStatus> = runCatching {
        val array = JSONArray(prefs(context).getString(KEY_LAST_RUN_MODULES, "[]"))
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            ModuleStatus(item.getString("label"), ModuleState.valueOf(item.getString("state")), item.getString("text"))
        }
    }.getOrDefault(emptyList())

    fun lastRunPartial(context: Context): Boolean = lastRunModules(context).isPartial()

    private fun modulesToJson(modules: List<ModuleStatus>): String = JSONArray(
        modules.map { JSONObject().put("label", it.label).put("state", it.state.name).put("text", it.text) }
    ).toString()
}
