# Prüfbericht Foody V3

Bestandsaufnahme für Foody V4 (Konzept 1, Schritt 1). Geprüft am 15.12.2026, Stand `main` d88254fa, App 3.14.1.

**Ampel:** 🟢 behalten · 🟡 verbessern · 🔴 neu bauen, ergänzen oder streichen.

## Kurzfassung

**Das Fundament trägt. Foody wird umgebaut, nicht neu gebaut.**

- **Technisch gesund:** Die App baut ohne Fehler, alle 2.267 automatischen Tests laufen durch, die 317 Vergleichsbilder
  stimmen. Die Datenbank lässt sich von jeder unterstützten alten Version sauber auf den neuen Stand bringen, die Module
  sind nicht verflochten. Nach dem Konzept sind das genau die beiden Bedingungen, unter denen sich ein Neubau nicht lohnt.
  Die 12 offenen Sicherheitswarnungen von GitHub betreffen nur Werkzeuge zum Bauen und Prüfen, nicht die App auf dem
  Handy und nicht den Server.
- **Richtig gerechnet:** Alle 10 Testlebensmittel und der Beispieltag stimmen mit der Handrechnung bis auf die
  Nachkommastelle. Abweichungen gibt es nur durch Rundung (höchstens wenige kcal am Tag).
- **Das Designsystem Milchglas ist sauber umgesetzt** und deckt sich mit seiner Beschreibung. Deine Rückmeldung aus dem
  Alltag („passt so, Einpflegen und Analyse funktionieren“) bestätigt die Prüfung.
- **Für die V4-Ziele fehlen große Teile:**
  - Es gibt keine Vitamine und Mineralstoffe.
  - Das Tagebuch vergisst beim Speichern Ballaststoffe, Salz und die Herkunft eines Werts.
  - Marken findet die Suche gar nicht (0 von 20).
  - Ein Eintrag braucht meist 4–9 Tipps statt höchstens 3.
  - Health Connect fehlt ganz.
- **Die Doku ist zu viel und teils falsch.** Sie bremst jede neue Claude-Session. Dazu kommt Code für große Schrift, den
  du nicht brauchst.

| Ampel | 15.12. (V3) | 22.12. (V4) |
|---|---|---|
| 🟢 grün | 32 | 67 |
| 🟡 gelb | 29 | 2 |
| 🔴 rot | 11 | 0 |
| – gestrichen oder nicht bewertet | – | 4 |

**Die Tabellen der Funktionen zeigen den Stand der Abnahme V4 (22.12.2026).** Kurzfassung oben, Messwerte und
„Konzept und Wirklichkeit“ beschreiben die V3 vom 15.12.

## So wurde geprüft

Drei Prüfer haben gleichzeitig gearbeitet, nur lesend. Im Code wurde nichts geändert.

- **Technik-Check:** Er hat die App gebaut und alle Tests laufen lassen, auch die Datenbank-Updates auf einem
  Test-Emulator. Dazu kamen ein Code-Review jedes Moduls, der Repo-Struktur-Check (Ergebnis in
  `docs/STRUKTUR-CHECK.md`), eine Suche nach totem Code und alter Doku und eine Prüfung der Datenbank.
- **Design-Check:** Er hat jeden Bildschirm gegen Milchglas geprüft, anhand der Vergleichsbilder hell und dunkel, und
  pro typischem Eintrag die Tipps gezählt. Kontraste wurden nachgerechnet, die Bildschirmleser-Texte geprüft. Große
  Schrift ist auf deinen Wunsch gestrichen und wurde nicht geprüft.
