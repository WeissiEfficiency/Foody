# Design „Milchglas“ – Entwurf vom 31. Oktober 2026

Entwürfe aus dem Design-Canvas „Foody Design“ (Handy, 411 dp breit), Standardfarbe Mango. Grundlage: Oberfläche
Milchglas, Formen Rund, Farbe frei wählbar unter Einstellungen › Darstellung. 

Die gerenderten Entwürfe (zehn Bildschirme, hell und dunkel) sind seit der Umsetzung (#170) gelöscht und nur noch im
Git-Verlauf. Wie die App heute aussieht, zeigen die Referenzbilder der Features (`src/test/screenshots`).

## Material und Formen

- **Milchglas:** Glasflächen mit Unschärfe 40 dp, feinem Korn (Rauschen 8 % hell, 5 % dunkel) und Lichtkante (weiß 78 % hell, 12 % dunkel). Deckkraft leicht 0,55/0,50, dicht 0,78/0,72, auf Bildern 0,92. Glas ist mit 4 % der Hauptfarbe getönt.
- **Verlauf:** Ton 1 oben links, Ton 2 unten rechts über dem Grund, beide aus der Hauptfarbe (Ton 2 um 28° verschoben, bei Grün Richtung Gelb). Bilder und App zeigen nur diese zwei Flecken; zwei weitere aus dem ersten Canvas-Stand drückten den Kontrast unter AA.
- **Formen Rund:** Ecken klein 14 dp, mittel 23 dp, groß 32 dp; Knöpfe, Chips und Kreise als Pille.

## Farben

Die Werte stehen nur im Code, damit sie nicht auseinanderlaufen:

- **Farbwelten** (acht, je hell und dunkel; Standard Mango): `Farbwelt.kt` in `:core:designsystem`, Ordner `token/`. Der
  Kontrast-Test prüft jede hell und dunkel (WCAG 2.2 AA ohne Unschärfe, gegen Grund und volle Stellen des Verlaufs, Glas
  per Alpha gemischt; Text ≥ 4,5 : 1, Grafik ≥ 3 : 1). Der Nebentext ist im hellen Modus dunkler als im ersten
  Canvas-Stand, weil er auch direkt auf dem Verlauf AA halten muss.
- **Nährwerte** (`MakroFarben` in `FoodyFarben.kt`, seit 2026-11-08): in allen Farbwelten gleich, nur Grafik (Balken,
  Punkte). Vorher Oliv, Safran und Primär – bei Mango fast ein Ton. `MakroFarbenTest` verlangt je Paar ≥ 80° Farbton und
  ΔE ≥ 40 (CIE-Lab), der Kontrast-Test 3 : 1 auf jedem Glas.
