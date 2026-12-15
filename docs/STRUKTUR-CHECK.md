# Struktur-Check: Foody (V3, Version 3.14.1, `main` d88254fa) – 2026-12-15

**Fazit:** 🟠 Man findet sich gut zurecht: Module, Schichten und Abhängigkeitsrichtung sind sauber und werden
eingehalten. Das größte Problem ist die Menge an Doku, die einen älteren Stand beschreibt (README, Roadmap,
Architektur-Doku widersprechen sich), und dass gut ein Drittel des App-Codes zu den ruhenden Stilen gehört.

| Bereich | Bewertung | Kurz |
|---|---|---|
| Ordnerstruktur | 🟢 | klare Trennung `android/` (app, core, feature), `shared/`, `server/`, `build-logic/`, `docs/`, `ToDoS/` |
| Logik & Aufteilung | 🟢/🟠 | Abhängigkeitsregel eingehalten; Test-Hilfen 5–7× kopiert; ~18 000 Zeilen Stil-Code laufen ruhend mit |
| Dokumentation | 🟠 | gründlich, aber zu viel und teils veraltet: Versionen, Schema, Roadmap, Datenschutz-Abschnitt |

**Geprüft:** ganzes Repo; Stack Kotlin (Android/Compose, AGP 9, Gradle 9.9.3, Ktor-Server), Python-Werkzeuge.
Übersichts-Skript `repo_overview.py` (mit `PYTHONIOENCODING=utf-8`, sonst Absturz an der Konsole-Codierung),
`settings.gradle.kts` und alle `build.gradle.kts` der Module gegen die Abhängigkeitsregel gelesen; `./gradlew check`,
`ktlintPruefen` und `verifyRoborazziDebug` liefen (Ergebnisse im Technik-Bericht der Bestandsaufnahme).
**Nicht geprüft:** Setup-Befehle aus `docs/installation.md` (Release-Build, Signatur, Docker) nicht ausgeführt – nur
gelesen; Docker ist auf diesem Rechner nicht installiert.

## 🟠 Wichtig

### W1 · README, Roadmap und Architektur-Doku nennen alte Stände `[Doku]`
**Was passiert:** Eine neue Session (oder der Nutzer nach einer Pause) liest falsche Zahlen und plant auf falscher
Grundlage – etwa dass die Datenbank Version 10 hat oder Widgets noch „später“ kommen.
**Ursache:**
- `README.md:8` „Stand (2026-11-28, Version 3.11.0)“ – Code ist 3.14.1 (`android/app/build.gradle.kts:41`).
- `README.md:60` „Room (`foody.db` v10)“ – tatsächlich Version 11 (`FoodyDatenbank.kt:31`).
- `README.md:115–123` Datenschutz: Aufzählung endet mit einem Komma (ein Punkt fehlt/wurde gelöscht); „Berechtigungen
  nur für Kochtimer“ verschweigt `INTERNET` und `ACCESS_LOCAL_NETWORK` (`android/app/src/main/AndroidManifest.xml:5,7`).
  Gleicher Widerspruch in `docs/security.md:13` gegenüber `docs/security.md:82`.
- `docs/architecture.md:97` „Schemata 1–9 aus der v1 unter `schemas`“ – dort liegen nur 9, 10, 11; `architecture.md:904`
  sagt es richtig. `architecture.md:10` nennt beim Server noch das „KI-Gerüst“, das laut Zeile 75 entfernt ist.
  Die Modulliste oben (`architecture.md:4`) nennt `:core:erkennung` nicht.
- `docs/roadmap.md:3` „Stand: 4. November 2026“, `roadmap.md:32` Widgets unter „Später“ – es gibt fünf Widgets.
- `README.md` Tabelle `werkzeuge/` nennt nur `bls_auszug.py`; drei weitere Skripte (Stil-Assets) fehlen.
**Beleg:** beim Lesen gegen Code und Manifest abgeglichen.
**Vorschlag:** README-Kopf ohne Versionsnummer („aktuelle Version: siehe `app/build.gradle.kts`“), v10 → v11,
Datenschutz-Abschnitt aus dem Manifest neu schreiben, Roadmap auf V4 umstellen oder löschen, die drei Stellen in
`architecture.md` korrigieren. Aufwand: 4 Dateien.

### W2 · Doku-Menge übersteigt, was eine Session lesen kann `[Doku]` `[Claude Code]`
**Was passiert:** `docs/architecture.md` hat 909 Zeilen und ist ein Änderungsprotokoll je Phase statt einer
Beschreibung des Ist-Stands; dazu 18 Pläne und 19 Specs fertiger Projekte unter `docs/superpowers/` (nicht archiviert,
obwohl erledigt), `ToDoS/stile-plan.md` (1 011 Zeilen, ruht), `ToDoS/aufraeumplan.md` (326 Zeilen, fast alles ✅),
`docs/REVIEW-2026-11-15.md` (Review-Stand von vor einem Monat). Das Übersichts-Skript fand über 570 Pfadverweise in
Doku, die ins Leere zeigen – fast alle in diesen Verlaufsdokumenten. Neue Sessions verbrauchen Kontext mit Historie
und finden Widersprüche (W1).
**Vorschlag:** `architecture.md` auf den Ist-Stand je Modul kürzen (Ziel < 300 Zeilen), Verlauf in den Git-Verlauf;
fertige Pläne/Specs nach `docs/superpowers/archiv/` oder löschen; `aufraeumplan.md` und `REVIEW-2026-11-15.md`
löschen (offene Reste in `aufraeumliste.md`). Die CLAUDE.md-Regel „jede Phase: Spec + Plan + Ergebnis + Abschnitt in
architecture.md“ überdenken – sie erzeugt genau dieses Wachstum.

