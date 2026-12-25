# Architektur

Ist-Stand je Modul. Warum etwas so ist, steht in den ADRs (`docs/adr/`), fachliche Regeln in `docs/domain-rules.md`,
Sicherheit in `docs/security.md`. Der Verlauf der Phasen liegt im Git-Verlauf (Stand V3: Tag `v3-final`).

## Überblick

| Gruppe | Module |
|---|---|
| App unter `android/` | `:app` (Hülle), `:feature:{heute, rezepte, kochen, woche, einkauf, einstellungen, zutaten}`, `:core:{data, sync, scan, erkennung, healthconnect, gesundheit, designsystem, testing}`, `:katalog`, `:baselineprofile` |
| Gemeinsam unter `shared/` | `:domain` (reines Kotlin), `:api-protocol` (Protokoll 6) |
| Server unter `server/` | `:server-sync` (Ktor + SQLite), `:server` (nur `main`, Docker-Image) |
| Build | `build-logic/` (Convention-Plugins) |

Abhängigkeiten nur nach unten: `:app` → `:feature:*` → `:core:*` → `:domain`/`:api-protocol`; `:server` →
`:server-sync` → `:api-protocol`. Der Server kennt `:domain` nicht und hat keine Fachlogik. Features kennen sich nicht; was zwei brauchen, liegt in einem `:core`-Modul
(ADR 0013). `:domain`, `:core:designsystem` und `:core:healthconnect` bleiben frei von Foodys Daten (nie `:core:data`),
damit eine zweite App sie nutzen kann (ADR 0030). Gradle-Namen sind unabhängig von den Ordnern (`modul(name, ordner)` in `settings.gradle.kts`).

**Ruhende Stile** (ADR 0024, 0025): Nur Milchglas ist wählbar. Der Code der sechs übrigen Stile liegt je Modul in
`src/stile/` (Tests in `src/testStile/`) und wird nur mit `-Pfoody.stile` gebaut; ohne den Schalter kommt
`src/ohneStile/` dazu (meldet „kein Stil“). In `:core:designsystem` bleiben das Stil-Gerüst (`FoodyStil`, `StilWerte`,
`StilTexte.kt`), die Bausteine je Stil und ihre Schriften im normalen Build, ebenso die Widget-Farben in `:app`. Neue
Arbeit zielt nur auf Milchglas.

## Muster in allen Features

- Compose-Bildschirme mit `@HiltViewModel`; jeder zeichnet einen Zustand aus `StateFlow`, Aktionen sind Methoden am
  ViewModel. Features lesen und schreiben über Repositories aus `:core:data`; Ausnahme: Eintragen und der
  Rezept-Editor lesen den Zutatenkatalog direkt (`db.zutatDao().alleFlow()`).
- Eingaben, die ein Prozessende überstehen müssen, liegen im `SavedStateHandle`.
- Bildschirmzustände laufen mit `SolangeAppOffen` (`:core:designsystem`): solange die App offen ist (`AppOffen`, gesetzt
  von `FoodyApp`) oder jemand zusieht, und noch 5 s danach; im Hintergrund ruht alles. Ausnahme: der Kochmodus.
- Speichern (Editor, Eintragen, Kochen „Fertig“) sperrt gegen Doppeltipp und schreibt in `withContext(NonCancellable)`.
- Nährwerte und kcal rechnen die Repositories mit `flowOn(rechnen)` (`@Rechnen` = `Dispatchers.Default`).
- Texte stehen im Code (ADR 0016). Eine Spalte ist höchstens 720 dp breit; ab 840 dp (`FoodyBreiten.zweispaltig`) zwei
  Spalten, zusammen höchstens 1100 dp.

## `:domain`

Reines Kotlin ohne Android, nur von der App genutzt, mit JVM-Tests (`:domain:test`).

- Mengen und Rechnen: `Units.kt` (fünf Dimensionen, `UnitConverter`, ADR 0003), `RecipeScaler`, `NutritionCalculator`,
  `Plausibilitaet` (Regel 40), `Dubletten` (Regel 49), `Produktwerte`.
- Einkauf: `GenerateShoppingListUseCase`, `ShoppingDiff`, `EinkaufsBedarf`, `RezeptAufListe`.
- Import: `MarkdownRecipeImporter`, `GermanAmounts`, `ZutatZeile` (eine Freitextzeile lesen und zurückschreiben),
  `KuechenmassNachtrag`.
- Zutaten: `IngredientCatalog` (Synonyme, „nie einkaufen“, Abteilung), `BlsSuche` (regionale Namen, Regel 32),
  `Suchrang` (Rang und Reihenfolge der Suche, Tippfehler, Ersatzwort, Regel 44; Begriff erfolgloser Suchen, Regel 45),
  `BlsDichte` (Regel 33), `StueckSchaetzung` und `StueckWort` (Gewicht und Wort eines Stücks, Regel 34, 57),
  `Packungsgroesse` (Regel 57), `Mengensatz` (Menge und Name aus „200 Gramm Skyr“, Regel 60, ADR 0031).
- Kochen: `StepIngredientMatcher`, `StepTimerParser`. Heute: `DailyPicks`. Tagebuch: `Tagebuch` (Summen, `skaliert`).
- Referenzwerte: `Referenzwerte.kt` mit `Profil` (`Geschlecht`, `Altersgruppe`) und der festen Tabelle der
  DGE/ÖGE-Referenzwerte für Erwachsene je Geschlecht und Altersgruppe (`Referenzwerte.fuer`, Regel 54, ADR 0029).
