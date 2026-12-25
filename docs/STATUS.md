# Status Foody V4

Stand: 26.12.2026. Konzepte und Abhaklisten: `C:\Dev\Ernährung und Fitness Planung` (bewusst außerhalb des Repos).

## Erledigt

- **Etappe 1 – Bestandsaufnahme von Foody V3** (Konzept 1, Schritt 1):
  - Technik-, Design- und Rechen-Check gelaufen, nur lesend.
  - Ergebnis: `docs/PRUEFBERICHT-V3.md`, mit Ampel pro Funktion und der Aufgabenliste für das Aufräumen (A1–A23) und
    für V4 (V1–V28), sortiert nach Muss und Kann.
  - Repo-Struktur-Check: `docs/STRUKTUR-CHECK.md`, ohne roten Punkt.
  - Prüf-Tests und ausführliche Berichte liegen lokal in `C:\Dev\Foody-Pruefung\` (nicht auf GitHub). Die README dort
    beschreibt, wie man die Messung wiederholt.
- **Entscheidungen vom 15.12.:**
  - Große Schrift ist komplett gestrichen; nur die Standardgröße zählt.
  - Maßstab fürs Design ist Milchglas, so wie in der APK.
  - Was nicht mehr stimmt, wird gelöscht, nicht archiviert.
  - Teller-Foto bleibt auf dem Handy, kein Cloud-Dienst; Verbesserungen dort sind willkommen (V28).
  - Ruhende Stile kommen hinter eine Modulgrenze (A13, Muss).
  - Tagessumme bleibt wie heute (gerundete Zeilen addieren).
  - Zucker-Richtwert zählt weiter allen Zucker; Fruchtzucker ausnehmen ist geprüft und gestrichen (V20, 23.12.).
  - Sync-Server bleibt; neue Felder kommen ins Sync-Protokoll (Server-Rebuild).
- **Urteil:** Foody wird umgebaut, nicht neu gebaut. Datenbank und Module tragen.
- Prüfbericht, Status und Struktur-Check sind in `main` (#433, #434).
- **A1:** Git-Tag `v3-final` auf `main` 4566ae9f gesetzt; die Sicherung der echten Daten liegt in OpenCloud
  (`Foody-Modell/foody-sicherung-2026-12-15.zip`, geprüft lesbar), 15.12.2026.
- **Etappe 2, erster Teil** (15.–16.12.2026):
  - A10: Worktrees und übernommene Branches entfernt, #401 geschlossen; Dependabot-PR #400 gemergt.
  - A4: Verlaufsdoku gelöscht (#436). A2: Große Schrift komplett entfernt (#437). A8 und A9: Kommentare und toter Code
    (#438).
  - A13: Ruhende Stile abgeschaltet (ADR 0025, #439–#444). Ihre Szenen und Tests liegen in `src/stile/` bzw.
    `src/testStile/` und werden nur mit `-Pfoody.stile` gebaut. Bewusst im normalen Build geblieben: die Bausteine je
    Stil im Designsystem, die Schriften der Stile und die Widget-Farben (Entscheidung 16.12.).
- **Etappe 2, zweiter Teil** (16.12.2026) – damit ist Schritt 2 abgeschlossen:
  - A7: ADRs gegen den Code geprüft, Status und Details nachgezogen, 0005 und 0010 gelöscht (#446).
  - A3 + A5: README, `security.md` und `architecture.md` (911 → 259 Zeilen) auf den Ist-Stand, jede Aussage am Code
    geprüft (#447).
  - A6 + A11: `CLAUDE.md` für V4 (80 Zeilen); Repo-Struktur-Check ohne Rot (`docs/STRUKTUR-CHECK.md`, #448).

- **Etappe 3 – Lebensmittel finden und erkennen** (16.–18.12.2026) – damit ist Schritt 3 abgeschlossen:
  - V1: Datenmodell mit 28 Nährstoffen (gesättigte Fettsäuren, Natrium, Alkohol, 18 Vitamine und Mineralstoffe) und
    Herkunft, ADR 0026 (#449); BLS-Auszug mit Mikros (#450); Datenbank 12 mit eigener Tabelle für Open Food Facts,
    Sicherung Format 4 (#451); Sync-Protokoll 4 (#452, **Server-Rebuild**).
  - V2 + V3: Tagebuch speichert alle Nährwerte, Herkunft und „geschätzt“; Summen mit „mind.“ (#453).
  - V4 + V10: Suche nach Rang über Katalog und BLS, erfolglose Suchen werden lokal gezählt (#454).
  - V5: Markensuche bei Open Food Facts, abschaltbar, gefundene Produkte gemerkt (#455).
  - V6 + V8: „Zuletzt & oft“ filtert beim Tippen, Menge vorbelegt, Suche mit Fokus (#456); Heute mit Eintragen ·
    Scannen · Foto, Name für Packungen vorgeschlagen (#457).
  - V9 + V14: Werteprüfung mit Rückfrage auf allen Wegen, „Gibt es schon“, Startdaten v11 mit Ei 52 g, Banane und
    Haferflocken nach BLS (#458).
  - Review 3: Scan im Zutat-Editor übernimmt die übrigen Werte der Packung, Code und Marke kommen von der Packung,
    „Zuletzt“ bringt Packungen als Packung zurück, „Nehmen“ hängt den Strichcode an, eine Sicherung im Format 3 trägt
    nach dem Wiederherstellen nach; tote Suchwege gelöscht (#459).
  - Abnahme (18.12., `main` 362d67e7): Rechen-Tests grün, alle 10 Testlebensmittel und der Beispieltag stimmen
    (2.011 kcal), Suche **96 %** unter den ersten drei (Grundlebensmittel 30/30 offline, Marken 18/20 online).
    Barcode, Markenname, Nährwerttabelle und eigener Eintrag sind über Tests abgedeckt, die Werteprüfung greift dort.
    Bericht: `C:\Dev\Foody-Pruefung\ergebnisse\abnahme-schritt3-2026-12-18.md`.

- **Etappe 4 – Ideen und Abnahme** (21.–22.12.2026) – damit ist V4 gebaut:
  - **Startdaten 12 mit Mikros** (ADR 0026 Punkt 8, 21.12., Zuordnung vom Nutzer geprüft): 305 von 386 Startzutaten
    nehmen alle Werte ihres BLS-Eintrags, Lammkeule und Hähnchenkeule kommen mit Mikros aus der Schweizer
    Nährwertdatenbank bzw. USDA, 79 Ausnahmen ohne Mikros (Gewürze, Mischungen, Sammelnamen). Unveränderte Start- und
    BLS-Zutaten werden nachgezogen, alte Tagebucheinträge ergänzt (neuer Merker `mikrosNachgetragen`).
  - **V7 gebaut (21.12.):** „Wie gestern“ (Regel 51) und Mahlzeit-Vorlagen mit Sync (Regel 52, ADR 0027;
    Datenbank 13, Protokoll 5, Sicherung Format 5). Server muss vor den Apps auf Protokoll 5, beide Geräte danach.
  - **V11 gebaut (21.12., ADR 0028):** Ernährung nach Health Connect (Regel 53, Modul `:core:gesundheit`, Datenbank 14
    mit `hc_offen`, Einstellungen › Health Connect). Kein Server-Rebuild. Der Migrationstest 13 → 14 ist
    auf dem Emulator gelaufen; am echten Health Connect geprüft: Ablehnen, Erlauben, Schreiben, Löschen und die
    Datenschutz-Seite.
  - **V12 Teil A gebaut (22.12., ADR 0029):** Profil für die DGE-Referenzwerte (Regel 54; Geschlecht und Altersgruppe
    in Einstellungen › „Für die Referenzwerte (DGE)“), synchronisiert: Datenbank 15, Protokoll 6, Sicherung Format 6.
    **Server muss vor den Apps auf Protokoll 6** (Rebuild), beide Geräte danach. Der Migrationstest 14 → 15
    ist auf dem Emulator gelaufen.
  - **V12 Teil B gebaut (22.12.):** Wochenüberblick im Tagebuch (Regel 55), Knopf unter der Tagesleiste: Tage, Durchschnitt,
    Vitamine und Mineralstoffe gegen die Referenzwerte, mit „mind.“, Abdeckung und „zu wenig Daten“. Kein neues Schema,
    kein weiterer Server-Rebuild. Nicht im Alltag erprobt.
  - **V13 gebaut (22.12., ADR 0030):** gemeinsame Bausteine für die Sport-App: allgemeiner Zugang zu Health Connect in
    `:core:healthconnect`, `:core:gesundheit` baut darauf auf. Kein Server-Rebuild.
  - **Art und Herkunft im Zutatenkatalog gebaut (22.12., Regel 42):** in Liste und Editor; „Als Produkt anlegen“
    speichert immer ein Produkt, von Hand geänderte Werte aus Open Food Facts heißen „Open Food Facts, geändert“. Kein
    Server-Rebuild.
  - **V15 gebaut (22.12.):** eigenes Fehlerrot je Farbwelt (mindestens 4,5:1), Symbol und Ansage der Herkunft an
    vorausgefüllten Feldern (geprüft am `AccessibilityNodeInfo`), Auswahlgruppen als Optionsfelder, Lücken für den
    Bildschirmleser auf Eintragen. Kein Server-Rebuild. Offen: einmal mit TalkBack auf einem Gerät durchgehen.
  - **V16 Abnahme (22.12.):** bestanden, Tabelle in `docs/PRUEFBERICHT-V3.md` (Abschnitt „Foody V4“). Rechnen und Suche wie
    gefordert (Suche 96 %). Update von 3.14.1 und Sicherung im Format 3 mit einem Testbestand (404 Zutaten, 40 Rezepte,
    360 Tagebucheinträge) Feld für Feld verglichen: Nichts fehlt; geändert sind nur die gewollten Nachträge der Startdaten.
    Health Connect zurückgelesen und verglichen (92 Einträge: Energie, Makros, Zucker, Vitamin C, Calcium). Dabei behoben: Einträge vor ihrer festen Uhrzeit (Abendessen
    um 18 Uhr) kamen dort nie an (#472).
  - Version 4.0.0 (4000). Seit 22.12. auf dem Server (Protokoll 6) und auf dem Handy; das Tablet folgt.
- **Version 4.1.0 (4100) – Kann-Aufgaben aus den gelben Punkten** (22.–23.12.2026, kein Server-Rebuild; seit 23.12. auf
  dem Handy):
  - V18, V19: kcal wie aufgedruckt, kg, l, Packung, „Scheibe“ und „Becher“ beim Eintragen (Regeln 56, 57, #474).
  - V21, V22: Suche beim Eintragen wie im Zutatenkatalog, Widgets in der Farbwelt der App (#475); hell und
    dunkel auf dem Emulator geprüft, auch bei beendeter App.
  - V23: Kategorien im Zutatenkatalog wie die Abteilungen der Einkaufsliste (Regel 58, #476).
  - A20–A23: Mindestversionen für Bauwerkzeuge mit bekannten Lücken (#477); GitHub meldet keine offene Warnung mehr.
- **V28 Teller-Foto** (23.12.2026): Qwen3.5-4B, Qwen3.5-9B und Gemma 4 E4B am PC mit denselben 122 Fotos gemessen. Keines
  ist klar besser, das heutige Modell bleibt (ADR 0017, Nachtrag).
- **Version 4.2.0 (4200) – Hinweis zum Teller-Foto** (23.12.2026, kein Server-Rebuild; seit 23.12. auf dem Handy):
  „Was ist drauf?“ neben dem Foto erkennt es mit diesem Hinweis neu, eine gewogene Menge bleibt stehen (Regel 29,
  ADR 0017 Nachtrag, #480). Am PC sinkt der mittlere kcal-Fehler mit beidem von 120 auf 78. Der Adapter „Beforeat“ ist
  gemessen und nicht übernommen.
- **Version 4.3.0 (4300) – Kann-Aufgaben** (23.12.2026, kein Server-Rebuild): alles aus Etappe 5. Voller
  Check grün; Prüf-Tests wie bei der Abnahme (10 Testlebensmittel und Beispieltag gleich, Suche 48/50 = 96 %).
- **Etappe 5 – Kann-Aufgaben** (23.12.2026, Schritt 5):
  - V26: Tagebuch als CSV-Tabelle für Excel (Einstellungen, Regel 59), Zeitraum wählbar.
  - Widget „Kalorien“ zeigt im Ring auch das gegessene Eiweiß (Regel 43); kein Eiweißziel.
  - V25: Eintrag per Sprache (Regel 60, ADR 0031): Die Suche beim Eintragen versteht „200 Gramm Skyr“.
  - V20: gestrichen, Begründung in `docs/PRUEFBERICHT-V3.md`.
  - V28: kurze Gerichteliste fürs Teller-Foto gemessen und gestrichen. Gerichte, die nicht darauf stehen, benennt das
    Modell damit schlechter (12 statt 18 von 39 richtig, ADR 0017).
  - V24, A14: 13 Vergleichsbilder ergänzt (Eintragen dunkel und auf dem Tablet, Bestätigen nach BLS und Packung,
    Widgets Scannen und Foto); die Katalog-Bilder der ruhenden Stile laufen nur noch mit `-Pfoody.stile`.
  - V15 (Rest): Modus, Abteilung im Einkauf, Tag und Mahlzeit im Wochenplan sind für TalkBack Auswahlgruppen.
  - A17: `EinkaufNebenlaeufigTest` wartet auf Room statt auf die Uhr; veralteter Gradle-Aufruf ersetzt.
  - A15: Berührfläche (`FoodyMasse`) und Abstände als Bausteine statt fester Zahlen; das Aussehen ist gleich.
  - A18: Die zwei Echtdaten-Tests zum Umstieg von V1 sind gelöscht; `:core:sync` hat keine Gerätetests mehr.
  - A16, A19: Farbwerte stehen nur noch im Code; Teller-Foto im Alltag abgenommen, der Plan dazu ist gelöscht.
- **Version 4.4.0 (4400) – Gleiche Zahlen wie Sanitas** (26.12.2026, kein Server-Rebuild; seit 26.12. auf dem Handy):
  - Schalter „Tagesziel aus Sanitas“ (Regel 61, ADR 0032): Ziel je Tag statt einer festen Zahl in Heute, Tagebuch,
    Wochenüberblick, Wochenplan, Widgets und beim Zucker-Richtwert. Datenbank, Sicherung und Protokoll unverändert.
  - Was heute vor seiner Uhrzeit eingetragen ist, steht nach etwa einer Minute in Health Connect, vorerst mit der
    aktuellen Zeit (Regel 53, ADR 0028).

## Offen

- **Sanitas 0.2.0:** Erst mit dieser Version gibt Sanitas ein Tagesziel weiter. Dann prüfen: Lesen über den fremden
  Schlüssel, Foody vor Sanitas installiert und umgekehrt. Bis dahin sagt der Schalter, dass das eigene Ziel gilt.
- **Umstieg:** Der Server läuft auf dem Stand von 4.0.0 (Protokoll 6), das Handy auf 4.4.0. Das Tablet
  aktualisiert der Nutzer; bis dahin synchronisiert es nicht. Danach zwei Wochen Alltag, dann V3 abschließen.
- **Mit den echten V3-Daten nicht verglichen** (Entscheidung 22.12.).
- **Nicht im Alltag erprobt:** Toleranzen der Werteprüfung, Markensuche online, die neuen Wege auf Heute. Dazu
  ein Durchgang mit TalkBack auf einem Gerät.
- **A12 (Test-Hilfen)** bleibt so (Entscheidung 22.12.); es ist der einzige orange Punkt im Struktur-Check.
- **Nicht geprüft:** Docker-Image, Genauigkeit der Teller-Fotoerkennung, Dauer der Erkennung mit Hinweis auf dem Handy,
  Verhalten am echten Gerät, Android 17.

## Nächste Session startet mit

1. Rückmeldung aus dem Alltag mit V4; danach die Sport-App, Etappe 1 (Arbeitsname „Sport“, soll veröffentlicht
   werden). Der Prompt dafür liegt im Konzeptordner (`prompt-sport-app-etappe-1.md`).
