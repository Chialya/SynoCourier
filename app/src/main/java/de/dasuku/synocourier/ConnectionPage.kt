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
        PageTitle(tr(R.string.verbindungen), 3)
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
                        label = { Text(tr(R.string.nas_adresse)) },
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
                        label = { Text(tr(R.string.port)) },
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
                    label = { Text(tr(R.string.dsm_benutzername)) },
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
                    label = { Text(tr(R.string.passwort)) },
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
                                    contentDescription = if (passwordVisible) tr(R.string.passwort_verbergen) else tr(R.string.passwort_anzeigen)
                                )
                            }
                            if (storedPassword.isNotEmpty() || passwordDraft.isNotEmpty()) {
                                IconButton(onClick = { showDeletePasswordDialog = true }) {
                                    Icon(Icons.Filled.Delete, contentDescription = tr(R.string.gespeichertes_passwort_loeschen))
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
                        Text(tr(R.string.selbstsignierte_zertifikate_akzeptieren), style = MaterialTheme.typography.bodyMedium)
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
                                tr(R.string.zertifikat_fingerprint_erforderlich)
                            } else {
                                tr(R.string.zertifikat_fingerprint_optional)
                            })
                        },
                        placeholder = { Text(tr(R.string.sha_256_64_hex_zeichen)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        trailingIcon = {
                            if (certPin.isNotBlank()) {
                                IconButton(onClick = { showDeleteFingerprintDialog = true }) {
                                    Icon(Icons.Filled.Delete, contentDescription = tr(R.string.fingerprint_loeschen))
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
                        tr(R.string.selbstsignierte_zertifikate_werden_nur_mit)
                    } else {
                        tr(R.string.regulaere_zertifikate_werden_durch_android)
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
                                nasFeedback = NasFeedback.saved()
                                saving = true
                            } catch (e: Exception) {
                                nasFeedback = NasFeedback.error(e.message ?: e.javaClass.simpleName, transient = true)
                            }
                        },
                        enabled = !busy && !saving && nasInputValid && hasUnsavedNasChanges(),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (saving) Color(0xFF16834A) else MaterialTheme.colorScheme.primary
                        )
                    ) { Text(if (saving) tr(R.string.gespeichert) else tr(R.string.speichern)) }
                    Button(
                        onClick = { focusManager.clearFocus(); testConnection() },
                        enabled = !busy && testLockSeconds == 0 && nasInputValid && !hasUnsavedNasChanges(),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (busy) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                                Text(tr(R.string.pruefe))
                            }
                        } else if (testLockSeconds > 0) {
                            Text(tr(R.string.testen, testLockSeconds))
                        } else ShimmerText(tr(R.string.testen_2), active = connectionTestPending)
                    }
                }
                Text(tr(R.string.zugangsdaten_sind_verschluesselt_gespeichert), style = MaterialTheme.typography.bodySmall)
                Text(
                    tr(R.string.schluesselschutz_aes_256_gcm, securityText.substringBefore('(').trim()),
                    style = MaterialTheme.typography.bodySmall
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    TextButton(
                        onClick = { showResetNasDialog = true }
                    ) {
                        Text(tr(R.string.alles_zuruecksetzen), color = MaterialTheme.colorScheme.error)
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
                val testHint = tr(R.string.bitte_verbindung_testen)
                if (nasFeedback.text.isNotBlank() || connectionTestSuccessful || connectionTestPending) {
                    val feedback = nasFeedback.takeIf { it.text.isNotBlank() }
                        ?: if (connectionTestPending) NasFeedback("$testHint.")
                        else NasFeedback(tr(R.string.nas_verbindung_zuletzt_erfolgreich_getestet), NasFeedback.Kind.SUCCESS)
                    Text(
                        buildAnnotatedString {
                            val i = feedback.text.indexOf(testHint)
                            if (i < 0) append(feedback.text) else {
                                append(feedback.text.substring(0, i))
                                withStyle(SpanStyle(color = Color(0xFFB3261E))) { append(testHint) }
                                append(feedback.text.substring(i + testHint.length))
                            }
                        },
                        color = when {
                            feedback.kind == NasFeedback.Kind.ERROR -> MaterialTheme.colorScheme.error
                            connectionTestSuccessful && feedback.kind == NasFeedback.Kind.SUCCESS -> Color(0xFF2E7D32)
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
