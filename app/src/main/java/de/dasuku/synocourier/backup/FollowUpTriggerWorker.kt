package de.dasuku.synocourier.backup

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

/** Startet den Nachlauf nach der Wartezeit. Eigener Auftrag, weil ein verzögerter Auftrag nicht dringend sein darf. */
class FollowUpTriggerWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        BackupScheduler.startFollowUp(applicationContext, inputData)
        return Result.success()
    }
}
