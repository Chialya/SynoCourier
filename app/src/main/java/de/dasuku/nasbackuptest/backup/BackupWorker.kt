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
            return Result.success()
        }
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
    }
}
