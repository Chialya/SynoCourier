package de.dasuku.synocourier.backup

/** Regeln, ob Signal/WhatsApp gerade eine Sicherung schreibt (ohne Android-Abhängigkeit, unit-getestet). */
object FolderActivity {
    /** Letzte Änderung jünger als dies: Es wird vermutlich noch geschrieben. */
    const val BUSY_WINDOW_MS = 5 * 60_000L
    /**
     * Kürzere Ruhezeit im Nachlauf: Er startet 5 Minuten nach dem ersten Versuch. Endet die Sicherung erst kurz
     * nach diesem Versuch, wäre sie mit dem vollen Fenster fälschlich noch „in Arbeit“.
     */
    const val FOLLOW_UP_WINDOW_MS = 60_000L
    /** Ältere vorläufige Ordner sind Reste einer abgebrochenen Sicherung und werden ignoriert. */
    private const val TEMPORARY_STALE_MS = 60 * 60_000L
    private const val TEMPORARY_SUFFIX = "-tmp"

    /** Nachrichtenordner mit letzter Änderung (null = unbekannt). */
    data class Folder(val name: String, val lastModified: Long?)

    /** Vorläufiger Name während des Schreibens, z. B. `signal-backup-2026-12-30-07-05-32-tmp`. */
    fun isTemporary(name: String): Boolean = name.endsWith(TEMPORARY_SUFFIX)

    fun changedWithin(times: List<Long?>, now: Long, windowMs: Long): Boolean =
        times.any { it != null && it <= now && now - it < windowMs }

    /**
     * Wird an den Nachrichtenordnern [folders] gerade gearbeitet? Ja bei einem aktuellen vorläufigen Ordner oder
     * wenn kurz nach einer Änderung nicht genau zwei fertige Ordner da sind (alter Ordner noch nicht gelöscht).
     */
    fun isWriting(folders: List<Folder>, now: Long, windowMs: Long): Boolean {
        val (temporary, finished) = folders.partition { isTemporary(it.name) }
        return changedWithin(temporary.map { it.lastModified }, now, TEMPORARY_STALE_MS) ||
            (finished.size != 2 && changedWithin(finished.map { it.lastModified }, now, windowMs))
    }
}
