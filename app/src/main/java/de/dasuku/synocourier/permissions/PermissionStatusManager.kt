package de.dasuku.synocourier.permissions

/**
 * Ermittelt zentral den Gesamtstatus der App-Berechtigungen.
 *
 * Die Startseite stellt ausschließlich das Ergebnis dar. Die Einstufung
 * verpflichtend/optional wird anhand der aktiven Module und des
 * Ausführungsmodus hier vorgenommen.
 */
object PermissionStatusManager {
    enum class Status {
        ALL_GRANTED,
        OPTIONAL_MISSING,
        REQUIRED_MISSING
    }

    fun evaluate(
        smsModuleEnabled: Boolean,
        smsPermissionGranted: Boolean,
        callLogModuleEnabled: Boolean,
        callLogPermissionGranted: Boolean,
        exactTimeModeSelected: Boolean,
        exactAlarmPermissionGranted: Boolean,
        notificationPermissionGranted: Boolean,
        localNetworkGranted: Boolean,
        backgroundRequirementsGranted: Boolean?
    ): Status {
        val requiredPermissionsGranted =
            (!smsModuleEnabled || smsPermissionGranted) &&
                (!callLogModuleEnabled || callLogPermissionGranted) &&
                (!exactTimeModeSelected || exactAlarmPermissionGranted) &&
                localNetworkGranted &&
                backgroundRequirementsGranted == true

        if (!requiredPermissionsGranted) return Status.REQUIRED_MISSING

        val optionalPermissionsGranted =
            (smsModuleEnabled || smsPermissionGranted) &&
                (callLogModuleEnabled || callLogPermissionGranted) &&
                (exactTimeModeSelected || exactAlarmPermissionGranted) &&
                notificationPermissionGranted

        return if (optionalPermissionsGranted) {
            Status.ALL_GRANTED
        } else {
            Status.OPTIONAL_MISSING
        }
    }
}
