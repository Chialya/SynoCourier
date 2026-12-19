package de.dasuku.synocourier.backup

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import de.dasuku.synocourier.security.CredentialVault

class BackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : Worker(appContext, workerParams) {

    override fun doWork(): Result {
        val scheduled = inputData.getBoolean(KEY_SCHEDULED, false)
        if (scheduled && !BackupRuntimeSettings.isAutoRunnable(applicationContext)) {
            // Erst nach 5 s nochmals prüfen, danach einmal per WorkManager-Retry erneut starten.
            // Nur wenn das nichts ändert, gilt die Voraussetzung als fehlend.
            BackupRuntimeSettings.recordNotice(
                applicationContext,
                "Voraussetzung (Berechtigung/Hintergrundeinstellung) wurde beim geplanten Lauf zunächst als fehlend erkannt und automatisch nachgeprüft (5 s, ggf. 1 Wiederholung)."
            )
            val recovered = runCatching { Thread.sleep(RECHECK_DELAY_MS) }.isSuccess &&
                BackupRuntimeSettings.isAutoRunnable(applicationContext)
            if (!recovered && BackupRuntimeSettings.isAutoEnabled(applicationContext) &&
                !BackupRuntimeSettings.isAutoSuspended(applicationContext) &&
                runAttemptCount < MAX_RECHECK_RETRIES
            ) {
                return Result.retry()
            }
            if (!recovered) return handleMissingRequirements()
            BackupRuntimeSettings.recordNotice(
                applicationContext,
                "Voraussetzung wurde beim geplanten Lauf kurzzeitig als fehlend erkannt, nach der Nachprüfung war sie wieder in Ordnung. Das Backup wurde ausgeführt."
            )
        }
        return runBackupNow(scheduled)
    }

    private fun handleMissingRequirements(): Result {
        // Kette nie lautlos abbrechen: bei fehlender Voraussetzung warnen und den
        // nächsten Lauf trotzdem einplanen, damit sich die App selbst erholt.
        if (BackupRuntimeSettings.isAutoEnabled(applicationContext) &&
            !BackupRuntimeSettings.isAutoSuspended(applicationContext)
        ) {
            if (BackupRuntimeSettings.hasEnabledBackupModules(applicationContext)) {
                val message = "Backup nicht ausgeführt: Eine erforderliche Berechtigung oder " +
                    "Hintergrundeinstellung fehlt. Bitte die App öffnen und den Status prüfen."
                BackupRuntimeSettings.recordRun(applicationContext, false, message)
                BackupRuntimeSettings.recordNotice(applicationContext, message)
                Notifier.show(applicationContext, false, message)
            }
            if (!isStopped) {
                runCatching {
                    BackupScheduler.scheduleNext(applicationContext, fromWorker = true, force = true)
                }
            }
        }
        return Result.success()
    }

    private fun runBackupNow(scheduled: Boolean): Result {
        val config = runCatching { CredentialVault.load(applicationContext) }.getOrNull() ?: run {
            val message = "Zugangsdaten fehlen oder können nicht entschlüsselt werden. Bitte Einstellungen prüfen."
            BackupRuntimeSettings.recordRun(applicationContext, false, message)
            Notifier.show(applicationContext, false, message)
            finishScheduledRun(scheduled)
            return Result.failure()
        }

        val outcome = BackupManager.runBackup(applicationContext, config)
        if (outcome.skipped) {
            finishScheduledRun(scheduled)
            return Result.success()
        }

        val shouldRetry = scheduled &&
            !outcome.ok &&
            outcome.retryable &&
            runAttemptCount < MAX_ATTEMPTS - 1
        if (shouldRetry) return Result.retry()

        BackupRuntimeSettings.recordRun(applicationContext, outcome.ok, outcome.message)
        Notifier.show(applicationContext, outcome.ok, outcome.message)
        finishScheduledRun(scheduled)

        return if (outcome.ok) Result.success() else Result.failure()
    }

    private fun finishScheduledRun(scheduled: Boolean) {
        if (scheduled && !isStopped) {
            BackupScheduler.scheduleNext(applicationContext, fromWorker = true)
        }
    }

    companion object {
        const val KEY_SCHEDULED = "scheduled"
        private const val MAX_ATTEMPTS = 4
        private const val RECHECK_DELAY_MS = 5_000L
        private const val MAX_RECHECK_RETRIES = 1
    }
}
