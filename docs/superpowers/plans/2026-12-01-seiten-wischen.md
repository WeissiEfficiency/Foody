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
- **Ergebnis 1b (2026-12-01):** `FoodyNavigation.kt` gelöscht (Leiste, Rail, `NavZiel`, `LEISTE_REGELHOEHE`,
  `LocalMitLeiste`, `LocalLeistenZuwachs`, `ueberLeiste`, `platzFuerLeiste`, Leder der Grauen-Leiste), dazu
  `FoodyFormen.leiste`. Die Abstände unten sind um die 88 dp der Leiste kleiner (Listenende 16 dp, Knöpfe und Meldungen
  am Rand über der Systemleiste). Katalog und Tests zeigen und prüfen die Kapitelmarke statt der Leiste.

### 2 · Necronomicon: Umblättern
- AGSL-Shader für das gewölbte Blatt, folgt dem Finger; Kapitelmarke als Lesebändchen/Reiter.
- Danach `Modifier.umblaettern` in Rezept, Kochen, Logbuch, Woche auf denselben Shader.
- **Skizze freigegeben (2026-12-01, dritte Fassung):** deutlich eingerollt, Bund links, Rückseite ohne Schrift,
  keine Säule auf der Rückseite; Kapitelmarke ohne Lesebändchen, das aktive Kapitel mit einer Markierung, die von
  oben herabläuft; keine eigene reduzierte Bewegung; zurück über dieselbe Geste.
- **Ergebnis 2 (2026-12-01):** `Umblaettern.kt` (`stil/grauen/`): AGSL `BLATT_ROLLEN` sucht je Bildpunkt rückwärts,
  welche Stelle des Blatts dort liegt (Rückseite flach oder auf der Walze, Vorderseite auf der Walze, flaches Blatt,
  sonst Schatten auf der Seite darunter); Walze 16 % der Breite. `Modifier.umblaettern` ersetzt das Kippen überall
  (Hauptseiten, Rezept, Kochen, Logbuch, Woche), `blattDeckkraft` lässt beide Blätter deckend. Hauptseiten im
  Necronomicon: jede Seite mit eigenem `FoodyHintergrund` und `grauenBund`. Kapitelmarke: `MARKIERUNG` in der Zier
  des Stils vom oberen Bildrand. Tests: `necronomiconBlattBleibtLiegen`, `GrauenBuchTest`,
  `kapitelwortAufDerMarkierung`, Bilder `stil_grauen_umblaettern_40/75`.

### 3 · Ominös: schwarzer Nebel
- **Skizze freigegeben (2026-12-02):** Nebel quillt von der Wischseite, verschluckt die Seite und gibt die neue frei,
  grünes Glimmen an der Kante, wabert, solange der Finger liegt; Kapitelmarke mit grüner Markierung von oben.
- **Ergebnis 3 (2026-12-02):** `Nebel.kt` (`stil/grauen/`): AGSL `NEBEL` mit Wolkenrauschen; der Weg zwischen zwei
  Seiten (`nebelWeg`) ist richtungslos, zurück läuft dasselbe rückwärts (Nebel von links). Beide Seiten bleiben liegen,
  nur eine ist sichtbar (`nebelSichtbar`), `nebelHuelle` blendet am Anfang und Ende weich. Die Uhr fürs Wabern läuft
  nur unterwegs, als endlose Animation (`withInfiniteAnimationFrameNanos`) und steht bei „Animationen entfernen“ –
  sonst rechnete der Bildtest 38 Minuten. Kapitelmarke: Markierung für beide Gesichter des Grauens. Tests:
  `ominoesNebelStattGleiten`, `NebelTest`, `ominoesKapitelwortAufDerMarkierung`, Bilder `stil_grauen_nebel_30/50/80`.

### 4 · Alter Geschmack: Wandteppiche
- **Skizze freigegeben (2026-12-02):** Unterwegs wird die Seite kleiner und hängt als Wandteppich an einer goldenen
  Stange mit Fransen; der untere Rand schwingt nach. Dahinter zieht langsamer eine Steinwand mit flackernden Kerzen
  vorbei, Funken stieben an den Kanten. In Ruhe bleibt die Seite, wie sie ist. Kapitelmarke mit goldener Markierung.
