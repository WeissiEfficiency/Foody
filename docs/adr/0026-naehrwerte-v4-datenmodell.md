# ADR 0026: Nährwerte für V4 – Mikros, Herkunft, Produkte und Open Food Facts

Status: angenommen (2026-12-16, V4 Schritt 3, V1). Ergänzt ADR 0007 (festgehaltene Nährwerte), 0008 (Open Food Facts),
0018 (BLS-Auszug) und ändert Regel 32 in einem Punkt (Tippfehler-Toleranz in der Suche).

**Kontext:** Foody kennt 7 Nährwerte (Energie, Eiweiß, Kohlenhydrate, Fett, Ballaststoffe, Zucker, Salz). Das Tagebuch
hält davon nur 5 fest, ohne Herkunft und ohne „geschätzt“ (Prüfbericht V3, 🔴). Für V4 fehlen gesättigte Fette,
Natrium, Alkohol und die wichtigsten Vitamine und Mineralstoffe; Health Connect (V11) und der Wochenüberblick (V12)
brauchen sie. Treffer aus Open Food Facts werden heute normale Zutaten; das Konzept verlangt eine eigene Tabelle
(ODbL). Der BLS 4.0 liefert die neuen Werte fast vollständig (Abdeckung über alle 7.140 Lebensmittel gemessen):

| Nährstoff | BLS-Spalte | Einheit | im BLS vorhanden |
|---|---|---|---|
| Gesättigte Fettsäuren | `FASAT` | g | 99,7 % |
| Alkohol | `ALC` | g | 97,5 % |
| Natrium | `NA` | mg | 99,4 % |
| Vitamin A (Retinol-Aktivitäts-Äquivalent) | `VITAA` | µg | 99,9 % |
| Vitamin D | `VITD` | µg | 98,1 % |
| Vitamin E (Alpha-Tocopherol) | `VITE` | mg | 97,5 % |
| Vitamin K | `VITK` | µg | 94,8 % |
| Vitamin B1 (Thiamin) | `THIA` | mg | 99,0 % |
| Vitamin B2 (Riboflavin) | `RIBF` | mg | 98,8 % |
| Niacin (Äquivalent) | `NIAEQ` | mg | 99,9 % |
| Vitamin B6 | `VITB6` | µg im BLS, gespeichert in mg | 98,3 % |
| Folat (Äquivalent) | `FOL` | µg | 99,9 % |
| Vitamin B12 | `VITB12` | µg | 97,1 % |
| Vitamin C | `VITC` | mg | 94,1 % |
| Kalium | `K` | mg | 99,7 % |
| Calcium | `CA` | mg | 99,7 % |
| Magnesium | `MG` | mg | 99,6 % |
| Phosphor | `P` | mg | 99,6 % |
| Eisen | `FE` | mg | 99,6 % |
| Zink | `ZN` | mg | 99,2 % |
| Jod | `ID` | µg | 87,2 % |

Die Auswahl folgt dem, was Health Connect annimmt und die DGE als Referenzwert führt. Nicht aufgenommen: Pantothensäure,
Biotin, Kupfer, Mangan, Fluorid, Chrom, Molybdän, Chlorid (selten relevant), Fettsäuren im Einzelnen, Cholesterin,
Aminosäuren.

**Entscheidung:**

1. **21 neue Nährstoffe** wie in der Tabelle. Sie kommen in `Nutrient` (`:domain`), jeder mit fester Einheit
   (g, mg oder µg) je 100 g bzw. 100 ml. Fehlend heißt weiter „unbekannt“, nie 0.
2. **Gespeichert in Spalten**, wie die bisherigen Werte: 21 neue Spalten in `ingredient`, dazu Ballaststoffe, Salz und
   die 21 in `tagebuch_eintrag`. Eine Abbildung `Nutrient` ↔ Spalte steht an einer Stelle im Code; Repositories,
   Sicherung und Sync gehen über sie, nicht Feld für Feld.
