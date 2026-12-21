# ADR 0027: Mahlzeit-Vorlagen

Status: angenommen (2026-12-21, V4, V7). Ergänzt ADR 0007 (festgehaltene Nährwerte) und 0026 (Protokoll 4).

**Kontext:** Wer oft dasselbe isst („Mein Frühstück“: Haferflocken, Milch, Kaffee), soll es mit einem Tipp eintragen
können. Eine Vorlage gehört zu einer Mahlzeit und trägt mehrere Positionen. Sie soll auf Handy und Tablet gleich sein.

**Entscheidung:**

1. **Eigene Tabelle `mahlzeit_vorlage`** (Datenbank 13): `id`, `name`, `mahlzeit` (`Mahlzeit`-Enum-Name),
   `positionen`, `createdAt`, `updatedAt`. Migration 12 → 13 mit Migrationstest, nie destruktiv.
2. **Positionen als JSON-Liste in einer Spalte**, keine Kindtabelle: So ist eine Vorlage ein einziger Datensatz mit
   Wurzel-Triggern, Sync und Sicherung brauchen keine Kindzeilen. Eine Position (`VorlagePosition`, `:core:data`)
   trägt `art` (`TagebuchArt`), `name`, bei Zutaten `zutatId`, `menge`, `einheit`, bei Rezepten `rezeptId` und
   `portionen`; Zahlen als Text, Aufzählungen als Namen. Unbekannte Felder werden beim Lesen ignoriert, nicht
   erhalten (schreibt eine ältere App die Vorlage neu, fehlen sie danach). Kaputtes JSON ergibt eine leere Liste.
3. **Zutaten und Rezepte ohne Werte:** Beim Eintragen rechnen sie aus dem heutigen Katalog, wie jedes Eintragen
   (ADR 0007). Was nicht mehr da ist oder nicht mehr rechnet, wird übersprungen und gezählt. Ein Eintrag, der schon
   beim Speichern nicht mehr rechnet (Zutat oder Rezept fehlt, Menge fehlt, Menge nicht rechenbar), wird als freie
   Position mit seinen festgehaltenen Werten gespeichert.
4. **Freie Einträge mit Werten:** Sie haben keinen Katalogbezug und tragen ihre Werte selbst (`werte` nach
   `Nutrient.schluessel`, auch Energie und Makros, wie `TagebuchPayload.naehrwerte`) samt `herkunft`, `herkunftCode`,
   `geschaetzt`, `luecken` (wie `unvollstaendig`), `vollstaendig` und `zuckerVollstaendig`: Ein Eintrag aus der
   Vorlage gleicht dem Eintrag, aus dem sie entstand.
5. **Eintragen an der Mahlzeitkarte nur in eine leere Mahlzeit** (wie „Wie gestern“, in der Transaktion geprüft): Ein
   doppelter Tipp trägt nichts doppelt ein. „Rückgängig“ löscht die neuen Einträge über `TagebuchRepository.entfernen`;
   die Vorlage selbst hat kein „Rückgängig“, Löschen in den Einstellungen fragt vorher nach.
6. **Synchronisiert als Wurzeldatensatz** `mahlzeit_vorlage` (Protokoll 5, `MahlzeitVorlagePayload`), Verweise lose
   wie im Tagebuch. Der Server prüft Namenslänge, höchstens 50 Positionen, Zahlen (`ZahlGrenzen`) und Aufzählungen.
   **Protokoll 5 ist zugleich das Minimum:** Eine App mit Protokoll 4 kennt den Typ nicht und scheiterte sonst am
   Pull; sie bekommt „App zu alt“.
7. **Sicherung Format 5** mit den Vorlagen; Format 4 und 3 werden weiter gelesen (ohne Vorlagen). Beim Import prüft
   der `PayloadValidator` jede Vorlage wie im Sync; eine ungültige lässt den Import scheitern, Positionen unbekannter
   Art werden übersprungen.

**Verworfen:**
- *Kindtabelle `mahlzeit_vorlage_position`:* Room prüft dann jede Spalte, aber Sync, Sicherung und Trigger bräuchten
  Kindzeilen wie beim Rezept; für eine kurze, immer ganz gelesene Liste lohnt sich das nicht.
- *Werte auch für Zutaten und Rezepte festhalten:* Die Vorlage zeigte dann alte Werte, obwohl der Katalog korrigiert
  wurde; Eintragen rechnet sonst überall neu.
- *Nur je Gerät, ohne Sync:* Entscheidung des Nutzers (21.12.2026): Vorlagen gelten für beide Geräte.

**Folgen:**
- **Server neu bauen** und vor den Apps ausrollen (`server/README.md`, Update); die Server-Datenbank ändert sich nicht.
- Room prüft den Inhalt der JSON-Spalte nicht; geprüft wird beim Sync (`PayloadValidator`) und beim Lesen einer
  Sicherung.
