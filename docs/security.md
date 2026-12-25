# Sicherheit

Foody ist eine Offline-App; die Synchronisation mit einem selbst gehosteten Server ist optional. Dieses Dokument hält fest, wo fremde Daten hereinkommen, wie sie geprüft
werden und welche Restrisiken bewusst bleiben. Bei Änderungen an Import, Sicherung oder Manifest bitte mitpflegen.

## Angriffsfläche

| Bereich | Stand |
|---|---|
| Netzwerk | `INTERNET` für die optionale Synchronisation und die abschaltbare Online-Produktsuche (siehe unten). Sync: ausschließlich HTTPS zum selbst gehosteten Sync-Server (`network_security_config` in `android/app/src/main/res/xml`: Klartext verboten, nur System-CAs, keine Nutzer-Zertifikate – einzige Ausnahme: die mitgelieferte lokale CA [`foody_local_ca.crt`](../android/app/src/main/res/raw/foody_local_ca.crt) gilt ausschließlich für `foody.homeserver.lan`). `ServerAdresse.pruefen` lehnt andere Schemata sowie Zugangsdaten und Query in der Adresse ab; kein Coil-Netzwerkmodul. Ohne eingerichtetes Konto baut die App keine Verbindung zum Server auf |
| Sync-Token | Gerätetoken (`TokenSpeicher`, `:core:sync`): AES-256/GCM-Schlüssel im Android Keystore (nicht auslesbar), nur das Chiffrat (`IV:Chiffrat`, Base64) liegt in den SharedPreferences; nie im Log. Nicht entschlüsselbar (z. B. Gerätewechsel) → gilt als abgemeldet, neue Anmeldung nötig |
| Debug-Ausnahme | Nur der Debug-Build (`android/app/src/debug`) erlaubt Klartext-`http://`, und nur für `10.0.2.2` und `localhost` (Emulator → Entwicklungsrechner); nur dort akzeptiert `ServerAdresse.pruefen` auch `http` (`lokalesHttpErlaubt = BuildConfig.DEBUG`). Release und „Foody Vorschau“ enthalten die Ausnahme nicht |
| Berechtigungen | Laut zusammengeführtem Manifest der Release-App: `INTERNET` und `ACCESS_LOCAL_NETWORK` (`:app`, siehe „Sync“); `android.permission.health.WRITE_NUTRITION` (`:app`, ADR 0028: nur Ernährung nach Health Connect **schreiben**, erfragt beim Einschalten in Einstellungen › Health Connect, ablehnbar und jederzeit entziehbar; keine Lese-Berechtigung, Foody liest nichts aus Health Connect und schickt nichts daraus an den Server); `de.gesundheit.training.permission.TAGESZIEL_LESEN` (`:app`, ADR 0032: das Tagesziel aus Sanitas lesen, nur mit dem Schalter in Einstellungen › Tagesziel; Sanitas legt die Erlaubnis an, dazu ein `<queries>`-Eintrag nur für `de.gesundheit.training`); für die Kochtimer (`:feature:kochen`) `POST_NOTIFICATIONS` (abgefragt, ablehnbar), `FOREGROUND_SERVICE(_SPECIAL_USE)`, `WAKE_LOCK`, `VIBRATE`; aus WorkManager `ACCESS_NETWORK_STATE` und `RECEIVE_BOOT_COMPLETED`; aus AndroidX `de.foody.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (nur für die App selbst). Keine Kamera-, Speicher- oder Standort-Berechtigung: Bilder über Photo Picker, Dateien über SAF, Fotos über die System-Kamera (`TakePicture`) |
| Dienst | Kochtimer-Dienst: nicht exportiert, läuft nur, solange ein Timer läuft; Wakelock bis zum Timer-Ende |
| Exportierte Komponenten | Nur `MainActivity` (Launcher und Deep Links, siehe unten) und der `activity-alias` `.HealthConnectDatenschutz` auf sie (ADR 0028): Er nimmt nur `VIEW_PERMISSION_USAGE` mit der Kategorie `HEALTH_PERMISSIONS` an und ist mit `android.permission.START_VIEW_PERMISSION_USAGE` geschützt, die nur das System hat; er öffnet nur die Seite „Health Connect“ (Datenschutz), ohne Daten aus dem Intent zu lesen. Dieselbe Seite ist auch über die exportierte `MainActivity` mit derselben Aktion erreichbar, für jede App; das ist harmlos, weil sie nur feste Texte zeigt und nichts ändert. Keine Intent-Filter für fremde Daten, keine WebView. Die Widget-Empfänger sind exportiert (`ScanWidget`, `FotoWidget`, `EinkaufWidget`, `EintragenWidget`, `HeuteWidget`, `KalorienWidget`, `WocheWidget`; sonst fehlen die Widgets in der Liste mancher Hersteller-Launcher); sie reagieren nur auf `APPWIDGET_UPDATE` und zeichnen dabei nur neu (die Widgets mit Daten lesen dazu über `WidgetDatenQuelle`), ändern keine Daten. Aus Bibliotheken sind außerdem exportiert, aber nur für das System erreichbar: `SystemJobService` (WorkManager, `BIND_JOB_SERVICE`), `DiagnosticsReceiver` (WorkManager) und `ProfileInstallReceiver` (beide `DUMP`). PendingIntents (alle `FLAG_IMMUTABLE` und `FLAG_UPDATE_CURRENT`): der Kochmodus aus der Timer-Meldung (`foody://kochen/…`, per `setPackage` nur an Foody) und der Tipp auf die Widgets, explizit an `MainActivity` gebunden – „Scannen“ und „KI-Foto“ (`KnopfWidget`) sowie die Widgets mit Daten (`oeffnen` in `WidgetDaten.kt`: `foody://einkauf/{listeId}`, `foody://eintragen`, `foody://kochen/…`, `foody://tagebuch/{datum}`, `foody://woche` oder ohne Link nur die App) |
| Deep Links | `foody://rezept/{id}`, `foody://einkauf/{listeId}`, `foody://kochen/{rezeptId}?portionen={n}`, `foody://tagebuch/{datum}`, `foody://woche`, dazu `foody://scannen`, `foody://foto` und `foody://eintragen` (Widgets; sie öffnen Eintragen über Heute, `WidgetStart`) (`VIEW` mit `BROWSABLE`): jede Webseite oder App kann sie öffnen. Sie **navigieren nur** und ändern keine Daten, bis man selbst etwas antippt; `foody://eintragen` öffnet nur die Seite Eintragen, `foody://scannen` öffnet zusätzlich den Strichcode-Scanner der Play-Dienste, `foody://foto` die System-Kamera (`TakePicture`, seit ADR 0021 auch ohne Modell; beides sichtbar, abbrechbar, ohne Kamera-Berechtigung der App, das Foto bleibt auf dem Gerät). Unbekannte IDs zeigen „nicht gefunden“, ein ungültiges Datum zeigt heute, Portionen sind auf 1–99 begrenzt; Links ohne passendes Ziel werden verworfen (`deepLinkOeffnen`). Bei laufender App navigiert ein Link im bestehenden Stapel (`singleTask`, `onNewIntent`) |
| FileProvider | Einer: `KameraFotoProvider` in `:core:data` (`${applicationId}.kamera`), nicht exportiert, Schreibrecht nur befristet an die Kamera-App. Gibt nur `cache/kamera/` (Rezeptfotos, verkleinert übernommen) `cache/scan/` (Nährwerttabelle, nach der Erkennung gelöscht) und `cache/mahlzeit/` (Foto für die Fotoerkennung, danach gelöscht) frei |
| Packung scannen | Strichcode über den Google Code Scanner, Texterkennung über ML Kit – beides Play-Dienste, auf dem Gerät, ohne Kamera-Berechtigung. Online-Produktsuche (`OffProduktSuche`, `:core:scan`): HTTPS-GET an Open Food Facts mit der **Produktnummer** (vorher auf Ziffern gefiltert) bzw. für die Markensuche (V5) an `search.openfoodfacts.org` mit dem **Suchtext** (ohne gesagte Menge, Regel 60; ab 3 Zeichen, nach 1 s Tipp-Pause, Zeichen der Abfragesprache als Leerzeichen, höchstens 10 Anfragen je Minute, Antworten mit Treffern für die letzten 30 Suchtexte im Speicher: `Markensuche`), `User-Agent: Foody/<Version>`, eigener OkHttp-Client ohne die lokale CA, Zeitlimit 8 s, Antwort gezählt gelesen und auf 256 kB begrenzt; die Antwort ist fremde Eingabe: Nährwerte wie beim Strichcode geprüft (`NaehrwertScan.plausibel`), nur Strichcodes aus höchstens 14 Ziffern, Texte auf 200 Zeichen gekürzt (sonst lehnten Sync-Server und Sicherung das gemerkte Produkt ab), ein kaputter Treffer fällt allein weg. Abschaltbar unter „Einstellungen → Zutaten → Online-Produktsuche“ (ADR 0013, 0026). Die Play-Dienste laden die beiden ML-Kit-Module nach, sobald die Seite Eintragen offen oder ein Scan-Knopf zu sehen ist (`deferredInstall`, ohne Dialog) |
| Datenbank | Room mit gebundenen Parametern; keine `LIKE`-Abfragen (gesucht wird in Kotlin); rohes SQL nur in Migrationen und den festen Trigger-Anweisungen (`SyncTrigger`) |
| Backup | Daten verlassen das Gerät auf vier Wegen (Health Connect speichert auf dem Gerät, ADR 0028): (1) über den **eigenen Sync-Server** – der vorgesehene Weg, auch für ein neues Handy; (2) über „Sicherung erstellen“ (Prüfungen beim Wiederherstellen unten); (3) zusätzlich, erlaubt: der **Gerätewechsel** von Android (ab Android 12, Kabel oder WLAN von Handy zu Handy) überträgt Datenbank, Einstellungen, Fotos und Modelldateien. Das Sync-Token zieht dabei nicht mit: Sein Schlüssel liegt im Android Keystore und ist nicht übertragbar, die Datei mit dem verschlüsselten Token (`foody_sync.xml`) ist ausgenommen; auf dem neuen Gerät meldet man sich neu an; (4) über „Als CSV speichern“: das Tagebuch als Tabelle, dorthin, wo der Nutzer sie im Dateidialog ablegt (unten). **Kein Cloud-Backup**: `data_extraction_rules.xml` schließt dort alles aus (`allowBackup="false"` wirkt ab Android 12 nur noch darauf) |
| Signatur | Release „Foody“ mit eigenem Schlüssel (nicht im Repository, `keystore.properties`). „Foody Vorschau“ (`.vorschau`) ist mit dem Debug-Schlüssel signiert: nur zum Testen, nicht zur Weitergabe |

