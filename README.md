# SynoCourier

Privates Android-Projekt zum täglichen Backup von SMS und Anrufliste auf eine Synology-NAS.

## Aktueller Stand

Der ursprüngliche lokale Android-Quellcode konnte in den geprüften GitHub-Repositories nicht gefunden werden. Das Android-Projekt wird anhand der gesicherten Projektnotizen rekonstruiert. Der Code in diesem Repository ist ein neuer Wiederaufbau und nicht als identischer Stand des verlorenen Projekts zu verstehen.

## Backup-Verhalten

- Mindestversion: Android 16 / API 36.
- Zielplattform derzeit: Android 17 / API 37.
- SMS und Calls werden täglich als vollständiger Snapshot des aktuellen Kalenderjahres gelesen.
- Pro Backup-Lauf entstehen eine SMS-JSON-Datei und eine Calls-JSON-Datei mit Tagesdatum im Namen.
- Ältere NAS-Snapshots werden vorerst nicht automatisch gelöscht.
- Upload zur Synology FileStation über HTTPS.
- Zugangsdaten werden mit AES-256-GCM und Android Keystore verschlüsselt; StrongBox wird versucht, TEE ist Fallback.

## Paketkennung und Updates

Die Android-Paketkennung lautet `de.dasuku.synocourier`. Dadurch kann SynoCourier parallel zur alten App `de.dasuku.nasbackuptest` installiert werden. Beide Apps sind voneinander unabhängig. Die erste rekonstruierte SynoCourier-Version ist `1.3.0`.

## APK-Build über GitHub Actions

Workflow: https://github.com/Chialya/SynoCourier/actions/workflows/android-build.yml

Bei jedem Push auf `main` und bei manuellem Start wird eine optimierte, signierte Release-APK als Artefakt `SynoCourier-APK` erzeugt. Die dreiteilige Versionsnummer (`versionName`) wird in `gradle.properties` gepflegt. Die Android-Buildnummer (`versionCode`) erhöht GitHub Actions automatisch über `github.run_number` bei jedem neuen Workflow-Lauf.

### Dauerhafte APK-Signatur

Alle installierbaren Updates müssen mit demselben privaten Android-Keystore signiert werden.

Der Workflow verwendet diese GitHub Actions Repository Secrets:

- `DSK_SIGNING`: Base64-Inhalt der JKS-Keystore-Datei.
- `ANDROID_KEYSTORE_PASSWORD`: Keystore-Passwort.
- `ANDROID_KEY_PASSWORD`: Passwort des Schlüssels.

Der Alias ist fest auf `synocourier` eingestellt. Der Workflow bricht ab, wenn der dauerhafte Schlüssel oder eines der Passwörter fehlt. Es wird keine versehentlich anders signierte Release-APK erzeugt.

Nach dem Build prüft der Workflow den SHA-256-Fingerabdruck der APK gegen das bei Google bestätigte Zertifikat.

**Wichtig:** Den Keystore und die Passwörter niemals committen oder in Chatnachrichten senden. Den Keystore zusätzlich offline und verschlüsselt sichern. Wer den privaten Schlüssel verliert, kann die installierte App nicht mehr mit einer neuen Signatur aktualisieren.
