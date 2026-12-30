package de.dasuku.synocourier.backup

import de.dasuku.synocourier.backup.WhatsAppSyncPlan.DELETE_DELAY_MS
import de.dasuku.synocourier.backup.WhatsAppSyncPlan.Stamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppSyncPlanTest {
    private val now = 1_800_000_000_000L
    private val main = "Databases/msgstore.db.crypt14"
    private val increment = "Databases/msgstore-increment-1.db.crypt14"
    private val photo = "Media/WhatsApp Images/IMG-1.jpg"

    @Test fun onlyTheWhatsAppFolderIsValid() {
        assertTrue(WhatsAppSyncPlan.isValidSource("/Android/media/com.whatsapp/WhatsApp"))
        assertFalse(WhatsAppSyncPlan.isValidSource("/Android/media/com.whatsapp"))
        assertFalse(WhatsAppSyncPlan.isValidSource("/WhatsAppBackups"))
        assertFalse(WhatsAppSyncPlan.isValidSource(""))
    }

    @Test fun sameSizeButNewDateIsUploadedAgain() {
        assertTrue(WhatsAppSyncPlan.needsUpload(increment, Stamp(5800, now), 5800, Stamp(5800, now - 1)))
        assertFalse(WhatsAppSyncPlan.needsUpload(increment, Stamp(5800, now), 5800, Stamp(5800, now)))
    }

    @Test fun missingOrDifferentRemoteFileIsUploaded() {
        assertTrue(WhatsAppSyncPlan.needsUpload(photo, Stamp(10, now), null, Stamp(10, now)))
        assertTrue(WhatsAppSyncPlan.needsUpload(photo, Stamp(10, now), 9, Stamp(10, now)))
    }

    @Test fun withoutSavedStateOnlyMediaIsTrustedBySize() {
        assertFalse(WhatsAppSyncPlan.needsUpload(photo, Stamp(10, now), 10, null))
        assertTrue(WhatsAppSyncPlan.needsUpload(main, Stamp(10, now), 10, null))
        assertTrue(WhatsAppSyncPlan.needsUpload("Backups/wa.db.crypt14", Stamp(10, now), 10, null))
    }

    @Test fun chatsAreUploadedFirstWithMainFileLastOfThem() =
        assertEquals(listOf(increment, main, "Backups/a", photo), WhatsAppSyncPlan.uploadOrder(listOf(photo, main, "Backups/a", increment)))

    @Test fun deletedPhotoStaysTwoDays() {
        val first = WhatsAppSyncPlan.deletions(setOf(main), setOf(main, photo), emptyMap(), now)
        assertEquals(emptyList<String>(), first.due)
        assertEquals(mapOf(photo to now), first.missingSince)
        assertTrue(WhatsAppSyncPlan.deletions(setOf(main), setOf(main, photo), first.missingSince, now + DELETE_DELAY_MS - 1).due.isEmpty())
        assertEquals(listOf(photo), WhatsAppSyncPlan.deletions(setOf(main), setOf(main, photo), first.missingSince, now + DELETE_DELAY_MS).due)
    }

    @Test fun reappearedFileIsForgotten() =
        assertTrue(WhatsAppSyncPlan.deletions(setOf(photo), setOf(photo), mapOf(photo to 1L), now).missingSince.isEmpty())

    @Test fun clockSetBackRestartsTheDelay() =
        assertEquals(mapOf(photo to now), WhatsAppSyncPlan.deletions(emptySet(), setOf(photo), mapOf(photo to now + 5), now).missingSince)

    @Test fun outdatedChatFilesAreRemovedAtOnce() =
        assertEquals(listOf(increment), WhatsAppSyncPlan.deletions(setOf(main), setOf(main, increment), emptyMap(), now).due)

    @Test fun temporaryFilesAreNoDeletions() =
        assertTrue(WhatsAppSyncPlan.deletions(emptySet(), setOf(photo + WhatsAppSyncPlan.NEW_SUFFIX), emptyMap(), now).missingSince.isEmpty())

    @Test fun renamedBackupStillBelongsToSameHistory() =
        assertTrue(WhatsAppSyncPlan.sameHistory(mapOf(main to 760L, "Databases/msgstore-2026-12-26.1.db.crypt14" to 752L), mapOf(main to 752L)))

    @Test fun freshWhatsAppIsAnotherHistory() =
        assertFalse(WhatsAppSyncPlan.sameHistory(mapOf(main to 90L, photo to 752L), mapOf(main to 752L)))

    @Test fun emptyNasAcceptsAnyHistory() =
        assertTrue(WhatsAppSyncPlan.sameHistory(mapOf(main to 90L), mapOf(photo to 90L)))
}
