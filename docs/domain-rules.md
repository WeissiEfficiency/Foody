# Fachliche Invarianten

1. Skalierte Menge = Rezeptmenge × geplante Portionen / Standardportionen.
2. Einheiten gehören zu genau einer von fünf Dimensionen: Masse, Volumen, Anzahl, Packung, Dose (`Dimension` in
   `Units.kt`, ADR 0003). Innerhalb einer Dimension wird frei umgerechnet.
3. Masse ↔ Volumen nur mit hinterlegter Dichte; Stück, Packung oder Dose ↔ Masse nur mit Stück-, Packungs- bzw.
   Dosengewicht der Zutat. Sonst bleiben Positionen getrennt. Beim Eintragen in Stück schätzt Foody ein fehlendes
   Stückgewicht (Regel 34).
4. Rechnen erfolgt mit `BigDecimal` in Basiseinheiten (g, ml, Stück, Pck., Dose), nie mit `Float`.
5. Eine fehlende Nährwertangabe ist unbekannt, nicht null. Die UI zeigt Vollständigkeit und markiert Untergrenzen.
6. Energie wird in kJ gespeichert; kcal ist eine abgeleitete Anzeige (÷ 4,184). Packungen: Regel 56.
7. Zusammengeführt wird nur bei gleicher kanonischer Zutat und kompatibler Dimension – nie über Freitextähnlichkeit.
   Die Einheit, in der eine Zutat eingekauft wird, hängt nur von den vorkommenden Dimensionen ab, nicht von der
   Reihenfolge im Plan: zuerst Stück, dann Packung, Dose, Gewicht, Volumen – jeweils, wenn sicher umrechenbar.
8. *(entfallen)* Einen Vorrat gibt es seit der V3 nicht mehr (ADR 0011); die Einkaufsliste enthält den ganzen
   Bedarf. Die Nummern der übrigen Regeln bleiben.
9. Optionale Zutaten werden standardmäßig nicht eingekauft.
10. Eine erzeugte Einkaufsliste ist ein Snapshot und ändert sich nur nach expliziter Neuberechnung;
    diese zeigt hinzugefügt/geändert/entfällt. Abgehakte Einträge werden dabei nie gelöscht; sie kommen nur zurück
    auf die Liste, wenn jetzt mehr gebraucht wird als zuvor.
11. Jeder generierte Listeneintrag speichert seine Herkunft (Planposition, Rezeptzeile, Beitrag).
12. Kalendertage sind `LocalDate`; Sommer-/Winterzeit hat keinen Einfluss auf die Tageszuordnung.
13. Import: Eine Zutat ohne Zahl (z. B. „Salz und Pfeffer“) erhält die Menge 0 = „nach Bedarf“. Sie erscheint nicht
    auf der Einkaufsliste und beeinflusst die Nährwert-Vollständigkeit nicht. Ausnahme: Küchenmaße wie „Prise“ (Regel 30).
14. Import: Der Zutatenname besteht aus den führenden Substantiven; Adjektive und Zusätze („rote“, „geschälte“,
    „à ca. 400 g“) werden Hinweis. So laufen z. B. rote, grüne und gelbe Paprika zu einer Einkaufsposition zusammen.
15. Zutatennamen werden nur über eine feste Synonymliste und einfache Pluralformen vereinheitlicht
    (`IngredientCatalog`), nie über Ähnlichkeit: „saure Sahne“ bleibt eine eigene Zutat (vgl. Regel 7).
16. Zutaten aus der Liste „nie einkaufen“ (Wasser, Leitungswasser) erscheinen nicht auf der Einkaufsliste.
17. Ein Rezept direkt auf die Einkaufsliste zu setzen folgt den Regeln 9, 13 und 16.
    Die Einträge gelten als manuell, damit eine Neuberechnung (Regel 10) sie nicht als „entfällt“ entfernt.
18. Import: Eine Quelle (URL), die schon als Rezept existiert – auch archiviert –, wird nicht erneut angelegt.
    Eine Kopie eines Rezepts übernimmt die Quelle nicht.
19. Kochmodus: Bei Zeitspannen („10 - 15 Minuten“, „10 bis 15 Minuten“) startet der Timer mit der unteren Grenze. Eine Menge im Schritt
    gehört zu einer Zutat nur, wenn sie direkt davor steht (höchstens zwei kleingeschriebene Wörter dazwischen).
20. Import: Mengenspannen („2 - 3 EL“) rechnen mit der unteren Grenze; die obere bleibt als Hinweis („bis 3“).
    Brüche und gemischte Zahlen („1/2“, „1 1/2“, „1½“) werden als Zahl gelesen, nie nur der Zähler.
21. Stück, Packungen und Dosen werden auf der Einkaufsliste auf ganze Einheiten aufgerundet;
    Gramm und Milliliter bleiben exakt. Rechenrauschen unter 0,005 löst kein zusätzliches Stück aus.
22. Einordnung: Ein Rezept passt zu Mahlzeiten (Frühstück, Mittagessen, Abendessen, Snack) und Gängen (Vorspeise,
    Hauptspeise, Nachspeise, Brotzeit). Gespeichert wird nur die eigene Festlegung je Dimension (`null` = vermuten,
    leer = bewusst keine); sonst wird aus Tags und Name vermutet und nie gespeichert. Stichwörter ab 5 Zeichen treffen
    auch als Teilwort, kürzere nur als ganzes Wort; ein längeres Stichwort im selben Wort verdrängt enthaltene kürzere
    („Pfannkuchen“ ist kein Kuchen). Ohne Mahlzeit passt ein Rezept zu jeder Mahlzeit.
23. Woche: „+ Mahlzeit“ bietet alle nicht archivierten Rezepte an. „Leere Tage füllen“ füllt die Tage ab heute, an
    denen die gewählte Mahlzeit noch fehlt, nur mit passenden Rezepten (Regel 28). Plan-Einträge speichern die Mahlzeit
    als festen Schlüssel.
24. Tagebuch: Ein Eintrag gilt pro Person (eine Portion = was eine Person isst). Nährwerte werden beim Eintragen
    festgehalten und ändern sich nicht, wenn Rezept oder Zutat später geändert oder gelöscht werden (ADR 0007).
    Ein Plan-Eintrag lässt sich höchstens einmal als „gegessen“ übernehmen; „Gegessen?“ fragt vorher nach, „Nein“
    blendet den Vorschlag auf „Heute“ für diesen Tag aus, ohne etwas einzutragen (`HeuteScreenTest`). Fehlen
    Energiewerte, zeigen Zeile, Mahlzeit und Tag „≥“ – in allen Stilen und Widgets, auch für TalkBack; der Rest bis zum
    Ziel steht dann als Obergrenze („≤ 1.140 frei“).
25. Planer „Ø kcal pro Tag“: zählt nur Tage mit Abendessen und mindestens einer weiteren Mahlzeit; „≥“, wenn einem
    gezählten Tag Nährwerte fehlen.
26. Packung scannen: Gescannte Werte (Strichcode/Open Food Facts oder Foto) sind nur ein Vorschlag – vorausgefüllt und
    markiert (Rahmen und Symbol, dessen Beschreibung TalkBack die Herkunft nennt, bis sich der Wert ändert),
    übernommen erst beim Speichern. „bitte prüfen“ steht darüber, solange ein Feld markiert ist.
    Unplausibles wird verworfen (Energie über 4000 kJ, Gramm über 100, Zucker über Kohlenhydraten). Ein
    Strichcode, den eine Zutat schon hat, führt zu dieser Zutat (ohne Online-Abfrage).
    Eine Zutat entsteht oder wird überschrieben nur mit „Als Produkt anlegen“ bzw. „Produkt aktualisieren“ (Regel 37);
    sonst wird die Packung ein freier Eintrag. Angelegte Produkte findet die Suche beim Eintragen wie andere Zutaten
    (`EintragenPackungTest.angelegtesProduktBeimNaechstenMalInDerSuche`).
27. Import: Nennt die Datei ihre Portionen („Portionen: 4 · …“ in der Kopfzeile), gilt diese Zahl. Ohne Angabe oder mit
    „Portionen: 1“ zählt zuerst eine Stückzahl im Text („Ergibt 12 - 14 Stück“, „24 Stücke abstechen“, bei Backwaren
    auch „in 12 Stücke schneiden“; 2 bis 48). Sonst wird geschätzt: ohne Angabe, bei Backwaren mit „Portionen: 1“ (ganzer
    Kuchen, ganzes Blech – gegessen wird ein Stück) und bei „Portionen: 1“ über 1.500 kcal (das ganze Gericht;
    `RezeptImportTest`). „Portionen nachtragen“ wendet das auf Rezepte an, die noch unverändert „1 Portion“ aus der
    Datei haben (`PortionenNachtragenTest`). Alle
    Anzeigen (Rezept, Liste, Planer, Tagebuch) zeigen dieselben kcal je Portion.
    Früher geschätzte Rezepte bekommen die Portionen der Datei nachgetragen, aber nur, solange ihre Notiz noch
    „aus den Mengen auf N geschätzt“ für genau die aktuellen Portionen nennt; die Mengen bleiben, wie sie sind.
28. „Leere Tage füllen“ (V3, ohne Vorrat): Zu Mittag- und Abendessen kommen nur Hauptspeisen in Frage, nie Brotzeit,
    Dips oder Nachspeisen; eingeordnete Rezepte vor solchen ohne bekannten Gang, uneingeordnete nur als Lückenfüller.
    Favoriten (×3) und „Oft gekocht“ (bis ×2) werden gewichtet gezogen, nicht vorangestellt. Gleiche Grundlage oder
    Eiweißquelle wie am Vortag, am selben Tag oder am Folgetag fällt weg, solange es Alternativen gibt; Würzzutaten
    („Fischsauce“, „Hühnerbrühe“) zählen dafür nicht. Nichts, was 14 Tage vor dem ersten leeren Tag oder später
    eingeplant ist; lieber eine Lücke als ein unpassendes Gericht.
