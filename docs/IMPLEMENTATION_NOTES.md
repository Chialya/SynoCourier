# NASBackupTest – Implementierungsdetails und erhaltener Code

Stand: 24.11.2026  
Dieses Dokument enthält den einzigen konkreteren Kotlin-Codeausschnitt, der im Gespräch noch sichtbar war, sowie die daraus ableitbaren Hinweise.

## 1. Bekannte Datei und Compilerfehler

Datei:

`app/src/main/java/de/dasuku/nasbackuptest/backup/BackupManager.kt`

Gemeldeter Fehler:

~~~text
e: file:///C:/Users/Daniel/AndroidStudioProjects/NASBackupTest/app/src/main/java/de/dasuku/nasbackuptest/backup/BackupManager.kt:119:54 Unresolved reference 'knownIds'.
~~~

### Ursache

Die Variable `knownIds` wurde in ihrem eigenen `apply`-Initialisierungsblock bereits verwendet. Während der Initialisierung ist die lokale Variable noch nicht verfügbar.

### Korrigierte Variante

~~~kotlin
val knownIds = HashSet<Long>()
for (i in 0 until oldCalls.length()) {
    knownIds.add(oldCalls.optJSONObject(i)?.optLong("id", -1L) ?: -1L)
}
~~~

Die folgende Ergänzungslogik wurde im Chat gezeigt:

~~~kotlin
var added = 0
yearCalls.forEach {
    if (knownIds.add(it.optLong("id"))) {
        oldCalls.put(it)
        added++
    }
}
~~~

Die Korrektur löst den konkreten Selbstreferenzfehler. Sie ist keine vollständige Prüfung der Backup-Logik.

## 2. Rekonstruierter Kontext des Anruflisten-Codes

Der erhaltene Ausschnitt gruppierte Anrufe nach Kalenderjahr:

~~~kotlin
val callsByYear = calls.groupBy { call ->
    Calendar.getInstance().apply {
        timeInMillis = call.optLong("date")
    }.get(Calendar.YEAR)
}
~~~

Danach wurde je Jahr eine Datei mit dem Namensschema `calls_<Jahr>.json` bearbeitet. Der sichtbare Ausschnitt entsprach sinngemäß folgendem Ablauf:

~~~kotlin
for ((year, yearCalls) in callsByYear) {
    val name = "calls_$year.json"
    val existing = queryFiles(name).firstOrNull()

    val archive = if (existing == null) JSONObject() else try {
        resolver.openInputStream(existing.uri)?.bufferedReader()?.use {
            JSONObject(it.readText())
        } ?: JSONObject()
    } catch (_: Exception) {
        JSONObject()
    }

    val oldCalls = archive.optJSONArray("calls") ?: JSONArray()

    val knownIds = HashSet<Long>()
    for (i in 0 until oldCalls.length()) {
        knownIds.add(oldCalls.optJSONObject(i)?.optLong("id", -1L) ?: -1L)
    }

    var added = 0
    yearCalls.forEach {
        if (knownIds.add(it.optLong("id"))) {
            oldCalls.put(it)
            added++
        }
    }

    if (existing == null || added > 0) {
        val json = JSONObject().apply {
            put("formatVersion", 1)
            put("year", year)
            put("updatedAt", System.currentTimeMillis())
            put("calls", oldCalls)
        }

        val uri = if (existing == null) {
            writeNew(name, json)
        } else {
            overwrite(existing.uri, json)
        }

        output += BackupFile(uri, name, existing != null)
    }
}
~~~

**Achtung:** Dies ist eine Rekonstruktion des im Chat sichtbaren Codes, kein aus dem Originalprojekt wiederhergestellter vollständiger Dateiinhalt. Signaturen von `queryFiles`, `writeNew`, `overwrite`, `BackupFile`, `calls` und `resolver` sind nicht bekannt.

## 3. Beim Wiederaufbau zu prüfende Randfälle

Die ursprüngliche Logik sollte nicht blind übernommen werden. Folgende Punkte müssen geprüft werden:

