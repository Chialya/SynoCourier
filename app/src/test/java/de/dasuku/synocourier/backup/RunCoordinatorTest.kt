package de.dasuku.synocourier.backup

import org.junit.After
import de.dasuku.synocourier.StringResources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class RunCoordinatorTest {
    @Before fun useGermanTexts() = StringResources.install()

    @After fun cleanup() {
        RunCoordinator.release(RunCoordinator.BACKUP)
        RunCoordinator.release(RunCoordinator.RESTORE_CALLS)
        RunCoordinator.release(RunCoordinator.RESTORE_SIGNAL)
    }

    @Test fun onlyOneRunAtATime() {
        assertTrue(RunCoordinator.tryAcquire(RunCoordinator.BACKUP))
        assertFalse(RunCoordinator.tryAcquire(RunCoordinator.RESTORE_SIGNAL))
        assertEquals(RunCoordinator.BACKUP, RunCoordinator.running())
    }

    @Test fun releaseOnlyByOwner() {
        assertTrue(RunCoordinator.tryAcquire(RunCoordinator.BACKUP))
        RunCoordinator.release(RunCoordinator.RESTORE_CALLS)
        assertEquals(RunCoordinator.BACKUP, RunCoordinator.running())
        RunCoordinator.release(RunCoordinator.BACKUP)
        assertNull(RunCoordinator.running())
    }

    @Test fun restoreBlockedWhileBackupRuns() {
        assertTrue(RunCoordinator.tryAcquire(RunCoordinator.BACKUP))
        try {
            RunCoordinator.exclusive(RunCoordinator.RESTORE_CALLS) { fail("darf nicht laufen") }
            fail("BusyException erwartet")
        } catch (e: RunCoordinator.BusyException) {
            assertEquals(RunCoordinator.BACKUP, e.running)
            assertEquals("Backup läuft bereits. Bitte warten, bis der Vorgang beendet ist", e.message)
        }
    }

    @Test fun exclusiveReleasesAfterException() {
        try {
            RunCoordinator.exclusive(RunCoordinator.RESTORE_SIGNAL) { throw IllegalStateException("x") }
        } catch (_: IllegalStateException) {
        }
        assertNull(RunCoordinator.running())
    }
}
