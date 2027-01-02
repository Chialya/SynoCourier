package de.dasuku.synocourier.backup

import android.content.Context
import androidx.work.Data
import androidx.work.WorkInfo
import androidx.work.Worker
import androidx.work.WorkerParameters
import de.dasuku.synocourier.backup.modules.BackupProgress
import de.dasuku.synocourier.backup.modules.ModuleState
import de.dasuku.synocourier.backup.modules.ModuleStatus
import de.dasuku.synocourier.backup.modules.isPartial
import de.dasuku.synocourier.backup.modules.updatedWith
import de.dasuku.synocourier.security.CredentialVault
import de.dasuku.synocourier.settings.AppSettings
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

class BackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : Worker(appContext, workerParams) {

    override fun doWork(): Result {
        // Ein angehaltener und der dafür neu gestartete Lauf nacheinander: Endet der neue vorzeitig, sperrt Android
        // dem noch laufenden alten das Netz.
        return if (inputData.getBoolean(KEY_SCHEDULED, false)) synchronized(scheduledRunLock) { run() } else run()
    }

    /** Zeitpunkt und Grund festhalten; WorkManager startet den Lauf danach selbst neu. */
    override fun onStopped() {
        FlowLog.event(applicationContext, "WORKER", "Von Android angehalten: ${StopReasons.describe(stopReason)}, Android-Auftrag: ${SystemJobInfo.describe(applicationContext, id)}")
    }

    private fun run(): Result {
        val app = applicationContext
        val scheduled = inputData.getBoolean(KEY_SCHEDULED, false)
        // Während des Wartens auf den vorherigen Lauf selbst angehalten: Der nächste Start übernimmt.
        if (scheduled && isStopped) return Result.retry()
        // Von Android angehalten, aber trotzdem fertig geworden: nicht noch einmal ausführen.
        if (scheduled && BackupRuntimeSettings.handledRunId(app) == id.toString()) return Result.success()
        FlowLog.event(app, "WORKER", "Start (${kind(scheduled)}, Versuch ${runAttemptCount + 1})")
        val planned = inputData.getLong(KEY_PLANNED_AT, 0L)
        if (scheduled && planned > 0L) {
            val delayMin = (System.currentTimeMillis() - planned) / 60000
            FlowLog.event(app, "WORKER", "Geplant: ${java.time.Instant.ofEpochMilli(planned).atZone(java.time.ZoneId.systemDefault()).toLocalTime().withNano(0)}, Verzögerung: $delayMin min")
        }
        FlowLog.event(app, "SYSTEM", SystemDiagnostics.describe(app))
        FlowLog.event(app, "WORKER", "Android-Auftrag beim Start: ${SystemJobInfo.describe(app, id)}")
        runCatching { SmsAppReminder.check(app) }
        if (!scheduled) return runBackupNow(scheduled = false)
        val result = runScheduled()
        // Wartet der Lauf erneut auf Netz, führt Android ihn unter derselben ID noch einmal aus.
        if (result != Result.retry()) BackupRuntimeSettings.setHandledRunId(app, id.toString())
        runCatching { BackupScheduler.ensurePlanned(app) }
        return result
    }

    /** Art des Laufs für das Ablaufprotokoll. */
    private fun kind(scheduled: Boolean): String = when {
        scheduled -> "geplant"
        inputData.getStringArray(KEY_FOLLOW_UP_MODULES) != null -> "Nachlauf"
        else -> "manuell"
    }

    private fun runScheduled(): Result {
        val app = applicationContext
        if (!BackupRuntimeSettings.isAutoEnabled(app)) return Result.success()
        // Der Lauf kann lange auf Netz gewartet haben; das Ladekabel ist dann vielleicht schon ab.
        if (AppSettings.schedule(app).requireCharging && !RunConditions.isPluggedIn(app)) {
            BackupScheduler.skipWithoutPower(app)
            return Result.success()
        }
        if (!BackupScheduler.updateSuspension(app)) {
            // Möglicher Auslesefehler: nach 5 s genau einmal nachprüfen.
            val recovered = runCatching { Thread.sleep(RECHECK_DELAY_MS) }.isSuccess &&
                BackupScheduler.updateSuspension(app)
            FlowLog.event(app, "WORKER", "Voraussetzung zunächst fehlend, Nachprüfung nach ${RECHECK_DELAY_MS / 1000} s: ${if (recovered) "in Ordnung" else "weiterhin fehlend"}")
            if (!recovered) return handleMissingRequirements()
            BackupRuntimeSettings.recordNotice(
                app,
                tr(R.string.voraussetzung_wurde_beim_geplanten_lauf)
            )
        }
        return runBackupNow(scheduled = true)
    }

    private fun handleMissingRequirements(): Result {
        val app = applicationContext
        FlowLog.event(app, "WORKER", "Backup nicht ausgeführt: Voraussetzung fehlt. Der nächste Termin bleibt geplant")
        if (BackupRuntimeSettings.hasEnabledBackupModules(app)) {
            val message = tr(R.string.backup_nicht_ausgefuehrt_eine_erforderliche)
            BackupRuntimeSettings.recordRun(app, false, message)
            BackupRuntimeSettings.recordNotice(app, message)
            Notifier.showRights(app, message)
        }
        return Result.success()
    }

