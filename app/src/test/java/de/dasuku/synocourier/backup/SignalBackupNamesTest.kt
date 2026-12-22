package de.dasuku.synocourier.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SignalBackupNamesTest {
    private fun n(stamp: String) = "signal-backup-$stamp"

    @Test fun parsesBothFormats() {
        assertNotNull(SignalBackupNames.parse(n("2026-12-19-03-00-12")))
        assertNotNull(SignalBackupNames.parse(n("2026-12-19-03-00")))
        assertNull(SignalBackupNames.parse(n("2026-13-19-03-00")))
        assertNull(SignalBackupNames.parse("irgendwas"))
    }

    @Test fun newestPicksLatest() =
        assertEquals(n("2026-12-19-03-00-00"), SignalBackupNames.newest(setOf(n("2026-12-18-03-00-00"), n("2026-12-19-03-00-00"), "kaputt")))

    // Fall A: beide lokalen Ordner am selben Tag → zwei jüngste NAS-Ordner des letzten Vortags bleiben zusätzlich.
    @Test fun sameDayKeepsTwoNewestOfPreviousDay() {
        val local = setOf(n("2026-12-19-03-00-00"), n("2026-12-19-12-00-00"))
        val remote = local + setOf(
            n("2026-12-17-03-00-00"),
            n("2026-12-18-01-00-00"), n("2026-12-18-03-00-00"), n("2026-12-18-12-00-00")
        )
        assertEquals(local + setOf(n("2026-12-18-03-00-00"), n("2026-12-18-12-00-00")), SignalBackupNames.retained(local, remote))
    }

    // Fall B: lokale Ordner an verschiedenen Tagen → nur die lokalen bleiben.
    @Test fun differentDaysKeepsOnlyLocal() {
        val local = setOf(n("2026-12-18-03-00-00"), n("2026-12-19-03-00-00"))
        val remote = local + n("2026-12-17-03-00-00")
        assertEquals(local, SignalBackupNames.retained(local, remote))
    }

    @Test fun noPreviousDayOnNasKeepsOnlyLocal() {
        val local = setOf(n("2026-12-19-03-00-00"), n("2026-12-19-12-00-00"))
        assertEquals(local, SignalBackupNames.retained(local, local))
    }
}