29. Mahlzeit aus Foto (`FotoErkennung`): Das Foto ergibt nur einen Vorschlag für einen freien Eintrag – Name, Menge,
    kcal, Eiweiß, Kohlenhydrate, Fett –, gespeichert wird erst mit „Eintragen“. Kein Abgleich mit Rezepten oder
    Zutaten. Unplausibles bleibt leer statt falsch: kcal außerhalb 1–3000, Makros außerhalb 0–300 g. Ohne lesbares JSON
    oder ohne Name und kcal gibt es keinen Vorschlag. Die geschätzte Menge ist die Summe der Gramm aus der Zutatenliste
    (ganzzahlig gerundet); sie fehlt, sobald eine Zutat keine Gramm in 1–2.000 g hat oder die Summe außerhalb
    1–3.000 g liegt. Eine neue Menge rechnet kcal und Makros im Verhältnis um (kcal ganzzahlig, Makros auf 0,1 g,
    kaufmännisch); nur Felder, die noch dem angezeigten Wert gleichen. Ohne geschätzte Menge oder bei leerer Menge
    rechnet nichts um. Eine eigene (gewogene) Menge bleibt auch dann stehen, wenn der Vorschlag erst danach kommt; er
    wird auf sie umgerechnet. Sagt der Nutzer, was drauf ist (`FotoAnweisung.fuer`, höchstens 120 Zeichen, ohne Emoji
    und Zeichen des Chat-Formats), erkennt das Modell dasselbe Foto mit diesem Hinweis neu. Was nach einem Foto
    gespeichert wurde (mit der Menge), kommt beim nächsten Foto mit demselben Modellnamen (getrimmt, ohne Groß/klein,
    Leerraum zusammengefasst) statt der Schätzung, ohne eigene Menge unverändert.
30. Import und Rezept-Editor: Küchenmaße ohne Waage werden mit Faustwerten in Gramm bzw. Milliliter gerechnet –
    Prise und Messerspitze ≈ 0,5 g, Schuss ≈ 20 ml, Spritzer ≈ 2 ml, Tasse ≈ 150 ml; „Prise“ ohne Zahl ist eine Prise.
    Die Angabe bleibt als Hinweis stehen, der Editor zeigt weiter „1 Prise Salz“. Beutel und Tüten sind Packungen.
    (Bis 2026-11 war die Prise „nach Bedarf“, Regel 13.) Solche alten Zeilen – Prise nach Bedarf, „2 Stück“ mit
    „Msp.“ im Hinweis, Beutel als Stück – stellt die App beim Start einmalig genauso um.
31. Import: Lässt sich eine Stück-, Packungs- oder Dosenangabe mit den Daten der Zutat nicht in Gramm umrechnen,
    gilt ein Gewicht oder Volumen im Hinweis („1 Pck. Eierspätzle, 400 g“) – je Behälter (Glas, Becher, Tube, Dose,
    Packung …) oder bei „à“/„je“, sonst für die ganze Zeile; bei einer Spanne die untere Grenze, bei mehreren
    verschiedenen Angaben keines. Ist die Zeile schon umrechenbar (Dosengewicht bekannt), bleibt die Einheit – die
    Einkaufsliste zeigt dann weiter „2 Dosen“.
32. BLS nachschlagen (ADR 0018): Ein Treffer aus dem Bundeslebensmittelschlüssel wird nur auf Tipp des Nutzers zur
    Katalog-Zutat (Werte je 100 g, Quelle „BLS 4.0 (MRI): <Name>“); heißt schon eine Zutat so, wird sie gewählt und
    nicht verändert. Die Suche ergänzt regionale Namen über eine feste Liste; Ähnliches (Tippfehler, Regel 44) bietet
    sie nur an, zusammengeführt wird darüber nie (vgl. Regel 15).
33. Dichte aus dem BLS (zu Regel 3): Der BLS kennt keine Dichte. Flüssiges (Gruppen N und P ganz, sonst nach dem
    Lebensmittel vorne im Namen: Saft, Milch, Sahne, Drink, Öl, Essig, Brühe, Suppe, Sirup …; Pulver und Brühwürfel
    nur angerührt) bekommt eine aus den Bestandteilen: Wasser 1 ml/g, Fett 1,087, gelöste Trockenmasse 0,62, Alkohol
    1,18 (nur Gruppe P, aus der Energie, die Eiweiß, Kohlenhydrate, Fett und Ballaststoffe nicht erklären, 29 kJ/g).
    Festes bleibt ohne Dichte. Übernommene BLS-Zutaten ohne Dichte bekommen sie beim Start nachgetragen; eine gesetzte
    Dichte bleibt.
34. Eintragen in Stück (zu Regel 3): Kennt die Zutat kein Stückgewicht, schätzt Foody es nach dem Namen
    (`StueckSchaetzung`, Teil vor dem ersten Komma, längstes Stichwort; Döner 350 g). Das Gewicht je Stück steht änderbar
    unter der Menge; ohne Gewicht ist Eintragen gesperrt, nie 0 kcal. Beim Speichern merkt sich die Zutat den Wert.
    Zur Wahl stehen nur Einheiten, in denen sich die Zutat rechnen lässt (ml, EL, TL nur mit Basis je 100 ml oder Dichte).
35. Uhrzeit eines Tagebucheintrags = Zeit des Eintragens (`createdAt`, Zeitzone des Geräts, auf die Minute). Sie wird
    nur gezeigt, wenn der Eintrag an seinem Tag angelegt wurde; nachgetragene Einträge zeigen keine. Heute zeigt je
    Mahlzeit die früheste Uhrzeit, „Alle Einträge“ je Eintrag. Ein vom anderen Gerät empfangener Eintrag trägt die
    Zeit seiner letzten Änderung dort (`createdAt = updatedAt` beim ersten Empfang, kein eigenes Protokollfeld).
36. Zucker im Tagebuch = **Gesamtzucker** (BLS „Zucker“, Packung, Open Food Facts), also auch aus Obst und Milch;
    freie Zucker lassen sich aus den Daten nicht herausrechnen. Er wird wie die Makros beim Eintragen festgehalten und
    beim Ändern von Portionen oder Menge skaliert. Fehlt er bei einem Teil der Zutaten, zählt der bekannte Teil und der
    Eintrag gilt beim Zucker als unvollständig; freie Einträge haben ihn nur, wenn er eingegeben wurde. Die Summe ist
    unvollständig („mind.“), sobald ein Eintrag keinen oder nur teilweise Zucker hat. Richtwert = 10 % des kcal-Ziels
    des Tages (Regel 61; WHO 2015, DGE/DAG/DDG 2018: freie Zucker unter 10 % der Energie), 4 kcal je g, kaufmännisch auf ganze g; ohne
    Ziel 2.000 kcal, also 50 g. Weil Gesamtzucker daran gemessen wird, ist er bewusst streng und heißt „Richtwert“.
    Angezeigt wird der Tag als „32 / 50 g“ (bei Lücken „mind. 32 / 50 g“); erst über dem Richtwert (nicht genau
    daran) in der Warnfarbe. Mahlzeit und Eintrag zeigen „12 g Zucker“, bei Lücken „≥ 12 g Zucker“ wie ihre kcal; ist
    bei keinem Eintrag Zucker bekannt, steht dort nichts.
37. Produkt anlegen (`Produktwerte`): Was in Bestätigen für eine Menge steht, wird je 100 g bzw. ml gespeichert,
    Wert × 100 ÷ Menge, kaufmännisch auf 0,01 – so ergibt es zurück auf die Menge (bis 999 g) wieder genau, was
    dastand: kcal ganz, Makros und Zucker aufs Zehntel. Energie: erst kcal je 100 (0,01), dann × 4,184 in kJ. Ohne
    Menge über 0 wird nichts umgerechnet. Zum Anlegen nötig sind Name, Menge, kcal, Eiweiß, Kohlenhydrate, Fett und
    Zucker; „1 Stück = … g“ ist optional. Der Name bleibt, wie getippt; heißt schon eine Zutat so (ohne Groß/klein),
    wird sie aktualisiert. Gespeichert wird immer ein Produkt (`ZutatArt.PRODUKT`), auch ohne Strichcode oder wenn ihn
    schon eine andere Zutat trägt; die Marke der Packung bleibt dabei erhalten. Früher Gespeichertes bleibt, wie es ist. Angelegt, trägt „Eintragen“ die Zutat in der Menge ein, sonst entsteht ein freier Eintrag.
    Kennt eine Zutat ihr Stückgewicht (und lässt sich in Stück rechnen), startet sie beim Eintragen mit „1 Stück“,
    ebenso ein BLS-Treffer mit Stückgewicht, wenn es kein letztes Mal gibt (Regel 47).
38. „Zuletzt & oft“ beim Eintragen (V6; `zuletztKandidaten`, `zuletztUndOft`): je Rezept, Zutat bzw. freiem Namen
    (ohne Groß/klein) der jüngste Eintrag nach dem Anlegen (`createdAt`, aus den 300 jüngsten). Ohne Suchtext höchstens
    8: die 4 jüngsten, dann was in den letzten 30 Tagen mindestens zweimal kam (häufigste zuerst), dann weitere
    jüngste. Beim Tippen bleibt der Abschnitt oben und zeigt nur, was zum Suchtext passt (Rang wie Regel 44, ohne
    Tippfehler-Ähnliche), nach Rang, dann wie oft, dann wie jung; was dort steht, fehlt unter „Rezepte“ und
    „Lebensmittel“. Eine gesagte Menge geht vor (Regel 60). Ausgelassen wird, was sich so nicht wieder eintragen lässt:
    Rezept gelöscht oder archiviert, Zutat nicht mehr im Katalog, keine Portionen bzw. Menge und Einheit, frei ohne Namen oder kcal. Antippen öffnet
    Bestätigen mit den Portionen bzw. Menge und Einheit vom letzten Mal, frei mit Name, kcal und Makros aufs Zehntel;
    Tag und Mahlzeit sind die der Seite. Ein freier Eintrag aus einer Packung (Open Food Facts, Nährwerttabelle, von
    Hand mit Strichcode) mit Menge in g oder ml kommt als Packung zurück: alle festgehaltenen Werte je 100 g bzw. ml
    zurückgerechnet, mit Herkunft, Strichcode und Menge (`alsPackung`); eine andere Menge rechnet sie mit. Eine
    KI-Schätzung bleibt geschätzt.
39. Freie Einträge mit Menge: Aus einer Packung behält der Eintrag Menge und Einheit (g bzw. ml nach der Basis), aus
    den freien Feldern die Menge in g, wenn sie über 0 ist; sonst bleibt die Menge leer. Die Werte sind die für diese
    Menge. Beim Ändern rechnet eine neue Menge die Felder im Verhältnis um (kcal ganz, Makros und Zucker aufs Zehntel,
    kaufmännisch, vom zuletzt getippten Stand aus); gespeichert werden Menge und Werte, wie sie dastehen. Ohne neue Menge
    bleibt die alte.