## Fremde Eingaben

**Rezept-Import (Markdown):** Höchstens 1 MB pro Datei, Ordnerimport ohne Unterordner. Lesen und Parsen
geschehen außerhalb der Datenbanktransaktion; kaputte Dateien zählen als „fehlgeschlagen“.

**Sicherung wiederherstellen (nur ZIP; reine JSON-Dateien der frühen v1 werden abgelehnt):**
- Zip-Slip: Nur flache Namen `photos/<Ziffern>.jpg`; der Dateiname auf dem Gerät ist immer eine neue UUID.
  Ab Android 14 lehnt zusätzlich `ZipInputStream` `../`-Pfade ab.
- Zip-Bombe: Größen werden beim Lesen gezählt (JSON 64 MB, Foto 32 MB, gesamt 2 GB), nicht aus dem Header übernommen.
- Bildverweise: Nur eigene Fotos (`file:` im Fotoordner) und `content:`-Links. Ein `file:`-Pfad etwa zur eigenen
  Datenbank würde Foody sonst mit eigenen Rechten lesen und beim nächsten Export einpacken (Confused Deputy).
- Zahlen: Länge ≤ 40, Skala −6…20, Präzision ≤ 30 – kein `1E999999999`, das beim Rechnen hängen würde.
- Seit Format 4: Art und Herkunft nur als bekannte Namen, gemerkte Produkte nur mit Ziffern-ID (Strichcode), Nährwerte
  in derselben Zahlenprüfung; unbekannte Nährstoff-Schlüssel fallen weg.
