# Als Produkt anlegen – Plan

Entwurf: `docs/superpowers/specs/2026-12-05-produkt-anlegen-design.md`. Je Schritt ein kleiner PR gegen `main` mit
Auto-Merge, jede Rechenregel mit einem Test, der vorher fehlschlägt. Kein Schritt braucht eine Room-Migration oder
einen Server-Rebuild (Produkte sind Zutaten; Stückgewicht und Zucker gehen schon durch Sync und Sicherung).

## Schritte

### 1 · Rechenkern (`:domain`)
- `FotoVorschlag.gramm: Int?` (Standard `null`): `FotoErkennung.vorschlag` summiert `ingredients[].grams`; nur wenn
  jede Zutat 1–2.000 g und die Summe 1–3.000 g hat, sonst `null`.
- `FotoVorschlag.fuerGramm(neu: Int)`: rechnet kcal (ganzzahlig) und Makros (0,1 g) im Verhältnis `neu / gramm` um;
  ohne `gramm` unverändert. `FotoPortion` und `mal(faktor)` fallen in Schritt 4 weg, wenn niemand sie mehr nutzt.
- `Produktwerte.je100(wert, menge)`: Wert der Menge auf 100 g bzw. ml, 0,1 g, kaufmännisch gerundet; kcal → kJ nach
  der Energie-Regel.
- Regel 29 angepasst (Gramm statt Portion), neue Regel 37 (Produkt anlegen: Pflichtfelder, je 100, Name bleibt).
- Tests in `FotoErkennungTest` und neu `ProduktwerteTest`.

### 2 · Anlegen und Aktualisieren (`:core:data`)
- `ZutatenRepository.produktAnlegen(name, basis, werteJe100, stueckG, strichcode)`:
  - Name nur bereinigt, nicht `IngredientCatalog.canonicalName`.
  - Heißt schon eine Zutat so (`zutatMitNamen`), werden ihre Werte überschrieben (Basis, kJ, Eiweiß, KH, Fett,
    Zucker; Stückgewicht nur, wenn angegeben; Strichcode nur, wenn sie noch keinen hat und kein anderer ihn trägt).
  - Ergebnis die Zutat-ID.
- `TagebuchRepository.ausPackung` verliert `alsZutat`; der Zutateneintrag kommt über `ausZutat` mit der ID.
- Tests: neu, aktualisieren, „MY-Müsli Riegel“ bleibt, Strichcode nicht doppelt, Stückgewicht bleibt ohne Angabe.

### 3 · ViewModel (`:feature:heute`)
- Eingaben: `pZucker`, `pStueckG`, `freiMenge`, `freiStueckG`, `produktId` (angelegt), ohne `alsZutat*`.
  `FotoStand.portion` → `FotoStand.gramm`.
- `produkt: ProduktKnopf` im Zustand: Text („Als Produkt anlegen“ / „„…“ aktualisieren“ / „Angelegt“), aktiv, fehlende
  Pflichtfelder.
- `produktAnlegen()` gesperrt gegen Doppeltipp; jede Feldänderung setzt `produktId` zurück.
- `speichern()`: mit `produktId` ein Zutateneintrag, sonst wie bisher.
- `freiMenge` nach Foto: rechnet unveränderte Felder um (`fuerGramm`); Gedächtnis mit Gramm.
- Tests in `EintragenViewModelTest`, `EintragenFotoTest`, Prozessende mit `nachProzessende()`.

### 4 · Bestätigen: Scan, Tabelle, Foto, Frei
- `PackungEingabe`: Felder Zucker und „1 Stück = … g (optional)“, Knopf statt Häkchen, „Zum Anlegen nötig“ am leeren
  Pflichtfeld.
- `FreieFelder`: „Menge (geschätzt)“ bzw. „Menge“, „1 Stück = … g (optional)“, Knopf; Chips klein · normal · groß weg.
- `FotoPortion`, `mal(faktor)` und Gedächtnisfeld `portion` entfernen.
- Robolectric-Tests der vier Wege, Bilder.

### 5 · Das nächste Mal
- `zutatWaehlen` und `imKatalog`: Zutat mit eigenem Stückgewicht startet in Stück mit Menge „1“.
- Test: angelegter Riegel mit 40 g je Stück → Suche findet ihn, „1 Stück“, = 180 kcal.

### 6 · Alle Stile
- Knöpfe „Als Produkt anlegen“ und „Eintragen“ in voller Breite untereinander, Text mittig in einer Zeile
  (`FoodyKnopf` und Stilknöpfe prüfen), Handy und Tablet, Schrift 130 %.
- Test `pruefeNichtsAbgeschnitten` je Stil, Bilder neu aufnehmen.

### 7 · Doku
- `docs/architecture.md`, Regel 29/37 mit Tests, README-Zeile, Spec „Umgesetzt“, Plan abschließen.
