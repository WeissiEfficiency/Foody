# „Zuletzt“ beim Eintragen

Stand 2026-12-05, umgesetzt. Aus dem Review vom 2026-12-05 (Quality of Life); Wunsch des Nutzers.

## Absicht

Vieles isst der Nutzer immer wieder (Kaffee, Frühstück, ein Riegel, ein Lieblingsrezept). Heute heißt das jedes Mal
Scannen, Fotografieren oder Suchen. Erfassen zeigt deshalb die zuletzt eingetragenen Sachen; ein Tipp öffnet Bestätigen
mit der Menge vom letzten Mal.

## Ziele

1. **Abschnitt „Zuletzt“ in Erfassen**, nur ohne Suchtext, unter „Geplant“ und über „Rezepte“. Höchstens 6 Zeilen,
   jüngste zuerst (nach dem Anlegen, nicht nach dem Tag des Eintrags).
2. **Je Sache eine Zeile:** je Rezept, je Zutat (gescannte Produkte eingeschlossen) und je freiem Namen (ohne
   Groß/klein) nur der jüngste Eintrag. Geplantes zählt als sein Rezept.
3. **Nebenzeile:** Menge vom letzten Mal und ihre kcal („2 Portionen · 1434 kcal“, „250 g · 896 kcal“), frei nur
   „120 kcal“.
4. **Antippen:** Bestätigen wie beim letzten Mal – Rezept mit seinen Portionen, Zutat mit Menge und Einheit, Freies mit
   Name, kcal, Makros und Zucker (aufs Zehntel). Tag und Mahlzeit bleiben die der Seite. Gespeichert wird erst mit
   „Eintragen“.
5. **Nur, was sich wieder eintragen lässt:** kein gelöschtes oder archiviertes Rezept, keine Zutat, die nicht mehr im
   Katalog steht, kein Eintrag ohne Portionen bzw. Menge und Einheit, kein freier ohne Namen oder kcal.
6. **Alle sieben Stile:** Die Zeilen sind dieselben wie bei den übrigen Treffern (Sage mit Rune und Nebenzeile).

## Nicht-Ziele

- Keine Häufigkeit, kein Anheften, kein Entfernen aus der Liste. Wer etwas nicht mehr isst, rutscht von selbst heraus.
- Kein Eintragen mit einem einzigen Tipp ohne Bestätigen.
- Keine Room-Migration, kein Protokollfeld, kein Server-Rebuild.

## Technik

- `TagebuchDao.juengste(anzahl)` (die 200 jüngsten nach `createdAt`), `TagebuchRepository.juengste()`.
- `zuletzt(...)` in `:core:data` (`tagebuch/Zuletzt.kt`): zusammenfassen und filtern, Regel 38.
- `EintragenViewModel`: `EintragenZustand.zuletzt`, `zuletztWaehlen(id)`; `zuletztInfo` in `EintragenRegeln.kt`.
- Tests: `ZuletztTest`, `TagebuchRepositoryTest.juengsteNachAnlegen`, `EintragenZuletztTest`, Bilder
  `eintragen_<stil>_erfassen_zuletzt`.