- Seit Format 5: Mahlzeit-Vorlagen, geprüft mit dem `PayloadValidator` wie im Sync (Name, bekannte Mahlzeit,
  höchstens 50 Positionen, IDs, Einheit und Herkunft nur als bekannte Namen, Mengen und Werte in derselben
  Zahlenprüfung); Positionen unbekannter Art fallen weg.
- Seit Format 6: das Profil für die Referenzwerte, geprüft mit dem `PayloadValidator` (Geschlecht und Altersgruppe nur
  als bekannte Namen oder leer); ein ungültiges lässt den Import scheitern. Ältere Formate lassen das vorhandene Profil
  stehen.
- Alles oder nichts: Fotos werden vorgemerkt, die Datenbank in einer Transaktion ersetzt; bei Fehlern bleiben
  Daten und Fotoordner unverändert.

**Tagesziel aus Sanitas (`SanitasLeser`, ADR 0032):**
- Vor jedem Lesen: Die Authority `de.gesundheit.training.ziele` gehört dem Paket `de.gesundheit.training`, und das trägt
  den Auslieferungs-Schlüssel von Sanitas (`hasSigningCertificate`, SHA-256 fest im Code, in allen Varianten derselbe).
  Eine App unter fremdem Schlüssel, auch ein Debug-Build, wird nicht gefragt.