- Wochenüberblick: `Wochenueberblick.berechnen` (Regel 55) mit Tagen, Durchschnitt, Abdeckung und Vergleich je Nährstoff
  (`WochenWert`, `WertStand`); `montagVon` für alle, die mit Kalenderwochen rechnen.
- Fotoerkennung: `FotoAnweisung`, `ModellJson`, `FotoErkennung` (Antwort → freier Eintrag, Regel 29), `FotoVorschlag`.

## `:core:data`

Room als einzige Quelle; Repositories bilden Zeilen auf `:domain`-Modelle ab, Schreiben über mehrere Tabellen in
Transaktionen. Hängt per `api` an `:domain` und `:api-protocol` (Entities zeigen deren Typen).

- **Datenbank `foody.db`, Version 15** (`FoodyDatenbank`, Schemata 9–15 unter `android/core/data/schemas`).
  `baueDatenbank` registriert `MIGRATION_9_10` bis `MIGRATION_14_15` und den Callback für neue Datenbanken, nie einen
  destruktiven Fallback. 9 → 10 (Umstieg von der v1): Vorrat entfernt, `sync_state.kontoId` statt `householdId`, alle
  Trigger neu. 10 → 11: `tagebuch_eintrag.zucker` und `zuckerVollstaendig`. 11 → 12 (ADR 0026): die übrigen 21
  Nährstoffe als Spalten (`ZusatzNaehrwerte`, eingebettet) in `ingredient` und `tagebuch_eintrag`; im Katalog Art
  (Zutat/Produkt), Marke, Herkunft und BLS-Code (Regel 42, `ZutatDao.upsert` leitet Herkunft und Art ab); im Tagebuch
  Ballaststoffe, Salz, Herkunft, „geschätzt“ und Lücken; neue Tabellen `off_produkt` (gemerkte Open-Food-Facts-Produkte,
  Sync-Wurzel) und `suche_ohne_treffer` (nur lokal, weder Sync noch Sicherung). 12 → 13 (ADR 0027): Tabelle
  `mahlzeit_vorlage` (Mahlzeit-Vorlagen, Sync-Wurzel; die Positionen als JSON-Liste `VorlagePosition` in einer Spalte,
  Typwandler in `Converters`). 13 → 14 (ADR 0028): Tabelle `hc_offen(datum)` (Tage für Health Connect, nur lokal,
  weder Sync noch Sicherung; „Alle Daten löschen“ lässt sie stehen, damit Health Connect die Löschung mitbekommt) mit
  den Triggern `hc_tagebuch_eintrag_ai/au/ad`. 14 → 15 (ADR 0029): Tabelle `profil` (eine Zeile mit der ID
  `profil`: Geschlecht und Altersgruppe als Enum-Namen, Sync-Wurzel). `SyncTrigger` führt die Trigger je Fassung
  (`anlegenFassung10` für die Migration 9 → 10). Migrationstests laufen auf dem Emulator
  (`:core:data:connectedCheck`).
- **Sync-Trigger** (`SyncTrigger`): Jede lokale Änderung an `ingredient`, `recipe`, `meal_slot`, `shopping_list`,
  `shopping_item`, `tagebuch_eintrag`, `off_produkt`, `mahlzeit_vorlage`, `profil` und ihren Kindtabellen landet in derselben Transaktion in `sync_outbox`, nur bei
  `active = 1` und `applyingRemote = 0`. Room setzt `recursive_triggers = 1`: Jeder Trigger-Rumpf macht seine eigene
  WHEN-Bedingung falsch (`MAX(jetzt, alt + 1)`). Auf Wurzeltabellen `@Upsert` statt `REPLACE`, das sonst die
  Lösch-Trigger auslöst. Die Trigger `hc_tagebuch_eintrag_*` merken ohne Bedingung jeden Tag eines neuen,
  geänderten (alter und neuer Tag) oder gelöschten Eintrags in `hc_offen` vor, auch aus dem Sync; `INSERT … WHERE NOT
  EXISTS`, weil ein `OR IGNORE` im Trigger vom äußeren `ABORT` überschrieben würde. `OffeneTage` (Paket `gesundheit`)
  liest und erledigt sie; erledigt wird ein Tag nur, wenn seine Einträge noch dieselben sind wie beim Schreiben.
