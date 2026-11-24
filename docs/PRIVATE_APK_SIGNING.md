# Dauerhafte APK-Signatur für SynoCourier

## Zweck

Android akzeptiert ein Update nur, wenn die neue APK mit demselben Signaturschlüssel wie die installierte APK signiert wurde. SynoCourier verwendet deshalb einen privaten JKS-Keystore, der ausschließlich in GitHub Actions Secrets gespeichert wird.

Der private Schlüssel wird NICHT in die APK eingebaut. Die APK enthält nur das öffentliche Zertifikat bzw. dessen Signaturinformationen.

## 1. Keystore einmalig unter Windows erzeugen

Voraussetzung: ein JDK mit keytool ist installiert. In PowerShell prüfen:

    keytool -help

Dann den Keystore erzeugen:

    keytool -genkeypair -v -keystore "$HOME\synocourier-signing.jks" -alias synocourier -keyalg RSA -keysize 4096 -validity 10000

- Keystore-Passwort sicher notieren.
- Schlüsselpasswort sicher notieren.
- Alias ist synocourier.
- Die Angaben zum Zertifikat können mit neutralen Projektangaben ausgefüllt werden.

Keystore und Passwörter getrennt und verschlüsselt sichern. Bei Verlust des Keystores sind spätere Updates der installierten App nicht mehr möglich.

## 2. Keystore für GitHub vorbereiten

In PowerShell:

    $bytes = [System.IO.File]::ReadAllBytes("$HOME\synocourier-signing.jks")
    [Convert]::ToBase64String($bytes) | Set-Clipboard

Der Base64-Text liegt nun in der Zwischenablage. Er wird nur in GitHub als Secret hinterlegt, nicht in eine Datei im Repository geschrieben und nicht in einen Chat eingefügt.

## 3. Vier Repository Secrets eintragen

GitHub öffnen: Settings → Secrets and variables → Actions → New repository secret

Folgende Secrets exakt anlegen:

| Name | Wert |
|---|---|
| ANDROID_KEYSTORE_BASE64 | Base64-Inhalt aus der Zwischenablage |
| ANDROID_KEYSTORE_PASSWORD | Keystore-Passwort |
| ANDROID_KEY_ALIAS | synocourier |
| ANDROID_KEY_PASSWORD | Schlüsselpasswort |

## 4. Danach

Jeder neue GitHub-Actions-Build verwendet automatisch denselben Schlüssel. Die versionCode wird mit jeder Workflow-Ausführung erhöht.

Die Paketkennung bleibt de.dasuku.nasbackuptest. Sie darf nicht geändert werden, sonst erkennt Android die APK nicht als Update der bestehenden Installation.

## 5. Einmaliger Wechsel von der bisherigen Test-APK

Die bisherige APK wurde mit dem automatisch erzeugten GitHub-Debug-Schlüssel signiert. Dieser Schlüssel ist nicht dauerhaft verfügbar und kann nicht mit dem neuen privaten Keystore gleichgesetzt werden.

Deshalb ist beim ersten Wechsel auf die dauerhaft signierte APK voraussichtlich eine einmalige Deinstallation der bisherigen Testversion erforderlich. Danach die neue APK installieren. Ab diesem Zeitpunkt funktionieren Updates mit derselben Signatur ohne Deinstallation und die App-Daten bleiben erhalten.

Vor der Deinstallation beachten: lokal gespeicherte App-Einstellungen gehen dabei verloren. NAS-Backups sind davon nicht betroffen.
