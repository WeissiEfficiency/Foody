# Architektur

**Module und Ordner:** Handy-App unter `android/`:
- `:app` (App-Hülle) mit `:feature:*` und `:core:*` (`:core:data`, `:core:sync`, `:core:scan`, `:core:designsystem`,
  nur für Tests `:core:testing`), dazu `:baselineprofile` (Generator des Baseline-Profils und
  `ReleaseStartTest`, der Kurztest der R8-Variante in der CI),
- `:katalog`, eine kleine App zum Ansehen des Designsystems.

Gemeinsamer Code liegt unter `shared/` (`:domain`, `:api-protocol`). Der Server liegt unter `server/`: `:server-sync`
(API, Konten, Datenbank, Sync, Fotos, KI-Gerüst) und `:server` (nur `main`). Abhängigkeiten laufen nur in eine
Richtung: `:app` → `:feature:*` → `:core:*` → `:domain`/`:api-protocol` (Features kennen sich nicht),
`:server` → `:server-sync` → `:api-protocol`. Gradle-Namen sind unabhängig von den Ordnern (`projectDir` in
`settings.gradle.kts`). Spec: `docs/superpowers/archiv/specs/2026-10-11-projektstruktur-design.md` (seit 2026-11-01 nur im Git-Verlauf).

Die heutige App ist die **V3** (Plan und Specs im Git-Verlauf, Tag `v3-final`; Offenes in `ToDoS/aufraeumliste.md`). Ihre Vorgängerin, die v1 samt Protokoll 2
(`:sync-protocol`), ist seit dem Umstieg am 2026-10-28 aus `main` entfernt; ihr letzter Stand samt Server ist der Tag `v1-final`;
einen Rückweg gibt es seit dem 2026-10-31 nicht mehr. Wo unten „wie v1“ steht, verhält sich die V3 bewusst wie ihre Vorgängerin.

- **Oberfläche** (`:feature:*`, `:app`): Compose-Bildschirme mit `@HiltViewModel`; jeder Bildschirm zeichnet einen
  Zustand aus `StateFlow`, Aktionen sind Methodenaufrufe am ViewModel. Eingaben, die ein Prozessende überstehen
  müssen, liegen im `SavedStateHandle`. Bildschirmzustände laufen mit `SolangeAppOffen` (`:core:designsystem`): solange
  die App offen ist (`AppOffen`, gesetzt von `FoodyApp`) oder jemand zusieht, und noch 5 s danach. Werte bleiben
  gespeichert, ein Bildschirm im Verlauf zeigt sie beim Zurückkehren sofort; im Hintergrund ruht alles, beim Öffnen
  wird neu gerechnet. Einzige Ausnahme ist der Kochmodus (`Eagerly`, er hält den Bildschirm an). Im Test gilt die App
  als geschlossen; Tests sehen mit `ViewModelHalter.zusehen` zu.
  Speichern-Aktionen (Editor, Eintragen, Kochen „Fertig“) sperren gegen Doppeltipp und schreiben in
  `withContext(NonCancellable)`: Drehen mittendrin bricht nichts ab, nur ein Fehler gibt den Knopf wieder frei.
  Nährwerte und kcal rechnen die Repositories mit `flowOn(rechnen)` (Hilt-Qualifier `@Rechnen`: `Dispatchers.Default`, Tests mit festem
  Ablauf `EmptyCoroutineContext`).
- **Domain** (`:domain`): reine Kotlin-Logik, vollständig per JVM-Test abgedeckt.
  - Rechnen: `RecipeScaler`, `UnitConverter`, `NutritionCalculator`
  - Einkauf: `GenerateShoppingListUseCase`, `ShoppingDiff`, `EinkaufsBedarf`, `RezeptAufListe`
  - Import: `MarkdownRecipeImporter`, `GermanAmounts` (Einheitenwörter, deutsche Zahlen)
  - Zutatennamen: `IngredientCatalog` (Synonyme, „nie einkaufen“, Abteilungs-Schätzung)
  - Kochmodus: `StepIngredientMatcher` (Zutaten + Teilmengen im Schritt), `StepTimerParser` (Zeitangaben)
  - Startseite: `DailyPicks` (Rezepte des Tages)
  - Mahlzeit aus Foto: `ModellJson` (nachsichtiger JSON-Leser), `FotoErkennung` (Antwort des Modells → freier
    Eintrag mit Name, kcal, Makros, Regel 29), `FotoAnweisung`; ADR 0017, Plan `ToDoS/foto-erkennung-plan.md`
- **Daten** (`:core:data`): Room als einzige Quelle, Repositories bilden Zeilen auf `:domain`-Modelle ab. Schreibvorgänge
  über mehrere Tabellen laufen in Transaktionen.

## Server

Spec: `docs/superpowers/archiv/v3/specs/2026-10-17-v3-phase2-server-schlank-design.md` (Git-Verlauf). Ktor + SQLite, Routen unter
**`/api/v3`**, Header `X-Foody-Protocol` (`Protocol.VERSION = MIN_VERSION = 3` in `:api-protocol`, Paket
`de.foody.api.protocol`). Header < 3 → `409 protocol_too_old`, Header > 3 → `409 server_too_old`; unter `/api/v1` antwortet nichts mehr.

- **Konto statt Haushalt:** Konto = Zeile in `user`, Konto-ID = `user.id`; das Konto trägt `last_rev` und
  `compacted_before_rev`. `sync_record` ist nach `(konto_id, type, id)` geschlüsselt, `device` hat keinen Haushalt,
  `DevicePrincipal` ist `(deviceId, kontoId)`. Konten legt nur `foody-admin konto-anlegen` an (bzw. beim ersten Start
  `FOODY_ADMIN_USER`); keine Registrierung, keine Admin-Rechte in der API, keine Haushalte, Einladungen oder Geräteliste.
- **Routen:** `POST /auth/login` (`{token, kontoId}`), `POST /auth/abmelden` (widerruft das eigene Token),
  `POST /auth/password`, `POST /sync/push`, `GET /sync/pull`, `POST /photos/missing`, `PUT`/`GET /photos/{sha256}`.
  Push/Pull, Konfliktregeln, Validator, Anmelde-Drosselung, Body-Grenzen und Kompaktierung wie
  bisher; den Typ `pantry_item` kennt Protokoll 3 nicht mehr.
- **Migrationen:** `Migrations.apply` beim Start, jede in einer Transaktion, Stand in `PRAGMA user_version`. Steht eine
  Migration aus, schreibt `Database` vorher `vor-migration-<ziel>-<JJJJ-MM-TT-HHMM>.db` per `VACUUM INTO` neben die
  Datei; liegt für dieses Ziel schon eine Sicherung (gescheiterter Versuch), keine weitere. Eine neue Datenbank
  bekommt in einem Schritt das Grundschema in Version 2 (`Migrations.GRUNDVERSION`, Konten); die Umwandlung der
  Version 1 (Haushalte) ist mit dem Rückweg entfallen, eine solche Datenbank bricht den Start ab. Migration 2 → 3
  ergänzt `user.verloren_nach`/`verloren_vor` (siehe Wiederherstellung), 3 → 4 löscht `haushalt_umzug` (bricht ab,
  solange dort Einträge stehen). Scheitert etwas, startet der Server nicht (`MigrationAbgebrochen`, Grund im Log).
- **Pull-Cursor:** Die letzte Seite endet auf `last_rev` des Kontos, nicht auf der letzten gelieferten Revision – sonst
  läge der Cursor nach einer Kompaktierung der neuesten Löschungen vor `compacted_before_rev`, und jeder Lauf begänne
  mit `410` und einem vollen Abgleich (N1).
- **Wiederherstellung:** Nach dem Einspielen einer Sicherung `foody-admin wiederhergestellt`: je Konto springen
  `last_rev` und `compacted_before_rev` um `SyncService.SPRUNG_NACH_WIEDERHERSTELLUNG` (10⁹), und `(verloren_nach,
  verloren_vor)` hält den Bereich, den der Server nicht mehr hat (bei einer zweiten Wiederherstellung wächst er). Jeder
  alte Cursor bekommt `410`; jede Pull-Antwort trägt den Bereich als `verloren` (`VerloreneRevisionen`).
- **Admin-Befehle** (`foody-admin`, ohne Netty direkt auf der Datei): `konto-anlegen`, `konto-loeschen` (nur ohne
  Datensätze und Fotos), `reset-password`, `geraete`, `abmelden-ungenutzt <tage>`, `backup` (prüft die Kopie mit
  `integrity_check`, eine kaputte wird gelöscht), `pruefen <datei>`, `wiederhergestellt` (migriert als einziger Befehl selbst,
  damit er vor dem ersten Sync wirkt), `compact`.
- **Fotos:** `<FOODY_PHOTO_DIR>/<Konto-ID>/<sha256>.jpg`.
- **KI-Gerüst:** entfernt (ADR 0019); `GET /ki/status` gibt es nicht mehr, KI läuft nur noch auf dem Handy (Fotoerkennung).
- Die Web-Oberfläche (`:server-web`) ist entfallen (ADR 0011); ihre Specs vom 2026-10-11 beschreiben den alten Stand.

## Daten und Sync (`:core:data`, `:core:sync`)

Spec: `docs/superpowers/archiv/v3/specs/2026-10-18-v3-phase3-app-daten-sync-design.md` (Git-Verlauf). Neu geschrieben, die v1 war Vorlage für das Verhalten. `:app` liefert
`SyncKonfiguration` (`AppModul`, Debug-Build → `lokalesHttpErlaubt`), ruft in `FoodyApp` `SyncAusloeser.beimStart()` auf und stellt die
`HiltWorkerFactory` bereit.

- **Module:** `:core:data` (`android/core/data`, Paket `de.foody.core.data`) – Room, Sync-Speicher, Fotos, Sicherung,
  Portionen-Nachtrag (`DatenModul`); `:core:sync` (`android/core/sync`, Paket `de.foody.core.sync`) – Server-Zugang,
  Sync-Lauf, Verbinden/Trennen, Auslöser, Token (`SyncModul`). `:core:sync` → `:core:data`, `:api-protocol`;
  `:core:data` → `:domain`, `:api-protocol` (per `api`, weil Entities und `FoodyDatenbank` diese Typen zeigen).
  Dazu `:core:scan` (`android/core/scan`, Paket `de.foody.core.scan`) – Packung scannen (`ScanModul`,
  ADR 0013). `:core:scan` → `:core:data`, `:domain` (per `api`), `:core:designsystem`; `:feature:heute`,
  `:feature:zutaten`, `:feature:einstellungen` und `:app` → `:core:scan`.
  Nur für Tests: `:core:testing` (`android/core/testing`) mit `ViewModelHalter`; das Feature-Plugin bindet es als
  `testImplementation` ein. Tests geben ihre ViewModels hinein und rufen in `@After` erst `schliessen()`, dann
  `db.close()` – sonst fragt ein noch laufender Flow die geschlossene In-Memory-Datenbank ab. Dazu
  `SavedStateHandle.nachProzessende()` (`Prozessende.kt`): ein neues Handle aus dem Bundle, das Android
  sichern würde (Werte samt `saveable`-Zuständen, einmal durch ein Parcel) – Tests für Entwürfe und den Scan-Knopf,
  die ein Prozessende überstehen müssen.
- **Datenbank `foody.db`, Version 11** (`FoodyDatenbank`, Schemata 1–9 aus der v1 unter `android/core/data/schemas`).
  Version 10:
  Schema 9 ohne `pantry_item`, `sync_state.kontoId` (nullable) statt `householdId`; ein Schema-Vergleichstest erzwingt,
  dass sonst alles gleich ist. `baueDatenbank` registriert `MIGRATION_9_10`, `MIGRATION_10_11` und den Callback für neue Datenbanken,
  **nie** einen destruktiven Fallback. Die Migration (eine Transaktion) entfernt Vorrat samt Triggern und
  `pantry_item`-Zeilen in Outbox/Revisionen/Problemen, baut `sync_state` mit `kontoId = NULL` neu (Cursor, `active`,
  `serverUrl`, `lastSyncAt` bleiben; `lastError` der v1 wird abgebildet: `unauthorized` → `anmeldung_abgelaufen`,
  `protocol_too_old` → `app_zu_alt`, `protocol_server_too_old` → `server_zu_alt`, alles andere `NULL`) und ersetzt alle
  Trigger durch `SyncTrigger.anweisungen`. Ungesendete
  Outbox-Einträge (auch Löschungen) bleiben und gehen danach über Protokoll 3 hinaus.
  Version 11 (Zucker): `tagebuch_eintrag.zucker` (Text, `NULL` = unbekannt) und `zuckerVollstaendig` (Standard 0);
  `MIGRATION_10_11` fügt nur die Spalten an, merkt nichts für den Sync vor. Sicherung und `TagebuchPayload` tragen
  beide Felder optional; ältere Sicherungen und Payloads ohne sie ergeben „unbekannt“, nicht 0 g.
  `ZuckerNachtragen` (`:core:data`, aus `FoodyApp` nach `BlsDichteNachtragen`) rechnet einmal je Gerät den Zucker
  alter Rezept- und Zutateinträge aus dem heutigen Rezept bzw. der heutigen Zutat nach. Es setzt nur `zucker`,
  `zuckerVollstaendig` und `updatedAt` (nie kleiner als vorher), dann den Merker `zuckerNachgetragen` in den Prefs.
  Was später ohne Zucker kommt (Sync von einer alten App, alte Sicherung), bleibt unbekannt.
- **Sync-Trigger:** wie v1 für `ingredient`, `recipe`, `meal_slot`, `shopping_list`, `shopping_item`,
  `tagebuch_eintrag` und die Kindtabellen (`recipe_ingredient`, `instruction_step` → Rezept; `shopping_item_source` →
  Einkaufsartikel); nur bei `active = 1` und `applyingRemote = 0`. `@Upsert` statt `REPLACE`.
