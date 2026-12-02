# Dauerhafte APK-Signatur für SynoCourier

## Zweck

Android akzeptiert ein Update nur, wenn die neue APK mit demselben Signaturschlüssel wie die installierte SynoCourier-App signiert wurde.

Der private Schlüssel bleibt auf deinem NAS. Für jeden Build wird eine verschlüsselte Sicherung des Keystores als GitHub Actions Secret bereitgestellt. GitHub entschlüsselt ihn nur temporär auf dem Build-Runner und signiert damit die APK.

Der private Schlüssel wird NICHT in die APK eingebaut. Die APK enthält nur das öffentliche Zertifikat bzw. dessen Signaturinformationen.

## 1. Keystore auf dem Synology-NAS erzeugen

Voraussetzung: Auf dem NAS muss ein JDK mit `keytool` verfügbar sein. Prüfen:

    command -v keytool
    keytool -help

Ein Verzeichnis nur für den Schlüssel anlegen:

    mkdir -p /volume1/Software/SynoCourier/keys
    chmod 700 /volume1/Software/SynoCourier/keys

Keystore erzeugen (Passwörter werden interaktiv abgefragt):

    keytool -genkeypair -v \
      -keystore /volume1/Software/SynoCourier/keys/synocourier-signing.jks \
      -storetype JKS \
      -alias synocourier \
      -keyalg RSA \
      -keysize 4096 \
      -validity 10000

Danach Dateirechte setzen:

    chmod 600 /volume1/Software/SynoCourier/keys/synocourier-signing.jks

Keystore-Passwort und Schlüsselpasswort sicher notieren. Für die einfachste Konfiguration können beide Passwörter identisch sein; die GitHub-Secrets bleiben trotzdem zwei getrennte Einträge.

## 2. Base64-Codierung auf dem NAS

Der Keystore wird für GitHub als Base64-Text benötigt. Auf dem NAS:

    base64 /volume1/Software/SynoCourier/keys/synocourier-signing.jks | tr -d '\n'

Die komplette Ausgabe kopieren. Nicht in eine Datei im Repository schreiben und nicht in einen Chat einfügen.

## 3. Vier Repository Secrets eintragen

GitHub öffnen: Settings → Secrets and variables → Actions → New repository secret

Folgende Secrets exakt anlegen:

| Name | Wert |
|---|---|
| ANDROID_KEYSTORE_BASE64 | vollständige Base64-Ausgabe |
| ANDROID_KEYSTORE_PASSWORD | JKS-Keystore-Passwort |
| ANDROID_KEY_ALIAS | synocourier |
| ANDROID_KEY_PASSWORD | Passwort des Schlüssels |

## 4. Schlüssel sichern

Den Keystore zusätzlich auf einem zweiten, unabhängigen Datenträger verschlüsselt sichern. Eine Kopie nur auf demselben NAS reicht bei einem NAS-Ausfall nicht aus. Den privaten Schlüssel und beide Passwörter niemals committen oder öffentlich ablegen.

Ohne diesen privaten Schlüssel können spätere APKs nicht als Update über die installierte SynoCourier-Version installiert werden.

## 5. Versionsnummern

Die sichtbare Versionsnummer besteht immer aus drei Teilen: MAJOR.MINOR.PATCH. Sie steht in `gradle.properties` als `appVersion`, zum Start auf `1.3.0`.

Bei einer neuen App-Version wird dieser Wert bewusst angepasst, beispielsweise von `1.3.0` auf `1.3.1`. GitHub Actions erhöht unabhängig davon bei jedem neuen Workflow-Lauf den Android-`versionCode` automatisch über `github.run_number`. Android verwendet den versionCode für die Update-Reihenfolge; Nutzer sehen die dreiteilige versionName.

Die Paketkennung lautet `de.dasuku.synocourier`. Die alte App mit `de.dasuku.nasbackuptest` bleibt parallel installiert.


## 6. Aktuelle GitHub-Actions-Konfiguration

Die tatsächlichen Secret-Namen im Workflow `.github/workflows/android-build.yml` sind:

| Name | Verwendung |
|---|---|
| `DSK_SIGNING` | Base64-kodierter JKS-Keystore |
| `ANDROID_KEYSTORE_PASSWORD` | Passwort des Keystores |
| `ANDROID_KEY_PASSWORD` | Passwort des privaten Schlüssels |

Der Alias `synocourier` ist derzeit fest im Workflow eingetragen und wird nicht als GitHub Secret benötigt.

Diese Angaben ersetzen die älteren Secret-Namen aus Abschnitt 3. Der Workflow muss mit genau diesen drei Repository Secrets konfiguriert sein.
