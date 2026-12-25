# Foody

Offline-first Android-App für Rezepte, Nährwerte, Ernährungstagebuch, Wochenplan und Einkaufsliste, mit optionalem
eigenem Sync-Server. Ein Nutzer, zwei Geräte (Handy und Tablet).

`Rezept → Portionen → Wochenplan → Zutaten zusammenfassen → Einkaufsliste`, dazu `Eintragen → Tagebuch → Tagesbilanz`.

**Stand:** Foody V3 ist seit dem 2026-10-28 im Alltag (Umfang: [ADR 0011](docs/adr/0011-v3-umfang-ein-nutzer.md),
letzter Stand der V3: Tag `v3-final`); V4 ist gebaut und abgenommen, der Umstieg auf den Geräten steht an (`docs/STATUS.md`). Die aktuelle Version steht in
`android/app/build.gradle.kts` (`versionName`). Installieren und aktualisieren: [`docs/installation.md`](docs/installation.md),
kurz: [`docs/installation-kurz.md`](docs/installation-kurz.md).

## Bedienung

Vier Bereiche – **Heute · Rezepte · Woche · Einkauf** – liegen nebeneinander; man wischt zwischen ihnen oder tippt
oben in der Kapitelmarke auf den Bereich. Daneben stehen **Eintragen** und das Zahnrad für die **Einstellungen**
(ADR 0023). Details (Rezept, Kochen, Tagebuch, Eintragen …) öffnen sich als eigene Seiten darüber. Auf dem Tablet
gleich, ab 840 dp mit zwei Spalten.

## Funktionen

- **Heute:** nächste Mahlzeit aus dem Plan mit kcal je Portion, ohne Plan ein Rezeptvorschlag, Tagebuch des Tages mit Vorschlägen
  „Gegessen?“, Tagesbilanz gegen das Tagesziel, Zucker gegen einen Richtwert (10 % des kcal-Ziels, Regel 36), offener
  Einkauf. Darunter „Eintragen · Scannen · Foto“ (ohne Fotoerkennung „Nährwerte“ für das Foto der Nährwerttabelle): mit Scanner oder Kamera gleich
  los.
- **Tagebuch:** Tage mit allen Mahlzeiten. Eine leere Mahlzeit übernimmt „Wie gestern“ (Regel 51) oder eine eigene
  **Vorlage** (Regel 52).
- **Wochenüberblick** (aus dem Tagebuch, Regel 55): kcal je Tag und der Durchschnitt über die Tage mit Einträgen, Vitamine
  und Mineralstoffe gegen die DGE-Referenzwerte (mit Geschlecht und Alter aus den Einstellungen). Lücken stehen als
  „mind.“, „zu wenig Daten“ oder „unbekannt“ da, nie als 0.
- **Eintragen** (ADR 0021): erst erfassen – Foto, Strichcode, Suche in Rezepten, Zutaten und dem
  **Bundeslebensmittelschlüssel** (offline, auch bairische Namen; ADR 0018) oder „Zuletzt & oft“ –, dann Menge (vom
  letzten Mal vorbelegt) und Mahlzeit bestätigen. Die Suche versteht auch „200 Gramm Skyr“, getippt oder über das Mikrofon
  der Tastatur gesprochen (Regel 60, ADR 0031). Nährwerte werden beim Eintragen festgehalten (ADR 0007). Was nach Scan, Foto oder frei eingetragen wird,
  lässt sich **als Produkt anlegen** (Regel 37); gibt es schon ein ähnliches, schlägt Foody es vor (Regel 49). Passen
  die Werte nicht zusammen (kcal zu den Nährstoffen, Zucker zu Kohlenhydraten …), fragt Foody vor dem Speichern nach
  (Regel 40).
- **Fotoerkennung** (ADR 0017): Ein Foto des Tellers schlägt Name, Menge und kcal vor. Genauer wird es mit einem
  Hinweis („Reis, Hähnchen“) und dem gewogenen Gewicht. Das Modell (Qwen3-VL) läuft nur auf dem Handy und wird einmal
  importiert (zwei Dateien); das Foto verlässt das Gerät nie.
- **Packung scannen** (ADR 0008, 0013): Strichcode, dann eigener Katalog, dann Open Food Facts (abschaltbar), sonst
  Foto der Nährwerttabelle. Werte werden nur vorausgefüllt.
- **Markensuche** (ADR 0026): Die Suche beim Eintragen fragt nach einer Tipp-Pause auch Open Food Facts (derselbe
  Schalter). Gescannte und gewählte Produkte merkt sich Foody; sie sind danach offline auffindbar, auf beiden Geräten.
- **Health Connect** (ADR 0028, abschaltbar, anfangs aus): schreibt das Tagebuch mit allen bekannten Nährstoffen nach
  Health Connect, zu festen Uhrzeiten je Mahlzeit; was früher eingetragen ist, steht bis dahin mit der aktuellen da.
  Foody liest dort nichts.
