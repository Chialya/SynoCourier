package de.dasuku.synocourier.backup

import java.io.IOException
import java.util.concurrent.atomic.AtomicReference
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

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
        IOException(tr(R.string.laeuft_bereits_bitte_warten_bis_der_vorgang, displayName(running)))

    /** Vom Benutzer abgebrochenes Backup; wird an Fortschrittspunkten ausgelöst. */
    class CancelledException : RuntimeException(tr(R.string.backup_abgebrochen_2))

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

    /** Anzeigename in der eingestellten Sprache; die Konstanten selbst sind nur interne Schlüssel. */
    fun displayName(label: String?): String = when (label) {
        BACKUP -> tr(R.string.backup)
        RESTORE_SIGNAL -> tr(R.string.wiederherstellung_2, "Signal")
        RESTORE_WHATSAPP -> tr(R.string.wiederherstellung_2, "WhatsApp")
        RESTORE_SMS -> tr(R.string.sms_wiederherstellung)
        RESTORE_CALLS -> tr(R.string.anruflisten_wiederherstellung)
        else -> tr(R.string.ein_anderer_vorgang)
    }

    /** Schlüssel des laufenden Vorgangs oder null. */
    fun running(): String? = current.get()

    fun tryAcquire(label: String): Boolean =
        current.compareAndSet(null, label).also { acquired -> if (acquired && label == BACKUP) backupCancelRequested = false }

    fun release(label: String) {
        current.compareAndSet(label, null)
    }

    /** Führt [block] exklusiv aus oder wirft [BusyException], ohne das Log anzufassen. */
    inline fun <T> exclusive(label: String, block: () -> T): T {
        if (!tryAcquire(label)) throw BusyException(running().orEmpty())
        try {
            return block()
        } finally {
            release(label)
        }
    }
}
