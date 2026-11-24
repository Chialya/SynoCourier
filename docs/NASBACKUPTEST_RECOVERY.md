# NASBackupTest – vollständige Wissensrekonstruktion

Stand der Rekonstruktion: 24.11.2026  
Quelle: noch vorhandener Gesprächs- und Erinnerungsstand. Keine lokale Quellcodeprüfung möglich.

## 1. Zweck dieses Dokuments

Dieses Dokument konserviert die noch bekannten Anforderungen, technischen Entscheidungen, getesteten Eigenschaften, Dateiformate und offenen Probleme des Projekts NASBackupTest.

Es ersetzt keinen verlorenen Quellcode. Es soll ermöglichen, die App ohne erneute Erhebung der bereits getroffenen Entscheidungen wieder aufzubauen.

## 2. Anwendung und Entwicklungsumgebung

| Merkmal | Bekannter Stand |
|---|---|
| Projektname | NASBackupTest |
| Package / Application ID | `de.dasuku.nasbackuptest` |
| Sprache | Kotlin |
| UI-Technik | Jetpack Compose |
| IDE | Android Studio |
| Lokaler Projektpfad | `C:\Users\Daniel\AndroidStudioProjects\NASBackupTest` |
| Zielgerätetests | Google Pixel 7 und Pixel 6a |
| Mindest-Android-Version | Android 16, API-Level 36 |
| Target SDK | In älterem Projektstand als 37 festgehalten; aktuelle Gradle-Datei nicht verfügbar |
| Compile SDK | Nicht sicher bekannt; vor einem Neuaufbau prüfen |

### Verbindliche Kompatibilitätsanforderung

Die App muss auch auf Google-Pixel-a-Geräten einschließlich Pixel 6a funktionieren.

Für die verschlüsselte Speicherung der Zugangsdaten gilt:

- StrongBox wird bevorzugt, sofern das Gerät sie unterstützt.
- StrongBox darf keine Voraussetzung sein.
- Fehlt StrongBox, muss automatisch ein hardwaregestützter Android-Keystore-Schlüssel im TEE verwendet werden, sofern verfügbar.
- Die tatsächlich erreichte Sicherheitsstufe soll zur Laufzeit geprüft und in der App transparent angezeigt werden.
- Ein Gerät darf nicht allein deshalb abgelehnt werden, weil StrongBox fehlt.

Im Projektkontext waren Testdaten mit 36 SMS und 676 Anruflisteneinträgen genannt.

## 3. Hauptfunktion

Die App sichert lokale SMS-Nachrichten und die Android-Anrufliste als JSON-Dateien auf eine Synology-NAS.

Zielgerät ist eine Synology DS920+. Der Upload verwendet die Synology FileStation API über HTTPS auf Port 5001.

Bekannter Zielordner auf der NAS:

`/volume1/Software/NASBackupTest`

Es wurde ein einzelnes DSM-Benutzerkonto vorgesehen. Eine OTP-/Zwei-Faktor-Eingabe im App-Login war für den damaligen Ablauf nicht vorgesehen.

### Bekannter Upload-Befund

Der FileStation-Upload war im Entwicklungsverlauf bereits funktionsfähig bzw. erfolgreich getestet.

Wichtige konkrete Erkenntnis: Die Synology-Session-ID `_sid` muss als URL-Parameter übertragen werden. Sie darf nicht nur im Request-Body erwartet werden.

Die genaue vollständige HTTP-Implementierung, Endpunkte, Request-Header, Multipart-Implementierung und Fehlerbehandlung liegen in diesem Chat nicht mehr vollständig vor. Sie dürfen beim Neuaufbau nicht geraten werden; vorhandene lokale Backups oder alte Commits sind zuerst zu suchen.

## 4. SMS-Archivierung (historische Vorgabe – durch Snapshot-Strategie ersetzt)

Die SMS sollen einzeln als JSON-Dateien gesichert werden.

Bekannte Strukturentscheidung:

- SMS-Dateien liegen im NAS-Unterordner `SMS`.
- Eine SMS entspricht einer eigenen JSON-Datei.
- Als Dateinamensschema wurde `YYMMDDHHMM_RN` festgehalten.
- Bei Namenskollisionen wird ein fortlaufender Suffix verwendet: zuerst `_1`, danach `_2` usw.

Die exakte Bedeutung des Bestandteils `RN` ist im noch verfügbaren Kontext nicht näher dokumentiert. Vor einer Implementierung anhand vorhandener alter Dateien oder des lokalen Backups klären, nicht eigenmächtig neu interpretieren.

Die konkrete JSON-Feldstruktur der SMS ist nicht mehr vollständig bekannt. Insbesondere ist nicht gesichert, welche Felder exportiert, wie Datum/Zeitzone serialisiert oder wie Anhänge behandelt wurden.

## 5. Anruflisten-Archivierung (historische Vorgabe – durch Snapshot-Strategie ersetzt)

Die Anrufliste wird in einer Jahresdatei abgelegt:

- Dateiname: `calls_<Jahr>.json`, beispielsweise `calls_2026.json`.
- Pro Kalenderjahr existiert eine Archivdatei.
- Neue Anrufe werden inkrementell anhand der Anruf-ID ergänzt.
- Bereits vorhandene IDs werden nicht erneut angefügt.
- Alte Einträge bleiben erhalten.

Aus einem erhaltenen Codeausschnitt ist die beabsichtigte JSON-Hülle bekannt:

~~~json
{
  "formatVersion": 1,
  "year": 2026,
  "updatedAt": 1790000000000,
  "calls": [
    {
      "id": 123
    }
  ]
}
~~~

Das Beispiel zeigt die Struktur, nicht einen echten Anrufdatensatz. `updatedAt` wurde im Kotlin-Code mit `System.currentTimeMillis()` gefüllt. Die eigentlichen Call-Felder wurden als JSONObject in das Array übernommen.

Die Jahreszuordnung erfolgte anhand des Zeitstempels des Anrufs (`date`) und `Calendar.YEAR`.

### Bekannte Incremental-Logik

1. Anrufe nach Kalenderjahr gruppieren.
2. Existierende Datei `calls_<Jahr>.json` suchen.
3. JSON-Archiv laden; bei noch nicht existierender Datei mit leerem JSONObject beginnen.
4. Vorhandene Call-IDs aus `calls` in ein HashSet laden.
5. Neue Anrufe nur dann anfügen, wenn die ID noch nicht im Set enthalten ist.
6. Datei nur neu erstellen bzw. überschreiben, wenn sie nicht existierte oder mindestens ein neuer Anruf ergänzt wurde.

Ein konkreter Codeausschnitt und eine nötige Compilerfehlerkorrektur stehen in [IMPLEMENTATION_NOTES.md](IMPLEMENTATION_NOTES.md).

Die frühere Dateiaufteilung ist durch die aktuelle Vorgabe in docs/SNAPSHOT_STRATEGY.md ersetzt: tägliche vollständige SMS- und Calls-Snapshots für das aktuelle Kalenderjahr; keine automatische Bereinigung im ersten Schritt.

## 6. Automatisierung

Vorgesehen war ein tägliches automatisches Backup über Android WorkManager.

Bekannte Anforderungen:

- tägliche Ausführung;
- einstellbare Uhrzeit;
- optionale Bedingung, dass das Gerät geladen wird;
- Ausführung muss auch dann zuverlässig geplant werden, wenn Android WorkManager Zeitfenster nicht sekundengenau einhalten kann.

Die exakte Implementierung der Berechnung des nächsten Laufzeitpunkts, Worker-Klasse, Constraints, Retry-Strategie und Zeitzonenbehandlung ist nicht mehr erhalten.

## 7. Zugangsdaten und Verschlüsselung

Die Zugangsdaten für die NAS sollen nicht im Klartext gespeichert werden.

Bekannte Sicherheitsentscheidung:

- AES-256-GCM zur Verschlüsselung.
- Schlüsselmaterial über Android Keystore.
- StrongBox bevorzugt.
- TEE als automatischer Fallback, wenn StrongBox nicht verfügbar ist.
- Sicherheitsniveau zur Laufzeit erkennen und dem Nutzer anzeigen.
- Pixel-6a-Kompatibilität ist verbindlich.

Die Verschlüsselung der eigentlichen Backup-Dateien und eine Restore-Funktion waren zunächst zurückgestellt bzw. für einen späteren Ausbauschritt vorgesehen. Nicht mit der Verschlüsselung der Zugangsdaten verwechseln.

Nicht bekannt bzw. nicht mehr vorhanden sind: Cipher-/Nonce-Serialisierung, AAD-Konvention, Schlüsselalias, Passwort-/Credential-Modell, Migrationslogik und konkrete Keystore-Fehlerbehandlung. Diese Details müssen bei einer Wiederherstellung neu festgelegt oder aus alten Dateien rekonstruiert werden.

## 8. Build und Mindestversion

Die Mindestversion wurde ausdrücklich auf Android 16 festgelegt:

~~~kotlin
android {
    defaultConfig {
        minSdk = 36
    }
}
~~~

Android 16 entspricht API-Level 36.

Der zuvor erinnerte Projektstand hatte Target SDK 37. Ein späterer Vorschlag, auch `compileSdk` und `targetSdk` auf 36 zu setzen, wurde nicht anhand der tatsächlichen Gradle-Datei verifiziert. Daher gilt:

- `minSdk = 36`: explizite Nutzerentscheidung.
- `targetSdk = 37`: älterer dokumentierter Projektstand, aktuellen Wert verifizieren.
- `compileSdk`: unbekannt; tatsächliche Datei bzw. Android-Gradle-Plugin-Konfiguration prüfen.

### Bekannter Debug-APK-Pfad

~~~text
C:\Users\Daniel\AndroidStudioProjects\NASBackupTest\app\build\outputs\apk\debug\app-debug.apk
~~~

Debug-APK-Erzeugung in Android Studio:

`Build → Build Bundle(s) / APK(s) → Build APK(s)`

Für eine private Release-Verteilung muss eine eigene dauerhafte Release-Signatur eingerichtet werden. Der Keystore und seine Passwörter sind außerhalb von GitHub sicher zu sichern. Alle späteren Updates müssen mit dem passenden Signaturschlüssel signiert werden.

## 9. Berechtigungen und Datenschutz

Aus dem Funktionsumfang ergibt sich, dass die App mindestens Zugriff auf SMS und Anrufliste benötigt. Die genauen Berechtigungen im damaligen Manifest liegen nicht mehr vollständig vor. Typische relevante Android-Berechtigungen wären `READ_SMS` und `READ_CALL_LOG`; ob weitere Berechtigungen deklariert waren, ist nicht gesichert.

Die App soll ausschließlich für den vom Nutzer beabsichtigten Backup-Zweck auf diese Daten zugreifen. Es liegen keine Hinweise vor, dass die App Daten an andere Dienste als die konfigurierte eigene NAS übertragen sollte.

Das ursprüngliche vollständige Manifest ist nicht vorhanden und muss vor einer Neuveröffentlichung aus einem Backup wiederhergestellt oder neu erstellt werden.

## 10. Wichtige bekannte Kotlin-Datei / Compilerfehler

Ein Compilerfehler wurde am 24.11.2026 gemeldet:

`app/src/main/java/de/dasuku/nasbackuptest/backup/BackupManager.kt:119:54`

Fehlermeldung:

`Unresolved reference 'knownIds'`

Die Ursache war eine Selbstreferenz während der Initialisierung eines HashSets im `apply`-Block. Die konkrete Korrektur ist in [IMPLEMENTATION_NOTES.md](IMPLEMENTATION_NOTES.md) dokumentiert.

Die Korrektur wurde im Chat vorgeschlagen. Es ist nicht bestätigt, dass danach ein vollständiger erfolgreicher Gradle-Build durchgeführt wurde.

## 11. Play Protect und private Verteilung