- **Tagesziel aus Sanitas** (ADR 0032, anfangs aus): übernimmt das Wochenziel der Sport-App, jeder Tag behält seines. Ohne
  Sanitas gilt das eigene Ziel.
- **Rezepte:** Liste mit Suche und Filtern, Detail mit Portionen und Nährwerten, Editor, **Import aus Markdown**
  (einzelne Dateien oder ein Ordner; schon importierte Quellen werden übersprungen).
- **Kochen:** ein Schritt je Seite mit den Teilmengen, Zeitangaben als Timer (auch im Hintergrund), danach
  „Rezept anpassen“.
- **Woche:** Wochenplan mit kcal je Tag, „Leere Tage füllen“ schlägt Rezepte vor.
- **Einkauf:** Liste aus dem Plan mit Vorschau, gruppiert nach Abteilung, „Mit Plan abgleichen“ nach Planänderungen
  (ADR 0004), Rezepte auch direkt auf die Liste.
- **Einstellungen:** Sync-Server, Sicherung als ZIP, Tagebuch als CSV-Tabelle, Darstellung (Hell/Dunkel/System, acht Farbwelten), Tagesziel,
  **Zutatenkatalog**, Fotoerkennung, Online-Produktsuche, Health Connect, Mahlzeit-Vorlagen, Angaben für die
  Referenzwerte.
- **Widgets:** „Heute“, „Kalorien“ (mit Eiweiß), „Einkauf“, „Woche“, „Schnell eintragen“, „Scannen“ und „KI-Foto“.

**Design:** nur **Milchglas** mit wählbarer Farbwelt (ADR 0015, 0024). Sechs weitere Stile ruhen; ihre Szenen liegen in
`src/stile/` und werden nur mit `-Pfoody.stile` gebaut. Gerüst, Bausteine und Schriften der Stile bleiben in
`:core:designsystem`, die Widget-Farben in `:app` (ADR 0025).

## Synchronisierung (optional)

Foody funktioniert ohne Server. Wer Handy und Tablet abgleichen will, betreibt einen eigenen Sync-Server (Docker,
hinter Traefik mit HTTPS) und verbindet die App unter Einstellungen → Konto. Aufbau und Betrieb:
[`server/README.md`](server/README.md); Entscheidungen: ADR 0006 und 0011.

## Projektstruktur

| Ordner | Modul | Inhalt |
|---|---|---|
| `android/app/` | `:app` | App-Hülle: Hilt, Navigation (Seiten wischen), Deep Links, Widgets |
| `android/feature/<bereich>/` | `:feature:heute`, `:rezepte`, `:kochen`, `:woche`, `:einkauf`, `:einstellungen`, `:zutaten` | ein Modul je Bereich; Features kennen sich nicht |
| `android/core/data/` | `:core:data` | Room (`foody.db` Version 15), Repositories, Fotos, Sicherung, Startdaten, BLS-Auszug |
| `android/core/sync/` | `:core:sync` | Sync-Client: Server-Zugang, Sync-Lauf, Verbinden/Trennen, Token |
| `android/core/scan/` | `:core:scan` | Packung scannen (ADR 0013) |
| `android/core/erkennung/` | `:core:erkennung` | Fotoerkennung mit llama.cpp auf dem Gerät (ADR 0017) |
| `android/core/healthconnect/` | `:core:healthconnect` | allgemeiner Zugang zu Health Connect ohne Foodys Daten (ADR 0030) |
| `android/core/gesundheit/` | `:core:gesundheit` | Ernährung nach Health Connect schreiben (ADR 0028) |
| `android/core/designsystem/` | `:core:designsystem` | Farbwelten, Milchglas, Komponenten, Theme; Gerüst der ruhenden Stile |
| `android/core/testing/` | `:core:testing` | nur für Tests: `ViewModelHalter`, `nachProzessende()`, Bildvergleich |
| `android/katalog/` | `:katalog` | kleine App zum Ansehen des Designsystems |
| `android/baselineprofile/` | `:baselineprofile` | Baseline-Profil der App, Kurztest der R8-Variante (CI) |
| `build-logic/` | – | Convention-Plugins (`foody.android.application`, `.library`, `.feature`, `.test`) |
| `shared/domain/` | `:domain` | reines Kotlin: Einheiten, Skalierung, Nährwerte, Einkauf, Import, Suche |
| `shared/api-protocol/` | `:api-protocol` | Protokoll 6 des Servers (`/api/v3`): DTOs, Prüfung, Version |
| `server/sync/` | `:server-sync` | optionaler Sync-Server (Ktor + SQLite): API, Konten, Sync, Fotos, Admin-Befehle |
| `server/start/` | `:server` | Startpunkt (`main`) und Docker-Image |
| `werkzeuge/` | – | `bls_auszug.py` (BLS-Auszug aus der amtlichen Excel-Datei); für die ruhenden Stile `schriften_beschneiden.py`, `pergament_erzeugen.py`, `shamisen_erzeugen.py` |

