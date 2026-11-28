package de.dasuku.synocourier.backup

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.CallLog
import android.provider.Telephony
import android.util.Base64
import android.util.JsonWriter
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStreamWriter
import java.time.LocalDate
import java.time.ZoneId

/** Schreibt SMS bzw. Anrufe zeilenweise in eine JSON-Datei statt alle Datensätze im RAM zu sammeln. */
object SnapshotExporter {
    fun exportSms(context: Context, target: File, year: Int, zone: ZoneId): Int =
        export(context, target, "sms", Telephony.Sms.CONTENT_URI, Telephony.Sms.DATE, year, zone)

    fun exportCalls(context: Context, target: File, year: Int, zone: ZoneId): Int =
        export(context, target, "calls", CallLog.Calls.CONTENT_URI, CallLog.Calls.DATE, year, zone)

    private fun export(
        context: Context,
        target: File,
        dataset: String,
        uri: Uri,
        dateColumn: String,
        year: Int,
        zone: ZoneId
    ): Int {
        val start = LocalDate.of(year, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = LocalDate.of(year + 1, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val cursor = context.contentResolver.query(
            uri,
            null,
            "$dateColumn >= ? AND $dateColumn < ?",
            arrayOf(start.toString(), end.toString()),
            "$dateColumn ASC"
        ) ?: throw IOException("Der Android-Datenanbieter für $dataset lieferte keinen Cursor.")

        cursor.use { c ->
            JsonWriter(
                OutputStreamWriter(BufferedOutputStream(FileOutputStream(target)), Charsets.UTF_8)
            ).use { writer ->
                writer.setIndent("  ")
                writer.beginObject()
                writer.name("formatVersion").value(1)
                writer.name("dataset").value(dataset)
                writer.name("year").value(year)
                writer.name("createdAt").value(System.currentTimeMillis())
                writer.name("timeZone").value(zone.id)
                writer.name("records")
                writer.beginArray()

                var count = 0
                while (c.moveToNext()) {
                    writeRow(c, writer)
                    count++
                }

                writer.endArray()
                writer.name("recordCount").value(count)
                writer.endObject()
                return count
            }
        }
    }

    private fun writeRow(cursor: Cursor, writer: JsonWriter) {
        writer.beginObject()
        for (index in cursor.columnNames.indices) {
            writer.name(cursor.getColumnName(index))
            when (cursor.getType(index)) {
                Cursor.FIELD_TYPE_NULL -> writer.nullValue()
                Cursor.FIELD_TYPE_INTEGER -> writer.value(cursor.getLong(index))
                Cursor.FIELD_TYPE_FLOAT -> writer.value(cursor.getDouble(index))
                Cursor.FIELD_TYPE_STRING -> writer.value(cursor.getString(index))
                Cursor.FIELD_TYPE_BLOB -> writer.value(Base64.encodeToString(cursor.getBlob(index), Base64.NO_WRAP))
                else -> writer.nullValue()
            }
        }
        writer.endObject()
    }
}
