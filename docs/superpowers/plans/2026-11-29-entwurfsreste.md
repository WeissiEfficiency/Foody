# Fehlende Entwurfsteile – Umsetzungsplan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Abgleich-Karte mit Knöpfen, Timer-Bogen im Kreuzer, „In die Woche“ aus dem Rezept, Uhrzeiten an Einträgen.

**Architecture:** Vier unabhängige kleine PRs gegen `main`, je ein Branch. Keine Migration, kein Protokollfeld.
Rezept → Woche verbindet die App-Hülle über die Navigation (Features kennen sich nicht).

**Tech Stack:** Kotlin, Compose, Robolectric, Roborazzi.

**Spec:** `docs/superpowers/specs/2026-11-29-entwurfsreste-design.md`

## Global Constraints

- Bezeichner, KDoc und Texte auf Deutsch; `allWarningsAsErrors`; ktlint (160 Zeichen).
- Jede Änderung mit einem Test, der vorher rot ist; Referenzbilder nur für gewollte Änderungen neu aufnehmen.
- Kein Server-Rebuild nötig (nichts unter `shared/api-protocol/` oder `server/`).

## Review Focus

- Trennen auf der Karte ohne Rückfrage wäre ein Datenverlust-Risiko: Test, dass erst „Ja, trennen“ trennt.
- Timer aus dem Speicher ohne Dauer (vor dem Update gestartet) dürfen nicht abstürzen: Test mit `dauerMs = null`.
- „In die Woche“ nach Prozessende: die Vorauswahl des Rezepts steckt im Routen-Argument, nicht im Speicher.
- Uhrzeit über Mitternacht und Zeitzone: Eintrag für gestern, angelegt heute 00:10, zeigt keine Zeit.
- Große Schrift (130 %): Knöpfe und Uhrzeit dürfen nicht abschneiden (`pruefeNichtsAbgeschnitten` wo vorhanden).

---

### Task 1: Abgleich-Karte (Branch `claude/abgleich-karte`)

**Files:** `feature/einstellungen/.../EinstellungenAbschnitte.kt` (`KontoAbschnitt`), `EinstellungenScreen.kt`,
`EinstellungenViewModel.kt`; Tests `EinstellungenScreenTest.kt`, `EinstellungenViewModelTest.kt`.

**Interfaces:** `KontoAbschnitt(konto, jetzt, onServer, onJetzt: () -> Unit, onTrennen: () -> Unit)`;
`EinstellungenViewModel.jetztAbgleichen()` → `KontoZugriff.jetztSynchronisieren()`,
`EinstellungenViewModel.trennen()` → `viewModelScope.launch { konto.trennen() }`.

- [ ] Test `verbundenZeigtJetztUndTrennen`: verbunden → Knöpfe „Jetzt abgleichen“ und „Trennen“ da; nicht verbunden → beide fehlen.
- [ ] Test `trennenFragtErst`: Klick „Trennen“ → Frage „Sync trennen?“, noch kein Aufruf; „Ja, trennen“ → `onTrennen` einmal.
- [ ] Test im ViewModel: `jetztAbgleichen()` und `trennen()` rufen den `KontoZugriff` (Fake zählt).
- [ ] Rot sehen, umsetzen (Stil: `StilAktion`, sonst `FoodyKnopf`; Frage `FoodyFrage` mit `Verbinden.TRENNEN_BESTAETIGEN`), grün.
- [ ] Bilder: `:feature:einstellungen:recordRoborazziDebug`, nur echte Änderungen behalten; verify, ktlint; Commit, PR.

### Task 2: Timer-Bogen im Kreuzer (Branch `claude/timer-bogen`)

**Files:** `feature/kochen/.../timer/LaufenderTimer.kt` (+ `dauerMs: Long? = null`), `KochTimerSpeicher.kt`
(Dauer mitschreiben/lesen, fehlend = null), `KochenViewModel.timerStarten` (Dauer setzen), `TimerLeiste.kt`
(im Kreuzer Immersiv `TimerBogen`), neu `stil/TimerBogen.kt`.