    private fun runBackupNow(scheduled: Boolean): Result {
        val config = runCatching { CredentialVault.load(applicationContext) }.getOrNull() ?: run {
            val message = tr(R.string.zugangsdaten_fehlen_oder_koennen_nicht)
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
        // Manuelle Backups laufen unabhängig vom Schalter „Nur über WLAN“ (Merker fehlt = aus).
        val wifiOnly = inputData.getBoolean(KEY_WIFI_ONLY, false)
        val automatic = scheduled || followUpModules != null
        var outcome = BackupManager.runBackup(
            applicationContext,
            config,
            fullSync = !scheduled,
            onlyModules = followUpModules,
            isFollowUp = followUpModules != null,
            wifiOnly = wifiOnly,
            onProgress = onProgress
        )
        if (automatic && (handOver(outcome) || waitAgain(outcome, wifiOnly))) return Result.retry()
        if (scheduled && !outcome.ok && outcome.retryable) {
            FlowLog.event(applicationContext, "WORKER", "Backup fehlgeschlagen (${outcome.message.take(120)}), zweiter Versuch nach ${RECHECK_DELAY_MS / 1000} s")
            Thread.sleep(RECHECK_DELAY_MS)
            if (handOver(outcome)) return Result.retry()
            // Schon gesicherte Module nicht wiederholen; ohne Modulergebnis (z. B. Anmeldung) alle.
            val first = outcome.modules
            val failed = first.filter { it.retryable }.map { it.label }.toSet().ifEmpty { null }
            val second = BackupManager.runBackup(applicationContext, config, fullSync = false, onlyModules = failed, wifiOnly = wifiOnly, onProgress = onProgress)
            outcome = if (failed == null) second else second.completing(first, failed)
            if (handOver(outcome) || waitAgain(outcome, wifiOnly)) return Result.retry()
        }
        FlowLog.event(applicationContext, "WORKER", "Backup beendet (${kind(scheduled)}): ${if (outcome.skipped) "übersprungen" else if (outcome.ok) "erfolgreich" else "fehlgeschlagen"}")
        FlowLog.event(applicationContext, "WORKER", "Android-Auftrag am Ende: ${SystemJobInfo.describe(applicationContext, id)}")
        if (!outcome.skipped) {
            val reached = if (outcome.ok) "ja" else "nein oder Fehler danach (${outcome.message.take(120)})"
            FlowLog.event(applicationContext, "NETZ", "${SystemDiagnostics.networkSummary(applicationContext)}, nur über WLAN=${if (wifiOnly) "an" else "aus"}, NAS erreicht=$reached")
        }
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
            if (deferred.isNotEmpty()) BackupScheduler.scheduleFollowUp(applicationContext, deferred, wifiOnly)
            else if (outcome.modules.isNotEmpty()) runCatching { BackupScheduler.cancelFollowUp(applicationContext) }
        }
        // Ein vom Benutzer abgebrochenes Backup braucht keine Benachrichtigung.
        if (!outcome.cancelled) Notifier.show(applicationContext, outcome.ok, outcome.message, outcome.modules.isPartial())
        // Nach gescheiterter Anmeldung nicht noch einmal anmelden (Sperre durch zu viele Fehlversuche).
        if (CredentialVault.lastNasContactOk(applicationContext)) LogUploader.upload(applicationContext, config, wifiOnly)

        val data = output(outcome.ok, false, outcome.message)
        return if (outcome.ok) Result.success(data) else Result.failure(data)
    }

    /**
     * Gescheitert, weil Android den Lauf angehalten hat: nicht weitermachen und nichts melden, WorkManager startet
     * ihn neu. Nach einem Abbruch durch die App selbst käme kein neuer Start, dann gilt das Ergebnis.
     */
    private fun handOver(outcome: BackupManager.Outcome): Boolean {
        if (outcome.ok || outcome.cancelled || outcome.skipped || !outcome.retryable) return false
        if (!isStopped || stopReason == WorkInfo.STOP_REASON_CANCELLED_BY_APP) return false
        FlowLog.event(applicationContext, "WORKER", "Angehaltener Lauf beendet; der Neustart durch Android übernimmt")
        return true
    }

    /** Netz während des Laufs verloren: kein Fehler, der Lauf wartet unter seiner Netz-Bedingung weiter. */
    private fun waitAgain(outcome: BackupManager.Outcome, wifiOnly: Boolean): Boolean {
        if (outcome.ok || outcome.cancelled || outcome.skipped || !outcome.retryable) return false
        val network = RunConditions.network(applicationContext)
        val lost = if (wifiOnly) !RunConditions.usesWifi(applicationContext) else !network.internet
        if (!lost) return false
        FlowLog.event(applicationContext, "NETZ", "Netz während des Backups verloren: ${RunConditions.describe(network, wifiOnly)}")
        BackupScheduler.reportWaiting(
            applicationContext,
            if (wifiOnly) RunConditions.Waiting.WIFI else RunConditions.Waiting.INTERNET
        )
        return true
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
        const val KEY_WIFI_ONLY = "wifi_only"
        const val KEY_FOLLOW_UP_MODULES = "follow_up_modules"
        const val KEY_OK = "ok"
        const val KEY_SKIPPED = "skipped"
        const val KEY_MESSAGE = "message"
        const val KEY_PROGRESS_FRACTION = "progress_fraction"
        const val KEY_PROGRESS_PHASE = "progress_phase"
        const val KEY_PROGRESS_DETAIL = "progress_detail"
        private const val RECHECK_DELAY_MS = 5_000L
        private val scheduledRunLock = Any()
    }
}
