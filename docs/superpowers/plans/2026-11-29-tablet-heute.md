# Tablet-Heute Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Auf dem Tablet quer (ab 840 dp) zeigt Heute in allen sieben Szenen links die Szene und rechts den Tag (Einträge zum Ändern, Gegessen?, Einkauf, Eintragen).

**Architecture:** `HeuteRoute` misst die Breite und reicht nur in der breiten Ansicht einen `HeuteTag` (Tag von heute aus `TagebuchTagViewModel` plus Ändern/Löschen) an `HeuteScreen`. Jede Szene baut mit `HeuteZweiSpalten` links ihre Szene ohne die Tagesteile und rechts ihre Spalte aus `HeuteTagListe` (die herausgelösten Gruppen aus „Alle Einträge“ samt Gegessen?-Zeilen) und ihren eigenen Einkaufs-/Eintragen-Bausteinen. Ohne `HeuteTag` bleibt alles wie heute.

**Tech Stack:** Kotlin, Jetpack Compose, Hilt, Robolectric, Roborazzi.

**Spec:** `docs/superpowers/specs/2026-11-29-tablet-heute-design.md`

## Global Constraints

- Zwei Spalten nur ab `FoodyBreiten.zweispaltig` (840 dp) **und** mit `HeuteTag`; sonst unverändert (Handy-Bilder bleiben gleich).
- Breite Ansicht höchstens `FoodyBreiten.zweiBereiche` (1100 dp), mittig; links höchstens `FoodyBreiten.inhalt` (720 dp); jede Spalte scrollt für sich.
- Tagesbilanz (kcal, Ziel, Makros) steht in jedem Stil genau einmal, links.
- Rechts je Eintrag Uhrzeit, Name, Menge, kcal wie in „Alle Einträge“; leere Mahlzeit mit „Eintragen“; keine Tageswahl, kein Ring/Balken, kein schwebendes „+“.
- Gegessen?: Rückfrage `GegessenFrage` (Ja → `onGegessen`, Nein → `onNichtGegessen`), Knopf im Stil.
- Hintergründe der Szenen über die ganze Breite.
- Deutsche Bezeichner und KDoc; `allWarningsAsErrors`; ktlint 160 Zeichen.
- Tablet-Tests mit `@Config(qualifiers = "w1170dp-h731dp")`; 130 % mit `MitSchrift(1.3f)` und `pruefeNichtsAbgeschnitten()`.
- Kein Server-Rebuild (nur `:feature:heute`).

## Review Focus

- Tag ohne Einträge (alle vier Mahlzeiten leer, kein Vorschlag): rechts vier leere Mahlzeiten mit „Eintragen“, links Szene ohne Absturz → `HeuteTabletTest.leererTag` (Task 1).
- `HeuteZustand` noch `null` bzw. `TagZustand` noch `null` (Laden): keine Spalte rechts mit altem Tag, kein Absturz → `HeuteTabletTest.ladenOhneTag` (Task 1).
- Datum wechselt um Mitternacht: rechte Spalte zeigt den neuen Tag (ViewModel `zeigen(datum)` bei jedem neuen `HeuteZustand.datum`) → `HeuteTabletRouteTest.neuerTag` (Task 1).
- Löschen rechts und „Rückgängig“: Eintrag kommt mit derselben ID zurück → `HeuteTabletRouteTest.loeschenRueckgaengig` (Task 1).
- 130 % Schrift auf dem Tablet in jedem Stil: nichts abgeschnitten → `HeuteTabletTest.schrift130<Stil>` (Tasks 1–3).

---

## File Structure