3. **Zutat und Produkt im Katalog:** `ingredient` bekommt `art` (`ZUTAT` = Grundlebensmittel, `PRODUKT` = Packung oder
   Marke) und `marke`. Die Migration macht alles mit Strichcode zum Produkt, den Rest zur Zutat. „Als Produkt anlegen“
   speichert immer ein Produkt, auch ohne Strichcode (Entscheidung vom 22.12.; vorher Gespeichertes bleibt, wie es
   ist). Eintragen, Suche und Katalog zeigen den Unterschied; Rezepte bleiben, wie sie sind.
4. **Herkunft als feste Liste** statt nur Freitext, in Katalog und Tagebuch: `EIGENE_ANGABE`, `STARTDATEN`, `BLS`,
   `OPEN_FOOD_FACTS`, `NAEHRWERTTABELLE` (Foto der Packung), `KI_SCHAETZUNG` (Teller-Foto), `REZEPT` (aus mehreren
   Zutaten). Dazu `herkunftCode` (BLS-Code oder Strichcode). Der Freitext `nutrientSource` bleibt als Detail. Die
   Migration ordnet vorhandene Freitexte zu („BLS 4.0 (MRI): …“ → `BLS`, „Näherungswert (Startdaten)“ →
   `STARTDATEN`, Open Food Facts → `OPEN_FOOD_FACTS`, sonst `EIGENE_ANGABE`). Von Hand geänderte Werte werden
   `EIGENE_ANGABE`; nur `OPEN_FOOD_FACTS` bleibt, mit dem Zusatz „, von Hand geändert“ im Freitext statt in einer
   eigenen Spalte (Entscheidung vom 22.12.).
5. **Tagebuch hält alles fest:** alle 28 Nährwerte, Herkunft, `herkunftCode` und `geschaetzt` (Teller-Foto, geschätztes
   Stückgewicht nach Regel 34). Was nur für einen Teil eines Eintrags bekannt ist, steht in `unvollstaendig` (Liste
   der Nährstoffe); Summen zeigen dafür „mind.“ (V3). `vollstaendig` und `zuckerVollstaendig` bleiben und werden aus
   der Liste mitgeführt, damit alte Sicherungen und ein zweites Gerät mit älterer App nichts falsch lesen.
6. **Alte Einträge** bekommen Ballaststoffe, Salz und die neuen Werte einmal je Gerät nachgetragen, nach dem Muster
   von `ZuckerNachtragen`: aus der heutigen Zutat bzw. dem heutigen Rezept, nur wo es sie noch gibt; die
   festgehaltenen Werte von Energie und Makros bleiben unverändert (ADR 0007). Die Herkunft alter Einträge bleibt
   leer („vor V4“).
7. **Open Food Facts in eigener Tabelle `off_produkt`:** Strichcode als Schlüssel, Name, Marke, Packungsgröße, Basis,
   dieselben Nährwerte, Abrufzeit. Jeder Treffer aus Barcode- oder Namenssuche wird dort gemerkt und ist danach
   offline in der Suche. Wer ein Produkt ändern will, übernimmt es als eigenes Produkt in den Katalog. Die Herkunft
   `OPEN_FOOD_FACTS` bleibt sichtbar, nach einer Änderung von Hand als „Open Food Facts, geändert“. Die Quelle nennt
   jede Zeile: Treffer der Suche (auch eigene Produkte aus dem Katalog), Zutatenkatalog und Tagebuch (dort ohne
   „geändert“). Die Lizenz (ODbL) steht im Zutat-Editor und in den Einstellungen.
