# Zucker als eigene Tageskennzahl

Stand 2026-12-03. Folgt auf „Seiten wischen“ (ADR 0023, fertig mit #390). **Umgesetzt** bis 2026-12-05 (#392–#398);
den Ist-Stand beschreiben `docs/architecture.md` und Regel 36 in `docs/domain-rules.md`.

## Absicht

Der Nutzer will sehen, wie viel Zucker er am Tag gegessen hat, gemessen an einem Richtwert, so selbstverständlich wie
kcal, Eiweiß, Kohlenhydrate und Fett. Die Zutaten kennen Zucker schon (BLS, Packung, Scan); im Tagebuch geht er
bisher verloren, weil ein Eintrag nur Energie und die drei Makros festhält (ADR 0007).

## Richtwert (geprüft 2026-12-03)

- WHO (2015) und das Konsensuspapier von DGE, DAG und DDG (2018) empfehlen **freie Zucker unter 10 % der
  Energiezufuhr**. Bei 2.000 kcal sind das 200 kcal ÷ 4 kcal/g = **50 g**. Die Grammzahl ist eine Umrechnung, keine
  eigene Angabe der Papiere. Unter 5 % ist bei der WHO nur eine bedingte Empfehlung.
- Freie Zucker sind zugesetzter Zucker sowie Zucker in Honig, Sirup und Saft. Zucker in frischem Obst, Gemüse und Milch
  zählt nicht dazu.
- Foody kennt nur **Gesamtzucker**, also auch den aus Obst und Milch (BLS „SUGAR Zucker“, „Zucker“ auf Packungen und
  bei Open Food Facts). Freie Zucker lassen sich daraus nicht verlässlich herausrechnen.
- Die EU-Referenzmenge für Gesamtzucker auf Packungen (LMIV, Anhang XIII) ist 90 g.
- **Entscheidung des Nutzers:** Gemessen wird der Gesamtzucker an **10 % des kcal-Ziels**:
  `Richtwert (g) = kcal-Ziel × 0,10 ÷ 4`, auf ganze Gramm gerundet; ohne kcal-Ziel gilt die Basis 2.000 kcal (50 g).
  Das ist bewusst streng, weil Obst- und Milchzucker mitzählen.
- In der App heißt es **„Richtwert“**, nicht Grenze oder Ziel. Ein kurzer Hinweis erklärt, dass Obst und Milch
  mitzählen (Info-Text in den Einstellungen oder am Wert).

## Ziele

1. **Festhalten:** Jeder Tagebucheintrag bekommt `zucker` (g, `null` = unbekannt).
   - Rezept- und Zutateinträge rechnen ihn beim Eintragen mit, wie die Makros.
   - Beim Ändern von Portionen oder Menge wird er skaliert wie die anderen Werte (ADR 0007).
   - Freie Einträge bekommen ein **optionales Feld „Zucker (g)“** (leer = unbekannt). Das gilt auch für die
     Mahlzeit aus Foto: Das Feld bleibt leer, die KI schätzt keinen Zucker.
2. **Alte Einträge einmal nachrechnen:** Nach dem Update ergänzt die App bei Rezept- und Zutateinträgen ohne Zucker
   den Wert.
   - Gerechnet wird aus dem heutigen Rezept bzw. der heutigen Zutat für die gespeicherten Portionen bzw. die Menge.
   - Fehlt Rezept oder Zutat oder deren Zucker, bleibt der Wert unbekannt. Freie Einträge bleiben unbekannt.
   - Der Nachtrag läuft einmal je Gerät (Merker in den Prefs, wie `BlsDichteNachtragen`). Er setzt `updatedAt`, damit
     der Wert synchronisiert; beide Geräte rechnen aus denselben Daten dasselbe.
3. **Summen:** Tag und Mahlzeit summieren Zucker. Fehlt er bei einem Eintrag mit Essen, ist die Summe
   unvollständig und wird als „mind. 32 g“ angezeigt, wie die kcal mit „≥“ (Regel 24). Umgesetzt: der Tag mit „mind.“,
   Mahlzeit und Eintrag mit „≥“ neben ihren kcal.
4. **Anzeige:**
   - **Heute** in allen sieben Stilen (Immersiv und Ruhig, Handy und Tablet): Zucker steht neben bzw. unter Eiweiß,
     KH und Fett, mit Balken oder der Bildsprache des Stils bis zum Richtwert, etwa „Zucker 32 / 50 g“. Über dem
     Richtwert läuft der Balken voll und die Zahl steht in der Warnfarbe des Stils, ohne Alarm.
   - **Tagebuch:** In der Tagesbilanz und je Mahlzeit, dazu je Eintrag die Gramm Zucker in der Zeile (bei unbekannt
     nichts).
5. **Daten mitnehmen:** Room-Spalte mit Migration und Migrationstest, Sicherung (alte Sicherungen ohne Feld lesen),
   Sync-Payload `zucker` mit Prüfung (nicht negativ).

## Nicht-Ziele

- Kein Widget (Kalorien-Widget bleibt, wie es ist).
- Kein „freier Zucker“ je Zutat und keine Markierung „zugesetzt“.
- Kein eigenes Zuckerziel in den Einstellungen; der Richtwert folgt dem kcal-Ziel.
- Keine Zuckerwerte im Wochenplan oder in der Rezeptliste. Die Nährwerttabelle im Rezept zeigt Zucker schon.
- Keine Warnungen, Benachrichtigungen oder Farben, die Essen verbieten.

## Anti-Ziele (wäre ein Fehlschlag, auch wenn es läuft)

- Ein alter Eintrag ändert durch den Nachtrag kcal, Eiweiß, KH oder Fett (nur `zucker` darf sich ändern).
- Unbekannter Zucker zählt als 0 g, ohne dass die Summe als unvollständig gezeigt wird.
- Der Nachtrag läuft bei jedem Start erneut oder erzeugt bei jedem Start Sync-Verkehr.
- Ein alter Server verwirft oder verfälscht das neue Feld. Er speichert Payloads als JSON und lässt unbekannte Felder
  durch, also reicht er zum Sync; der Rebuild bringt nur die Prüfung.
- Heute wird bei Schrift 130 % abgeschnitten oder in einem Stil gequetscht.

## Technik in Kürze

- `:domain`:
  - `Naehrwerte.zucker`, `Summe.zucker` und `Summe.zuckerVollstaendig`.
  - `Tagebuch.naehrwerteRezept` nimmt `Nutrient.SUGAR_G` mit; `skaliert` und `freiWerte` behandeln Zucker wie die
    Makros.
  - Neu `zuckerRichtwert(kcalZiel: Int?): Int`.
  - Neue Regel in `docs/domain-rules.md` mit Tests.
- `:core:data`:
  - Room 10 → 11 (`tagebuch_eintrag.zucker`, nullable), Migration und Test.
  - Abbildung, Sicherung, Sync-Abbildung, `ZuckerNachtragen` nach dem Muster von `BlsDichteNachtragen`.
- `:api-protocol`: `TagebuchPayload.zucker`, `PayloadValidator` prüft nicht negativ. Server-Rebuild für die Prüfung.
- `:feature:heute`: Eintragen frei, Eintrag ändern, Heute-Szenen, Tagebuch.