- Höchstens 1.000 Zeilen; je Zeile ein echter Kalendertag genau als `yyyy-MM-dd` (TEXT) und 500 bis 10.000 kcal (INTEGER),
  sonst fällt sie weg. Aus den Prefs wird mit derselben Prüfung gelesen.
- Ausnahmen der anderen App (`SecurityException`, Laufzeitfehler, Absturz) enden als „nicht lesbar“; der Client ist
  „unstable“, damit ein Absturz dort Foody nicht beendet. Gelesen wird auf `Dispatchers.IO`. Foody gibt nichts an Sanitas.

**Tagebuch als Tabelle (CSV, Regel 59):** Namen stammen auch aus Open Food Facts und importierten Rezepten, und eine
Tabellenkalkulation führt Zellen aus, die mit `=`, `+`, `-` oder `@` beginnen (CSV Injection). `TagebuchCsv.feld` setzt
davor einen Apostroph, auch hinter Leer-, Anführungs-, Steuer- und unsichtbaren Zeichen, bei Zeichen in voller Breite und nach einem
Trennzeichen im Namen; Umbrüche werden Leerzeichen, Anführungszeichen verdoppelt. Alle anderen Spalten sind Zahlen, Daten
und feste Wörter. Foody liest keine CSV-Dateien ein.

**Foto-Upload (Sync-Server, `PUT /api/v3/photos/{sha256}`):**
- Pfadsegment muss `^[0-9a-f]{64}$` sein, bevor irgendein Dateizugriff stattfindet; der Dateipfad entsteht nur aus
  diesem Hash und der Konto-ID des Geräts (kein Path-Traversal, keine Fremdzugriffe zwischen Konten).
- Größe ≤ 10 MB, beim Lesen gezählt (nicht aus dem Header übernommen); Content-Type wird nicht vertraut.
- Inhalt muss mit der JPEG-Signatur `FF D8 FF` beginnen und seinen SHA-256 dem Pfad entsprechen (Inhaltsadressierung).
- Schreiben über temporäre Datei im selben Ordner und atomares Umbenennen; unreferenzierte Fotos entfernt die
  Kompaktierung nach 30 Tagen.

**Fotoerkennung (`:core:erkennung`, ADR 0017):**
- Das Foto verlässt das Gerät nie: Erkennung mit llama.cpp auf der CPU, kein Netz, kein Server. Die verkleinerte
  Kopie liegt nur während der Erkennung in `cache/erkennung/`, das Kamerafoto wird danach gelöscht.
- Modelldateien kommen einmal per SAF (z. B. aus OpenCloud), kein Download. Geprüft wird der GGUF-Kopf (Magie,
  Version, Längen begrenzt: Texte ≤ 1 MB, Listen ≤ 10⁸ Einträge, höchstens 10 000 Einträge gelesen) und die SHA-256
  gegen die Dateien aus Phase 0; fremde GGUF-Dateien gehen auch, werden aber nicht als „bekannt“ markiert. Kopiert
  wird erst in `.teil`-Dateien, ein Fehler lässt nichts liegen.
