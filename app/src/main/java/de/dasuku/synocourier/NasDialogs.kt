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
                            nasFeedback = NasFeedback.error(e.message ?: tr(R.string.zielordner_konnte_nicht_gespeichert_werden), transient = true)
                        }
                    },
                    onDismiss = { showNasFolderPicker = false }
                )
            }
        }

        if (showResetNasDialog) {
            AlertDialog(
                onDismissRequest = { showResetNasDialog = false },
                title = { Text(tr(R.string.nas_verbindung_zuruecksetzen)) },
                text = { Text(tr(R.string.alle_gespeicherten_nas_zugangsdaten)) },
                confirmButton = {
                    TextButton(onClick = {
                        try {
                            focusManager.clearFocus()
                            resetNasConfig()
                        } catch (e: Exception) {
                            showResetNasDialog = false
                            nasFeedback = NasFeedback.error(e.message ?: tr(R.string.nas_einstellungen_konnten_nicht), transient = true)
                        }
                    }) { Text(tr(R.string.zuruecksetzen)) }
                },
                dismissButton = {
                    TextButton(onClick = { showResetNasDialog = false }) { Text(tr(R.string.abbrechen)) }
                }
            )
        }

        if (showDeleteFingerprintDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteFingerprintDialog = false },
                title = { Text(tr(R.string.fingerprint_loeschen_2)) },
                text = { Text(tr(R.string.der_eingetragene_zertifikat_fingerprint_wird)) },
                confirmButton = {
                    TextButton(onClick = {
                        certPin = ""
                        showDeleteFingerprintDialog = false
                        updateNasValidationMessage()
                    }) { Text(tr(R.string.loeschen)) }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteFingerprintDialog = false }) { Text(tr(R.string.abbrechen)) }
                }
            )
        }

        if (showDeletePasswordDialog) {
            AlertDialog(
                onDismissRequest = { showDeletePasswordDialog = false },
                title = { Text(tr(R.string.passwort_loeschen)) },
                text = { Text(tr(R.string.das_gespeicherte_nas_passwort_wird_dauerhaft)) },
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
                            nasFeedback = NasFeedback(tr(R.string.gespeichertes_passwort_geloescht_bitte_nas), transient = true)
                            updateNasValidationMessage()
                        } catch (e: Exception) {
                            showDeletePasswordDialog = false
                            nasFeedback = NasFeedback.error(e.message ?: tr(R.string.passwort_konnte_nicht_geloescht_werden), transient = true)
                        }
                    }) { Text(tr(R.string.loeschen)) }
                },
                dismissButton = {
                    TextButton(onClick = { showDeletePasswordDialog = false }) { Text(tr(R.string.abbrechen)) }
                }
            )
        }
    }
}
