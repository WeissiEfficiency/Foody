# Eintragen: Menge behalten und Werte prüfen – Plan

Entwurf: `docs/superpowers/specs/2026-12-07-eintragen-pruefen-design.md`. Zwei PRs gegen `main` mit Auto-Merge;
keine Room-Migration, kein Server-Rebuild.

## PR 1 – Menge behalten ✅

1. Tests zuerst: `TagebuchRepositoryTest` (Packung und frei mit Menge halten Menge und Einheit; Ändern behält bzw.
   setzt sie), `FreiWerteTextTest` (Felder im Verhältnis), `EintragenZuletztTest` (frei mit Menge).
2. `TagebuchRepository.ausPackung`/`frei`/`aendern`, `EintragenViewModel.schreiben`.
3. `EintragBearbeiten`: Menge bei freien Einträgen mit Menge, Umrechnen.
4. `zuletztInfo`/`zuletztWaehlen` mit Menge.
5. Doku: Regel 39, `docs/architecture.md`, Aufräumliste.

## PR 2 – Werte prüfen

1. Tests zuerst: `PlausibilitaetTest` (`:domain`), `EintragenPruefenTest` (Hinweis Packung und frei, „Zum Anlegen
   fehlt“, Fehlermeldung beim Anlegen).
2. `Plausibilitaet`, `kcalHinweis`, `produktFehlt`, Meldung in `produktAnlegen`.
3. Anzeige in `PackungEingabe`, `FreieFelder` und unter dem Knopf; Bilder neu aufnehmen, wo sich etwas ändert.
4. Doku: Regel 40, `docs/architecture.md`.

## Ergebnis

(folgt)