40. Werte prüfen (V9, `Plausibilitaet`): Auf allen Wegen mit neuen Werten – frei, Packung (Strichcode, Open Food
    Facts, Markensuche, Foto der Nährwerttabelle), Foto-Schätzung und im Zutateneditor – prüft Foody: (1) Eiweiß,
    Kohlenhydrate, Fett, Ballaststoffe, Salz und Alkohol wiegen zusammen höchstens die Menge plus 2 % (je 100 g also
    102 g, Rundung bis zu vier Angaben „< 0,5 g“; frei die getippte Menge; ohne Menge und je 100 ml kein Vergleich);
    Zucker und gesättigte Fettsäuren sind Teil davon und zählen nicht. (2) kcal ≈ Eiweiß × 4 + Kohlenhydrate × 4 +
    Fett × 9 + Ballaststoffe × 2 + Alkohol × 7 (die beiden letzten, wenn bekannt), auf ganze kcal gerundet wie das
    Feld; höchstens 15 % des größeren Werts daneben, 1 kcal passt immer (Zero-Getränke); ohne Eiweiß, Kohlenhydrate
    und Fett kein Vergleich. (3) Zucker ≤ Kohlenhydrate, gesättigte Fettsäuren ≤ Fett + 0,05 g. (4) Salz = Natrium ×
    2,5, höchstens 15 % und 0,05 g daneben (halbe Rundungsstufe einer Angabe auf 0,1 g). Geprüft wird nur, wozu Werte
    da sind; bei einer Packung zählen auch Werte, die sie über die Felder hinaus mitbringt (Open Food Facts liefert
    dafür auch Alkohol – % vol × 0,789 g –, gesättigte Fettsäuren und Natrium). Je Auffälligkeit steht eine Zeile unter
    den Werten; „Eintragen“ und „Als Produkt anlegen“ (bzw. „Produkt aktualisieren“) fragen dann erst „Werte trotzdem
    …?“ und speichern nach Bestätigung (die Frage übersteht ein Prozessende, passen die Werte inzwischen, schließt sie);
    nach dem Anlegen fragt „Eintragen“ nicht noch einmal. Der Editor zeigt die Zeilen unter den Nährwerten und fragt
    beim Speichern – beides nur für Auffälligkeiten aus geänderten Werten; gesättigte Fettsäuren, Alkohol und Natrium
    nimmt er aus einer übernommenen Packung, sonst aus der gespeicherten Zutat. Katalog, BLS, Rezepte und Plan prüft
    niemand nach; „Ändern“ im Tagebuch und Zusammenführen im Editor auch nicht. Ist „Als Produkt
    anlegen“ grau, während „Eintragen“ geht, nennt die Zeile darunter die leeren Pflichtfelder (Regel 37); legt der
    Knopf nichts an, steht der Grund darunter.
41. Nährstoffe (`Nutrient`, ADR 0026): 28 Werte je 100 g bzw. 100 ml, jeder in fester Einheit – Energie in kJ;
    Eiweiß, Kohlenhydrate, Fett, Ballaststoffe, Zucker, Salz, gesättigte Fettsäuren und Alkohol in g; Natrium,
    Vitamin E, B1, B2, Niacin, B6, C, Kalium, Calcium, Magnesium, Phosphor, Eisen und Zink in mg; Vitamin A, D, K,
    Folat, B12 und Jod in µg. Der BLS-Auszug übernimmt sie aus dem BLS 4.0 (Vitamin A als Retinol-Aktivitäts-,
    Niacin und Folat als Äquivalent; Vitamin B6 von µg in mg umgerechnet). Jeder Nährstoff hat einen festen Schlüssel
    (`schluessel`), der die Spalten des Auszugs benennt. Mikros rechnen wie Makros (Regel 5: fehlend = unbekannt).
42. Herkunft und Art im Katalog (ADR 0026): Die Herkunft der Nährwerte (`NaehrwertHerkunft`) folgt aus der Quelle
    (`NaehrwertHerkunft.ausQuelle`): „BLS 4.0 (MRI): …“ → BLS; „Näherungswert (Startdaten)“ und die übrigen
    mitgelieferten Quellen der Startdaten („USDA FoodData Central …“, „berechnet aus BLS 4.0 (MRI): …“) → Startdaten;
    „Open Food Facts…“ → Open Food Facts, „Packung (Foto)“ → Nährwerttabelle, jede andere Quelle → eigene Angabe,
    keine Quelle → keine Herkunft. Eine Zutat mit Strichcode ist ein Produkt, sonst bleibt ihre Art
    („Als Produkt anlegen“ setzt sie selbst, Regel 37). Beides leitet das
    Speichern ab (`ZutatDao.upsert`) und einmalig die Migration 11 → 12; Werte von außen zählen nicht. Übernimmt eine
    Zutat Packungswerte einer anderen Herkunft – beim Anlegen, aus Eintragen oder im Zutat-Editor gescannt –, fallen
    ihre übrigen Nährwerte weg (sie gehörten zu einem anderen Lebensmittel), die der Packung (gesättigte Fettsäuren,
    Alkohol, Natrium …) kommen dazu; bei derselben Herkunft bleiben fehlende wie die Makros (`mitPackungsherkunft`).
    Herkunfts-Code (Strichcode bzw. BLS-Code) und Marke kommen von der Packung, sonst bleiben sie nur bei derselben
    Herkunft. Ohne Makros (alle geleert) gibt es auch keine übrigen Werte. Werden im Zutat-Editor nur kcal oder Makros
    geändert, bleiben die übrigen Werte; wechselt dort die Basis ohne Packung, fallen übrige Werte und Code weg.
    Von Hand geänderte Nährwerte oder Basis: Die Quelle wird „Eigene Angabe“. Nur Open Food Facts bleibt Herkunft und
    bekommt im Quellentext einmal den Zusatz „, von Hand geändert“ (`NaehrwertHerkunft.mitVonHand`, keine eigene
    Spalte). Das gilt auch, wenn die Packung erst in derselben Bearbeitung gescannt wurde und danach ein Wert von ihr
    abweicht (auch einer, den sie nicht hat), und für in Bestätigen geänderte Werte bei „Als Produkt anlegen“. Ein neuer
    Scan setzt den Zusatz zurück; Werte, die beim Speichern wieder die alten sind („7,0“ = „7“), zählen nicht als
    geändert. Nach dem Foto einer Nährwerttabelle bleibt in derselben Bearbeitung „Packung (Foto)“, ohne Zusatz.
    Schreibt jemand selbst eine andere Quelle, gilt sie.
    Der Zutatenkatalog nennt beides: je Zeile Art, Marke (nur beim Produkt und nicht, wenn der Name sie schon nennt),
    Herkunft („Open Food Facts, geändert“) und „ohne Nährwerte“ bzw. „ohne kcal“, wenn nur die fehlen. Wird es eng,
    kürzt oder entfällt die Marke, dann kürzt die Herkunft; die Verwendung („in 12 Rezepten“) steht immer ganz da. Der
    Filter „Ohne Nährwerte“ findet auch, wo nur die kcal fehlen. Der Editor nennt Art und Herkunft so, wie „Speichern“
    sie ablegt (`angabenNach`), bei Open Food Facts mit Lizenz (ODbL); ist der Strichcode oder ein Nährwert gerade
    ungültig, bleibt der letzte gültige Stand stehen.
43. Tagebuch mit allen Nährwerten (V2, V3, ADR 0026): Ein Eintrag hält beim Eintragen alle 28 Nährstoffe fest
    (`Naehrwerte.weitere` für alles außer Energie, Makros und Zucker), dazu die Nährstoffe, die nur für einen Teil
    bekannt waren (`luecken`, Spalte `unvollstaendig`). Ändern skaliert alle Werte im Verhältnis (ADR 0007). Herkunft:
    Rezept und Geplantes → Rezept; Zutat → Herkunft und Code der Zutat; Packung → nach ihrer Quelle, Code = Strichcode;
    frei → eigene Angabe, nach einem Teller-Foto KI-Schätzung und „geschätzt“. In Stück mit einem Gewicht, das die
    Zutat noch nicht kannte, ist der Eintrag „geschätzt“ (Regel 34). Ein freier Eintrag behält beim Ändern seine
    übrigen Werte, im Verhältnis einer neuen Menge (`Tagebuch.freiGeaendert`), und bleibt unvollständig, wenn er es war;
    tippt jemand Werte, gelten nur sie, die übrigen sind unbekannt und die Herkunft wird eigene Angabe. Summen von
    Eiweiß, Kohlenhydraten und Fett sind Untergrenzen („mind.“), sobald der Wert bei einem Eintrag fehlt oder nur
    teilweise bekannt ist – nie still 0, auch beim Eiweiß im Widget „Kalorien“.
    Rezepteinträge von vor Datenbank 12 haben nur „Energie unvollständig“ festgehalten: Ohne Herkunft und ohne Lücke bei
    Energie oder Makros gelten dann auch Eiweiß, Kohlenhydrate und Fett als nur teilweise bekannt (beim Lesen in
    `TagebuchEintragEntity.naehrwerte`; die Zeile bleibt, wie sie ist). Seit Datenbank 12 steht eine unvollständige Energie
    immer in den Lücken.
    Die Zeile unter einem Eintrag nennt Herkunft, „geschätzt“ und Menge („BLS · 80 g“). Alte Einträge bekommen die
    übrigen Werte einmal je Gerät aus heutigem Rezept bzw. heutiger Zutat (`NaehrwerteNachtragen`); Energie, Makros,
    Zucker und die leere Herkunft bleiben. Seit Startdaten 12 (neuer Merker) ergänzt der Nachtrag auch Einträge mit
    Herkunft Startdaten, BLS oder Rezept: Ein übriger Wert, der fehlt oder nur teilweise bekannt war, nimmt den heutigen
    samt Lücke, ein ganz bekannter bleibt (`Tagebuch.weitereErgaenzt`). Bei alten Einträgen können so Salz (alter
    Näherungswert) und Natrium (BLS) aus verschiedenen Quellen stammen. Nach dem Wiederherstellen einer Sicherung laufen beide Nachträge (Zucker und
    übrige Werte) noch einmal.
44. Suche beim Eintragen (V4, `Suchrang`): Katalog und BLS stehen in einer Liste „Lebensmittel“, Rezepte darüber.
    Verglichen wird ohne Groß/klein und Umlautpunkte (ä = a, ß = ss); im Namen zählt bis zum ersten Komma (nicht dem
    in „1,5“) oder zur ersten Klammer, Leerzeichen und Bindestriche werden zusammengezogen („Hafer Flocken“ =
    „Haferflocken“). Suchwörter zählen ab zwei Zeichen, Zahlen auch einstellig („Milch 1,5“). Rang:
    gleich → beginnt mit dem Wort („Milch 3,5 %“) → beginnt damit („Milchreis“) → ein späteres Wort beginnt damit →
    steckt in einem Wort („Buttermilch“) → mit Tippfehler (ab vier Zeichen einer, ab acht zwei, je Wort oder im
    zusammengezogenen Kopf, nie über andere Wortgrenzen, nie mit einer Ziffer in der Eingabe). Tippfehler-Treffer
    kommen nur, wenn es weniger als drei andere gibt. Ein Katalogname gilt über sein Synonym als gleich („Semmel“ →
    „Brötchen“); ein genau getippter regionaler Name macht seinen BLS-Eintrag gleich, ein nur angefangener (oder ein
    ganzes Wort wie „Butter“, mit dem einer beginnt) höchstens „beginnt damit“. Bei gleichem Rang: was öfter
    eingetragen wurde, dann Katalog vor BLS, dann der bevorzugte Eintrag eines regionalen Namens, dann kürzer.
    Mehrere Wörter müssen alle passen; finden sie zusammen weder Rezept noch Lebensmittel, zeigt die Liste die Treffer
    des ersten einzelnen Worts von hinten, das ohne Tippfehler etwas findet („Barilla Spaghetti“ → „Spaghetti“), mit
    Hinweis. Jede Zeile nennt Quelle (Zutat, Produkt mit Marke, BLS; bei Katalog-Zutaten mit Werten aus Open Food Facts
    auch die) und kcal je 100 g bzw. 100 ml.
