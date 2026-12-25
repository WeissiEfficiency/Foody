# Aufräumliste

Ein Hinweis, keine vollständige Liste: Am Ende jedes Projekts kommt hier hinzu, was neu ist, was dadurch
wahrscheinlich veraltet, was offen blieb und was beim nächsten Mal zu bedenken ist. Beim Aufräumen ist sie der
Ausgangspunkt: Was sie nennt, wird geprüft, ob es noch stimmt; was dabei sonst auffällt, kommt dazu. Erledigtes
wandert mit Datum und PR nach unten.

Art: **neu** (bleibt, nur zur Orientierung) · **veraltet** (wahrscheinlich überholt, prüfen) · **entfernbar** (kann
weg, sobald die Bedingung erfüllt ist) · **bedenken** (offen geblieben oder beim nächsten Anfassen mitdenken).

## Offen

| Art | Was | Wo | Wann / Bedingung | Projekt |
|---|---|---|---|---|
| neu | Tagesziel aus Sanitas (Regel 61, ADR 0032): `Tagesziele`/`Wochenziel` (`:domain`), Paket `sanitas` mit `SanitasLeser` und `SanitasZiele`, `TageszielSpeicher.ziele()`, `SanitasAnzeige` | `:domain`, `:core:data`, `:feature:einstellungen`, Manifest | – | 4.4.0 |
| bedenken | `SanitasLage.VERALTET` meint Sanitas 0.1.0 ohne Provider; mit dem echten Sanitas ist das Lesen noch nicht geprüft | `SanitasLeser`, `SanitasTexte.VERALTET` | Mit Sanitas 0.2.0 auf dem Handy prüfen | 4.4.0 |
| bedenken | Sanitas wird nur beim Öffnen und vor dem Zeichnen der Widgets gelesen, kein `ContentObserver` | `SanitasZiele.anstossen` | Wenn ein geändertes Ziel im Alltag zu spät ankommt | 4.4.0 |
| neu | Frühe Einträge gleich nach Health Connect: `Gesundheitsdaten.zeitraeume` (vorläufige Zeit), `ruhigAb` (erste Minute) | `:domain`, `:core:gesundheit` | – | 4.4.0 |
| neu | Eintrag per Satz (Regel 60): `Mengensatz`, `Eingaben.gesagt`/`suchname`/`mengeOffen`, `gesagteMenge`, `gesagtePackungsmenge` | `:domain`, `:feature:heute` | – | V25 |
| bedenken | Produkte von Open Food Facts lassen sich nur in g oder ml eintragen, „zwei Becher“ braucht dort eine Menge von Hand | `gesagtePackungsmenge`, `PackungEingabe` | Wenn es im Alltag stört | V25 |
| neu | Tagebuch als CSV-Tabelle (Regel 59): `TagebuchCsv`, `TabelleAbschnitt`, `TagebuchDao.zeitspanne`/`anzahlZwischen`; `FoodyDatumWahl` und `Naehrstoffnamen.kt` aus `:feature:heute` ins Designsystem | `:domain`, `:core:data`, `:core:designsystem`, `:feature:einstellungen` | – | V26 |
| bedenken | „Sicherung erstellen“ öffnet die Datei mit „w“, die Tabelle mit „wt“. „w“ kürzt eine vorhandene Datei nicht bei jedem Speicheranbieter; überschreibt man eine größere alte Sicherung, könnten Reste am Ende stehen | `EinstellungenViewModel.sicherungErstellen` | Auf dem Handy mit OpenCloud prüfen, dann „wt“ | V26 |
| neu | Hinweis zum Teller-Foto (Regel 29): `FotoAuftrag`, `FotoAnweisung.fuer`/`bereinigt`, `ErkennungLauf.mitHinweis`, `eigeneMenge` | `:domain`, `:core:erkennung`, `:feature:heute` | – | Foto-Hinweis |
| entfernbar | Mindestversionen für Bauwerkzeuge (`werkzeugMindest`, `guavaWerkzeuge`, `wire`, Regel `WerkzeugMindestversionen`) | `gradle/libs.versions.toml`, `build.gradle.kts`, `build-logic/`, `:baselineprofile` | Wenn das Android-Gradle-Plugin 9.6, ktlint und `androidx.benchmark` selbst neuere Versionen mitbringen | A20–A23 |
| neu | Eintragen mit Packung und Einheiten (Regeln 56, 57): `Packungsgroesse`, `StueckSchaetzung.wort`; Kategorien als Einkaufsabteilungen (Regel 58): `ShoppingCatalog.kategorie`, `lebensmittel` | `:domain`, `:feature:heute`, `:feature:zutaten` | – | V18, V19, V23 |
| bedenken | „Ritter Sport Joghurt“ heißt beim Eintragen „Becher“; die Abteilung nach Stichwort (`guessCategory`) ist grob | `StueckSchaetzung.kt`, `IngredientCatalog.kt` | Wenn es im Alltag stört | V19, V23 |
| neu | Gemeinsame Bausteine (V13, ADR 0030): `:core:healthconnect` (`HealthConnectZugang`, `erlaubnisVertrag`, `erlaubnisseOeffnen`); `:core:gesundheit` baut mit `ErnaehrungZugang` darauf auf. Dass die Bausteine ohne `:core:data` bleiben, prüft nur das Review | `:core:healthconnect`, `:core:gesundheit`, `:feature:einstellungen` | – | V13 |
| neu | Wochenüberblick (V12 Teil B, Regel 55): `Wochenueberblick.kt`, `Naehrwerte.wert`/`kennt`, `montagVon` (aus `:feature:woche` nach `:domain`), `TagebuchDao.zwischen`, Seite `Wochenueberblick*` mit Route `TagebuchWoche` | `:domain`, `:core:data`, `:feature:heute`, `:app` | – | V12 |
| neu | Profil für Referenzwerte (V12 Teil A, ADR 0029): `Referenzwerte.kt` (Regel 54), Tabelle `profil` (Datenbank 15), `ProfilRepository`, Datensatz-Art `profil` (Protokoll 6), Sicherung Format 6, `ReferenzwerteAbschnitt` in den Einstellungen | `:domain`, `:core:data`, `:api-protocol`, `:feature:einstellungen` | – | V12 |
| bedenken | Die Referenzwerte stehen fest im Code (DGE/ÖGE, 3. Auflage 2025, gelesen 22.12.2026); ändert die DGE einen Wert, zieht Foody ihn nicht nach | `Referenzwerte.kt` | Bei einer neuen Auflage | V12 |
| neu | Health Connect (V11, ADR 0028): `:core:gesundheit`, `hc_offen` mit Triggern `hc_tagebuch_eintrag_*`, `OffeneTage`, `Gesundheitsdaten` (Regel 53), Abschnitt und Datenschutz-Seite in `:feature:einstellungen`, Alias im Manifest | `:core:gesundheit`, `:core:data`, `:domain`, `:feature:einstellungen`, `:app` | – | V11 |
| bedenken | Health Connect lehnt Zeiten in der Zukunft ab; Tage, deren Einträge ihre feste Uhrzeit noch vor sich haben, bleiben in `hc_offen` (`GesundheitPlaner.warten`). Bei jeder neuen Datenart für die Sport-App mitdenken | `:core:gesundheit` | – | V16 |
| bedenken | Mit den echten V3-Daten nicht verglichen (Entscheidung 22.12.): Update und Sicherung im Format 3 sind nur mit einem Testbestand geprüft | Handy, Tablet | Beim Umstieg: vorher Sicherung machen, danach Rezepte, Tagebuch und Plan ansehen | V16 |
| neu | Fehlerfarbe je Farbwelt (`StilWerte.fehler`), vorausgefüllte Felder (`FoodyTextfeld.vorausgefuellt`, `VorausgefuelltHinweis`), `Modifier.meldung()`, `FoodyChip.rolle`, `SemanticsNode.ansage()` für Tests | `:core:designsystem`, `:core:testing`, `:feature:heute`, `:feature:zutaten` | – | V15 |
| bedenken | Der Gerätewechsel von Android nimmt die Prefs `gesundheit` mit (Schalter an), nicht aber die Erlaubnis: Das neue Gerät zeigt „Erlaubnis fehlt“, bis man sie erteilt | `data_extraction_rules.xml` | Wenn es stört: `gesundheit.xml` beim Gerätewechsel ausnehmen | V11 |
| neu | „Als Produkt anlegen“: `ProduktKnopf`, `Produktwerte.je100`, `ZutatenRepository.produktAnlegen`, Foto in Gramm (`FotoVorschlag.fuerGramm`) | `:feature:heute`, `:domain`, `:core:data` | – | Produkt anlegen (#403–#409) |
| neu | Erlaubnis „Lokales Netzwerk“ (Android 17): `Heimnetz.kt`, Hinweis in „Server verbinden“ | `:feature:einstellungen`, `AndroidManifest.xml` | – | Heimnetz |
| bedenken | Ein schon verbundenes Gerät ohne Erlaubnis zeigt den Hinweis nur in „Server verbinden“; Heute meldet nur „Sync wartet“ | `Heimnetz.kt`, Sync-Anzeige auf Heute | Wenn es im Alltag stört: Hinweis auch auf Heute | Heimnetz |
| bedenken | Kein Emulator mit Android 17 (API 37) eingerichtet; die Erlaubnis ist in Robolectric (API 36) und am 2026-12-05 auf dem Handy (Android 17, 3.12.2) geprüft | AVD | Beim nächsten SDK-Update ein API-37-Image anlegen | Heimnetz |
| neu | „Zuletzt“ beim Erfassen: `TagebuchDao.juengste`, `zuletzt(...)`, `EintragenViewModel.zuletztWaehlen` | `:core:data`, `:feature:heute` | – | Zuletzt eingetragen |
| bedenken | „Zuletzt“ ohne Häufigkeit, Anheften oder Entfernen; erst ergänzen, wenn es im Alltag fehlt | `Zuletzt.kt` | Nach ein paar Wochen Nutzung fragen | Zuletzt eingetragen |
| veraltet | Alte Gedächtnis-Einträge ohne `gramm` werden noch gelesen | `FotoGedaechtnis.kt` (Lesen von `gramm`) | Kann bleiben (eine Zeile); weg, wenn das Gedächtnis einmal neu angelegt wird | Produkt anlegen |
| neu | Freie Einträge mit Menge (Regel 39): `ausPackung`/`frei(mengeG)` halten Menge und Einheit, Ändern rechnet um (`FreiWerteText`) | `:core:data`, `:feature:heute` | – | Eintragen prüfen |
| neu | Werte prüfen (Regel 40, V9): `Plausibilitaet`, `Pruefwerte`, `Auffaelligkeit` (`:domain`), `WerteHinweise` (`:core:data`), `werteHinweise`, `wertePruefung`, `produktFehlt`, `anlegenMeldung`; Editor `EditorEreignis.WerteAuffaellig` | `:domain`, `:core:data`, `:feature:heute`, `:feature:zutaten` | – | P8 |
| bedenken | Toleranzen der Werteprüfung (15 % / 1 kcal, Gewicht +2 %, gesättigte +0,05 g, Salz 0,05 g) sind gesetzt, nicht im Alltag erprobt; Getränke und Obst mit Fruchtsäuren (BLS-Johannisbeere 39 gegen 32 kcal) fallen auf, wenn man ihre Werte tippt | `Plausibilitaet.kt` | Wenn die Rückfrage im Alltag zu oft oder zu selten kommt | P8 |
| bedenken | Nicht geprüft (Entscheidung 18.12.): „Ändern“ freier Einträge im Tagebuch und Zusammenführen im Editor mit ungespeicherten Werten | `TagebuchTagViewModel`, `ZutatEditorViewModel.zusammenfuehren` | Wenn falsche Werte darüber hineinkommen | P8 |
| neu | Startdaten 12: `StartdatenBls` (aus `bls_4_0.tsv` abgeschrieben, `StartdatenTest` vergleicht), `Startdaten.SPUREN`, `StartdatenLader.nachziehen`/`blsNachziehen`, `Tagebuch.weitereErgaenzt`, Merker `mikrosNachgetragen` | `:core:data`, `:domain` | – | E4 Startdaten |
| bedenken | Entenbrust, Ciabatta, Brot, Pflanzenöl, Vanillesaucenpulver ohne amtlichen Wert (keine Mikros); NEVO/Frida/CIQUAL nur als Download | `Startdaten.kt` („ohne BLS“) | Wenn ein amtlicher Wert auftaucht | E4 Startdaten |
| bedenken | „Oliven“ und „Grüne Oliven“ zeigen auf denselben BLS-Eintrag (Nutzerwunsch: Sorten); Hähnchenkeule ohne Niacin und Jod (USDA) | `Startdaten.kt` | Wenn es in der Suche stört | E4 Startdaten |
| entfernbar | Alter Merker `naehrwerteNachgetragen` liegt noch in den Prefs der Geräte | Prefs `foody` | Harmlos; weg, wenn die Prefs einmal aufgeräumt werden | E4 Startdaten |
| neu | Keine Dubletten (Regel 49): `Dubletten` (`:domain`), `dublette`, `DubletteZeile`, `EintragenViewModel.dubletteNehmen`; Startdaten v11 (Regel 50): `Startdaten.startquellen`, `fruehesStueckgewicht` | `:domain`, `:feature:heute`, `:core:data` | – | P8 |
| veraltet | `Plausibilitaet.mehrAlsHundert` und `kcalPasstNicht` braucht die App nicht mehr (`pruefen` deckt beides); sie bleiben, weil die Prüf-Tests in `C:\Dev\Foody-Pruefung` sie aufrufen | `Plausibilitaet.kt` | Mit den Prüf-Tests umstellen und löschen | P8 |
| veraltet | `FRUEHERE_QUELLEN` und `FRUEHERE_STUECKGEWICHTE` braucht nur, wer noch Startdaten-Version 10 hat | `Startdaten.kt` | Nach einigen Monaten löschen (beide Geräte auf v11) | P8 |
| bedenken | Die frühere Lesung „Eiweiß 0,88“ ließ sich ohne ML-Kit-Ausgabe nicht nachstellen; behoben ist die versetzte Zeilenzuordnung (Eiweiß 0,9 = Salz). Liest ein Etikett weiter falsch: Foto plus ML-Kit-Zeilen sichern | `NaehrwertScan` | Wenn es wieder vorkommt | Etikett gewölbt |
| bedenken | Ältere freie Einträge haben keine Menge; Nachtragen geht nicht (die Menge ist nirgends gespeichert) | Tagebuch | – | Eintragen prüfen |
| neu | Stile ruhen (ADR 0024): `FoodyStil.Waehlbar`, `ruhendeStileAus` (`StileRuhen.kt`, Aufruf in `FoodyApp`), keine Stilwahl in Darstellung | `:core:designsystem`, `:app`, `:feature:einstellungen` | – | Stile ruhen |
| neu | Ruhende Stile abgeschaltet (ADR 0025): Szenen in `src/stile/`, Tests in `src/testStile/`, Stubs in `src/ohneStile/`; gebaut nur mit `-Pfoody.stile`; `GEBAUTE_STILE` für Tests „in allen Stilen“ | `:feature:*`, `:app` (`SeitenStil`), `build-logic` (`stilQuellen`) | – | A13 |
| bedenken | Nicht hinter dem Schalter: Bausteine je Stil (`designsystem/stil/<stil>/`), `StilBausteine`, `StilFelder`, Weichen in Komponenten und Theme, 22 Schriften, Widget-Farben, `:katalog`; Kachel-Tests der Stilwahl sind `@Ignore` | `:core:designsystem`, `:app/widget`, `:katalog` | Bleibt bewusst (Entscheidung 16.12.2026); abschalten nach dem Muster aus ADR 0025, wenn es stört | A13 |
| bedenken | Mit `-Pfoody.stile` muss alles neu kompiliert werden (der Schalter ist Eingabe der Kotlin-Tasks, sonst blieben alte Klassen aus dem Build-Cache liegen) | `build-logic/FoodyAndroid.kt` | – | A13 |
| veraltet | Baseline-Profil nennt noch `GrosseSchriftKt` (seit A2 gelöscht); schadet nicht | `app/src/release/generated/baselineProfiles/` | Beim nächsten Erzeugen des Profils | A2 |
| bedenken | Neue Bildschirme werden nur in Milchglas gebaut; die ruhenden Stile haben dort dann Lücken | alle Features | Beim Wiederaufnehmen nachziehen | Stile ruhen |
| bedenken | `:core:data` ist gewachsen (6.640 Zeilen, beobachtet ab 6.250): die Sicherung als `:core:sicherung` abtrennen. Jede Änderung dort baut alle Features neu | `:core:data` | Wenn der Check spürbar langsamer wird (heute rund 2 Minuten) | Aufräumplan E6/O3 |
| bedenken | Fotoerkennung: Gerichtnamen eintragen, sobald das Modell ihn geschrieben hat (Median 34 s); Modell nach einer Erkennung kurz geladen lassen (hält rund 3,7 GB) | `foody_erkennung.cpp`, `:core:erkennung` | Nur auf Wunsch, vorher auf dem Handy messen (V28 hat nur die Modelle geprüft) | Aufräumplan O1/O2 |
| bedenken | Fotoerkennung: Adapter mit rund 100 eigenen Fotos und den Werten aus `protokoll.jsonl` nachtrainieren. Ohne diesen Plan ist das Protokoll (Vorschlag gegen Gespeichertes, nur auf dem Handy) entbehrlich, die Abnahme ist durch | `FotoGedaechtnis.protokollieren` | Nur auf Wunsch; sonst das Protokoll beim nächsten Anfassen streichen | A19 |
| bedenken | `libfoody_erkennung.so` in der CI nachbauen und mit der eingecheckten vergleichen (Restrisiko in `docs/security.md`) | CI, `:core:erkennung` | Vorher klären, ob der Bau bitgenau wiederholbar ist | Aufräumplan O4 |
| bedenken | `EintragenViewModel` und `EditorViewModel` lesen den Zutatenkatalog direkt über `db.zutatDao()` statt über `ZutatenRepository` (in `architecture.md` als Ausnahme benannt) | `:feature:heute`, `:feature:rezepte` | Beim nächsten Umbau von Eintragen oder Editor | A5, Struktur-Check N1 |
| bedenken | Nicht am Code prüfbar und darum nur aus Quellen übernommen: Play-Dienste melden Nutzungsdaten an Google; `allowBackup` gilt ab Android 12 nur fürs Cloud-Backup; das Tablet kann das arm64-Modell laden | `README.md`, `docs/security.md` | Wenn sich Google oder das Tablet ändert | A3 |
| bedenken | Worktree `dependabot-check-d5f0ef` steht auf dem gemergten Branch `Weissi/v4-a13-abschluss` | `.claude/worktrees/` | Kann weg, wenn ihn keine Session mehr nutzt | Struktur-Check N2 |
| bedenken | Optional `.claude/settings.json` im Projekt mit erlaubten Gradle-Befehlen | Repo | Wenn Rückfragen bei Gradle-Befehlen stören | Aufräumplan P5 |
| bedenken | „Nehmen“ bei „Gibt es schon“ hängt den Strichcode an und macht so ein Grundlebensmittel dauerhaft zum Produkt | `ZutatenRepository.strichcodeAnhaengen`, `ZutatDao.upsert` | Wenn es im Katalog stört | Art und Herkunft |
| bedenken | `herkunftCode` (BLS-Code) bleibt nach einer Änderung von Hand neben „Eigene Angabe“ stehen | `ZutatEntity.mitAenderungen` | Beim nächsten Anfassen der Herkunft | Art und Herkunft |
| bedenken | Eine Quelle ohne Nährwerte bekommt trotzdem eine Herkunft („Eigene Angabe · ohne Nährwerte“) | `ZutatDao.upsert`, `NaehrwertHerkunft.ausQuelle` | Beim nächsten Anfassen der Herkunft | Art und Herkunft |
| bedenken | `EintragenViewModel` baut `SuchLuecken` selbst, statt es zu bekommen | `:feature:heute` | Beim nächsten Umbau von Eintragen | P5 |
| bedenken | „Zuletzt & oft“ liest die 300 jüngsten Einträge (`JUENGSTE`); bei sehr viel Tagebuch fällt Älteres heraus | `Zuletzt.kt` | Wenn es auffällt | P7 |
| veraltet | Bilder der ruhenden Stile für Eintragen (`eintragen_sage_erfassen_suche` u. a.) zeigen den Stand vor V4 | `:feature:heute`, `src/testStile/` | Beim Wiederaufnehmen der Stile neu aufnehmen | Stile ruhen |

## Erledigt

| Datum | Was | PR |
|---|---|---|
| 2026-12-22 | „Foody-Daten aus Health Connect löschen“ am echten Health Connect geprüft: löscht nur Foodys Einträge, die einer anderen App bleiben | – |
| 2026-12-16 | Etappe 2 abgeschlossen: ADRs gegen den Code geprüft, 0005 und 0010 gelöscht (A7); README, `security.md`, `architecture.md` (911 → 259 Zeilen) auf den Ist-Stand (A3, A5); `CLAUDE.md` für V4, Struktur-Check ohne Rot (A6, A11) | #446–#448 |
| 2026-12-16 | Ruhende Stile hinter den Schalter `-Pfoody.stile` (ADR 0025): Kochen, Woche, Einkauf, Rezepte, Heute, Einstellungen, Blättern in der App | #439–#444 |
| 2026-12-16 | Dependabot-PR #400 (Actions) gemergt | #400 |
| 2026-12-14 | Tabellenerkennung: Brennwert-Zeile als zweiter Anker für die Neigung (`NaehrwertScan.ankerSteigung`); auf dem gewölbten Proteinpulver-Etikett rutschten die Werte eine Zeile weiter (Eiweiß las „0,9 g“ von Salz) | #432 |
| 2026-12-14 | Diagnose-Log der Navigation (`NavProtokoll`, `foodynav.log`) entfernt: Ursache waren Tipps im Auslauf des Seitenwechsels (behoben in 3.13.1), in Milchglas vom Nutzer bestätigt. Eine alte `foodynav.log` bleibt im App-Ordner, bis die App-Daten gelöscht werden | #431 |
| 2026-12-07 | Editor-Reiter gestrichen: Spec und Plan `2026-12-05-editor-einlesen*` gelöscht (Git-Verlauf), Vermerk im Stile-Plan | #426 |
| 2026-12-05 | KDoc „Häkchen“ in `FotoErkennung.kt` und `EintragenViewModel.packungUebernehmen` auf den Knopf umgestellt | #410 |
| 2026-12-05 | `zutatMitNamen` (`ZutatSuche.kt`) samt Test entfernt – seit „Als Produkt anlegen“ ungenutzt | #410 |
| 2026-12-05 | Spec und Plan „Foto Phase 6“ als teilweise überholt markiert (Chips → Gramm) | #410 |
| 2026-12-05 | Sechs Lint-Hinweise aus dem Review: geprüft, Lint meldet keine mehr | #410 |
| 2026-12-05 | Doppeltipp-Schutz für alle Tipps, die eine Seite öffnen (`oeffnen`) | #410 |
| 2026-12-05 | `SyncSpeicher.kt` (803 → 640 Zeilen): Paketbau nach `SyncPaketbau`, Fragen an lokale Datensätze nach `LokaleDatensaetze` | #412 |
| 2026-12-05 | `EintragenViewModel.kt` (802 → 500 Zeilen): Zustand und Eingaben nach `EintragenEingaben.kt`, Regeln (gültig, Produkt, Einheiten, Formularwerte) nach `EintragenRegeln.kt` | #412 |
| 2026-12-05 | Gemergte lokale Branches gelöscht, `git gc`; GitHub löscht Head-Branches schon selbst | – |
| 2026-12-05 | `android.overridePathCheck` aus `~/.gradle/gradle.properties` entfernt (S11) | – |
