package de.dasuku.synocourier.backup.modules

import android.content.Context
import de.dasuku.synocourier.backup.SignalBackupSynchronizer
import de.dasuku.synocourier.backup.SignalBusyException
import de.dasuku.synocourier.settings.AppSettings
import de.dasuku.synocourier.network.NasException

/** Signal: Abgleich des SAF-Ordners SignalBackups (Logik in [SignalBackupSynchronizer]). */
object SignalModule : BackupModule {
    override val label = "Signal"
    override val requiredPermissions: List<String> = emptyList()

    override fun isEnabled(context: Context): Boolean = AppSettings.isSignalEnabled(context)

    override fun backup(ctx: RunContext): ModuleResult = try {
        ModuleResult(SignalBackupSynchronizer.sync(ctx.app, ctx.client, ctx.basePath, ctx.isFollowUp, ctx::report))
    } catch (e: SignalBusyException) {
        // Signal schreibt gerade: auslassen, genau ein Nachlauf nach 5 Minuten (plant der BackupWorker);
        // schreibt Signal dann noch immer, Fehlermeldung.
        if (ctx.isFollowUp) {
            throw NasException("Signal schreibt auch nach 5 Minuten noch eine Sicherung. Bitte später „Jetzt sichern“.", false)
        }
        ModuleResult("Signal: Sicherung läuft gerade in Signal, wird in 5 Minuten nachgeholt", deferred = true)
    }
}