- **Repositories:** `HeuteRepository`, `TagebuchRepository` (Werte beim Eintragen festhalten, ADR 0007; `ausPlan`,
  `ausZutat`, `ausPackung`, `frei`, `wieAm`; alle Nährwerte, Herkunft und „geschätzt“, Regel 43), `RezeptRepository`, `RezeptImportDienst`, `KochenRepository`, `WocheRepository`,
  `EinkaufRepository` (Liste, Vorschau, Abgleich gegen den Plan, ADR 0004), `ZutatenRepository` (Katalog, Zusammenführen,
  `produktAnlegen`, `ausBls`). Speicher in den Prefs: `DarstellungSpeicher` (Modus, Farbwelt, Stilwahl),
  `TageszielSpeicher` (eigenes Ziel und mit `ziele()` das Ziel je Tag, Regel 61), `NichtGegessenSpeicher`. Paket `sanitas`
  (ADR 0032): `SanitasLeser` prüft und liest den Provider von Sanitas, `SanitasZiele` hält Schalter, Lage und die
  gemerkten Ziele. `SuchLuecken` zählt erfolglose Suchen in `suche_ohne_treffer`
  (Regel 45). `VorlagenRepository` (Paket `vorlagen`, Regel 52): Vorlage aus einer Mahlzeit anlegen (nicht
  Rechenbares als freie Position), umbenennen, löschen und in einer Transaktion eintragen (Zutaten und Rezepte über
  `TagebuchRepository.ausZutat`/`ausRezept`; `nurInLeere` für die Mahlzeitkarte). „Rückgängig“ danach über
  `TagebuchRepository.entfernen`. `ProfilRepository` (Paket `profil`, Regel 54): das Profil als `Flow<Profil>` und
  `geschlechtSetzen`/`altersgruppeSetzen` (je in einer Transaktion, die andere Angabe bleibt; dieselbe Wahl schreibt
  nichts).
- **Fotos** (`FotoAblage`, `FotoIndex`): `filesDir/recipe_images`, höchstens 1.600 px und 600 KB, JPEG 85.
  Kamerafotos über `KameraDatei` und den FileProvider `KameraFotoProvider` (`cache/kamera/`, `cache/scan/`,
  `cache/mahlzeit/`).
- **Sicherung** (`Sicherung`): ZIP mit `backup.json` (Format 6, liest auch 5, 4 und 3; übrige Nährwerte als Map nach
  `Nutrient.schluessel`, dazu `offProdukte`, seit 5 `vorlagen` und seit 6 `profil`) und `photos/`; Import ersetzt alles
  atomar (eine Sicherung vor Format 6 lässt das Profil stehen) und ist bei aktivem Sync gesperrt; `allesLoeschen()` leert die Fachtabellen und spielt den Startkatalog neu ein. Prüfungen beim
  Wiederherstellen: `docs/security.md`.
- **Startdaten und Nachträge** beim App-Start (`FoodyApp`): `StartdatenLader` (Startkatalog `Startdaten`, versioniert;
  Werte der BLS-Zeilen aus `StartdatenBls`, einem geprüften Abzug des Auszugs; überschreibt bearbeitete Felder nicht und
  zieht unveränderte, aus dem BLS übernommene Zutaten nach, Regel 50), `KuechenmasseNachtragen` (Regeln 30, 31), `BlsDichteNachtragen` (Regel 33),
  `ZuckerNachtragen` und `NaehrwerteNachtragen` (einmal je Gerät, Merker `zuckerNachgetragen` bzw. `mikrosNachgetragen`, Regel 43). `PortionenNachtrag` ordnet Markdown-Dateien über `sourceUrl` zu (aus dem
  Import-Blatt).
