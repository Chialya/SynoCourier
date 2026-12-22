package de.dasuku.synocourier

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Seite 6: Über. */
@Composable
internal fun AboutPage(appVersion: String) {
    PageTitle("Über", 6)
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)), elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("SynoCourier", style = MaterialTheme.typography.titleLarge)
            Text("Version: $appVersion", style = MaterialTheme.typography.bodyMedium)
            Text("© Chialya 2026", style = MaterialTheme.typography.bodyMedium)
            val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
            Text(
                "GitHub: Chialya/SynoCourier",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.primary,
                    textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                ),
                modifier = Modifier.clickable { uriHandler.openUri("https://github.com/Chialya/SynoCourier") }
            )
            Text("Zweck", style = MaterialTheme.typography.titleMedium)
            Text("SynoCourier dient dazu Anruflisten, SMS und Messenger-Backup auf ein eigenes Synology NAS zu sichern.")
            Text("Entwicklung", style = MaterialTheme.typography.titleMedium)
            Text("SynoCourier ist ein eigenständiges und privat entwickeltes Projekt. Die App ist FOSS (freie, quelloffene Software) unter der EUPL-1.2.")
            Text("Datenschutz und Sicherheit", style = MaterialTheme.typography.titleMedium)
            Text("Die Zugangsdaten werden verschlüsselt auf dem Android-Gerät gespeichert. Die Sicherungsdaten werden an das konfigurierte NAS per HTTPS übertragen.")
            Text("Die App verzichtet auf Werbung, Tracker und externe Inhalte. Sie verbindet sich nur mit dem eigenen NAS und verwendet ausschließlich Open-Source-Bibliotheken.")
            Text("Hinweis", style = MaterialTheme.typography.titleMedium)
            Text("Die App wird ohne Gewähr bereitgestellt. Prüfe regelmäßig, ob Sicherungen erfolgreich erstellt wurden, und bewahre zusätzliche Sicherungskopien auf.")
        }
    }
}