- Die Modelldatei selbst wird von llama.cpp (C++) gelesen; eine böswillig gebaute GGUF-Datei könnte dort einen
  Speicherfehler auslösen. Deshalb nur eigene Dateien importieren (Restrisiko unten).
- Gedächtnis und Protokoll der eigenen Korrekturen (`filesDir/fotoerkennung/`) enthalten nur Namen und Nährwerte,
  keine Fotos; sie bleiben auf dem Gerät (nicht gesynct, nicht in der Sicherung) und sind auf 300 Einträge bzw. 500
  Zeilen begrenzt.
- Die Antwort des Modells ist ein Vorschlag (Regel 29): Name und Zahlen mit Grenzen, gespeichert erst nach dem
  Häkchen; nichts davon wird ausgeführt.

## Sync

Server und Protokoll (`:server`, `:server-sync`, `:api-protocol`); Fremdeingaben sind hier alle Anfragen eines Clients.

- **Authentifizierung:** Jede Sync- und Foto-Route verlangt `Authorization: Bearer <Gerätetoken>` (32 Zufallsbytes,
  serverseitig nur als SHA-256 gespeichert); widerrufene Geräte werden abgewiesen. Passwörter: Argon2id, Mindestlänge
  10 Zeichen; „unbekannter Benutzer“ und „falsches Passwort“ sehen gleich aus. Keine Registrierung über die API;
  Konten legt nur `foody-admin konto-anlegen` an, beim ersten Start auch `FOODY_ADMIN_USER`/`FOODY_ADMIN_PASSWORD`. Tokens laufen nicht von selbst ab: `foody-admin geraete` zeigt die
  letzte Anfrage je Gerät, `abmelden-ungenutzt <tage>` widerruft lange ungenutzte.
- **Konto-Trennung:** Die Konto-ID kommt immer aus dem Gerät, nie aus der Anfrage; Datensätze und Fotos
  (`photos/<Konto>/<sha256>.jpg`) sind nur im eigenen Konto les- und schreibbar, auch nicht per geratener ID.
- **Drosselung:** 5 Fehlversuche je IP und Benutzername sperren den Login 15 Minuten (`429 throttled`, Zustand
  nur im Speicher), ebenso 20 Fehlversuche einer IP über alle Namen. Fehlversuche und neue Sperren stehen im Log
  (Benutzername und IP, nie das Passwort). Die IP stammt aus `X-Forwarded-For` des Reverse-Proxys (siehe
  `server/README.md`). Argon2 rechnet außerhalb des Request-Threads.
- **Eingabeprüfung:** Request-Bodies werden gezählt gelesen und begrenzt (`413`), Payloads wie bei der Sicherung
  validiert (Zahlenformat, Textlängen, Enums, UUIDs); Fotos wie oben. Seit Protokoll 4: Nährwerte als Map mit höchstens
  60 Einträgen, Schlüssel `^[A-Za-z0-9]{1,40}$`, Werte nicht negativ; `off_produkt` nur mit Ziffern-ID (Strichcode).
  Seit Protokoll 5: `mahlzeit_vorlage` mit höchstens 50 Positionen, jede mit bekannter Art und Einheit, Name ≤ 200
  Zeichen, Mengen und Werte nicht negativ. Seit Protokoll 6: `profil` nur mit der festen ID `profil`, Geschlecht
  (`MANN`, `FRAU`) und Altersgruppe (`AB_19`, `AB_25`, `AB_51`, `AB_65`) nur als bekannte Namen oder leer. Das Profil
  ist eine Angabe zur Person (Geschlecht, Altersspanne, kein Geburtsdatum); es liegt wie alle Daten auf den Geräten,
  dem eigenen Server und in Sicherungen, nie bei Dritten.
- **Löschmarkierungen:** Gelöschte Datensätze bleiben als Löschmarkierung erhalten und werden nach 90 Tagen kompaktiert (Geräte mit älterem Cursor machen dann einen Voll-Abgleich).
- **Kein Token im Log:** Token und Passwörter stehen weder in Logs noch in `sync_state.lastError` (nur feste Kennungen),
  Ausnahmen, `SavedStateHandle` oder Backups.
