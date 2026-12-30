package de.dasuku.synocourier.backup

import de.dasuku.synocourier.backup.RunConditions.NetworkState
import de.dasuku.synocourier.backup.RunConditions.Waiting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RunConditionsTest {
    private val none = NetworkState(wifi = false, internet = false, mobileBlocked = false)
    private val mobile = none.copy(internet = true)
    private val wifi = mobile.copy(wifi = true)

    private fun waiting(state: NetworkState, wifiOnly: Boolean = false, foreground: Boolean = false) =
        RunConditions.waitingFor(state, wifiOnly, foreground)

    @Test fun wifiNeverWaitsEvenIfMobileDataIsBlocked() {
        assertNull(waiting(wifi.copy(mobileBlocked = true)))
        assertNull(waiting(wifi.copy(mobileBlocked = true), wifiOnly = true))
    }

    @Test fun mobileDataIsUsedWhenSwitchIsOff() = assertNull(waiting(mobile))

    @Test fun blockedMobileDataWaitsOnlyInBackground() {
        assertEquals(Waiting.MOBILE_BLOCKED, waiting(mobile.copy(mobileBlocked = true)))
        assertNull(waiting(mobile.copy(mobileBlocked = true), foreground = true))
    }

    @Test fun missingInternetIsReportedAsSuch() {
        assertEquals(Waiting.INTERNET, waiting(none))
        assertEquals(Waiting.INTERNET, waiting(none.copy(mobileBlocked = true)))
    }

    @Test fun wifiOnlyIgnoresMobileData() {
        assertEquals(Waiting.WIFI, waiting(mobile, wifiOnly = true))
        assertEquals(Waiting.WIFI, waiting(mobile.copy(mobileBlocked = true), wifiOnly = true, foreground = true))
        assertEquals(Waiting.WIFI, waiting(none, wifiOnly = true))
    }
}
