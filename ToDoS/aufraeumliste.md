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
| offen | Diagnose-Log der Navigation (`NavProtokoll.kt`, Tag `FoodyNav`, Aufrufe in `FoodyNavHost`, `WidgetStart`, `LinkEingang`, `MainActivity`, Datei `Android/data/de.foody.app/files/foodynav.log` ab 3.12.4, angelegt in `FoodyApp`): sucht, warum nach dem Start übers Eintragen-Widget „Heute“ zu sehen ist, Eintragen aber unsichtbar offen bleibt (Knöpfe ignoriert, Zurück schließt nicht) | `:app` | Log vom 2026-12-07 zeigte saubere Navigation; gefunden: Tipps im Auslauf des Seitenwechsels (1,2 s) nahm der Pager als „Anhalten“, behoben in 3.13.1 (`rememberLiegtFast`). Entfernen, wenn der Nutzer bestätigt, dass Tipps nach Eintragen und Wischen wieder wirken | Nav-Diagnose (3.12.3, Datei 3.12.4) |
| neu | „Als Produkt anlegen“: `ProduktKnopf`, `Produktwerte.je100`, `ZutatenRepository.produktAnlegen`, Foto in Gramm (`FotoVorschlag.fuerGramm`) | `:feature:heute`, `:domain`, `:core:data` | – | Produkt anlegen (#403–#409) |
| neu | Erlaubnis „Lokales Netzwerk“ (Android 17): `Heimnetz.kt`, Hinweis in „Server verbinden“ | `:feature:einstellungen`, `AndroidManifest.xml` | – | Heimnetz |
| bedenken | Ein schon verbundenes Gerät ohne Erlaubnis zeigt den Hinweis nur in „Server verbinden“; Heute meldet nur „Sync wartet“ | `Heimnetz.kt`, Sync-Anzeige auf Heute | Wenn es im Alltag stört: Hinweis auch auf Heute | Heimnetz |
| bedenken | Kein Emulator mit Android 17 (API 37) eingerichtet; die Erlaubnis ist in Robolectric (API 36) und am 2026-12-05 auf dem Handy (Android 17, 3.12.2) geprüft | AVD | Beim nächsten SDK-Update ein API-37-Image anlegen | Heimnetz |
| neu | „Zuletzt“ beim Erfassen: `TagebuchDao.juengste`, `zuletzt(...)`, `EintragenViewModel.zuletztWaehlen`, `zuletztInfo` | `:core:data`, `:feature:heute` | – | Zuletzt eingetragen |
| bedenken | „Zuletzt“ ohne Häufigkeit, Anheften oder Entfernen; erst ergänzen, wenn es im Alltag fehlt | `Zuletzt.kt` | Nach ein paar Wochen Nutzung fragen | Zuletzt eingetragen |
| veraltet | Alte Gedächtnis-Einträge ohne `gramm` werden noch gelesen | `FotoGedaechtnis.kt` (Lesen von `gramm`) | Kann bleiben (eine Zeile); weg, wenn das Gedächtnis einmal neu angelegt wird | Produkt anlegen |
| veraltet | Dependabot-PRs #400 (Actions) und #401 (Temurin 24, keine LTS) offen | GitHub | Bewusst gelassen (Nutzer 2026-12-05); schließen oder mergen, wenn Zeit ist | Aufräumplan S3 |
| neu | Freie Einträge mit Menge (Regel 39): `ausPackung`/`frei(mengeG)` halten Menge und Einheit, Ändern rechnet um (`FreiWerteText`) | `:core:data`, `:feature:heute` | – | Eintragen prüfen |
| neu | Werte prüfen (Regel 40): `Plausibilitaet` (`:domain`), `werteHinweis`, `produktFehlt`, `anlegenMeldung`, `EintragenViewModel.anlegenFehler` | `:domain`, `:feature:heute` | – | Eintragen prüfen |
| bedenken | Toleranz des kcal-Hinweises (30 kcal / 35 %) ist geschätzt; Bier und Wein liegen knapp darunter bzw. darüber | `Plausibilitaet.kt` | Wenn der Hinweis im Alltag zu oft oder zu selten kommt | Eintragen prüfen |
| bedenken | Die Tabellenerkennung hat dasselbe Proteinpulver-Etikett zweimal falsch gelesen (Eiweiß als 0,88 bzw. 0,9) | `NaehrwertScan` | Mit einem Foto des Etiketts nachstellen | Eintragen prüfen |
| bedenken | Ältere freie Einträge haben keine Menge; Nachtragen geht nicht (die Menge ist nirgends gespeichert) | Tagebuch | – | Eintragen prüfen |
| neu | Stile ruhen (ADR 0024): `FoodyStil.Waehlbar`, `ruhendeStileAus` (`StileRuhen.kt`, Aufruf in `FoodyApp`), keine Stilwahl in Darstellung | `:core:designsystem`, `:app`, `:feature:einstellungen` | – | Stile ruhen |
| veraltet | Code der ruhenden Stile (`stil/` außer Milchglas, Übergänge in `Hauptseiten`, Widget-Aussehen, Stil-Tests und -Bilder) läuft ungenutzt mit; Kachel-Tests der Stilwahl sind `@Ignore` | `:core:designsystem`, `:app`, `:feature:*` | Bleibt bewusst; beim Wiederaufnehmen Schritte aus ADR 0024 | Stile ruhen |
| bedenken | Neue Bildschirme werden nur in Milchglas gebaut; die ruhenden Stile haben dort dann Lücken | alle Features | Beim Wiederaufnehmen nachziehen | Stile ruhen |

## Erledigt

| Datum | Was | PR |
|---|---|---|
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