- **BLS-Auszug** (ADR 0018, 0026): `assets/bls/bls_4_0.tsv` mit den 28 Nährstoffen (Regel 41), erzeugt mit
  `werkzeuge/bls_auszug.py` aus der Quelldatei in `C:\Dev\Foody-Quellen\bls\`; `BlsNachschlag` lädt ihn beim ersten
  Suchen und ordnet die Spalten über die Kopfzeile zu. Nicht in Room, nicht im Sync, nicht in der Sicherung; erst ein
  Tipp macht eine Katalog-Zutat mit der Quelle „BLS 4.0 (MRI): <Name>“.
- Gemeinsame Texte ohne Oberfläche: `Texte.kt` (`wochentagKurz`, `datumKurz`).

## `:core:sync`

Sync-Client (ADR 0006, 0011), abhängig von `:core:data` und `:api-protocol`.

- **Lauf** (`SyncLauf`, einer zur Zeit unter `SyncSpeicher.laufSperre`): fehlende eigene Fotos hochladen, Outbox in
  Paketen senden (≤ 500 Datensätze, ≤ 5 MB, `413` → halbieren), Ergebnisse verbuchen (abgelehnt → `sync_problem`), alle
  Pull-Seiten holen und dann anwenden (`applyingRemote = 1`, Cursor zuletzt; lokale Änderungen mit offenem
  Outbox-Eintrag gewinnen), `410` → Voll-Abgleich, zuletzt gewünschte Fotos laden. `KtorServerZugang` über OkHttp,
  `/api/v3`, Header `X-Foody-Protocol` (`Protocol.VERSION`), Antworten begrenzt gelesen.
- **Auslöser** (`SyncAusloeser`, `SyncAuftrag`): einmaliger WorkManager-Auftrag mit Netz-Bedingung, sofort beim Öffnen
  und bei „Jetzt synchronisieren“, nach lokalen Änderungen entprellt um 5 s. Kein periodischer Sync; beim Schließen
  geht eine wartende Änderung einmal hinaus.
- **Konto** (`SyncKonto`): Adresse prüfen (`ServerAdresse.pruefen`: `https`, im Debug-Build auch `http` für `10.0.2.2`
  und `localhost`), anmelden, aktivieren mit „Zusammenführen“ oder „Ersetzen“ (behält die Zutaten), Trennen (meldet beim
  Server ab, leert die Sync-Tabellen, lokale Daten bleiben).
- **Token** (`TokenSpeicher`): Prefs `foody_sync`, AES/GCM-Schlüssel im Android Keystore; nicht entschlüsselbar →
  „Anmeldung abgelaufen“.
- Fehler stehen als feste Kennungen in `sync_state.lastError` (`offline`, `anmeldung_abgelaufen`, `app_zu_alt`,
  `server_zu_alt`, `cursor_haengt`, `speicher_voll`, `server_fehler`), nie mit Token oder Bodies.
- Tests laufen gegen den echten `:server-sync` (`TestServer`).

## `:core:scan`

Packung scannen (ADR 0008, 0013), für `:feature:heute`, `:feature:zutaten`, `:feature:einstellungen` und `:app`.

- Ablauf `PackungScan`: Strichcode (Google Code Scanner) → eigener Katalog (`ingredient.barcode`) → Open Food Facts,
  wenn erlaubt → sonst Foto der Nährwerttabelle (ML Kit Texterkennung, Parser in `NaehrwertScan`). Werte sind nur
  vorausgefüllt und markiert (Regel 26).
- `OffProduktSuche`: eigener Ktor-Client, 8 s, Antwort höchstens 256 kB; Produkt per Nummer und Namenssuche
  (`search.openfoodfacts.org`, V5). `Markensuche` (Singleton) begrenzt die Namenssuche auf 10 Anfragen je Minute und
  merkt sich die letzten Antworten. Treffer aus Open Food Facts merkt `OffProdukte` (`:core:data`, `off_produkt`,
  Regel 46). `ScanEinstellung` („Online-Produktsuche“, Standard an). `GooglePlayDienste` lädt die Module nach.
- `ScanLauf` hält den Ablauf im ViewModel, sein Zustand liegt im `SavedStateHandle`; `PackungScanKnopf` für den
  Zutateneditor. Der Werte-Typ `Packungswerte` liegt in `:core:data`.

## `:core:erkennung`

Fotoerkennung auf dem Handy (ADR 0017), ohne Server und ohne Netz.

- `ModellErkenner`: braucht das Modell und ≥ 2 GB freien Speicher, verkleinert das Foto (`cache/erkennung/`), rechnet
  auf eigenem Thread höchstens 90 s, eine Erkennung zur Zeit, gibt das Modell danach frei.
- `LlamaModell`: JNI-Hülle `src/main/cpp/foody_erkennung.cpp` über llama.cpp b12024 (statisch, nur CPU, höchstens
  512 Bild-Tokens, 600 Antwort-Tokens). Die gebaute `libfoody_erkennung.so` (`arm64-v8a`) liegt eingecheckt in `nativ/`;
  neu bauen mit `./gradlew :core:erkennung:nativUebernehmen "-Pfoody.nativ"`. Auf dem Emulator (x86_64) keine Erkennung.
- `ModellDateien`: zwei GGUF-Dateien per SAF importiert nach `filesDir/modell/`, Kopf und SHA-256 geprüft; nicht im
  Sync. `ModellVerwaltung`, `ErkennungEinstellung` (an/aus je Gerät).
- `ErkennungLauf` hält den Ablauf im ViewModel (wie `ScanLauf`); `mitHinweis` löst eine laufende Erkennung ab und fragt
  mit dem Text des Nutzers neu (`FotoAuftrag`). `FotoGedaechtnis` merkt eigene Korrekturen unter dem
  Namen des Modells (`filesDir/fotoerkennung/`, höchstens 300).

## `:core:healthconnect`

Allgemeiner Zugang zu Health Connect (ADR 0030), `androidx.health.connect:connect-client` 1.1.0. Kennt weder Foodys
Daten noch Hilt.

- `HealthConnectZugang`: schmale Schnittstelle vor dem `HealthConnectClient` (verfügbar, verlangte Erlaubnisse erteilt,
  beliebige `Record`s in Stücken zu 1.000 schreiben, eigene Datensätze einer Art in einem Zeitraum löschen);
  `HealthConnectClientZugang` ist die echte, Tests nehmen einen Ersatz.
- `erlaubnisVertrag` (Erlaubnis-Anfrage) und `erlaubnisseOeffnen` (Weg zur Rechteverwaltung). Berechtigungen und Alias
  stehen im Manifest der App.

## `:core:gesundheit`

Ernährung nach Health Connect (ADR 0028), aufgebaut auf `:core:healthconnect`. Nur Schreiben, gelesen wird nichts.

- `GesundheitZugang`: was das Tagebuch von Health Connect braucht (verfügbar, Erlaubnis „Ernährung schreiben“, Tag
  löschen, schreiben, alles löschen); `ErnaehrungZugang` setzt es über den `HealthConnectZugang` um.
- `GesundheitAbbildung`: Tag → `NutritionRecord`s über `Gesundheitsdaten` (Regel 53), Offset des Tages aus der
  Systemzone, `Metadata.manualEntry` mit Tagebuch-ID und `updatedAt`, Gerät Handy (`TYPE_PHONE`) bzw. Tablet
  (`TYPE_UNKNOWN`, Health Connect kennt keinen Tablet-Typ).
- `GesundheitSchreiber` (ein Lauf: offene Tage älter als 30 Tage verwerfen, warten, solange die letzte Änderung keine
  Minute her ist, dann je Runde alle offenen Tage löschen, alle schreiben, je Tag erledigen), `GesundheitAuftrag` (`@HiltWorker`, bis 5 Versuche, danach ein später Lauf in
  6 h) und `GesundheitPlaner` (eindeutiger Auftrag `foody-health-connect` etwa 60 s nach jedem Schreiben im Tagebuch,
  beim Start beobachtet; ein wartender wird ersetzt, hinter einen laufenden kommt einer mit `APPEND_OR_REPLACE`).
  Einträge, deren feste Uhrzeit heute noch bevorsteht, stehen vorerst mit der aktuellen Zeit da
  (`Gesundheitsdaten.zeitraeume`): Ihr Tag bleibt offen, der nächste Lauf ist direkt nach der Uhrzeit geplant und
  schreibt ihn neu. Einträge für spätere Tage warten ganz.
- `GesundheitEinstellung`: Schalter, letzter Lauf und Fehler in den Prefs `gesundheit` (nur dieses Gerät, nicht in
  Sync und Sicherung). `GesundheitSteuerung`/`GesundheitDienst` für die Einstellungen: Status, Einschalten (die letzten
  30 Tage vormerken), Ausschalten (ein laufender Auftrag läuft zu Ende), Foody-Daten löschen.

## `:core:designsystem` und `:katalog`

Einzige Quelle für das Aussehen (ADR 0012, 0015). Ohne Abhängigkeit zu `:core:data`; `:domain` nur für Anzeigetexte.

- `token/`: `Farbwelt` (acht Paletten, Standard Mango), `glasWerte` (Milchglas: Unschärfe 40 dp, Korn 0,08 hell bzw.
  0,05 dunkel), `FoodyTypografie` (Fraunces für Überschriften, Figtree für Text), `FoodyFormen.Rund` (14/23/32 dp),
  `FoodyAbstaende` (4-dp-Raster), `FoodyMasse` (Berührfläche 48 dp), `FoodyBreiten`, `MakroFarben`, `Kontrast.kt`.
- `FoodyTheme(…)` füllt Material 3 (keine Dynamic Color); Unschärfe entfällt, wenn das System Animationen abschaltet.
- `glas/`: `FoodyHintergrund`, `GlasFlaeche` (Haze), `GlasBlatt` (Bottom Sheet aller Features).
- `komponenten/`: unter anderem `Kapitelmarke` (die vier Bereiche, „Eintragen“, Zahnrad; ADR 0023), `seitenUebergang`,
  `Seitenkopf`, `RunderKnopf`, `FoodyKnopf`, `FoodyChip`, `FoodyMenue`, `Suchfeld`, `Kachel`, `Rezeptkarte`,
  `FoodyTextfeld` (Fehler, Einheit, `vorausgefuellt`: Akzentfarbe und Symbol mit der Herkunft als Beschreibung für
  TalkBack; Legende `VorausgefuelltHinweis`), `Naehrwertbalken`, `Zucker.kt`, `FoodyFrage`, `VerwerfenFrage`,
  `FoodyDatumWahl` (Kalender), `Naehrstoffnamen.kt`,
  `Zahltexte.kt` (`kcalText`, „1.234 kcal“), `Herkunftsnamen.kt` (Wörter für Art, Marke und Herkunft, Lizenz von Open
  Food Facts; für Eintragen, Katalog und Einstellungen).
- `stil/`: Gerüst der ruhenden Stile, siehe oben.
- **Kontrast:** WCAG 2.2 AA gilt ohne Unschärfe gegen die ungünstigste Stelle des Verlaufs; `KontrastTest` rechnet jedes
  Farbpaar für jede Farbwelt hell und dunkel nach. Fehlertext (`colorScheme.error`) kommt aus `StilWerte.fehler`, je
  Farbwelt angeglichen; die ruhenden Stile behalten das Rot von Material.
- `:katalog`: kleine App mit allen Komponenten, nie ausgeliefert; ihre Referenzbilder liegen in
  `android/katalog/src/test/screenshots/` (32 in Milchglas; die 44 Bilder `stil_*` prüfen Tests in `src/testStile/`,
  also nur mit `-Pfoody.stile`).

## `:core:testing`

Nur für Tests, jedes Feature bekommt es als `testImplementation` (ADR 0014): `ViewModelHalter` (in `@After` erst
`schliessen()`, dann `db.close()`), `SavedStateHandle.nachProzessende()` (Werte und `saveable`-Zustände einmal durch
ein Parcel), `SemanticsNode.ansage()` (was TalkBack liest, aus dem echten `AccessibilityNodeInfo` statt dem
Semantikbaum), `FoodyBildvergleich` (Referenzbilder in halber Auflösung).

## `:app`

Hülle mit Hilt, Navigation, Deep Links und Widgets. Varianten „Foody“ (`de.foody.app`), „Foody Debug“ (`.debug`) und
„Foody Vorschau“ (`.vorschau`, R8 wie ein Release); siehe `docs/installation.md`.

- `FoodyApp`: `HiltWorkerFactory`, beim Start `SyncAusloeser.beimStart()` und `GesundheitPlaner.beimStart()`, Startdaten und Nachträge, `ruhendeStileAus`
  (ein gespeicherter ruhender Stil wird Milchglas); `AppOffen`, Sync und `SanitasZiele.anstossen()` beim Wechsel in den Vordergrund.
- `MainActivity` (`singleTask`): Links aus `onNewIntent` gehen über `LinkEingang` an `deepLinkOeffnen`
  (`launchSingleTop`, nicht `handleDeepLink`, das ungespeicherte Eingaben verwürfe).
- **Navigation** (`navigation/`, typisierte Routen in `Ziele.kt`): Die Wurzel `Heute` trägt `Hauptseiten`, einen
  `HorizontalPager` mit Heute · Rezepte · Woche · Einkauf (ADR 0023); die Seite liegt im `SavedStateHandle`. Oben die
  `Kapitelmarke`. Details (`RezeptDetail`, `RezeptNeu`, `RezeptBearbeiten`, `Kochen`, `EinkaufListe`, `TagebuchTag`, `TagebuchWoche`,
  `Eintragen`, `Einstellungen`, `ServerVerbinden`, `HealthConnectDatenschutz`, `Zutaten`, `Zutat`, `WochePlanen`) liegen
  im `FoodyNavHost` darüber.
  Normale Tipps öffnen über `oeffnen` (nur von einer Seite im Zustand RESUMED, gegen Doppeltipp).
- **Deep Links** (`foody://`): `rezept/{id}`, `einkauf/{listeId}`, `kochen/{rezeptId}?portionen={n}`,
  `tagebuch/{datum}`, `woche`, dazu für Widgets `scannen`, `foto`, `eintragen` (`WidgetStart`, öffnen Eintragen über
  Heute; beim Kaltstart mit `scannen` oder `foto` bleibt Heute verdeckt). Health Connect öffnet über den
  `activity-alias` `.HealthConnectDatenschutz` mit der Aktion `VIEW_PERMISSION_USAGE` die Datenschutz-Seite.