45. Erfolglose Suchen (V10, Lücken-Liste): Eine Suche zählt als erfolglos, wenn danach kein Treffer gewählt und
    frei, über Packung oder Foto eingetragen oder die Seite ohne Eintrag geschlossen wurde. Gezählt wird der getippte
    Text (aus einem Satz mit Menge nur der Name, Regel 60), nie der Name eines gewählten Treffers; nach einer Wahl
    zählt erst neu Getipptes. Gezählt wird
    je Begriff (klein, Leerraum zusammengezogen, ab zwei Zeichen) mit Anzahl und letztem Tag, nur auf dem Gerät
    (weder Sync noch Sicherung). Einstellungen › Daten zeigt die häufigsten zuerst und leert die Liste; „Alle Daten
    löschen“ leert sie mit.
46. Markensuche (V5, ADR 0026): Mit eingeschalteter Online-Produktsuche fragt die Eintragen-Suche ab drei Zeichen
    und nach einer Sekunde Tipp-Pause Open Food Facts nach dem Suchtext (ohne gesagte Menge, Regel 60; Zeichen der
    Abfragesprache als Leerzeichen),
    höchstens zehnmal je Minute; eine Antwort mit Treffern gilt für denselben Text weiter (die letzten 30 Suchen,
    solange die App läuft). Ist Open Food Facts nicht erreichbar oder die Grenze erreicht, sagt ein Hinweis das; bei
    der Grenze fragt die Suche nach 10 s von selbst noch einmal. Treffer brauchen einen Strichcode aus höchstens 14
    Ziffern, Namen und Energie und stehen nach Rang unter „Lebensmittel“ (Name oder „Marke Name“, Quelle „Open Food
    Facts“ mit Marke, wenn der Name sie nicht schon nennt, und kcal); Treffer der letzten Antwort bleiben, solange sie
    zur Suche passen, auch wenn die nächste nicht durchkam. Produkte, deren Strichcode eine eigene Zutat trägt, und
    Doppelte (Strichcode, Name mit Marke) fallen weg. Gemerkt (`off_produkt`, mit Sync; Texte höchstens 200 Zeichen)
    wird ein Produkt, wenn es per Strichcode gefunden oder aus der Suche gewählt wird; geschrieben wird nur bei
    geänderten Werten. Gemerkte stehen auch ohne Netz in der Suche. Gewählt geht es wie ein Strichcode-Treffer zum
    Bestätigen (Herkunft Open Food Facts mit Strichcode).
47. Menge vorbelegt (V6): Eine gewählte Zutat (aus Suche, BLS oder „im Katalog“ nach dem Scan) startet mit Menge und
    Einheit ihres zuletzt angelegten Eintrags, wenn die Einheit noch rechenbar ist (Stück nur mit Gewicht je Stück);
    sonst mit 1 Stück (Stückgewicht bekannt) bzw. 100 g oder 100 ml nach ihrer Basis. Eine Packung startet mit der
    Menge des zuletzt angelegten Eintrags mit demselben Strichcode in derselben Einheit, sonst mit 100; eine schon
    getippte Menge bleibt (auch wenn nach dem Lesen des Strichcodes erst Open Food Facts die Basis liefert). Eine gesagte
    Menge geht vor (Regel 60).
    Eintragen geht damit ohne weitere Eingabe; die Suche hat beim Öffnen den Fokus (einmal, nicht wieder nach Drehen
    oder „Zurück“, nicht beim Sofort-Start mit Kamera oder Scanner).
48. Name einer Packung vorgeschlagen (V8, `namensVorschlag`): Hat eine Packung keinen Namen (Foto der
    Nährwerttabelle; schon beim Lesen eines Strichcodes, solange Open Food Facts sucht) und steht noch keiner im Feld,
    schlägt Bestätigen den zuletzt gesuchten, noch nicht gewählten Text vor (bereinigt), sonst „Packung vom T.M.“ nach
    dem Tag des Eintrags, wenn nötig mit „(2)“, „(3)“ … Nie den Namen einer Zutat: „Als Produkt anlegen“ überschriebe
    sie sonst ohne bewusstes Tippen. Ein Name aus Open Food Facts ersetzt Vorschlag und Getipptes; bei einer Packung
    ohne Namen bleibt ein getippter. Mit der vorbelegten Menge (Regel 47) ist sie ohne weitere Eingabe eintragbar.
49. Keine Dubletten (V9, `Dubletten`): Vor „Als Produkt anlegen“ steht „Gibt es schon: …“ mit „Nehmen“, wenn eine
    Zutat den Strichcode der Packung trägt oder einen sehr ähnlichen Namen hat – dieselben Wörter in anderer
    Reihenfolge, der eine Name beginnt mit allen, mindestens zwei Wörtern des anderen („Skyr Natur“ – „Skyr natur
    0,2 %“; „Reis“ ist nicht „Reis mit Hähnchen“) oder ein Tippfehler (ab fünf Zeichen einer, ab zehn zwei; Zahlen
    müssen stimmen); verglichen wie in der Suche (ohne Groß/klein, ä = a). Der Strichcode geht vor, sonst der nächste
    Name. Ein Name aus dem Datum („Packung vom 16.12.“) zählt nicht. „Nehmen“ wechselt zur Zutat und behält eine
    getippte Menge, wenn sie sich in deren Einheit rechnet; sonst, auch bei der nur vorbelegten Menge einer Packung,
    Regel 47. Beim Eintragen bekommt die Zutat den Strichcode der Packung, wenn sie keinen hat und keine andere ihn
    trägt.
    Nur ein Angebot (Invariante 7): Anlegen geht trotzdem.
50. Startdaten (V14, ADR 0026 Punkt 8, `Startdaten` Version 12): Ein Ei wiegt ohne Schale 52 g (Größe M; auch die
    Schätzung nach dem Namen, Regel 34). Jede Startzutat mit BLS-Eintrag nimmt alle seine Werte je 100 g (Makros und
    Mikros, Herkunft BLS mit Code, Quelle „BLS 4.0 (MRI): <Name im BLS>“); Ausnahmen ohne passenden Eintrag behalten
    ihre Werte, der Code nennt den Grund. Fett, Eiweiß oder Ballaststoffe, die der BLS bei Spuren leer lässt (Saft,
    Wein, Öl, Käse, Fisch, Honig), gelten als 0 (`Startdaten.SPUREN`), damit Summen nicht grundlos „mind.“ zeigen. Bestehende Installationen bekommen neue Werte, wenn die Zutat noch die
    Startquelle trägt (auch eine frühere Schreibweise), und das neue Stückgewicht, wenn noch das frühere drinsteht. Aus
    dem BLS übernommene Zutaten, deren Energie und Makros noch genau die des BLS sind, bekommen dessen übrige Werte und
    Code; nach dem Wiederherstellen einer älteren Sicherung zieht der Lader beides nach (`nachziehen`), ohne Fehlendes
    anzulegen. Die Quelle „Schweizer Nährwertdatenbank …“ zählt wie USDA als Startdaten (Regel 42).
51. „Wie gestern“ (V7, `WieAm`): Eine leere Mahlzeit bietet an, die Einträge derselben Mahlzeit vom jüngsten Tag der
    Woche davor zu übernehmen („Wie gestern“ heute vom Vortag, sonst mit Datum: „Wie am Mo 21.12.“), mit einem Tipp und
    „Rückgängig“; nur bis heute, nicht an künftigen Tagen. Zutaten und Rezepte rechnen dabei wie beim Eintragen mit dem
    heutigen Katalog (ADR 0007), in derselben Menge bzw. denselben Portionen (ohne Angabe eine); freie Einträge und
    solche, deren Zutat oder Rezept es nicht mehr gibt oder deren Zutat die Menge nicht mehr rechnen kann, behalten ihre
    Werte und ihre Herkunft. Übernommen wird nur in eine leere Mahlzeit, ein doppelter Tipp trägt nichts doppelt ein
    (auf einem Gerät; tippen Handy und Tablet beide ohne Netz, steht die Mahlzeit nach dem Sync doppelt). Aus dem Plan
    Übernommenes hängt danach nicht mehr am Plan. „Rückgängig“ lässt stehen, was inzwischen geändert wurde.
52. Mahlzeit-Vorlagen (V7, ADR 0027, `VorlagenRepository`): Eine Vorlage („Mein Frühstück“) gehört zu einer Mahlzeit
    und entsteht aus deren Einträgen an einem Tag, in Eintragsreihenfolge und höchstens 50; ohne Einträge oder ohne
    Namen (bereinigt, höchstens 200 Zeichen) entsteht keine; eine unbekannte Mahlzeit gilt wie in der Anzeige als
    Snack. Zutaten merken Menge und Einheit, Rezepte die Portionen, beide ohne Werte. Freie Einträge merken ihre Werte
    (Energie, Makros, Zucker, Ballaststoffe, Salz, übrige), Lücken, ob Energie und Zucker vollständig sind, Menge,
    Einheit, Herkunft samt Code und „geschätzt“. Ein Zutat- oder Rezept-Eintrag, der sich nicht wieder rechnen ließe
    (Zutat oder Rezept fehlt, Menge oder Einheit fehlen, die Zutat mit Werten kann die Menge nicht rechnen), wird wie
    ein freier mit seinen festgehaltenen Werten gemerkt. Ein Plan-Bezug fällt weg. Ein Tipp trägt alle Positionen in
    einer Transaktion in die gewählte Mahlzeit und den gewählten Tag ein, in ihrer Reihenfolge: Zutaten und Rezepte
    rechnen wie beim Eintragen mit dem heutigen Katalog (ADR 0007, ohne Portionen eine), freie Einträge gleichen dem
    Eintrag, aus dem sie entstanden (wie bei „Wie gestern“). Übersprungen und gezählt wird eine Position, deren Zutat
    oder Rezept es nicht mehr gibt, deren Zutat die Menge nicht mehr rechnen kann (etwa Stück ohne Stückgewicht) oder
    deren Daten unbrauchbar sind; eine Zutat ganz ohne Werte kommt wie beim Eintragen unvollständig. An der
    Mahlzeitkarte wird nur in eine leere Mahlzeit eingetragen, ein doppelter Tipp trägt nichts doppelt ein. Die Meldung
    sagt, was geschah: „„X“ eingetragen“, „· N ausgelassen“, „nichts eingetragen“ mit Grund oder „Die Vorlage gibt es
    nicht mehr“; „Rückgängig“ (wie bei „Wie gestern“) lässt stehen, was inzwischen geändert wurde. Vorlagen werden
    synchronisiert und gesichert (beim Import wie im Sync geprüft; Positionen unbekannter Art fallen weg). Angeboten
    werden sie an der leeren Mahlzeit (neben „Wie gestern“) und beim Eintragen ohne Suchtext (ein Tipp trägt ein und
    schließt; trägt er nichts ein, bleibt die Seite offen und sagt warum); gespeichert über das Menü ⋮ einer Mahlzeit,
    umbenannt und (nach Rückfrage) gelöscht in den Einstellungen; Löschen lässt das Tagebuch, wie es ist.
