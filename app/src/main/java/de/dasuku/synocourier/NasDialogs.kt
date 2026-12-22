package de.dasuku.synocourier

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import de.dasuku.synocourier.backup.FlowLog
import de.dasuku.synocourier.security.CredentialVault
import de.dasuku.synocourier.settings.AppSettings

/** Zielordner-Dialog und Rückfragen zur NAS-Verbindung (über allen Seiten). */
@Composable
internal fun NasDialogs(model: MainViewModel) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    with(model) {
        if (showNasFolderPicker) {
            val pickerConfig = savedConfig
            if (pickerConfig == null) {
                showNasFolderPicker = false
            } else {
                NasFolderPickerDialog(
                    config = pickerConfig,
                    initialPath = targetPath,
                    onSelect = { path ->
                        showNasFolderPicker = false
                        // Ordner stammt aus der NAS-Liste und ist damit geprüft: speichern, Verbindungstest bleibt gültig.
                        val updated = pickerConfig.copy(targetPath = path)
                        try {
                            securityText = CredentialVault.save(context, updated)
                            savedConfig = updated
                            targetPath = path
                            nasTargetState = AppSettings.NasTargetState.CONFIRMED
                            AppSettings.setNasTargetState(context, AppSettings.NasTargetState.CONFIRMED)
                            FlowLog.event(context, "EINSTELLUNG", "NAS-Zielordner gewählt: $path")
                        } catch (e: Exception) {
                            nasFeedback = "Fehler: " + (e.message ?: "Zielordner konnte nicht gespeichert werden.")
                        }
                    },
                    onDismiss = { showNasFolderPicker = false }
                )
            }
        }

        if (showResetNasDialog) {
            AlertDialog(
                onDismissRequest = { showResetNasDialog = false },
                title = { Text("NAS-Verbindung zurücksetzen?") },
                text = { Text("Alle gespeicherten NAS-Zugangsdaten, Zertifikat-Einstellungen, Session-Cookies und Backup-Zeitplaneinstellungen werden gelöscht.") },
                confirmButton = {
                    TextButton(onClick = {
                        try {
                            focusManager.clearFocus()
                            resetNasConfig()
                        } catch (e: Exception) {
                            showResetNasDialog = false
                            nasFeedback = "Fehler: " + (e.message ?: "NAS-Einstellungen konnten nicht zurückgesetzt werden.")
                        }
                    }) { Text("Zurücksetzen") }
                },
                dismissButton = {
                    TextButton(onClick = { showResetNasDialog = false }) { Text("Abbrechen") }
                }
            )
        }

        if (showDeleteFingerprintDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteFingerprintDialog = false },
                title = { Text("Fingerprint löschen?") },
                text = { Text("Der eingetragene Zertifikat-Fingerprint wird aus dem Feld entfernt.") },
                confirmButton = {
                    TextButton(onClick = {
                        certPin = ""
                        showDeleteFingerprintDialog = false
                        updateNasValidationMessage()
                    }) { Text("Löschen") }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteFingerprintDialog = false }) { Text("Abbrechen") }
                }
            )
        }

        if (showDeletePasswordDialog) {
            AlertDialog(
                onDismissRequest = { showDeletePasswordDialog = false },
                title = { Text("Passwort löschen?") },
                text = { Text("Das gespeicherte NAS-Passwort wird dauerhaft aus den App-Einstellungen entfernt.") },
                confirmButton = {
                    TextButton(onClick = {
                        try {
                            val configWithoutPassword = currentConfig().copy(password = "")
                            securityText = CredentialVault.saveAfterPasswordDeletion(context, configWithoutPassword)
                            connectionTestSuccessful = false
                            storedPassword = ""
                            passwordDraft = ""
                            passwordInput = ""
                            passwordVisible = false
                            savedConfig = configWithoutPassword
                            focusManager.clearFocus()
                            showDeletePasswordDialog = false
                            nasFeedback = "Gespeichertes Passwort gelöscht. Bitte NAS-Verbindung erneut einrichten und testen."
                            updateNasValidationMessage()
                        } catch (e: Exception) {
                            showDeletePasswordDialog = false
                            nasFeedback = "Fehler: " + (e.message ?: "Passwort konnte nicht gelöscht werden.")
                        }
                    }) { Text("Löschen") }
                },
                dismissButton = {
                    TextButton(onClick = { showDeletePasswordDialog = false }) { Text("Abbrechen") }
                }
            )
        }
    }
}
