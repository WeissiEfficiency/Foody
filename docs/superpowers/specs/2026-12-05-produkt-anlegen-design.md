# Als Produkt anlegen

Stand 2026-12-05. Folgt auf „Zucker“ (#392–#399). Skizze 3 (Knöpfe volle Breite, Text mittig in einer Zeile) vom
Nutzer am 2026-12-05 freigegeben. **Umgesetzt** am 2026-12-05 (#403–#409); den Ist-Stand beschreiben
`docs/architecture.md` („Als Produkt anlegen“) und Regel 37. Abweichungen: Der Knopf heißt „Produkt aktualisieren“
ohne Namen (mit Namen brach er bei 130 % um), der Name wird nur ohne Groß/klein verglichen, und je 100 wird auf 0,01
gerundet.

## Absicht

Was der Nutzer gerade einträgt, soll er mit einem Tipp als eigenes Produkt speichern können, damit er es das nächste
Mal einfach findet – etwa „MY-Müsli Riegel“. Das geht direkt in Bestätigen, auf allen vier Wegen: Scannen,
Nährwerttabelle, Foto (KI) und Frei eintragen. Der Umweg über Einstellungen → Katalog entfällt.

## Ziele

1. **Ein Knopf „Als Produkt anlegen“** in Bestätigen, über „Eintragen“. Er ersetzt auf dem Scan-Weg das Häkchen
   „Als Zutat speichern“; es gibt kein Häkchen und keinen eigenen Kasten.
   - Er speichert den Namen und die Werte, die darüber stehen, als Zutat im Katalog (ein Produkt ist eine Zutat).
   - Danach zeigt er „✓ Angelegt“ und ist gesperrt, bis sich ein Feld ändert.
   - Gibt es den Namen schon (ohne Groß/klein, wie `zutatMitNamen`), heißt er „Produkt aktualisieren“ (umgesetzt; geplant
     war „„MY-Müsli Riegel“ aktualisieren“) und überschreibt die Werte dieser Zutat.
   - „Eintragen“ bleibt davon getrennt. Ist das Produkt angelegt, wird es als Zutateneintrag in der Menge eingetragen
     (wie heute nach dem Häkchen), sonst wie bisher.
2. **Zum Anlegen nötig:** Name, Menge (g bzw. ml), kcal, Eiweiß, Kohlenhydrate, Fett und Zucker. Fehlt etwas, ist der
   Knopf grau und das leere Pflichtfeld sagt „Zum Anlegen nötig“. Eintragen geht trotzdem; für den Eintrag bleiben
   Makros und Zucker optional wie bisher.
3. **Optional:** „1 Stück = … g“ und Nährwerte, die später dazukommen.
4. **Der Name bleibt, wie getippt** (nur Leerraum bereinigt): „MY-Müsli Riegel“ wird nicht auf einen Katalognamen
   wie „Müsli“ vereinheitlicht.
5. **Werte je 100 g:** Scan und Tabelle liefern sie schon so. Foto und Frei rechnen die Werte der Menge auf 100 g um
   (kcal → kJ nach der Energie-Regel, Makros und Zucker auf 0,1 g, kaufmännisch gerundet).
6. **Foto in Gramm statt klein · normal · groß:**
   - Das Modell schätzt die Zutaten schon mit Gramm (`ingredients[].grams`). Deren Summe ist die „Menge (geschätzt)“.
   - Ändert der Nutzer die Gramm, rechnet Foody kcal, Makros und Zucker im Verhältnis um – nur Felder, die noch dem
     angezeigten Wert gleichen (wie bisher bei der Portion).
   - Fehlen plausible Gramm (je Zutat 1–2.000 g, Summe 1–3.000 g), bleibt die Menge leer; dann rechnet nichts um.
   - Die Chips klein · normal · groß fallen weg.
   - Das Gedächtnis eigener Korrekturen merkt sich die Gramm mit; ältere Einträge ohne Gramm gelten weiter.
7. **Das nächste Mal:** Die Suche findet das Produkt (eigene Zutaten stehen wie bisher über dem BLS). Kennt eine Zutat
   aus dem Katalog ihr Stückgewicht, startet sie mit „1 Stück“ statt in Gramm – wie schon ein BLS-Treffer mit
   Stückgewicht.
8. **Alle sieben Stile, Handy und Tablet:** Die Knöpfe stehen in voller Breite untereinander, der Text mittig in einer
   Zeile, auch bei Schrift 130 %.

## Nicht-Ziele

- Kein eigener Produkttyp und keine neue Tabelle: Produkte sind Zutaten (`ZutatEntity`), mit Sync und Sicherung wie
  bisher. Keine Room-Migration, kein Server-Rebuild.
- Kein Anlegen aus Rezept- oder Geplant-Einträgen und kein Anlegen aus „Eintrag ändern“.
- Keine Änderung am Katalog in den Einstellungen; dort lässt sich ein Produkt weiter ändern oder löschen.
- Keine neue Anweisung ans Modell: Die Gramm stehen schon in der Antwort.

## Folge für den Scan

Bisher war das Häkchen bei neuen Namen vorbelegt: Jeder Scan legte die Packung samt Strichcode an, und der nächste
Scan fand sie im Katalog. Mit dem Knopf geschieht das nur noch, wenn der Nutzer ihn antippt. Ohne Antippen wird ein
freier Eintrag gespeichert und der Strichcode nicht gemerkt (der nächste Scan fragt wieder Open Food Facts).

## Anti-Ziele (wäre ein Fehlschlag, auch wenn es läuft)

- Ein angelegtes Produkt hat andere Werte, als darüber standen (umgerechnet auf die Menge stimmt es aufs Gramm genau).
- Der Name wird verändert oder vereinheitlicht.
- „Aktualisieren“ legt eine zweite Zutat mit demselben Namen an.
- Ein Doppeltipp legt zwei Produkte an.
- Text im Knopf bricht um, wird abgeschnitten oder sitzt nicht mittig – in einem Stil oder bei 130 %.
- Eingaben (Menge, Stückgewicht, „angelegt“) gehen bei einem Prozessende verloren.

## Technik in Kürze

- `:domain`: `FotoVorschlag.gramm: Int?` aus der Summe der Zutat-Gramm; `fuerGramm(neu)` statt `mal(faktor)` für die
  Portion; `je100(wert, menge)` zum Umrechnen; Regel 29 angepasst, neue Regel 37.
- `:core:data`: `ZutatenRepository.produktAnlegen(...)` legt an oder aktualisiert nach Namen, mit Zucker,
  Stückgewicht und Strichcode; Ergebnis die Zutat-ID.
- `:core:erkennung`: `FotoGedaechtnis` speichert `gramm` mit.
- `:feature:heute`: `EintragenViewModel` (Mengen- und Stückfelder, Stand des Knopfs, `produktAnlegen()`),
  `PackungEingabe` (Zucker- und Stückfeld, Knopf statt Häkchen), `FreieFelder` (Menge, Stück, Knopf, ohne Chips),
  `zutatWaehlen` mit Stück.