53. Ernährung nach Health Connect (V11, ADR 0028, `Gesundheitsdaten`): Je Tagebucheintrag ein Datensatz mit den
    bekannten Werten von 26 Nährstoffen (alle außer Alkohol und Salz); was fehlt, bleibt leer, nie 0. Kennt der Eintrag
    kein Natrium, wird es aus dem Salz gerechnet (Salz ÷ 2,5, wie in der Plausibilitätsprüfung). Ein negativer Wert
    oder einer über der Grenze von Health Connect (Energie 100.000 kcal = 418.400 kJ, Makros 100 kg, Vitamine und
    Mineralstoffe 100 g) fällt weg, statt den Tag
    scheitern zu lassen. Ein Eintrag ganz ohne bekannte Werte wird nicht geschrieben und belegt keine Minute. Uhrzeit
    je Mahlzeit fest: Frühstück 8:00, Mittagessen 12:30, Snack 15:30, Abendessen 19:00, eine unbekannte Mahlzeit gilt
    als Snack; jeder Eintrag dauert eine Minute, die Einträge einer Mahlzeit folgen Minute für Minute in der
    Reihenfolge des Tages (angelegt, dann ID), spätestens bis 23:59. Health Connect lehnt Zeiten in der Zukunft ab: Ist
    die Minute eines Eintrags heute noch nicht vorbei, gilt vorerst die aktuelle Zeit. Der letzte frühe Eintrag endet
    jetzt, die davor Minute für Minute früher (Reihenfolge der festen Uhrzeiten), keiner beginnt vor Mitternacht. Sein Tag
    bleibt offen und wird nach der festen Uhrzeit mit ihr neu geschrieben, ohne Doppelte. Einträge für spätere Tage warten
    ganz. Solange die letzte Änderung an einem offenen Tag keine Minute her ist, schreibt kein Lauf etwas: Was man gleich
    wieder löscht, geht nie hinaus, später Gelöschtes verschwindet auch dort. Beim Einschalten werden die Tage mit
    Einträgen ab 30 Tage vor heute geschrieben. Ältere offene Tage verwirft jeder Lauf ohne Schreiben: Was von ihnen in Health
    Connect steht, bleibt, und ein Eintrag, der an einem Tag älter als 30 Tage gelöscht oder geändert wird, wird dort
    nicht nachgezogen; „Foody-Daten aus Health Connect löschen“ räumt alles.
54. Profil und Referenzwerte (V12, ADR 0029, `Referenzwerte`): Das Profil hat ein Geschlecht (Mann, Frau) und eine
    Altersgruppe der DGE für Erwachsene (19–24, 25–50, 51–64, ab 65), beides optional. Nur mit beidem gibt es
    Referenzwerte je Tag, sonst keine (`null`). Die Werte stammen aus den DGE/ÖGE-Referenzwerten, 3. Auflage 2025, für
    Vitamin A, D, E, K, B1, B2, Niacin, B6, Folat, B12, C, Kalium, Calcium, Magnesium, Phosphor, Eisen, Zink und Jod,
    jeweils in der Einheit des Nährstoffs und mit ihrer Art (Empfehlung oder Schätzwert); Ballaststoffe als Richtwert
    „mindestens 30 g“. Eisen bei Frauen bis 64: 16 mg (prämenopausal), ab 65: 14 mg; Zink bei mittlerer Phytatzufuhr;
    Vitamin E (RRR-α-Tocopherol gegen α-Tocopherol-Äquivalente im BLS) ist eine Näherung. Natrium hat keinen
    Referenzwert, Salz einen Orientierungswert von höchstens 6 g (Art „höchstens“: mehr ist nicht besser). Energie,
    Makros, Zucker und Alkohol haben keinen. Das Profil wird synchronisiert und gesichert; eine Sicherung vor Format 6
    lässt es stehen, „Alle Daten löschen“ löscht es.
55. Wochenüberblick (V12, `Wochenueberblick`): Montag bis Sonntag, die laufende Woche zählt bis einschließlich heute;
    spätere Tage gelten als künftig, auch wenn schon etwas eingetragen ist. Je Tag die Summe wie im Tagebuch
    (`Tagebuch.summe`); ein Tag ohne Einträge ist „keine Einträge“ und einer, dessen Einträge keine Energie kennen,
    „unbekannt“, nie 0 kcal. Der Durchschnitt teilt durch die Tage mit Einträgen (Energie aus den Tagessummen, bei „mind.“
    abgerundet); hat heute schon Einträge, steht „heute mitgezählt“ dabei. Daneben steht das Tagesziel derselben Tage
    (Regel 61), bei verschiedenen „im Schnitt“; der Strich im Balken ist das Ziel des jeweiligen Tages. Um Mitternacht rückt „heute“ von selbst weiter.
    - **Bekannt** ist ein Wert nur, wenn er da ist und keine Lücke hat (`Naehrwerte.kennt`: `luecken`, bei der Energie
      dazu `vollstaendig`, beim Zucker `zuckerVollstaendig`). Teilweise bekannte Werte zählen in der Summe mit. „mind.“
      steht, sobald ein Eintrag den Wert nicht oder nur teilweise kennt. Ob er seine Energie kennt, zählt nur für die
      Energie selbst. Kennt kein Eintrag den Wert, ist er „unbekannt“, nie 0; gilt das für alle Vitamine und
      Mineralstoffe, erklärt ein Satz, warum, statt der Liste.
    - **Abdeckung:** kcal der Einträge, die den Wert ganz kennen, durch die kcal aller Einträge. Ein Eintrag ohne
      Energie hat kein Gewicht, eine teilweise bekannte Energie wiegt mit dem Bekannten. Abgerundet, mit Lücken
      höchstens 99 %. Hat die Woche gar keine Energie (nur Wasser), ist ein überall bekannter Wert ganz bekannt, sonst
      ist die Abdeckung offen und gilt als zu wenig. Angezeigt als „ganz bekannt für 82 % der kcal“, bei einem Anteil über 0
      und unter 1 % „für weniger als 1 %“; kennt ihn kein Eintrag ganz, aber einer teilweise, „nur teilweise bekannt“
      (`AbdeckungArt`). Fehlt bei einem Eintrag die Energie ganz oder teilweise, heißt es „der bekannten kcal“.
    - **Vergleich** mit dem Referenzwert (Regel 54) in Prozent, abgerundet (100 % heißt erreicht), nur mit vollständigem
      Profil und ab 50 % Abdeckung (ungerundet gemessen); darunter „zu wenig Daten“. Bei „mind.“ gilt auch der
      Prozentwert als „mind.“. Salz ist ein Höchstwert: über 6 g steht „über dem Richtwert“, auch mit Lücken und unter
      50 % Abdeckung (dann ohne Prozent); darunter heißt es nur ohne Lücken „im Rahmen“, sonst „nicht sicher“.
    - **Zahlen:** ab 20 ganz, ab 1 mit einer, darunter mit zwei Nachkommastellen, bei „mind.“ abgerundet. Mehr als 0 steht
      nie als „0“ da: „unter 0,01 µg“ und „unter 1 %“, als Untergrenze mit der ersten Stelle („mind. 0,004 µg“). Knapp über
      dem Höchstwert so viele Stellen, dass man es sieht („6,04 g“), und „über 100 %“ statt „100 %“.
    - **Reihenfolge** der Vitamine und Mineralstoffe: niedrigster Anteil zuerst, dann „zu wenig Daten“, dann
      „unbekannt“; ohne Profil die der Tabelle. Foody vergleicht die Zufuhr und stellt keine Diagnose.
56. Energie von Packungen (V18, `NutritionResult.packungsKj`): Es gilt die aufgedruckte kcal-Zahl, bei Strichcode,
    Markensuche und Foto der Nährwerttabelle; gespeichert wird sie wie immer in kJ (× 4,184). Hersteller rechnen kJ und
    kcal getrennt aus den Makros, aus den kJ kämen darum bis 2 % andere kcal heraus. Weichen die beiden Angaben um mehr
    als 5 % (und 3 kJ) voneinander ab, ist eine falsch gelesen oder eingetippt; dann gelten die kJ. Schon gespeicherte
    Produkte behalten ihren Wert, bis die Packung neu übernommen wird.
57. Einheiten beim Eintragen (V19): g, kg, ml, l, Stück, EL und TL, soweit rechenbar (Regel 34).
    - Ein Stück heißt nach dem Namen „Scheibe“ (Brot, Toast, Schinken, Speck, Salami, Schnittkäse), „Becher“ (Joghurt,
      Skyr, Quark, Schmand, Sahne) oder „Stück“ (`StueckWort`); das ist nur das Wort, gespeichert wird Stück. Wort und
      geschätztes Gewicht kommen vom selben Stichwort (`StueckSchaetzung`). Es zählt nur der Kopf des Namens (bis zum Komma
      oder „mit“, „in“, „und“ …, ohne Klammern), und ein Gericht geht vor seinem Belag: „Pizza Salami“ ist ein Stück mit
      350 g, „Joghurt Erdbeere“ ein Becher.
    - Wechselt die Einheit, passt sich eine nur vorbelegte Menge an (100 g → 0,1 kg → 1 Stück), eine getippte bleibt.
      Eine angetippte Packungsgröße zählt als vorbelegt.
    - Packungsgrößen stehen als Knöpfe unter der Menge („½ Packung · 225 g“, „Packung · 450 g“, bei „4 x 125 g“ „1 von 4 ·
      125 g“) und setzen die Menge in g oder ml, wenn sie sich damit rechnen lässt. Sie kommen aus der Packungsgröße von
      Open Food Facts (`Packungsgroesse`), bei Zutaten über ihren Strichcode, sonst aus dem Katalog (Packung, Dose).
      Ist die Angabe nicht eindeutig der Inhalt („6 Stück à 60 g“, „1/2 l“, „Abtropfgewicht 240 g“), gibt es keine Knöpfe.
    - Im Tagebuch stehen kg und l auf drei Stellen, damit 0,125 kg nicht als 0,13 kg erscheint.
