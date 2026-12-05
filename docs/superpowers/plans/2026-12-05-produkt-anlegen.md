# Als Produkt anlegen – Plan

**Abgeschlossen am 2026-12-05.**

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
- **Ergebnis 1 (2026-12-05, #403):** wie geplant, aber je 100 auf **0,01** statt 0,1 gerundet: Nur so ergibt die
  Rückrechnung auf die Menge (bis 999 g) wieder genau, was dastand (`ProduktwerteTest.zurueckAufDieMengeStimmt`).

### 2 · Anlegen und Aktualisieren (`:core:data`)
- `ZutatenRepository.produktAnlegen(name, basis, werteJe100, stueckG, strichcode)`:
  - Name nur bereinigt, nicht `IngredientCatalog.canonicalName`.
  - Heißt schon eine Zutat so (`zutatMitNamen`), werden ihre Werte überschrieben (Basis, kJ, Eiweiß, KH, Fett,
    Zucker; Stückgewicht nur, wenn angegeben; Strichcode nur, wenn sie noch keinen hat und kein anderer ihn trägt).
  - Ergebnis die Zutat-ID.
- `TagebuchRepository.ausPackung` verliert `alsZutat`; der Zutateneintrag kommt über `ausZutat` mit der ID.
- Tests: neu, aktualisieren, „MY-Müsli Riegel“ bleibt, Strichcode nicht doppelt, Stückgewicht bleibt ohne Angabe.
- **Ergebnis 2 (2026-12-05):** `ZutatenRepository.produktAnlegen(name, werte: Packungswerte, stueckG)`, Test
  `ProduktAnlegenTest`. Der Name wird nur ohne Groß/klein verglichen, nicht über Katalog-Schreibweisen
  (`zutatMitNamen` fände für „Semmel“ das „Brötchen“). `ausPackung` ohne `alsZutat` kommt mit dem ViewModel in
  Schritt 3, damit Speichern dazwischen nicht halb umgebaut ist.

### 3 · ViewModel (`:feature:heute`)
- Eingaben: `pZucker`, `pStueckG`, `freiMenge`, `freiStueckG`, `produktId` (angelegt), ohne `alsZutat*`.
  `FotoStand.portion` → `FotoStand.gramm`.
- `produkt: ProduktKnopf` im Zustand: Text („Als Produkt anlegen“ / „„…“ aktualisieren“ / „Angelegt“), aktiv, fehlende
  Pflichtfelder.
- `produktAnlegen()` gesperrt gegen Doppeltipp; jede Feldänderung setzt `produktId` zurück.
- `speichern()`: mit `produktId` ein Zutateneintrag, sonst wie bisher.
- `freiMenge` nach Foto: rechnet unveränderte Felder um (`fuerGramm`); Gedächtnis mit Gramm.
- Tests in `EintragenViewModelTest`, `EintragenFotoTest`, Prozessende mit `nachProzessende()`.

- **Ergebnis 3 (2026-12-05):** Schritte 3 und 4 neu geschnitten, damit jeder PR für sich läuft: Schritt 3 macht den
  Weg mit Packung (Scan und Tabelle) fertig, ViewModel und Oberfläche zusammen; Schritt 4 Foto und Frei.
  - Eingaben `pZucker`, `pStueckG`, `produktId`; Häkchen `alsZutat` und `haekchenText` entfernt.
  - `EintragenZustand.produkt: ProduktKnopf` (Text, aktiv, angelegt), `produktAnlegen()` gegen Doppeltipp gesperrt;
    jede Feldänderung setzt `produktId` zurück. `formularWerte` nimmt Zucker aus dem Feld.
  - `ausPackung` ohne `alsZutat`: immer frei; mit `produktId` trägt Eintragen die Zutat über `ausZutat` ein.
  - Bestätigen: Felder ohne „optional“, leere Pflichtfelder sagen „Zum Anlegen nötig“, Stückfeld nur bei je 100 g,
    der Knopf (Umriss, volle Breite) unter der Mahlzeit.
  - Tests: `EintragenPackungTest` (Knopftext, Pflichtfelder, Anlegen und Eintragen, Ändern danach, Doppeltipp,
    Prozessende), `ProduktAnlegenTest.basisMlUndGenaueKj`.

### 4 · Bestätigen: Scan, Tabelle, Foto, Frei
- `PackungEingabe`: Felder Zucker und „1 Stück = … g (optional)“, Knopf statt Häkchen, „Zum Anlegen nötig“ am leeren
  Pflichtfeld.
- `FreieFelder`: „Menge (geschätzt)“ bzw. „Menge“, „1 Stück = … g (optional)“, Knopf; Chips klein · normal · groß weg.
- `FotoPortion`, `mal(faktor)` und Gedächtnisfeld `portion` entfernen.
- Robolectric-Tests der vier Wege, Bilder.

- **Ergebnis 4 (2026-12-05):**
  - Eingaben `freiMenge` und `freiStueckG`; `FotoStand.gramm` statt `portion`, `FotoPortion` und `mal(faktor)` entfernt.
  - Eine neue Menge rechnet nach einem Foto unveränderte Felder um (`fuerGramm`). Die Menge gilt nur so lange als
    geschätzt (Beschriftung „Menge (geschätzt)“, Markierung, Hinweis „bitte prüfen“), wie sie der Schätzung gleicht.
  - Frei und Foto rechnen die Werte der Menge mit `Produktwerte` auf 100 g um; Quelle „Eigene Angabe“.
  - `FotoGedaechtnis.merken` ohne Portion, merkt die Gramm mit; alte Einträge ohne Gramm bleiben lesbar.
  - Tests: `EintragenProduktTest`, `EintragenFotoTest.mengeAusDemFoto…`/`ohneGeschaetzteMenge…`,
    `EintragenSeiteTest.mengeInGrammRechnetUm`, `FotoGedaechtnisTest.alterEintragOhneGramm`.

### 5 · Das nächste Mal
- `zutatWaehlen` und `imKatalog`: Zutat mit eigenem Stückgewicht startet in Stück mit Menge „1“.
- Test: angelegter Riegel mit 40 g je Stück → Suche findet ihn, „1 Stück“, = 180 kcal.
- **Ergebnis 5 (2026-12-05):** wie geplant; gilt für jede Zutat mit Stückgewicht, die sich in Stück rechnen lässt
  (je 100 ml braucht die Dichte), und für BLS-Treffer mit Stückgewicht (Menge „1“). Tests
  `EintragenViewModelTest.zutatMitStueckgewichtStartetMitEinemStueck`, `EintragenProduktTest.beimNaechstenMalEinStueck`.

### 6 · Alle Stile
- Knöpfe „Als Produkt anlegen“ und „Eintragen“ in voller Breite untereinander, Text mittig in einer Zeile
  (`FoodyKnopf` und Stilknöpfe prüfen), Handy und Tablet, Schrift 130 %.
- Test `pruefeNichtsAbgeschnitten` je Stil, Bilder neu aufnehmen.
- **Ergebnis 6 (2026-12-05):** `ProduktKnopfStileTest` prüft alle Stile und Varianten (Handy 100/130 %, Tablet 130 %):
  beide Knöpfe gleich breit, Text in einer Zeile, waagrecht und senkrecht mittig. Er schlug zuerst fehl: Sage Immersiv
  brach „„MY-Müsli Riegel“ aktualisieren“ bei 130 % um. Der Knopf heißt darum **„Produkt aktualisieren“** (der Name
  steht darüber). Grauen: „Eintragen“ steht mit dem Siegel davor, mittig ist beides zusammen; der Schwung unter dem
  Text gehört zum Text. Bilder `eintragen_<stil>_produkt.png`.

### 7 · Doku
- `docs/architecture.md`, Regel 29/37 mit Tests, README-Zeile, Spec „Umgesetzt“, Plan abschließen.
- **Ergebnis 7 (2026-12-05):** Abschnitt „Als Produkt anlegen“ in `docs/architecture.md`, Scan- und Fotoabschnitt
  nachgezogen, README, Spec „Umgesetzt“ mit den Abweichungen.
