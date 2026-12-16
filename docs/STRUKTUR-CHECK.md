# Struktur-Check: Foody (V4, Etappe 2 abgeschlossen, Branch `Weissi/v4-a6-a11`) – 2026-12-16

**Fazit:** 🟢 Man findet sich gut zurecht. Module, Schichten und Abhängigkeitsrichtung sind sauber, und die Doku
beschreibt jetzt den Ist-Stand: README, `architecture.md`, `security.md`, ADRs und `CLAUDE.md` stimmen mit dem Code
überein. Offen sind nur noch die kopierten Test-Hilfen (A12, Kann-Aufgabe) und Kleinigkeiten.

| Bereich | Bewertung | Kurz |
|---|---|---|
| Ordnerstruktur | 🟢 | `android/` (app, core, feature), `shared/`, `server/`, `build-logic/`, `docs/`, `ToDoS/`, `werkzeuge/`; ruhende Stile je Modul in `src/stile/` |
| Logik & Aufteilung | 🟢/🟠 | Abhängigkeitsregel eingehalten; Test-Hilfen weiter mehrfach kopiert |
| Dokumentation | 🟢 | Ist-Stand je Modul in 259 Zeilen, `CLAUDE.md` 80 Zeilen, ADRs bereinigt, Fakten am Code geprüft |

**Geprüft:** ganzes Repo auf dem Stand `main` + #446 (ADRs) + #447 (README, Architektur, Sicherheit) + neue
`CLAUDE.md`. Stack Kotlin (Android/Compose, AGP 9, Ktor-Server), vier Python-Werkzeuge. Übersichts-Skript
`repo_overview.py` (mit `python -X utf8`, sonst Absturz an der Konsolen-Codierung), alle 115 Doku-Verweise ins Leere
einzeln angesehen, alle `build.gradle.kts` der Module gegen die Abhängigkeitsregel gelesen. Ausgeführt:
`./gradlew :domain:test ktlintPruefen` (grün); alle übrigen Gradle-Befehle aus `CLAUDE.md` und README als Trockenlauf
(`-m`, alle Tasks vorhanden, auch `nativUebernehmen` mit `-Pfoody.nativ`). README, `architecture.md` und
`security.md` hat zusätzlich ein Prüfagent Aussage für Aussage gegen den Code abgeglichen (rund 260 Aussagen, 14
Abweichungen, alle eingearbeitet). Eine frische Session (Opus, ohne Vorwissen) hat Projekt, Modulgrenzen, Befehle und
Doku-Pflichten allein aus `CLAUDE.md` und README richtig beantwortet; ihre drei Lücken (Namen der ruhenden Stile, welches
`:core`-Modul, `modul()` nur für Android) sind in `CLAUDE.md` ergänzt.
**Nicht geprüft:** Release-Build, Signatur, Docker-Image und Emulator-Tests nicht ausgeführt (nur gelesen; Docker ist
auf diesem Rechner nicht installiert).

## 🟠 Wichtig

### W1 · Test-Hilfen mehrfach kopiert `[Tot/Doppelt]`
**Was passiert:** Ändert man eine Prüfung (z. B. „nichts abgeschnitten“), muss man sie an bis zu neun Stellen ändern;
vergisst man eine, prüfen die Module unterschiedlich streng.
**Ursache:** `pruefeNichtsAbgeschnitten` in 9 Dateien, `warteAufText` in 7, `testDatenbank` in 6 – vor allem in den
`TestHilfen.kt` der Feature-Module, obwohl `:core:testing` dafür da ist (ADR 0014).
**Beleg:** `grep -rl "fun pruefeNichtsAbgeschnitten"` usw. über `android/`.
**Vorschlag:** in `:core:testing` zusammenführen (Compose-Test-Abhängigkeit dort ergänzen). Aufwand ~10 Dateien.
Steht als Kann-Aufgabe A12 im Prüfbericht.

## 🟢 Nice-to-have
- **N1** `[Logik]` `EintragenViewModel` (`:feature:heute`) und `EditorViewModel` (`:feature:rezepte`) lesen den
  Zutatenkatalog direkt über `db.zutatDao()` statt über `ZutatenRepository`. In `architecture.md` als Ausnahme
  benannt; beim nächsten Anfassen auf das Repository umstellen.
- **N2** `[Repo-Hygiene]` Worktree `dependabot-check-d5f0ef` steht auf `Weissi/v4-a13-abschluss`, der mit #445 in
  `main` ist – kann weg (nur der Nutzer bzw. auf Nachfrage).
- **N3** `[Ordner]` `werkzeuge/` mischt das Daten-Werkzeug (BLS) mit drei Generatoren für ruhende Stile; die README
  nennt jetzt alle vier mit Zweck. Erst bei einem Umbau trennen.
- **N4** `[Repo-Hygiene]` Eingecheckte Binärdatei `libfoody_erkennung.so` (5,4 MB) – bewusst so (`CLAUDE.md`), wächst
  aber mit jedem Neubau im Git-Verlauf.
- **N5** `[Doku]` `ToDoS/foto-erkennung-plan.md` (245 Zeilen) ist ein laufender Plan (Abnahme Phase 5 offen); wird mit
  A19 abgeschlossen und dann gelöscht.

Die 115 vom Skript gemeldeten „Verweise ins Leere“ sind keine Funde: relative Pfade innerhalb eines Moduls
(`src/stile/`, `cache/kamera/`), Laufzeit-Pfade (`filesDir/modell/`, `/data/photos`), Dateien, die man erst anlegt
(`docker-compose.override.yml`), oder ausdrücklich als „(Git-Verlauf)“ gekennzeichnete Specs und Pläne in ADRs und im
Prüfbericht.

## Was gut ist
- Abhängigkeitsrichtung `:app` → `:feature:*` → `:core:*` → `:domain`/`:api-protocol` wird eingehalten; kein Feature
  hängt von einem anderen ab, der Server hängt nur an `:api-protocol` (alle `build.gradle.kts` geprüft).
- Die ruhenden Stile liegen hinter einer klaren Grenze (`src/stile/`, `-Pfoody.stile`, ADR 0025); neue Arbeit muss sie
  nicht anfassen.
- `CLAUDE.md` (80 Zeilen) sagt, wo neue Arbeit hingehört, welche Befehle zählen und welche Doku mitzupflegen ist; alle
  genannten Gradle-Tasks existieren.

## Vorschlag
Nichts Rotes. W1 bei Gelegenheit als A12 (nur auf Wunsch), N1 beim nächsten Umbau von Eintragen oder Editor.

## Verlauf
- 2026-12-15 · 🟠 · Struktur sauber, Doku veraltet und zu umfangreich (architecture.md 909 Zeilen, README v10/3.11.0),
  ruhende Stile ohne Grenze, Test-Hilfen kopiert
- 2026-10-27 · (Datei damals gelöscht, Aufräumplan B2) · Stand vor dem Umstieg auf V3
