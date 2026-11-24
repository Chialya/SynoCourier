# NASBackupTest – Notfall-Sicherung des Projektwissens

Dieses Repository enthält eine Rekonstruktion des noch verfügbaren Wissens zum Android-Projekt **NASBackupTest**. Es wurde angelegt, um Projektentscheidungen und technische Details nicht zu verlieren.

> **Wichtiger Status:** Dies ist derzeit kein wiederherstellbarer Android-Quellcode. In diesem Chat liegen keine vollständigen Kotlin-Dateien, kein vollständiges Gradle-Projekt, kein AndroidManifest.xml und keine Ressourcen vor. Die Dokumente halten den bekannten Stand fest und kennzeichnen offene bzw. unbestätigte Punkte.

## Projektidentität

- App: NASBackupTest
- Android application/package ID: `de.dasuku.nasbackuptest`
- Sprache/UI: Kotlin, Jetpack Compose
- Ziel: SMS und Anrufliste eines Android-Geräts als JSON auf einer Synology-NAS sichern
- NAS-Ziel: Synology DS920+, FileStation API, Port 5001
- Projektpfad auf dem früher verwendeten Windows-PC: `C:\Users\Daniel\AndroidStudioProjects\NASBackupTest`

## Dokumentation

- [Vollständige Projekt-Rekonstruktion](docs/NASBACKUPTEST_RECOVERY.md)
- [Implementierungsdetails und bekannter Kotlin-Code](docs/IMPLEMENTATION_NOTES.md)
- [Private APK-Verteilung und Play-Protect-Problem](docs/PRIVATE_APK_DISTRIBUTION.md)
- [Wiederherstellungs- und Prüfcheckliste](docs/RECOVERY_CHECKLIST.md)

## Vertrauens- und Vollständigkeitshinweis

Die Inhalte stammen aus dem erhaltenen Gesprächs- und Erinnerungsstand vom 24.11.2026. Sie sind keine Prüfung eines aktuellen lokalen Arbeitsverzeichnisses. Wo konkrete Quelltexte nicht mehr vorliegen, wird das ausdrücklich gesagt. Vermutungen sind als solche markiert.

## Sicherheit

Dieses Repository ist öffentlich. Es wurden keine Passwörter, DSM-Zugangsdaten, API-Tokens, privaten Schlüssel oder Keystore-Dateien hinterlegt. Der Android-App-Signaturschlüssel darf niemals in dieses Repository eingecheckt werden.
