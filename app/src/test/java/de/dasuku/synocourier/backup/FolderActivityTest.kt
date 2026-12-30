package de.dasuku.synocourier.backup

import de.dasuku.synocourier.backup.FolderActivity.BUSY_WINDOW_MS
import de.dasuku.synocourier.backup.FolderActivity.FOLLOW_UP_WINDOW_MS
import de.dasuku.synocourier.backup.FolderActivity.Folder
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderActivityTest {
    private val now = 1_800_000_000_000L
    private fun folder(stamp: String, ageMs: Long?) = Folder("signal-backup-$stamp", ageMs?.let { now - it })
    private val day = 24 * 60 * 60_000L
    private val finished = listOf(folder("2026-12-28-01-00-00", 2 * day), folder("2026-12-29-01-00-00", day))

    // Fall vom 30.12.2026: Signal hat seine Sicherung eine Sekunde vorher begonnen.
    @Test fun freshTemporaryFolderIsWriting() =
        assertTrue(FolderActivity.isWriting(finished + folder("2026-12-30-07-05-32-tmp", 1_000), now, BUSY_WINDOW_MS))

    @Test fun temporaryFolderStillWritingInFollowUp() =
        assertTrue(FolderActivity.isWriting(finished + folder("2026-12-30-07-05-32-tmp", 6 * 60_000L), now, FOLLOW_UP_WINDOW_MS))

    @Test fun abandonedTemporaryFolderIsIgnored() =
        assertFalse(FolderActivity.isWriting(finished + folder("2026-12-28-07-05-32-tmp", 2 * day), now, BUSY_WINDOW_MS))

    @Test fun twoFinishedFoldersAreIdle() = assertFalse(FolderActivity.isWriting(finished, now, BUSY_WINDOW_MS))

    // Neuer Ordner fertig, ältester noch nicht gelöscht.
    @Test fun thirdFolderRightAfterBackupIsWriting() =
        assertTrue(FolderActivity.isWriting(finished + folder("2026-12-30-07-05-32", 2_000), now, BUSY_WINDOW_MS))

    @Test fun wrongFolderCountWithoutRecentChangeIsNoActivity() =
        assertFalse(FolderActivity.isWriting(finished.take(1), now, BUSY_WINDOW_MS))

    // Sicherung endete 20 s nach dem ersten Versuch: Der Nachlauf 5 min später darf nicht mehr scheitern.
    @Test fun followUpAcceptsBackupFinishedShortlyAfterFirstAttempt() {
        val changed = listOf(now - (BUSY_WINDOW_MS - 20_000L))
        assertTrue(FolderActivity.changedWithin(changed, now, BUSY_WINDOW_MS))
        assertFalse(FolderActivity.changedWithin(changed, now, FOLLOW_UP_WINDOW_MS))
    }
}
