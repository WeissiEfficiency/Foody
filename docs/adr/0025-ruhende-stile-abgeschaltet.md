# ADR 0025: Ruhende Stile hinter einer Grenze, standardmäßig abgeschaltet

Status: angenommen und umgesetzt (2026-12-16, Etappe 2, A13, #439–#444). Ergänzt ADR 0024 (Stile ruhen) und ändert ADR 0020
in einem Punkt: Die Szenen liegen weiter im Feature, aber in einem eigenen Quellordner.

**Kontext:** Seit ADR 0024 steht nur Milchglas zur Wahl. Der Code der sechs ruhenden Stile wurde aber weiter
mitgebaut und mitgetestet, mitten in den Features. Entscheidung 3 im Prüfbericht (A13, Muss): Die Stile bleiben, aber
hinter einer klaren Grenze, damit V4 sie nicht mitziehen muss. Stand nach A2:

| Ort | Stil-Code |
|---|---|
| `feature/*/…/stil/` (Heute, Rezepte, Woche, Einkauf, Kochen) | 46 Dateien, ≈ 13 500 Zeilen |
| `core/designsystem/…/stil/<stil>/` (Bausteine je Stil) | ≈ 3 300 Zeilen |
| `core/designsystem/…/stil/*.kt` (`FoodyStil`, `StilWerte`, `StilTexte` …) | ≈ 1 100 Zeilen |
| Weichen außerhalb von `stil/` (`FoodyStil.SAGE` … in Milchglas-Dateien) | 35 Dateien, darunter Komponenten und Widgets |
| `stilText(…)` mit Wörtern je Stil in Milchglas-Dateien | 51 Aufrufe in 11 Dateien |
| Tests und Bilder | 42 Testdateien, 146 von 315 Vergleichsbildern |
| Schriften der Stile (`res/font`) | 22 von 24 Dateien, ≈ 1,3 MB |

Die Szenen nutzen Zustand, Aktionen und Helfer ihres Features. Ändert V4 diese Typen, und das wird es (neues
Datenmodell im Tagebuch), müssten alle Szenen mitgeändert werden.

**Entscheidung:**
- **Ein Schalter je Modul:** Der Stil-Code eines Moduls liegt in `src/stile/` (Kotlin und Ressourcen), seine Tests
  in `src/testStile/kotlin`. Gradle baut beides nur mit `-Pfoody.stile` (`stilQuellen()` in `build-logic`). Ohne den
  Schalter kommt `src/ohneStile/` dazu: eine kleine Datei je Bereich, die „kein Stil“ meldet.
- **Die Grenze prüft der Compiler:** Milchglas-Code ruft Stil-Code nur über eine Schnittstelle im Feature (etwa
  `KochStil` mit Kopf, Seite, Knöpfen und Timern) und eine Wahl-Funktion (`kochStil()`), die es in `src/stile/` und in
  `src/ohneStile/` gibt. Greift Milchglas-Code direkt auf Stil-Code zu, bricht der normale Build, weil der Stil-Code
  dann fehlt.
- **Standardmäßig abgeschaltet:** App, `check` und CI bauen ohne Stile. Die App zeigt Milchglas wie heute schon
  (`ruhendeStileAus`). Wer an den Stilen arbeitet, baut mit `-Pfoody.stile`; dann laufen auch ihre Tests und Bilder.
  Tests „in allen Stilen“ laufen über `GEBAUTE_STILE` (`:core:designsystem`): ohne Schalter nur Milchglas, mit allen.
- **In `:core:designsystem` bleibt** das Gerüst, das Theme und Komponenten lesen: `FoodyStil`, `StilWerte`,
  `StilTexte`. Die `stilText`-Wörter in Milchglas-Dateien bleiben vorerst stehen: Es sind nur Texte, neue Bildschirme
  nutzen sie nicht. Die Vergleichsbilder der Stile bleiben in `src/test/screenshots`.

**Verworfen:**
- *Ein eigenes Modul `:stile`* (der erste Entwurf): Die Tests der Stile bauen ihre Daten mit den Hilfen ihres Features
  (Datenbank im Speicher, ViewModel, Beispiele), die nur im Feature sichtbar sind. Ein Modul hätte diese Hilfen je
  Feature kopieren oder über Test-Fixtures teilen müssen, dazu ≈ 56 Typen öffentlich machen und je Bildschirm einen
  Platz über die App-Hülle anschließen. Der Schalter je Modul gibt dieselbe harte Grenze für etwa den halben Aufwand.
- *Je Feature ein eigenes Stil-Modul:* dieselben Kosten wie oben, fünffach.
- *Nur Ordner und ein Prüftest:* Die Grenze hielte nur, solange der Test läuft, und die Stile würden weiter mitgebaut.
- *Mitbauen statt abschalten:* Jede Änderung an einem Zustand würde die Stile brechen und müsste sofort behoben werden;
  genau dieses Mitziehen soll A13 vermeiden.
- *Löschen:* Entscheidung des Nutzers vom 15.12.2026, die Stile bleiben.

**Folgen:**
- Die Stile veralten, solange sie abgeschaltet sind. Wer sie zurückholt, baut zuerst mit `-Pfoody.stile` und behebt
  die Brüche, die V4 hinterlassen hat. Der letzte Stand, in dem alles zusammen lief, ist der Tag `v3-final`.
- Build und Tests ohne Schalter werden schneller (146 Bilder weniger), die APK wird kleiner (Code der Szenen).
- Umgesetzt in sechs PRs, jeder mit unveränderten Milchglas-Bildern und grün mit und ohne Schalter: Kochen (mit dem
  Schalter selbst), Woche und Einkauf, Rezepte, Heute, Einstellungen, Blättern in der App (`SeitenStil`, Shamisen).
  Einstellungen und App kamen vor dem Designsystem, weil sie Bausteine der Stile direkt nutzten.
- **Nicht hinter dem Schalter** (Entscheidung des Nutzers vom 16.12.2026, hier aufzuhören): `:core:designsystem` mit
  den Bausteinen je Stil (`stil/<stil>/`), `StilBausteine`, `StilFelder`, den Weichen in Komponenten und Theme und den
  22 Schriften der Stile; dazu die Widget-Farben in `:app` und `:katalog`. Kein Feature greift mehr direkt darauf zu;
  der Code wird mitgebaut, aber nicht weiterentwickelt. Wer ihn später abschaltet, macht es nach demselben Muster.
  Seit 23.12.2026 laufen wenigstens die Stil-Bildtests von `:katalog` (44 Bilder) nur noch mit dem Schalter.
- Kein Server-Rebuild.
