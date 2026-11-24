# NASBackupTest – private APK-Verteilung und Play Protect

Stand: 24.11.2026

## 1. Nutzeranforderung

Die App soll privat verteilt werden. Eine Veröffentlichung im Google Play Store ist ausdrücklich nicht gewünscht.

Gewünschtes Szenario:

- Release-APK selbst erstellen.
- APK privat bereitstellen, beispielsweise über die eigene Synology.
- Installation auf ausgewählten Android-Geräten.
- Updates mit gleichbleibender App-Signatur.
- Der Nutzer wäre notfalls bereit, eigene Zertifikate auf den Endgeräten zu installieren.

## 2. Beobachtetes Problem

Gemeldeter Ablauf:

- Eine selbst erstellte APK ließ sich per Android Studio/ADB auf einem Pixel installieren.
- Auf einem anderen Pixel 7 mit Android 17 wurde die Installation außerhalb von Android Studio von Google Play Protect blockiert.
- Der genaue Wortlaut der Warnung wurde nicht gespeichert.
- Es ist nicht abschließend bekannt, ob die Blockade aufgrund der App-Berechtigungen, der Reputation/Unbekanntheit der APK, der Installationsquelle oder eines anderen Erkennungsgrundes erfolgt.

Die frühere Aussage, dass die SMS-/Anruflistenberechtigungen wahrscheinlich die Ursache seien, war nur eine Hypothese und ist nicht bestätigt.

## 3. Signatur: wofür sie hilft und wofür nicht

Eine eigene dauerhafte Release-Signatur ist für private Verteilung sinnvoll und erforderlich:

- Release-Keystore einmalig anlegen.
- Keystore und Passwörter sicher extern sichern.
- Jede spätere Version mit demselben passenden Signaturschlüssel signieren.
- Keystore niemals in dieses öffentliche Repository einchecken.

Die Signatur identifiziert die App für Android-Update-Kompatibilität und erkennt nachträgliche Änderungen an der APK.

**Eine eigene Signatur ist keine garantierte Play-Protect-Ausnahme.** Es darf nicht versprochen werden, dass ein selbst signiertes APK deshalb ungewarnt installiert werden kann.

## 4. Zertifikate auf Endgeräten

Wichtige technische Trennung:

Ein vom Nutzer installiertes CA-/TLS-Zertifikat dient üblicherweise zur Vertrauensprüfung von TLS-Verbindungen. Es ist nicht automatisch eine APK-Whitelist und macht eine App nicht zu einer von Play Protect geprüften oder freigegebenen App.

Android APKs werden anhand ihrer APK-Signatur verifiziert. Das Installieren eines zusätzlichen TLS-Zertifikats auf dem Gerät ist daher nicht als Lösung der Play-Protect-Blockade anzusehen.

## 5. Konkreter Diagnoseplan – ohne Vorannahme

Wenn der Quellcode wieder vorhanden ist, zuerst diese Daten erfassen:

1. Exakter Wortlaut und Bildschirm der Play-Protect-Meldung.
2. Android-Version und Build des betroffenen Pixel 7.
3. Installationsquelle: Browser, Synology-Datei-Download, Files-App, USB/ADB oder andere Quelle.
4. APK-Signatur-Zertifikat und SHA-256 der APK.
5. Package ID und VersionCode/VersionName.
6. Vollständige Liste der im finalen APK-Manifest deklarierten Permissions.
7. Ob eine frische Debug-APK und eine korrekt signierte Release-APK dasselbe Verhalten zeigen.
8. Ob eine lokal erzeugte APK nach Download von der Synology anders behandelt wird als dieselbe APK per USB.

Nur diese Daten erlauben eine belastbare Ursachenanalyse.

## 6. Anforderungen an die Lösungsprüfung

Die Lösung muss folgende Anforderungen erfüllen:

- Kein verpflichtender Play-Store-Release.
- Private Verteilung muss möglich bleiben.
- SMS- und Anruflisten-Backup-Funktion darf nicht einfach entfernt werden.
- Keine falsche Zusage, dass ein anderes Zertifikat Play Protect abschaltet.
- Keine Empfehlung, Play Protect pauschal zu deaktivieren, bevor Ursache und Risiko bekannt sind.
- Falls Android/Play Protect eine manuelle Freigabe oder gerätebezogene Einstellung vorsieht, muss die konkrete Option anhand der tatsächlichen Meldung und der aktuellen Android-Version geprüft werden.

## 7. Release-Erstellung

Android Studio bietet einen signierten APK-Build über:

`Build → Generate Signed Bundle / APK → APK`

Eine Release-Variante wird mit einem eigenen Keystore signiert. Details hängen vom vorhandenen Gradle-Projekt und dessen Signaturkonfiguration ab.

Der Keystore gehört in ein sicheres, separates Backup – niemals in GitHub, auch nicht in ein privates Repository. Sinnvoll ist eine dokumentierte Sicherung des Keystores und der Zugangsdaten in einem Passwortmanager plus einem getrennten verschlüsselten Backup.

## 8. Offener Status

**Nicht gelöst.** Zum jetzigen Stand existiert keine verifizierte Methode, die Play-Protect-Sperre bei privater APK-Verteilung zuverlässig zu beseitigen. Der nächste sinnvolle Schritt ist die Diagnose mit dem exakten Blockiertext und dem originalen Release-APK/Manifest, nicht das Ändern beliebiger Signaturen oder das Installieren beliebiger Zertifikate.
