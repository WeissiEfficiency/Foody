# ADR 0023: Seiten wischen statt Leiste unten

Status: angenommen (2026-12-01). Ändert ADR 0021 (Eintragen in der Leiste) und den Punkt „Leiste unten“ aus ADR 0022.
Entwurf: `docs/superpowers/specs/2026-12-01-seiten-wischen-design.md`, Plan:
`docs/superpowers/plans/2026-12-01-seiten-wischen.md`.

**Kontext:** Die schwebende Leiste unten (Heute · Eintragen · Rezepte · Woche · Einkauf) sieht in jedem Stil gleich
aus und bricht die Inszenierung. Der Nutzer möchte zwischen den vier Bereichen wischen, mit einem Übergang je Stil
(Necronomicon: Umblättern, Ominös: schwarzer Nebel, Milchglas: schlicht).

**Entscheidung:**
- **Kein Leiste unten mehr.** Heute · Rezepte · Woche · Einkauf liegen in einem `HorizontalPager` in einem Ziel
  `Haupt(seite)`. Details (Rezept, Editor, Tagebuch, Eintragen, Einstellungen …) liegen wie bisher im `NavHost`
  darüber.
- **Oben eine Kapitelmarke je Stil** mit den vier Bereichen (antippen springt), daneben „Eintragen“ und das Zahnrad.
  Sie ersetzt die Leiste für TalkBack und für den direkten Sprung; das Zahnrad steht damit auf jeder Seite.
- **Übergang je Stil**, der dem Finger folgt; bei „Animationen entfernen“ im System ein schlichtes Überblenden.
- **Innere Blätter zuerst:** Wo eine Seite selbst seitlich blättert (Grauen-Woche, Logbuch), blättert erst sie, am Ende
  geht es ins nächste Kapitel.
- **Tablet gleich:** Kapitelmarke oben und Wischen statt Seitenleiste.
- **Alter Geschmack:** „Düstere Sage“ heißt in der Anzeige „Alter Geschmack“; `FoodyStil.SAGE` bleibt (gespeicherte
  Wahl).

**Folgen:**
- `FoodyNavigationsleiste`, `FoodyNavigationsRail`, `LocalMitLeiste` und `LocalLeistenZuwachs` fallen weg; Seiten
  brauchen unten keinen Platz mehr für die Leiste.
- Alte Routen `Rezepte`, `Woche`, `Einkauf` und der Link `foody://woche` führen auf `Haupt` mit der Seite.
- Alle vier Bereiche leben, solange `Haupt` im Stapel liegt (ViewModels am selben Eintrag).
- Daten und Server sind nicht betroffen.