- **Widgets** (`widget/`, `AppWidgetProvider` mit `RemoteViews`): „Scannen“ und „KI-Foto“ (`KnopfWidget`), „Einkauf“,
  „Schnell eintragen“, „Heute“, „Kalorien“ (Rest des Ziels und Eiweiß), „Woche“. `WidgetDatenQuelle` liest über die Repositories,
  `WidgetBeobachter` aktualisiert, solange der Prozess lebt; sonst das System alle 30 Minuten. Milchglas-Widgets nehmen
  die gewählte Farbwelt; jedes Bild enthält hell und dunkel, der Launcher setzt das passende ein (`frischeHuelle`,
  `layout-night`). Ring, Balken und Marken sind Bitmaps (`WidgetBilder`). Vorschaubilder in
  `res/drawable-nodpi/widget_vorschau_*.png` sind die Referenzbilder aus `WidgetBildTest`.
- `:baselineprofile`: Generator des Baseline-Profils (eingecheckt unter
  `android/app/src/release/generated/baselineProfiles/`) und `ReleaseStartTest`, der Kurztest der R8-Variante in der CI.

## `:feature:heute`

Heute, Tagebuch und Eintragen.

- **Heute** (`HeuteViewModel`, minütlicher `Zeitgeber`): nächste Mahlzeit nach Zeitfenstern, Inspiration per
  `DailyPicks` nur ohne Plan, Tagebuch des Tages mit Vorschlägen „Gegessen?“ („Nein“ blendet den Vorschlag für den Tag
  aus), Bilanz mit `Naehrwertbalken` und `Zuckerzeile` (Regel 36), unter dem Tagebuch `EintragenKnoepfe` (V6:
  „Eintragen“, „Scannen“, „Foto“ bzw. ohne Fotoerkennung „Nährwerte“ für die Nährwerttabelle), offener Einkauf. Ab 840 dp zwei Spalten
  (`HeuteZweiSpalten`): links Heute, rechts der Tag wie in „Alle Einträge“.