### W3 · Test-Hilfen mehrfach kopiert `[Tot/Doppelt]`
**Was passiert:** Ändert man eine Prüfung (z. B. „nichts abgeschnitten“), muss man sie an bis zu sieben Stellen
ändern; vergisst man eine, prüfen die Module unterschiedlich streng.
**Ursache:** `pruefeNichtsAbgeschnitten` 7×, `warteAufText` 6×, `testDatenbank` 5×, `MitSchrift` 2× in den
`TestHilfen.kt` der Feature-Module, obwohl `:core:testing` genau dafür da ist (ADR 0014).
**Beleg:** `grep` über alle `TestHilfen.kt`.
**Vorschlag:** in `:core:testing` zusammenführen (Compose-Test-Abhängigkeit dort ergänzen). Aufwand: ~8 Dateien.

### W4 · Ruhende Stile machen gut ein Drittel des App-Codes aus `[Logik]`
**Was passiert:** Von ~47 800 Zeilen Produktivcode unter `android/` liegen ~18 000 in `stil/`-Ordnern (Milchglas
eingeschlossen); 113 Dateien nennen einen ruhenden Stil. Jede Änderung an einem Bildschirm berührt mehrere Stil-
Varianten oder lässt sie zurück (in `aufraeumliste.md` selbst als „Lücken“ vermerkt). Build und Tests laufen grün.
**Vorschlag:** Kein Löschen (Nutzerentscheidung). Für V4: die Stile hinter eine klare Grenze legen (z. B. ein eigenes
Modul `:core:stile` bzw. je Feature ein Quellset), damit neue Arbeit sie nicht anfassen muss. Erst entscheiden, wenn
V4-Bildschirme geplant werden.

## 🟢 Nice-to-have
- **N1** `[Repo-Hygiene]` 25 Remote-Tracking-Refs `origin/claude/*` sind lokal noch da, auf GitHub aber gelöscht
  (`git ls-remote --heads origin` zeigt nur `main` und zwei Dependabot-Branches) – `git fetch --prune`.
- **N2** `[Repo-Hygiene]` Zwei alte Worktrees (`seiten-wischen` auf `claude/nav-log-weg`, `status-check-offene-aufgaben-…`
  auf `claude/tablet-heute-5`), beide Branches in `main`; 20 lokale `claude/*`-Branches, alle gemergt.
- **N3** `[Benennung]` `docs/architecture.md` heißt in Kleinbuchstaben, andere Leitdokumente ebenso – passt; aber
  `ToDoS/` (Groß-/Kleinschreibung gemischt) neben `docs/` ist ungewöhnlich. Nur bei einem Umbau mitziehen.
- **N4** `[Ordner]` `werkzeuge/` mischt das Daten-Werkzeug (BLS) mit drei Stil-Asset-Generatoren; README nennt nur eins.
- **N5** `[Repo-Hygiene]` Eingecheckte Binärdatei `android/core/erkennung/nativ/arm64-v8a/libfoody_erkennung.so`
  (5,4 MB) – bewusst so (CLAUDE.md), wächst aber mit jedem Neubau im Git-Verlauf.

## Was gut ist
- Abhängigkeitsrichtung `:app` → `:feature:*` → `:core:*` → `:domain`/`:api-protocol` wird eingehalten; kein
  Feature hängt von einem anderen ab (alle `build.gradle.kts` geprüft).
- `settings.gradle.kts` mit `modul(name, ordner)` und Convention-Plugins in `build-logic/` – ein neues Modul ist
  schnell und einheitlich angelegt; ein zweites App-Modul (V4-Ziel) passt in dieses Muster (`:katalog` zeigt es).
- Rechenlogik liegt fast vollständig in `:domain` (reines Kotlin, 281 JVM-Tests), Server und App teilen das Protokoll.
- `CLAUDE.md` hat 72 Zeilen, Befehle stimmen mit den Gradle-Tasks überein.

## Nebenbei aufgefallen
- Keine schweren Codeprobleme außerhalb des Struktur-Scopes; Details im Code-Review der Bestandsaufnahme.

## Vorschlag
Zuerst W1 (falsche Doku, eine Stunde), dann W2 vor Beginn von V4 (sonst liest jede V4-Session die V3-Historie),
W3 beim nächsten Test-Umbau, W4 bei der V4-Planung entscheiden. Umbauten nur nach Freigabe.

## Verlauf
- 2026-10-27 · (Datei damals ins Archiv/gelöscht, Aufräumplan B2) · Stand vor dem Umstieg auf V3
