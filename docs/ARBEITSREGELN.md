# SynoCourier – Verbindliche Arbeitsregeln

## Kommunikation und Umsetzung
- Deutsch, Du-Form, kurz, direkt und sachlich.
- Keine unnötigen technischen Ausführungen, keine allgemeinen Abschlussangebote.
- Vorhandene Anforderungen vollständig berücksichtigen; nicht nur den letzten Satz bearbeiten.
- Bei jeder Änderung den freigegebenen Gesamtumfang als verbindliche Checkliste behandeln.
- Nur ausdrücklich beauftragte Bereiche ändern. Nicht betroffene UI-Elemente, Funktionen, Icons, Abstände und Abläufe unangetastet lassen.
- Keine Annahmen als Tatsachen darstellen. Unklare Anforderungen gezielt klären.
- Vor Änderungen relevante Dateien und tatsächliche Implementierung prüfen. Nach Änderungen gezielt kontrollieren, dass alle Anforderungen erfüllt und nicht betroffene Bereiche erhalten sind.

## GitHub-, Commit- und Build-Ablauf
- Repository `Chialya/SynoCourier`, Branch `main`.
- Keine zusätzlichen Branches oder Forks ohne ausdrückliche Anweisung.
- Änderungen zunächst sammeln. Nicht zwischen einzelnen Arbeitsschritten committen oder bauen.
- Erst wenn der Nutzer ausdrücklich erklärt, dass alle Änderungen abgeschlossen sind bzw. den Build freigibt: alle freigegebenen Änderungen in EINEM Commit zusammenfassen und EINEN Build auslösen.
- Keine kosmetischen Einzel-Commits und keine automatischen Builds zwischendurch.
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