- Create `android/feature/heute/src/main/kotlin/de/foody/feature/heute/HeuteTablet.kt` — `HeuteTag`, `HeuteZweiSpalten`, `HeuteTagListe`, `GeplantZeilen`, Test-Kennungen.
- Create `android/feature/heute/src/main/kotlin/de/foody/feature/heute/tagebuch/TagSteuerung.kt` — Ändern-Dialog und Löschen mit „Rückgängig“, gemeinsam für „Alle Einträge“ und Heute.
- Modify `HeuteScreen.kt` (Route, `HeuteScreen`, Milchglas-Schnitt), `HeuteBereiche.kt` (Milchglas-Bilanzkarte), `tagebuch/TagebuchTagScreen.kt` (Milchglas-Gruppen herauslösen, `TagSteuerung` nutzen), `stil/TagebuchStile.kt` und `stil/TagebuchSage.kt` (Gruppen herauslösen), `stil/Heute*.kt` und `stil/SageMenue.kt` (Schnitt je Stil).
- Tests: Create `test/.../HeuteTabletTest.kt`, `test/.../HeuteTabletRouteTest.kt`; Modify `Beispiele.kt` (`beispielTagZustand()`, `beispielHeuteTag()`), `HeuteScreenshotTest.kt`.

---

### Task 1: Grundgerüst und Milchglas

**Files:**
- Create: `android/feature/heute/src/main/kotlin/de/foody/feature/heute/HeuteTablet.kt`
- Create: `android/feature/heute/src/main/kotlin/de/foody/feature/heute/tagebuch/TagSteuerung.kt`
- Modify: `HeuteScreen.kt`, `HeuteBereiche.kt`, `tagebuch/TagebuchTagScreen.kt`
- Test: `android/feature/heute/src/test/kotlin/de/foody/feature/heute/HeuteTabletTest.kt`, `HeuteTabletRouteTest.kt`, `Beispiele.kt`, `HeuteScreenshotTest.kt`

**Interfaces:**
- Produces (in `HeuteTablet.kt`, Paket `de.foody.feature.heute`):
  ```kotlin
  /** Der Tag für die rechte Spalte auf dem Tablet. */
  data class HeuteTag(val zustand: TagZustand?, val onAendern: (TagebuchEintragEntity) -> Unit, val onLoeschen: (TagebuchEintragEntity) -> Unit)
  internal const val HEUTE_LINKS = "heute-links"
  internal const val HEUTE_RECHTS = "heute-rechts"
  /** Zwei Spalten; Hintergrund macht der Aufrufer. [links]/[rechts] bekommen ihren Modifier (Breite, Scrollen, Insets, Testkennung). */
  @Composable internal fun HeuteZweiSpalten(modifier: Modifier = Modifier, links: @Composable (Modifier) -> Unit, rechts: @Composable (Modifier) -> Unit)
  /** Die Gruppen des Tages im aktuellen Stil, unter jeder Mahlzeit ihre Gegessen?-Zeilen. */
  @Composable internal fun HeuteTagListe(tag: HeuteTag, heute: TagebuchHeute, aktionen: HeuteAktionen)
  ```
- Produces: `fun HeuteScreen(zustand: HeuteZustand?, aktionen: HeuteAktionen, modifier: Modifier = Modifier, tag: HeuteTag? = null)`; jede Szene `HeuteX(zustand, aktionen, modifier, tag: HeuteTag? = null)` (in Task 1 nur die Signatur, `tag` ungenutzt außer Milchglas).
- Produces (in `tagebuch/TagSteuerung.kt`): `@Composable internal fun rememberTagSteuerung(vm: TagebuchTagViewModel, snackbar: SnackbarHostState): TagSteuerung` mit `onAendern`, `onLoeschen` und `@Composable fun Dialog(zustand: TagZustand?)`.
- Produces (Milchglas-Gruppen, `tagebuch/TagebuchTagScreen.kt`): `@Composable internal fun TagebuchMahlzeiten(z: TagZustand, onAendern: …, onLoeschen: …, onEintragen: (Mahlzeit) -> Unit, unter: @Composable (Mahlzeit) -> Unit = {})`.
- Produces (Test, `Beispiele.kt`): `fun beispielTagZustand(): TagZustand` (das bisherige private `beispielTag()` aus `HeuteScreenshotTest`, Einträge 7:30 / 12:40 / 16:05) und `fun beispielHeuteTag(onAendern = {}, onLoeschen = {}) = HeuteTag(beispielTagZustand(), onAendern, onLoeschen)`.

