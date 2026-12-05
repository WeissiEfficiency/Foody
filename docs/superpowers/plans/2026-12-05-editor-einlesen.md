# Rezept einlesen im Editor – Plan

**Zurückgestellt am 2026-12-05 (Nutzer):** Nicht nötig – neue Rezepte kommen über den Import aus OpenCloud oder
werden im Formular getippt, das reicht. Nichts davon ist gebaut. Wieder aufgreifen nur auf Wunsch.

Entwurf: `docs/superpowers/specs/2026-12-05-editor-einlesen-design.md`. Je Schritt ein kleiner PR gegen `main` mit
Auto-Merge, jede Regel mit einem Test, der vorher fehlschlägt. Kein Schritt braucht eine Room-Migration oder einen
Server-Rebuild.

## Schritte

### 0 · Skizze zur Freigabe
- Reiterleiste „Selbst · Link · Foto · Text“ über dem Formular und die drei Eingabeseiten (Textfeld mit „Einlesen“,
  zwei Fotoknöpfe, Adressfeld mit „Laden“), in zwei bis drei Stilen, Handy und Tablet. Erst nach Freigabe Schritt 2.

### 1 · Text erkennen (`:domain`)
- `RezeptText.lesen(text): ImportedRecipe?` nach Ziel 4 der Spec; `null`, wenn weder Titel noch Zutaten noch Schritte
  erkannt werden.
- `ImportedRecipe.prepMinutes`/`cookMinutes` (Standard `null`).
- Neue Regel (nächste freie Nummer) in `docs/domain-rules.md`.
- Tests `RezeptTextTest`: mit Überschriften, ohne Überschriften, Markdown (`#`), Aufzählungszeichen, Zwischenüberschriften,
  nummerierte Schritte, umbrochene Zeilen und Trennungen (wie aus der Texterkennung), Portionen- und Zeitformen,
  Grenzen (0, 100 Portionen, 1.441 Minuten), Adresse als Quelle, leerer Text.

### 2 · Editor mit Reitern und „Text“ (`:feature:rezepte`)
- `EditorViewModel`: `reiter`, `einleseText` im `SavedStateHandle`; `einlesen()` füllt `EditorEingaben`, fragt bei
  vorhandenen Eingaben (Zustand `ersetzenFragen`), wechselt zu „Selbst“ mit Hinweis. Nur bei neuem Rezept.
- Reiterleiste (nur „Selbst“ und „Text“ aktiv; „Link“ und „Foto“ kommen in Schritt 3 und 4) und die Seite „Text“ in
  `EditorScreen` und den Stil-Editoren.
- Tests: Einlesen füllt alle Felder, Rückfrage, Abbrechen lässt alles stehen, kein Speichern ohne Tipp, keine Reiter
  beim Bearbeiten, Prozessende (`nachProzessende()`), Bilder `stil_*_editor_text`.

### 3 · Foto (`:core:einlesen` neu, ADR 0024)
- Modul nach `CLAUDE.md` anlegen (`foody.android.library`), `TextAusFoto` (ML Kit, Laden des Moduls wie in
  `:core:scan`), Fake für Tests.
- Reiter „Foto“: Kamera (über `KameraDatei` wie bisher) oder Galerie → erkannter Text in „Text“, Hinweis „Text prüfen,
  dann einlesen“. Fehler und „Texterkennung wird geladen“ wie beim Tabellenfoto.
- Tests mit Fake; Bild `stil_*_editor_foto`.

### 4 · Link (`:core:einlesen`)
- `RezeptSeite.laden(adresse)`: nur `https`, 5 MB, 15 s, 5 Weiterleitungen, keine Cookies; `JsonLdRezept.lesen(html)`
  (`@graph`, Listen, `@type` als Liste, `HowToStep`, `HowToSection`, ISO-8601-Dauern, HTML-Entitäten).
- Reiter „Link“: Adressfeld, „Laden“ (gesperrt gegen Doppeltipp, abbrechbar), Fehlertexte (keine Verbindung, kein
  Rezept auf der Seite → Angebot „Text einfügen“, zu groß, kein `https`).
- Tests mit selbst geschriebenen Beispielseiten im Aufbau echter deutscher Rezeptseiten (JSON-LD in verschiedenen
  Formen, etwas HTML drumherum; keine kopierten Inhalte) und einem MockEngine-Client für die Grenzen; Bild
  `stil_*_editor_link`.
- `docs/security.md`.

### 5 · Alle Stile
- Reiter und Eingabeseiten in allen sieben Stilen und beiden Varianten, Handy und Tablet, Schrift 130 %: kein Umbruch,
  nichts abgeschnitten (`pruefeNichtsAbgeschnitten`), Bilder neu.

### 6 · Doku
- `docs/architecture.md`, `README.md` (Modultabelle), `CLAUDE.md` (Testbefehl), `docs/roadmap.md`, Spec „Umgesetzt“,
  Plan abschließen, `ToDoS/aufraeumliste.md` ergänzen.
