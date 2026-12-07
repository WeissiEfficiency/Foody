# Eintragen: Menge behalten und Werte prüfen

Stand 2026-12-07, umgesetzt. Anlass ist ein Eintrag vom 2026-12-06: „Protein Shake“ über die Nährwerttabelle, frei
eingetragen mit 150 kcal und 0,44 g Eiweiß. Eiweiß hätte bei 50 g Pulver etwa 44 g sein müssen. Angelegt wurde kein
Produkt, und die Menge war weg. Der Nutzer konnte so weder die Gramm sehen noch den Fehler bemerken.

## Ziele

1. **Menge behalten (Regel 39).** Ein freier Eintrag aus einer Packung hält Menge und Einheit (g bzw. ml nach der
   Basis). Ein freier Eintrag aus den freien Feldern hält sie in g, wenn eine Menge über 0 dastand. Die Zeile im
   Tagebuch zeigt dann „50 g · 150 kcal“, wie bei Zutaten. „Zuletzt“ zeigt und übernimmt die Menge.
2. **Menge ändern.** Ändern eines freien Eintrags mit Menge zeigt die Menge über den Werten. Eine neue Menge rechnet
   die Felder im Verhältnis um: kcal ganz, Makros und Zucker aufs Zehntel, immer vom zuletzt getippten Stand aus. Gespeichert
   wird, was dasteht. Ohne Menge bleibt alles wie bisher.
3. **Werte prüfen (Regel 40).** In Bestätigen steht unter „kcal“ ein Hinweis, wenn die kcal nicht zu Eiweiß,
   Kohlenhydraten und Fett passen (4/4/9 kcal je g) – über 30 kcal und über 35 % des größeren Werts daneben. Bei einer
   Packung kommt dazu: zusammen mehr als 100 g je 100 g. Der Hinweis hält nichts auf.
4. **Anlegen sagt, was fehlt.** Ist „Als Produkt anlegen“ grau, während „Eintragen“ geht, steht darunter, was fehlt
   oder nicht passt („Zum Anlegen fehlt: Fett, Zucker“). Schlägt das Anlegen fehl, steht dort der Grund statt Stille.

## Nicht-Ziele

- Keine Room-Migration, kein Protokollfeld: `menge` und `einheit` gibt es schon, und der Server nimmt sie für jede Art.
  Kein Server-Rebuild.
- Bestehende freie Einträge ohne Menge bekommen keine nachträglich.
- Die Tabellenerkennung selbst wird hier nicht verbessert.

## Technik

- `TagebuchRepository.ausPackung` und `frei(..., menge)` schreiben `menge`/`einheit`; `aendern` behält bzw. setzt
  die Menge bei freien Einträgen.
- `EintragBearbeiten`: Menge für freie Einträge mit Menge, Umrechnen über eine kleine Hilfe mit Test.
- `:domain`: `Plausibilitaet` (kcal aus Makros, Abweichung, Summe je 100 g) mit Tests.
- `EintragenRegeln`: `kcalHinweis(e)`, `produktFehlt(e)`; `EintragenViewModel.produktAnlegen` meldet Fehler.
- Zwei PRs: 1. Menge behalten, 2. Werte prüfen und Anlegen-Meldung.
