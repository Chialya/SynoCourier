package de.dasuku.synocourier

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.dasuku.synocourier.backup.BackupRuntimeSettings
import de.dasuku.synocourier.permissions.PermissionStatusManager

/** Seite 1: Übersicht. */
@Composable
internal fun HomePage(model: MainViewModel) {
    val context = LocalContext.current
    val lastRunPartial = remember(model.lastRunAt) { BackupRuntimeSettings.lastRunPartial(context) }
    with(model) {
        Text(
            tr(R.string.android_backup_app),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            tr(R.string.anrufliste_und_messenger_backup_automatisch),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        PageTitle(tr(R.string.uebersicht), 1)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val dashboardError = Color(0xFFB3261E)
                Text(
                    tr(R.string.app_berechtigungen),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                )
                val permissionStatusColor = when (dashboardPermissionStatus) {
                    PermissionStatusManager.Status.REQUIRED_MISSING -> dashboardError
                    PermissionStatusManager.Status.ALL_GRANTED -> Color(0xFF2E7D32)
                    PermissionStatusManager.Status.OPTIONAL_MISSING -> PermOrange
                }
                Text(
                    when (dashboardPermissionStatus) {
                        PermissionStatusManager.Status.REQUIRED_MISSING -> tr(R.string.berechtigungen_fehlen)
                        PermissionStatusManager.Status.ALL_GRANTED -> tr(R.string.alle_berechtigungen_vorhanden)
                        PermissionStatusManager.Status.OPTIONAL_MISSING -> tr(R.string.notwendige_berechtigungen_vorhanden)
                    },
                    color = permissionStatusColor,
                    style = MaterialTheme.typography.bodyMedium
                )

                Spacer(Modifier.height(8.dp))
                Text("Synology NAS", style = MaterialTheme.typography.titleMedium)
                // Ohne gültigen Test immer rot; sonst letzter NAS-Kontakt (Test, Backup, Ordnerauswahl).
                val nasOk = connectionTestSuccessful && (nasContactAt == 0L || nasContactOk)
                val nasAt = if (connectionTestSuccessful) maxOf(nasContactAt, connectionTestAt) else 0L
                DashboardResultLine(
                    tr(R.string.verbindungstest),
                    nasOk,
                    if (nasAt > 0L) formatTimestamp(nasAt) else tr(R.string.nicht_getestet)
                )

                Spacer(Modifier.height(8.dp))
                Text(tr(R.string.backup_module), style = MaterialTheme.typography.titleMedium)
                listOf(
                    tr(R.string.anrufliste) to callLogModuleEnabled,
                    "SMS" to smsModuleEnabled,
                    "Signal" to signalModuleEnabled,
                    "WhatsApp" to whatsappModuleEnabled
                ).forEach { (label, enabled) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            if (enabled) "✓" else "✕",
                            color = if (enabled) Color(0xFF2E7D32) else dashboardError,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(tr(R.string.backup_zeitplan), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (scheduleActive) tr(R.string.aktiviert_taeglich_uhr, hourText.padStart(2, '0'), minuteText.padStart(2, '0'))
                    else tr(R.string.deaktiviert),
                    color = if (scheduleActive) Color(0xFF2E7D32) else dashboardError,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (scheduleActive && requireCharging) {
                    Text(
                        tr(R.string.wird_nur_waehrend_des_ladens_ausgefuehrt),
                        color = dashboardError,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (lastRunAt > 0L) {
                    DashboardResultLine(
                        tr(R.string.zuletzt_2),
                        lastRunOk,
                        formatTimestamp(lastRunAt).let { if (lastRunCancelled) tr(R.string.abgebrochen_2, it) else if (lastRunPartial) tr(R.string.unvollstaendig_2, it) else it }
                    )
                } else {
                    Text(tr(R.string.zuletzt_noch_kein_backup_durchgefuehrt), style = MaterialTheme.typography.bodyMedium)
                }
                if (noticeText.isNotBlank()) {
                    Text(
                        tr(R.string.hinweis_2, formatTimestamp(noticeAt), noticeText),
                        color = dashboardError,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    TextButton(onClick = {
                        BackupRuntimeSettings.clearNotice(context)
                        noticeText = ""
                        noticeAt = 0L
                    }) { Text(tr(R.string.hinweis_ausblenden)) }
                }
            }
        }
    }
}
