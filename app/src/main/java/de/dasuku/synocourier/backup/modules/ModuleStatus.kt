package de.dasuku.synocourier.backup.modules

import de.dasuku.synocourier.backup.RunCoordinator
import de.dasuku.synocourier.network.NasException
import java.io.IOException

enum class ModuleState { SAVED, DEFERRED, FAILED }

/** Ergebnis eines Moduls in einem Lauf; [text] ist die fertige Ergebniszeile. */
data class ModuleStatus(
    val label: String,
    val state: ModuleState,
    val text: String,
    val retryable: Boolean = false
) {
    companion object {
        fun failed(label: String, reason: String, retryable: Boolean) =
            ModuleStatus(label, ModuleState.FAILED, "$label: nicht gesichert. ${reason.removePrefix("$label: ")}", retryable)
    }
}

fun List<ModuleStatus>.allOk(): Boolean = none { it.state == ModuleState.FAILED }

/** Mindestens ein Modul gesichert, mindestens eines gescheitert. */
fun List<ModuleStatus>.isPartial(): Boolean = !allOk() && any { it.state == ModuleState.SAVED }

/** Eine Zeile je Modul; Fehler zuerst, damit sie in gekürzten Anzeigen sichtbar bleiben. */
fun List<ModuleStatus>.message(): String =
    sortedBy { it.state != ModuleState.FAILED }
        .map { it.text.trim().removeSuffix(".") }
        .filter { it.isNotBlank() }
        .joinToString("\n")

/** Übernimmt die Ergebnisse eines späteren Laufs einzelner Module; alle übrigen bleiben stehen. */
fun List<ModuleStatus>.updatedWith(newer: List<ModuleStatus>): List<ModuleStatus> {
    val byLabel = newer.associateBy { it.label }
    return map { byLabel[it.label] ?: it } + newer.filter { new -> none { it.label == new.label } }
}

/**
 * Führt die Module nacheinander aus. Der Fehler eines Moduls hält die übrigen nicht auf.
 * Nur zwei Fälle beenden den Durchgang: „Abbrechen“ und eine gescheiterte Neuanmeldung am NAS
 * ([loginLost]) – dann gelten die restlichen Module mit demselben Grund als nicht gesichert,
 * ohne weitere Anmeldeversuche (Kontosperre).
 */
fun <M> runEachModule(
    modules: List<M>,
    label: (M) -> String,
    loginLost: () -> Boolean,
    onFailure: (M, Exception) -> Unit = { _, _ -> },
    backup: (Int, M) -> ModuleResult
): List<ModuleStatus> {
    val results = ArrayList<ModuleStatus>()
    for ((index, module) in modules.withIndex()) {
        RunCoordinator.throwIfBackupCancelled()
        try {
            val result = backup(index, module)
            val state = if (result.deferred) ModuleState.DEFERRED else ModuleState.SAVED
            results += ModuleStatus(label(module), state, result.summary)
        } catch (e: RunCoordinator.CancelledException) {
            throw e
        } catch (e: Exception) {
            onFailure(module, e)
            val retryable = (e as? NasException)?.retryable ?: true
            val reason = failureReason(e)
            results += ModuleStatus.failed(label(module), reason, retryable)
            if (loginLost()) {
                modules.drop(index + 1).mapTo(results) { ModuleStatus.failed(label(it), reason, retryable) }
                break
            }
        }
    }
    return results
}

private fun failureReason(e: Exception): String = when (e) {
    is MissingPermissionException -> "Die Berechtigung fehlt."
    is SecurityException -> "Android hat den Zugriff verweigert."
    is NasException -> e.message ?: "NAS-Kommunikation fehlgeschlagen."
    is IOException -> "Export fehlgeschlagen: ${e.message ?: "Dateifehler"}."
    else -> "Backup fehlgeschlagen: ${e.message ?: e.javaClass.simpleName}."
}

class MissingPermissionException(permission: String) : SecurityException("Berechtigung fehlt: $permission")
