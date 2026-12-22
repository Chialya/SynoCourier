package de.dasuku.synocourier.backup

import android.content.Context
import androidx.work.Data
import androidx.work.Worker
import androidx.work.WorkerParameters
import de.dasuku.synocourier.backup.modules.BackupProgress
import de.dasuku.synocourier.backup.modules.ModuleState
import de.dasuku.synocourier.backup.modules.ModuleStatus
import de.dasuku.synocourier.backup.modules.isPartial
import de.dasuku.synocourier.backup.modules.updatedWith
import de.dasuku.synocourier.security.CredentialVault

class BackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : Worker(appContext, workerParams) {

    override fun doWork(): Result {
        val app = applicationContext
        val scheduled = inputData.getBoolean(KEY_SCHEDULED, false)
        // Von Android angehalten, aber trotzdem fertig geworden: nicht noch einmal ausführen.
        if (scheduled && BackupRuntimeSettings.handledRunId(app) == id.toString()) return Result.success()
        FlowLog.event(app, "WORKER", "Start (geplant=$scheduled, Versuch ${runAttemptCount + 1})")
        val planned = inputData.getLong(KEY_PLANNED_AT, 0L)
        if (scheduled && planned > 0L) {
            val delayMin = (System.currentTimeMillis() - planned) / 60000
            FlowLog.event(app, "WORKER", "Geplant: ${java.time.Instant.ofEpochMilli(planned).atZone(java.time.ZoneId.systemDefault()).toLocalTime().withNano(0)}, Verzögerung: $delayMin min")
        }
        FlowLog.event(app, "SYSTEM", SystemDiagnostics.describe(app))
        runCatching { SmsAppReminder.check(app) }
        if (!scheduled) return runBackupNow(scheduled = false)
        val result = runScheduled()
        BackupRuntimeSettings.setHandledRunId(app, id.toString())
        runCatching { BackupScheduler.ensurePlanned(app) }
        return result
    }

    private fun runScheduled(): Result {
        val app = applicationContext
        if (!BackupRuntimeSettings.isAutoEnabled(app)) return Result.success()
        if (!BackupScheduler.updateSuspension(app)) {
            // Möglicher Auslesefehler: nach 5 s genau einmal nachprüfen.
            val recovered = runCatching { Thread.sleep(RECHECK_DELAY_MS) }.isSuccess &&
                BackupScheduler.updateSuspension(app)
            FlowLog.event(app, "WORKER", "Voraussetzung zunächst fehlend, Nachprüfung nach ${RECHECK_DELAY_MS / 1000} s: ${if (recovered) "in Ordnung" else "weiterhin fehlend"}")
            if (!recovered) return handleMissingRequirements()
            BackupRuntimeSettings.recordNotice(
                app,
                "Voraussetzung wurde beim geplanten Lauf kurzzeitig als fehlend erkannt, nach der Nachprüfung war sie wieder in Ordnung. Das Backup wurde ausgeführt."
            )
        }
        return runBackupNow(scheduled = true)
    }

    private fun handleMissingRequirements(): Result {
        val app = applicationContext
        FlowLog.event(app, "WORKER", "Backup nicht ausgeführt: Voraussetzung fehlt. Der nächste Termin bleibt geplant")
        if (BackupRuntimeSettings.hasEnabledBackupModules(app)) {
            val message = "Backup nicht ausgeführt: Eine erforderliche Berechtigung oder " +
                "Hintergrundeinstellung fehlt. Bitte die App öffnen und den Status prüfen."
            BackupRuntimeSettings.recordRun(app, false, message)
            BackupRuntimeSettings.recordNotice(app, message)
            Notifier.showRights(app, message)
        }
        return Result.success()
    }

