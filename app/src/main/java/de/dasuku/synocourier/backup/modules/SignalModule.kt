package de.dasuku.synocourier.backup.modules

import android.content.Context
import de.dasuku.synocourier.backup.SignalBackupSynchronizer
import de.dasuku.synocourier.settings.AppSettings

/** Signal: Abgleich des SAF-Ordners SignalBackups (Logik in [SignalBackupSynchronizer]). */
object SignalModule : BackupModule {
    override val label = "Signal"
    override val requiredPermissions: List<String> = emptyList()

    override fun isEnabled(context: Context): Boolean = AppSettings.isSignalEnabled(context)

    override fun backup(ctx: RunContext): ModuleResult =
        ModuleResult(SignalBackupSynchronizer.sync(ctx.app, ctx.client, ctx.basePath, ctx::report))
}
