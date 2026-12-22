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
    PageTitle(tr(R.string.ueber), 6)
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFECE1CE)), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD2C5B1)), elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("SynoCourier", style = MaterialTheme.typography.titleLarge)
            Text(tr(R.string.version, appVersion), style = MaterialTheme.typography.bodyMedium)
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
            Text(tr(R.string.zweck), style = MaterialTheme.typography.titleMedium)
            Text(tr(R.string.synocourier_dient_dazu_anruflisten_sms_und))
            Text(tr(R.string.entwicklung), style = MaterialTheme.typography.titleMedium)
            Text(tr(R.string.synocourier_ist_ein_eigenstaendiges_und))
            Text(tr(R.string.datenschutz_und_sicherheit), style = MaterialTheme.typography.titleMedium)
            Text(tr(R.string.die_zugangsdaten_werden_verschluesselt_auf))
            Text(tr(R.string.die_app_verzichtet_auf_werbung_tracker_und))
            Text(tr(R.string.hinweis), style = MaterialTheme.typography.titleMedium)
            Text(tr(R.string.die_app_wird_ohne_gewaehr_bereitgestellt))
        }
    }
}
