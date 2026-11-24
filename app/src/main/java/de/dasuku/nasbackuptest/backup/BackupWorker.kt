package de.dasuku.nasbackuptest.backup

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import de.dasuku.nasbackuptest.security.CredentialVault

class BackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : Worker(appContext, workerParams) {

    override fun doWork(): Result {
        val config = try {
            CredentialVault.load(applicationContext)
        } catch (e: Exception) {
            return Result.failure()
        } ?: return Result.failure()

        return try {
            BackupManager.runBackup(applicationContext, config)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
