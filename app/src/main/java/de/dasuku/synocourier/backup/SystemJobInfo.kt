package de.dasuku.synocourier.backup

import android.app.job.JobScheduler
import android.content.Context
import java.util.UUID

/**
 * Für das Ablaufprotokoll: Führt Android den Lauf als eigenen Auftrag? WorkManager startet ihn meist schon vorher
 * direkt in der App; ohne laufenden Android-Auftrag sperrt Android ihr nach 5 s das Netz. Nur lesend.
 */
object SystemJobInfo {
    // Interne Namen von WorkManager (SystemJobScheduler); ändern sie sich, steht im Protokoll „nicht gefunden“.
    private const val NAMESPACE = "androidx.work.systemjobscheduler"
    private const val EXTRA_WORK_ID = "EXTRA_WORK_SPEC_ID"

    fun describe(context: Context, workId: UUID): String = runCatching {
        val scheduler = context.getSystemService(JobScheduler::class.java).forNamespace(NAMESPACE)
        val job = scheduler.allPendingJobs.firstOrNull { it.extras.getString(EXTRA_WORK_ID) == workId.toString() }
            ?: return@runCatching "nicht gefunden"
        val reason = scheduler.getPendingJobReason(job.id)
        val state = if (reason == JobScheduler.PENDING_JOB_REASON_EXECUTING) "läuft" else "wartet (Grund $reason)"
        "$state, dringend=${if (job.isExpedited) "ja" else "nein"}"
    }.getOrElse { "unbekannt (${it.javaClass.simpleName})" }
}
