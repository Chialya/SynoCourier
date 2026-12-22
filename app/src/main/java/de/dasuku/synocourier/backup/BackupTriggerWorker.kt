package de.dasuku.synocourier.backup

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

/** Termin im Modus Energiesparend: plant den nächsten Termin und startet oder überspringt das Backup. */
class BackupTriggerWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        BackupScheduler.onPlannedTime(applicationContext)
        return Result.success()
    }
}
