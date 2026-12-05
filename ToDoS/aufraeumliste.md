# Aufräumliste

Laufende Liste statt Repo-Durchsicht: Am Ende jedes Projekts kommt hier hinzu, was neu ist, was dadurch
wahrscheinlich veraltet und wann es entfernt werden kann. Beim Aufräumen wird nur diese Liste geprüft und
abgearbeitet; Erledigtes wandert mit Datum und PR nach unten.

Art: **neu** (bleibt, nur zur Orientierung) · **veraltet** (wahrscheinlich überholt, prüfen) · **entfernbar** (kann
weg, sobald die Bedingung erfüllt ist).

## Offen

| Art | Was | Wo | Wann / Bedingung | Projekt |
|---|---|---|---|---|
| neu | „Als Produkt anlegen“: `ProduktKnopf`, `Produktwerte.je100`, `ZutatenRepository.produktAnlegen`, Foto in Gramm (`FotoVorschlag.fuerGramm`) | `:feature:heute`, `:domain`, `:core:data` | – | Produkt anlegen (#403–#409) |
| veraltet | Alte Gedächtnis-Einträge ohne `gramm` werden noch gelesen | `FotoGedaechtnis.kt` (Lesen von `gramm`) | Kann bleiben (eine Zeile); weg, wenn das Gedächtnis einmal neu angelegt wird | Produkt anlegen |
| entfernbar | `EintragenViewModel.kt` hat 802 Zeilen (Ende November 682) | `:feature:heute/tagebuch` | Aufteilen (Packung, Foto/Frei, Produkt) – ohne Verhaltensänderung | Produkt anlegen |
| veraltet | Dependabot-PRs #400 (Actions) und #401 (Temurin 24, keine LTS) offen | GitHub | Bewusst gelassen (Nutzer 2026-12-05); schließen oder mergen, wenn Zeit ist | Aufräumplan S3 |

## Erledigt

| Datum | Was | PR |
|---|---|---|
| 2026-12-05 | KDoc „Häkchen“ in `FotoErkennung.kt` und `EintragenViewModel.packungUebernehmen` auf den Knopf umgestellt | Aufräumen 1 |
| 2026-12-05 | `zutatMitNamen` (`ZutatSuche.kt`) samt Test entfernt – seit „Als Produkt anlegen“ ungenutzt | Aufräumen 1 |
| 2026-12-05 | Spec und Plan „Foto Phase 6“ als teilweise überholt markiert (Chips → Gramm) | Aufräumen 1 |
| 2026-12-05 | Sechs Lint-Hinweise aus dem Review: geprüft, Lint meldet keine mehr | Aufräumen 1 |
| 2026-12-05 | Doppeltipp-Schutz für alle Tipps, die eine Seite öffnen (`oeffnen`) | Aufräumen 1 |
| 2026-12-05 | `SyncSpeicher.kt` (803 → 640 Zeilen): Paketbau nach `SyncPaketbau`, Fragen an lokale Datensätze nach `LokaleDatensaetze` | Sync-Speicher teilen |
| 2026-12-05 | Gemergte lokale Branches gelöscht, `git gc`; GitHub löscht Head-Branches schon selbst | – |
| 2026-12-05 | `android.overridePathCheck` aus `~/.gradle/gradle.properties` entfernt (S11) | – |