58. Kategorie einer Zutat: dieselben Abteilungen wie in der Einkaufsliste (`ShoppingCatalog.lebensmittel`, von „Obst &
    Gemüse“ bis „Getränke“). Neue Zutaten bekommen die Abteilung, in der die Einkaufsliste sie führt, sonst eine nach
    Stichwort (`IngredientCatalog.guessCategory`). Ältere Kategorien („Kühlregal“, „Trockenwaren“ …) bleiben gespeichert und
    werden beim Anzeigen übersetzt (`ShoppingCatalog.kategorie`), „Trockenwaren“ je nach Name (Mehl, Zucker, Nüsse zu
    „Zutaten & Gewürze“, der Rest zu „Getreideprodukte“); eine selbst gewählte Abteilung gilt immer.
59. Tagebuch als Tabelle (V26, `TagebuchCsv`): eine CSV-Datei mit einer Zeile je Eintrag, nach Tag und in
    Eintragsreihenfolge: Datum, Mahlzeit, Name, Menge, Einheit, kcal, alle 28 Nährstoffe, „Nur teilweise bekannt“
    (Regel 43), Herkunft, „Geschätzt“. Werte stehen ungerundet da, wie sie gespeichert sind. Fehlendes bleibt leer, nie 0.
    - Gebaut für ein deutsches Excel: UTF-8 mit BOM, Semikolon, Dezimalkomma ohne Tausenderpunkt, Datum als 23.12.2026.
    - Namen dürfen dort nicht als Formel laufen: Vor `=`, `+`, `-` und `@` am Anfang oder nach einem Trennzeichen steht
      ein Apostroph, Umbrüche werden Leerzeichen.
    - Der Zeitraum ist wählbar, ohne Wahl reicht er vom ersten bis zum letzten Eintrag. Die Tabelle ersetzt die Sicherung
      nicht und lässt sich nicht wieder einlesen; das steht auch in den Einstellungen.
60. Eintrag per Satz (V25, ADR 0031, `Mengensatz`): Steht in der Suche beim Eintragen „200 Gramm Skyr“, sucht Foody
    „Skyr“, zeigt „Menge: 200 g“ und nimmt sie für den gewählten Treffer. Gesprochen wird über die Tastatur; gespeichert
    wird erst mit „Eintragen“.
    - Die Menge steht vorn („200 g Skyr“) oder mit Einheit hinten („Skyr 200 g“). Zahlen als Ziffern, Brüche („½“, „1 1/2“)
      oder Wörter („zweihundertfünfzig“, „ein halber“, „drei viertel“, „anderthalb“, „zweieinhalb“).
    - Einheiten: g, kg, ml, l, EL, TL, Stück, Scheibe, Becher, Packung (auch Beutel, Tüte), Dose und Portion; ein Pfund sind
      500 g, 1 cl sind 10 ml, „1.000 g“ sind tausend.
    - Ohne Einheit zählt die Zahl nur vorn und als Stück („zwei Eier“), unter 100 und mit Komma nur, wenn Foody ein
      Stückgewicht kennt („1,5 Brötchen“, nicht „1,5 Milch“).
    - Im Zweifel ist der ganze Text der Name: „Milch 1,5“, „7 Up“, „5 Minuten Terrine“, „ein Glas Milch“, zwei Mengen in
      einem Satz („2 Joghurt 150 g“). Kein Name aus BLS oder Startdaten gilt als Satz.
      Fängt der Name des gewählten Treffers selbst so an („Vier Käse Pizza“), zählt die Zahl nicht als Menge.
    - Die gesagte Menge geht vor der vom letzten Mal (Regel 38, 47). Eine Packung oder Dose wird zu ihrem Inhalt in g oder
      ml (Regel 57), bei „6 x 330 ml“ ist eine Dose eine davon. Rezepte zählen in Portionen („ein Chili“ ist eine).
    - Lässt sich die Menge für den Treffer nicht umrechnen (ml ohne Dichte, Packung unbekannter Größe, „zwei Becher“ von
      einem Produkt aus Open Food Facts), bleibt die vorbelegte, und Bestätigen sagt es. Ein freier Eintrag unter „Zuletzt &
      oft“ rechnet seine Werte mit, wenn er eine Menge in g hat (Regel 39).
61. Tagesziel je Tag (ADR 0032, `Tagesziele`): Ist „Tagesziel aus Sanitas“ eingeschaltet, gilt für einen Tag das jüngste
    Ziel aus Sanitas, dessen `ab` nicht nach ihm liegt; davor, ohne Ziele und bei ausgeschaltetem Schalter das eigene. So
    behält jeder vergangene Tag das Ziel, das damals galt. Das eigene Ziel geht dabei nie verloren.
    - Eine Zeile zählt nur mit `ab` als echtem Kalendertag genau in der Form `yyyy-MM-dd` und ganzen kcal von 500 bis
      10.000; andere fallen einzeln weg. Höchstens 1.000 Zeilen, Reihenfolge egal, je Datum gilt die letzte.
    - Gelesenes ersetzt die gemerkten Ziele. Ist Sanitas nicht installiert oder nicht mit seinem Schlüssel signiert, gilt
      das eigene; lässt es sich gerade nicht lesen, gelten die gemerkten.
    - Über mehrere Tage zählt der Durchschnitt ihrer Ziele, kaufmännisch gerundet; fehlt einem Tag das Ziel, gibt es keinen.

## Tests je Regel

Jede Regel ist durch mindestens einen Test belegt (Domain: `shared/domain/src/test`, App: `android/core/data/src/androidTest` und die Tests der `:feature:*`).