- **Ergebnis 4 (2026-12-02):** `Wandteppich.kt` (`stil/sage/`): `wandteppich` je Seite (Lage aus `teppichLage`:
  Maßstab, Senken, `LUECKE` zwischen den Teppichen; AGSL `WEHEN` versetzt die Zeilen nach unten zunehmend gegen die
  Wischrichtung und wellt sie; Schatten, Fransen und Stange in der Zier), dazu `wandteppichWand` am Pager (Quader,
  Kerzen, warmer Schein auf den Teppichen, Funken aus Flammen und Lücke; Parallaxe 0,35). Jede Seite bekommt einen
  eigenen `FoodyHintergrund`, sonst schiene die Wand durch. Die Uhr des Nebels ist jetzt `wischUhr`
  (`SeitenUebergang.kt`) für beide. Kapitelmarke: Markierung auch im Alten Geschmack. Tests:
  `alterGeschmackWandteppich` (Heute wird unterwegs schmaler), `WandteppichTest`, Bilder `stil_sage_teppich_30/50/80`.

### 5 · Anime: Panelschnitt und fliegende Panels
- **Skizze freigegeben (2026-12-02):** Aus vier Vorschlägen (Panelschnitt, Panels fliegen, Fokuslinien, Rasterpunkte)
  gewählt: A und B abwechselnd, zufällig je Wechsel. A: schräge Panelkante mit weißem Steg, Speedlines, „WUSCH!“;
  B: die alte Seite zerfällt in drei Panels, die nacheinander fortfliegen, „ZACK!“. Kapitelmarke: schräges rosa
  Etikett mit Tuschrand und hartem Schatten.
- **Ergebnis 5 (2026-12-02):** `Panelwechsel.kt` (`stil/anime/`): `AnimeWechselWahl` (seit Schritt 6 `WechselWahl`) wählt je Wechsel neu (fest,
  solange gewischt wird; nach zweimal derselben Art die andere), `rememberAnimeWechsel` am Pager. `animeWechsel` je
  Seite: Schnitt über `graphicsLayer`-Clip mit schrägem Umriss (`panelKante`, `schnittX`), Fliegen über AGSL
  `FLIEGEN` (drei Panels mit eigener Verschiebung und Drehung, `streifenFortschritt`, Tuschrand, Schatten).
  `animeBuehne` am Pager: Steg, Speedlines (`wischUhr`), Lautwort. Jede Seite mit eigenem `FoodyHintergrund`.
  Tests: `animeSeiteGleitetNicht`, `PanelwechselTest`, Bilder `stil_anime_schnitt/fliegen_30/50/80`.

### 6 · Edo: Tuschestrich und Fächer
- **Skizze freigegeben (2026-12-03):** Aus vier Vorschlägen (Schiebetür, Tuschestrich, Fächer, Noren) gewählt: B und
  C, zufällig je Wechsel wie im Anime. B: ein Pinselstrich in Tusche fegt mit trockenen Rändern über die Seite, um die
  Mitte ein roter Stempel „頁“, dann zerläuft die Tusche fleckig; C: ein Faltfächer mit roter Sonne klappt von unten
  auf und auf der anderen Seite wieder zu. Kapitelmarke: Pinselstrich in der Zier, das Wort in Papier. Dazu ein
  Shamisen-Ton beim Blättern (eigener PR, Schritt 6b).
- **Ergebnis 6 (2026-12-03):** `EdoWechsel.kt` (`stil/edo/`): Die Wahl je Wechsel ist jetzt allgemein
  (`WechselWahl`, `rememberWechselArt` in `SeitenUebergang.kt`; Anime nutzt sie mit). `edoWechsel` je Seite: Die
  Seiten bleiben liegen, bis zur Mitte ist die alte zu sehen, danach die neue (`edoSichtbar`); bei der Tusche liegt
  AGSL `TUSCHE` auf der Seite. `edoBuehne` am Pager: Stempel (`stempelStaerke`) oder Fächer (`faecherBogen`, auf die
  Seitenfläche beschnitten). Nichts lebt von selbst weiter, also keine `wischUhr`. Kapitelmarke: `kapitelPinsel`
  dunkelt die Zier ab, bis Papier darauf 4,5 : 1 hat (das helle Moos braucht es). Tests: `edoSeiteBleibtLiegen`,
  `EdoWechselTest`, `WechselWahlTest`, Bilder `stil_edo_tusche/faecher_30/50/80`.

### 6b · Edo: Shamisen-Ton beim Blättern
- **Freigegeben (2026-12-03):** Ein gezupfter Ton, wenn die neue Seite liegt, je Kapitel ein eigener (E, A, H, D);
  Schalter unter Darstellung, nur im Edo, Standard aus.
