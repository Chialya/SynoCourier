package de.dasuku.synocourier

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.dasuku.synocourier.backup.BackupRuntimeSettings
import de.dasuku.synocourier.backup.FlowLog
import de.dasuku.synocourier.backup.RunCoordinator
import de.dasuku.synocourier.settings.AppSettings

/** Seite 4: Einstellungen, Module und Status des Backups. */
@Composable
internal fun BackupPage(model: MainViewModel, onPickSignalFolder: () -> Unit, onPickWhatsAppFolder: () -> Unit) {
    val context = LocalContext.current
    val switchColors = appSwitchColors()
    val lastRunPartial = remember(model.lastRunAt) { BackupRuntimeSettings.lastRunPartial(context) }
    with(model) {
        PageTitle("Backup", 4)
        Card(
            modifier = Modifier.fillMaxWidth().alpha(if (nasConfigValid) 1f else 0.45f),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Einstellungen", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                Text(
                    "Für SMS und Anrufliste wird jeweils eine Jahresdatei pro Kalenderjahr geführt. Automatische Backups ergänzen nur neue Einträge, „Jetzt sichern“ gleicht alle Jahre vollständig ab.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                // Während eines Backups nur Klicks sperren, Aussehen und Layout bleiben gleich.
                val folderPickerEnabled = nasConfigValid && !hasUnsavedNasChanges()
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Text("Zielordner innerhalb der NAS-Freigabe:", style = MaterialTheme.typography.bodyMedium)
                        if (nasTargetState == AppSettings.NasTargetState.NONE) {
                            Text(
                                "Wähle den Zielordner auf dem NAS aus.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFB3261E)
                            )
                        } else {
                            Text(
                                targetPath.ifBlank { "/home" },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (nasTargetState == AppSettings.NasTargetState.NEEDS_CONFIRM) {
                                Text(
                                    "Zielordner bitte bestätigen.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFB3261E)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .height(34.dp)
                            .alpha(if (folderPickerEnabled) 1f else 0.35f)
                            .clip(CircleShape)
                            .background(Color(0xFF303030))
                            .border(2.dp, Color(0xFF202020), CircleShape)
                            .clickable(enabled = folderPickerEnabled && !busy) { showNasFolderPicker = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Zielordner ändern", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).alpha(
                        if (!autoBackupAvailability.isAvailable) 0.45f else 1f
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Automatisches Backup", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        modifier = StandardSwitchModifier,
                        checked = dailyEnabled,
                        enabled = autoBackupAvailability.isAvailable,
                        colors = switchColors,
                        onCheckedChange = { enabled ->
                            setAutoBackup(enabled)
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Täglich um " + hourText.padStart(2, '0') + ":" + minuteText.padStart(2, '0') + " Uhr",
                        style = MaterialTheme.typography.bodyMedium)
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF303030))
                            .border(2.dp, Color(0xFF202020), CircleShape)
                            .clickable {
                                val hour = hourText.toIntOrNull()?.coerceIn(0, 23) ?: 3
                                val minute = minuteText.toIntOrNull()?.coerceIn(0, 59) ?: 0
                                TimePickerDialog(
                                    context,
                                    { _, selectedHour, selectedMinute ->
                                        hourText = selectedHour.toString()
                                        minuteText = selectedMinute.toString().padStart(2, '0')
                                        saveScheduleOnly()
                                        if (dailyEnabled) replanBackup()
                                    },
                                    hour,
                                    minute,
                                    true
                                ).show()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Uhrzeit ändern", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Nur während des Ladens")
                    Switch(
                        modifier = StandardSwitchModifier,
                        checked = requireCharging,
                        colors = switchColors,
                        onCheckedChange = {
                            requireCharging = it
                            FlowLog.event(context, "EINSTELLUNG", "Nur beim Laden ausführen: ${if (it) "an" else "aus"}")
                            saveScheduleOnly()
                            if (dailyEnabled) replanBackup()
                        }
                    )
                }
                Text("Ausführungsmodus", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f).clickable {
                            backupExecutionMode = AppSettings.MODE_WORK
                            FlowLog.event(context, "EINSTELLUNG", "Ausführungsmodus: Energiesparend (WorkManager)")
                            AppSettings.setExecutionMode(context, AppSettings.MODE_WORK)
                            // Zeitplan sofort auf den gewählten Mechanismus umstellen (WorkManager ↔ AlarmManager).
                            replanBackup()
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (backupExecutionMode == AppSettings.MODE_WORK) Color(0xFFE4EAD9) else Color(0xFFECE1CE)
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            width = if (backupExecutionMode == AppSettings.MODE_WORK) 2.dp else 1.dp,
                            color = if (backupExecutionMode == AppSettings.MODE_WORK) Color(0xFF35A853) else Color(0xFFD2C5B1)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text("Energiesparend", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold))
                            Text("WorkManager", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Card(
                        modifier = Modifier.weight(1f).clickable {
                            backupExecutionMode = AppSettings.MODE_EXACT
                            FlowLog.event(context, "EINSTELLUNG", "Ausführungsmodus: Exaktzeit")
                            AppSettings.setExecutionMode(context, AppSettings.MODE_EXACT)
                            // Zeitplan sofort auf den gewählten Mechanismus umstellen (WorkManager ↔ AlarmManager).
                            replanBackup()
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (backupExecutionMode == AppSettings.MODE_EXACT && !exactAlarmPermissionGranted) Color(0xFFFCE4E4) else if (backupExecutionMode == AppSettings.MODE_EXACT) Color(0xFFE4EAD9) else Color(0xFFECE1CE)
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            width = if (backupExecutionMode == AppSettings.MODE_EXACT) 2.dp else 1.dp,
                            color = if (backupExecutionMode == AppSettings.MODE_EXACT && !exactAlarmPermissionGranted) Color(0xFFB3261E) else if (backupExecutionMode == AppSettings.MODE_EXACT) Color(0xFF35A853) else Color(0xFFD2C5B1)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text("Exaktzeit", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold))
                            Text("AlarmManager", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                val executionDescription = if (backupExecutionMode == AppSettings.MODE_WORK) {
                    "Android verwaltet den Backup-Zeitpunkt automatisch und berücksichtigt dabei Energiesparmechanismen und Gerätezustand. Dadurch kann das Backup auch deutlich später als zur eingestellten Uhrzeit starten."
                } else {
                    "Das Backup wird möglichst genau zur eingestellten Uhrzeit gestartet. Die Berechtigung für Wecker und Erinnerungen ist erforderlich."
                }
                val showRequiredPermissionsMissingChip = !requiredBackupPermissionsGranted
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        executionDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (backupExecutionMode == AppSettings.MODE_WORK) {
                        Surface(
                            color = Color(0xFFE4F3E6),
                            contentColor = Color(0xFF236B35),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF35A853))
                        ) {
                            Text(
                                "Empfohlen",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    if (showRequiredPermissionsMissingChip) {
                        Surface(
                            color = Color(0xFFFCE4E4),
                            contentColor = Color(0xFFB3261E),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFB3261E))
                        ) {
                            Text(
                                "Berechtigungen fehlen",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Module", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Anrufliste", style = MaterialTheme.typography.bodyLarge)
                        Switch(modifier = StandardSwitchModifier, checked = callLogModuleEnabled, onCheckedChange = {
                            callLogModuleEnabled = it
                            FlowLog.event(context, "EINSTELLUNG", "Modul Anrufliste: ${if (it) "an" else "aus"}")
                            AppSettings.setCallLogEnabled(context, it)
                        }, colors = switchColors)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("SMS", style = MaterialTheme.typography.bodyLarge)
                        Switch(modifier = StandardSwitchModifier, checked = smsModuleEnabled, onCheckedChange = {
                            smsModuleEnabled = it
                            FlowLog.event(context, "EINSTELLUNG", "Modul SMS: ${if (it) "an" else "aus"}")
                            AppSettings.setSmsEnabled(context, it)
                        }, colors = switchColors)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Signal", style = MaterialTheme.typography.bodyLarge)
                        Switch(modifier = StandardSwitchModifier, checked = signalModuleEnabled, onCheckedChange = { enabled ->
                            FlowLog.event(context, "EINSTELLUNG", "Modul Signal: ${if (enabled && signalFolderValid) "an" else if (enabled) "abgelehnt (Ordner ungültig)" else "aus"}")
                            if (enabled && !signalFolderValid) {
                                signalModuleEnabled = false
                                AppSettings.setSignalEnabled(context, false)
                            } else {
                                signalModuleEnabled = enabled
                                AppSettings.setSignalEnabled(context, enabled)
                            }
                        }, colors = switchColors)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            Text("Quellordner für SignalBackups:", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                signalFolderDisplay,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(56.dp)
                                .height(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF303030))
                                .border(2.dp, Color(0xFF202020), CircleShape)
                                .clickable { onPickSignalFolder() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Ordner ändern", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    // Rot nur, wenn noch kein oder ein falscher Ordner gewählt ist.
                    if (!signalFolderValid) {
                        Text(
                            "Gib den Pfad für den Ordner SignalBackups an.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB3261E)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("WhatsApp", style = MaterialTheme.typography.bodyLarge)
                        Switch(modifier = StandardSwitchModifier, checked = whatsappModuleEnabled, onCheckedChange = { enabled ->
                            FlowLog.event(context, "EINSTELLUNG", "Modul WhatsApp: ${if (enabled && whatsappFolderValid) "an" else if (enabled) "abgelehnt (Ordner ungültig)" else "aus"}")
                            if (enabled && !whatsappFolderValid) {
                                whatsappModuleEnabled = false
                                AppSettings.setWhatsAppEnabled(context, false)
                            } else {
                                whatsappModuleEnabled = enabled
                                AppSettings.setWhatsAppEnabled(context, enabled)
                            }
                        }, colors = switchColors)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            Text("Quellordner für WhatsAppBackups:", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                whatsappFolderDisplay,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(56.dp)
                                .height(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF303030))
                                .border(2.dp, Color(0xFF202020), CircleShape)
                                .clickable { onPickWhatsAppFolder() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Ordner ändern", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (!whatsappFolderValid) {
                        Text(
                            "Gib den Pfad für den Ordner WhatsAppBackups an.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB3261E)
                        )
                    }
                }
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth().alpha(if (nasConfigValid) 1f else 0.45f),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Status", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                val backupRunning = busy || externalBackupRunning
                // Feste Höhe: Fortschrittsfeld bleibt immer eingeplant (unsichtbar im Leerlauf).
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Fortschrittsbalken dauerhaft sichtbar (im Leerlauf leer, 0 %).
                        OperationProgressPanel(
                            title = "Backup läuft",
                            stage = if (backupRunning) backupProgressDetail else "",
                            counter = if (backupRunning) backupProgressPhase else "",
                            fraction = if (backupRunning) backupProgressFraction else 0f,
                            headerVisible = backupRunning
                        )
                    }
                    if (!backupRunning) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (lastRunAt > 0L) {
                            Text(
                                buildAnnotatedString {
                                    append("Zuletzt: ${formatTimestamp(lastRunAt)} – ")
                                    withStyle(SpanStyle(color = if (lastRunOk) Color(0xFF2E7D32) else Color(0xFFB3261E))) {
                                        append(if (lastRunOk) "erfolgreich" else if (lastRunCancelled) "abgebrochen" else if (lastRunPartial) "unvollständig" else "fehlgeschlagen")
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            Text("Zuletzt: Noch kein Backup durchgeführt", style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(
                            status.ifBlank { "Noch kein Backup ausgeführt." },
                            // Begrenzt, damit der Text nicht in den dauerhaft sichtbaren Fortschrittsbalken ragt.
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (lastRunAt > 0L && !lastRunOk) Color(0xFFB3261E)
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                // Während des Backups: ausgegraut dargestellt, aber bedienbar zum Abbrechen.
                LaunchedEffect(backupRunning) { if (!backupRunning) backupCancelRequested = false }
                val disabledLook = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                    contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
                Button(
                    onClick = {
                        if (backupRunning) {
                            if (RunCoordinator.requestBackupCancel()) {
                                backupCancelRequested = true
                                FlowLog.event(context, "AKTION", "Backup-Abbruch angefordert")
                            }
                        } else runBackupNow()
                    },
                    enabled = if (backupRunning) !backupCancelRequested else nasConfigValid && nasTargetConfirmed,
                    colors = if (backupRunning) disabledLook else ButtonDefaults.buttonColors(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        when {
                            !backupRunning -> "Jetzt sichern"
                            backupCancelRequested -> "Wird abgebrochen ..."
                            else -> "Abbrechen"
                        }
                    )
                }
            }
        }
    }
}