- **Rechen-Check:** Er hat eigene Prüf-Tests geschrieben, die den echten App-Code rechnen lassen: 10 Testlebensmittel,
  einen Beispieltag, Einheiten, Rundung, 50 Suchbegriffe, Datenlücken und Plausibilität. Die Tests liegen nur bei dir
  in `C:\Dev\Foody-Pruefung\`, nicht auf GitHub, und werden in V4 wiederholt.
- **Nachtrag Sicherheitswarnungen:** Die Dependabot-Warnungen von GitHub hatte der Technik-Check übersehen. Sie sind am
  15.12. nachgeprüft: für jede Warnung mit `gradlew buildEnvironment` und `:<modul>:dependencies`, wo das Paket steckt.

Die ausführlichen Berichte der drei Prüfer mit allen Belegen (Datei und Zeile, Messwerte) liegen in
`C:\Dev\Foody-Pruefung\ergebnisse\` (`technik-check-`, `design-check-`, `rechen-check-2026-12-15.md`).

## Ampel pro Funktion

### Fundament

| Funktion | Ampel | Warum | Beleg |
|---|---|---|---|
| App bauen, Code-Prüfung (Lint), Kotlin-Stil | 🟢 | Ohne Fehler und ohne Befund | `gradlew check`, `ktlintPruefen` |
| Automatische Tests | 🟢 | 2.267 Tests ohne Fehler; 4 pausieren bewusst (Stilwahl ruht) | Technik-Bericht |
| Vergleichsbilder der Bildschirme | 🟢 | 317 Bilder, keine Abweichung | `verifyRoborazziDebug` |
| Datenbank und Updates | 🟢 | 15 Tabellen; Update 9 → 10 → 11 sauber, nie „Daten wegwerfen“; auf dem Emulator geprüft | `:core:data:connectedCheck` |
| Sync-Server und Sync | 🟢 | Passwörter und Zugänge sicher gespeichert, nur verschlüsselte Verbindungen, 141 Server-Tests | Technik-Bericht |
| Sicherung (ZIP) | 🟢 | Importe sind gegen manipulierte Dateien geschützt | `Sicherung.kt` |
| Aufbau in Module | 🟢 | Bereiche kennen sich nicht, Abhängigkeiten nur nach unten | alle `build.gradle.kts` |
| Platz für eine zweite App (Sport-App) | 🟢 | Bausteine sind vorbereitet; die Katalog-App zeigt schon, dass es geht | `settings.gradle.kts` |
| Sicherheitswarnungen (Dependabot) | 🟢 | Die Pakete stecken nur in Werkzeugen zum Bauen und Prüfen und kommen jetzt in behobenen Versionen (#477, Tabelle unter „Messwerte“); Guava in der App seit #472 | GitHub |
| Test-Hilfen | 🟡 | Dieselben Hilfsfunktionen 5–7-mal kopiert statt an einer Stelle | `*/TestHilfen.kt` |
| Ruhende Stile | – | Nicht bewertet (ADR 0024); bauen und testen fehlerfrei, sind aber gut ein Drittel des App-Codes | Technik-Bericht |

### Lebensmittel finden

| Funktion | Ampel | Warum | Beleg |
|---|---|---|---|
| „Zuletzt gegessen“ | 🟢 | „Zuletzt & oft“: 8 Einträge, jüngste und häufigste gemischt, filtert beim Tippen mit, Menge vom letzten Mal | Regeln 38, 47 |
| Suche nach Grundlebensmitteln | 🟢 | 30 von 30 unter den ersten drei; beste Treffer zuerst, Tippfehler erlaubt | Abnahme 22.12. |
| Suche nach Marken | 🟢 | 18 von 20 mit Open Food Facts (online, abschaltbar); gefundene Produkte sind danach offline da | Abnahme 22.12. |
| Bundeslebensmittelschlüssel (BLS) | 🟢 | 7.140 Lebensmittel offline, 99,3 % mit allen Makros | Datenlücken |
| BLS-Suche allein | 🟢 | Katalog und BLS stehen in einer Liste nach Rang | Abnahme 22.12. |
| Barcode | 🟢 | Erst im eigenen Katalog, sonst Open Food Facts (nur die Nummer wird gesendet, abschaltbar) | `OffProduktSuche.kt` |
| Foto der Nährwerttabelle | 🟢 | Name und Menge sind vorgeschlagen, nichts muss getippt werden; Werteprüfung fragt nach | Regeln 40, 47, 48 |
| Foto vom Teller (KI auf dem Handy) | 🟡 | Unverändert: läuft auf dem Gerät, aber 2,95 GB Modell, bis zu 90 s, Abnahme „passt einigermaßen“; drei neuere Modelle gemessen, keines klar besser (V28, 23.12.) | ADR 0017 |
| Eigener Eintrag | 🟢 | Funktioniert mit Werteprüfung; „Frei eintragen“ steht direkt unter dem Suchfeld (#475), die Werte tippt man selbst | `Erfassen.kt` |
| Plausibilitätsprüfung | 🟢 | V4-Regeln (15 %, Teil im Ganzen, Salz/Natrium …) mit Rückfrage auf allen Wegen | Regel 40 |
| Dubletten erkennen | 🟢 | „Gibt es schon“ auch bei ähnlichem Namen | Regel 49 |
| Open-Food-Facts-Daten getrennt speichern | 🟢 | Eigene Tabelle `off_produkt`, Quelle genannt | ADR 0026 |

### Nährwerte

| Funktion | Ampel | Warum | Beleg |
|---|---|---|---|
| Umfang der Nährwerte | 🟢 | 28 Werte mit gesättigten Fettsäuren, Natrium, Alkohol, 18 Vitaminen und Mineralstoffen; je Mikronährstoff im Mittel BLS 97,9 %, Startdaten 75,1 % gefüllt (Ziel 80 %; der Rest sind Gewürze, Mischungen und Sammelnamen ohne amtlichen Wert) | ADR 0026, Abnahme 22.12. |
| Was das Tagebuch festhält | 🟢 | Alle Nährwerte des Eintrags | ADR 0026 |
| Herkunft und „geschätzt“ im Tagebuch | 🟢 | Gespeichert und in der Zeile des Eintrags zu sehen | ADR 0026 |
| Werte der Startdaten (379 Zutaten) | 🟢 | Jetzt 386; 305 nehmen alle Werte ihres BLS-Eintrags, Banane und Haferflocken stimmen | Regel 50 |
| Stückgewichte | 🟢 | Ei 52 g ohne Schale | Regel 50 |
| Fehlende Makros in Tagessummen | 🟢 | Auch Eiweiß, Kohlenhydrate und Fett zeigen „mind.“ | Regel 43 |

### Rechnen

| Funktion | Ampel | Warum | Beleg |
|---|---|---|---|
| Nährwerte für eine Menge | 🟢 | Alle 10 Testlebensmittel exakt wie von Hand gerechnet | Prüf-Test `zehnLebensmittel…` |
| Rezept: Werte je Portion, skalieren | 🟢 | Gleich bei 1–7 Portionen, keine Rundungsfehler | Prüf-Test `einheitenUndUmrechnung` |
| Rezeptportion ins Tagebuch | 🟢 | Stimmt, Wochenplan zeigt dieselben 405 kcal | Beispieltag |
| kJ ↔ kcal | 🟢 | Ein Faktor, einmal gerundet, ohne Verlust hin und zurück | Prüf-Test `rundungUndKjKcal` |
| Energie aus Packungsangaben | 🟢 | Die aufgedruckten kcal gelten (Regel 56, #474); schon angelegte Produkte behalten ihren Wert, bis die Packung neu übernommen wird | Bertolli, Ben's, Kölln |
| Tagessumme kcal | 🟢 | Bewusst so (Entscheidung 4): Summe gerundeter Zeilen, wenige kcal Unterschied | Entscheidung 4 |
| Wochenplan-Tag gegen Tagebuch-Tag | 🟢 | Bewusst so (Entscheidung 4): gleiche Gerichte, ±1 kcal durch Runden | Entscheidung 4 |
| Tagesziel und Rest | 🟢 | Richtig; es gibt aber nur ein kcal-Ziel, keine Ziele für Eiweiß oder Mikros | Beispieltag |
| Zucker-Richtwert | 🟢 | Bewusst so (Entscheidung 5): zählt allen Zucker, auch aus Obst und Milch; V20 gestrichen | Entscheidung 5 |
| Wochenüberblick fürs Tagebuch | 🟢 | Kalenderwoche mit Durchschnitt, Vitaminen und Mineralstoffen gegen die DGE-Referenzwerte | Regeln 54, 55 |
| Einheiten (g, kg, ml, l, Stück, EL, TL) | 🟢 | Keine falsche Umrechnung; beim Eintragen auch kg, l, Packung, „Scheibe“ und „Becher“ (Regel 57, #474) | Rechen-Bericht |
| ml ↔ g (Dichte) | 🟢 | Nur mit Dichte, sonst „nicht rechenbar“ statt einer falschen 0 | Prüf-Test |
| Produkt anlegen, Menge ändern | 🟢 | Rückrechnung exakt, auch nach mehrfachem Ändern | Prüf-Test |
| Widget-Zahlen | 🟢 | Rechnen mit derselben Funktion wie Heute und Tagebuch | `WidgetDaten.kt` |

### Bedienung und Design

| Funktion | Ampel | Warum | Beleg |
|---|---|---|---|
| Designsystem Milchglas (Farben, Glas, Formen, Schrift) | 🟢 | Code und Beschreibung stimmen Zelle für Zelle überein | Abgleich |
| Heute (Handy und Tablet) | 🟢 | Wie der Entwurf | Vergleichsbilder |
| Tagebuch | 🟢 | Klar, „mind.“ bei Lücken, Löschen beschriftet | Vergleichsbilder |
| Rezepte (Liste, Detail, Analyse, Editor) | 🟢 | Nennt fehlende Werte offen („Für 2 von 5 Zutaten fehlen Werte“) | Vergleichsbilder |
| Kochen, Woche, Einkauf, Einstellungen | 🟢 | Wie geplant, nur Kleinigkeiten | Vergleichsbilder |
| Tablet-Ansichten | 🟢 | Zweispaltig, wo es passt | Vergleichsbilder |
| Packung scannen, Foto bestätigen | 🟢 | Herkunft und „geschätzt“ sind beim Bestätigen sichtbar | `PackungEingabe.kt` |
| Tipps pro Eintrag (Ziel ≤ 3) | 🟢 | Alle häufigen Wege in höchstens 3 Tipps; nur Nährwerttabelle (4–5, zwei davon in der Kamera) und freier Eintrag brauchen mehr | Tipp-Tabelle unten |
| Eintragen: Suchseite | 🟢 | Fokus, vorbelegte Menge und kcal je Treffer; Suchfeld und Zeilen wie im Zutatenkatalog (#475) | `Erfassen.kt` |
| „Eintragen“, „Scannen“, „Foto“ auf Heute | 🟢 | Drei gleich große Knöpfe | Vergleichsbilder |
| Mahlzeit-Vorlagen / „wie gestern“ | 🟢 | Beides da, Vorlagen mit Sync | Regeln 51, 52 |
| Zutatenkatalog | 🟢 | Art und Herkunft stehen in Liste und Editor; Kategorien heißen wie die Einkaufsabteilungen (Regel 58, #476) | `ShoppingCatalog.kt` |
| Widgets | 🟢 | In der Farbwelt der App, hell und dunkel wie das System (#475) | Vergleichsbilder |
| Kontraste der Farbwelten | 🟢 | Alle zugesagten Paare halten den Mindestkontrast | Kontrast-Rechnung |
| Kontrast der Fehlertexte | 🟢 | Eigenes Rot je Farbwelt, überall mindestens 4,5 (vorher 2,7–4,1 in 7 von 8) | `KontrastTest.fehlerAlsText` |
| Markierung nur durch Farbe | 🟢 | Vorausgefüllte und geschätzte Felder tragen ein Symbol, der Bildschirmleser nennt die Herkunft | `Vorausgefuellt.kt` |
| Bildschirmleser | 🟢 | Gut beschriftet; Lücken auf der Eintragen-Seite geschlossen (V15) | Design-Bericht |
| Größe der Tippflächen | 🟢 | Überall mindestens 48 dp | Design-Bericht |
| Baustein „Initiale“ | – | Gestrichen (A9, #438) | – |
| Katalog-App (Designsystem zum Ansehen) | 🟢 | Zeigt alle Milchglas-Bausteine; zeigt aber überwiegend ruhende Stile | Technik-Bericht |

### Neue V4-Bausteine

| Funktion | Ampel | Warum | Beleg |
|---|---|---|---|
| Health Connect | 🟢 | Schreibt Energie und alle bekannten Nährstoffe; auf dem Emulator Energie, Makros, Zucker, Vitamin C und Calcium zurückgelesen und verglichen | Regel 53, Abnahme 22.12. |
| Rezepte mit automatischer Nährwertberechnung | 🟢 | Gibt es schon (Konzept-Idee „Muss“), bekommt mit V4 die Mikros | Rezept-Detail |
| Einkaufsliste aus dem Wochenplan | 🟢 | Gibt es schon (Konzept-Idee „Kann“) | Einkauf |
| Widget mit Kalorien | 🟢 | Rest des Tagesziels und gegessenes Eiweiß | `HeuteWidget.kt` |

### Ordnung und Doku

| Funktion | Ampel | Warum | Beleg |
|---|---|---|---|
| README, Architektur-Doku, Sicherheits-Doku | 🟢 | Auf dem Ist-Stand | #447, Abnahme 22.12. |
| Alte Pläne, Specs, Reviews | – | Gelöscht (A4, #436) | – |
| CLAUDE.md | 🟢 | Kurz und für V4 | `CLAUDE.md` |
| ADRs (Entscheidungen) | 🟢 | Gegen den Code geprüft, zwei abgelöste gelöscht | #446 |
| Code und Tests für große Schrift | – | Gestrichen (A2, #437) | – |
| Arbeitskopien und Branches | 🟢 | Aufgeräumt (A10); drei neuere Arbeitskopien unter `.claude/worktrees/` liegen noch da | `git worktree list` |

## Messwerte

### Zehn Testlebensmittel (kcal)

App = Foody mit Startdaten. BLS = Bundeslebensmittelschlüssel. Packung = Angabe eines echten Produkts aus Open Food
Facts (bei Banane und Apfel ohne Packung: USDA).

| Lebensmittel | App | BLS | Packung (Produkt) | Bewertung |
|---|---|---|---|---|
| 100 g Haferflocken | 374 | 350 | 361 (Kölln) | 🟡 +4–7 % (alter Stand) |
| 1 Ei | 83 | 81 | 92 (Aldi, 60 g) | 🟡 Stückgewicht mit Schale |
| 250 ml Vollmilch 3,5 % | 161 | 159 | 160 (Weihenstephan) | 🟢 |
| 1 Banane | 110 | 96 | 107 (USDA) | 🟡 +15 % gegen BLS |
| 1 Scheibe Vollkornbrot | 106 | 106 | 89 (Mestemacher) | 🟢 je nach Brot |
| 250 g Magerquark | 170 | 168 | 175 (Gut & Günstig) | 🟢 |
| 150 g Hähnchenbrust | 161 | 166 | 155 (Gut & Günstig) | 🟢 |
| 80 g Reis (roh) | 287 | 285 | 275 (Ben's Original) | 🟢 |
| 1 EL Olivenöl | 121 | 122 | 124 (Bertolli) | 🟢 |
| 1 Apfel | 82 | 88 | 78 (USDA) | 🟢 |

Die App rechnet jeden dieser Werte exakt aus ihren Daten. Wo sie abweicht, liegt es an den Ausgangsdaten (Startdaten,
Stückgewicht), nicht an der Rechnung.

### Beispieltag (Ziel 2.000 kcal)

11 Einträge über alle Mahlzeiten, dazu eine Rezeptportion. Von Hand: 2.061,34 kcal, die App zeigt **2.060 kcal** und
„60 drüber“. Jeder einzelne Eintrag stimmt; die 1 kcal Unterschied entsteht, weil die App gerundete Zeilen addiert.
Ballaststoffe (25,8 g) und Salz (1,7 g) des Tages zeigt die App nicht, weil das Tagebuch sie nicht speichert.

### Suche: 50 Begriffe

| Gruppe | Richtiger Treffer unter den ersten drei | Ziel V4 |
|---|---|---|
| 30 Grundlebensmittel | 29 (97 %) – nur „Müsli“ fehlt | – |
| 20 Marken (Kölln, Milka, Nutella, Weihenstephan …) | 0 (0 %), nicht einmal ein Ersatz | – |
| **Gesamt** | **29 von 50 (58 %)** | **≥ 90 %** |

### Tipps pro Eintrag (Ziel: höchstens 3)

| Weg | V3: Tipps | V3: Eingaben | V4: Tipps | Ampel V4 |
|---|---|---|---|---|
| Geplante Mahlzeit („Gegessen?“) | 2 | – | 2 | 🟢 |
| Zuletzt gegessen | 3 | – | 3 | 🟢 |
| Rezeptportion | 3 | – | 3 | 🟢 |
| Barcode | 4 | 1 | 2 | 🟢 |
| Grundlebensmittel aus dem BLS | 4 | 1–2 | 3 und Suchtext | 🟢 |
| Bekanntes Lebensmittel per Suche | 5 | 2 | 3 und Suchtext | 🟢 |
| Eigener Eintrag | 5–10 | 2–7 | 3 und die Werte | 🟡 |
| Foto der Nährwerttabelle | 7 | 2 | 4–5 | 🟡 |
| Gleiche Mahlzeit wie gestern | ≥ 9 | – | 2 | 🟢 |

Gezählt aus dem Code; die Tipps in der Kamera-App und im Barcode-Scanner sind geschätzt.

### Datenlücken in den mitgelieferten Daten

| | Startdaten (379) | BLS-Auszug (7.140) | Ziel V4 |
|---|---|---|---|
| Alle Makros vorhanden | 100 % | 99,3 % | 100 % |
| Wichtige Mikronährstoffe | 0 % (keine Felder) | 0 % (Auszug lässt sie weg) | ≥ 80 % |

Der BLS 4.0 selbst hat bis zu 138 Nährstoffe je Lebensmittel; Foody übernimmt davon 7. Das Werkzeug, das den Auszug
erzeugt, lässt sich dafür erweitern.

### Sicherheitswarnungen (Dependabot)

Stand 15.12.2026, 12 offene Warnungen. „Nur beim Bauen“ heißt: Das Paket läuft auf deinem Rechner oder in der CI,
während die App gebaut oder geprüft wird. Ausnutzen ließe sich das nur mit präparierten Dateien; die Werkzeuge
verarbeiten aber nur deinen eigenen Code und Bibliotheken von Google und Maven Central.

| Paket (Version) | Warnungen | Steckt in | Erreichbar? | Behoben ab |
|---|---|---|---|---|
| Bouncy Castle `bcprov` (1.80.2) | 1 kritisch (CVE-2026-8763), 1 hoch (CVE-2026-13506) | Android-Gradle-Plugin 9.5.3 und Lint | nur beim Bauen | 1.85; Gradle-Plugin 9.6 bringt 1.86 |
| Bouncy Castle `bcpkix` (1.80.2) | 1 mittel (CVE-2026-5588) | Android-Gradle-Plugin und Lint | nur beim Bauen | 1.84; Gradle-Plugin 9.6 bringt 1.86 |
| Guava (33.4.0) | 1 hoch (CVE-2026-102554) | Android-Gradle-Plugin und Lint | nur beim Bauen | 33.7.2; Gradle-Plugin 9.6 bringt 33.7.2 |
| jose4j (0.9.5) | 1 hoch (CVE-2024-29371) | bundletool im Android-Gradle-Plugin | nur beim Bauen | 0.9.6 |
| JDOM (2.0.6) | 1 hoch (CVE-2021-33813) | Jetifier im Android-Gradle-Plugin | nie: Jetifier ist ausgeschaltet | 2.0.6.1 |
| Commons Lang (3.16.0) | 1 mittel (CVE-2025-48924) | Android-Gradle-Plugin und Lint | nur beim Bauen | 3.18.0 |
| HttpClient (4.5.6) | 1 mittel (CVE-2020-13956) | Lint (im Gradle-Plugin selbst schon 4.5.14) | nur beim Bauen | 4.5.13 |
| Wire (6.4.0) | 1 hoch (CVE-2026-63126) | Generator des Baseline-Profils (`androidx.benchmark` 1.5.0) | nur in dessen Test-App auf dem Emulator, nicht in Foody | 6.4.5 |
| Logback (1.3.16) | 3 niedrig (CVE-2026-1225, CVE-2026-9828, CVE-2026-10532) | ktlint 1.8.0 (Kotlin-Stil) | nur beim Prüfen | 1.5.34 |

**22.12.2026 behoben (#477):** Für alle neun Pakete gilt eine Mindestversion (Bundle `werkzeugMindest`, Wire und Logback
einzeln, `gradle/libs.versions.toml`). Geprüft über alle Konfigurationen aller Module: Keine alte Version mehr dabei.

Der Server nutzt Logback 1.6.8 und Bouncy Castle 1.87, ist also nicht betroffen. In der App auf dem Handy steckt keines
der Pakete. Für die Python-Werkzeuge, die GitHub Actions und das Docker-Image gibt es keine Warnung.

## Konzept und Wirklichkeit

Einige Annahmen im Konzept stimmen nicht mehr:

| Konzept sagt | Tatsächlich |
|---|---|
| Designsystem „Ofenwarm“ | Ofenwarm war die erste V3-Palette; heute gilt Milchglas mit Farbwelten (Standard Mango), so wie in der APK |
| Große Schrift (200 %) prüfen | Gestrichen (deine Entscheidung); der Code dazu kommt im Aufräumen weg |
| „ö“-Pfad bricht den Build, Build-Ordner werden mitsynchronisiert, alte Worktrees in OpenCloud | Erledigt: Das Projekt liegt seit 08.11. in `C:\Dev\Foody`, außerhalb von OpenCloud. Nur die Konzepte liegen noch im „ö“-Ordner |
| README behauptet „kein Internetzugriff“ | Sie sagt „Internet nur für Sync und Open Food Facts“; der Abschnitt ist trotzdem kaputt (hängendes Komma, Berechtigungen unvollständig) |
| `CLAUDE.md` fehlt | Gibt es (72 Zeilen), muss aber auf V4 umgestellt werden |
| Doppelte Layout-Konstanten | Nur teilweise: derselbe Abstand unter 5 Namen, 312 feste Maße statt Bausteinen |
| Teller-Foto über einen Cloud-Dienst | Die KI läuft nur auf dem Handy (ADR 0019). **Entschieden 15.12.: bleibt so**, kein Cloud-Dienst |
| Web-Frontend- und V2-Pläne liegen noch herum | Schon gelöscht; dafür liegen viele erledigte V3-Pläne herum |

## Nicht geprüft

- Release-Build (Signaturschlüssel fehlt), Docker-Image des Servers (Docker nicht installiert), Tests, die nur in der CI
  laufen.
- Genauigkeit der Teller-Fotoerkennung (braucht Modell und Fotos auf dem Gerät).
- Am echten Gerät: Kamera-Tipps, Barcode-Scanner, Bildschirmleser beim Vorlesen der Tagebuchzeile.
- Deine Handydaten (eigene Zutaten, gescannte Produkte): bewusst ausgeschlossen. Markensuchen nach einem früheren Scan
  können auf dem Handy treffen.
- Android 17 (kein Emulator mit API 37), ruhende Stile, große Schrift.

## Entscheidungen

Alle getroffen am 15.12.2026:

1. **Teller-Foto: bleibt auf dem Handy**, kein Cloud-Dienst. Verbesserungen an der Erkennung auf dem Gerät sind
   willkommen (V28).
2. **Sync-Server: bleibt.** Die geprüften Alternativen stehen unten. Neue Felder (V1, V2) kommen auch ins Sync-Protokoll, mit Server-Rebuild.
3. **Ruhende Stile:** kommen hinter eine klare Modulgrenze (A13, jetzt Muss). Gelöscht werden sie nicht.
4. **Tagessumme: bleibt wie heute** (gerundete Zeilen addieren). Der Unterschied liegt bei wenigen kcal am Tag und ist
   dir egal. Beim Rechenaufwand sind beide Wege gleich, aber so bleibt der Code unverändert. V17 entfällt.
5. **Zucker-Richtwert: weiter allen Zucker zählen.** Fruchtzucker auszunehmen ist geprüft und gestrichen (V20, 23.12.):
   Der BLS weist ihn zwar aus, aber der Abzug entlastet vor allem Honig, Saft und Cola; Packungen und Open Food Facts nennen
   nur „davon Zucker“.

### Sync zwischen Handy und Tablet: Wege

| Weg | So geht es | Für dich |
|---|---|---|
| **Eigener Server (heute)** | Beide Geräte gleichen über deinen Homeserver ab, auch von unterwegs | Läuft seit Oktober, 141 Server-Tests, nichts neu zu bauen. Dafür ein Dienst, den du pflegst (Updates, Rebuild bei Protokolländerungen) |
| Datei im Cloud-Ordner (OpenCloud/WebDAV) | Jedes Gerät schreibt seine Änderungen als Datei in einen gemeinsamen Ordner und liest die des anderen | Kein eigener Dienst, aber den Abgleich (wer hat was zuletzt geändert, Fotos, Konflikte) müsste man neu bauen; Verzögerung durch den Ordner-Sync |
| Direkt von Gerät zu Gerät im WLAN | Handy und Tablet finden sich im Heimnetz und gleichen direkt ab | Kein Server, aber beide müssen gleichzeitig an und im selben Netz sein; neu zu bauen |
| Google-Konto (Drive/Backup) | Abgleich über einen versteckten Ordner in Google Drive | Wenig Wartung, aber Daten bei Google, Anmeldung nötig, kein schneller Abgleich; passt nicht zu „Daten bleiben bei dir“ |
| Health Connect | – | Taugt nicht: gleicht nicht zwischen Geräten ab und kennt keine Rezepte, Pläne oder Einkaufslisten |

**Empfehlung:** Den eigenen Server behalten. Er ist fertig, geprüft und grün; jeder andere Weg heißt den Abgleich neu
bauen und bringt Nachteile (Verzögerung, beide Geräte an, Google). Für V4 heißt das nur: neue Felder (V1, V2) auch im
Sync-Protokoll nachziehen, mit Server-Rebuild.

## Aufgabenliste

### Schritt 2 · Aufräumen

**Muss** (Gelöscht wird erst nach deiner Freigabe. Vorher kommt der Sicherungsstand.)

| Nr | Aufgabe | aus |
|---|---|---|
| A1 | Sicherungsstand: Git-Tag `v3-final` und Sicherung (ZIP) deiner echten Foody-Daten | Konzept |
| A2 | Große Schrift komplett entfernen: Code-Weichen (`GrosseSchrift.kt`, `fontScale`-Zweige, auch in den ruhenden Stilen), 18 Testdateien, `MitSchrift`, 130-%-Bilder, Regel in `CLAUDE.md`, Stellen in Doku und Plänen | Technik, Design |
| A3 | Falsche Fakten korrigieren: README (Version, Datenbank v11, Bedienung, Stile, Werkzeuge, Datenschutz und Berechtigungen neu aus dem Manifest), `security.md`, drei Stellen in `architecture.md` | Technik W1–8, 11 |
| A4 | Verlaufsdoku löschen (nicht archivieren, Git-Verlauf reicht): `REVIEW-2026-11-15.md`, `roadmap.md`, `ToDoS/aufraeumplan.md` (Offenes vorher in `aufraeumliste.md`), erledigte Pläne und Specs, `ToDoS/archiv/`, `docs/superpowers/archiv/v3/`, `milchglas/abgleich.md` | Technik 15–19, Design W5 |
| A5 | `architecture.md` auf den Ist-Stand je Modul kürzen (Ziel unter 300 Zeilen) | Struktur-Check W2 |
| A6 | `CLAUDE.md` für V4: wo neue Arbeit hingehört, schlanke Doku-Pflichten (keine Spec-, Plan- und Architektur-Abschnitt-Pflicht je Phase), Schrift-Regel weg, Hinweis `ANDROID_SERIAL` beim Emulator-Test (sonst läuft er auch auf dem Handy) | Technik 12–14 |
| A7 | ADRs bereinigen: abgelöste löschen (0005, 0010), Status nachziehen (0001, 0009, 0012), Details korrigieren (0015 Leiste und Bilder, 0021 Pillen statt Menü, 0003 und Regel 2 mit fünf Einheiten-Arten) | Technik, Design, Rechnen |
| A8 | Veraltete Code-Kommentare korrigieren (`GlasWerte.kt`, `FoodyFormen.kt`, `FoodyDatenbank.kt`, `Tagebuch.kt:98`) | Technik 28–30, Design W9–10 |
| A9 | Toten Code entfernen: `Initiale`, Altformat in `FotoGedaechtnis.kt` | Design, Technik |
| A10 | Repo-Hygiene: Worktrees `seiten-wischen` und `status-check-offene-aufgaben-1708dc` entfernen, 20 übernommene Branches löschen, `git fetch --prune`, Dependabot-PR #401 (Temurin 24) schließen | Technik |
| A13 | Ruhende Stile hinter eine klare Modulgrenze legen, damit sie V4 nicht mitziehen (Entscheidung 3) | Technik, Struktur-Check |
| A11 | Abnahme: Repo-Struktur-Check erneut, nichts Rotes; frische Session versteht das Projekt aus `CLAUDE.md` und README | Konzept |

**Stand 16.12.2026:** erledigt A1 (Tag `v3-final`, Sicherung), A10 (Repo-Hygiene), A4 (#436), A2 (#437), A8 und A9
(#438), A13 (#439–#444; Designsystem, Schriften und Widget-Farben bleiben bewusst im normalen Build, ADR 0025), A7
(#446), A3 und A5 (#447), A6 und A11 (#448; Struktur-Check ohne Rot). Alle Muss-Aufgaben von Schritt 2 sind erledigt.

Die Sicherheitswarnungen ergeben keine Muss-Aufgabe: Keine davon erreicht die App auf dem Handy oder den Server.

**Kann**

| Nr | Aufgabe |
|---|---|
| A12 | Test-Hilfen an einer Stelle zusammenführen (`:core:testing`) |
| A14 | Katalog-App überdenken – erledigt (Etappe 5): die 44 Bilder der ruhenden Stile laufen nur noch mit `-Pfoody.stile`, gelöscht ist nichts |
| A15 | Feste Abstände und die Tippfläche 48 dp als Bausteine – erledigt (Etappe 5): `FoodyMasse.tippflaeche` und `FoodyAbstaende` überall in Milchglas; `TimerBogen` (Zeichnung) und `EinkaufHinzufuegen` (nur ruhende Stile) bleiben |
| A16 | Farbtabellen in der Design-Doku durch einen Verweis auf den Code ersetzen – erledigt (Etappe 5) |
| A17 | Test `EinkaufNebenlaeufigTest` ohne feste Wartezeiten; veraltete Gradle-Funktionen klären – erledigt (Etappe 5): die einzige Stelle ist ersetzt, Gradle meldet nichts Veraltetes mehr |
| A18 | Echtdaten-Tests sollen nicht still „bestanden“ melden, wenn sie nichts prüfen – erledigt (Etappe 5): beide gelöscht, sie galten nur dem Umstieg von V1; die Migrationen prüft `MigrationTest` |
| A19 | Fotoerkennungs-Plan abschließen – erledigt (Etappe 5): im Alltag abgenommen, Plan gelöscht; offen bleiben nur Ideen in `ToDoS/aufraeumliste.md` |
| A20 | Erledigt über Mindestversionen (#477). Kommt das Android-Gradle-Plugin 9.6, können die für Bouncy Castle und Guava weg |
| A21 | Erledigt (#477): jose4j 0.9.6, JDOM 2.0.6.1, Commons Lang 3.18.0, HttpClient 4.5.14 |
| A22 | Erledigt (#477): Wire 6.4.5 |
| A23 | Erledigt (#477): Logback 1.6.8 für ktlint |

### Foody V4

Reihenfolge wie im Konzept: rote Punkte zuerst, dann die Wege zu Lebensmitteln, dann die Muss-Ideen.

**Muss**

| Nr | Aufgabe | Stand 22.12.2026 |
|---|---|---|
| V1 | Datenmodell erweitern (eigene ADR): gesättigte Fette, Natrium, Alkohol und die wichtigsten Vitamine und Mineralstoffe; BLS-Auszug mit diesen Werten neu erzeugen; Open-Food-Facts-Daten in eigener Tabelle (Lizenz). Mit Migration und Migrationstest; Server-Rebuild klären | 🟢 (#449–#452) |
| V2 | Tagebuch speichert alle Nährwerte, die Herkunft und „geschätzt“ und zeigt sie an | 🟢 (#453) |
| V3 | Fehlende Makros in Summen als „mind.“ kennzeichnen wie bei kcal | 🟢 (#453) |
| V4 | Neue Suche: beste Treffer zuerst (genau gleich, Wortanfang, oft gegessen), Katalog und BLS gemeinsam sortiert, zusammengesetzte Wörter, Tippfehler-Toleranz, Ersatzvorschlag bei mehreren Wörtern, kcal in jeder Trefferzeile | 🟢 (#454) |
| V5 | Markensuche: Namenssuche bei Open Food Facts (online, abschaltbar, Quelle genannt), gefundene Produkte werden gemerkt | 🟢 (#455) |
| V6 | Eintragen in höchstens 3 Tipps: Suche mit Fokus, Menge vorbelegt, „Zuletzt & oft“ filtert beim Tippen mit, Scannen und Foto direkt auf Heute | 🟢 (#456, #457) |
| V7 | Mahlzeit-Vorlagen und „wie gestern übernehmen“ | 🟢 (Regeln 51, 52; ADR 0027) |
| V8 | Foto der Nährwerttabelle schneller: Name und Menge vorschlagen statt Pflichtfelder | 🟢 (#457) |
| V9 | Plausibilitätsprüfung nach den V4-Regeln auf allen Wegen (15 %, Ballaststoffe, Alkohol, Teil im Ganzen, Salz/Natrium, ähnliche Namen) | 🟢 (#458) |
| V10 | Lücken-Liste: erfolglose Suchen lokal mitzählen | 🟢 (#454) |
| V11 | Ernährung nach Health Connect schreiben, mit Vitaminen und Mineralstoffen | 🟢 (#466, Korrektur #472) |
| V12 | Wochenüberblick im Tagebuch, mit Mikronährstoffen | 🟢 (Regeln 54, 55; ADR 0029) |
| V13 | Gemeinsame Bausteine für die Sport-App in eigene Module (Designsystem, Rechenkern, Health Connect) | 🟢 vorbereitet: Zugang zu Health Connect in `:core:healthconnect`; Designsystem und Rechenkern waren schon frei von Foodys Daten (ADR 0030) |
| V14 | Datenkorrekturen: Ei-Stückgewicht ohne Schale, Startdaten gegen BLS abgleichen (Banane, Haferflocken), 12 unklare BLS-Quellen | 🟢 (#458, #463) |
| V15 | Fehlertexte mit ausreichendem Kontrast; markierte Felder nicht nur über Farbe (auch für den Bildschirmleser) | 🟢 |
| V16 | Abnahme: Prüf-Tests aus `C:\Dev\Foody-Pruefung\` erneut, Suche ≥ 90 %, alle 10 Lebensmittel und der Beispieltag stimmen | 🟢 (bestanden bis auf den Vergleich mit den echten V3-Daten, siehe unten) |

**Abnahme V4 (22.12.2026):**

| Kriterium aus dem Konzept | Ergebnis |
|---|---|
| Alle Funktionen grün oder bewusst gestrichen | Nichts mehr rot. Gelb bleiben die Zeilen oben; außer dem freien Eintrag gehört zu jeder eine Kann-Aufgabe |
| 10 Testlebensmittel und Beispieltag stimmen | Ja (Beispieltag 2.031 kcal) |
| Suche ≥ 90 % unter den ersten drei | 96 % (48 von 50) |
| Barcode, Nährwerttabelle, eigener Eintrag, Werteprüfung | Ja, durch Tests abgedeckt; im Alltag noch nicht erprobt |
| Ernährung landet in Health Connect | Ja, auf dem Emulator 92 Einträge zurückgelesen (Energie, Makros, Zucker, Vitamin C, Calcium). Dabei gefunden und behoben: Einträge vor ihrer festen Uhrzeit gingen verloren |
| Alte V3-Daten vollständig da | Mit Testdaten ja: Update von 3.14.1 und Sicherung im Format 3, alle Felder verglichen. Mit den **echten** V3-Daten nicht verglichen (Entscheidung 22.12.) |
| README und `CLAUDE.md` beschreiben den echten Stand | Ja |

**Kann**

| Nr | Aufgabe |
|---|---|
| V18 | Bei Packungen gelten die aufgedruckten kcal – erledigt (Regel 56, #474) |
| V19 | Einheiten Scheibe, Becher, Packung, kg und l beim Eintragen; „Stück“ sichtbar benennen – erledigt (Regel 57, #474) |
| V20 | Zucker-Richtwert ohne Fruchtzucker – gestrichen 23.12. (Entscheidung 5): Fruchtzucker abzuziehen entlastet vor allem Honig (54 % seines Zuckers), Apfelsaft (65 %) und Cola (30 %), deren Zucker laut WHO voll zählt, und die Banane kaum (25 %). Packungen nennen ihn nicht |
| V21 | Widgets in der Farbwelt – erledigt (#475); Widget „Kalorien“ auch mit Eiweiß – erledigt (Etappe 5) |
| V22 | Eintragen-Suche in derselben Optik wie die übrigen Suchen; Abschnitte für den Bildschirmleser als Überschriften – erledigt (#469, #475) |
| V23 | Kategorien im Zutatenkatalog und Abteilungen im Einkauf zusammenführen – erledigt (Regel 58, #476) |
| V24 | Fehlende Vergleichsbilder (Eintragen dunkel und Tablet, Bestätigen nach BLS und Packung, Widgets Scannen und Foto) – erledigt (Etappe 5) |
| V25 | Eintrag per Sprache – erledigt (Regel 60, ADR 0031): die Suche versteht „200 Gramm Skyr“, gesprochen über die Tastatur |
| V26 | Datenexport als CSV – erledigt (Regel 59): das Tagebuch, Zeitraum wählbar |
| V28 | Teller-Foto auf dem Handy verbessern (schneller, genauer, kleineres Modell prüfen) – kein Cloud-Dienst (Entscheidung 1). **Modelle geprüft 23.12., heutiges bleibt** (ADR 0017); Hinweis zum Foto gebaut (4.2.0). Kurze Gerichteliste gemessen und gestrichen (23.12.) – erledigt |