- [ ] **Step 1: Write the failing tests** in `HeuteTabletTest` (`@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w1170dp-h731dp")`, `@GraphicsMode(NATIVE)`):

```kotlin
@Test fun milchglasZweiSpalten() {
    zeigen(FoodyStil.MILCHGLAS)   // HeuteScreen(beispielZustand(), aktionen, tag = beispielHeuteTag(...)) in FoodyTheme
    compose.onNodeWithTag(HEUTE_LINKS).assertExists()
    compose.onNodeWithTag(HEUTE_RECHTS).assertExists()
    compose.onAllNodesWithText("Linsensuppe", substring = true).assertCountEquals(1)   // nur rechts
    compose.onNodeWithTag(HEUTE_RECHTS).onChildren()… // „12:40“ steht rechts (useUnmergedTree)
    compose.onAllNodesWithText("860 / 2.000 kcal", substring = true).assertCountEquals(1) // Bilanz einmal (links)
}
@Test fun aendernUndLoeschen() { /* Zeile „Linsensuppe“ antippen → geaendert == "e2"; „Linsensuppe löschen“ → geloescht == "e2" */ }
@Test fun gegessenFragt() { /* „Gegessen?“ → Dialog → „Ja“ → gegessen == listOf(<planEintragId aus beispielZustand>) */ }
@Test fun einkaufUndEintragen() { /* Einkauf-Verweis → einkauf == listOf(<listeId>); „+ Eintragen“ → eintragen == listOf(null) */ }
@Test fun leererTag() { /* TagZustand mit vier leeren Abschnitten, HeuteZustand ohne Vorschläge: vier „Eintragen“ rechts, kein Absturz */ }
@Test fun ladenOhneTag() { /* HeuteTag(zustand = null, …): HEUTE_RECHTS da, keine Eintragszeile; HeuteScreen(null, …, tag) stürzt nicht ab */ }
@Test @Config(qualifiers = "w411dp-h891dp") fun schmalEineSpalte() { /* mit tag: HEUTE_INHALT da, HEUTE_RECHTS fehlt */ }
@Test fun schrift130Milchglas() { /* in MitSchrift(1.3f): compose.pruefeNichtsAbgeschnitten() */ }
```

- [ ] **Step 2: Run, expect FAIL** (`HeuteTag`/`HEUTE_LINKS` unbekannt)

Run: `./gradlew :feature:heute:testDebugUnitTest --tests '*HeuteTabletTest'`
Expected: Kompilierfehler „Unresolved reference 'HeuteTag'“.

- [ ] **Step 3: Implement** `HeuteTablet.kt` (oben), Milchglas-Schnitt und Gruppen

- `HeuteScreen`: `BoxWithConstraints`; `val breit = tag?.takeIf { maxWidth >= FoodyBreiten.zweispaltig }`; reicht `breit` an die Szene bzw. Milchglas. Milchglas breit: `HeuteZweiSpalten` mit links `HeuteKopf`, `DatenbankLeerHinweis`, `NaechsteMahlzeitKarte`, `InspirationKarte`, neue `TagebuchBilanzKarte(t, aktionen)` (Glasfläche mit `Abschnittskopf("Tagebuch", "Alle Einträge")` und `Naehrwertbalken` – aus `TagebuchBereich` herausgelöst, der sie weiter nutzt); rechts `Abschnittskopf("Tagebuch")` als Überschrift, `HeuteTagListe`, `FoodyKnopf("+ Eintragen", …, KnopfArt.TEXT)`, `EinkaufBereich`.
- `HeuteTagListe`: Milchglas → `TagebuchMahlzeiten(z, tag.onAendern, tag.onLoeschen, aktionen.onEintragen, unter = { m -> GeplantZeilen(heute, m, aktionen) })`; andere Stile folgen in Task 2/3 (bis dahin Milchglas-Gruppen als Rückfall).
- `GeplantZeilen(heute: TagebuchHeute, mahlzeit: Mahlzeit, aktionen)`: je `GeplanteMahlzeit` der Mahlzeit eine Zeile „<titel> · geplant“ und Knopf „Gegessen?“ (Milchglas `FoodyKnopf`, sonst `StilAktion`, Sage `SageNebenknopf("GEGESSEN?", …)`), Frage-Zustand per `rememberSaveable`, Dialog `GegessenFrage`.
- `TagebuchMahlzeiten` aus `TagInhalt` herauslösen (`MahlzeitKarte` je Abschnitt), `TagInhalt` nutzt sie.
- `TagSteuerung` aus `TagebuchTagRoute` herauslösen (`bearbeitenId` per `rememberSaveable`, Löschen mit Snackbar „Eintrag gelöscht“/„Rückgängig“, `EintragBearbeiten`); `TagebuchTagRoute` nutzt sie.
- `HeuteRoute`: `BoxWithConstraints`; nur ab 840 dp `hiltViewModel<TagebuchTagViewModel>()`, `LaunchedEffect(zustand?.datum) { datum?.let(tagVm::zeigen) }`, `rememberTagSteuerung`, `HeuteTag(tagZustand, s.onAendern, s.onLoeschen)`, `s.Dialog(tagZustand)`, `SnackbarHost` unten.

