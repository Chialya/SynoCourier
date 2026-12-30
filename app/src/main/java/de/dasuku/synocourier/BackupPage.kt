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
import de.dasuku.synocourier.backup.WhatsAppSyncPlan

/** Seite 4: Einstellungen, Module und Status des Backups. */
@Composable
internal fun BackupPage(model: MainViewModel, onPickSignalFolder: () -> Unit, onPickWhatsAppFolder: () -> Unit) {
    val context = LocalContext.current
    val switchColors = appSwitchColors()
    val lastRunPartial = remember(model.lastRunAt) { BackupRuntimeSettings.lastRunPartial(context) }
    with(model) {
        PageTitle(tr(R.string.backup), 4)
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
                Text(tr(R.string.einstellungen), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                Text(
                    tr(R.string.fuer_sms_und_anrufliste_wird_jeweils_eine),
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
                        Text(tr(R.string.zielordner_innerhalb_der_nas_freigabe), style = MaterialTheme.typography.bodyMedium)
                        if (nasTargetState == AppSettings.NasTargetState.NONE) {
                            Text(
                                tr(R.string.waehle_den_zielordner_auf_dem_nas_aus),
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
                                    tr(R.string.zielordner_bitte_bestaetigen),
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
                        Icon(Icons.Filled.Edit, contentDescription = tr(R.string.zielordner_aendern), tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).alpha(
                        if (!autoBackupAvailability.isAvailable) 0.45f else 1f
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(tr(R.string.automatisches_backup), style = MaterialTheme.typography.bodyLarge)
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
                    Text(tr(R.string.taeglich_um_uhr, hourText.padStart(2, '0'), minuteText.padStart(2, '0')),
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
                        Icon(Icons.Filled.Edit, contentDescription = tr(R.string.uhrzeit_aendern), tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(tr(R.string.nur_waehrend_des_ladens))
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
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(tr(R.string.nur_ueber_wlan))
                    Switch(
                        modifier = StandardSwitchModifier,
                        checked = wifiOnly,
                        colors = switchColors,
                        onCheckedChange = {
                            wifiOnly = it
                            FlowLog.event(context, "EINSTELLUNG", "Nur über WLAN: ${if (it) "an" else "aus"}")
                            saveScheduleOnly()
                            if (dailyEnabled) replanBackup(networkChanged = true)
                        }
                    )
                }
                Text(tr(R.string.ausfuehrungsmodus), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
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
                            Text(tr(R.string.energiesparend), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold))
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
                            Text(tr(R.string.exaktzeit), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold))
                            Text("AlarmManager", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                val executionDescription = if (backupExecutionMode == AppSettings.MODE_WORK) {
                    tr(R.string.android_verwaltet_den_backup_zeitpunkt)
                } else {
                    tr(R.string.das_backup_wird_moeglichst_genau_zur)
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
                                tr(R.string.empfohlen),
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
                                tr(R.string.berechtigungen_fehlen),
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
                    Text(tr(R.string.module), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(tr(R.string.anrufliste), style = MaterialTheme.typography.bodyLarge)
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
                            Text(tr(R.string.quellordner_fuer_backups, "SignalBackups"), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                signalFolderDisplay.ifEmpty { tr(R.string.nicht_ausgewaehlt) },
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
                            Icon(Icons.Filled.Edit, contentDescription = tr(R.string.ordner_aendern), tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    // Rot nur, wenn noch kein oder ein falscher Ordner gewählt ist.
                    if (!signalFolderValid) {
                        Text(
                            tr(R.string.gib_den_pfad_fuer_den_ordner_backups_an, "SignalBackups"),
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
                            Text(tr(R.string.quellordner_fuer_backups, "WhatsApp"), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                whatsappFolderDisplay.ifEmpty { tr(R.string.nicht_ausgewaehlt) },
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
                            Icon(Icons.Filled.Edit, contentDescription = tr(R.string.ordner_aendern), tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (!whatsappFolderValid) {
                        Text(
                            tr(R.string.gib_den_pfad_fuer_den_ordner_backups_an, WhatsAppSyncPlan.SOURCE_PATH),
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
                Text(tr(R.string.status), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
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
                            title = tr(R.string.backup_laeuft),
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
                                    append(tr(R.string.zuletzt, formatTimestamp(lastRunAt)))
                                    append(" ")
                                    withStyle(SpanStyle(color = if (lastRunOk) Color(0xFF2E7D32) else Color(0xFFB3261E))) {
                                        append(if (lastRunOk) tr(R.string.erfolgreich) else if (lastRunCancelled) tr(R.string.abgebrochen) else if (lastRunPartial) tr(R.string.unvollstaendig) else tr(R.string.fehlgeschlagen))
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            Text(tr(R.string.zuletzt_noch_kein_backup_durchgefuehrt), style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(
                            status.ifBlank { tr(R.string.noch_kein_backup_ausgefuehrt) },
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
                            !backupRunning -> tr(R.string.jetzt_sichern)
                            backupCancelRequested -> tr(R.string.wird_abgebrochen)
                            else -> tr(R.string.abbrechen)
                        }
                    )
                }
            }
        }
    }
}