- **Sync-Lauf** (`SyncLauf`, ein Lauf zur Zeit unter `SyncSpeicher.laufSperre`, die auch Trennen und „Ersetzen“
  nehmen): Outbox in Paketen (≤ 500 Datensätze, ≤ 5 MB, höchstens 20 Pakete je Lauf, `413` → Paket halbieren, einzelner
  zu großer Datensatz → Problem `too_large`), fehlende eigene Fotos vorher hochladen; Ergebnisse verbuchen (angenommen,
  zusammengeführt – auch in eine andere ID –, abgelehnt → `sync_problem`, fehlende Verweisziele nachreichen); alle
  Pull-Seiten holen und erst dann anwenden (`applyingRemote = 1`, je Datensatz eine Transaktion, Cursor zuletzt; lokale
  Änderungen mit offenem Outbox-Eintrag gewinnen); `410` (Cursor vor der Kompaktierungsgrenze oder hinter dem
  Server-Stand, etwa nach dem Einspielen einer Sicherung) → Voll-Abgleich, der Unsendetes, Abgelehntes, Verwiesenes,
  noch Gebrauchtes und nie vom Server Bestätigtes (keine Revision, etwa unveränderte Startzutaten) behält. Nennt der Server verlorene Revisionen, sendet der Voll-Abgleich alles erneut, dessen bekannte
  Revision darin liegt und neuer ist als der Server-Stand – lebend oder als Löschung –, statt es zu löschen oder zu
  überschreiben (D4). Beim Anwenden gescheiterte Datensätze (`missing_reference`, `invalid_payload`, `apply_failed`)
  holt der Lauf nach einem Tag erneut: alles ab 0, ohne Cursor zu bewegen oder zu löschen (`erneutHolenFaellig`,
  `erneutAnwenden`). Ist der Gerätespeicher voll, bricht er mit `speicher_voll` ab, statt Datensätze aufzugeben
  (SQLite rollt dann selbst zurück, Rooms Zurückrollen verdeckt die `SQLiteFullException`; `einzeln` bemerkt sie in der
  Transaktion). Zuletzt gewünschte Fotos laden. Header `X-Foody-Protocol: 3`, Routen unter `/api/v3`
  (`KtorServerZugang` über OkHttp, Antworten begrenzt gelesen, keine Weiterleitungen).
- **Auslöser** (`SyncAusloeser`, `SyncAuftrag`): einmaliger WorkManager-Auftrag mit Netz-Bedingung; sofort bei
  Vordergrund und „Jetzt synchronisieren“, nach Outbox-Änderungen entprellt um 5 s. Kein periodischer Auftrag. Ein laufender Auftrag wird nie ersetzt, sondern plant
  einen Nachlauf. Nur vorübergehende Fehler werden mit Backoff wiederholt. Alles nur bei offener App: Beim Schließen
  (`appImHintergrund()`) geht eine noch wartende Änderung einmal sofort hinaus (ohne Netz-Bedingung, ohne
  Wiederholung), danach plant nichts mehr bis zum nächsten Öffnen.
- **Fehlerkennungen** in `sync_state.lastError` (nur diese festen Werte, nie Token oder Bodies): `offline`,
  `anmeldung_abgelaufen` (`401`, kein lesbares Token – das Token wird dabei nicht gelöscht), `app_zu_alt`
  (`409 protocol_too_old`), `server_zu_alt` (`409 server_too_old` oder `404`, z. B. Server ohne `/api/v3`), `cursor_haengt`, `speicher_voll`,
  `server_fehler` (5xx, unlesbare Antworten, lokale Fehler; Unerwartetes wird wie ein vorübergehender Fehler
  wiederholt und nur mit Klasse und Stelle geloggt, nie mit der Meldung). Anmelden und Aktivieren melden der Oberfläche zusätzlich
  `ungueltige_adresse`, `falsche_zugangsdaten`, `zu_viele_versuche` bzw. `token_nicht_gespeichert` (nicht in `lastError`;
  Sync-Zustand und Daten bleiben dann unverändert, das alte Token aber nicht sicher: Der `TokenSpeicher` verwirft beim
  Fehlschlag den Keystore-Schlüssel, `SyncKonto` legt das alte Token bestmöglich neu ab, sonst folgt „Anmeldung
  abgelaufen“).
- **Verbinden/Trennen** (`SyncKonto`): Adresse prüfen (`https`; Debug zusätzlich `http` für `10.0.2.2`/`localhost`),
  anmelden (Adresse, Konto-ID und Token nur im Speicher), erst `aktivieren` speichert das Token und schaltet den Sync
  ein (Cursor 0) – beides unter der `laufSperre`, sodass kein Lauf das neue Token mit der alten Adresse sieht; ein
  abgebrochener Dialog lässt das gespeicherte Token unverändert. Eine Wiederanmeldung bei aktivem Sync an derselben Adresse (beide
  Seiten über `ServerAdresse.pruefen` vereinheitlicht) und mit derselben oder – wie nach der Migration – noch keiner
  Konto-ID übernimmt nur das neue Token und trägt die Konto-ID ein; Outbox und Daten bleiben, der Cursor auch – außer
  ohne Konto-ID (nach dem Update): dann holt der nächste Lauf einmal alles neu (Cursor 0), falls doch ein anderes Konto
  gewählt wurde. Die Wahl
  „Zusammenführen“/„Ersetzen“ wirkt nicht (sonst verwürfe „Ersetzen“ direkt nach dem Update die ungesendete
  v1-Outbox). Die Entscheidung fällt unter der `laufSperre`. „Zusammenführen“ merkt alle lokalen
  Datensätze vor, außer unveränderten Startzutaten (feste IDs, Zeitpunkt der Installation). Der Server nimmt einen
  Datensatz ohne `baseRev`, den er schon hat, nur an, wenn er jünger ist (`updatedAt`); sonst antwortet er „zusammengeführt“
  mit seinem Stand. So überschreibt ein frisch installiertes Gerät keine im Katalog korrigierten Zutaten. „Ersetzen“ verwirft Rezepte, Plan, Einkaufslisten, Tagebuch, eigene Fotos und Sync-Vermerke, **behält
  aber die Zutaten**: Sie sind großteils Startzutaten, der Server führt gleichnamige Zutaten zusammen, und ein fehlendes
  Verweisziel reicht der Sync bei Bedarf nach. Folge: Eine nur lokal angelegte, nie gesendete Zutat bleibt lokal, bis
  sie geändert oder von einem gesendeten Datensatz gebraucht wird (der Verbinden-Dialog sagt dazu „Zutaten bleiben.“). Trennen meldet zuerst mit dem gespeicherten Token beim Server ab (falls erreichbar, höchstens 8 s), löscht
  das Token, bricht die Aufträge ab und wartet erst dann auf die `laufSperre`, um die Sync-Tabellen zu leeren; lokale
  Daten bleiben.
- **Token-Ablage** (`TokenSpeicher`) wie v1: SharedPreferences `foody_sync`, Eintrag `token`, AES/GCM-Schlüssel im
  Android-Keystore unter `foody_sync_token`. Nicht entschlüsselbar (z. B. Schlüssel nach Gerätewiederherstellung weg) →
  Token verworfen, Zustand „Anmeldung abgelaufen“; vorübergehende Keystore-Störung → Token bleibt.
- **Fotos** (`FotoAblage`, `FotoIndex`): `filesDir/recipe_images`, `file:`-Links wie in der v1; höchstens 1.600 px an
  der längeren Seite und 600 KB, JPEG 85, Bestand einmal je Verkleinerungs-Version (`fotosVerkleinert`). Übertragen
  werden nur eigene Dateien; Galerie-Links (`content:`) gehen nie hinaus und bleiben stehen. Nicht übertragbare Fotos
  (> 10 MB oder kein JPEG nach Verkleinern) → Rezept ohne Foto mit Problem `photo_unsyncable`. Verliert ein Rezept beim
  Anwenden ein eigenes Foto (gelöscht, ersetzt, entfernt), löscht der Sync die Datei nach dem Commit, wenn kein Rezept
  sie mehr nutzt.
- **Sicherung** (`Sicherung`): ZIP mit `backup.json` (Format 3, ohne Vorrat) und `photos/`; liest nur Format 3, Sicherungen
  der v1 (mit Vorrat, auch reines JSON) lehnt der Import mit eigener Meldung ab (C8). Import ersetzt alles, ist atomar und bei aktivem Sync gesperrt; Zip-Slip und
  Größengrenzen wie v1.
- **Portionen-Nachtrag** (`PortionenNachtrag`): ordnet Markdown-Dateien über `sourceUrl` den Rezepten zu und wendet
  `RezeptImport.portionenNachtragen` an, bei unverändert „1 Portion“ aus der Datei `RezeptImport.einePortionNachtragen`
  (Stückzahl im Text, Backware, über 1.500 kcal; gerechnet mit den Zeilen des Rezepts und dem Katalog) – nur
  `defaultServings` und Notiz, die Mengen nie; Ergebnis aktualisiert/übersprungen/ohne
  Rezept. Aufruf über „Portionen nachtragen“ im Import-Blatt der Rezepte (Ordner wählen, `RezeptImporter.portionenNachtragen`).
- **Tests:** Robolectric-Unit-Tests für DAOs, Trigger, Abbildung, Sync-Speicher, Fotos, Sicherung; der Sync-Client
  läuft im Test gegen den echten `:server-sync` (`TestServer` in `TestSyncServer.kt`). Auf dem Emulator (`ciDevice`): Migrationstest 9 → 10
  und zwei Echtdaten-Tests, die nur mit Instrumentation-Argumenten prüfen (sonst bestanden ohne Prüfung):
  `EchteDatenMigrationTest` (`:core:data`, Argumente `echteDb`, `echteDbZahlen`) und `EchteDatenSyncTest`
  (`:core:sync`, Argumente `echteDb`, `testServer`, `testBenutzer`, `testPasswort`, optional `echteFotos`). Der Sync-Test
  migriert die echte Datenbank, behält ihren Sync-Zustand und Cursor, meldet sich aber **neu** am Test-Server an: Das
  Token des Handys liegt im Hardware-Keystore und ist nicht kopierbar. Die Token-Kontinuität belegt nur der Formattest
  `TokenSpeicherTest.gleicheAblageWieVEins` (gleiche Ablage wie die v1), die Cursor-Kontinuität
  `SyncLaufTest.alterTokenUndCursorReichen`; „ohne neue Anmeldung“ belegte
  der Probelauf zum Umstieg (v1 → V3 per Update auf dem Emulator). Echte Datenbanken (`*.foody-echt.db*`) kommen nie ins Repo.

## Designsystem (`:core:designsystem`, `:katalog`)

ADR 0012, Spec `docs/superpowers/archiv/v3/specs/2026-10-19-v3-phase4-designsystem-design.md` (Git-Verlauf); Farbwelten und Milchglas
seit ADR 0015 (Spec `docs/superpowers/specs/2026-10-31-farbwelten-milchglas-design.md` (Git-Verlauf), Entwürfe `docs/design/milchglas/`);
wählbare Stile seit ADR 0020 (Plan und Ergebnisse im Git-Verlauf); seit 2026-12-14 ruhen sie, nur Milchglas steht zur Wahl
(ADR 0024: `FoodyStil.Waehlbar`, `ruhendeStileAus` beim Start; der Code der Stile bleibt). Seit ADR 0025 liegen die Szenen der
Stile in `src/stile/` der Features und von `:app` und werden nur mit `-Pfoody.stile` gebaut; die Bausteine je Stil hier im
Designsystem bleiben im normalen Build. Einzige Quelle für das Aussehen der App.