- [ ] **Step 4: Route-Tests** in `HeuteTabletRouteTest` (Tablet-Qualifier, Room im Speicher wie `HeuteScreenTest`, beide ViewModels im `ViewModelHalter`; `HeuteRoute` mit beiden VMs als Parameter – dafür `HeuteRoute(…, tagVm: TagebuchTagViewModel? = null)` zum Einreichen im Test):

```kotlin
@Test fun loeschenRueckgaengig() { /* Eintrag anlegen; rechts „<Name> löschen“; „Eintrag gelöscht“; „Rückgängig“ → Eintrag mit derselben ID wieder in der DB und rechts */ }
@Test fun aendernOeffnetDialog() { /* Zeile antippen → Dialog mit Titel <Name> */ }
@Test fun neuerTag() { /* Uhr des HeuteViewModel auf den Folgetag stellen → rechts der neue Tag (Eintrag von gestern weg) */ }
```

- [ ] **Step 5: Run, expect PASS**

Run: `./gradlew :feature:heute:testDebugUnitTest`
Expected: alle grün (auch `BreiteTest`, `TagebuchTagScreenTest`).

- [ ] **Step 6: Bilder**: `heute_hell_tablet`, `heute_dunkel_tablet` in `HeuteScreenshotTest` mit `tag = beispielHeuteTag()` und `qualifiers = "w1170dp-h731dp"`; `./gradlew :feature:heute:recordRoborazziDebug`, `python ../pixel.py`, Bilder ansehen (Handy-Bilder dürfen sich nicht ändern), `verifyRoborazziDebug`, `ktlintPruefen`.

- [ ] **Step 7: Commit, PR** „Tablet-Heute: Grundgerüst und Milchglas“ gegen main, Auto-Merge, „Server-Rebuild: nicht nötig“.

### Task 2: Edo, Anime, Sage

**Files:**
- Modify: `stil/HeuteEdo.kt`, `stil/HeuteAnime.kt`, `stil/HeuteSage.kt`, `stil/SageMenue.kt`, `stil/TagebuchStile.kt`, `stil/TagebuchSage.kt`, `HeuteTablet.kt`
- Test: `HeuteTabletTest.kt`, `HeuteScreenshotTest.kt`

**Interfaces:**
- Consumes: `HeuteTag`, `HeuteZweiSpalten`, `HeuteTagListe`, `GeplantZeilen`, `beispielHeuteTag()` (Task 1).
- Produces: `@Composable internal fun TagebuchStilGruppen(stil: FoodyStil, z: TagZustand, onAendern, onLoeschen, onEintragen: (Mahlzeit) -> Unit, unter: @Composable (Mahlzeit) -> Unit = {})` (aus `TagebuchStil` herausgelöst, mit eigenem `offenId` per `rememberSaveable(z.datum)`; `TagebuchStil` nutzt sie); `@Composable internal fun TagebuchSageGruppen(z: TagZustand, onAendern, onLoeschen, onEintragen, unter = {})` (aus `TagebuchSage`). `HeuteTagListe` verzweigt: Sage → `TagebuchSageGruppen`, Milchglas → `TagebuchMahlzeiten`, sonst `TagebuchStilGruppen(FoodyTheme.stil.stil, …)`.

