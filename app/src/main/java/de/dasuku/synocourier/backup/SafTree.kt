package de.dasuku.synocourier.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.io.IOException
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

/** Gemeinsamer Zugriff auf SAF-Ordnerbäume (Signal-Sync, Signal-Restore). Eine Abfrage pro Ordner, keine DocumentFile-Suche. */
object SafTree {
    /** Eintrag eines Ordners; [size] ist null bei Ordnern oder wenn der Anbieter keine Größe liefert. */
    data class Child(val id: String, val name: String, val isDirectory: Boolean, val size: Long?, val lastModified: Long? = null)

    fun rootId(tree: Uri): String = DocumentsContract.getTreeDocumentId(tree)

    fun documentUri(tree: Uri, documentId: String): Uri = DocumentsContract.buildDocumentUriUsingTree(tree, documentId)

    fun hasPersistedPermission(context: Context, uri: Uri, write: Boolean): Boolean =
        context.contentResolver.persistedUriPermissions.any {
            it.uri == uri && if (write) it.isWritePermission else it.isReadPermission
        }

    /** Gültiger Einzelname ohne Pfadanteile, sonst null. */
    fun safeName(raw: String?): String? =
        raw?.takeIf { it.isNotBlank() && it != "." && it != ".." && !it.contains('/') && !it.contains('\\') }

    /** Listet die direkten Kinder; Namen werden roh geliefert (Prüfung über [safeName] beim Aufrufer). */
    fun children(context: Context, tree: Uri, parentId: String, listError: String): List<Child> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED)
        val cursor = context.contentResolver.query(uri, columns, null, null, null) ?: throw IOException(listError)
        return cursor.use { c ->
            val idCol = c.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID)
            val nameCol = c.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME)
            val mimeCol = c.getColumnIndexOrThrow(Document.COLUMN_MIME_TYPE)
            val sizeCol = c.getColumnIndexOrThrow(Document.COLUMN_SIZE)
            val modifiedCol = c.getColumnIndex(Document.COLUMN_LAST_MODIFIED)
            buildList {
                while (c.moveToNext()) {
                    val isDir = c.getString(mimeCol) == Document.MIME_TYPE_DIR
                    add(
                        Child(
                            id = c.getString(idCol) ?: throw IOException(tr(R.string.ungueltige_dokument_id)),
                            name = c.getString(nameCol).orEmpty(),
                            isDirectory = isDir,
                            size = if (isDir || c.isNull(sizeCol)) null else c.getLong(sizeCol),
                            lastModified = if (modifiedCol < 0 || c.isNull(modifiedCol)) null else c.getLong(modifiedCol)
                        )
                    )
                }
            }
        }
    }

    /** Dokument-ID des eindeutigen Unterordners [name] oder null; mehrere gleichnamige Ordner sind ein Fehler. */
    fun findDirectory(context: Context, tree: Uri, parentId: String, name: String, listError: String): String? {
        val matches = children(context, tree, parentId, listError).filter { it.isDirectory && it.name == name }
        if (matches.size > 1) throw IOException(tr(R.string.mehrere_ordner_im_signal_ordner_gefunden, name))
        return matches.firstOrNull()?.id
    }
}
