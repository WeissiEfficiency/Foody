# Tablet-Heute: Szene links, Tag rechts

Stand 2026-11-29. Folgt auf die Entwurfsreste (#368–#373); danach kommen die Editor-Reiter „Selbst · Link · Foto · Text“.

## Absicht

Der Nutzer hat ein Tablet (Lenovo TB336FU, quer etwa 1170 × 731 dp, links die Navigationsschiene). Heute ist dort in
allen Stilen eine 720 dp breite Handy-Spalte in der Mitte; links und rechts bleibt der Rand leer, und wer den Tag sehen
oder ändern will, muss scrollen oder auf „Alle Einträge“ wechseln. Auf dem Tablet soll Heute die Breite nutzen:
**links die Szene des Stils, rechts der Tag** – alle Einträge des Tages zum Ändern, darunter Einkauf und Eintragen.

## Ziele

- Ab `FoodyBreiten.zweispaltig` (840 dp Fensterbreite) zeigt Heute zwei Spalten, in **allen sieben Szenen**: Milchglas,
  Sage, Anime, Edo, Bayrisch, Grauen, Kreuzer – jeweils **Immersiv und Ruhig** (Grauen: Ominös und Necronomicon).
- **Links** die Szene, wie der Stil sie auf dem Handy oben zeigt (Kopf, Bild/Zeichnung, Kochvorschlag, Bilanz-Bild).
- **Rechts**, in allen Stilen gleich aufgebaut (Entscheidung des Nutzers, Variante „A“):
  1. die Einträge des Tages je Mahlzeit, wie auf der Seite „Alle Einträge“ des Stils: je Eintrag Uhrzeit, Name, Menge,
     kcal; antippen öffnet Ändern/Löschen; eine leere Mahlzeit zeigt wie dort ihr „Eintragen“ (volle Mahlzeiten
     bekommen keinen eigenen Knopf, dafür gibt es die Knöpfe unter 4.);
  2. geplante, noch nicht eingetragene Mahlzeiten mit „Gegessen?“ (gleiche Rückfrage wie auf dem Handy);
  3. der Verweis auf den Einkauf mit Zahl der offenen Artikel;
  4. die Eintragen-Knöpfe des Stils (Eintragen, Scannen, Foto, wo der Stil sie hat).
- In Kreuzer (Planeten) und Bayrisch (Maibaum) stehen die Mahlzeiten damit links als Bild und rechts als Liste. Das ist
  gewollt (Nutzer: gleich bedienbar in allen Stilen).

## Nicht-Ziele

- Kein neues Layout im Hochformat oder auf dem Handy: unter 840 dp bleibt alles, wie es ist (die vorhandenen
  Handy-Bilder ändern sich nicht).
- Kein Blättern zu anderen Tagen in der rechten Spalte; das bleibt „Alle Einträge“ (Verweise darauf bleiben).
- Keine neuen Entwürfe je Stil; die rechte Spalte nimmt die vorhandenen Bausteine von „Alle Einträge“ und Heute.
- Keine Änderung an Daten, Sync oder Server.

## Anti-Ziele (wäre ein Fehlschlag, auch wenn es läuft)

- Ein Eintrag lässt sich rechts nicht so ändern oder löschen wie in „Alle Einträge“ (Dialog, „Rückgängig“).
- Ein Tag steht in derselben Spalte zweimal (etwa Speisefolge links *und* Liste rechts in Edo).
- Schrift 130 % schneidet auf dem Tablet etwas ab, oder die Szene links wird gequetscht.
- Die Handy-Ansicht ändert sich.

## Bauwege (betrachtet)

1. **Rechts die Liste aus „Alle Einträge“** – gewählt (Nutzer, 2026-11-29). Links nur die Szene; rechts die
   Eintragsliste des Stils aus „Alle Einträge“ (ohne deren Kopf und Tageswahl), dazu Gegessen?, Einkauf, Knöpfe.
   Erfüllt „alle Einträge zum Ändern, überall gleich“; die Liste gibt es schon. Aufwand mittel: jede Szene braucht
   einen Schnitt „Szene | Rest“.
2. **Handy-Teile umverteilen** – verworfen: rechts stünden Mahlzeiten zusammengefasst (Speisefolge, Zettel), Ändern
   ginge nur über „Alle Einträge“; in Kreuzer und Bayrisch bliebe rechts fast nichts.
3. **Ganze Heute-Seite links, ganze Seite „Alle Einträge“ rechts** – verworfen: der Tag stünde doppelt.

## Schnitt je Stil

Was links bleibt und was durch die rechte Spalte ersetzt wird. Die Namen sind die heutigen Bausteine in
`:feature:heute` (`HeuteScreen.kt`, `stil/Heute*.kt`).

| Stil | Links (bleibt) | Entfällt links (rechts ersetzt) |
|---|---|---|
| Milchglas | `HeuteKopf`, `DatenbankLeerHinweis`, `NaechsteMahlzeitKarte`, `InspirationKarte`, die Bilanz aus `TagebuchBereich` („860 / 2.000 kcal“ und `Naehrwertbalken`) als eigene Karte | aus `TagebuchBereich` die Mahlzeiten und „+ Eintragen“; `EinkaufBereich` |
| Sage | `RastAmFeuer` bzw. `SchlichterKopf`, `Vitalitaet`, aus `WasTun` die Koch-Zeilen | aus `WasTun`: Chronik, Mahl eintragen, Händler, Scannen/Foto |
| Anime | `Kopf`, `Reisbaellchen`, `Mahlzeitkarte`, `Energie` | `Zettel`, Quest-Pille (Einkauf) |
| Edo | Zahnrad-Zeile + `Rollbild` bzw. `SchlichterKopf`, `SyncStatus`, der Kopf der `Speisefolge` (kcal gegen Ziel, Makro-Balken) | die Zeilen der `Speisefolge`, Einkaufszettel, `Knoepfe` |
| Bayrisch | `Landschaft`, `Maibaum`, `Kopf`, `Essen`, `Bilanz` | `Eintragen`, Einkaufszettel-Verweis |
| Grauen | `Kopf`, `DasAuge` (mit Augen-Übergang), `Ritual` | `Protokoll`, Expeditionsliste |
| Kreuzer | `Kopf`, `Tagessystem` + `Planetendaten` (Ruhig: `Tagesbilanz`), `Makros`, `Mission` | Ruhig: `Planetenliste`; Frachtraum-Verweis |

Grundsatz für Zweifelsfälle: Zeichnungen, Kopf, Kochvorschlag und Tagesbilanz bleiben links; alles, was den Tag als
Liste zeigt, den Einkauf verlinkt oder einträgt, geht nach rechts. In jedem Stil steht die Tagesbilanz (kcal, Ziel,
Makros) also links genau einmal (Entscheidung beim Gegenlesen: in Milchglas und Edo steckte sie in den Teilen, die
nach rechts gehen, und wird dafür als eigener Baustein links behalten).

## Rechte Spalte

- Daten: der Tag von heute als `TagZustand` (wie „Alle Einträge“, `TagebuchTagViewModel`, Datum = `HeuteZustand.datum`)
  für die Einträge; `HeuteZustand` für Gegessen?-Vorschläge, Einkauf und `fotoMoeglich`. Das zweite ViewModel entsteht
  nur in der breiten Ansicht.
- Aussehen: die Gruppen und Einträge aus `TagebuchStil` (Anime, Edo, Bayrisch, Grauen, Kreuzer), `TagebuchSage` (Sage)
  bzw. `MahlzeitKarte`/`EintragKartenZeile` (Milchglas) – ohne Kopf, Tageswahl, Ring/Balken und schwebenden „+“-Knopf,
  die Bilanz steht ja links. Dafür werden diese Listen aus den Tagebuch-Bildschirmen als eigene Bausteine herausgelöst;
  „Alle Einträge“ nutzt danach dieselben Bausteine (sieht unverändert aus).
- Verhalten wie in „Alle Einträge“: Antippen öffnet Ändern/Löschen; Ändern öffnet `EintragBearbeiten`; Löschen zeigt
  „Eintrag gelöscht“ mit „Rückgängig“; „Eintragen“ je Mahlzeit startet Eintragen mit dieser Mahlzeit und heute.
- Gegessen?: je Mahlzeit mit Vorschlag unter deren Einträgen eine Zeile „<Rezept> · geplant“ mit „Gegessen?“ im
  Knopf des Stils (`StilAktion`, Sage `SageNebenknopf`, Milchglas `FoodyKnopf`); die Rückfrage ist `GegessenFrage`
  (Ja trägt ein, Nein blendet aus) – dieselbe Logik wie heute.
- Einkauf und Knöpfe: die vorhandenen Verweise/Knöpfe des Stils (Wörter wie auf dem Handy).
- Überschrift der Spalte im Stil (z. B. Edo „Speisefolge“, Sage „Chronik des Tages“, Kreuzer „Bordbuch“, sonst
  „Tagebuch“), als Überschrift für TalkBack.

## Rahmen

- `HeuteRahmen` (bzw. ein neuer breiter Rahmen daneben) entscheidet über die Fensterbreite (`BoxWithConstraints`):
  unter 840 dp wie heute; ab 840 dp eine Zeile mit zwei Spalten, höchstens `FoodyBreiten.zweiBereiche` (1100 dp) breit
  und mittig. Links höchstens `FoodyBreiten.inhalt`; jede Spalte scrollt für sich.
- Hintergründe, die heute die ganze Seite füllen (Bayrisch-Landschaft, Grauen-Tiefe/Wasserzeichen, Kreuzer-Sterne,
  Sage-Feuer-Grund), bleiben über die ganze Breite.
- Grauen: der Augen-Übergang nach „Alle Einträge“ bleibt links am Auge.

## Tests

- Bildvergleich: je Stil ein Tablet-Bild quer (Immersiv), dazu Milchglas hell und dunkel und eine Ruhig-Variante
  (z. B. Edo Ruhig, Kreuzer Ruhig). Bestehende `*_tablet`-Bilder werden neu aufgenommen; Handy-Bilder bleiben gleich.
- Verhalten (Robolectric, Tablet-Qualifier): rechts stehen die Einträge mit Uhrzeit; Antippen → Ändern öffnet den
  Dialog; Löschen → „Rückgängig“ stellt wieder her; Gegessen? → Ja trägt ein; Einkauf-Verweis und Eintragen rufen die
  Aktionen; links fehlen die rechts ersetzten Teile (kein Tag doppelt).
- Unter 840 dp: eine Spalte wie bisher (vorhandene Tests bleiben grün).
- Große Schrift 130 % auf dem Tablet: `pruefeNichtsAbgeschnitten` in beiden Spalten.
- Zustand: offener Eintrag und Bearbeiten-Dialog überstehen einen Neuaufbau bei gleicher Breite (Dunkelmodus,
  Prozessende, quer → quer). Dreht man ins Hochformat (unter 840 dp), gibt es die rechte Spalte nicht mehr; ein
  offener Dialog darf sich dann schließen (Entscheidung beim Gegenlesen: selten, und Heute bleibt im Hochformat
  unverändert). Das zweite ViewModel entsteht nur in der breiten Ansicht.

## Umsetzung in Schritten (kleine PRs)

1. Bausteine aus „Alle Einträge“ herauslösen und der breite Rahmen, mit Milchglas.
2. Edo, Anime, Sage.
3. Bayrisch, Grauen, Kreuzer.
4. Doku (`docs/architecture.md`, `ToDoS/stile-plan.md` „Ergebnis“), Abnahme auf dem Tablet (Nutzer).

## Dem Umsetzer überlassen

- Wie der Schnitt im Code aussieht (Parameter `breit`, zwei Slots, getrennte Composables) – solange das Handy gleich
  bleibt.
- Abstände, Spaltenverhältnis (Vorschlag: links und rechts gleich breit) und die genaue Lage der Überschrift.
- Ob die rechte Spalte für Sage `TagebuchSage`-Bausteine oder eigene in `SageMenue` nutzt.
