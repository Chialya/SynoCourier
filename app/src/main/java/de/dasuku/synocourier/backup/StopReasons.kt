package de.dasuku.synocourier.backup

import androidx.work.WorkInfo

/** Klartext für das Ablaufprotokoll, warum Android einen Lauf angehalten hat. */
object StopReasons {
    fun describe(reason: Int): String {
        val text = when (reason) {
            WorkInfo.STOP_REASON_CANCELLED_BY_APP -> "durch die App abgebrochen"
            WorkInfo.STOP_REASON_PREEMPT -> "durch wichtigeren Auftrag verdrängt"
            WorkInfo.STOP_REASON_TIMEOUT -> "Zeitlimit erreicht"
            WorkInfo.STOP_REASON_DEVICE_STATE -> "Gerätezustand (z. B. Doze, Energiesparen)"
            WorkInfo.STOP_REASON_CONSTRAINT_CONNECTIVITY -> "Netz-Bedingung nicht mehr erfüllt"
            WorkInfo.STOP_REASON_QUOTA -> "Kontingent für Hintergrundarbeit verbraucht"
            WorkInfo.STOP_REASON_BACKGROUND_RESTRICTION -> "Hintergrundnutzung eingeschränkt"
            WorkInfo.STOP_REASON_APP_STANDBY -> "Standby-Gruppe"
            WorkInfo.STOP_REASON_USER -> "durch den Benutzer"
            WorkInfo.STOP_REASON_SYSTEM_PROCESSING -> "Systemvorgang"
            else -> "anderer Grund"
        }
        return "$text (Grund $reason)"
    }
}