- **Tagebuch** (`tagebuch/`): „Alle Einträge“ (`TagebuchTagRoute`, Blättern, Datumsauswahl, Ändern, Löschen mit
  „Rückgängig“; `TagSteuerung` gemeinsam mit Tablet-Heute), Uhrzeiten (Regel 35), unter jedem Eintrag Herkunft und
  Menge (`herkunftZeile`), Makro-Summen mit „mind.“ (`MakroUntergrenzen`, Regel 43), an leeren Mahlzeiten „Wie gestern“
  und ihre Vorlagen (Regeln 51 und 52, mit „Rückgängig“), Menü ⋮ „Als Vorlage speichern“; Vorlagen auch in Erfassen.
  „Wie gestern“ und die Vorlagen schreiben im `viewModelScope` von `TagebuchTagViewModel` zu Ende (Drehen bricht nichts
  ab) und melden das Ergebnis über `meldungen`; `TagSteuerung` zeigt es als Snackbar.
- **Wochenüberblick** (`tagebuch/Wochenueberblick*`, Regel 55): eigene Seite hinter dem Knopf unter der Tagesleiste (auf
  dem Tablet über „Alle Einträge“). `WochenueberblickViewModel` hält die Woche im `SavedStateHandle` und verbindet
  `TagebuchRepository.zwischen`, die Ziele je Tag und Profil. Karten: Tage, Durchschnitt, Vitamine und Mineralstoffe, Weitere;
  ab 840 dp zwei Spalten. Texte und Sätze für den Bildschirmleser in `WochenueberblickTexte.kt`. Ohne vollständiges
  Profil nur Mengen, mit Knopf in die Einstellungen (Callback, Navigation in `:app`). „Heute“ kommt aus dem `Zeitgeber`
  und wechselt um Mitternacht. Ein Tipp auf einen Tag legt ihn über den Überblick (`zumTagebuchTag`), „Zurück“ führt wieder
  zu dessen Woche; aus dem Tag neu geöffnet, ersetzt der Überblick den alten im Stapel (`zumWochenueberblick`).
