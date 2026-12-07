# SynoCourier – Verbindliche Arbeitsregeln

## Verbindliche Projektquelle
- Die vier Dateien unter `docs/` sind die maßgebliche Projektdokumentation: `ARBEITSREGELN.md`, `PROJEKTSTATUS.md`, `OFFENE_PUNKTE.md` und `ENTSCHEIDUNGEN.md`.
- Vor jeder Projektarbeit alle vier Dateien direkt aus dem aktuellen Stand von `main` lesen. Gesprächserinnerungen und ältere Chat-Zusammenfassungen sind kein Ersatz.
- Zusätzlich den aktuellen `main`-Commit sowie die für den Auftrag betroffenen Quelldateien prüfen. Nicht aus einer früheren Beschreibung auf den aktuellen Codezustand schließen.
- Nach freigegebenen Änderungen die betroffenen Dokumentationsdateien aktualisieren. Statusangaben müssen zwischen Code-Implementierung, erfolgreichem Build und manueller Geräteprüfung unterscheiden.
- Wenn Dateien, GitHub-Zugriff oder Prüfungen nicht verfügbar sind, das vor einer Änderung offen mitteilen und nicht so tun, als sei geprüft worden.

## Kommunikation und Umsetzung
- Deutsch, Du-Form, kurz, direkt und sachlich.
- Keine unnötigen technischen Ausführungen, keine allgemeinen Abschlussangebote.
- Vorhandene Anforderungen vollständig berücksichtigen; nicht nur den letzten Satz bearbeiten.
- Bei jeder Änderung den freigegebenen Gesamtumfang als verbindliche Checkliste behandeln.
- Nur ausdrücklich beauftragte Bereiche ändern. Nicht betroffene UI-Elemente, Funktionen, Icons, Abstände, Farben, Schriftgrößen und Abläufe unangetastet lassen.
- Bestehendes Design nicht neu interpretieren. Eine Änderung an einem Element ist keine Freigabe, benachbarte Elemente oder das gesamte Layout anzupassen.
- Nach Änderungen den vollständigen Diff kontrollieren: Auftrag erfüllt und keine unbeabsichtigten Änderungen an anderen Bereichen.
- Keine Annahmen als Tatsachen darstellen. Unklare Anforderungen gezielt klären.
- Vor Änderungen relevante Dateien und tatsächliche Implementierung prüfen. Nach Änderungen gezielt kontrollieren, dass alle Anforderungen erfüllt und nicht betroffene Bereiche erhalten sind.

## GitHub-, Commit- und Build-Ablauf
- Repository `Chialya/SynoCourier`, Branch `main`.
- Keine zusätzlichen Forks. Entwicklungs- oder Hilfsbranches nur nach ausdrücklicher Anweisung anlegen.
- `main` bleibt der stabile Integrationsstand; reguläre neue Quellcodeentwicklung erfolgt nicht direkt auf `main`, solange ein freigegebener Entwicklungsbranch besteht.
- `milestone/v3-build-291` wurde am 07.12.2026 auf Wunsch des Nutzers gelöscht. Der zugehörige Commit bleibt in der Git-Historie erhalten; es besteht kein separater Meilensteinbranch mehr.
- `development/next` ist der Arbeitsbranch für die laufende Entwicklungsphase. Neue Quellcodeänderungen werden dort gesammelt.
- Änderungen nach Freigabe gemeinsam committen und bauen. Nach erfolgreicher Prüfung und ausdrücklicher Freigabe in `main` integrieren.
- Dokumentationskorrekturen dürfen bei ausdrücklichem Auftrag direkt auf `main` erfolgen; reine Dokumentationscommits erhalten `[skip ci]`.
- Änderungen zunächst sammeln. Nicht zwischen einzelnen Arbeitsschritten committen oder bauen.
- Erst wenn der Nutzer ausdrücklich erklärt, dass alle Änderungen abgeschlossen sind bzw. den Build freigibt: alle freigegebenen Änderungen in EINEM Commit zusammenfassen und EINEN Build auslösen.
- Keine kosmetischen Einzel-Commits und keine automatischen Builds zwischendurch.
- Dokumentationsänderungen ohne APK-Build nach Möglichkeit mit `[skip ci]` committen, weil der Workflow auf jeden Push nach `main` reagiert.
- Niemals behaupten, ein Commit sei erstellt/gepusht oder ein Build erfolgreich, ohne den Zustand live zu verifizieren.
- Nach einem Build Run-Status, Jobstatus und APK-Artefakt tatsächlich prüfen. Buildnummern ohne Zusatz-Unterversionen.
- Nutzer möchte die APK nicht ungefragt angeboten bekommen.

## UI-Schutzregeln
- Bestehendes Design nicht neu interpretieren oder umfassend umbauen.
- Bei eng begrenzten Designaufträgen ausschließlich die benannten Eigenschaften ändern.
- Icons/Logos, deren Größe und Zuordnung sind besonders zu schützen. Alle vier Wiederherstellungs-Module müssen erhalten bleiben.
- Seite 2: Wenn nur Textzeilen geändert werden sollen, alle nicht-textlichen Elemente exakt erhalten (Modul-Mini-Icons, grüner Statuspunkt, Karten, Abstände, Farben, Schatten, Anordnung).
- Farben und Größen aus `PROJEKTSTATUS.md` bzw. `ENTSCHEIDUNGEN.md` nicht eigenmächtig abwandeln.

## Sicherheits- und Datenregeln
- Bei Backup-/Synchronisationsbereinigung zuerst übertragen, danach verifizieren, erst dann alte Daten löschen.
- Bei Übertragungs- oder Verifikationsfehlern alte NAS-Backups erhalten.
- Niemals vollständige Löschung oder unsichere Löschung ausführen.
- Wiederherstellung muss alte Backupformate weiterhin unterstützen, sofern nicht ausdrücklich anders freigegeben.


## Branch- und Meilensteinstrategie
- `main`: stabiler Integrationsstand; Build 306 bleibt bis zur ausdrücklichen Integration unverändert.
- `development/next`: aktiver Arbeitsbranch für die laufende Entwicklungsphase.
- Der frühere Branch `milestone/v3-build-291` wurde gelöscht. Der Build-291-Commit bleibt in der Git-Historie erhalten.
- Keine automatische Rücksetzung von `main`. Bei Problemen werden Änderungen auf dem Arbeitsbranch geprüft und gezielt korrigiert.
