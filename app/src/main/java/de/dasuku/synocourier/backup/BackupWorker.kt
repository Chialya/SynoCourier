package de.dasuku.synocourier.backup

import android.content.Context
import androidx.work.Data
import androidx.work.Worker
import androidx.work.WorkerParameters
import de.dasuku.synocourier.security.CredentialVault

class BackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : Worker(appContext, workerParams) {

    override fun doWork(): Result {
        val app = applicationContext
        val scheduled = inputData.getBoolean(KEY_SCHEDULED, false)
        FlowLog.event(app, "WORKER", "Start (geplant=$scheduled, Versuch ${runAttemptCount + 1})")
        if (scheduled) {
            val planned = BackupRuntimeSettings.plannedAt(app)
            if (planned > 0L) {
                val delayMin = (System.currentTimeMillis() - planned) / 60000
                FlowLog.event(app, "WORKER", "Geplant: ${java.time.Instant.ofEpochMilli(planned).atZone(java.time.ZoneId.systemDefault()).toLocalTime().withNano(0)}, Verzögerung: $delayMin min")
            }
        }
        FlowLog.event(app, "SYSTEM", SystemDiagnostics.describe(app))
        if (scheduled) {
            // Ausgeschaltet: Kette endet hier bewusst.
            if (!BackupRuntimeSettings.isAutoEnabled(app)) return Result.success()
            if (!BackupScheduler.updateSuspension(app)) {
                // Erst nach 5 s nochmals prüfen, danach einmal per WorkManager-Retry erneut starten.
                // Nur wenn das nichts ändert, gilt die Voraussetzung als fehlend.
                BackupRuntimeSettings.recordNotice(
                    app,
                    "Voraussetzung (Berechtigung/Hintergrundeinstellung) wurde beim geplanten Lauf zunächst als fehlend erkannt und automatisch nachgeprüft (5 s, ggf. 1 Wiederholung)."
                )
                val recovered = runCatching { Thread.sleep(RECHECK_DELAY_MS) }.isSuccess &&
                    BackupScheduler.updateSuspension(app)
                FlowLog.event(app, "WORKER", "Voraussetzung zunächst fehlend, Nachprüfung nach ${RECHECK_DELAY_MS / 1000} s: ${if (recovered) "in Ordnung" else "weiterhin fehlend"}")
                if (!recovered && runAttemptCount < MAX_RECHECK_RETRIES) {
                    FlowLog.event(app, "WORKER", "Wiederholung durch WorkManager angefordert")
                    return Result.retry()
                }
                if (!recovered) return handleMissingRequirements()
                BackupRuntimeSettings.recordNotice(
                    app,
                    "Voraussetzung wurde beim geplanten Lauf kurzzeitig als fehlend erkannt, nach der Nachprüfung war sie wieder in Ordnung. Das Backup wurde ausgeführt."
                )
            }
        }
        return runBackupNow(scheduled)
    }

    private fun handleMissingRequirements(): Result {
        val app = applicationContext
        FlowLog.event(app, "WORKER", "Backup nicht ausgeführt: Voraussetzung fehlt. Benachrichtigung, nächster Lauf wird eingeplant")
        // Kette nie lautlos abbrechen: bei fehlender Voraussetzung warnen und den
        // nächsten Termin trotzdem einplanen, damit sich die App nach Behebung selbst erholt.
        if (BackupRuntimeSettings.hasEnabledBackupModules(app)) {
            val message = "Backup nicht ausgeführt: Eine erforderliche Berechtigung oder " +
                "Hintergrundeinstellung fehlt. Bitte die App öffnen und den Status prüfen."
            BackupRuntimeSettings.recordRun(app, false, message)
            BackupRuntimeSettings.recordNotice(app, message)
            Notifier.showRights(app, message)
        }
        if (!isStopped) {
            runCatching { BackupScheduler.scheduleNext(app, fromWorker = true) }
        }
        return Result.success()
    }

    private fun runBackupNow(scheduled: Boolean): Result {
        val config = runCatching { CredentialVault.load(applicationContext) }.getOrNull() ?: run {
            val message = "Zugangsdaten fehlen oder können nicht entschlüsselt werden. Bitte Einstellungen prüfen."
            BackupRuntimeSettings.recordRun(applicationContext, false, message)
            Notifier.show(applicationContext, false, message)
            finishScheduledRun(scheduled)
            return Result.failure(output(false, false, message))
        }

        var lastProgressAt = 0L
        val outcome = BackupManager.runBackup(applicationContext, config, fullSync = !scheduled) { progress ->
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
        FlowLog.event(applicationContext, "WORKER", "Backup beendet (${if (scheduled) "geplant" else "manuell"}): ${if (outcome.skipped) "übersprungen" else if (outcome.ok) "erfolgreich" else "fehlgeschlagen"}")
        if (!outcome.skipped) {
            val reached = if (outcome.ok) "ja" else "nein oder Fehler danach (${outcome.message.take(120)})"
            FlowLog.event(applicationContext, "NETZ", "${SystemDiagnostics.networkSummary(applicationContext)}, NAS erreicht=$reached")
        }
        runCatching { SystemDiagnostics.recheckBlockedDataStatus(applicationContext, "Worker") }
        if (scheduled) runCatching { RightsWatch.check(applicationContext) }
        if (outcome.skipped) {
            finishScheduledRun(scheduled)
            return Result.success(output(false, true, outcome.message))
        }

        val shouldRetry = scheduled &&
            !outcome.ok &&
            outcome.retryable &&
            runAttemptCount < MAX_ATTEMPTS - 1
        if (shouldRetry) return Result.retry()

        BackupRuntimeSettings.recordRun(applicationContext, outcome.ok, outcome.message, outcome.cancelled)
        // Ein vom Benutzer abgebrochenes Backup braucht keine Benachrichtigung.
        if (!outcome.cancelled) Notifier.show(applicationContext, outcome.ok, outcome.message)
        finishScheduledRun(scheduled)
        LogUploader.upload(applicationContext, config)

        val data = output(outcome.ok, false, outcome.message)
        return if (outcome.ok) Result.success(data) else Result.failure(data)
    }

    private fun output(ok: Boolean, skipped: Boolean, message: String): Data =
        Data.Builder()
            .putBoolean(KEY_OK, ok)
            .putBoolean(KEY_SKIPPED, skipped)
            .putString(KEY_MESSAGE, message.take(2_000))
            .build()

    private fun finishScheduledRun(scheduled: Boolean) {
        if (scheduled && !isStopped) {
            BackupScheduler.scheduleNext(applicationContext, fromWorker = true)
        }
    }

    companion object {
        const val KEY_SCHEDULED = "scheduled"
        const val KEY_OK = "ok"
        const val KEY_SKIPPED = "skipped"
        const val KEY_MESSAGE = "message"
        const val KEY_PROGRESS_FRACTION = "progress_fraction"
        const val KEY_PROGRESS_PHASE = "progress_phase"
        const val KEY_PROGRESS_DETAIL = "progress_detail"
        private const val MAX_ATTEMPTS = 4
        private const val RECHECK_DELAY_MS = 5_000L
        private const val MAX_RECHECK_RETRIES = 1
    }
}