8. **Startdaten bekommen BLS-Codes:** Jede der 379 Startzutaten wird einem BLS-Lebensmittel zugeordnet und nimmt
   dessen Werte (Makros und Mikros); Stückgewichte werden geprüft (Ei ohne Schale). Ausnahmen ohne passenden BLS-Eintrag
   behalten ihre Werte und sind im Code begründet. Auf dem Handy werden nur Zutaten nachgezogen, die noch die alten
   Startwerte haben (V14, deine Freigabe vom 16.12.); dasselbe gilt für Zutaten, die aus dem BLS übernommen und nicht
   geändert wurden. Umgesetzt mit Startdaten 12 (21.12.): 305 von 386 Startzutaten nehmen ihren BLS-Eintrag
   (`StartdatenBls`); Lammkeule (Schweizer Nährwertdatenbank) und Hähnchenkeule (USDA) kommen mit Mikros aus anderen
   amtlichen Datenbanken; 79 Ausnahmen (Gewürze, Mischungen, Fertigprodukte, Sammelnamen wie „Brot“) behalten ihre
   Werte ohne Mikros. Neu sind Sorten, die der BLS führt: Raps- und Sonnenblumenöl, Roggen- und Weizenmischbrot, grüne
   und schwarze Oliven, Hähnchenunterschenkel.
9. **Erfolglose Suchen (V10)** zählt eine eigene Tabelle `suche_ohne_treffer` (Begriff, Anzahl, zuletzt). Sie bleibt
   auf dem Gerät und wird nicht synchronisiert.
10. **Datenbank 11 → 12** in einer Migration mit Migrationstest, nie destruktiv.
11. **Sync und Sicherung:** `IngredientPayload` und `TagebuchPayload` bekommen die neuen Felder (optional, ältere
    Gegenstellen ignorieren sie). `off_produkt` wird eine neue Datensatz-Art `off_produkt` und mit dem normalen Sync
    abgeglichen; der läuft nur nach Änderungen, also nur, wenn ein neues Produkt gemerkt wurde. Ein alter Server lehnt
    die neue Art ab, deshalb: **Server-Rebuild nötig, Server vor der App aktualisieren.** Das Sicherungsformat steigt
    auf 4 und liest 3 weiter.
12. **Suche (Änderung an Regel 32):** Die Eintragen-Suche darf Tippfehler verzeihen. Das Zusammenführen von Zutaten
    (Einkauf, Import) bleibt ohne Ähnlichkeitsvergleich (Invariante 7).

**Verworfen:**
- *Eine Wertetabelle (Lebensmittel, Nährstoff, Wert):* flexibler für spätere Nährstoffe, aber jede Abfrage, die
  Sicherung und der Sync würden zusammengesetzt statt flach; bei 21 festen Werten lohnt sich das nicht.
- *Alle neuen Werte als JSON in einer Spalte:* keine Migration für spätere Nährstoffe, aber Room und der Migrationstest
  prüfen den Inhalt nicht mehr, und Fehler fielen erst beim Lesen auf.
- *Open-Food-Facts-Treffer weiter als normale Zutat:* widerspricht der Trennung nach Lizenz (Konzept) und macht
  Produkte und Zutaten ununterscheidbar.
- *Open Food Facts nur je Gerät merken, nicht synchronisieren:* Deine Entscheidung vom 16.12.: Die gemerkte Liste
  gilt für beide Geräte.

**Folgen:**
- Server neu bauen und vor der App ausrollen (`server/README.md`, Update). Umgesetzt als Protokoll 4, das zugleich das
  Minimum ist: Eine App mit Protokoll 3 kennt `off_produkt` nicht und scheiterte sonst am Pull; sie bekommt „App zu
  alt“, bis sie aktualisiert ist (ihre Änderungen warten so lange in der Outbox). Die neuen Werte stehen als Map nach
  `Nutrient.schluessel` im Payload (`naehrwerte`), wie in der Sicherung.
- Der BLS-Auszug wird größer (gut 30 statt 9 Spalten). Die Quelldatei liegt in `C:\Dev\Foody-Quellen\bls\`
  (außerhalb des Repos); `werkzeuge/bls_auszug.py` nennt den Ort.
- Die Werte der Startdaten ändern sich in Richtung BLS; die zehn Testlebensmittel werden nach V14 neu gemessen.
- Die Markensuche schickt den Suchtext an Open Food Facts (wie bisher der Strichcode, derselbe Schalter); README und
  `security.md` sagen das.