- **Ergebnis 6b (2026-12-03):** Der Ton ist selbst berechnet (`werkzeuge/shamisen_erzeugen.py`, Karplus-Strong mit
  Sawari und Bachi-Anschlag, 1 s, 22 050 Hz) und liegt als `res/raw/edo_shamisen.wav` im Designsystem. `Shamisen.kt`
  (`stil/edo/`): `Seitenklang` mit `LocalSeitenklang`; `rememberShamisen` lädt ihn in einen `SoundPool` (Bedienton,
  folgt Lautlos) und spielt ihn je Kapitel schneller (`shamisenRate`). `MainActivity` stellt ihn nur bereit, wenn
  `DarstellungSpeicher.shamisen()` an ist und der Stil Edo; `Hauptseiten` zupft, wenn `settledPage` wechselt (nicht beim
  Start). Tests: `seitenklangNurImEdo`, `ShamisenTest`, `DarstellungSpeicherTest.shamisenAusBisEingeschaltet`,
  `EinstellungenStileTest.shamisenImEdo*`/`shamisenNurImEdo`, Bild `stil_edo_einstellungen_handy` neu.

### 7 · Bayrisch: Fensterläden
- **Skizze freigegeben (2026-12-03):** Aus acht Vorschlägen in drei Runden (Rauten, Fensterläden, Lebkuchenherz, Maß,
  Brezn, Weißwurst, Hosenlatz, Reißverschluss) nur die Fensterläden: Zwei grüne Läden mit ausgesägtem Herz klappen
  von den Rändern zu und gehen wieder auf (ohne Blumenkasten). Kapitelmarke: ein Band weiß-blauer Rauten unter dem
  aktiven Wort.
- **Ergebnis 7 (2026-12-03):** `Fensterlaeden.kt` (`stil/bayrisch/`): `fensterlaeden` am Pager malt die Läden
  (`ladenOffen`, am Rand angeschlagen, schräg schmaler und dunkler, das Herz als Aussparung); die Seiten bleiben liegen
  wie im Edo. Dafür ist `edoSichtbar` allgemein geworden: `liegtSichtbar` und `seiteLiegt` in `SeitenUebergang.kt`.
  Kapitelmarke: `rautenband` in der Zier. In beiden Varianten. Tests: `bayrischSeiteBleibtLiegen`, `FensterlaedenTest`,
  `SeitenUebergangTest`, Bilder `stil_bayrisch_fensterlaeden_30/50/80`.

### 8 · Sternenkreuzer: Warpsprung, Schott, Holo-Scan
- **Skizze freigegeben (2026-12-03):** Aus vier Vorschlägen (Warpsprung, Sprungtor, Schott, Holo-Scan) hauptsächlich
  der Warpsprung, dazu zufällig Schott und Holo-Scan; das Sprungtor entfällt. Warp: Die Sterne ziehen sich zu
  Streifen, die alte Seite stürzt in die Mitte, ein blauer Blitz, die neue kommt heran. Kapitelmarke: das aktive Wort
  in HUD-Klammern in Holo-Blau, darunter seine Nummer.
- **Ergebnis 8 (2026-12-03):** `KreuzerWechsel.kt` (`stil/kreuzer/`): `WechselWahl` kennt jetzt Gewichte
  (Warp 3, Schott 1, Scan 1; nie dreimal dieselbe Art bleibt). `kreuzerWechsel` je Seite (deckender Grund über
  `FoodyHintergrund`): Warp skaliert die Seite zum Fluchtpunkt (`warpSeite`) mit leuchtendem Rand, Schott lässt sie
  liegen, Scan teilt beide Seiten an der Linie (AGSL `SCAN`, Störstreifen nach `wischUhr`). `kreuzerBuehne` am Pager:
  hinter den Seiten Raum und Sternstreifen (`warpTempo`), darüber Blitz (`warpBlitz`), Schott (`schottZu`, Schloss
  „SCHOTT 0x · VERRIEGELT“) oder Scanlinie (`scanLinie`). Kapitelmarke: `kapitelKlammern`. In beiden Varianten.
  Tests: `kreuzerSeiteGleitetNicht`, `KreuzerWechselTest`, `WechselWahlTest.gewichteteWahl`, Bilder
  `stil_kreuzer_warp/schott/scan_30/50/80`.

## Danach
Zucker als eigene Kennzahl (Tagesrichtwert) und „Erkanntes als Produkt speichern“ – eigene Pläne.
