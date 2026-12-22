package de.dasuku.synocourier.backup

import java.io.IOException
import java.util.concurrent.atomic.AtomicReference

/**
 * Gemeinsame Sperre für alle Vorgänge, die NAS und Lauf-Log ([BackupLog]) benutzen:
 * Backup (manuell/automatisch) und Wiederherstellungen. Es läuft immer höchstens einer.
 * Bewusst ohne Thread-Bindung (AtomicReference statt Lock), weil Wiederherstellungen als
 * Coroutines den Thread wechseln können.
 */
object RunCoordinator {
    const val BACKUP = "Backup"
    const val RESTORE_SIGNAL = "Signal-Wiederherstellung"
    const val RESTORE_WHATSAPP = "WhatsApp-Wiederherstellung"
    const val RESTORE_SMS = "SMS-Wiederherstellung"
    const val RESTORE_CALLS = "Anruflisten-Wiederherstellung"

    // Ohne Schlusspunkt: Aufrufer hängen die Meldung meist in einen Satz mit eigenem Punkt ein.
    class BusyException(val running: String) :
        IOException("$running läuft bereits. Bitte warten, bis der Vorgang beendet ist")

    /** Vom Benutzer abgebrochenes Backup; wird an Fortschrittspunkten ausgelöst. */
    class CancelledException : RuntimeException("Backup abgebrochen")

    private val current = AtomicReference<String?>(null)
    @Volatile private var backupCancelRequested = false

    /** Abbruch des laufenden Backups anfordern (wirkt beim nächsten Fortschrittspunkt). */
    fun requestBackupCancel(): Boolean {
        if (current.get() != BACKUP) return false
        backupCancelRequested = true
        return true
    }

    fun isBackupCancelRequested(): Boolean = backupCancelRequested

    /** Wirft [CancelledException], wenn für das laufende Backup ein Abbruch angefordert wurde. */
    fun throwIfBackupCancelled() {
        if (backupCancelRequested && current.get() == BACKUP) throw CancelledException()
    }

    /** Name des laufenden Vorgangs oder null. */
    fun running(): String? = current.get()

    fun tryAcquire(label: String): Boolean =
        current.compareAndSet(null, label).also { acquired -> if (acquired && label == BACKUP) backupCancelRequested = false }

    fun release(label: String) {
        current.compareAndSet(label, null)
    }

    /** Führt [block] exklusiv aus oder wirft [BusyException], ohne das Log anzufassen. */
    inline fun <T> exclusive(label: String, block: () -> T): T {
        if (!tryAcquire(label)) throw BusyException(running() ?: "Ein anderer Vorgang")
        try {
            return block()
        } finally {
            release(label)
        }
    }
}