1. **Fehler beim Lesen einer vorhandenen Datei:** Der gezeigte Code fällt bei Parse-/I/O-Fehlern auf ein leeres JSONObject zurück. Wird anschließend überschrieben, könnte ein vorhandenes Archiv verloren gehen. Bei beschädigtem Archiv sollte die App zunächst abbrechen oder eine Sicherungskopie erstellen, statt stillschweigend leer weiterzuschreiben.
2. **Fehlende Call-ID:** Der gezeigte Code verwendet `-1L` als Fallback. Mehrere Einträge ohne gültige ID würden dadurch als Duplikate behandelt. Fehlende IDs sollten separat validiert werden.
3. **Zeitstempel:** `date` wird in Millisekunden erwartet. Einheit und Zeitzone vor Verwendung prüfen.
4. **Jahreswechsel:** Für jeden Anruf muss das Jahr anhand des Anrufzeitstempels und nicht anhand des aktuellen Datums ermittelt werden.
5. **Leeres Jahresarchiv:** Verhalten bei null Anrufen und bei einer bereits existierenden leeren Jahresdatei testen.
6. **Upload-Abbruch:** Eine Datei sollte nicht als erfolgreich gesichert gelten, bevor der NAS-Upload serverseitig bestätigt wurde.
7. **Doppelte Ausführung:** Zwei gleichzeitige Backup-Läufe dürfen dieselbe Jahresdatei nicht parallel überschreiben.

## 4. SMS-Dateinamen

Bekannte Vorgabe:

- Unterordner `SMS`.
- Eine JSON-Datei je SMS.
- Namensschema `YYMMDDHHMM_RN`.
- Bei Dateinamenskollisionen Suffixe `_1`, `_2` usw.

Nicht erhalten sind vollständiges SMS-JSON-Schema, Bedeutung von RN, Sortierung, Zeitzonenregeln und Verhalten bei identischen SMS-Inhalten. Beim Wiederaufbau müssen diese Punkte anhand alter Sicherungsdateien geklärt werden.

## 5. FileStation-API – erhaltene Erkenntnis

- Ziel: Synology DS920+.
- HTTPS-Port: 5001.
- Zielverzeichnis: `/volume1/Software/NASBackupTest`.
- FileStation-Upload war zuvor bereits funktionsfähig.
- Der Session-Token `_sid` muss als URL-Parameter übergeben werden.

Die genauen API-Endpunkte und Parameternamen sind im aktuellen Erinnerungsstand nicht vollständig enthalten. Keine erfundenen Endpunkte implementieren.

## 6. Android Build-Konfiguration

Explizite Mindestversion:

~~~kotlin
android {
    defaultConfig {
        minSdk = 36
    }
}
~~~

Android 16 = API 36.

Historisch bekannt war ein Target SDK 37. Den tatsächlich verwendeten Stand von `compileSdk`, `targetSdk`, Android Gradle Plugin, Kotlin- und Compose-Versionen aus den echten Dateien ermitteln, sobald diese wiedergefunden werden.

Bekannter Debug-Ausgabepfad:

~~~text
C:\Users\Daniel\AndroidStudioProjects\NASBackupTest\app\build\outputs\apk\debug\app-debug.apk
~~~

## 7. Was nicht rekonstruiert werden darf

Ohne Originaldateien dürfen nicht als Tatsachen ausgegeben werden:

- exakte SMS-Feldliste;
- exakte Call-Feldliste;
- FileStation-URL und Request-Parameter außer dem bekannten `_sid`-URL-Parameter;
- konkrete Login-/Session-Klasse;
- exakte Kotlin-Klassennamen außer `BackupManager` und den im Ausschnitt sichtbaren Symbolen;
- exakte WorkManager-Worker-Klasse;
- Keystore-Alias, Nonce-Format und Credential-JSON;
- App-Icon, Screens und UI-Layout.

Erst lokale/alte Projektdateien suchen. Wenn nichts auffindbar ist, anhand der Anforderungen neu aufbauen und jede neu getroffene Entscheidung dokumentieren.