- **`:core:designsystem`** (`de.foody.core.designsystem`, ohne Abhängigkeit zu `:core:data`/`:core:sync`; nutzt
  `:domain` nur für Anzeigetexte wie `Mahlzeit.anzeigename()`/`kurzname()` und `slotName()` in `komponenten/Mahlzeitnamen.kt`):
  - `token/`: `Farbwelt` (acht wählbare Paletten, Standard Mango; je Modus `FarbweltWerte` = `FoodyFarben`, `Verlauf`,
    Glastönung, Platzhalter – seit ADR 0015), `GlasStufe` + `glasWerte(stufe, dunkel, farbwelt)` (Milchglas: LEICHT/DICHT
    mit Unschärfe 40 dp und Korn, BILD fast deckend ohne Unschärfe; Tönung, Lichtkante), `FoodyTypografie` (Fraunces bis
    `titleLarge`, sonst Figtree; Deutsch mit Silbentrennung; `fraunces.ttf` enthält nur noch die Achse `wght` 600–700,
    die übrigen Achsen fest auf ihren Standardwerten), `FoodyFormen` (14/23/32 dp), `FoodyAbstaende`
    (4-dp-Raster `s1`–`s6`, für alle Abstände in `padding`, `spacedBy` und `Spacer`; andere Werte stehen bewusst als
    `.dp`), `FoodyBreiten` (`zweispaltig` 840 dp, `inhalt` 720 dp, `zweiBereiche` 1100 dp), `Kontrast.kt` (`kontrast`,
    `mischen`, `kontrastPaare(dunkel, farbwelt)`, `herzFarbe`).
  - `FoodyTheme(dunkel, farbwelt) { … }` füllt Material 3 und stellt `FoodyTheme.farben/dunkel/farbwelt/werte/unschaerfe`
    bereit; keine Dynamic Color. Die gewählte Farbwelt speichert `DarstellungSpeicher` (`:core:data`) als Namen unter
    `farbwelt`; die `MainActivity` gibt sie wie die Darstellung an das Theme.
    `animationenErlaubt()` liest die Animator-Dauer des Systems – ist sie 0, entfallen Unschärfe und Drehungen.
  - `glas/`: `FoodyHintergrund` (Grund + zwei Radialverläufe, Quelle der Unschärfe) und `GlasFlaeche(stufe)` (Haze
    `hazeBlur` mit Tönung; ohne Hintergrund, ohne Unschärfe, bei Stufe BILD oder `unschaerfeErlaubt = false` – Kacheln –
    nur die Tönung). `GlasBlatt` ist das Bottom Sheet aller Features (seit #188): Es liegt in einem eigenen Fenster ohne
    Unschärfe-Quelle und zeichnet Grund, Verlauf und DICHT-Tönung im Inhalt selbst; eigener Griff mit Schließen,
    Ausklappen und Verkleinern für TalkBack.
  - `komponenten/`: `RezeptkarteGross`/`RezeptkarteRaster`, `Kachel`, `Naehrwertbalken`, `SyncStatus` (`SyncAnzeige`),
    `LeererZustandZeile`/`LeererZustandFlaeche`, `FoodyKnopf`, `FoodyChip`, `Abschnittskopf`, `Augenbraue`,
    `Kapitelmarke` (Kapitel als Reiter, Eintragen, Zahnrad; ADR 0023), `seitenUebergang`, `FoodyTextfeld`, `FoodyFrage` (Rückfrage-Dialog, darauf
    `VerwerfenFrage`), `kcalText`/`ganzzahlDeutsch` (überall „1.234 kcal“), `Zucker.kt` (`Zuckerstand` mit Text
    und TalkBack-Satz, `ZuckerInfo` – antippbar, erklärt den Richtwert –, `ZuckerBalken` gestreift, `Zuckerzeile`). Bausteine aus dem Entwurf (seit #180):
    `Seitenkopf` (Überzeile, Titel in Fraunces, optional runder Zurück-Knopf, rechts runde Aktionen), `RunderKnopf`
    (48-dp-Fläche, sichtbar Glas- oder Primärkreis), `FoodyFab` (Pille mit Symbol und Text), `Suchfeld` (Glas-Pille
    mit Leeren-Knopf; Tests finden das Feld über den Platzhalter als Beschreibung), `Tagesleiste` (`LeistenTag`, Rolle
    Tab). `Suchfeld` und `StilFeld` nehmen weiter Wert und Rückruf, der Text bleibt also beim Aufrufer
    (ViewModel, `SavedStateHandle`). Intern verbindet `FeldBruecke` beides mit dem `TextFieldState` von
    `BasicTextField` (seit Compose 1.13, S14): Eingaben gehen sofort an den Rückruf, ein verspätet zurückkommender Wert
    setzt das Feld nicht zurück, ein neuer Wert von außen ersetzt den Text (`FeldBrueckeTest`). Druckeffekte sitzen nur auf der sichtbaren Form (Chip, Kreis), nicht auf der
    ganzen 48-dp-Fläche. Einheitlicher Rahmen über alle Stile (seit 2026-11-21, Spec
    `docs/superpowers/specs/2026-11-20-einheitlicher-rahmen-design.md` (Git-Verlauf)): `EinstellungenKnopf` (Zahnrad auf
    `RunderKnopf`, in allen Stilen und Varianten oben rechts im Kopf von Heute, gleich groß; der Stil bestimmt nur die
    Farben) und `FoodyMenue`/`FoodyMenuePunkt` (alle Menüs der App statt `DropdownMenu`: Fläche `stil.werte.glas`
    deckend, Form `formen.mittel`, Rand `stil.kante` in `lichtkante`, Text `bodyLarge` in der Schrift des Stils;
    `gewaehlt` zeigt einen Haken und meldet „ausgewählt“). Zustandslos, nur einfache Werte und Slots;
    Berührflächen ≥ 48 dp; ab Schriftskalierung 1,5 mehr Zeilen und Knöpfe unter dem Text statt Abschneiden.
  - Gemeinsame Texte ohne Oberfläche liegen in `:core:data` (`wochentagKurz`, `datumKurz`, `zahlText`, `zahlAus`).
  - `stil/` (ADR 0020): `FoodyStil` (Milchglas und die Stile Sage, Anime, Edo, Bayrisch, Grauen, Kreuzer, je vier
    Akzente), `StilVariante` (Immersiv, Ruhig) und `StilWerte` (Farben als `FoodyFarben`, `FoodyFormen`, Typografie,
    `Flaechenart.DECKEND`, Hintergrundmuster nur in Immersiv; Farben der Entwürfe rückt `angleichen` auf AA).
    Den Akzent der Szenen (`edoShu()`, `bayrischBlau()`, `kreuzerAmber()`) liefert `StilWerte.akzentFarbe`: wie im
    Entwurf, solange er als Text auf Grund und Karten 4,5:1 hält, sonst angeglichen (`KontrastTest`, Review 2026-11-15).
    Im Widget „Heute“ gleicht `lesbarAuf` die Marke gegen die Fläche des Widgets an.
    Schriften je Stil in `token/FoodyTypo.kt` (`DelaGothicFamilie`, `KaiseiDecolFamilie`, `UnifrakturFamilie` …),
    beschnitten mit `werkzeuge/schriften_beschneiden.py`, Lizenzen in `core/designsystem/lizenzen/`.
    Schriftgrößen der Stile kommen aus benannten Stufen statt freier Zahlen (Review N2): Sage als Enums `SageTitel` und
    `SageText`, die `Sage.titel`/`Sage.text` allein annehmen; die übrigen Stile als Konstanten in `AnimeTitel`, `AnimeText`,
    `EdoTitel`, `EdoText`, `BayrischTitel`, `BayrischText`, `GrauenTitel`, `GrauenText`, `GrauenMaschine`, `KreuzerTitel` und
    `KreuzerMono` (dort laufen Größen auch durch gemeinsame Tabellen und `titelGroesse`, deshalb `Float`). Neue Texte nehmen
    eine Stufe; die Stufen weichen von den Entwurfsgrößen um höchstens 1 sp ab.
    `FoodyTheme(stil, variante, akzent)` stellt `FoodyTheme.stil` bereit; `FoodyTheme.stil.immersiv(stil)` fragt die Szene ab,
    `zeilenImStil()` die Zeilen der Stile R bis V. Texte nur in Immersiv über `stilText(standard, sage, anime, edo,
    bayrisch, grauen, kreuzer)` (`StilTexte`); TalkBack bekommt die normalen Begriffe. Gemeinsame Bausteine:
    `StilBausteine` (`StilAktion`, `stilTitel`), `StilFelder` (`StilFeld`, `StilAbschnitt`, `StilKarte`) und je Stil
    `stil/<stil>/…Bausteine.kt` (Seitenkopf, Knöpfe, Zeichnungen). Das Kosmische Grauen hat statt Immersiv und Ruhig
    zwei inszenierte Gesichter (ADR 0022): `inszeniertFuer` ist für Grauen in beiden Varianten `true`, Ruhig zeigt
    „Ominös“ (grüne Nacht, Glut), Immersiv das „Necronomicon“ (`StilWerte.grauenBuch`): Pergament
    (`Hintergrundmuster.PERGAMENT`, `grauen_pergament.webp` aus `werkzeuge/pergament_erzeugen.py`), Tinte, Zier in
    Blut, Seitentitel in Fraktur (`stilTitel`, `grauenFrakturTitel`), Auge und Monde als
    Federzeichnung (`augeFeder`, `mondFeder`), helles Regalbrett (`brettMalen`). Eine Akzentwahl gibt es beim Grauen
    nicht. Knöpfe ohne Kasten in beiden Gesichtern: `GrauenKnopf` (Zeichen aus `GrauenZeichen`, Siegel, Schwung),
    `GrauenWahlwort` statt Chips, Trenner mit Auge und Wasserzeichen (`GrauenSchmuck`). Runde Knöpfe (`RunderKnopf`) werden zu
    Tinte-Zeichen ohne Kreis (`GrauenRunderKnopf`), Umblättern beim Kochen ist ein Paar aus Wort und Pfeil
    (`GrauenBlaetterKnopf`), das Siegel bleibt einzelnen Ritualen; statt Fotoplatzhalter eine Bildtafel (`GrauenBildtafel`). Grauen zeigt Rezept und
    Kochmodus als Buch: `GrauenSeite` (Blatt mit Bundschatten, Seitenkanten, Kapitel oben, römische Seitenzahl unten; im
    Necronomicon hell mit Randnotiz in Blut) im
    `HorizontalPager`, `Modifier.umblaettern` (`Umblaettern.kt`, AGSL `BLATT_ROLLEN`) lässt das gehende Blatt liegen und
    rollt es vom rechten Rand her ein, mit Rückseite und Schatten auf der Seite darunter (ADR 0023, Schritt 2); die Reiter
    oben folgen der Seite (`grauenBuchBlaettern`). Auch das Logbuch blättert so: `LogbuchBlaetter` legt jeden Tag
    auf ein Blatt (Seite = Tage seit 2000, Seitenzahl = Tag im Jahr), Wischen meldet den neuen Tag, Pfeile und
    Datumswahl blättern das Buch mit. Die Woche ist ein Almanach: `TagBlaetter` (`WocheGrauen.kt`) legt die sieben
    Tage auf Blätter, Wischen wählt den Tag, die Monde blättern mit; auf dem Tablet eine Doppelseite. Buchschmuck: Lesebändchen
    im rechten Rand, Eselsohr (`eselsohr`), `GrauenInitiale` am ersten Schritt, `GrauenRandnotiz` für die Rezeptnotiz. Vom Auge auf „Heute“ ins Tagebuch führt ein Blick
    (`AugenBlick.kt`): Das Auge reißt auf, stürzt um die Pupille heran und versinkt in ihrem Dunkel (`blickStand`,
    900 ms, gezeichnet auf einer Ebene über der Seite); erst dann navigiert es, und im NavHost taucht das Tagebuch mit
    Einblenden und Wachsen auf. Ebenso kommt in der Bibliothek ein Band aus dem Regal
    (`RegalUebergang.kt`, `regalStand`, 1000 ms): herausziehen, heranholen, Deckel aufschlagen, dann das Rezept. Ohne Animationen öffnet es sofort; zurück auf „Heute“ ruht das Auge wieder. Die Szenen liegen in den Features unter `stil/`
    und bekommen denselben Zustand und dieselben Aktionen wie der normale Screen. Die Wahl speichert
    `DarstellungSpeicher` als `StilWahl` (`stil`, `stilVariante`, `stilAkzent`); fehlt sie, gilt Milchglas.
    Den Modus Hell/Dunkel und die Farbwelten gibt es nur bei Milchglas, die Systemleisten folgen dem Grund des Stils.
    `StilWerte.deckend` füllt die Glasflächen deckend (nur Anime: Weiß, sonst `null` = Glas);
    `GlasFlaeche(…, deckend = farbe)` zeichnet dann ohne Unschärfe, mit Rand und Schatten.
    `StilWerte.warnung` ist die Warnfarbe je Stil (Zucker über dem Richtwert; Necronomicon Blut, Kreuzer Rotorange),
    als Text auf Grund, Glas und Karten auf 4,5:1 angeglichen (`warnUntergruende`, `KontrastTest.warnungAlsText`).
- **Kontrast:** WCAG 2.2 AA (Text 4,5:1, Grafik 3:1) gilt ohne Unschärfe gegen die ungünstigste Stelle des Verlaufs;
  `KontrastTest` rechnet jedes Paar aus `kontrastPaare` nach, für jede Farbwelt hell und dunkel und für jeden Stil
  mit Variante und Akzent.
- **`:katalog`** (`de.foody.katalog`, nie ausgeliefert): alle Komponenten in allen Zuständen, Umschalter
  hell/dunkel/System, ohne Unschärfe; ab 840 dp zweispaltig.
- **Tests:** Robolectric-Komponententests mit nativer Grafik (echte Textmessung) und Prüfung auf
  abgeschnittene Texte (`TestHilfen.abgeschnitteneTexte`); Roborazzi-Screenshots aller Katalogseiten (hell/dunkel, Handy 411 dp,
  Tablet 1280 dp) in `android/katalog/src/test/screenshots/`, Vergleich in der CI
  (`:katalog:verifyRoborazziDebug`, Toleranz 0,1 %). Neu aufnehmen: `./gradlew :katalog:recordRoborazziDebug`.
  Alle Referenzbilder (Katalog und Features) nutzen `FoodyBildvergleich` aus `:core:testing`: halbe Auflösung, damit
  jedes Neuaufnehmen das Repo nur wenig wachsen lässt.

## Hülle, Heute, Tagebuch (`:app`, `:feature:heute`)

Spec `docs/superpowers/archiv/v3/specs/2026-10-24-v3-phase5-heute-design.md` (Git-Verlauf).

- **`:app`** (`de.foody.app`, `applicationId` `de.foody.app`; Debug `.debug` „Foody Debug“, Release „Foody“,
  `.vorschau` „Foody Vorschau“; Varianten und APK-Ablage: `docs/installation.md`):
  `FoodyApp` (Hilt, `HiltWorkerFactory`; beim Start `SyncAusloeser.beimStart()` und `StartdatenLader`, bei jedem Wechsel
  in den Vordergrund `AppOffen` und `appImVordergrund()`, beim Wechsel in den Hintergrund `appImHintergrund()`),
  `MainActivity` (`singleTask`; Deep Links aus `onNewIntent` gehen über `LinkEingang` an `deepLinkOeffnen`, siehe
  Navigation), `AppModul` (`SyncKonfiguration`, `KontoZugriff` → `KontoAnbindung` auf `SyncKonto`/`sync_state`/
  `SyncAusloeser`, Gerätename „Hersteller Modell“ wie v1).
- **Navigation** (`navigation/`): typisierte Routen (`Heute`, `Einstellungen`, `RezeptDetail(id)`,
  `Kochen(rezeptId, portionen?)`, `EinkaufListe(listeId)`, `TagebuchTag(datum)`, `Eintragen(datum, mahlzeit?, sofort?,
  auftrag)`, siehe „Eintragen (Teil B)“; `Woche` nur noch für den Link). **Seiten wischen statt Leiste** (ADR 0023):
  Die Wurzel `Heute` trägt `Hauptseiten`, einen `HorizontalPager` mit Heute · Rezepte · Woche · Einkauf; die Seite liegt
  im `SavedStateHandle` des Eintrags (`SEITE`, übersteht Drehen und Prozessende), `seiteZeigen` setzt sie von außen
  (`zumEinkauf`, Link `foody://woche`, Widgets). Oben die `Kapitelmarke` (`:core:designsystem`): die vier Kapitel als
  Reiter in den Wörtern des Stils, daneben „Eintragen“ (`eintragenOeffnen`, heute) und das Zahnrad – auf jeder Seite,
  auch auf dem Tablet; das Zahnrad steht nicht mehr im Kopf von Heute. Zurück auf einer anderen Seite blättert zu Heute.
  Ein Seitenwechsel dauert nach Kapitel-Tipp wie nach dem Loslassen beim Wischen 1,2 s (`SEITENWECHSEL_MS`, `tween` statt
  der Federung von Compose); alle Übergänge folgen dem Stand des Pagers und laufen damit gleich lang. Im Auslauf, wenn die Seite weniger als
  10 % vom Ziel liegt, ist Wischen aus (`rememberLiegtFast`): Ein scrollender Pager nähme jeden Tipp als „Anhalten“, der
  Knopf darunter bekäme nichts. Der Übergang zwischen den Seiten (`seitenUebergang`) ist vorerst für die meisten Stile der von Milchglas (gleiten,
  die gehende Seite verschwimmt leicht); im Necronomicon ist jede Seite ein Blatt mit Pergament und Bund
  (`grauenBund`), das sich beim Wischen einrollt (`umblaettern`); im Ominösen bleiben die Seiten liegen und wechseln
  hinter schwarzem Nebel mit grün glimmender Kante (`nebel`, AGSL); im Alten Geschmack hängen sie unterwegs kleiner
  als Wandteppiche an Stangen, deren unterer Rand nachschwingt (`wandteppich`, AGSL), vor einer langsamer
  mitwandernden Wand mit Kerzen und Funken (`wandteppichWand` am Pager); im Anime wechseln sie wie im Manga,
  zufällig je Wechsel mit schräger Panelkante oder in drei fortfliegenden Panels (`animeWechsel`, AGSL), darüber Steg,
  Speedlines und Lautwort (`animeBuehne`); im Edo bleiben sie liegen, und zufällig je Wechsel (`WechselWahl`) fegt
  ein Tuschestrich mit rotem Stempel darüber (`edoWechsel`, AGSL) oder ein Fächer klappt auf und zu (`edoBuehne`); liegt die neue
  Seite, zupft auf Wunsch eine Shamisen (`LocalSeitenklang`, `rememberShamisen`, Schalter unter Darstellung, Standard aus);
  im Bayrischen bleiben sie ebenso liegen (`seiteLiegt`), und zwei grüne Fensterläden mit Herz klappen darüber zu und
  wieder auf (`fensterlaeden` am Pager); im Sternenkreuzer stürzt die alte meist im Warpsprung in den Fluchtpunkt, ein
  Blitz, und die neue kommt heran, zufällig nach Gewicht (`WechselWahl`) auch hinter einem Schott oder unter einer
  Scanlinie (`kreuzerWechsel`, AGSL; `kreuzerBuehne` mit Sternstreifen, Blitz, Schott und Linie).
  Was unterwegs von selbst weiterlebt (Wabern,
  Flackern), läuft auf `wischUhr`, die bei „Animationen entfernen“ steht. Beim Grauen und im Alten Geschmack trägt das
  aktive Kapitel eine Markierung, die vom oberen Bildrand herabläuft, im Anime ein schräges Etikett, im Edo einen Pinselstrich, im Bayrischen ein Rautenband, im Sternenkreuzer HUD-Klammern mit Nummer. Details, Eintragen und Kochen liegen im **einen `FoodyNavHost`** darüber, ohne
  Marke; Drehen und Breitenwechsel lassen den Zustand der Bildschirme (`rememberSaveable`)
  bleibt. Deep Links `foody://rezept/{id}`, `foody://einkauf/{listeId}`, `foody://kochen/{rezeptId}?portionen={n}`,
  `foody://tagebuch/{datum}` (ungültiges Datum → heute), `foody://woche`. Bei laufender App navigiert `deepLinkOeffnen` mit
  `launchSingleTop` ins Gerüst – **nicht** `handleDeepLink`: das baut bei `FLAG_ACTIVITY_NEW_TASK` (Tipp auf die
  Timer-Meldung) den Task neu auf und verwirft ungespeicherte Eingaben (R-W5).
  **Widgets „Scannen“ und „KI-Foto“** (`widget/ScanWidget`, `FotoWidget`, gemeinsame Basis `KnopfWidget`,
  `AppWidgetProvider`, 2×1, Farben aus dem Hintergrundbild): Der Tipp öffnet `foody://scannen` (`SCAN_LINK`) bzw.
  `foody://foto` (`FOTO_LINK`), beides kein Ziel im Graphen. Sie öffnen Eintragen gleich mit Scanner bzw. Kamera, siehe
  „Eintragen (Teil B)“.
  **Widgets mit Daten** (`widget/`, alle im gewählten Stil, siehe unten): „Einkauf“ (2×2, offene Artikel der jüngsten
  Liste, Tipp `foody://einkauf/{listeId}`), „Schnell eintragen“ (2×2, `foody://eintragen` (`EINTRAGEN_LINK`) öffnet
  Eintragen mit Erfassen), „Heute“ (4×2, nächste Mahlzeit, kcal mit Balken, Ring oder Tank und die Knöpfe
  „Kochen“/„Eintragen“, dieser mit demselben Link), „Kalorien“ (2×2, Ring, Tipp `foody://tagebuch/{datum}`) und
  „Woche“ (4×1, Hauptgericht je Tag – Abendessen vor Mittag, Frühstück, Snack –, Tipp `foody://woche`).
  `WidgetDatenQuelle` liest nur aus den Repositories (`HeuteRepository`, `TagebuchRepository`, `TageszielSpeicher`,
  Plan- und Rezept-DAO); die Empfänger holen sie über den Hilt-`@EntryPoint` `WidgetEinstieg` und laden in `onUpdate`
  mit `goAsync` (`imHintergrund`). Solange der Prozess lebt, sammelt `WidgetBeobachter` die
  Flows, aber nur für Widget-Arten, die auf dem Homescreen liegen: `sicherstellen` läuft beim Start (`FoodyApp`) und in
  jedem `onUpdate` (auch beim Hinzufügen); liegt keins mehr, endet der Lauf bei der nächsten Änderung; eine Uhr alle fünf Minuten wechselt die nächste
  Mahlzeit und um Mitternacht den Tag. Sonst gilt das Update des Systems alle 30 Minuten.
  Aussehen: `RemoteViews` kennen keine Szenen. `WidgetStil` (`Flaeche`, `KartenAussehen`) legt Schatten, Rand und Fläche
  als drei eingefärbte, über den Umriss gerundete Ebenen übereinander; Schrift über Spans, Zeilenlinien als Drawables,
  Ring, Balken, Tank, Rauten und Tagesmarken als Bitmaps in Gerätedichte (`WidgetBilder`, `markenBild`). Milchglas
  bleibt in den Farben des Hintergrundbilds. Die Farben der Stile kommen aus den Entwürfen im Designsystem
  (`stilGrundlage`, über `Entwuerfe` in `WidgetFarben`); Schrift und Nebentext werden gegen die Fläche des Widgets auf
  4,5:1 angeglichen (`lesbarAuf`, geprüft in `WidgetStilTest`). Nur Werte, die es allein auf Widgets gibt (Anime-Gelb,
  Ringspuren, der Grauen-Zettel), stehen in `app/`. Im Necronomicon liegt `grauen_pergament` als Bild auf der Fläche
  (`Flaeche.bild`; die Farbe bleibt die Prüffläche für den Kontrast), Schrift in Tinte, Akzent in Blut (`Entwuerfe.buch`). Ein Wechsel des Stils zeichnet alle Widgets neu (`alleAktualisieren`).
  Jede Aktualisierung geht über `frischZeigen`: Die Ansicht steckt in der Hülle `widget_huelle` und wird jedes Mal
  entfernt und neu eingesetzt. Bei gleichem Layout wendet der Launcher sonst nur die neuen Aufrufe auf die alten Views an,
  und Stempel, Band, Knöpfe oder abgehakte Zeilen blieben aus dem vorigen Stil oder den vorigen Daten stehen. Enge
  2×2-Zellen (auf dem Testgerät etwa 123 dp breit) fangen Titel und Fußzeile mit `autoSizeTextType` ab; der Ring im
  Widget „Kalorien“ füllt die Fläche quadratisch (`fitCenter`).
  Vorschau in der Widget-Auswahl: `android:previewImage` mit Bildern in `res/drawable-nodpi/widget_vorschau_*.png`
  (ein `previewLayout` zeigte nur das leere Layout, ColorOS nur das App-Symbol). Die Bilder sind die Referenzbilder aus
  `WidgetBildTest` (Milchglas, Beispieldaten, volle Auflösung); `vorschauGleichReferenz` schlägt fehl, wenn nach
  `recordRoborazziDebug` das Kopieren vergessen wurde.
  `Bildschirme` bündelt die Hilt-Bildschirme; Navigationstests setzen `Bildschirme.platzhalter` ein und laufen ohne Hilt.
- **`:core:data`**: `HeuteRepository` (Plan heute/morgen nur mit vorhandenem, nicht archiviertem Rezept; kcal je
  Portion über `RecipeProfiles`; Rezeptvorschläge; offene Artikel der zuletzt geänderten Liste), `TagebuchRepository`
  (Werte beim Eintragen festhalten, ADR 0007; `ausPlan` eine Portion, höchstens einmal in einer Transaktion; Ändern
  skaliert mit `Tagebuch.skaliert`; Löschen/Wiederherstellen mit derselben ID), `TageszielSpeicher` (Prefs
  `dailyKcalGoal` als Flow), `DomainAbbildung` (Zeilen → `:domain`-Modelle wie die v1-Mapper).
- **`:core:sync`**: `SyncLageQuelle` (`sync_state` als Flow + WorkManager-Status des Auftrags `foody-sync-v3` = „läuft“).
- **`:feature:heute`**: „Heute“ (`HeuteViewModel` über einen minütlichen `Zeitgeber` – Datum und nächste Mahlzeit
  wechseln um Mitternacht; `naechsteMahlzeit` mit Zeitfenstern Frühstück 10:00, Mittagessen 14:30, Snack 17:00, sonst
  23:59; Inspiration per `DailyPicks` nur ohne Plan für heute; Tagebuch des Tages mit Vorschlägen „Gegessen?“ – eine
  Rückfrage: „Ja“ trägt ein, „Nein“ blendet den Vorschlag für den Tag aus (`NichtGegessenSpeicher` in `:core:data`, Prefs
  `nichtGegessen`, nur auf diesem Gerät; unter „Aus dem Plan“ bleibt er wählbar), Danebentippen ändert nichts; offener
  Einkauf; `syncAnzeige` für den Kopf; leere Datenbank → „Server verbinden“). Jede Szene setzt `EinstellungenKnopf`
  oben rechts in ihren Kopf (Edo Immersiv in eine Zeile über dem Rollbild), höchstens 48 dp unter der Oberkante, auch
  wenn der Kopf mehrzeilig wird; der Anime-Kopf hält Titel, Datum und Zahnrad in einer Zeile, verkleinert den Titel
  bis zu einer festen Untergrenze und setzt das Datum sonst unter den Titel. In Edo und Sage Ruhig rückt das Datum
  unter den Titel, sobald es nicht mehr daneben passt (`EinstellungenKnopfLageTest`: alle 14 Kombinationen bei 360 dp,
  Zahnrad höchstens 48 dp unter der Oberkante; Bildvergleich aller Köpfe auch bei 360 dp:
  `heute_360_*`). Eintragen ist ein eigenes Ziel, siehe „Eintragen (Teil B)“; die Szenen Edo, Sage und Bayrisch haben
  dafür eigene Knöpfe „Scannen“ und „Foto“ (`HeuteAktionen.onSofort`, „Foto“ nur mit `fotoMoeglich`; Sage nur in Ruhig). Tagebuch in
  `tagebuch/`: die Seite Eintragen, Ändern-Dialog, „Alle Einträge“ (`TagebuchTagRoute`, Blättern,
  Datumsauswahl, Löschen mit „Rückgängig“). Fotos per Coil (`file:`-Links), sonst Platzhalter. Inhalte höchstens
  720 dp breit, mittig. Uhrzeiten (Regel 35): Heute zeigt je Mahlzeit die des ersten Eintrags (`gegessenText`,
  TalkBack „um 12:40“), „Alle Einträge“ je Eintrag (`eintragsUhrzeit` in `:domain`).
- **Tablet-Heute** (Spec `docs/superpowers/specs/2026-11-29-tablet-heute-design.md` (Git-Verlauf)): Ab 840 dp
  (`FoodyBreiten.zweispaltig`) zeigt „Heute“ in jedem Stil zwei Spalten: links die Szene, rechts den Tag wie in
  „Alle Einträge“ mit den Vorschlägen „Gegessen?“ und dem Einkauf.
  - `HeuteTag` (Zustand von „Alle Einträge“ für heute, `onAendern`, `onLoeschen`) bekommt der Bildschirm nur auf dem
    Tablet: `HeuteRoute` holt dann ein `TagebuchTagViewModel`, stellt es auf das Datum von „Heute“ und reicht den
    Zustand nur durch, wenn er zu diesem Datum gehört. Auf dem Handy gibt es kein zweites ViewModel; die Szenen bekommen
    `tag = null` und bleiben wie bisher.
  - `HeuteZweiSpalten` legt die Spalten an: bis 1100 dp breit, mittig, jede mit eigenem Scrollen, Abstand zu Status-
    und Navigationsleiste; Testmarken `heute-links` und `heute-rechts`.
  - `HeuteTagListe` zeigt den Tag so wie „Alle Einträge“ im aktiven Stil (Sage `TagebuchSageGruppen`, Szenen R–V
    `TagebuchStilGruppen`, sonst `TagebuchMahlzeiten`) und hängt je Mahlzeit `GeplantZeilen` an: den Vorschlag mit
    „Gegessen?“ im Stil, mit derselben Rückfrage wie auf dem Handy.
  - Schnitt je Stil (Tabelle in der Spec): Milchglas links Kopf, nächste Mahlzeit, Inspiration und Bilanz, rechts
    Tagebuch und Einkauf; Edo, Anime, Sage, Bayrisch, Grauen und Kreuzer behalten links ihr Bild (Rollbild,
    Energie, Feuer, Maibaum, Auge, Tagessystem) und setzen rechts den Tag mit einem Titel im Stil (`TagSpaltenTitel`).
    Bayrisch und Kreuzer zeigen die Mahlzeiten links im Bild und rechts in der Liste, bewusst doppelt.
  - `TagSteuerung` (`tagebuch/`, `rememberTagSteuerung`) bündelt Ändern (Dialog, ID im `rememberSaveable`) und Löschen
    mit „Rückgängig“; „Alle Einträge“ und Tablet-Heute nutzen sie gemeinsam.
  - Tests: `HeuteTabletTest` (zwei Spalten, Ändern, „Gegessen?“, Einkauf rechts),
    `HeuteTabletRouteTest` (Route mit ViewModel), Referenzbilder `stil_*_tablet` und `heute_*_tablet`.
- **Zucker auf Heute** (Plan `docs/superpowers/plans/2026-12-03-zucker.md` (Git-Verlauf), Regel 36): `TagebuchHeute.zucker` ist
  der `Zuckerstand` des Tages gegen `zuckerRichtwert(ziel)`. Je Stil eine eigene Zeile, auf Handy und Tablet gleich:
  Milchglas `Zuckerzeile` unter dem `Naehrwertbalken` der Bilanz, Sage unter den Makros der Vitalität (dünner
  Balken), Anime fünf Würfel unter den Chips der Energie (`wuerfelFuellung`, ein roter Würfel mehr darüber), Edo
  „甘“ mit Tuschelinie unter der Speisefolge, darüber ein Siegel „過“; Bayrisch eine vierte Rautenzeile mit weiß-blauem
  Rautenband, darüber „a bissl z'vui“; Grauen (beide Gesichter) unter dem Auge der Satz „Vom Süßen 32 von 50 g.“
  (`grauenZucker`) mit dünnem Faden, darüber „– mehr, als gut ist.“; Kreuzer eine HUD-Zeile unter den Makros mit zehn
  Segmenten (`segmentFuellung`) in Bernstein (Ruhig Holo), darüber „ZUCKER · ÜBER RICHTWERT“. Bei Lücken „mind.“, über dem Richtwert in
  `StilWerte.warnung`. Jede Zeile liegt in `ZuckerInfo` (TalkBack liest einen Satz, Tipp erklärt den Richtwert).
  In den Einstellungen nennt das Tagesziel den Richtwert zum eingegebenen Ziel (`zuckerZumZiel`).
  Im Tagebuch steht dieselbe Zeile unter der Tagesbilanz (`ZuckerSzene`, Milchglas in `TagBilanz`), dazu je Mahlzeit
  und je Eintrag „12 g Zucker“ (`mahlzeitZucker`; teilweise bekannt „≥“, unbekannt nichts).
  Tests: `HeuteZuckerTest` (Stand, Lücken, darüber, Ziel, Tipp, Tablet), `ZuckerTest`,
  `EinstellungenScreenTest.tageszielNenntDenZuckerRichtwert`, `TagebuchZuckerTest`.
- **`:feature:einstellungen`**: „Server verbinden“ über `KontoZugriff` (Anmelden; mit lokalen Daten Wahl
  „Zusammenführen/Ersetzen“, bei bestehender Verbindung sofort aktivieren; verbunden: Adresse, „zuletzt
  synchronisiert“, letzter Fehler als Klartext, „Jetzt synchronisieren“, „Neu anmelden“ nach abgelaufener Anmeldung,
  Trennen mit Rückfrage). Das Passwort liegt nur im Eingabefeld. Ab Android 17 fragen „Anmelden“ und „Jetzt
  synchronisieren“ zuerst nach der Erlaubnis fürs Heimnetz (`Heimnetz.kt`, `ACCESS_LOCAL_NETWORK`); fehlt sie, steht
  ein Hinweis mit „Heimnetz erlauben“ bzw. nach einem Nein „App-Einstellungen öffnen“ da.
- **Tests:** Repository-Tests (Room im Speicher), Navigations- und Deep-Link-Tests, Bildschirmtests mit echtem
  ViewModel (Uhr und Sync-Lage als Flows vorgegeben, Room-Abfragen synchron), Hilt-Graph. Roborazzi-
  Bilder von „Heute“ und „Alle Einträge“ (hell/dunkel × Handy 411 dp/Tablet 1280 dp, erfundene Daten) in
  `android/feature/heute/src/test/screenshots/`, Vergleich in der CI (`:feature:heute:verifyRoborazziDebug`).
  Testumgebung: Robolectric dekodiert unter Windows keine Bilder (Foto-Test mit `coil-test`), und ein Textfeld in einem
  Dialog läuft mit Breiten-Qualifier endlos (der Ändern-Test nutzt nur die Höhe).

## Eintragen (Teil B)

ADR 0021, Spec `docs/superpowers/specs/2026-11-21-eintragen-neu-design.md` (Git-Verlauf). Eintragen ist ein eigenes Ziel der
Navigation (`:app`), die Seite liegt in `:feature:heute` unter `tagebuch/`. Daten, Schema und Sync sind unverändert;
gespeichert wird wie vorher (`EintragenViewModel.schreiben`).

- **Ziel:** `Eintragen(datum, mahlzeit?, sofort?, auftrag)` entsteht aus `EintragenStart(datum, mahlzeit?, sofort?)`
  (`alsZiel`, zurück mit `alsStart`; unbekannte Namen werden `null`). Der `auftrag` ist je Öffnen neu: Nur ein neuer
  Auftrag setzt in `EintragenViewModel.oeffnen` alles zurück, ein Neuaufbau nach Drehen oder Prozessende lässt die
  Eingaben stehen. Heute (Zeilen, Eintragen-Knöpfe, Szenen) und das Tagebuch („+ Eintragen“, Mahlzeitkarten) öffnen das
  Ziel mit der Mahlzeit der Zeile oder ohne; ohne gilt die Uhrzeit (`mahlzeitNachUhrzeit`). Beide gehen über
  `eintragenOeffnen`: Liegt Eintragen schon oben, navigiert ein zweiter Tipp während der Überblendung nicht noch
  einmal (Doppeltipp-Schutz). Alle anderen Tipps, die eine Seite öffnen (Rezept, Kochen, Einstellungen …), gehen über
  `oeffnen`: navigiert nur von einer Seite, die RESUMED ist, also nicht während einer Überblendung
  (`NavigationTest.doppeltippOeffnetEinRezeptEinmal`). Ersetzen nach Speichern oder Blättern bleibt `navigate`. Vollbild ohne
  Kapitelmarke (liegt über den `Hauptseiten`). `onFertig` schließt die Seite nur, solange ihr Eintrag oben auf dem
  Stapel liegt: Ein zweites „fertig“ (Speichern und Zurück fast zugleich) räumt nicht auch noch Heute ab. Die Prüfung
  hängt bewusst nicht an `RESUMED`, denn nach einem abgebrochenen Sofort-Scan liegt die Scanner-Activity noch obenauf.
- **Seite** (`EintragenRoute`, `EintragenSeite.kt`): in allen Stilen und beiden Varianten gleich aufgebaut. Nur der
  Titel folgt dem Stil (`eintragenTitel`: „Mahl eintragen“, „Eintragen!“, „Eitragn“, „Notieren“); in Bestätigen steht
  der Name der Wahl im Kopf. Zurück (Pfeil im Kopf und System) führt von Bestätigen nach Erfassen und von dort hinaus.
- **Erfassen** (`Erfassen.kt`): oben „Foto“ und „Scannen“ als große Knöpfe. Ohne Erkennungsmodell steht „Frei
  eintragen“ an der Stelle von „Foto“; bis die Einstellung gelesen ist, bleibt der Platz leer, damit nichts springt.
  Darunter „Aus der Galerie“ (nur mit „Foto“) und „Nährwerttabelle fotografieren“, die Meldung von Scan oder
  Erkennung, die Suche „Rezept oder Zutat suchen“ und die Treffer: das offene Geplante des Tags, Rezepte (auch ohne
  Suchtext) und Zutaten samt gescannten Produkten (erst mit Suchtext, Teilstring oder Katalogname), je höchstens 30,
  dazu der BLS (siehe „BLS nachschlagen“). Ohne Suchtext steht unter „Geplant“ der Abschnitt „Zuletzt“ (Regel 38,
  `zuletzt` in `:core:data`, `EintragenViewModel.zuletztWaehlen`): die jüngsten Einträge, je Rezept, Zutat bzw. freiem
  Namen einer, mit der Menge vom letzten Mal; Antippen öffnet Bestätigen damit. Ganz unten, wenn es „Foto“ gibt, „Nicht dabei? Frei eintragen“. Antippen
  führt zu Bestätigen. Sage Immersiv (`stil/ErfassenSage.kt`) zeigt die vier Wege als Gegenstände in Inventarfeldern
  unter „Ausrüstung“ (eine Reihe, darunter kurze Namen; TalkBack hört die vollen) und die Treffer als Zeilen mit
  Rune, Name, Nebenzeile und goldenem Pfeil unter Überschriften zwischen Linien (`eintragen_sage_erfassen_suche`).
- **Freie Einträge mit Menge** (Regel 39, seit 2026-12-07): `TagebuchRepository.ausPackung` hält Menge und Einheit
  (g bzw. ml nach der Basis), `frei(..., mengeG)` die Menge der freien Felder in g. Die Zeile zeigt sie wie bei
  Zutaten (`eintragMenge`), „Zuletzt“ zeigt und übernimmt sie. Ändern (`EintragBearbeiten`) zeigt die Menge über den
  Werten; eine neue Menge rechnet die Felder vom zuletzt getippten Stand aus um (`FreiWerteText.fuer`), gespeichert
  wird, was dasteht. Ältere freie Einträge ohne Menge bleiben, wie sie sind.
- **Werte prüfen** (Regel 40, seit 2026-12-07): `Plausibilitaet` in `:domain`; `werteHinweis` (`EintragenRegeln.kt`)
  zeigt unter den Feldern der Packung bzw. den freien Feldern (`WerteHinweis`) einen Hinweis in der Fehlerfarbe, wenn
  kcal und Makros nicht zusammenpassen oder eine Packung über 100 g Makros je 100 hat. Unter dem grauen „Als Produkt
  anlegen“ nennt `produktFehlt` die leeren Pflichtfelder; `EintragenViewModel.anlegenFehler` (`anlegenMeldung`) sagt,
  wenn das Anlegen nichts angelegt hat.
- **Bestätigen** (`Bestaetigen.kt`): je nach Quelle Portionen (− / Feld / +) oder Menge und Einheit, beides mit
  „= … kcal“ (`kcalDazu`); Geplantes nur zur Ansicht („1 Portion · … kcal“, Mahlzeit des Plans fest, gespeichert über
  `ausPlan`); nach einem Scan die Packung (`PackungEingabe`), während Katalog bzw. Open Food Facts suchen mit
  Fortschritt, ohne Werte (auch nach Fehler, ohne Play-Dienste oder Prozessende während der Suche) mit der Meldung
  und den Knöpfen zur Nährwerttabelle; nach einem Foto das Vorschaubild mit
  dem Vorschlag der Erkennung; sonst die freien Felder (Name, Menge, „1 Stück = … g“, kcal, Eiweiß, KH, Fett und Zucker;
  Zucker schätzt die Erkennung nicht, das Feld bleibt leer). Ändern eines freien Eintrags (`EintragBearbeiten`) hat
  dasselbe Zuckerfeld. Darunter die Mahlzeit als Zeile mit `FoodyMenue`, auf den freien Wegen (Packung, Foto, frei) der
  Knopf „Als Produkt anlegen“ (siehe unten), fest unten „Eintragen“ (`speichernMoeglich` nur bei gültigen Eingaben,
  gegen Doppeltipp gesperrt). Speichern schließt die Seite.
- **Sofort-Start** (`SofortStart.FOTO`, `SCANNEN`): `oeffnen` startet gleich den Strichcode-Scan (ohne Play-Dienste
  bleibt es bei Erfassen) bzw. fragt die Kamera an (`ErkennungLauf.kameraAnfragen()`, im `SavedStateHandle`). Die Kamera
  kommt auch ohne Modell; Bestätigen zeigt dann das Foto, leere Felder und die Meldung der Erkennung. Die Launcher für
  Kamera und Galerie hängen an der Seite (`rememberAufnahme`, `Aufnahme.kt`) und werden vor allem anderen angelegt.
  Die angefragte Kamera öffnen sie erst, wenn alte Kamerafotos weggeräumt sind, und vorher setzen sie
  `kameraAnfrageErledigt()`, damit Drehen oder Prozessende sie nicht noch einmal öffnen. Bis ein Ergebnis da ist,
  bleibt die Seite leer; ein Abbruch (`aufnahmeAbgebrochen`) schließt sie. Ohne Sofort-Start bleibt der Nutzer nach
  einem Abbruch, wo er war. Solange eine Kamera offen ist, tun Foto, Galerie und Nährwerttabelle nichts; eine offene
  Galerie öffnet keine zweite. Ein
  Sofort-Ziel kommt ohne Übergang, und Heute blendet dabei nicht aus (`EnterTransition.None` bzw.
  `ExitTransition.None` in `FoodyNavHost`), damit vor Kamera oder Scanner nichts aufblitzt; geschlossen wird es mit
  der normalen Überblendung.
- **Prozessende:** Die Eingaben (Schritt, Wahl, Felder, Packung, Foto), der letzte Auftrag, der Zustand des Scans und
  der laufende Kamera-Aufruf liegen im `SavedStateHandle`. Ein Kamerafoto, das erst nach dem Prozessende ankommt, führt
  nach Bestätigen; das Aufräumen beim Aufbau lässt es liegen. Die Ausnahme aus ADR 0021: Stirbt der Prozess, während
  der Google-Code-Scanner offen ist, kommt dessen Ergebnis nicht an. `EintragenViewModel` setzt `sofort` dann beim
  Start zurück, der Nutzer steht in Erfassen und scannt neu (`prozessendeImScannerZeigtErfassen`).
- **Widgets** (`navigation/WidgetStart.kt`): `Intent.widgetStart()` macht aus den Links `WidgetStart.SCANNEN` und
  `FOTO` (Sofort-Start) und `EINTRAGEN` (Erfassen). Aus „Zuletzt verwendet“ (`FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`; hat
  ein Widget den Task gestartet, ist sein Link dessen Basis) gibt es `null`, die App öffnet dann ohne neuen Scan.
  `widgetStartOeffnen` geht zurück zu Heute wie ein Tipp auf den Tab (eine offene Seite Eintragen geht dabei zu, ihre
  Eingaben sind verworfen) und öffnet darauf Eintragen für heute mit neuem Auftrag; Zurück und Abbrechen führen nach
  Heute, auch beim Kaltstart. Kaltstart: `MainActivity` liest den Widget-Start nur ohne `savedInstanceState` und hält
  das Gerüst unsichtbar (`verdeckt`), bis Eintragen obenauf liegt. Bei laufender App kommt der Link über
  `onNewIntent`: `LinkEingang` ist schon vor `setContent` angemeldet und puffert die Links, bis die Navigation steht,
  denn nach einem Prozessende im Hintergrund kommt der Link noch vor dem ersten Aufbau. Ein gepufferter Sofort-Link
  hält das Gerüst ebenso verdeckt. `deepLinkOeffnen` gibt Widget-Links an `widgetStartOeffnen`.
- **Tests:** `EintragenViewModelTest`, `EintragenSchritteTest` (Schritte, Mahlzeit aus Zeile, Plan und Uhrzeit,
  Prozessende in beiden Schritten und mit offenem Kamera-Aufruf über `nachProzessende()`), `EintragenPackungTest`,
  `EintragenFotoTest`; `EintragenSeiteTest` (Robolectric: „Foto“ startet die Kamera ohne Zwischenschritt, ein Abbruch
  bleibt in Erfassen, Mahlzeit über das Menü, derselbe Aufbau in allen 14 Kombinationen aus Stil und Variante);
  `NavigationTest` (Sofort-Ziel ohne Übergang, schließt nur einmal, auch wenn die Seite nicht vorne ist),
  `DeepLinkTest`, `LinkEingangTest`. Roborazzi: `EintragenScreenshotTest` je Stil bei 360 dp, Erfassen und Bestätigen
  mit Foto bzw. Rezept (`eintragen_<stil>_<zustand>.png`). `ReleaseStartTest` öffnet Eintragen und wartet auf
  „Scannen“.

## Als Produkt anlegen (`:feature:heute`, `:core:data`, `:domain`)

Spec `docs/superpowers/specs/2026-12-05-produkt-anlegen-design.md` (Git-Verlauf), Regel 37. Was in Bestätigen auf den freien Wegen
steht (Scan, Nährwerttabelle, Foto, frei), wird mit einem Tipp eine eigene Zutat, die die Suche beim nächsten Mal
findet. Keine neue Tabelle und keine Schemaänderung: Produkte sind Zutaten, Sync und Sicherung wie bisher.

- **Knopf** (`ProduktKnopf.kt`): `EintragenZustand.produkt` (Text, aktiv, angelegt) aus `produktKnopf`. „Als Produkt
  anlegen“, „Produkt aktualisieren“, wenn eine Zutat schon so heißt (ohne Groß/klein, nicht über Katalog-Schreibweisen),
  danach „✓ Angelegt“. Volle Breite, Umriss, unter der Mahlzeit über „Eintragen“; Text einzeilig und mittig in allen
  Stilen (`ProduktKnopfStileTest`).
- **Pflichtfelder:** `produktAusEingaben` liefert erst ein Produkt, wenn Name, Menge, kcal, Eiweiß, KH, Fett und Zucker
  da sind; leere Felder, die nur das Produkt braucht, sagen „Zum Anlegen nötig“ (`zumAnlegen`). „1 Stück = … g“ ist
  optional (mit Packung nur bei je 100 g). Eintragen geht auch ohne sie.
- **Werte:** Mit Packung die Werte je 100 wie im Formular (`formularWerte`, Zucker aus dem Feld). Foto und frei rechnen
  die Werte der Menge mit `Produktwerte.je100`/`kjJe100` (`:domain`, auf 0,01) auf 100 g um; Quelle „Eigene Angabe“.
- **Speichern:** `EintragenViewModel.produktAnlegen()` (gegen Doppeltipp gesperrt) ruft
  `ZutatenRepository.produktAnlegen(name, werte, stueckG)`: neu oder die gleichnamige Zutat aktualisieren, der Name
  bleibt, wie getippt; Stückgewicht nur, wenn angegeben, Strichcode nur, wenn frei. Die ID liegt in
  `Eingaben.produktId`; jede Feldänderung setzt sie zurück. Mit ihr trägt „Eintragen“ die Zutat über `ausZutat` ein,
  sonst wie bisher frei (`ausPackung` legt nichts mehr an).
- **Das nächste Mal:** Eine Zutat mit Stückgewicht, die sich in Stück rechnen lässt, startet mit „1 Stück“
  (`zutatWaehlen`, `imKatalog`, ebenso ein BLS-Treffer mit Stückgewicht).
- **Tests:** `ProduktwerteTest`, `ProduktAnlegenTest`, `EintragenPackungTest`, `EintragenProduktTest`,
  `EintragenViewModelTest.zutatMitStueckgewichtStartetMitEinemStueck`, `ProduktKnopfStileTest` (Bilder
  `eintragen_<stil>_produkt.png`).

## BLS nachschlagen (`:core:data`, `:domain`)

Spec `docs/superpowers/specs/2026-11-03-bls-nachschlagen-design.md` (Git-Verlauf), ADR 0018.

- **Daten:** `android/core/data/src/main/assets/bls/bls_4_0.tsv`, ein Auszug des Bundeslebensmittelschlüssels 4.0
  (Max Rubner-Institut, CC BY 4.0): Code, Name und sieben Werte je 100 g, fehlend = unbekannt. Erzeugt mit
  `python werkzeuge/bls_auszug.py <BLS_4_0_Daten_2025_DE.xlsx> android/core/data/src/main/assets/bls/bls_4_0.tsv`
  (nur Standardbibliothek). Nicht in Room, nicht im Sync, nicht in der Sicherung.
- **`BlsNachschlag`** (`:core:data`, Singleton): lädt den Auszug beim ersten `suchen` und behält ihn im Speicher;
  `alsPackung()` macht aus einem Treffer `Packungswerte` mit der Quelle „BLS 4.0 (MRI): <Name>“.
  `ZutatenRepository.ausBls` legt damit eine Katalog-Zutat an (mit Stückgewicht, bei Flüssigem mit Dichte) oder
  liefert die gleichnamige.
- **`BlsDichte`** (`:domain`, Regel 33): Dichte flüssiger Einträge aus den Bestandteilen, damit ml, EL und TL rechnen
  (591 von 7.140 Einträgen). `BlsDichteNachtragen` (`:core:data`, bei jedem Start aus `FoodyApp`) setzt sie bei schon
  übernommenen Zutaten mit BLS-Herkunft und ohne Dichte; den Auszug liest es nur, wenn es ungeprüfte gibt. Festes bekommt
  nie eine Dichte: Geprüfte Zeilen ohne Ergebnis merkt es sich als `ID@updatedAt` in den Prefs (`blsDichteGeprueft`), eine
  geänderte Zeile (Sync, Sicherung) wird wieder geprüft.
- **`BlsSuche`** (`:domain`): Teilwörter ohne Groß/klein, regionale Namen mit bevorzugtem Eintrag, Anzeigename und
  Stückgewicht (Breze, Semmel, Leberkäse, Fleischpflanzerl, Weißwurst, Obazda, Weißbier …), Zusammengesetztes aus
  zwei bekannten Namen. Ergänzen: neue Zeile in `regionalnamen`, Test in `BlsSucheTest`.
- **Eintragen:** `EintragenViewModel.zustand.bls` (nur in Erfassen, zum Suchtext, ohne Namen, die schon im Katalog
  stehen); `blsWaehlen` übernimmt, führt zu Bestätigen, stellt mit Stückgewicht auf „Stück“, bei Flüssigem auf „ml“,
  und gibt der Menge den Fokus.
- Quellenangabe: Einstellungen → „Zutaten“.

## Rezepte (`:feature:rezepte`)

Spec `docs/superpowers/archiv/v3/specs/2026-10-24-v3-phase6a-rezepte-design.md` (Git-Verlauf). Tab Rezepte mit den Routen
`RezeptDetail(id)`, `RezeptNeu` und `RezeptBearbeiten(id)`. Keine Schemaänderung (DB v10).

- **`:domain`**: `ZutatZeile` liest eine Freitextzeile („200 g Reis, gekocht“, „1 Prise Salz“, „Pfeffer nach
  Bedarf“, „1/2 Bund Petersilie (optional)“) über denselben Baukasten wie der Markdown-Import und schreibt sie für
  den Editor zurück. Mengenwörter wie Bund, Dose oder Zehe landen als Hinweis, „optional“ als Kennzeichen.
- **`:core:data`** (`rezepte/`): `RezeptRepository` (Karten für die Liste mit kcal je Portion, Favorit, „gekocht“
  aus dem Plan; volles Rezept als Flow; `speichern` in einer Transaktion, gibt `Gespeichert.Geloescht` zurück, wenn
  das Rezept inzwischen weg ist; `duplizieren` als „(Kopie)“ ohne Quelle und Favorit; Archiv, Favorit, Foto; ein
  ersetztes Foto wird nur gelöscht, wenn kein anderes Rezept es nutzt). `RezeptImportDienst` (`RezeptImporter`):
  mehrere Dateien oder ein ganzer Ordner über SAF, höchstens 1 MiB je Datei, in Blöcken zu 25 Rezepten; Rezepte mit
  schon vorhandener Quelle werden übersprungen, Ergebnis `importiert/übersprungen/fehler`.
- **`:feature:rezepte`**: Liste (`liste/`: ein Bildraster mit Suche über Name, Tags und Zutaten, Chips Favoriten ·
  Schnell · Oft gekocht · Ernährung · Mahlzeit · Archiv, Sortierung Name/Neueste/kcal/Eiweiß/Oft gekocht über den runden
  Knopf neben der Suche, „+“ öffnet gleich ein neues Rezept; Anime zeigt alle Treffer in einer `LazyColumn` ohne Seiten), Detail (`detail/`: Kopfbild mit
  Glasfläche und kcal je Portion sowie für die gewählten Portionen, Portionen skalieren, Zutaten, Schritte, Einordnung, Nährwerttabelle je Portion und gesamt mit
  Vollständigkeit, Archivieren mit „Rückgängig“, Duplizieren, Kochen), Editor (`editor/`: alle Felder auf einer
  Seite, Zutaten als Freitext je Zeile mit Vorschau „im Katalog / neu / ungültig“ – unveränderte Zeilen behalten ihre
  Zutat und ihren Hinweis (`RezeptEntwurf.zutatIds`), ein nicht angefasstes Foto bleibt, auch wenn der Sync es
  inzwischen gebracht hat (`bildBehalten`); Foto per Photo-Picker oder Kamera
  über `KameraDatei` (`:core:data`, FileProvider `${applicationId}.kamera`), Speichern gesperrt bis gültig und während des Speicherns,
  „Änderungen verwerfen?“ beim Zurück), Import-Blatt (`importieren/`; geöffnet aus den Einstellungen, Abschnitt
  „Rezepte“ – `:app` zeigt das Blatt, weil sich die Features nicht kennen). `RezepteBereich` zeigt ab 840 dp Liste und
  Detail nebeneinander; ein Tipp links fragt erst, wenn rechts ein Editor ungespeicherte Änderungen hat. Inhalte höchstens 720 dp breit.
  „In die Woche“ auf Rezept und Karte (`onWoche`, nicht bei archivierten Rezepten) führt über `WochePlanen(rezeptId)`
  in `:app` zur Planen-Seite der Woche, das Rezept ist gewählt. `WocheViewModel.einplanen` speichert (eines zur Zeit,
  übersteht Drehen) und meldet `eingeplant`; erst dann schließt die Seite und führt zum Rezept zurück, in `:app` nur
  solange der Eintrag vorne ist (ein zweites „fertig“ nimmt das Rezept nicht mit).
- **Tests:** Repository- und Importtests (Room im Speicher), Filter- und Zeilentests, Bildschirmtests mit echtem
  ViewModel (Doppeltipp auf Speichern, gelöschtes Rezept im Editor, Zustand nach Drehen),
  Navigationstests in `:app`. Roborazzi-Bilder von Liste, Detail und Editor (hell/dunkel × Handy/Tablet) in
  `android/feature/rezepte/src/test/screenshots/`, Vergleich in der CI.

## Kochen (`:feature:kochen`)

Spec `docs/superpowers/archiv/v3/specs/2026-10-25-v3-phase6b-kochen-design.md` (Git-Verlauf). Route
`Kochen(rezeptId, portionen?)`; der Kochmodus ist ein Vollbild ohne Kapitelmarke. Keine Schemaänderung.

- **`:core:data`**: `KochenRepository.gekochtMarkieren(rezeptId, heute)` setzt `cookedAt`/`updatedAt` beim ersten
  heutigen, noch nicht gekochten Plan-Eintrag des Rezepts (zählt für „Oft gekocht“; der `meal_slot`-Trigger trägt es
  in die Outbox); ohne Eintrag nichts.
- **`:feature:kochen`**: `kochSchritte`/`bereitlegen` (reine Funktionen: je Schritt die erwähnten Zutaten über
  `StepIngredientMatcher` mit Teilmenge „150 g von 400 g“, skaliert mit `RecipeScaler`; Timer 1 s–24 h aus
  `StepTimerParser`). `KochenViewModel` über `RezeptRepository.voll` – Seiten „Bereitlegen“ (wenn es Zutaten gibt oder
  keine Schritte) und je Schritt eine; Seite und Haken (Zeilenindex) bleiben gültig, wenn sich das Rezept per Sync
  ändert. `KochSitzungSpeicher` (Prefs `kochen_sitzungen`): Seite, Haken, Portionen je Rezept, 12 Stunden fortsetzbar;
  „Fertig“ und „Schließen“ im Fertig-Blatt löschen sie, Zurück und das Kreuz behalten sie. Fertig-Blatt „Guten
  Appetit!“: Foto aufnehmen (nur ohne Rezeptfoto; über `KameraDatei` aus `:core:data`), „War etwas
  anders? Rezept anpassen“ → `RezeptBearbeiten(id, gekochtMit)` ersetzt den Kochmodus (der Editor zeigt „Gekocht mit 4
  statt 2 Portionen – Mengen beziehen sich auf 2“). Ab 840 dp links die Seitenliste. Display bleibt an.
- **Timer** (`timer/`): `KochTimerSpeicher` (Prefs `kochen_timer`, JSON; überstehen Neustart, abgelaufene höchstens
  12 h, `gemeldet` verhindert doppelte Meldungen), reine Zeitlogik `zeitplan(timer, jetzt)`, `KochTimerDienst`
  (Vordergrunddienst `specialUse` mit Teil-Wakelock bis kurz nach dem nächsten Ende wie v1; Kanäle `kochen_laufend`
  leise, `kochen_ende` mit Alarmton; Tipp öffnet `foody://kochen/{id}?portionen={n}`). Gestartet beim ersten Timer
  und in `MainActivity.onStart` (`wennNoetigStarten`), weil ein Vordergrunddienst nicht aus dem Hintergrund starten
  darf. Benachrichtigungs-Freigabe beim ersten Timer; abgelehnt meldet der offene Kochmodus selbst (Ton, Vibration)
  und sagt das einmal. Im Kreuzer zeigt `TimerBoegen` die laufenden Timer als Bögen, die sich leeren
  (`LaufenderTimer.dauerMs`; alte Einträge ohne Dauer zeigen einen vollen Bogen).
- **Tests:** Repository, Schritte, Sitzung, Timer-Speicher und Zeitplan, ViewModel (Doppeltipp „Fertig“, Sync-
  Änderung, gelöschtes Rezept, Portionen 0/500), Bildschirm (Drehen, Tablet), Navigation in `:app`.
  Roborazzi-Bilder in `android/feature/kochen/src/test/screenshots/`, Vergleich in der CI.

## Woche (`:feature:woche`)

Spec `docs/superpowers/archiv/v3/specs/2026-10-25-v3-phase6c-woche-design.md` (Git-Verlauf). Tab „Woche“. Keine
Schemaänderung.

- **`:core:data`** (`woche/`): `WocheRepository(db, rezepte, uhr)` – `woche(montag)` als Flow mit sieben `WochenTag`
  (Einträge nach Frühstück/Mittag/Snack/Abend, dann eigene Namen; `DayNutrition` je Person) und „Ø kcal/Tag“
  (`PlanDurchschnitt`); Einträge verschwinden mit ihrem Rezept (FK `CASCADE`). Ändern (`hinzufuegen` mit Portionen
  oder denen des Rezepts, `portionen` 1–99, `verschieben`, `umbenennen` – bekannte Namen als `Mahlzeit.name`, sonst
  1–30 Zeichen –, `entfernen`/`wiederherstellen` mit derselben ID, `gekocht` an/aus) setzt `updatedAt`; Outbox über
  den `meal_slot`-Trigger. „Leere Tage füllen“: `leereTage` (ab heute, ohne Eintrag dieser Mahlzeit),
  `vorschlagen` (Eingaben für `LeereTageFuellen` aus Einordnung, Favorit, „gekocht“, letztem Plan, Merkmalen über
  `Abwechslung`; belegte Nachbartage zählen), `uebernehmen` in einer Transaktion (gelöschte Rezepte übersprungen).
  Die `Clock` für Woche und Kochen kommt aus `DatenModul`.
- **`:feature:woche`**: `WocheViewModel` (Montag im `SavedStateHandle`, Tagesziel aus `TageszielSpeicher`, Füllen-
  Zustand mit Seed, „↻“ je Tag ohne doppelte Rezepte, Sperre gegen Doppeltipp beim Übernehmen). `WocheRoute`:
  „← KW 44 · 26.10.–1.11. →“ mit „Heute“, Tage als Glasflächen (kcal und Makros, mit Tagesziel `Naehrwertbalken`,
  „mind.“ bei fehlenden Werten), „+ Mahlzeit“ (Mahlzeit wählen → Rezeptauswahl mit Suche, passende zuerst),
  Mahlzeit-Blatt (Portionen, Gekocht, Kochen, Rezept ansehen, Verschieben auf Mo–So oder ±7 Tage, Umbenennen,
  Entfernen mit „Rückgängig“), Füllen-Blatt; „Leere Tage füllen“ fest unten; Blätter ganz
  geöffnet und scrollbar; ab 840 dp zwei Spalten (Mo–Do | Fr–So).
  Grauen Immersiv („Mondphasen“, `WocheGrauen`): kein Blättern und kein „planen ›“ im Kopf; ein Tipp auf einen Mond
  wählt den Tag, Wischen über den Mondbogen (ab 56 dp) blättert die Woche, leise ‹ › in den oberen Ecken des Himmels
  (für TalkBack „Vorige/Nächste Woche“), „Heute ›“ im Kopf nur in einer anderen Woche. Unten das Ritual „Die dunklen
  Nächte füllen“ mit „2 von 7 Nächten erhellt“. Ruhig unverändert.
- **Tests:** Repository (Lesen, Ändern, Vorschlag), ViewModel (Blättern, Jahreswechsel KW 53/KW 1, Füllen mit
  verstellbarer Uhr), Bildschirm (Hinzufügen mit eigenem Namen, Blätter, Rückgängig, Tablet), Navigation. Roborazzi-
  Bilder in `android/feature/woche/src/test/screenshots/`, Vergleich in der CI.

## Einkauf (`:feature:einkauf`)

Spec `docs/superpowers/archiv/v3/specs/2026-10-25-v3-phase6d-einkauf-design.md` (Git-Verlauf). Tab „Einkauf“ und
Route `EinkaufListe(listeId)`. Keine Schemaänderung; gespeichert wird wie in v1 (Plan-Artikel `manual = false` mit
Menge in der Basiseinheit und Herkunft je `NeedSource`, manuelle Artikel ohne Herkunft).

- **`:core:data`** (`einkauf/`): `EinkaufRepository(db, uhr, ignoriert)`. Aktuell ist die zuletzt **angelegte** Liste
  (`createdAt DESC, id DESC`; Heute nutzt dieselbe Reihenfolge). Lesen als Flows: `liste(id)` (offene Artikel je
  Abteilung in Laufreihenfolge von `ShoppingCatalog`, Menge und Herkunft als Text), `zuletzt()` (gekaufte aller Listen,
  einer je Artikel, höchstens 18), `fruehere()`, `abgleich(id)`. Schreiben: Kacheln und Eingabe nach `EinkaufEingabe`
  (ohne Liste entsteht „Einkauf“), Details (Name 1–60, Notiz, Abteilung), Löschen/Wiederherstellen samt Herkunft,
  `ausPlanAnlegen` (über `EinkaufsBedarf` ohne Vorrat; offene manuelle Artikel der bisherigen Liste wandern mit),
  `rezeptAufListe` (über `RezeptAufListe`). **Abgleich:** die Plan-Artikel der Liste gegen den aktuellen Bedarf ihres
  Zeitraums (`ShoppingDiff`), gefiltert nach `EinkaufsAbgleich` und nach `IgnorierteSchluessel` (lokal je Liste in den
  Prefs `einkauf`: in Vorschau/Abgleich abgewählte und gelöschte Plan-Artikel). Die Liste selbst ist der alte Stand –
  der Hinweis „Plan geändert“ erscheint genau dann, wenn „Übernehmen“ etwas ändern würde.
- **`:feature:einkauf`**: `EinkaufViewModel` (angezeigte Liste, Blatt, Zeitraum und Suchtext im `SavedStateHandle`;
  ein Rechen-Auftrag für die Vorschau; Sperre gegen Doppeltipp bei „Liste anlegen“/„Übernehmen“). `EinkaufRoute`:
  Kopf (Milchglas mit Menü, die Szenen mit Listen-Knopf, siehe unten), Hinweis, „Was willst du einkaufen?“, offene
  Kacheln je Abteilung (Antippen = gekauft, Langdruck = Details), „Zuletzt verwendet“, Katalog nach Abteilungen; ab
  840 dp der Katalog rechts. Blätter: Vorschau (Zeitraum ‹ ›, höchstens 28 Tage), Abgleich, Details mit Herkunft,
  Frühere Listen; Knopf fest unten.
  Das ⋮-Menü (`EinkaufMenue`) hat nur Milchglas. In den Szenen Sage bis Kreuzer führt allein der Listen-Knopf
  (Bedienhilfe „Einkaufslisten“) zur `ListenSeite` mit den Reitern „Neue Liste · Abgleich · Frühere“; „Liste
  löschen“ ist dort der Papierkorb „Diese Liste löschen“ im Kopf, nur wenn eine Liste angezeigt wird (auch eine
  frühere); er löscht die angezeigte Liste. Nur Milchglas klappt Zuletzt und
  die Katalog-Abteilungen auf (`zuletztKacheln`, `katalogKacheln`, Kopf `StandardKlappkopf`, `Modifier.klappbar`).
  Alle Szenen (Sage bis Kreuzer, Anime) zeigen „Hinzufügen“ mit Zuletzt, den Abteilungen und „Eigene Artikel“ als
  umbrechende Pillen, darunter nur die Kacheln der gewählten (`hinzufuegenMitPillen` in `EinkaufHinzufuegen.kt`,
  Wahl in `rememberSaveable`); gescrollt wird nur senkrecht. Jede Szene bringt ein `PillenAussehen` mit:
  Überschrift (Sage „Die Waren des Händlers“, Edo „Noch besorgen“, Bayrisch „Wos brauch ma no?“, Grauen „Was die
  Expedition noch braucht“, Kreuzer „FRACHT ANFORDERN“, Anime „Hinzufügen“; für TalkBack immer „Hinzufügen“), die
  Namen der Abteilungen wie in ihren Posten (Marktnamen, bairisch, Kisten-Code „OBS · …“) und die Pille
  (`FoodyChip` im Stil, Anime seine kompakte gelbe). Anime hat dazu einen kleinen Kopf („QUEST!“, Zähler „1/4“,
  runder Listen-Knopf mit Klemmbrett) und die Posten als Kacheln je Abteilung unter einem bunten Abzeichen (Farbe
  fest je Abteilung). Neben dem Eingabefeld steht in keinem Stil mehr ein „+“: Eintragen über „Fertig“ oder die Kachel
  „„…“ hinzufügen“ unter den Treffern.
  Sage Immersiv: Der Händler steht als Schattenriss im Ruinentor mit goldenem Licht, Nebel und steigenden Funken
  (`HaendlerRuinentor`, Höhe aus der Breite, auf dem Tablet höchstens 230 dp), darunter sein Spruch als Untertitel.
  Die Posten stehen auf einer Papierrolle (`HaendlerRolle`, ein Eintrag im Raster, ab 560 dp zwei Spalten), die sich
  beim ersten Zeigen nach unten ausrollt (`rememberSaveable`, ohne Animationen sofort offen). Ruhig behält die Felder.
- **`:core:designsystem`**: `Kachel` mit `aufDerListe` (rot), `onLangdruck` („Details“) und `zustandsText`;
  `KachelEmoji` für die Katalog-Emojis.
- **`:feature:rezepte`**: „Auf die Einkaufsliste“ im Rezeptdetail (Portionen-Dialog, Snackbar mit „Ansehen“ →
  `zumEinkauf()` in `:app`).
- **Tests:** Repository (Lesen, Schreiben, Plan, Abgleich, Rezept → Liste), ViewModel, Nebenläufigkeit (Abfragen und
  Transaktionen hinter einer Schranke), Bildschirm und Blätter, Navigation. Roborazzi-Bilder in
  `android/feature/einkauf/src/test/screenshots/`, Vergleich in der CI.

## Einstellungen (`:feature:einstellungen`)

Spec `docs/superpowers/archiv/v3/specs/2026-10-25-v3-phase6e1-einstellungen-design.md` (Git-Verlauf). Das Zahnrad (`EinstellungenKnopf`) oben rechts
im Kopf von Heute öffnet in allen Stilen die Einstellungsseite; „Server verbinden“ ist das eigene Ziel
`ServerVerbinden`. Keine Schemaänderung. Die Stilwahl (`StilWahl`) legt die Kacheln in ein Raster mit fester
Zellbreite (Stile 88 dp, Akzente 64 dp, mit der Schrift wachsend) und gleichem Innenabstand mit und ohne Auswahl, der
Name hat immer Platz für zwei Zeilen. Die vier Akzente stehen auf dem Handy in einer Reihe; passen sie nicht, zwei zu
je zwei statt drei und eine allein (`rasterSpalten`, `EinstellungenStileTest.sageFarbenInEinerReihe` bei 361 dp). Die Spaltenzahl kommt aus der Breite der Seite abzüglich des größten
Karteneinzugs aller Stile (Glaskarte, 2 × 16 dp), nicht aus der Karte des gewählten Stils; auf dem Tablet stehen so
sechs Stile in einer Reihe. Beim Umschalten ändern die Kacheln weder Spalten noch Breite noch Reihe
(`EinstellungenStileTest`, alle Stile und Varianten bei 360 dp und auf dem Tablet).

- **`:core:data`:** `DarstellungSpeicher` (`themeMode` mit den v1-Werten `SYSTEM`/`LIGHT`/`DARK`, Flow und `aktuell()`
  als Startwert), `TageszielSpeicher.setzen` (500–10.000 kcal, `null` = kein Ziel), `Sicherung.allesLoeschen()`:
  bei aktivem Sync `SyncAktiv` (auch in der Transaktion geprüft), sonst alle Fachtabellen in einer Transaktion leeren
  (derselbe Weg wie beim Wiederherstellen), eigene Fotos samt Sync-Fotoindex entfernen, Startdaten-Version
  zurücksetzen und den Startkatalog neu einspielen (`StartdatenLader`, jetzt im Konstruktor von `Sicherung`).
- **`:feature:einstellungen`:** `EinstellungenViewModel` (Darstellung und Ziel sofort speichern; Erstellen,
  Wiederherstellen, Löschen im `viewModelScope`, eine Aktion zur Zeit, Ergebnis als Meldung) und `EinstellungenRoute`
  (Konto, Darstellung, Tagesziel, Sicherung, Daten, Hinweise; Dateidialoge über SAF in der Route, für Tests als
  `Dateiwahl` austauschbar). Wiederherstellen und Löschen fragen nach und sind bei verbundenem Sync gesperrt.
  Unter „Konto“ stehen die Einträge aus `sync_problem` mit Namen und Grund (`SyncDao.problemeMitNamen`, höchstens 5
  einzeln). Bei Verbindung trägt die Konto-Karte „Jetzt abgleichen“ und „Trennen“ (mit Rückfrage) selbst.
- **`:app`:** `MainActivity` zeichnet nach `DarstellungSpeicher` (`istDunkel`), Änderungen wirken sofort;
  `SystemleistenPassend` richtet die Symbole von Status- und Navigationsleiste nach der gewählten Darstellung (wie v1).
- **Tests:** Speicher, Löschen (Fotoindex, Sync-Sperre, Startkatalog), ViewModel (Doppeltipp per Mutation geprüft),
  Bildschirm, Navigation, Darstellung. Roborazzi-Bilder in `android/feature/einstellungen/src/test/screenshots/`,
  Vergleich in der CI.

## Zutatenkatalog (`:feature:zutaten`)

Spec `docs/superpowers/archiv/v3/specs/2026-10-25-v3-phase6e2-zutaten-design.md` (Git-Verlauf). Einstellungen → „Zutatenkatalog“ (Ziele
`Zutaten` und `Zutat(id)`). Keine Schema- und keine Protokolländerung.

- **`:core:data/zutaten`:** `ZutatenRepository` (Liste mit Rezeptzahl, anlegen, speichern, löschen, zusammenführen,
  „Namen vereinheitlichen“ mit Vorschau). Reine Funktionen: `filtern` (Suche auch über `IngredientCatalog.canonicalName`,
  Filter „Ohne Nährwerte“, „Eigene“, „Unbenutzt“, „Mit Strichcode“), `ZutatEntwurf`/`pruefen` (Editor als Texte,
  Prüfregeln nur für geänderte Felder), `angleichungen` (wie v1 `harmonizeNames`). Speichern schreibt nur geänderte
  Felder auf den aktuellen Stand der Zeile: unberührtes kcal-Feld lässt kJ exakt, ein Sync-Stand dazwischen bleibt.
  Geänderte Nährwerte ohne eigene Quelle bekommen „Eigene Angabe“.
- **Gemeinsames Zusammenführen:** `ergaenztUm` (Lücken füllen wie v1 `fillFrom`) und `zusammenfuehrenSchritte`
  (Rezeptzeilen, Einkaufsartikel, Tagebuch umhängen, Quelle löschen, Ziel ergänzen) nutzen Katalog, `SyncSpeicher`
  (Namenskollision beim Anwenden) und `StartdatenLader` gleichermaßen.
- **Startdaten:** Der Lader überschreibt Kategorie, Dichte, Stückgewicht und Strichcode einer Startzutat nicht mehr;
  bearbeitete Nährwerte gelten über die Quelle als verändert. Bekannte Grenze: Eine gelöschte oder weg-zusammengeführte
  Startzutat kehrt beim nächsten Anstieg von `Startdaten.VERSION` zurück (unbenutzt).
- **Startdaten v9 (2026-11-01):** Brot und Gebäck mit eigenen Einträgen (Weißbrot, Toastbrot, Brezel, Laugenbrötchen,
  Vollkornbrot, Baguette, Croissant, Tortilla …, Stück = Scheibe bzw. ein Gebäck; „Semmel“ bleibt „Brötchen“), dazu die
  häufigsten Zutaten der Rezepte ohne Katalogeintrag – zusammen 103 neue Zeilen mit gerundeten Näherungswerten (Energie
  aus den Makros nach EU-Faktoren). 39 bestehende Zeilen bekommen Dichte oder Stückgewicht (EL Tomatenmark, gehackte
  Kräuter, Scheibe Gouda, Tube, Becher). Die kcal der bestehenden Zeilen wurden gegen die Makros geprüft (alle stimmig,
  Abweichung nur bei Alkoholika, deren Alkohol eigene Energie hat) und nicht geändert. Gemessen am Rezeptordner
  (430 Rezepte, 4.821 Zeilen): rechenbare Zeilen 3.296 → 3.822, ohne Katalogeintrag 386 → 127, Löffel- und
  ml-Angaben ohne Dichte 171 → 3. Mengen ohne Waage (Prise, Messerspitze, Schuss, Tasse) und Gewichte im Hinweis
  rechnet der Import um (Regeln 30 und 31). Schon gespeicherte Zeilen mit Küchenmaßen stellt `KuechenmasseNachtragen`
  (`:core:data`, Logik in `KuechenmassNachtrag` in `:domain`) bei jedem App-Start nach den Startdaten um; umgestellte
  Zeilen passen nicht mehr, es ist also idempotent und erwischt auch alte Zeilen aus einer Sicherung. Gesucht wird ohne
  Transaktion, geschrieben nur bei Treffern. Geschrieben werden
  nur die Rezeptzeilen, die Trigger merken die Rezepte für den Sync vor; beide Geräte rechnen gleich, Last-Writer-Wins
  ändert am Ergebnis nichts. Gewichte im Hinweis (Regel 31) werden nicht nachgetragen.
- **Sync auf dem zweiten Gerät:** `anwenden` schreibt erst Datensätze, dann Löschungen; mit offener Rezeptänderung wird
  die Quelle wiederbelebt (`nochGebraucht`). Belegt durch zwei Tests in `SyncLaufTest`.
- **Startdaten v10 (2026-11-02):** die Zutaten der Rezepte, die nach v9 noch fehlten – 45 neue Zeilen (Gewürzmischungen
  wie Fünf-Gewürz-Pulver und Grillgewürz, Schwarzkümmel, Backaroma, Vanilleextrakt, Erythrit, Säfte und Alkoholika zum
  Kochen, Sojasahne, Crème double, Räuchertofu, Lammhack, Nori, Udon …) und Aliasse für Schreibweisen der Rezepte, die
  auf vorhandene Einträge zeigen („Öl (Raps-)“, „Kebab-Brot“, „Kürbisfleisch“). Gemessen am Rezeptordner (432 Rezepte):
  ohne Katalogeintrag 118 → 37 Zeilen, rechenbare Zeilen 3.831 → 3.890. Der Rest sind keine Zutaten („Backpapier“,
  „Butter und Mehl“) oder mehrdeutig („Bohnen“).
- **`:feature:zutaten`:** Liste (`ZutatenListeViewModel`), Editor (`ZutatEditorViewModel`, `ZielwahlBlatt`), Meldungen
  vom Editor an die Liste über `ZutatenMeldungen`. „Änderungen verwerfen?“ liegt jetzt als `VerwerfenFrage` im
  Designsystem. Knöpfe und Snackbars halten `RAND_UNTEN` (16 dp) Abstand zum unteren Rand.
- **Tests:** Repository, reine Funktionen, Startdaten, Zwei-Geräte-Sync, ViewModels, Bildschirme, Navigation;
  Roborazzi-Bilder in `android/feature/zutaten/src/test/screenshots/`, Vergleich in der CI.

## Packung scannen (`:core:scan`)

ADR 0013, Spec `docs/superpowers/archiv/v3/specs/2026-10-26-v3-phase6e3-scan-design.md` (Git-Verlauf). Scannen beim Eintragen, im
Zutateneditor und im Dialog „Neue Zutat“; Werte werden nur vorausgefüllt und markiert, Speichern ist die Bestätigung.
Keine Schema- und keine Protokolländerung (nur die Abfrage `ZutatDao.mitStrichcode`).

- **`:core:data/zutaten`:** `Packungswerte` (Name, Basis oder `null`, Werte je 100 g/ml, Strichcode, Quelle; `kcalText`,
  `feldText`). `ZutatEntwurf.mitPackung` übernimmt Zahlen, Basis, Quelle und einen fehlenden Strichcode und nennt die
  markierten Felder. `ZutatenRepository.speichern(…, scan)`: unverändertes kcal-Feld → genaue kJ der Packung, Scan-Quelle
  gilt nicht als „Eigene Angabe“; `anlegen(name, packung)` mit Werten und freiem Strichcode („Neue Zutat“).
  `TagebuchRepository.ausPackung` trägt „Frei“ mit den Werten der Menge ein;
  eine Zutat entsteht nur über „Als Produkt anlegen“ (`ZutatenRepository.produktAnlegen`).
- **`:core:scan`:** Ablauf `PackungScan` wie v1 (Strichcode → eigener Katalog → Open Food Facts, wenn erlaubt → Foto der
  Nährwerttabelle, ML Kit) hinter Schnittstellen, die `ScanModul` bindet und Tests durch Fakes ersetzen; dazu
  `online(code)` für „Online abrufen“. `OffProduktSuche` (eigener Ktor-Client, 8 s, nur Produktnummer und User-Agent mit
  der App-Version aus `ScanKonfiguration`), `GooglePlayDienste` (vorladen, Module nachladen), `ScanEinstellung`
  („Online-Produktsuche“, v1-Schlüssel `onlineProduktsuche`, Standard an). `PackungScanKnopf` mit Menü „Strichcode“,
  „Foto der Nährwerttabelle“, „Aus der Galerie“, Meldungen und Foto-Knöpfen darunter; der Ablauf liegt in `ScanLauf`,
  den das ViewModel hält: Strichcode und Erkennung laufen im `viewModelScope` (brechen beim Drehen nicht ab), der
  `ScanKnopfZustand` liegt im `SavedStateHandle` (übersteht ein Prozessende). Kamerafoto kurz in `cache/scan/` über
  `KameraDatei` (`:core:data`). Antworten von Open Food Facts höchstens 256 kB. Ohne Play-Dienste ausgegraut.
- **`:core:designsystem`:** `vorausgefuelltFarben` – Rahmen und Beschriftung markierter Felder in der Akzentfarbe.
- **`:feature:heute`:** Eintragen nutzt `ScanLauf` ohne `PackungScanKnopf`: „Scannen“ in Erfassen und der Sofort-Start
  öffnen gleich den Strichcode-Scanner, „Nährwerttabelle fotografieren“ ist ein Nebenweg (siehe „Eintragen (Teil B)“).
  Schon der gelesene Strichcode öffnet Bestätigen mit der leeren Packung, die sich füllt, sobald Katalog bzw. Open Food
  Facts antworten: `PackungEingabe` (Name, Menge in g/ml nach der Basis, ohne Basis Chips, Werte je 100 markiert,
  Zucker, „1 Stück = … g“, Vorschau „= 359 kcal“; darunter der Knopf „Als Produkt anlegen“). „Im Katalog“ führt zu
  Bestätigen mit der Zutat, Fokus auf der Menge.
- **`:feature:zutaten`:** Editor mit Scan-Knopf im Abschnitt „Nährwerte“, Markierung endet beim Ändern; „Im Katalog“
  mit dieser Zutat → „Online abrufen“, mit einer anderen → Zusammenführen. „Neue Zutat“ mit Scan-Knopf; Packung bzw.
  Meldung gehen über `ZutatUebergabe` an den Editor.
- **`:feature:einstellungen`:** Schalter „Online-Produktsuche“ im Abschnitt „Zutaten“, wirkt sofort für alle Einstiege.
- **Tests:** Packungswerte, Repositories, Namenssuche, Ablauf, Open Food Facts (`MockEngine`), Einstellung,
  Knopf-Zustand, ViewModels und Bildschirme mit einem Fake-Scan ohne Play-Dienste; Roborazzi-Bilder vom Editor mit
  markierten Werten und von „Neue Zutat“ nach einem Scan, Vergleich in der CI.

## Fotoerkennung (`:core:erkennung`)

ADR 0017, Plan `ToDoS/foto-erkennung-plan.md`, Specs `docs/superpowers/specs/2026-11-01-foto-erkennung-phase2-design.md` (Git-Verlauf)
und `2026-11-02-foto-erkennung-phase3-4-design.md`. Alles auf dem Gerät; kein Server, kein Schema.

- **`:domain`:** `FotoAnweisung` (JSON mit Gericht auf Deutsch, Zutaten in Gramm und Nährwerten; ADR 0017, Nachtrag 2026-11-08), `ModellJson` und `FotoErkennung` (Regel 29):
  aus der Antwort wird ein freier Eintrag (Name, kcal, Makros); kein Abgleich mit Rezepten oder Zutaten.
- **Ablauf `ModellErkenner`:** Modell da, ≥ 2 GB frei, Foto verkleinert (`AndroidBildVorbereitung`, höchstens
  1024 px, `cache/erkennung/`, danach gelöscht). Auf einem eigenen Thread (`@Erkennen`) und höchstens 90 s: laden,
  eine Frage (`FotoAnweisung.GERICHT`). Abbrechen und Zeitlimit rufen `ModellSitzung.abbrechen()`; das Modell wird danach
  freigegeben. Eine Erkennung zur Zeit.
- **Laufzeit `LlamaModell`:** JNI-Hülle `src/main/cpp/foody_erkennung.cpp` über llama.cpp b12024 (statisch, nur CPU,
  6 Threads, höchstens 512 Bild-Tokens, gierig). Das Bild wird einmal gerechnet; jede Frage setzt hinter ihm neu an.
  Die gebaute `libfoody_erkennung.so` (`arm64-v8a`) liegt in `nativ/`; die CI braucht kein NDK. Neu bauen mit
  `./gradlew :core:erkennung:nativUebernehmen -Pfoody.nativ`. Ohne Bibliothek (Emulator x86_64) gibt es keine Erkennung.
- **Modelldateien `ModellDateien`:** `filesDir/modell/{sprache,bild}.gguf`, Import zweier Dateien (Bildteil am
  GGUF-Kopf `general.architecture = clip` erkannt), SHA-256 gegen die Dateien aus Phase 0, `.teil`-Dateien bis zur
  Prüfung; nicht gesynct.
- **Vorbau für die Oberfläche:** `ErkennungLauf` (Ablauf hinter dem Knopf wie `ScanLauf`: Erkennung im
  `viewModelScope`, Abbrechen, Meldungen aus `ErkennungTexte`, Bild und Kamerafoto im `SavedStateHandle`, Neustart nach
  einem Prozessende), `ModellVerwaltung` (Import per Uri, Stand, entfernen) und `ErkennungEinstellung` (an/aus je
  Gerät, `sichtbar` nur mit Modell).
- **Oberfläche:** In Eintragen › Erfassen steht der große Knopf „Foto“ neben „Scannen“, darunter „Aus der Galerie“
  (nur wenn `ErkennungEinstellung.sichtbar`, sonst „Frei eintragen“ an seiner Stelle). Ein Tipp öffnet gleich die
  Kamera; die Heute-Szenen Edo, Sage und Bayrisch und das Widget „KI-Foto“ starten sie ebenso (siehe „Eintragen
  (Teil B)“). Nach dem Foto zeigt Bestätigen das Vorschaubild, während der Erkennung einen Fortschritt mit „Abbrechen“.
  `EintragenViewModel` hält den `ErkennungLauf`; ein Vorschlag ersetzt die freien Felder und liegt als `Eingaben.foto`
  im `SavedStateHandle`, damit die Felder markiert bleiben
  (`vorausgefuelltFarben`, „Geschätzt aus dem Foto – bitte prüfen“), bis der Nutzer sie ändert. Kamerafotos liegen in
  `cache/mahlzeit/` (FileProvider aus `:core:data`). Einstellungen › „Fotoerkennung“: Schalter, Stand, Modell
  installieren/ersetzen (`OpenMultipleDocuments`) und entfernen (`Aktion.MODELL_*`).
- **Genauer (Phase 6):** `FotoGedaechtnis` merkt beim Speichern eines Eintrags aus dem Foto die gespeicherten Werte
  unter dem Namen des Modells (`filesDir/fotoerkennung/gedaechtnis.json`, höchstens 300) und hängt eine Zeile an
  `protokoll.jsonl` (Vorschlag gegen Gespeichertes, für die Abnahme). `EintragenViewModel.fotoUebernehmen` schlägt dort
  zuerst nach („Wie beim letzten Mal – bitte prüfen“). `Eingaben.foto` ist ein `FotoStand` (Modell, Basis, Herkunft,
  Gramm). Die Menge schätzt die Summe der Zutat-Gramm aus der Antwort (`FotoVorschlag.gramm`); eine neue Menge rechnet
  mit `FotoVorschlag.fuerGramm` (`:domain`) um, das Gedächtnis merkt die Gramm mit. Über den Zutatenkatalog
  wird nicht gerechnet: Selbst mit perfekter kcal-Dichte wäre der Fehler nicht kleiner, er steckt in der Menge.
- **Tests:** `ModellErkennerTest` (Fake-Modell), `ModellDateienTest`, `ErkennungLaufTest`, `ModellVerwaltungTest`,
  `FotoGedaechtnisTest`, `EintragenFotoTest`, `EintragenSeiteTest`, `EintragenScreenshotTest`
  (`eintragen_*_bestaetigen_foto`), `EinstellungenScreenTest`;
  Messung auf dem Handy mit `MessungTest` (androidTest, nur mit `-e messung an`).

## Build

AGP 9 mit eingebautem Kotlin (kein `org.jetbrains.kotlin.android`-Plugin) und neuer DSL, ohne
Kompatibilitäts-Flags in `gradle.properties`. Gradle braucht JDK 21+ (z. B. das JBR von Android Studio): Robolectric startet Android-SDK 35+ nur
unter Java 21. Der Bytecode bleibt Java 17.

**Robolectric offline:** Robolectric lädt sein Android-Jar nicht selbst nach. `android-all-instrumented` (SDK 36,
gut 200 MB) steht im Versionskatalog. Gradle lädt es mit Cache, in der CI über `setup-gradle`. Die Testläufe bekommen
`robolectric.offline=true` und den Ordner des Jars (`robolectricOffline()` in `build-logic`). Vorher lud Robolectric
es im Test selbst von Maven Central; in der CI scheiterte das oft. Beim Update von Robolectric muss
`robolectricAndroidAll` mitwandern, Dependabot hebt beide in einer Gruppe an.

**Convention-Plugins** (`build-logic/`, eingebunden über `pluginManagement { includeBuild(...) }`; der Docker-Build des
Servers lässt sie mit `FOODY_SERVER_ONLY` weg): `foody.android.application` (`:app`, `:katalog`),
`foody.android.library` (`:core:*` ohne Compose: `:core:data`, `:core:sync`, `:core:testing`) und
`foody.android.feature` (Bibliothek + Compose + Test-Abhängigkeiten samt `:core:testing`): alle `:feature:*` sowie
`:core:designsystem` und `:core:scan`. Sie setzen die
SDK-Stände aus `FoodySdk` (`compileSdk` 37.1, `minSdk` 36, `targetSdk` 37), Java 17 und `allWarningsAsErrors`.
Die Plattform 37.1 verlangt Compose Foundation 1.13 (Compose-BOM 2026.11.01, S14); die CI installiert sie mit
`sdkmanager`, lokal lädt AGP sie beim ersten Build selbst. Die
Plugins von AGP und Kotlin stehen im Root-Projekt (`apply false`); `build-logic` braucht sie nur zum Kompilieren
(`compileOnly`). Ein `:feature:x` liegt unter `android/feature/x`; das Elternprojekt `:feature` zeigt auf
`android/feature`.

## Anhang: Trigger-Regeln

Die Schemata 1–8 der v1 und ihre Änderungsliste liegen im Git-Verlauf; eingecheckt ist nur noch 9
(`android/core/data/schemas`, für den Migrationstest 9 → 10, siehe „Daten und Sync“).

Room setzt `recursive_triggers = 1`; jeder Trigger-Rumpf muss seine eigene WHEN-Bedingung falsch machen
(`MAX(jetzt, alt + 1)`). `OnConflictStrategy.REPLACE` auf Wurzeltabellen würde die Lösch-Trigger auslösen und eine
Löschung vormerken – stattdessen `@Upsert`.
