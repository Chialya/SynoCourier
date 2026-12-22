# Regeln

## Arbeitsweise
- Deutsch, Du-Form, kurz, sachlich. Dem Nutzer präzise sagen, wenn er selbst etwas tun muss. Keine Abschlussangebote, APK nicht ungefragt anbieten.
- Nur ausdrücklich beauftragte Bereiche ändern; Gesamtumfang des Auftrags als Checkliste behandeln. Danach vollständigen Diff prüfen.
- Vor Änderungen echte Dateien und aktuellen Stand des Arbeits-Branches prüfen, nicht aus alten Beschreibungen schließen. Keine Annahmen als Tatsachen.
- Änderungen nur nach Freigabe des Nutzers; direkt auf den Arbeits-Branch committen (bis zum Abschluss des Umbaus `umbau/modular`, danach `main`) und pushen (keine PRs, keine neuen Branches/Forks). Historische Branches (z. B. `milestone/v3-build-291`) unangetastet lassen.
- Status immer getrennt angeben: Code implementiert / Build erfolgreich / Geräteprüfung bestanden. Nie Commit, Push oder Build-Erfolg behaupten, ohne live zu prüfen.
- Bibliotheks- und Action-Versionen vor Änderungen per Suche prüfen, nie aus dem Gedächtnis.

## Plattform
- minSdk 36 (Android 16), compile/targetSdk 37. App-Anzeige nur `Build N (TT.MM.JJJJ HH:MM)` (versionName aus CI), keine Versionsnummer.

## CI (Details `AGENTS_CI.md`)
- Normaler Push baut nichts. Debug-Build nur nach ausdrücklichem „bauen“ des Nutzers: manueller Start, auf `main` auch per eigener Commit-Zeile `Build-Mode: debug`. Doku-Änderungen: nie bauen.
- Diese Marke in erklärendem Text **nie als eigene Zeile** schreiben.
- Release nur per manuellem „Run workflow“ (Auswahl „release“) durch den Nutzer.

## UI-Schutz
- Bestehendes Design nicht neu interpretieren. Bei engen Designaufträgen nur die genannten Eigenschaften ändern.
- Icons/Logos (Größe, Zuordnung) besonders schützen; alle vier Wiederherstellungs-Module erhalten.
- Seite 2: Bei reinen Textänderungen alle nicht-textlichen Elemente exakt erhalten.
- Farben/Größen aus `AGENTS_SPEZ.md` nicht eigenmächtig abwandeln.

## Daten-Sicherheit
- Erst übertragen, dann verifizieren, erst dann alte Daten löschen. Bei Fehlern oder Unsicherheit alte NAS-Backups erhalten; nie vollständig/unsicher löschen.
- Wiederherstellung muss alte Backupformate weiter unterstützen (Ausnahme: Anrufliste nur `calls_YYYY.json`).

## Nachbar-Repo
- `Chialya/FDroid-Repository` (main = Workflows/Metadaten, gh-pages = Index). Bei App-ID-, Namens- oder Tag-Änderungen dort `publish-fdroid.yml`/`reindex-fdroid.yml` mitprüfen.