Abhängigkeiten laufen nur nach unten: `:app` → `:feature:*` → `:core:*` → `:domain`, `:api-protocol`. Änderungen unter
`shared/api-protocol/` oder `server/` heißen: Server neu bauen (`server/README.md`, Update).

Weiter: [`docs/architecture.md`](docs/architecture.md) (Ist-Stand je Modul), [`docs/domain-rules.md`](docs/domain-rules.md)
(fachliche Regeln), [`docs/security.md`](docs/security.md), Entscheidungen in [`docs/adr/`](docs/adr/), Offenes in
[`ToDoS/aufraeumliste.md`](ToDoS/aufraeumliste.md).

## Bauen & Testen

JDK 21+ (z. B. das JBR von Android Studio), Android SDK mit Plattform 37.1, AGP 9, Gradle 9. Die App läuft ab
**Android 16** (`minSdk` 36, `targetSdk` 37).

```bash
./gradlew :domain:test                 # schnelle JVM-Tests des Rechenkerns
./gradlew :feature:rezepte:test        # Tests eines Bereichs (Robolectric)
./gradlew check "-Proborazzi.test.verify=true"   # Unit-Tests, Lint und Bildvergleich, wie die CI
./gradlew ktlintPruefen                # Kotlin-Stil (Regeln in .editorconfig), wie die CI
./gradlew :app:assembleDebug           # „Foody Debug“ (de.foody.app.debug)
./gradlew :app:assembleVorschau        # „Foody Vorschau“ (R8 wie ein Release, eigene App-ID)
./gradlew :app:assembleRelease         # „Foody“ (mit eigenem Schlüssel signiert)
./gradlew :core:data:connectedCheck    # Room und Migrationen auf dem Emulator
./gradlew check "-Pfoody.stile"        # mit den ruhenden Stilen
```

Die drei Varianten „Foody“ (`de.foody.app`), „Foody Debug“ (`.debug`) und „Foody Vorschau“ (`.vorschau`) haben
getrennte Daten. Signaturschlüssel, APK-Ablage und Update: [`docs/installation.md`](docs/installation.md). Sync gegen
einen Test-Server: [`server/README.md`](server/README.md), Abschnitt „Test-Server“.

## Datenschutz

Kein Konto bei Dritten, keine Werbung, keine Analyse. Alle Daten liegen lokal in Room; kein Cloud-Backup
(`data_extraction_rules.xml`). Ins Internet geht die App nur für

- den **optionalen Sync** mit dem eigenen Server (nur HTTPS),
- die **Online-Produktsuche** (Produktnummer beim Scannen, Suchtext beim Eintragen an Open Food Facts, abschaltbar),
- die **Google Play-Dienste** beim Scannen: Strichcode-Scanner und Texterkennung laufen auf dem Gerät, die Dienste
  laden ihre Module nach und melden Nutzungsdaten an Google.

Nach **Health Connect** (auf dem Gerät) schreibt Foody nur, wenn du es einschaltest und erlaubst. Aus
**Sanitas** (auf demselben Gerät) liest Foody nur das Tagesziel, und nur mit eingeschaltetem Schalter.

Die Fotoerkennung läuft ganz auf dem Gerät. Fotos aus der Kamera kommen über die System-Kamera, Bilder über den Photo
Picker, Dateien über den Dateidialog – dafür braucht die App keine Berechtigung.

Sprichst du beim Eintragen, hört die Tastatur zu, nicht Foody. Damit nichts das Handy verlässt, lade in den Einstellungen
der Tastatur die Offline-Spracherkennung für Deutsch.

**Berechtigungen** (aus den Manifesten der App, `:feature:kochen` und der Bibliotheken):

| Berechtigung | wofür |
|---|---|
| `INTERNET` | Sync, Online-Produktsuche |
| `ACCESS_LOCAL_NETWORK` | Sync mit einem Server im Heimnetz (Android 17); erst beim Anmelden abgefragt |
| `android.permission.health.WRITE_NUTRITION` | Ernährung nach Health Connect schreiben; erst beim Einschalten abgefragt |
| `de.gesundheit.training.permission.TAGESZIEL_LESEN` | Tagesziel aus Sanitas lesen; vergibt Sanitas ohne Rückfrage |
| `ACCESS_NETWORK_STATE` | WorkManager: Sync erst, wenn Netz da ist |
| `RECEIVE_BOOT_COMPLETED` | WorkManager: geplante Aufträge nach einem Neustart |
| `POST_NOTIFICATIONS` | Meldung der Kochtimer (abgefragt, ablehnbar) |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Kochtimer laufen im Hintergrund weiter |
| `WAKE_LOCK`, `VIBRATE` | Kochtimer: Gerät bis zum Ende wach halten, vibrieren |
| `de.foody.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | AndroidX intern, nur für die App selbst |

Details und Restrisiken: [`docs/security.md`](docs/security.md).
