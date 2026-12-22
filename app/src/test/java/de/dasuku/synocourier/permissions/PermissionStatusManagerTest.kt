package de.dasuku.synocourier.permissions

import de.dasuku.synocourier.permissions.PermissionStatusManager.Status
import org.junit.Assert.assertEquals
import org.junit.Test

class PermissionStatusManagerTest {
    private val all = PermissionState(
        sms = true, callLog = true, writeCallLog = true, notifications = true,
        localNetwork = true, exactAlarm = true, defaultSmsApp = false
    )

    private fun input(
        p: PermissionState = all,
        sms: Boolean = true,
        calls: Boolean = true,
        exact: Boolean = false,
        background: Boolean? = true
    ) = RequirementInput(sms, calls, exact, p, background)

    @Test fun allGranted() = assertEquals(Status.ALL_GRANTED, PermissionStatusManager.evaluate(input()))

    @Test fun smsMissingOnlyRequiredWhenModuleActive() {
        val p = all.copy(sms = false)
        assertEquals(Status.REQUIRED_MISSING, PermissionStatusManager.evaluate(input(p, sms = true)))
        assertEquals(Status.OPTIONAL_MISSING, PermissionStatusManager.evaluate(input(p, sms = false)))
    }

    @Test fun exactAlarmOnlyRequiredInExactMode() {
        val p = all.copy(exactAlarm = false)
        assertEquals(Status.REQUIRED_MISSING, PermissionStatusManager.evaluate(input(p, exact = true)))
        assertEquals(Status.OPTIONAL_MISSING, PermissionStatusManager.evaluate(input(p, exact = false)))
    }

    @Test fun localNetworkAlwaysRequired() =
        assertEquals(Status.REQUIRED_MISSING, PermissionStatusManager.evaluate(input(all.copy(localNetwork = false), sms = false, calls = false)))

    @Test fun unknownBackgroundCountsAsMissing() {
        assertEquals(Status.REQUIRED_MISSING, PermissionStatusManager.evaluate(input(background = null)))
        assertEquals(Status.REQUIRED_MISSING, PermissionStatusManager.evaluate(input(background = false)))
    }

    @Test fun notificationsAreOptional() =
        assertEquals(Status.OPTIONAL_MISSING, PermissionStatusManager.evaluate(input(all.copy(notifications = false))))
}