- [ ] **Step 1: Failing tests** in `HeuteTabletTest`:

```kotlin
@Test fun edoZweiSpalten() = zweiSpalten(FoodyStil.EDO)
@Test fun animeZweiSpalten() = zweiSpalten(FoodyStil.ANIME)
@Test fun sageZweiSpalten() = zweiSpalten(FoodyStil.SAGE)
@Test fun edoRuhigZweiSpalten() = zweiSpalten(FoodyStil.EDO, StilVariante.RUHIG)
@Test fun schrift130Edo() = schrift130(FoodyStil.EDO)
@Test fun schrift130Anime() = schrift130(FoodyStil.ANIME)
@Test fun schrift130Sage() = schrift130(FoodyStil.SAGE)
// zweiSpalten(stil, variante): HEUTE_LINKS und HEUTE_RECHTS da; „Linsensuppe“ (substring) genau einmal, und zwar rechts;
// „12:40“ rechts; Zeile „Linsensuppe“ antippen → Ändern sichtbar → antippen → geaendert == "e2";
// Einkauf-Verweis rechts → einkauf == listOf(<listeId>)
```

- [ ] **Step 2: Run, expect FAIL** — `./gradlew :feature:heute:testDebugUnitTest --tests '*HeuteTabletTest'` → Edo/Anime/Sage: `HEUTE_RECHTS` nicht gefunden.

- [ ] **Step 3: Implement** die Gruppen-Bausteine und den Schnitt laut Spec-Tabelle:
- Edo breit: links Zahnrad + `Rollbild` bzw. `SchlichterKopf`, `SyncStatus`, Kopf der `Speisefolge` (kcal/Ziel, Makro-Balken) als eigener Baustein `SpeisefolgeKopf`; rechts Überschrift „Speisefolge“, `HeuteTagListe`, Einkaufszettel, `Knoepfe`.
- Anime breit: links `Kopf`, `Reisbaellchen`, `Mahlzeitkarte`, `Energie`; rechts Überschrift „Tagebuch“, `HeuteTagListe`, Quest-Pille, Eintragen-Knopf des Stils.
- Sage breit: links `RastAmFeuer`/`SchlichterKopf`, `Vitalitaet`, `WasTun` nur mit den Koch-Zeilen (`sageMenue` bekommt `breit: Boolean = false`, das Chronik, Mahl eintragen, Händler, Scannen/Foto weglässt); rechts Überschrift „Chronik des Tages“ (Ruhig „Tagebuch“), `HeuteTagListe`, Händler-Zeile, Scannen/Foto wie in `WasTun`.

- [ ] **Step 4: Run, expect PASS** — `./gradlew :feature:heute:testDebugUnitTest` → alle grün (auch `TagebuchStileTest`, `TagebuchTagScreenTest` für die herausgelösten Gruppen).

- [ ] **Step 5: Bilder** `stil_edo_tablet`, `stil_anime_tablet`, `stil_sage_tablet` (Immersiv), `stil_edo_ruhig_tablet`; `stil_edo_ohne_foto_tablet` jetzt mit `tag = beispielHeuteTag()`. record, `pixel.py`, ansehen, verify, ktlint.

- [ ] **Step 6: Commit, PR** „Tablet-Heute: Edo, Anime, Sage“, Auto-Merge.

### Task 3: Bayrisch, Grauen, Kreuzer

**Files:**
- Modify: `stil/HeuteBayrisch.kt`, `stil/HeuteGrauen.kt`, `stil/HeuteKreuzer.kt`
- Test: `HeuteTabletTest.kt`, `HeuteScreenshotTest.kt`

**Interfaces:**
- Consumes: alles aus Task 1 und 2 (`HeuteTagListe` verzweigt schon für alle Stile).

- [ ] **Step 1: Failing tests**:

```kotlin
@Test fun bayrischZweiSpalten() = zweiSpalten(FoodyStil.BAYRISCH)
@Test fun grauenZweiSpalten() = zweiSpalten(FoodyStil.GRAUEN)
@Test fun kreuzerZweiSpalten() = zweiSpalten(FoodyStil.KREUZER)
@Test fun kreuzerRuhigZweiSpalten() = zweiSpalten(FoodyStil.KREUZER, StilVariante.RUHIG)
@Test fun schrift130Bayrisch() = schrift130(FoodyStil.BAYRISCH)
@Test fun schrift130Grauen() = schrift130(FoodyStil.GRAUEN)
@Test fun schrift130Kreuzer() = schrift130(FoodyStil.KREUZER)
@Test fun grauenAugeBleibtLinks() { /* Auge antippen öffnet „Alle Einträge“ (onAlleEintraege == 1); das Auge liegt in HEUTE_LINKS */ }
```
Für Kreuzer und Bayrisch Immersiv zählt `zweiSpalten` den Namen nur in `HEUTE_RECHTS` als Text (Planeten und Schilder tragen den Namen in Beschreibungen bzw. eigenen Texten; dort `useUnmergedTree` und nur unter `HEUTE_RECHTS` prüfen: genau ein Eintrag „Linsensuppe“ als Listenzeile).

- [ ] **Step 2: Run, expect FAIL** — `HEUTE_RECHTS` fehlt in Bayrisch/Grauen/Kreuzer.

- [ ] **Step 3: Implement** den Schnitt laut Spec-Tabelle:
- Bayrisch breit: `Landschaft` über die ganze Breite; links `Maibaum`, `Kopf`, `Essen`, `Bilanz`; rechts Überschrift „Tagebuch“ (Wort des Stils), `HeuteTagListe`, `Eintragen`, Einkaufszettel-Verweis.
- Grauen breit: `Tiefe` bzw. Wasserzeichen und `AugenBlickEbene` über die ganze Breite; links `Kopf`, `DasAuge`, `Ritual`; rechts Überschrift „Was bisher dargebracht wurde“, `HeuteTagListe`, Expeditionsliste.
- Kreuzer breit: links `Kopf`, Immersiv `Tagessystem` + `Planetendaten`, Ruhig `Tagesbilanz`, `Makros`, `Mission`; rechts Überschrift „Bordbuch“ (Ruhig „Tagebuch“), `HeuteTagListe`, Frachtraum-Verweis.

- [ ] **Step 4: Run, expect PASS** — `./gradlew :feature:heute:testDebugUnitTest`.

- [ ] **Step 5: Bilder** `stil_bayrisch_tablet`, `stil_grauen_tablet`, `stil_kreuzer_tablet`, `stil_kreuzer_ruhig_tablet`; `stil_bayrisch_ohne_foto_tablet`, `stil_grauen_buch_heute_tablet` jetzt mit `tag`. record, `pixel.py`, ansehen, verify, ktlint.

- [ ] **Step 6: Commit, PR** „Tablet-Heute: Bayrisch, Grauen, Kreuzer“, Auto-Merge.

### Task 4: Doku und Abschluss

**Files:**
- Modify: `docs/architecture.md` (Abschnitt „Hülle, Heute, Tagebuch“), `ToDoS/stile-plan.md` („Ergebnis“, Eintrag 2026-11-29 Tablet-Heute; „Noch offen“ nur noch Editor-Reiter)

- [ ] **Step 1:** Je einen Absatz: `HeuteTag`, `HeuteZweiSpalten`, `HeuteTagListe`, Schnitt je Stil (Verweis auf die Spec), `TagSteuerung` gemeinsam mit „Alle Einträge“.
- [ ] **Step 2:** `./gradlew :feature:heute:testDebugUnitTest :feature:heute:verifyRoborazziDebug :app:testDebugUnitTest ktlintPruefen` → grün.
- [ ] **Step 3: Commit, PR** „Doku: Tablet-Heute“, Auto-Merge. Abnahme auf dem Tablet macht der Nutzer.