- **Eintragen** (ADR 0021, Ziel `Eintragen(datum, mahlzeit?, sofort?, auftrag)`; nur ein neuer `auftrag` setzt die
  Eingaben zurück): `EintragenViewModel` mit zwei Schritten.
  - Erfassen: „Foto“ (ohne Modell „Frei eintragen“) und „Scannen“, mit Modell „Aus der Galerie“, „Nährwerttabelle“,
    Suche über Geplantes, Rezepte und „Lebensmittel“ (Katalog, BLS und Open Food Facts gemeinsam nach Rang,
    `Lebensmittelsuche.kt`, Regel 44, 46; die Markensuche nach Tipp-Pause) und „Zuletzt & oft“, das beim Tippen
    mitfiltert (Regel 38). Feld und Zeilen (`Suchfeld`, `TrefferZeile`) wie im Zutatenkatalog, „Nicht dabei? Frei
    eintragen“ gleich darunter. Die Suche hat beim Öffnen den Fokus; gewählte Zutaten und Packungen starten mit der Menge
    vom letzten Mal (`TagebuchRepository.letzteMengen`, Regel 47) oder der aus einem Satz in der Suche (Regel 60; gesucht
    wird überall nur `Eingaben.suchname`).
    Erfolglose Suchen zählt `SuchLuecken` (Regel 45).
  - Bestätigen: je nach Quelle Portionen, Menge mit Einheit, Packung (`PackungEingabe`), Foto oder freie Felder mit
    Hinweisen bei unplausiblen Werten (Regel 40, Texte in `:core:data` `WerteHinweise`); darunter die Mahlzeit als
    Pillen (`MahlzeitZeile`), auf den freien Wegen „Als Produkt anlegen“ (Regel 37, legt ein Produkt im Katalog an) mit „Gibt es
    schon“ (Regel 49), fest unten „Eintragen“. Fallen Werte auf, fragen beide Knöpfe erst nach (`wertePruefung`).
  - Sofort-Start (`SofortStart.FOTO`, `SCANNEN`, `TABELLE`) aus Heute und Widgets: Kamera, Scanner bzw. Kamera für
    die Nährwerttabelle gleich beim Öffnen (Scanner und Tabelle nur mit Play-Diensten); während das Tabellenfoto
    ausgewertet wird, ein Fortschritt. Die Launcher hängen an der Seite (`rememberAufnahme`), Eingaben und
    Kamera-Anfrage liegen im `SavedStateHandle`. Eine Packung ohne Namen bekommt einen Vorschlag (Regel 48).
- Tests: ViewModel-, Bildschirm- und Navigationstests, Referenzbilder unter `src/test/screenshots/`.

## Übrige Features

- **`:feature:rezepte`:** Liste (Suche über Name, Tags und Zutaten; Filter-Chips; Sortierung), Detail (Portionen
  skalieren, Nährwerte je Portion und gesamt, Archivieren, Duplizieren, „Auf die Einkaufsliste“, „In die Woche“),
  Editor (Zutaten als Freitext je Zeile über `ZutatZeile`, Foto per Photo Picker oder Kamera, „Änderungen
  verwerfen?“), Import-Blatt (Markdown, einzelne Dateien oder Ordner über SAF, höchstens 1 MiB je Datei, vorhandene
  Quellen übersprungen; geöffnet aus den Einstellungen über `:app`). Ab 840 dp Liste und Detail nebeneinander.
- **`:feature:kochen`:** ein Schritt je Seite mit Teilmengen (`kochSchritte`), Sitzung 12 Stunden fortsetzbar
  (`KochSitzungSpeicher`), Fertig-Blatt mit Foto und „Rezept anpassen“, `gekochtMarkieren` am Plan-Eintrag. Timer
  (`timer/`): `KochTimerSpeicher`, Vordergrunddienst `KochTimerDienst` (`specialUse`, Wakelock bis kurz nach dem nächsten
  Ende), Meldung öffnet `foody://kochen/…`. Der Bildschirm bleibt an.
- **`:feature:woche`:** Wochenansicht mit kcal und Makros je Tag, „Ø kcal/Tag“ (Regel 25), Mahlzeit hinzufügen,
  verschieben, umbenennen, entfernen mit „Rückgängig“, „Leere Tage füllen“ (Regel 23). Ab 840 dp zwei Spalten.
- **`:feature:einkauf`:** aktuelle Liste (zuletzt angelegte) mit Kacheln je Abteilung, Antippen = gekauft, Langdruck =
  Details; Vorschau beim Anlegen aus dem Plan (höchstens 28 Tage), „Mit Plan abgleichen“ (ADR 0004, Regel 10),
  frühere Listen. Abgewählte Plan-Artikel merkt `IgnorierteSchluessel` je Liste lokal.