**Interfaces:** `internal fun bogenAnteil(t: LaufenderTimer, jetzt: Long): Float` (0..1, Rest/Dauer; ohne Dauer 1f,
abgelaufen 0f); `@Composable internal fun TimerBogen(t, titel, jetzt, onEntfernen)`.

- [ ] Test `bogenAnteil`: Dauer 60 000, Rest 15 000 → 0.25; ohne Dauer → 1; abgelaufen → 0.
- [ ] Test Speicher: Timer mit Dauer übersteht Schreiben/Lesen; alter Eintrag ohne Dauer liest sich mit `null`.
- [ ] Test Screen (Kreuzer Immersiv): laufender Timer zeigt Restzeit und „Timer … beenden“; Klick entfernt.
- [ ] Umsetzen: Bogen per `Canvas`/`drawArc` im Akzent (`FoodyTheme.stil.zier`), Restzeit in der Mitte (Kreuzer-Mono).
- [ ] Bilder (`:feature:kochen`), verify, ktlint; Commit, PR.

### Task 3: „In die Woche“ (Branch `claude/in-die-woche`)

**Files:** `feature/woche/.../PlanenSeite.kt` (`PlanenStart` + `rezeptId: String? = null`, `alsText`/`ausText`
abwärtskompatibel; Vorauswahl), Woche-Route mit optionalem Argument; `feature/rezepte/.../detail/*`
(`DetailAktionen.onWoche`), Listen-Szenen R–V (Karte des gewählten Rezepts); `app/.../FoodyNavHost` (oder wo
die Routen stehen) verbindet `onWoche(rezeptId)` → Planen.

**Interfaces:** `PlanenStart(reiter, datum, mahlzeit, rezeptId: String? = null)`; Rezepte bekommen
`onWoche: (String) -> Unit`; Wort des Knopfs je Stil wie „Einplanen“ in `PlanenSeite` (gemeinsamer Text in
`:core`, falls beide Features ihn brauchen).

- [ ] Test `PlanenStart` Text-Rundreise mit und ohne Rezept (alter Text ohne viertes Feld bleibt lesbar).
- [ ] Test Planen-Seite: Start mit `rezeptId` → Rezept gewählt (Rezept-Reiter aktiv, Zeile markiert).
- [ ] Test Rezept-Detail (Milchglas und ein Stil): Knopf ruft `onWoche(id)`.
- [ ] Test Listen-Szene: Karte des gewählten Rezepts hat den Knopf.
- [ ] Umsetzen, Navigation in der Hülle, Bilder (`:feature:rezepte`, `:feature:woche`), verify, ktlint; Commit, PR.

### Task 4: Uhrzeiten (Branch `claude/uhrzeiten`)

**Files:** `domain/.../` neue Funktion; `feature/heute/.../HeuteViewModel.kt` (`EintragKurz.uhrzeit`), Zeilen in
Heute (Milchglas und Stile) und Tagebuch (`TagebuchTag*`); Docs `docs/domain-rules.md`.

**Interfaces:** `fun eintragsUhrzeit(datum: LocalDate, angelegtUm: Long, zone: ZoneId): LocalTime?` in `:domain`
(null, wenn das Anlegedatum in `zone` nicht `datum` ist); `EintragKurz(…, uhrzeit: LocalTime? = null)`; Anzeige „12:40“,
TalkBack „um 12:40“.

- [ ] Domain-Test: gleicher Tag → Zeit; anderer Tag → null; Eintrag für gestern, angelegt heute 00:10 → null.
- [ ] Test Heute und Tagebuch: Zeile zeigt „12:40“ bei festem `createdAt`; nachgetragener Eintrag ohne Zeit.
- [ ] Umsetzen, Regel in `docs/domain-rules.md`, Bilder (`:feature:heute`), verify, ktlint; Commit, PR.

### Abschluss

- [ ] `ToDoS/stile-plan.md`: „Bewusst nicht gemacht“ auf die Editor-Reiter kürzen, Ergebnis-Abschnitt;
      `docs/architecture.md` je Teil ein Satz.
