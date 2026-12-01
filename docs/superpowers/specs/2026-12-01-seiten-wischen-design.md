# Seiten wischen statt Leiste – Entwurf

Wunsch des Nutzers (2026-11-27): Die Leiste unten soll weg; zwischen den Bereichen wischt man, und jeder Stil hat
einen eigenen Übergang. Einstellungen über das Symbol oben. Entscheidung: ADR 0023.

## Aufbau
- `Haupt(seite: Int = 0)` ist die Wurzel. Darin ein `HorizontalPager` mit Heute · Rezepte · Woche · Einkauf.
- Zurück auf einer anderen Seite als Heute blättert zu Heute; auf Heute schließt Zurück die App wie bisher.
- Die Seite übersteht Drehen und Prozessende (`rememberSaveable` / `SavedStateHandle`).
- Links und Widgets (`foody://woche`, Einkauf aus dem Widget) öffnen `Haupt` mit der passenden Seite.
- Kochen bleibt Vollbild ohne Kapitelmarke.

## Kapitelmarke
Eine Zeile oben über allen vier Seiten, vom Stil gezeichnet:
- links bzw. mittig die vier Kapitel, das aktive hervorgehoben, antippen blättert dorthin (mit dem Übergang);
- rechts „Eintragen“ (Symbol des Stils, z. B. Feder im Grauen) und das Zahnrad.
- Die Wörter je Stil bleiben (Bayrisch „Heid · Rezepte · Wochn · Eikaufn“, Kreuzer „Brücke · Archiv · Kurs · Fracht“).
- TalkBack: jedes Kapitel ein Reiter mit „ausgewählt“; Eintragen und Einstellungen als Knöpfe.
- Das Zahnrad im Kopf von Heute fällt weg (steht jetzt in der Marke).

## Übergänge
Der Übergang hängt an `pager.currentPageOffsetFraction` und folgt dem Finger. Ein gemeinsamer Rahmen
(`SeitenUebergang`) liefert Fortschritt und Richtung; jeder Stil zeichnet darauf.

| Stil | Übergang |
|---|---|
| Milchglas | Seiten gleiten nebeneinander, leicht verschwommen am Rand |
| Alter Geschmack | Wandteppich mit Tiefe: Vordergrund schnell, Hintergrund langsam, kurzes Kerzenflackern, Glutfunken |
| Anime | Schräger Panelschnitt, Speedlines, kurz ein Lautwort |
| Edo | Papierschiebetür (Fusuma) mit Holzrahmen, Licht durchs Papier |
| Bayrisch | Weiß-blaue Rauten wachsen über die Seite |
| Grauen · Ominös | Schwarzer Nebel quillt von der Wischseite, grünes Glimmen, lichtet sich auf der neuen Seite |
| Grauen · Necronomicon | Echtes Umblättern: Blatt rollt sich unter dem Finger ein (AGSL-Shader), Rückseite ohne Schrift, Schatten auf der Seite darunter, Bund links; aktives Kapitel mit Markierung von oben |
| Sternenkreuzer | Kurzer Warp: Sterne werden zu Linien, Scanlinie, HUD-Zeile mit der Station |

- Eine eigene Fassung für reduzierte Bewegung braucht der Nutzer nicht (Skizze Necronomicon, 2026-12-01); mit
  „Animationen entfernen“ springt ein angetipptes Kapitel ohne Blättern, Wischen folgt weiter dem Finger.
- Das Necronomicon-Umblättern ersetzt danach auch das Kippen in Rezept, Kochen, Logbuch und Woche
  (`Modifier.umblaettern`).
- Vor jedem Stil eine Skizze für den Nutzer, erst nach Freigabe bauen.

## Nicht Teil davon
- Inhalte der Seiten, Daten, Server.
