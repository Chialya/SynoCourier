package de.dasuku.synocourier.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WhatsAppBackupNamesTest {
    private fun n(stamp: String) = "whatsapp-backup-$stamp"

    @Test fun parsesBothFormats() {
        assertNotNull(WhatsAppBackupNames.parse(n("2026-12-19-03-00-12")))
        assertNotNull(WhatsAppBackupNames.parse(n("2026-12-19-03-00")))
        assertNull(WhatsAppBackupNames.parse(n("2026-13-19-03-00")))
        assertNull(WhatsAppBackupNames.parse("irgendwas"))
    }

    @Test fun newestPicksLatest() =
        assertEquals(n("2026-12-19-03-00-00"), WhatsAppBackupNames.newest(setOf(n("2026-12-18-03-00-00"), n("2026-12-19-03-00-00"), "kaputt")))

    // Fall A: beide lokalen Ordner am selben Tag → zwei jüngste NAS-Ordner des letzten Vortags bleiben zusätzlich.
    @Test fun sameDayKeepsTwoNewestOfPreviousDay() {
        val local = setOf(n("2026-12-19-03-00-00"), n("2026-12-19-12-00-00"))
        val remote = local + setOf(
            n("2026-12-17-03-00-00"),
            n("2026-12-18-01-00-00"), n("2026-12-18-03-00-00"), n("2026-12-18-12-00-00")
        )
        assertEquals(local + setOf(n("2026-12-18-03-00-00"), n("2026-12-18-12-00-00")), WhatsAppBackupNames.retained(local, remote))
    }

    // Fall B: lokale Ordner an verschiedenen Tagen → nur die lokalen bleiben.
    @Test fun differentDaysKeepsOnlyLocal() {
        val local = setOf(n("2026-12-18-03-00-00"), n("2026-12-19-03-00-00"))
        val remote = local + n("2026-12-17-03-00-00")
        assertEquals(local, WhatsAppBackupNames.retained(local, remote))
    }

    @Test fun noPreviousDayOnNasKeepsOnlyLocal() {
        val local = setOf(n("2026-12-19-03-00-00"), n("2026-12-19-12-00-00"))
        assertEquals(local, WhatsAppBackupNames.retained(local, local))
    }
}
