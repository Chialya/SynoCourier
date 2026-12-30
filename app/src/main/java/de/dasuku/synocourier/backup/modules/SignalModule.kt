package de.dasuku.synocourier.backup.modules

import android.content.Context
import de.dasuku.synocourier.backup.SignalBackupSynchronizer
import de.dasuku.synocourier.backup.SignalBusyException
import de.dasuku.synocourier.settings.AppSettings
import de.dasuku.synocourier.network.NasException
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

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
            throw NasException(tr(R.string.schreibt_auch_nach_5_minuten_noch_eine, "Signal"), false)
        }
        ModuleResult(tr(R.string.sicherung_laeuft_gerade_in_wird_in_5_minuten, "Signal"), deferred = true)
    }
}
