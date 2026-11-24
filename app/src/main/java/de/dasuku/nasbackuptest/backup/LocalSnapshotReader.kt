package de.dasuku.nasbackuptest.backup

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.CallLog
import android.provider.Telephony
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone

object LocalSnapshotReader {

    fun readSms(context: Context, year: Int, createdAt: Long): JSONObject =
        readProvider(context, Telephony.Sms.CONTENT_URI, "sms", "date", year, createdAt)

    fun readCalls(context: Context, year: Int, createdAt: Long): JSONObject =
        readProvider(context, CallLog.Calls.CONTENT_URI, "calls", CallLog.Calls.DATE, year, createdAt)

    private fun readProvider(
        context: Context,
        uri: Uri,
        dataset: String,
        dateColumn: String,
        year: Int,
        createdAt: Long
    ): JSONObject {
        val start = yearStartMillis(year)
        val end = yearStartMillis(year + 1)
        val records = JSONArray()

        val cursor = context.contentResolver.query(
            uri,
            null,
            "$dateColumn >= ? AND $dateColumn < ?",
            arrayOf(start.toString(), end.toString()),
            "$dateColumn ASC"
        ) ?: throw IllegalStateException("Der Android-Datenanbieter für $dataset lieferte keinen Cursor.")

        cursor.use { c ->
            while (c.moveToNext()) records.put(readRow(c))
        }

        return JSONObject()
            .put("formatVersion", 1)
            .put("dataset", dataset)
            .put("year", year)
            .put("createdAt", createdAt)
            .put("timeZone", TimeZone.getDefault().id)
            .put("recordCount", records.length())
            .put("records", records)
    }

    private fun readRow(cursor: Cursor): JSONObject {
        val row = JSONObject()
        for (index in cursor.columnNames.indices) {
            val name = cursor.getColumnName(index)
            val value: Any = when (cursor.getType(index)) {
                Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(index)
                Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(index)
                Cursor.FIELD_TYPE_STRING -> cursor.getString(index)
                Cursor.FIELD_TYPE_BLOB -> Base64.encodeToString(cursor.getBlob(index), Base64.NO_WRAP)
                else -> JSONObject.NULL
            }
            row.put(name, value)
        }
        return row
    }

    private fun yearStartMillis(year: Int): Long {
        return Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
