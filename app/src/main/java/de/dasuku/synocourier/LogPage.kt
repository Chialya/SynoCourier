package de.dasuku.synocourier

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.dasuku.synocourier.backup.BackupLog
import de.dasuku.synocourier.backup.FlowLog

/** Seite 7: Ablauf- und Backup-Protokoll. */
@Composable
internal fun LogPage(model: MainViewModel, onExportLog: () -> Unit) {
    val context = LocalContext.current
    with(model) {
        logText = BackupLog.read(context)
        logStartedAt = BackupLog.startedAt(context)
        flowLogText = FlowLog.read(context)
        val logBoxHeight = (LocalConfiguration.current.screenHeightDp * 0.5f).dp
        PageTitle("Log", 7)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                logText = BackupLog.read(context)
                logStartedAt = BackupLog.startedAt(context)
                flowLogText = FlowLog.read(context)
            }, modifier = Modifier.weight(1f)) {
                Text("Aktualisieren")
            }
            Button(
                onClick = { onExportLog() },
                modifier = Modifier.weight(1f),
                enabled = logText.isNotBlank() || flowLogText.isNotBlank()
            ) { Text("Als TXT speichern") }
        }
        Text("Ablaufprotokoll (Worker, Zeitplan, Einstellungen)", style = MaterialTheme.typography.bodyMedium)
        Card(
            modifier = Modifier.fillMaxWidth().height(logBoxHeight),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            SelectionContainer(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = flowLogText.ifBlank { "Noch kein Ablaufprotokoll vorhanden." },
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF2B2418)
                )
            }
        }
        Text(
            "Backup-Protokoll" + if (logStartedAt > 0L) " (Vorgang: ${formatTimestamp(logStartedAt)})" else "",
            style = MaterialTheme.typography.bodyMedium
        )
        Card(
            modifier = Modifier.fillMaxWidth().height(logBoxHeight),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            SelectionContainer(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = logText.ifBlank { "Noch kein Vorgangsprotokoll vorhanden." },
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF2B2418)
                )
            }
        }
    }
}
