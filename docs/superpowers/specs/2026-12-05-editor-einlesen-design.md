# Rezept einlesen im Editor: Selbst · Link · Foto · Text

**Zurückgestellt am 2026-12-05 (Nutzer):** Nicht nötig – neue Rezepte kommen über den Import aus OpenCloud oder
werden im Formular getippt, das reicht. Nichts davon ist gebaut. Wieder aufgreifen nur auf Wunsch.

Stand 2026-12-05, Entwurf. Folgt auf „Als Produkt anlegen“ (#403–#409). Die Reiter stehen seit 2026-11-13 in den
Entwürfen (Canvas) und waren bei den Entwurfsresten und bei Tablet-Heute als eigenes Projekt vorgemerkt
(`docs/superpowers/specs/2026-11-29-entwurfsreste-design.md`). Entscheidung des Nutzers am 2026-12-05: Der Link wird
**auf dem Gerät** geladen, nicht über den Server.

## Absicht

Ein neues Rezept soll nicht abgetippt werden müssen. Der Nutzer hat es als Webseite, als Seite im Kochbuch oder als
Text (Nachricht, Notiz). Foody liest es ein und füllt damit das Formular des Editors. Der Nutzer prüft es dort wie ein
selbst getipptes Rezept und speichert.

## Ziele

1. **Vier Reiter im Editor, nur bei „Neues Rezept“:** Selbst · Link · Foto · Text. „Selbst“ ist das heutige Formular und
   der Start. Beim Bearbeiten eines vorhandenen Rezepts gibt es keine Reiter.
2. **Einlesen füllt das Formular, speichert aber nichts.** Danach wechselt der Editor zu „Selbst“ mit dem Hinweis
   „Eingelesen – bitte prüfen“. Gefüllt werden Name, Portionen, Vorbereitung, Kochzeit, Zutaten (eine Zeile je Zutat),
   Zubereitung (eine Zeile je Schritt) und die Quelle. Die Zeilenvorschau zeigt wie bisher, was erkannt wurde, was neu im
   Katalog ist und was nicht passt. Gespeichert wird erst mit „Speichern“, wie bisher.
3. **Vorhandene Eingaben gehen nicht stillschweigend verloren.** Stehen im Formular schon Eingaben, fragt Foody vor
   dem Ersetzen („Eingaben ersetzen?“). Eingelesene Felder ohne Wert lassen das Formularfeld leer.
4. **Text:** ein großes Textfeld zum Einfügen und der Knopf „Einlesen“. Die Erkennung liegt in `:domain`
   (`RezeptText.lesen`):
   - Überschriften „Zutaten“ und „Zubereitung“ (auch „Anleitung“, „So geht’s“, „Schritte“, mit oder ohne
     Doppelpunkt oder `#`) teilen den Text.
   - Der Titel ist die erste Zeile vor den Zutaten, die keine Überschrift und keine Zutat ist.
   - Portionen aus „für 4 Personen“, „4 Portionen“, „Portionen: 4“ oder „Zutaten für 4 Portionen“ (1–99).
   - Zeiten aus „Vorbereitung 15 Min.“, „Kochzeit 30 Minuten“, „Backzeit 1 Std.“ (0–1.440 Minuten).
   - Zutatzeilen ohne Aufzählungszeichen („•“, „-“, „*“, „▢“). Zwischenüberschriften wie „Für den Teig:“ werden
     übersprungen; der Editor kennt keine Gruppen.
   - Schritte: Eine Nummer („1.“, „2)“) oder eine Leerzeile beginnt einen neuen Schritt. Umbrochene Zeilen werden
     zusammengefügt, eine Trennung am Zeilenende („Zwie-“ / „beln“) wird aufgehoben.
   - Ohne Überschriften: Der zusammenhängende Block von Zeilen, die mit einer Menge beginnen, sind die Zutaten; was
     danach kommt, ist die Zubereitung.
   - Eine Adresse (`https://…`) im Text wird die Quelle.
5. **Foto:** „Foto aufnehmen“ oder „Aus der Galerie“. Die Texterkennung läuft auf dem Gerät (ML Kit, wie beim Foto der
   Nährwerttabelle). Der erkannte Text erscheint **im Reiter „Text“**, damit der Nutzer Erkennungsfehler vor dem
   Einlesen korrigieren kann. Das Foto selbst wird weder gespeichert noch als Rezeptfoto genommen.