    private fun runBackupNow(scheduled: Boolean): Result {
        val config = runCatching { CredentialVault.load(applicationContext) }.getOrNull() ?: run {
            val message = "Zugangsdaten fehlen oder können nicht entschlüsselt werden. Bitte Einstellungen prüfen."
            BackupRuntimeSettings.recordRun(applicationContext, false, message)
            Notifier.show(applicationContext, false, message)
            return Result.failure(output(false, false, message))
        }

        var lastProgressAt = 0L
        val onProgress: (BackupProgress) -> Unit = { progress ->
            // Anzeige-Fortschritt gedrosselt (max. 4×/s), damit viele Signal-Dateien WorkManager nicht fluten.
            val now = System.currentTimeMillis()
            if (now - lastProgressAt >= 250L) {
                lastProgressAt = now
                setProgressAsync(
                    Data.Builder()
                        .putFloat(KEY_PROGRESS_FRACTION, progress.fraction ?: -1f)
                        .putString(KEY_PROGRESS_PHASE, progress.phase)
                        .putString(KEY_PROGRESS_DETAIL, progress.detail.take(300))
                        .build()
                )
            }
        }
        val followUpModules = inputData.getStringArray(KEY_FOLLOW_UP_MODULES)?.toSet()
        var outcome = BackupManager.runBackup(
            applicationContext,
            config,
            fullSync = !scheduled,
            onlyModules = followUpModules,
            isFollowUp = followUpModules != null,
            onProgress = onProgress
        )
        if (scheduled && !outcome.ok && outcome.retryable) {
            FlowLog.event(applicationContext, "WORKER", "Backup fehlgeschlagen (${outcome.message.take(120)}), zweiter Versuch nach ${RECHECK_DELAY_MS / 1000} s")
            Thread.sleep(RECHECK_DELAY_MS)
            // Schon gesicherte Module nicht wiederholen; ohne Modulergebnis (z. B. Anmeldung) alle.
            val first = outcome.modules
            val failed = first.filter { it.retryable }.map { it.label }.toSet().ifEmpty { null }
            val second = BackupManager.runBackup(applicationContext, config, fullSync = false, onlyModules = failed, onProgress = onProgress)
            outcome = if (failed == null) second else second.completing(first, failed)
        }
        FlowLog.event(applicationContext, "WORKER", "Backup beendet (${if (scheduled) "geplant" else "manuell"}): ${if (outcome.skipped) "übersprungen" else if (outcome.ok) "erfolgreich" else "fehlgeschlagen"}")
        if (!outcome.skipped) {
            val reached = if (outcome.ok) "ja" else "nein oder Fehler danach (${outcome.message.take(120)})"
            FlowLog.event(applicationContext, "NETZ", "${SystemDiagnostics.networkSummary(applicationContext)}, NAS erreicht=$reached")
        }
        runCatching { SystemDiagnostics.recheckBlockedDataStatus(applicationContext, "Worker") }
        if (scheduled) runCatching { RightsWatch.check(applicationContext) }
        if (outcome.skipped) {
            return Result.success(output(false, true, outcome.message))
        }

        if (followUpModules != null) {
            // Die Ergebnisse der übrigen Module aus dem vorherigen Lauf bleiben stehen.
            val previous = BackupRuntimeSettings.lastRunModules(applicationContext)
            outcome = outcome.completing(previous, followUpModules)
            // Dazwischen ist ein anderer Lauf ausgefallen: dessen Meldung nicht mit „erfolgreich“ überdecken.
            if (previous.isNotEmpty() || !outcome.ok) record(outcome)
        } else {
            record(outcome)
            val deferred = outcome.modules.filter { it.state == ModuleState.DEFERRED }.map { it.label }
            if (deferred.isNotEmpty()) BackupScheduler.scheduleFollowUp(applicationContext, deferred)
            else if (outcome.modules.isNotEmpty()) runCatching { BackupScheduler.cancelFollowUp(applicationContext) }
        }
        // Ein vom Benutzer abgebrochenes Backup braucht keine Benachrichtigung.
        if (!outcome.cancelled) Notifier.show(applicationContext, outcome.ok, outcome.message, outcome.modules.isPartial())
        // Nach gescheiterter Anmeldung nicht noch einmal anmelden (Sperre durch zu viele Fehlversuche).
        if (CredentialVault.lastNasContactOk(applicationContext)) LogUploader.upload(applicationContext, config)

        val data = output(outcome.ok, false, outcome.message)
        return if (outcome.ok) Result.success(data) else Result.failure(data)
    }

    private fun record(outcome: BackupManager.Outcome) =
        BackupRuntimeSettings.recordRun(applicationContext, outcome.ok, outcome.message, outcome.cancelled, outcome.modules)

    /** Fügt das Ergebnis eines Laufs, der nur [labels] sichern sollte, in die [earlier]en Ergebnisse ein. */
    private fun BackupManager.Outcome.completing(
        earlier: List<ModuleStatus>,
        labels: Set<String>
    ): BackupManager.Outcome {
        if (cancelled || skipped) return this
        val newer = modules.ifEmpty { labels.map { ModuleStatus.failed(it, message, retryable) } }
        return BackupManager.Outcome.of(earlier.updatedWith(newer))
    }

    private fun output(ok: Boolean, skipped: Boolean, message: String): Data =
        Data.Builder()
            .putBoolean(KEY_OK, ok)
            .putBoolean(KEY_SKIPPED, skipped)
            .putString(KEY_MESSAGE, message.take(2_000))
            .build()

    companion object {
        const val KEY_SCHEDULED = "scheduled"
        const val KEY_PLANNED_AT = "planned_at"
        const val KEY_FOLLOW_UP_MODULES = "follow_up_modules"
        const val KEY_OK = "ok"
        const val KEY_SKIPPED = "skipped"
        const val KEY_MESSAGE = "message"
        const val KEY_PROGRESS_FRACTION = "progress_fraction"
        const val KEY_PROGRESS_PHASE = "progress_phase"
        const val KEY_PROGRESS_DETAIL = "progress_detail"
        private const val RECHECK_DELAY_MS = 5_000L
    }
}
