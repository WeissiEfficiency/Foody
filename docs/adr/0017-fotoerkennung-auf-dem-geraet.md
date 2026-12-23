# ADR 0017: Fotoerkennung auf dem Gerät mit Qwen3-VL (seit 2026-11-08: 4B, vorher 2B „food-analysis“)

Status: angenommen (2026-11-01), im Alltag abgenommen (Nutzer, 2026-12-23). Der Plan `ToDoS/foto-erkennung-plan.md` ist
erledigt und gelöscht (Git-Verlauf). Ergänzt ADR 0011.

**Kontext:** Nach dem Essen soll ein Foto genügen, und Foody schlägt den Tagebucheintrag vor: ein eigenes Rezept mit
Portionen, etwas Gekauftes mit geschätzten Werten oder einen Teller aus Zutaten. Der Nutzer will, dass das nur auf dem
Handy läuft (OnePlus 13R, Snapdragon 8 Gen 3, 12 GB RAM). Der Server soll bleiben, wie er ist, und kein Foto soll das
Gerät verlassen. ADR 0011 sieht KI dagegen nur über den eigenen Server vor (`POST /ki/…`). Das gilt weiter für die
KI-Hilfe (`ToDoS/ki-plan.md` (Git-Verlauf)), nicht für die Fotoerkennung. Es kamen nur auf Essen trainierte Modelle in Frage.
Gemessen wurde mit öffentlichen Daten, weil es keine eigenen Fotos mit Sollwerten gibt: 100 Testbilder aus Nutrition5k
(gewogene Zutaten und kcal) und 22 frei lizenzierte Fotos deutscher Gerichte (Wikimedia Commons). Messskripte,
Rohantworten und Protokolle liegen außerhalb des Repos im Archiv
(`OpenCloud\Persönlich (2)\Dev\Backup\archiv\foody-messung`: `ergebnisse\`, `daten\`, `werkzeuge\`). Die Modelle und
llama.cpp wurden am 18.11.2026 gelöscht, sie lassen sich neu herunterladen.

**Messung (PC, gleiche 4-Bit-Dateien wie auf dem Handy):**

| Modell | Gericht aus Liste gewählt | frei richtig benannt | kcal-Fehler (Median) | Gramm-Fehler (Median) |
|---|---|---|---|---|
| **Qwen3-VL-2B + „food-analysis“** (eigene Trainingsanweisung) | 73–82 % | 45 % | 65 % | 67 % |
| Qwen3-VL-2B ohne Adapter | 82 % | 36 % | 67 % | 75 % |
| NutriScan-3B (Qwen2.5-VL-3B) | 64 % | 23 % | 81 % | gibt keine Gramm |
| SmolVLM2-500M + CaLoRAify | 0 % | 14 % | – | – |
| CalorieCLIP (nur kcal) | – | – | 17 %* | – |

\* CalorieCLIP ist auf Nutrition5k trainiert, die Testbilder kennt es vermutlich. Bei den deutschen Gerichten liegen
nur 59 % seiner Werte in einer plausiblen Spanne. Der CaLoRAify-Adapter ist nach seinem Trainingsstand nur 6 Schritte
trainiert. Die Spanne 73–82 % kommt aus mehreren Läufen und Bildgrößen; bei 22 Bildern ist ein Treffer 4,5 Punkte.

**Handy (OnePlus 13R, llama.cpp b12024, nur CPU, 6 Threads):** Laden 5–7 s, Arbeitsspeicher 2,6–3,5 GB. Je Foto
11 s bei 256 Bild-Tokens, 25 s im Median bei voller Bildgröße (bis 85 s bei großen Fotos). Die Adreno-GPU (OpenCL)
stürzt beim Bildteil ab; die Hexagon-NPU lässt Android fremde Programme nicht nutzen. Grenze laut Nutzer: bis 60 s je
Foto, Ziel 15–30 s.

**Entscheidung:**
- Modell: **Qwen3-VL-2B-Instruct mit dem LoRA-Adapter „food-analysis“**, zusammengeführt, Sprachteil `Q4_K_M`
  (1,1 GB), Bildteil `Q8_0` (0,45 GB), zusammen 1,55 GB. Anweisung wie im Training des Adapters.
- Bildgröße: höchstens **512 Bild-Tokens**. Gleiche Genauigkeit wie volle Größe, auf dem Handy geschätzt ~20 s.
  Gemessen wird das in Phase 2 in der App.
- Laufzeit: **llama.cpp** (`libllama`, `libmtmd`) auf der **CPU**, ohne GPU und NPU.
- Das Modell rechnet Nährwerte nur dort, wo es keine Quelle gibt. Rezept und Katalog liefern die Werte, das Modell
  wählt nur aus und schätzt die Menge. kcal und Gramm des Modells sind in der Vorschau als geschätzt markiert.
- ~~Für „welches Rezept?“ bekommt das Modell eine Auswahlliste mit „keins davon“.~~ Gestrichen (Nachtrag unten).
- Die Abbruchgrenze aus dem Plan (≥ 80 % richtig) wird mit 73–82 % nur knapp erreicht. Gebaut wird trotzdem, weil der
  Vorschlag immer eine Vorschau ist und der Wochenplan als Vorschlag dazukommt. Die eigentliche Prüfung ist die
  Abnahme im Alltag (Phase 5).
- Modelldatei wird nicht mit der APK ausgeliefert, sondern einmal importiert (SAF, z. B. aus OpenCloud) und liegt in
  `filesDir`. Nur das Handy bekommt sie; auf dem Tablet bleibt der Knopf ausgeblendet.

**Verworfen:**
- *Claude oder ein anderes Cloud-Modell über die API:* deutlich genauer, aber das Foto verließe das Gerät, und es
  kostet je Foto. Der Nutzer will alles auf dem Handy.
- *Über den eigenen Server (ADR 0011):* Server soll unverändert bleiben; die Erkennung hinge am Netz.
- *NutriScan-3B:* schwächer beim Erkennen, gibt keine Gramm, Basis unter der Qwen Research License.
- *SmolVLM2 + CaLoRAify:* praktisch untrainiert, erkennt fast nichts.
- *CalorieCLIP als zweite kcal-Meinung:* nicht besser als das Bild-Sprach-Modell bei deutschen Gerichten; ein zweites
  Modell und eine zweite Laufzeit (ONNX) lohnen sich nicht.
- *Gemma 4, Gemini Nano, Klassifikatoren (Food-101):* nicht auf Essen trainiert, auf dem 13R nicht verfügbar bzw. ohne Mengen.

**Lizenzen:** Qwen3-VL-2B-Instruct steht unter Apache 2.0, der Adapter „food-analysis“ unter OpenRAIL (Nutzung erlaubt,
mit Nutzungsbeschränkungen gegen Missbrauch). Für die private App passt beides. llama.cpp steht unter MIT.

**Folgen:**
- Neues Modul `:core:erkennung` mit llama.cpp als nativer Bibliothek (nur `arm64-v8a`) und einer dünnen JNI-Hülle.
  Statt der vorgebauten Android-Ausgabe (über 140 MB, mit Symbolen) wird llama.cpp selbst gebaut: statisch, nur CPU,
  eine Bibliothek mit 5,5 MB, fertig eingecheckt (Phase 2).
- Die App braucht beim Erkennen etwa 3 GB Arbeitsspeicher, davon 1,1 GB Gewichte im Dateicache (mmap), und gibt
  das Modell danach wieder frei.
- `docs/security.md` bekommt einen Abschnitt: Fotos bleiben auf dem Gerät; einmaliger Import der Modelldatei.
- Fällt der Adapter weg (Lizenz, Pflege), ist das unveränderte Qwen3-VL-2B fast gleich gut und eine reine Dateitausch-Frage.

**Nachtrag (2026-11-02, Phase 2):** Der Nutzer braucht keinen Abgleich mit eigenen Rezepten oder Zutaten: Das
Foto soll nur erkannt und mit seinen kcal als freier Eintrag am Tag vorgeschlagen werden. Die Auswahlliste und die
Wege „Rezept“ und „Teller“ sind gestrichen. Die Messung in der App auf dem 13R bestätigte das: Mit Auswahlliste
wählte das Modell auch für fünf Gerichte außerhalb der Liste jedes Mal ein Rezept.

**Nachtrag (2026-11-08): Umstieg auf Qwen3-VL-4B.** Nach dem ersten Alltagstest war die Erkennung „richtig schlecht“:
falsches Gericht, englische Namen, kcal weit daneben. Neu gemessen mit denselben Testbildern, 512 Bild-Tokens, PC:

| Modell und Anweisung | deutsche Gerichte frei erkannt | kcal-Fehler Nutrition5k (Median) | kcal plausibel (deutsch) | Auswahl aus Liste |
|---|---|---|---|---|
| 2B „food-analysis“, Trainingsanweisung (bisher) | 45 %, englisch | 65 % | 59–64 % | 73–77 % |
| 2B, Trainingsanweisung + „Name auf Deutsch“ | 27 % | keine kcal mehr | – | 77 % |
| **4B, freie Anweisung mit Zutaten, Name auf Deutsch** (gewählt) | **41 %, deutsch** | **43 %** | **91 %** | 91 % |
| 4B, dieselbe ohne „auf Deutsch“ | 45 %, englisch | 37 % | 86 % | 91 % |
| 4B, ohne Zutatenliste | 41 % | 43 % | 73 % | 91 % |
| 4B, höchstens 5 Zutaten | 36 % | 43 % | 77 % | 91 % |
| 4B, Trainingsanweisung des 2B-Adapters | 5 % (meist nur Nährwerte) | 40 % | 33 % | 96 % |

- Gewählt: **Qwen3-VL-4B-Instruct** in Qwens eigenen GGUF-Dateien (`Q4_K_M` 2,5 GB, Bildteil `Q8_0` 0,45 GB,
  zusammen 2,95 GB, Apache 2.0), ohne Adapter. Anweisung `FotoAnweisung.GERICHT`: JSON mit `dish_name` auf Deutsch,
  Zutaten in Gramm und Nährwerten. Die Zutatenliste nutzt Foody nicht, mit ihr schätzt das Modell die kcal aber
  besser. Die Antwort liest `FotoErkennung` unverändert.
- **Handy (13R, CPU, 6 Threads):** 34 s je Foto im Median (21–44 s, ein Ausreißer 82 s), Laden über `llama-server`
  27 s, Arbeitsspeicher 3,7 GB. Das Zeitlimit steigt deshalb von 60 auf **90 s** (Laden und Antwort zusammen),
  höchstens 600 statt 400 Antwort-Tokens (mit Zutatenliste bis etwa 450). Die Grenze von 2 GB freiem Speicher bleibt:
  Die Gewichte liegen per mmap im Dateicache.
- Spezialitäten bleiben schwach (Leberkäse → „Schinkenbrötchen“, Currywurst → „Würstchen mit Pommes“). Dafür gibt es
  das Gedächtnis eigener Korrekturen (Phase 6). Ein Modell mit 8B wäre auf dem Handy zu langsam und zu groß.
- Die Messung liegt im Archiv unter `foody-messung\ergebnisse\qwen3-4b-*` und `handy-4b-frei-de-512.json`.

**Nachtrag (2026-12-23, V28): Neuere Modelle geprüft, Qwen3-VL-4B bleibt.** Gleiche 122 Testbilder, gleiche Anweisung,
512 Bild-Tokens, 4 Bit, nur am PC gemessen:

| Modell (Größe) | deutsche Gerichte frei erkannt | kcal-Fehler Nutrition5k (Median) | mittlerer kcal-Fehler | kcal plausibel (deutsch) | Zeit je Foto (PC) |
|---|---|---|---|---|---|
| **Qwen3-VL-4B** (2,95 GB, heute) | 8 von 22 | **43 %** | 119 kcal | **81 %** | 1,2 s |
| Qwen3.5-4B (3,4 GB) | 10 von 22 | 50 % | 123 kcal | 81 % | 1,1 s |
| Gemma 4 E4B (5,2 GB) | 6 von 22 | 51 % | 143 kcal | 73 % | 1,1 s |
| Qwen3.5-9B (6,6 GB) | **13 von 22** | 46 % | **112 kcal** | 68 % | 2,0 s |

- Bei den kcal ist keines nachweisbar besser als das heutige (Bild für Bild verglichen, die Unterschiede liegen im
  Zufallsbereich). Eine Wiederholung mit dem heutigen Modell streut selbst: 8 statt 9 Gerichte, 81 statt 91 % plausibel.
- Qwen3.5-9B benennt Gerichte besser (5 mehr, keines schlechter), schätzt deutsche Gerichte aber oft zu hoch
  (Kartoffelsalat 1200 kcal). Mit 6,6 GB ist es für das 13R (12 GB) zu groß und wäre dort langsamer als die heutigen
  34 s; auf dem Handy gemessen wurde es deshalb nicht.

**Nachtrag (2026-12-23): Hinweis und Gewicht vom Nutzer.** Was das Modell am Foto nicht sehen kann, weiß der Nutzer oft:
was drauf ist und was es wiegt. Gemessen mit Qwen3-VL-4B an den 100 Tellern aus Nutrition5k, nur am PC:

| Angabe des Nutzers | mittlerer kcal-Fehler | gegenüber heute (95-%-Bereich) |
|---|---|---|
| keine | 120 kcal | – |
| Gewicht | 98 kcal | nicht gesichert |
| die drei wichtigsten Zutaten, deutsch wie in der App | 116 kcal | nicht gesichert |
| Zutaten deutsch, danach auf das Gewicht umgerechnet (gewählt) | **78 kcal** | −41 (−68 bis −16) |
| Zutaten englisch, danach auf das Gewicht umgerechnet | 74 kcal | −44 (−72 bis −19) |
| Zutaten englisch und Gewicht in der Anweisung | 70 kcal | −50 (−74 bis −29) |

- Gebaut: neben dem Foto „Was ist drauf?“ mit „Mit Hinweis erkennen“; eine eingetragene Menge bleibt stehen, und Foody
  rechnet darauf um (Regel 29). Das Gewicht geht nicht ans Modell: Das wäre kaum besser und bräuchte nach jedem Wiegen
  eine neue Erkennung. Die Erkennung läuft weiter ab dem Foto; der Hinweis ist freiwillig und startet sie neu.
- Der Hinweis allein macht die kcal kaum genauer, er sorgt für den richtigen Namen (20 von 22 deutschen Gerichten statt
  8, wenn das Gericht im Hinweis steht). Genauer werden die kcal erst mit dem Gewicht. Auf dem Handy ist beides noch nicht gemessen.
- Nicht gebaut: eine Liste deutscher Gerichte in der Anweisung (gestrichen, Nachtrag unten). Mit etwa 90 Namen stieg die Trefferzahl von 8 auf 13–14
  von 22, der kcal-Fehler bei fremden Gerichten aber eher auch (+15 kcal, −5 bis +32). Mit 30 Namen waren es 17 von 22
  bei gleichem kcal-Fehler (−6, −22 bis +8); fast alle Testgerichte standen aber auf der Liste, im Alltag wird es
  weniger sein. 30 Namen sind 220 Tokens mehr und kosten auf dem Handy bei jedem Foto geschätzt rund 10 s.
- Nicht übernommen: der Adapter „Beforeat v8“ (LoRA für Qwen3-VL-4B, 66 MB, ohne Lizenzangabe). An Nutrition5k liegt er
  ohne Angaben des Nutzers bei 96 statt 119 kcal (−23, −50 bis +1), mit Hinweis und Gewicht ist er nicht besser (+3, −12
  bis +19). Er wurde mit rund 3.100 Nutrition5k-Tellern trainiert, unsere Testbilder können darunter sein. Bei den
  deutschen Gerichten ist er schlechter: kcal plausibel bei 11 von 22 statt 17 von 21, Namen trotz deutscher
  Anweisung oft englisch, mit Hinweis 17 statt 20 von 22 richtig.

**Nachtrag (2026-12-23, V28): Kurze Gerichteliste gestrichen.** Gemessen mit Qwen3-VL-4B am PC, einmal je Foto: 22 Fotos
von Gerichten, die fast alle auf der Liste stehen, und 39 Fotos (Wikimedia Commons) von 20 üblichen Gerichten, die nicht
darauf stehen. Die Anweisung sagt ausdrücklich, einen Namen nur zu nehmen, wenn er klar zum Foto passt.

| Anweisung | Gerichte auf der Liste richtig | andere Gerichte richtig | davon mit falschem Namen von der Liste |
|---|---|---|---|
| ohne Liste (heute) | 8 von 22 | **18 von 39** | – |
| feste Liste, 30 deutsche Gerichte | **17 von 22** | 12 von 39 | 17 von 39 |
| 30 jüngste Namen aus Tagebuch und Wochenplan | 8 von 22 | 17 von 39 | nicht ausgezählt |

- Die feste Liste verschiebt Fehler, statt sie zu beheben: Aus „Pizza Margherita“ wird „Flammkuchen“, aus
  „Pancakes“ „Kaiserschmarrn“, aus Hähnchencurry „Currywurst mit Pommes“. Solche Namen klingen richtig und fallen beim
  Bestätigen weniger auf als „Suppe“.
- Eigene Namen helfen nicht; im Tagebuch stehen vor allem Produkte und Snacks.
- Die kcal ändern sich kaum (andere Gerichte plausibel: 29 von 37 ohne, 28 von 39 mit fester Liste).
- Die Zeit auf dem Handy wurde deshalb nicht gemessen. Für den richtigen Namen bleibt der Hinweis „Was ist drauf?“.