6. **Link:** Adresse einfügen und „Laden“. Das Gerät lädt die Seite und liest das Rezept aus den strukturierten Daten,
   die Rezeptseiten für Suchmaschinen mitliefern (schema.org `Recipe` als JSON-LD): `name`, `recipeYield`,
   `prepTime`/`cookTime`, `recipeIngredient`, `recipeInstructions` (Text, Schritte oder Abschnitte). Die Adresse wird die
   Quelle.
   - Hat die Seite keine solchen Daten, sagt Foody das und bietet an, den Text der Seite unter „Text“ einzufügen.
   - Nur `https`, höchstens 5 MB, 15 s, höchstens 5 Weiterleitungen, keine Cookies, kein JavaScript. Geladen wird nur
     auf den Tipp des Nutzers.
7. **Alle sieben Stile, Handy und Tablet, Schrift bis 130 %.** Die Reiter folgen dem Stil wie die übrigen Reiter der
   App. Vor dem Bau der Oberfläche zeigt eine Skizze die Reiter und die drei Eingabeseiten zur Freigabe.
8. **Eingaben überstehen ein Prozessende:** gewählter Reiter, Text, Adresse (wie die übrigen Editor-Eingaben im
   `SavedStateHandle`).

## Nicht-Ziele

- Kein Server-Endpunkt, kein Protokollfeld, kein Server-Rebuild, keine Room-Migration. `docs/roadmap.md` („Server holt
  die Seite“) wird angepasst.
- Kein Rezeptfoto von der Webseite. Später möglich (`image` aus JSON-LD), dann mit eigener Prüfung von Größe und Format.
- Keine Gruppen („Für den Teig“) im Editor, keine Nährwerte von der Seite (Foody rechnet sie aus den Zutaten).
- Keine Seiten ohne JSON-LD auslesen (kein HTML-Raten, keine Microdata). Dafür ist „Text“ da.
- Kein „Teilen → Foody“ aus dem Browser in diesem Projekt. Als nächster Schritt naheliegend, braucht aber einen
  eigenen Einstieg in die App.
- Kein Einlesen beim Bearbeiten eines vorhandenen Rezepts.

## Anti-Ziele (wäre ein Fehlschlag, auch wenn es läuft)

- Einlesen speichert ein Rezept, ohne dass der Nutzer „Speichern“ tippt.
- Einlesen überschreibt getippte Eingaben ohne Rückfrage.
- Eine Zutatzeile wird beim Einlesen verändert, sodass die Vorschau etwas anderes zeigt als im Text stand (außer
  Aufzählungszeichen und Leerraum).
- Ein Schritt wird mitten im Satz geteilt oder zwei nummerierte Schritte werden zu einem.
- Eine Seite wird ohne Tipp des Nutzers geladen, über `http` geladen oder führt Code aus.
- Text, Adresse oder Reiter gehen bei einem Prozessende verloren.
- Ein Reiter bricht in einem Stil oder bei 130 % um oder wird abgeschnitten.

## Technik in Kürze

- **`:domain`:** `RezeptText.lesen(text): ImportedRecipe?` (Titel, Portionen, Zutaten über `ZutatZeile`, Schritte,
  Quelle) und `ImportedRecipe` um `prepMinutes`/`cookMinutes` ergänzt (Standard `null`). Neue Regel (nächste freie Nummer) in
  `docs/domain-rules.md`.
- **Neues Modul `:core:einlesen`** (ADR 0024): `RezeptSeite` lädt eine Seite (Ktor mit OkHttp wie in `:core:scan`, mit
  den Grenzen aus Ziel 6) und liest JSON-LD (`kotlinx.serialization`); `TextAusFoto` liefert den Text eines Fotos
  (ML Kit). Beide hinter Schnittstellen, Tests mit Fakes und gespeicherten Beispielseiten. Kein eigenes Modul für
  beides wäre: `:core:scan` (gehört zur Packung) oder `:core:data` (bisher ohne Netz) – beides vermischt Aufgaben.
- **`:feature:rezepte`:** `EditorViewModel` mit `reiter`, `einleseText`, `adresse` im `SavedStateHandle`,
  `einlesen(ImportedRecipe, quelle)` mit Rückfrage bei vorhandenen Eingaben; Reiterleiste und drei Eingabeseiten in
  `EditorScreen` und den Stil-Editoren.
- **Doku:** `docs/architecture.md` (Editor, neues Modul), `docs/security.md` (Gerät lädt fremde Seiten: Grenzen, keine
  Cookies, Inhalt nur als Daten), `README.md` (Modultabelle), `CLAUDE.md` (Testbefehl), `docs/roadmap.md`.
