package de.dasuku.synocourier.permissions

/**
 * Einzige Stelle der Regel „Pflicht vs. optional“ (siehe AGENTS_SPEZ.md).
 *
 * UI (Startseite, Backup-Seite), Freigabe für automatische Backups, Scheduler und Worker
 * werten ausschließlich diese Funktionen aus. Rohwerte liefert [Requirements].
 */
object PermissionStatusManager {
    enum class Status {
        ALL_GRANTED,
        OPTIONAL_MISSING,
        REQUIRED_MISSING
    }

    /** Pflicht: SMS/Anrufliste nur bei aktivem Modul, Exaktalarm nur im Exaktmodus, lokales Netz und Hintergrund immer. */
    fun requiredGranted(input: RequirementInput): Boolean {
        val p = input.permissions
        return (!input.smsModuleEnabled || p.sms) &&
            (!input.callLogModuleEnabled || p.callLog) &&
            (!input.exactModeSelected || p.exactAlarm) &&
            p.localNetwork &&
            input.backgroundGranted == true
    }

    fun evaluate(input: RequirementInput): Status {
        if (!requiredGranted(input)) return Status.REQUIRED_MISSING
        val p = input.permissions
        val optionalGranted = p.sms && p.callLog && p.exactAlarm && p.notifications
        return if (optionalGranted) Status.ALL_GRANTED else Status.OPTIONAL_MISSING
    }
}