Der Nutzer möchte die APK ausschließlich privat verteilen und ausdrücklich **nicht** im Google Play Store veröffentlichen.

Beobachtung aus dem Verlauf:

- Eine APK ließ sich über Android Studio/ADB auf einem Pixel installieren.
- Bei der Installation derselben App auf einem anderen Pixel 7 mit Android 17 wurde die Installation durch Google Play Protect blockiert.
- Der genaue Wortlaut und der konkrete Erkennungsgrund der Play-Protect-Meldung sind nicht erhalten.
- Das Problem trat bei einer Installation außerhalb von Android Studio auf.
- Der Nutzer erwog eigene Zertifikate auf den Zielgeräten, um eine private Verteilung zu ermöglichen.

Wichtige Unterscheidung:

- Die APK-Signatur stellt die Integrität und Kontinuität der App-Updates sicher.
- Ein selbst erstellter APK-Signaturschlüssel ist kein Play-Protect-Freibrief.
- Ein zusätzlich auf dem Gerät installiertes TLS-/CA-Zertifikat ist nicht automatisch eine Ausnahme- oder Vertrauensliste für APK-Installationen.
- Es ist nicht belegt, dass das bloße Signieren mit einem eigenen Zertifikat die Play-Protect-Blockade beseitigt.

Die genaue Sperre muss anhand der konkreten Meldung, des APK-Manifests, der Installationsquelle, Android-Version und der Play-Protect-Erkennung untersucht werden. Keine dieser Ursachen ist anhand des vorliegenden Verlaufs abschließend bestätigt.

## 12. Verbindliche Projektpräferenzen

- Kein Google-Play-Store-Release als Voraussetzung.
- Bevorzugt private Verteilung der APK-Dateien.
- Modularer Kotlin-Code in getrennten Dateien.
- Bestehende Backup-Daten und inkrementelle Archivierung erhalten.
- Pixel-6a-Kompatibilität; StrongBox optional, TEE-Fallback erforderlich.
- Technische Anleitungen müssen konkret und knapp sein.
- Keine unbestätigten Android-Studio-Menüpunkte oder erfundene APIs.
- Vorhandene Dateien zuerst untersuchen, bevor Code neu geschrieben wird.

## 13. Nicht mehr verfügbare Informationen

Im aktuellen Gesprächskontext sind keine vollständigen Projektdateien mehr vorhanden. Insbesondere fehlen:

- vollständige `BackupManager.kt`;
- weitere Kotlin-Dateien / Compose-Screens;
- vollständige `AndroidManifest.xml`;
- `app/build.gradle.kts` und Root-Gradle-Dateien;
- Versionskatalog bzw. `libs.versions.toml`;
- Ressourcen und Icons;
- konkrete FileStation-API-Aufrufe;
- konkrete Login-/Session-Verwaltung;
- Datenmodelle und vollständige JSON-Feldschemata;
- WorkManager-Implementierung;
- Keystore-Implementierung;
- Tests;
- Release-Keystore und Signaturkonfiguration.

Es darf nicht behauptet werden, dass dieses Repository diese Dateien enthält.

## 14. Wiederherstellungspriorität

1. Lokale Windows-Dateien, Android-Studio-Projektverlauf, Papierkorb, Dateiversionsverlauf und Backups durchsuchen.
2. Git-Repositories, lokale .git-Verzeichnisse, alte ZIP-/TGZ-Archive und Android-Studio-Backups prüfen.
3. Falls Quellcode gefunden wird, zuerst unverändert in Git sichern, bevor Reparaturen beginnen.
4. Danach Projekt gegen die Anforderungen dieses Dokuments vergleichen.
5. Den FileStation-Upload anhand des früher funktionierenden Codes wiederherstellen; insbesondere `_sid` als URL-Parameter beachten.
6. SMS- und Jahres-Call-Archive mit Duplikat- und Kollisionsfällen testen.
7. Keystore-Fallback auf Pixel 7 und Pixel 6a prüfen.
8. Play-Protect-Problem separat diagnostizieren; nicht durch bloße Änderung der Signatur als gelöst ansehen.