| Regel | Tests |
|---|---|
| 1 | `DomainTest.scalesFourServingRecipe`, `DomainTest.scalesByPlannedServings` |
| 2 | `DomainTest.addsGramsAndKilograms`, `DomainTest.spoonsAreVolumes` |
| 3 | `DomainTest.volumeToMassNeedsDensity`, `DomainTest.pieceToGramWithoutPieceWeightStaysUnconverted`, `DomainTest.sameIngredientDifferentDimensionsWithoutDensityStaySeparate`, `AmountParsingTest.zeroDensityConvertsInNeitherDirection` |
| 4 | Typ-Regel (alle Mengen sind `BigDecimal`); `DomainTest.keepsFractionalContributions` |
| 5 | `DomainTest.missingNutrientsAreIncompleteNotZero`, `DayNutritionTest.missingValuesMakeItALowerBound` |
| 6 | `DayNutritionTest.kcalWirdEinmalGerundet`, `TagebuchTest.summeAusGerundetenZeilen`, `NaehrwertScanTest.nurKcalWirdUmgerechnet` |
| 7 | `DomainTest.milkAndFlourNeverMerged`, `DomainTest.aggregatesSameIngredientAcrossRecipesWithSources`, `DomainTest.unitDoesNotDependOnPlanOrder`, `EinkaufPlanTest.zweiDimensionenZweiArtikel` |
| 8 | entfallen (kein Vorrat) |
| 9 | `DomainTest.optionalIngredientsExcludedByDefault`, `RezeptAufListeRepoTest.alle` |
| 10 | `DomainTest.diffDetectsAddedChangedRemoved`, `EinkaufAbgleichTest.gekauftWenigerKeineZeile`, `EinkaufAbgleichTest.gekauftMehrWiederOffen`, `EinkaufAbgleichTest.entfaelltGekauftKeineZeile` |
| 11 | `DomainTest.aggregatesSameIngredientAcrossRecipesWithSources`, `EinkaufPlanTest.anlegenMitHerkunft` |
| 12 | `DomainTest.dstDoesNotShiftLocalDay` |
| 13 | `MarkdownImportTest.ingredientsWithoutAmount`, `DomainTest.asNeededLinesNeverReachShoppingList` |
| 14 | `MarkdownImportTest.adjectivesGoToNoteAndOptionalIsDetected` |
| 15 | `IngredientCatalogTest.mapsFrequentImportNamesToCanonicalIngredients`, `IngredientCatalogTest.matchingIgnoresCaseSpacesAndPluralsButKeepsUnknownNames` |
| 16 | `IngredientCatalogTest.waterIsNeverBought` |
| 17 | `RezeptAufListeRepoTest.addiertAufManuelle`, `RezeptAufListeRepoTest.planUndGekaufteUnberuehrt`, `RezeptAufListeRepoTest.ohneWasser` |
| 18 | `RezeptImportDienstTest.gleicheQuelleUebersprungen`, `RezeptSchreibenTest.duplizierenOhneQuelleUndFavorit` |
| 19 | `StepTimerParserTest.rangesUseTheLowerBoundSoNothingBurns`, `AmountParsingTest.timerRangeWithBisUsesLowerBound`, `StepMentionTest.findsPartialAmountRightBeforeTheIngredient` |
| 20 | `AmountParsingTest.rangeKeepsUnitAndUsesTheLowerBound`, `AmountParsingTest.fractionIsNotReadAsItsNumerator`, `AmountParsingTest.mixedNumbersAddTheFraction` |
| 21 | `ShoppingRoundingTest.countableNeedsAreRoundedUp`, `ShoppingRoundingTest.roundingNoiseDoesNotBuyAnExtraPiece` |
| 22 | `RezeptEinordnungTest` (u. a. `festgelegtSchlaegtVermutungJeDimension`, `ohneTrefferPasstUeberall`) |
| 23 | `WocheLesenTest.auswahlOhneArchivierte`, `WocheVorschlagTest.leereTageNurAbHeute`, `WocheVorschlagTest.belegterTagFehlt` |
| 24 | `TagebuchTest.rezeptPortionenSkalieren`, `TagebuchRepositoryTest.ausRezeptHaeltWerteFest`, `TagebuchRepositoryTest.ausPlanEinePortionUndNurEinmal`, `TagebuchRepositoryTest.geloeschtesRezeptBehaeltEintrag`, `TagessummeMindestensTest`, `HeuteWidgetTest.unvollstaendigZeigtMindestens` |
| 25 | `PlanDurchschnittTest` |
| 26 | `PackungScanTest.katalogTrefferOhneOnlineAbfrage`, `ZutatEditorScanTest.uebernimmtUndMarkiert`, `TagebuchRepositoryTest.packungFrei`, `ProduktAnlegenTest.gleicherNameAktualisiertStattDoppelt`, `EintragenPackungTest.anlegenUndEintragen` |
| 27 | `MarkdownImportTest.servingsFromHeaderLine`, `RezeptImportTest.portionenAusDerDateiStattSchaetzung`, `RezeptImportTest.eineGanzeBackwareWirdGeschaetzt`, `KcalJePortionTest`, `PortionenNachtragenTest` |
| 28 | `LeereTageFuellenTest`, `AbwechslungTest` |
| 29 | `FotoErkennungTest` (u. a. `unplausibleWerteBleibenLeer`, `ohneNameUndKcalKeinVorschlag`, `grammAusDerSummeDerZutaten`, `grammUnplausibelOderUnvollstaendigBleibtLeer`, `neueGrammRechnenKcalGanzzahligUndMakrosAufEinZehntel`, `neueGrammOhneGeschaetzteGrammAendernNichts`, `schluesselIgnoriertGrossKleinUndLeerraum`), `ModellJsonTest`, `ModellErkennerTest`, `FotoGedaechtnisTest`, `EintragenFotoTest.mengeAusDemFotoRechnetNurUnveraenderteFelderUm`, `EintragenFotoTest.ohneGeschaetzteMengeRechnetNichtsUm`, `EintragenSeiteTest.mengeInGrammRechnetUm`, `EintragenFotoTest.gespeicherteKorrekturKommtBeimNaechstenMal` |
| 30 | `UnitsAndImportFixesTest.pinchBecomesHalfAGram`, `UnitsAndImportFixesTest.kitchenMeasuresBecomeGramsOrMillilitres`, `UnitsAndImportFixesTest.bagsAndSachetsArePackages`, `ZutatZeileTest.schreibenLesbar`, `RezeptSchreibenTest.priseInGrammMitHinweis`, `KuechenmassNachtragTest`, `KuechenmasseNachtragenTest` |
| 31 | `RezeptImportTest.gewichtAusDemHinweisFuerUnbekanntePackungen`, `RezeptImportTest.gewichtAusDemHinweisNurWennNoetig` |
| 32 | `BlsSucheTest`, `BlsNachschlagTest.suchtImEchtenAuszug`, `EintragenViewModelTest.blsTrefferWirdZutatUndStueckZaehlt`, `EintragenViewModelTest.blsTrefferMitVorhandenemNamenNimmtDieZutat` |
| 33 | `BlsDichteTest`, `BlsDichteNachtragenTest`, `EintragenViewModelTest.blsGetraenkRechnetInMilliliter` |
| 34 | `StueckSchaetzungTest`, `EintragenViewModelTest.stueckOhneGewichtWirdGeschaetzt`, `EintragenViewModelTest.stueckgewichtAenderbar`, `EintragenViewModelTest.stueckOhneGewichtNichtSpeicherbar`, `EintragenViewModelTest.nurRechenbareEinheiten` |
| 35 | `EintragsUhrzeitTest`, `UhrzeitTexteTest`, `HeuteScreenTest.uhrzeitAmEintrag`, `TagebuchTagScreenTest.uhrzeitMilchglas`, `TagebuchTagScreenTest.uhrzeitSage`, `TagebuchTagScreenTest.uhrzeitEdo`, `TagebuchTagScreenTest.uhrzeitKreuzer` |
| 36 | `TagebuchTest.zuckerAusRezeptJePortion`, `TagebuchTest.zuckerTeilweiseBekannt`, `TagebuchTest.zuckerSkaliertMit`, `TagebuchTest.freiMitUndOhneZucker`, `TagebuchTest.zuckerSummeMitLuecken`, `TagebuchTest.zuckerRichtwertZehnProzentVomKcalZiel`, `TagebuchRepositoryTest.zuckerWirdFestgehaltenUndSkaliert`, `TagebuchRepositoryTest.zuckerUnbekanntBleibtUnbekannt`, `TagebuchRepositoryTest.freiMitUndOhneZucker`, `SicherungTest.formatDreiWirdGelesen`, `ZuckerNachtragenTest`, `ZuckerTest`, `HeuteZuckerTest`, `EinstellungenScreenTest.tageszielNenntDenZuckerRichtwert`, `TagebuchZuckerTest` |
| 37 | `ProduktwerteTest`, `ProduktAnlegenTest`, `EintragenPackungTest.anlegenBrauchtAllePflichtfelder`, `EintragenPackungTest.anlegenUndEintragen`, `SyncTest.produktOhneStrichcodeRoundTrip`, `AbbildungTest.produktOhneStrichcodeRundreise`, `SicherungTest.produktOhneStrichcodeRundreise`, `EintragenPackungTest.aendernNachAnlegenZeigtAktualisieren`, `EintragenProduktTest`, `EintragenViewModelTest.zutatMitStueckgewichtStartetMitEinemStueck`, `ProduktKnopfStileTest` |
| 38 | `ZuletztTest`, `TagebuchRepositoryTest.juengsteNachAnlegen`, `EintragenZuletztTest`, `EintragenViewModelTest.zuletztFiltertBeimTippen`, `EintragenViewModelTest.oftGegessenesZuerst`, `EintragenZuletztTest.packungBleibtPackung`, `EintragenZuletztTest.schaetzungBleibtGeschaetzt` |
| 39 | `TagebuchRepositoryTest.packungBehaeltMengeUndEinheit`, `TagebuchRepositoryTest.freiMitMengeInGramm`, `TagebuchRepositoryTest.aendernFreiMitMenge`, `FreiWerteTextTest`, `EintragenZuletztTest.freiMitMenge`, `TagebuchTagScreenTest.freiMitMengeAendern` |
| 40 | `PlausibilitaetTest`, `EintragenPruefenTest`, `EintragenSeiteTest.packungZeigtWerteHinweisUndWasFehlt`, `EintragenSeiteTest.auffaelligeWerteFragenVorDemEintragen`, `EintragenSeiteTest.auffaelligeWerteFragenVorDemAnlegen`, `ZutatEditorViewModelTest.auffaelligeWerteFragenNach`, `ZutatEditorViewModelTest.unveraenderteWerteFragenNicht`, `ZutatEditorViewModelTest.hinweiseBeimTippen`, `ZutatEditorViewModelTest.gespeicherteWerteUndNurGeaendertes`, `EintragenSeiteTest.rueckfrageUeberstehtProzessende`, `EintragenPruefenTest.je100mlOhneGewicht`, `OpenFoodFactsTest.alkoholGesaettigteUndNatrium`, `NaehrwertScanTest.natriumInMilligramm` |
| 41 | `NaehrstoffeTest`, `BlsNachschlagTest.liestDieNeuenNaehrstoffeAusDemEchtenAuszug`, `BlsNachschlagTest.dieKopfzeileBestimmtDieSpalten`, `BlsNachschlagTest.ohneKopfzeileGiltDieReihenfolgeDesAuszugs` |
| 42 | `HerkunftTest`, `DaoTest.speichernLeitetHerkunftUndArtAb`, `MigrationTest.elfAufZwoelf`, `PackungswerteTest.mitPackungswertenAusAndererHerkunftVerwirftUebrigeWerte`, `PackungswerteTest.alleMakrosLeerenLeertAuchUebrigeWerte`, `PackungswerteTest.makrosAendernBehaeltUebrigeWerte`, `PackungswerteTest.codeUndMarkeKommenVonDerPackung`, `ZutatenRepositoryTest.scanImEditorErsetztUebrigeWerte`, `ZutatenRepositoryTest.basiswechselImEditorLeertUebrigeWerte`, `ZutatenRepositoryTest.angabenVorDemSpeichernStimmen`, `HerkunftsnamenTest`, `ZutatenTexteTest.nebenzeileImKatalog`, `ZutatenTexteTest.herkunftImEditor`, `ZutatenListeScreenTest.zeileNenntArtUndHerkunft`, `ZutatEditorScreenTest.werteVonHandZeigenWasGespeichertWird`, `ZutatEditorScreenTest.openFoodFactsVonHandGeaendert`, `ZutatEditorViewModelTest.ungueltigeEingabenLassenDieAngabenStehen`, `ZutatenRepositoryTest.erneuterScanBehaeltQuelleMitZusatz`, `EintragenPackungTest.anlegenUnveraendertOhneZusatz`, `ZutatenListeScreenTest.markeOhnePlatzEntfaellt`, `ZutatenListeScreenTest.verwendungStehtImmerGanzDa`, `LebensmittelsucheTest.katalogtrefferNenntOpenFoodFacts` |
| 43 | `TagebuchTest.eintragHaeltAlleNaehrwerteUndLuecken`, `TagebuchTest.skaliertAuchDieUebrigenWerte`, `TagebuchTest.freiOhneGetippteWerteBehaeltDieUebrigenWerte`, `TagebuchTest.freiOhneGetippteWerteBleibtUnvollstaendig`, `TagebuchTest.freiMitGetipptenWertenVerwirftDieUebrigenWerte`, `TagebuchTest.makroSummeMitLuecken`, `TagebuchRepositoryTest.ausZutatHaeltAlleWerteUndDieHerkunft`, `TagebuchRepositoryTest.aendernSkaliertAuchDieUebrigenWerte`, `TagebuchRepositoryTest.stueckMitNeuemGewichtIstGeschaetzt`, `TagebuchRepositoryTest.herkunftJeWeg`, `TagebuchRepositoryTest.freiAendernBehaeltUebrigeWerteBisJemandTippt`, `TagebuchRepositoryTest.rezeptMitTeilweiseBekanntenWertenMerktLuecken`, `TagebuchRepositoryTest.alterRezepteintragOhneLueckenHatMakrosNurTeilweise`, `TagebuchRepositoryTest.neuerRezepteintragMitUnvollstaendigerEnergieMerktSie`, `NaehrwerteNachtragenTest`, `WeitereErgaenztTest`, `SicherungTest.formatDreiTraegtWerteNach`, `HerkunftZeileTest`, `NaehrwertbalkenTest.makrosAlsUntergrenze`, `HeuteWidgetTest.eiweissAlsUntergrenze`, `WidgetBeobachterTest.eiweissDesTages`, `TagebuchTagScreenTest.packungAendernBehaeltUebrigeWerteBisZumTippen` |
| 44 | `SuchrangTest`, `BlsSucheTest.ganzesWortSchlaegtAngefangenenRegionalnamen`, `BlsSucheTest.tippfehlerFindetNochWasDaIst`, `EintragenViewModelTest.sucheOrdnetKatalogUndBlsGemeinsam`, `EintragenViewModelTest.tippfehlerUndErsatzwort`, `LebensmittelsucheTest.oefterEingetragenesZuerst`, `LebensmittelsucheTest.katalogtrefferNenntArtUndMarke` |
| 45 | `SuchrangTest.begriffEinerErfolglosenSuche`, `SuchLueckenTest`, `EintragenViewModelTest.erfolgloseSucheBeimFreienEintrag`, `EintragenViewModelTest.erfolgloseSucheBeimSchliessen`, `EintragenViewModelTest.gewaehlterTrefferZaehltNicht`, `SicherungLoeschenTest.erfolgloseSuchenGeleert`, `EinstellungenScreenTest.erfolgloseSuchenZeigenUndLeeren` |
| 46 | `MarkensucheTest`, `OpenFoodFactsTest.trefferDerNamenssuche`, `OffProduktSucheTest.namenssuche`, `OffProdukteTest`, `PackungScanTest.openFoodFactsTrefferWirdGemerkt`, `EintragenViewModelTest.gemerktesProduktOhneNetz`, `EintragenViewModelTest.markensucheFindetMerktUndTraegtEin`, `EintragenViewModelTest.markensucheHinweisUndNeuerVersuch`, `LebensmittelsucheTest` |
| 47 | `TagebuchRepositoryTest.letzteMengen`, `EintragenViewModelTest.mengeVorbelegt`, `EintragenViewModelTest.zutatMitStueckgewichtStartetMitEinemStueck`, `EintragenPackungTest.imKatalogWechseltZuZutat`, `EintragenPackungTest.uebernimmtPackung`, `EintragenPackungTest.packungMitMengeVomLetztenMal`, `EintragenPackungTest.angelegtesProduktBeimNaechstenMalInDerSuche`, `EintragenPackungTest.scanInMlMitMengeVomLetztenMal`, `EintragenSeiteTest.imKatalogMengeVorbelegt`, `EintragenSeiteTest.sucheHatDenFokus`, `EintragenSchritteTest.tabelleSofort` |
| 48 | `NamensVorschlagTest`, `EintragenSeiteTest.sofortTabelleFuelltPackung`, `EintragenPackungTest.ohneNameUndBasis`, `EintragenPackungTest.nameAusDerSuche`, `EintragenSeiteTest.scanOhneWerteZeigtTabellenKnoepfe` |
| 49 | `DublettenTest`, `EintragenPruefenTest.gibtEsSchon`, `EintragenPruefenTest.dubletteNehmenBehaeltDieMenge`, `EintragenPruefenTest.dubletteNehmenOhneGetippteMenge`, `EintragenPruefenTest.dubletteNehmenHaengtStrichcodeAn`, `EintragenSeiteTest.gibtEsSchonMitNehmen` |
| 50 | `StartdatenTest`, `StartdatenLaderTest.vonVersionElfKommenAlleBlsWerte`, `StartdatenLaderTest.ausDemBlsUebernommeneZutatenBekommenDieMikros`, `StartdatenLaderTest.nachziehenAendertNurVorhandeneUnveraenderte`, `SicherungTest.startzutatenAusAelteremStandWerdenNachgezogen`, `HerkunftTest.schweizerNaehrwertdatenbankIstStartdaten`, `StartdatenLaderTest.vonVersionZehnKommenDieDatenkorrekturen`, `StartdatenLaderTest.stueckgewichtDesEisNurWennUnveraendert`, `StartdatenLaderTest.blsQuellenStehenImBls`, `StueckSchaetzungTest.mehrzahlUndZusammengesetzteNamen` |
| 51 | `WieAmTest`, `TagebuchRepositoryTest.wieGesternUebernimmtDieMahlzeitInIhrerReihenfolge`, `TagebuchRepositoryTest.wieGesternNurInEineLeereMahlzeit`, `TagebuchRepositoryTest.wieGesternOhneZutatOderRezeptBleibenDieFestgehaltenenWerte`, `TagebuchRepositoryTest.wieAmQuellenJeMahlzeitHoechstensEineWocheZurueck`, `TagebuchRepositoryTest.wieGesternRueckgaengig`, `TagebuchRepositoryTest.wieGesternNichtUmrechenbarBehaeltDieWerte`, `TagebuchRepositoryTest.wieGesternBehaeltHerkunftFreierEintraegeUndKenntRezepteOhnePortionen`, `TagebuchRepositoryTest.wieGesternInDieLeereMahlzeitAuchWennAndereGefuelltSind`, `TagebuchRepositoryTest.wieGesternRueckgaengigLaesstGeaenderteStehen`, `TagebuchTagScreenTest.wieGesternMitEinemTippUndRueckgaengig` |
| 52 | `VorlagenRepositoryTest` (u. a. `nurInLeereTraegtNichtsDoppeltEin`, `freiePositionBehaeltAlleAngaben`, `nichtRechenbaresWirdFreiGespeichert`, `kaputteSpalteErgibtLeerePositionen`), `VorlageTextTest`, `TagebuchTagScreenTest.vorlageSpeichernUndEintragen`, `EintragenZuletztTest.vorlageDerMahlzeitMitEinemTipp`, `EintragenZuletztTest.vorlageOhneEintragBleibtOffen`, `EinstellungenScreenTest.vorlagenUmbenennenUndLoeschen`, `MigrationTest.zwoelfAufDreizehn`, `SyncTriggerTest.vorlageAendernUndLoeschenMerktVor`, `AbbildungTest.jederTypRundreise`, `SicherungTest.rundreiseFormatSechs`, `SicherungTest.vorlagenAusDerSicherungWerdenGeprueft`, `PayloadValidatorTest.mahlzeitVorlageGueltigUndUngueltig`, `SyncTest.mahlzeitVorlageRoundTrip` |
| 53 | `GesundheitsdatenTest`, `GesundheitAbbildungTest`, `GesundheitSchreiberTest`, `GesundheitPlanerTest`, `HealthConnectOberflaecheTest`, `GesundheitEinstellungTest`, `HealthConnectZugangTest`, `GesundheitZugangTest`, `OffeneTageTest`, `SyncTriggerTest.tagebuchMerktTageFuerHealthConnectVor`, `SyncTriggerTest.syncEintraegeMerkenTageVor`, `SyncTriggerTest.rueckwirkendNurTageMitEintraegen`, `SicherungLoeschenTest.geloeschteTageBleibenFuerHealthConnectOffen`, `MigrationTest.dreizehnAufVierzehn`, `HealthConnectAbschnittTest` |
| 54 | `ReferenzwerteTest`, `ProfilRepositoryTest`, `ReferenzwerteAbschnittTest`, `MigrationTest.vierzehnAufFuenfzehn`, `SyncTriggerTest.profilAendernUndLoeschenMerktVor`, `AbbildungTest.jederTypRundreise`, `SyncSpeicherTest.allesHochladenMerktAllesVor`, `SicherungTest.rundreiseFormatSechs`, `SicherungTest.profilBleibtBeiAeltererSicherungStehen`, `SicherungTest.aeltereSicherungLegtKeinProfilAn`, `SicherungTest.profilAusDerSicherungWirdGeprueft`, `SicherungLoeschenTest.profilGeloescht`, `SyncKontoTest.profilZwischenZweiGeraeten`, `SyncKontoTest.profilZusammenfuehrenNimmtDasJuengereDesServers`, `PayloadValidatorTest.profilGueltigUndUngueltig`, `SyncTest.profilMitFesterIdNachLetzterAenderung`, `SyncTest.profilMitVeraltetemBaseRevErsetztDenGanzenDatensatz`, `SyncTest.appMitProtokollFuenfMussAktualisieren` |
| 55 | `WochenueberblickTest` (u. a. `leereWocheHatKeineNullen`, `einTag`, `kuenftigeUndFremdeEintraegeZaehlenNicht`, `montagDerWoche`, `genauFuenfzigProzentReichenFuerDenVergleich`, `knappUnterFuenfzigProzentSindZuWenigDaten`, `ausLueckenWirdNieHundertProzent`, `teilweiseBekanntZaehltInDerSummeAberNichtInDerAbdeckung`, `eintragOhneEnergie`, `ohneEnergieAberMitWertIstKeineLuecke`, `abdeckungBeiFehlenderEnergie`, `abdeckungsArten`, `kcalDurchschnittMitLueckenAbgerundet`, `nurWasser`, `ohneProfilNurMengen`, `salzMitLuecken`, `makrosUndZucker`), `TagebuchRepositoryTest.zwischenMontagUndSonntag`, `WochenueberblickTexteTest`, `WochenueberblickViewModelTest`, `WochenueberblickScreenTest`, `TagebuchTagScreenTest.wochenueberblickMitDerWocheDesTags`, `NavigationTest.wochenueberblickUndZurueckInsTagebuch`, `NavigationTest.tagUndWochenueberblickLassenDenStapelNichtWachsen` |
| 56 | `NaehrwertScanTest.einspaltigeTabelle`, `NaehrwertScanTest.verleseneKcalZaehlenNicht`, `NaehrwertScanTest.kcalInDerZeileDarunter`, `OpenFoodFactsTest.kcalWieAufDerPackung` |
| 57 | `PackungsgroesseTest`, `StueckWortTest`, `EintragenViewModelTest.einheitWechselnPasstNurVorbelegtesAn`, `EintragenViewModelTest.packungsgroesseAlsMenge`, `EintragenPackungTest.packungsgroesseZumAntippen`, `EintragenPruefenTest.dubletteNehmenMitAngetippterPackung`, `HerkunftZeileTest.stueckHeisstWieDasLebensmittel`, `HerkunftZeileTest.kiloUndLiterAufDreiStellen`, `EinheitGesprochenTest` |
| 58 | `ShoppingCatalogTest.kategorieWieDieEinkaufsliste`, `ShoppingCatalogTest.geratenIstWaehlbar`, `IngredientCatalogTest` |
| 59 | `TagebuchCsvTest`, `TabelleTest`, `EinstellungenScreenTest.tabelleSpeichern`, `EinstellungenScreenTest.tabelleOhneEintraege` |
| 60 | `MengensatzTest`, `EintragenSatzTest`, `BlsNachschlagTest.namenSindKeineMengensaetze` |
| 61 | `TageszieleTest`, `SanitasLeserTest`, `SanitasZieleTest`, `SanitasAnzeigeTest`, `WochenueberblickTexteTest.verschiedeneZieleInDerWoche`, `WochenueberblickViewModelTest.zieleJeTagAusSanitas`, `TagebuchTagScreenTest.zielDesGezeigtenTages`, `WocheScreenTest.tageszielJeTag`, `WidgetBeobachterTest.zielAusSanitasVorDemZeichnen`, `EinstellungenScreenTest.tageszielAusSanitasSperrtDasFeld`, `ManifestTest.darfDasTageszielAusSanitasLesen` |