- **`:feature:einstellungen`:** Konto und Sync („Server verbinden“, ab Android 17 vorher die Erlaubnis fürs Heimnetz,
  `Heimnetz.kt`), Darstellung (Modus, Farbwelt), Tagesziel mit Zucker-Richtwert und dem Schalter
  „Tagesziel aus Sanitas“ (`SanitasAnzeige`, ADR 0032), „Für die Referenzwerte (DGE)“
  (Geschlecht und Altersgruppe als Chips, synchronisiert; `ReferenzwerteAbschnitt`, ADR 0029), Zutaten (Katalog, Online-Produktsuche,
  BLS-Quellenangabe), Fotoerkennung (Modell importieren), Health Connect (Schalter mit Erlaubnis-Anfrage, Status,
  Erklärung, Foody-Daten löschen; ADR 0028), Rezepte (Markdown importieren), Mahlzeit-Vorlagen
  (umbenennen, löschen; Regel 52), Sicherung, Tagebuch als CSV-Tabelle (`TabelleAbschnitt`, Regel 59), Daten
  (erfolglose Suchen mit „Liste leeren“, Regel 45; alles löschen),
  Hinweise. Wiederherstellen und Löschen sind bei verbundenem
  Sync gesperrt.
- **`:feature:zutaten`:** Zutatenkatalog (aus den Einstellungen): Liste mit Filtern, Editor mit Scan-Knopf (speichert
  nur geänderte Felder; fallen geänderte Nährwerte auf, erst nach Rückfrage, Regel 40), Zusammenführen, „Namen
  vereinheitlichen“. Beide nennen Art, Marke und Herkunft (Regel 42): die Liste in der Nebenzeile (`katalogZeile`), der
  Editor über dem Feld „Quelle“, und zwar so, wie „Speichern“ sie ablegt (`angabenNach` in `:core:data`).

## Server (`:server-sync`, `:server`)

Ktor + SQLite, Routen unter `/api/v3` (nur `GET /health` liegt außerhalb), Header `X-Foody-Protocol` (`Protocol.VERSION = 6` in `:api-protocol`, auch das Minimum; 5 bringt `mahlzeit_vorlage`, ADR 0027, 6 das `profil`, ADR 0029); ein
älterer Header ergibt `409 protocol_too_old`, ein neuerer `409 server_too_old`. Betrieb und Update: `server/README.md`.

- **Konten:** ein Konto je Person (ADR 0011), angelegt nur mit `foody-admin konto-anlegen` oder beim ersten Start aus
  `FOODY_ADMIN_USER`/`FOODY_ADMIN_PASSWORD`; keine Registrierung, keine Haushalte. Jedes Gerät hat ein eigenes Token.
- **Routen:** `POST /auth/login`, `/auth/abmelden`, `/auth/password`, `POST /sync/push`, `GET /sync/pull`,
  `POST /photos/missing`, `PUT`/`GET /photos/{sha256}`.
- **Sync:** speichert Datensätze je Konto mit steigender Revision; Last-Writer-Wins je Datensatz, Einkaufseinträge
  feldweise (`checked` nach `checkedChangedAt`); Payloads prüft `PayloadValidator` aus `:api-protocol`.
- **Datenbank:** `Migrations.apply` beim Start, Stand in `PRAGMA user_version`, vorher eine Sicherung per `VACUUM INTO`.
  Die Kompaktierung entfernt Löschmarkierungen nach 90 Tagen und unbenutzte Fotos nach 30 Tagen.
- **Fotos:** `<FOODY_PHOTO_DIR>/<Konto-ID>/<sha256>.jpg`.
- **Admin-Befehle** (`foody-admin`): `konto-anlegen`, `konto-loeschen`, `reset-password`, `geraete`,
  `abmelden-ungenutzt <tage>`, `backup <zieldatei>`, `pruefen <datei>`, `wiederhergestellt`, `compact`.
- Änderungen unter `shared/api-protocol/` oder `server/` heißen: Server neu bauen.

## Build und Tests

- AGP 9 mit eingebautem Kotlin, Gradle 9, JDK 21+ zum Bauen (Robolectric), Bytecode Java 17, `allWarningsAsErrors`.
  SDK-Stände in `FoodySdk` (`compileSdk` 37.1, `minSdk` 36, `targetSdk` 37).
- Convention-Plugins in `build-logic/`: `foody.android.application` (`:app`, `:katalog`), `foody.android.library`
  (`:core:*` ohne Compose), `foody.android.feature` (Bibliothek mit Compose und Test-Abhängigkeiten; alle Features,
  `:core:designsystem`, `:core:scan`), `foody.android.test` (`:baselineprofile`). `stilQuellen()` hängt `src/stile/` bzw. `src/ohneStile/` an.
- Robolectric läuft offline: `android-all-instrumented` kommt über den Versionskatalog (`robolectricOffline()`).
- Bildvergleich mit Roborazzi: Referenzbilder je Modul unter `src/test/screenshots/`, geprüft mit
  `verifyRoborazziDebug`, neu aufgenommen mit `recordRoborazziDebug`. Die CI vergleicht in einem Lauf mit
  `check "-Proborazzi.test.verify=true"`.
- Stil: ktlint (`ktlintPruefen`, Regeln in `.editorconfig`).
- CI (`.github/workflows/ci.yml`): `check`, ktlint, Bildvergleich, R8-Kurztest auf dem Emulator, Server-Tests und
  Docker-Image.
