package de.dasuku.synocourier.backup

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/** Reine Regeln für datierte WhatsApp-Nachrichtenordner (ohne Android-Abhängigkeit, unit-getestet). */
object WhatsAppBackupNames {
    const val PREFIX = "whatsapp-backup-"
    private val formatters = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm-ss", Locale.ROOT),
        DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm", Locale.ROOT)
    )

    fun parse(name: String): LocalDateTime? {
        val value = name.removePrefix(PREFIX)
        return formatters.firstNotNullOfOrNull { formatter ->
            try {
                LocalDateTime.parse(value, formatter)
            } catch (_: DateTimeParseException) {
                null
            }
        }
    }

    fun newest(names: Set<String>): String? =
        names.mapNotNull { name -> parse(name)?.let { name to it } }.maxByOrNull { it.second }?.first

    /**
     * Aufbewahrung auf dem NAS: alle lokalen Ordner; liegen diese an genau einem Tag,
     * zusätzlich die bis zu zwei jüngsten NAS-Ordner des letzten Vortags.
     */
    fun retained(localNames: Set<String>, remoteNames: Set<String>): Set<String> {
        val localDays = localNames.mapNotNull { parse(it)?.toLocalDate() }.toSet()
        if (localDays.size != 1) return localNames

        val currentDay = localDays.single()
        val previousDay = remoteNames.mapNotNull { name ->
            parse(name)?.toLocalDate()?.takeIf { it.isBefore(currentDay) }
        }.maxOrNull() ?: return localNames

        val previousDayBackups = remoteNames
            .filter { parse(it)?.toLocalDate() == previousDay }
            .sortedByDescending { parse(it) ?: LocalDateTime.MIN }
            .take(2)
            .toSet()
        return localNames + previousDayBackups
    }
}
