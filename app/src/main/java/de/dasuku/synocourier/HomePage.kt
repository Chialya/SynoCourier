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
            "Android Backup-App",
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            "Anrufliste und Messenger-Backup automatisch auf ein Synology NAS sichern.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        PageTitle("Übersicht", 1)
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
                    "App-Berechtigungen",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                )
                val permissionStatusColor = when (dashboardPermissionStatus) {
                    PermissionStatusManager.Status.REQUIRED_MISSING -> dashboardError
                    PermissionStatusManager.Status.ALL_GRANTED -> Color(0xFF2E7D32)
                    PermissionStatusManager.Status.OPTIONAL_MISSING -> PermOrange
                }
                Text(
                    when (dashboardPermissionStatus) {
                        PermissionStatusManager.Status.REQUIRED_MISSING -> "Berechtigungen fehlen"
                        PermissionStatusManager.Status.ALL_GRANTED -> "Alle Berechtigungen vorhanden"
                        PermissionStatusManager.Status.OPTIONAL_MISSING -> "Notwendige Berechtigungen vorhanden"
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
                    "Verbindungstest: ",
                    nasOk,
                    if (nasAt > 0L) formatTimestamp(nasAt) else "nicht getestet"
                )

                Spacer(Modifier.height(8.dp))
                Text("Backup-Module", style = MaterialTheme.typography.titleMedium)
                listOf(
                    "Anrufliste" to callLogModuleEnabled,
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
                Text("Backup-Zeitplan", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (scheduleActive) "Aktiviert (täglich ${hourText.padStart(2, '0')}:${minuteText.padStart(2, '0')} Uhr)"
                    else "Deaktiviert",
                    color = if (scheduleActive) Color(0xFF2E7D32) else dashboardError,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (scheduleActive && requireCharging) {
                    Text(
                        "Wird nur während des Ladens ausgeführt!",
                        color = dashboardError,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (lastRunAt > 0L) {
                    DashboardResultLine(
                        "Zuletzt: ",
                        lastRunOk,
                        formatTimestamp(lastRunAt) + if (lastRunCancelled) " (abgebrochen)" else if (lastRunPartial) " (unvollständig)" else ""
                    )
                } else {
                    Text("Zuletzt: Noch kein Backup durchgeführt", style = MaterialTheme.typography.bodyMedium)
                }
                if (noticeText.isNotBlank()) {
                    Text(
                        "Hinweis (${formatTimestamp(noticeAt)}): $noticeText",
                        color = dashboardError,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    TextButton(onClick = {
                        BackupRuntimeSettings.clearNotice(context)
                        noticeText = ""
                        noticeAt = 0L
                    }) { Text("Hinweis ausblenden") }
                }
            }
        }
    }
}
