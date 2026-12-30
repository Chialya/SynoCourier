package de.dasuku.synocourier.backup

/**
 * Reine Regeln für die Sicherung des kompletten WhatsApp-Ordners (ohne Android-Abhängigkeit, unit-getestet).
 * Pfade sind relativ zum Ordner `WhatsApp`.
 */
object WhatsAppSyncPlan {
    /** Name des Quellordners auf dem Handy und der Kopie auf dem NAS (unter [REMOTE_ROOT]). */
    const val FOLDER = "WhatsApp"
    const val SOURCE_PATH = "Android/media/com.whatsapp/WhatsApp"
    const val REMOTE_ROOT = "WhatsAppBackups"
    /** Beiseitegelegter NAS-Stand, wenn auf dem Handy ein ganz anderer Chatverlauf liegt. */
    const val PREVIOUS_PREFIX = "WhatsApp-alt-"
    /** Auf dem Handy Gelöschtes bleibt so lange auf dem NAS (Entscheidung D). */
    const val DELETE_DELAY_MS = 2 * 24 * 60 * 60_000L

    /** Zwischennamen beim Ersetzen einer NAS-Datei. */
    const val NEW_SUFFIX = ".syno-neu"
    const val OLD_SUFFIX = ".syno-alt"

    private const val DATABASES = "Databases/"
    private const val MEDIA = "Media/"

    data class Stamp(val size: Long, val modified: Long?)

    /** Stand des letzten Laufs: gesicherte Fassung je Datei und seit wann eine Datei auf dem Handy fehlt. */
    data class State(val files: Map<String, Stamp> = emptyMap(), val missingSince: Map<String, Long> = emptyMap())

    data class Deletions(val due: List<String>, val missingSince: Map<String, Long>)

    fun isValidSource(displayPath: String): Boolean = displayPath.trim('/') == SOURCE_PATH

    fun isTemporary(path: String): Boolean = path.endsWith(NEW_SUFFIX) || path.endsWith(OLD_SUFFIX)

    fun isDatabase(path: String): Boolean = path.startsWith(DATABASES)

    /** Aktuelle vollständige Chat-Sicherung, z. B. `Databases/msgstore.db.crypt14`. */
    fun isMainDatabase(path: String): Boolean = path.startsWith("${DATABASES}msgstore.db.crypt")

    /**
     * WhatsApp schreibt Chat-Dateien unter gleichem Namen neu, deshalb zählt neben der Größe das Änderungsdatum.
     * Medien haben eindeutige Namen: Ohne gespeicherten Stand (Neuinstallation) genügt dort die gleiche Größe.
     */
    fun needsUpload(path: String, local: Stamp, remoteSize: Long?, saved: Stamp?): Boolean = when {
        remoteSize != local.size -> true
        saved != null && local.modified != null -> saved != local
        else -> !path.startsWith(MEDIA)
    }

    /** Chats zuerst (klein und am wichtigsten), die vollständige Sicherung als letzte davon; danach der Rest. */
    fun uploadOrder(paths: Collection<String>): List<String> =
        paths.sortedWith(compareBy({ if (isDatabase(it)) 0 else if (it.startsWith(MEDIA)) 2 else 1 }, { isMainDatabase(it) }, { it }))

    /**
     * Was auf dem NAS gelöscht werden darf. Chat-Dateien sofort: Sie bauen aufeinander auf, übrig gebliebene
     * Teilsicherungen eines älteren Stands würden bei der Wiederherstellung nicht zum neuen passen. Alles andere
     * erst nach [DELETE_DELAY_MS] seit dem Lauf, in dem es zum ersten Mal fehlte.
     */
    fun deletions(local: Set<String>, remote: Set<String>, missingSince: Map<String, Long>, now: Long): Deletions {
        val missing = remote.filter { it !in local && !isTemporary(it) }
        val since = missing.filterNot(::isDatabase).associateWith { path -> missingSince[path]?.takeIf { it <= now } ?: now }
        val due = missing.filter { isDatabase(it) || now - since.getValue(it) >= DELETE_DELAY_MS }
        return Deletions(due.sorted(), since)
    }

    /**
     * Gehören Handy und NAS zum selben Chatverlauf? WhatsApp benennt Sicherungen um, verändert sie dabei aber nicht;
     * mindestens eine gleich große Chat-Datei ist deshalb immer auf beiden Seiten vorhanden. Ein frisch
     * eingerichtetes WhatsApp darf den gesicherten Verlauf nicht überschreiben.
     */
    fun sameHistory(local: Map<String, Long>, remote: Map<String, Long>): Boolean {
        val remoteSizes = remote.filterKeys { isChatFile(it) }.values.toSet()
        return remoteSizes.isEmpty() || local.any { (path, size) -> isChatFile(path) && size in remoteSizes }
    }

    private fun isChatFile(path: String) = path.startsWith("${DATABASES}msgstore") && !isTemporary(path)
}