- **Bewusst offen:** Server-Daten liegen unverschlüsselt im Volume des Betreibers; Transportschutz ist TLS am Proxy.
- **Heimnetz (Android 17):** Die App deklariert `ACCESS_LOCAL_NETWORK` (Gruppe „Geräte in der Nähe“) und fragt
  danach erst, wenn der Nutzer in „Server verbinden“ auf „Anmelden“ oder „Jetzt synchronisieren“ tippt
  (`Heimnetz.kt`). Ohne sie sperrt Android 17 jede Verbindung ins lokale Netz, der Server unter `*.lan` wäre nicht
  erreichbar. Sie erlaubt nur Verbindungen ins Heimnetz; Foody sucht dort nichts (kein mDNS, keine Geräteliste).

## Build und Lieferkette

- CI mit `permissions: contents: read`; Actions auf Commit-SHAs festgenagelt.
- Dependabot für Gradle, Actions und das Docker-Image (wöchentlich, gruppiert); Gradle-Wrapper wird von `setup-gradle` geprüft.
- Release-Build mit R8; keine Signaturschlüssel im Repository (`*.jks`, `*.keystore`, `local.properties` ignoriert).

## Bewusste Restrisiken

- **Produktnummer und Suchtext an Open Food Facts:** Verrät, welches Produkt gescannt oder wonach beim Eintragen
  gesucht wurde (und die IP-Adresse). Abschaltbar; dann wird nur im eigenen Katalog, im BLS und unter den gemerkten
  Produkten gesucht und sonst die Nährwerttabelle fotografiert.
- **Sprechen beim Eintragen (ADR 0031):** Foody nimmt nichts auf und hat keine Mikrofon-Berechtigung; es hört die Tastatur
  zu. Ob sie die Aufnahme verschickt, kann Foody weder prüfen noch verhindern. Einstellungen und README nennen die
  Offline-Spracherkennung für Deutsch.
- **Google Play-Dienste beim Scannen:** Code Scanner und Texterkennung laufen auf dem Gerät, die Play-Dienste melden
  dabei aber Nutzungsdaten (welche API, Dauer, Fehler) an Google; laut Google keine Bilder oder Strichcodes. Nicht
  abschaltbar, ohne auf den Scan zu verzichten; ohne Scan entsteht nichts davon.
- **Datenbank unverschlüsselt:** liegt in der App-Sandbox. Sie enthält neben Rezepten und Plan das
  Ernährungstagebuch – das sind **Gesundheitsdaten**. Die Sandbox schützt sie vor anderen Apps; wer das entsperrte
  Gerät hat, sieht sie ohnehin in der App.
- **Sicherungsdatei und Tabelle unverschlüsselt:** Die ZIP-Datei enthält dieselben Daten samt Tagebuch, die CSV-Datei das
  Tagebuch; beide liegen dort, wo der
  Nutzer sie speichert (z. B. Cloud-Ordner). Schutz ist hier der Zugang zu diesem Ordner; ein Passwort für die
  Sicherung ist bewusst nicht eingebaut (ein vergessenes Passwort wäre Datenverlust). Ebenso liegen die Daten auf dem
  Server unverschlüsselt im Volume (siehe „Sync“).
- **Fremde Modelldatei für die Fotoerkennung:** llama.cpp prüft GGUF-Dateien nicht gegen böswillige Inhalte. Die
  App nimmt jede GGUF-Datei an (für den Tausch gegen ein anderes Qwen3-VL), markiert aber nur die bekannten
  Prüfsummen. Wer eine fremde Datei importiert, vertraut deren Herkunft.
- **Native Bibliothek im Repository:** `libfoody_erkennung.so` liegt fertig gebaut in `android/core/erkennung/nativ/`.
  Sie entsteht nur aus `src/main/cpp` und llama.cpp b12024 (Zip mit festgenagelter SHA-256) und wird nach jeder
  Änderung neu gebaut und eingecheckt; die CI prüft das nicht nach.
- **Gradle-Abhängigkeiten ohne Prüfsummen-Verifikation** (`verification-metadata.xml`): Aufwand bei jedem Update
  hoch; Dependabot-Sicherheitswarnungen in den Repository-Einstellungen aktivieren.
