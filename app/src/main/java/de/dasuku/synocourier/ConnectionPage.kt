package de.dasuku.synocourier

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import de.dasuku.synocourier.backup.FlowLog

/** Seite 3: NAS-Verbindung. */
@Composable
internal fun ConnectionPage(model: MainViewModel) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val switchColors = appSwitchColors()
    with(model) {
        PageTitle("Verbindungen", 3)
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
                Text("Synology DS file", style = MaterialTheme.typography.titleLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("https://", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Normal), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
                    OutlinedTextField(
                        value = nasHost,
                        onValueChange = { nasHost = it.trim().removePrefix("https://").substringBefore("/") },
                        label = { Text("NAS-Adresse") },
                        placeholder = { Text("nas.example.de") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        modifier = Modifier.weight(1f).onFocusChanged { focusState ->
                        if (!focusState.isFocused) onNasFieldFocusLost()
                    }
                    )
                    Text(":", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Normal), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
                    OutlinedTextField(
                        value = nasPort,
                        onValueChange = { nasPort = it.filter(Char::isDigit).take(5) },
                        label = { Text("Port") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        modifier = Modifier.width(84.dp).onFocusChanged { focusState ->
                            if (!focusState.isFocused) {
                                if (nasPort.isBlank()) nasPort = "5001"
                                onNasFieldFocusLost()
                            }
                        }
                    )
                }
                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        // Anderer Benutzer: gespeichertes Passwort gilt nicht mehr, muss neu eingegeben werden.
                        if (it.trim() != savedConfig?.username) storedPassword = ""
                    },
                    label = { Text("DSM-Benutzername") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().onFocusChanged { focusState ->
                        if (!focusState.isFocused) onNasFieldFocusLost()
                    }
                )
                OutlinedTextField(
                    value = if (passwordFocused) passwordInput else if (storedPassword.isNotEmpty() || passwordDraft.isNotEmpty()) "·····" else "",
                    onValueChange = {
                        passwordInput = it
                        passwordDraft = it
                        passwordVisible = false
                    },
                    label = { Text("Passwort") },
                    textStyle = MaterialTheme.typography.bodyLarge,
                    visualTransformation = if (passwordFocused && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                        autoCorrect = false
                    ),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    singleLine = true,
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { passwordVisible = !passwordVisible }, enabled = passwordFocused && passwordInput.isNotEmpty()) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (passwordVisible) "Passwort verbergen" else "Passwort anzeigen"
                                )
                            }
                            if (storedPassword.isNotEmpty() || passwordDraft.isNotEmpty()) {
                                IconButton(onClick = { showDeletePasswordDialog = true }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Gespeichertes Passwort löschen")
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().onFocusChanged { focusState ->
                        passwordFocused = focusState.isFocused
                        if (focusState.isFocused) {
                            passwordInput = ""
                            passwordVisible = false
                        } else {
                            passwordVisible = false
                            onNasFieldFocusLost()
                        }
                    }
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Selbstsignierte Zertifikate akzeptieren", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = acceptSelfSignedCertificates,
                            onCheckedChange = {
                                acceptSelfSignedCertificates = it
                                FlowLog.event(context, "EINSTELLUNG", "Selbstsignierte Zertifikate akzeptieren: ${if (it) "an" else "aus"}")
                                clearTransientNasFeedback()
                                updateNasValidationMessage()
                            },
                            colors = switchColors
                        )
                    }
                    OutlinedTextField(
                        value = certPin,
                        onValueChange = { certPin = it },
                        label = {
                            Text(if (acceptSelfSignedCertificates) {
                                "Zertifikat-Fingerprint (erforderlich)"
                            } else {
                                "Zertifikat-Fingerprint (optional)"
                            })
                        },
                        placeholder = { Text("SHA-256 / 64 Hex-Zeichen") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        trailingIcon = {
                            if (certPin.isNotBlank()) {
                                IconButton(onClick = { showDeleteFingerprintDialog = true }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Fingerprint löschen")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().onFocusChanged { focusState ->
                        if (!focusState.isFocused) onNasFieldFocusLost()
                    }
                    )
                }
                Text(
                    if (acceptSelfSignedCertificates) {
                        "Selbstsignierte Zertifikate werden nur mit passendem SHA-256-Fingerprint akzeptiert."
                    } else {
                        "Reguläre Zertifikate werden durch Android geprüft; der Fingerprint kann zusätzlich verwendet werden."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            try {
                                saveConfig()
                                nasFeedback = "Einstellungen gespeichert. Bitte Verbindung testen."
                                saving = true
                            } catch (e: Exception) {
                                nasFeedback = "Fehler: " + (e.message ?: e.javaClass.simpleName)
                            }
                        },
                        enabled = !busy && !saving && nasInputValid && hasUnsavedNasChanges(),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (saving) Color(0xFF16834A) else MaterialTheme.colorScheme.primary
                        )
                    ) { Text(if (saving) "Gespeichert ✓" else "Speichern") }
                    Button(
                        onClick = { focusManager.clearFocus(); testConnection() },
                        enabled = !busy && testLockSeconds == 0 && nasInputValid && !hasUnsavedNasChanges(),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (busy) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                                Text("Prüfe ...")
                            }
                        } else if (testLockSeconds > 0) {
                            Text("Testen ($testLockSeconds)")
                        } else ShimmerText("Testen", active = connectionTestPending)
                    }
                }
                Text("Zugangsdaten sind verschlüsselt gespeichert.", style = MaterialTheme.typography.bodySmall)
                Text(
                    "Schlüsselschutz: AES-256-GCM, ${securityText.substringBefore('(').trim()}",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    TextButton(
                        onClick = { showResetNasDialog = true }
                    ) {
                        Text("Alles zurücksetzen", color = MaterialTheme.colorScheme.error)
                    }
                }
                if (nasValidationMessage.isNotBlank()) {
                    Text(
                        nasValidationMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                val testHint = "Bitte Verbindung testen"
                if (nasFeedback.isNotBlank() || connectionTestSuccessful || connectionTestPending) {
                    val feedback = nasFeedback.ifBlank {
                        if (connectionTestPending) "$testHint." else "NAS-Verbindung zuletzt erfolgreich getestet."
                    }
                    Text(
                        buildAnnotatedString {
                            val i = feedback.indexOf(testHint)
                            if (i < 0) append(feedback) else {
                                append(feedback.substring(0, i))
                                withStyle(SpanStyle(color = Color(0xFFB3261E))) { append(testHint) }
                                append(feedback.substring(i + testHint.length))
                            }
                        },
                        color = when {
                            feedback.startsWith("Fehler:") -> MaterialTheme.colorScheme.error
                            connectionTestSuccessful && feedback.contains("erfolgreich", ignoreCase = true) -> Color(0xFF2E7D32)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                            }
        }
    }
}
