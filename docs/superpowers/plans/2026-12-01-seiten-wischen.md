# Seiten wischen statt Leiste – Plan

Entwurf: `docs/superpowers/specs/2026-12-01-seiten-wischen-design.md`, Entscheidung: ADR 0023.
Je Schritt ein kleiner PR gegen `main` mit Auto-Merge, kein Server-Rebuild. Nach jedem Schritt die Debug-App
bauen; vor jedem Stil eine Skizze zur Freigabe.

## Schritte

### 1 · Grundgerüst und Milchglas
- `Haupt(seite)` mit `HorizontalPager`; alte Routen und Links leiten um; Zurück blättert zu Heute.
- `Kapitelmarke` in `:core:designsystem` (erst schlicht für alle Stile) mit Kapiteln, Eintragen und Zahnrad;
  Zahnrad aus den Heute-Köpfen entfernen.
- `SeitenUebergang` (Fortschritt, Richtung, reduzierte Bewegung) mit Milchglas als erstem Übergang; alle anderen
  Stile vorerst ebenfalls schlicht.
- Leiste, Rail, `LocalMitLeiste`, `LocalLeistenZuwachs` entfernen (1a: nicht mehr benutzt, 1b: Code löschen).
- „Düstere Sage“ → „Alter Geschmack“ (Anzeige, Baseline-Profil, Doku).
- Tests: Wischen und Antippen wechseln die Seite, Zurück, Drehen/Prozessende, Links, TalkBack-Reiter; Bilder neu.
- **Ergebnis 1a (2026-12-01):** Wurzel `Heute` mit `Hauptseiten` (Pager, Seite im `SavedStateHandle`), `Kapitelmarke`
  mit Eintragen und Zahnrad, `seitenUebergang` (Milchglas für alle), Zahnrad aus den Heute-Köpfen; Leiste und Rail
  werden nicht mehr gezeigt. Umbenennung in „Alter Geschmack“ als eigener PR (#380). Im Emulator geprüft: Wischen,
  Antippen, Zurück. Offen in 1b: Leiste/Rail-Code und `platzFuerLeiste` entfernen.

### 2 · Necronomicon: Umblättern
- AGSL-Shader für das gewölbte Blatt, folgt dem Finger; Kapitelmarke als Lesebändchen/Reiter.
- Danach `Modifier.umblaettern` in Rezept, Kochen, Logbuch, Woche auf denselben Shader.

### 3 · Ominös: schwarzer Nebel

### 4 · Alter Geschmack · 5 · Anime · 6 · Edo · 7 · Bayrisch · 8 · Sternenkreuzer
Je Stil: Skizze → Freigabe → Übergang und Kapitelmarke im Stil, Bilder, Test für reduzierte Bewegung.

## Danach
Zucker als eigene Kennzahl (Tagesrichtwert) und „Erkanntes als Produkt speichern“ – eigene Pläne.
