# ADR 0028: Ernährung nach Health Connect

Status: angenommen (2026-12-21, V4, V11; Uhrzeiten und 30 Tage rückwirkend vom Nutzer bestätigt). Baut auf ADR 0007 (festgehaltene
Nährwerte) und 0026 (Nährstoffe und Lücken) auf. Punkte 3 und 4 geändert mit 4.4.0 (2026-12-26): Was heute vor seiner
Uhrzeit eingetragen wird, wartet nicht mehr.

**Kontext:** Foody soll die Ernährung nach Health Connect schreiben. Dort sollen die Sport-App und andere Apps sie
lesen können (Konzept V4, Ziel 4). Das Tagebuch hält jeden Eintrag mit seinen Werten fest (ADR 0007) und kennt
28 Nährstoffe samt Lücken (ADR 0026). Es kennt aber keine Uhrzeit, nur Tag und Mahlzeit. Health Connect ist ab
Android 14 Teil des Systems. Foody braucht Android 16 (minSdk 36), es ist also immer da. Health Connect speichert je
Gerät. Handy und Tablet bekommen dieselben Einträge über den Foody-Sync.

**Entscheidung:**

1. **Ein `NutritionRecord` je Tagebucheintrag.** Er hat diese Felder:
   - `name`: der Name des Eintrags
   - `mealType`: Frühstück, Mittagessen, Abendessen oder Snack; ein unbekannter Text wird zu Snack
   - `metadata`: `Metadata.manualEntry(clientRecordId = Tagebuch-ID, clientRecordVersion = updatedAt, Device(TYPE_PHONE bzw. TYPE_TABLET))`

     Abweichung in der Umsetzung: `Device` kennt in connect-client 1.1.0 keinen Tablet-Typ. Ein Tablet (kleinste Breite
     ab 600 dp) schreibt `TYPE_UNKNOWN`, ein Handy `TYPE_PHONE`; Hersteller und Modell (`Build`) stehen bei beiden dabei.

   Einträge ganz ohne bekannte Werte werden nicht geschrieben.
2. **Werte.** Es wird nur geschrieben, was bekannt ist; Fehlendes bleibt `null`, nie 0. Geschrieben werden:
   - Energie (kJ)
   - Eiweiß, Kohlenhydrate, Zucker, Ballaststoffe, Fett, gesättigte Fettsäuren
   - Natrium
   - Vitamine A, D, E, K, B1, B2, Niacin, B6, Folat, B12 und C
   - Kalium, Calcium, Magnesium, Phosphor, Eisen, Zink und Jod

   Das sind 26 der 28 Nährstoffe; Health Connect kennt die übrigen zwei nicht:
   - **Alkohol** wird nicht geschrieben; seine Energie steckt in der Energie.
   - **Salz** wird nicht geschrieben. Kennt der Eintrag kein Natrium, wird es aus dem Salz gerechnet (Salz ÷ 2,5), wie in
     der Plausibilitätsprüfung.

   Lücken („mind.“) und „geschätzt“ kann Health Connect nicht ausdrücken: Ein Eintrag mit Lücken schreibt seine
   bekannten Werte, „mind.“ geht dabei verloren. Das steht in der Erklärung in den Einstellungen.
3. **Uhrzeit.** Health Connect verlangt Beginn und Ende. Vorschlag: eine feste Uhrzeit je Mahlzeit im Ortszeit-Offset
   des Tages:
   - Frühstück 08:00
   - Mittagessen 12:30
   - Snack 15:30
   - Abendessen 19:00

   Jeder Eintrag dauert eine Minute, die Einträge einer Mahlzeit folgen in ihrer Reihenfolge Minute für Minute.
   Rechenlogik (Uhrzeit, Werte, Natrium aus Salz) liegt in `:domain`, Regel 53 mit Tests.
   Health Connect lehnt Zeiten in der Zukunft ab. Wer heute vor der festen Uhrzeit einträgt (Abendessen um 18 Uhr), dessen
   Eintrag bekommt vorerst die aktuelle Zeit, damit Sanitas ihn gleich mitzählt: Der letzte frühe endet jetzt, die davor
   Minute für Minute früher, keiner beginnt vor Mitternacht. Der Tag bleibt offen, und ein Lauf direkt nach der festen
   Uhrzeit schreibt ihn neu, dann mit ihr. Einträge für morgen warten bis zu ihrer Uhrzeit.
4. **Wann geschrieben wird.**
   - SQLite-Trigger auf `tagebuch_eintrag` merken jeden geänderten Tag in einer neuen Tabelle `hc_offen(datum)`. Das gilt
     für neue, geänderte und gelöschte Einträge, auch solche, die der Sync bringt.
   - Eine WorkManager-Aufgabe (eindeutig, etwa eine Minute nach der letzten Änderung, auch im Hintergrund) ersetzt die
     Foody-Datensätze der offenen Tage: `deleteRecords(NutritionRecord, Tagesbereich)` löscht nur die eigenen
     Datensätze, und zwar erst für **alle** offenen Tage; danach schreibt `insertRecords` die Einträge aller dieser Tage,
     höchstens 1.000 je Aufruf. Danach ist jeder Tag erledigt, dessen Einträge sich dabei nicht geändert haben.
     Erst alle löschen, weil ein auf einen anderen Tag verschobener Eintrag seine `clientRecordId` behält: Sonst wäre
     sein Insert ein Upsert auf den alten Datensatz, den Health Connect bei nicht größerer `clientRecordVersion` still
     verwirft und den das Löschen des alten Tages danach mitnähme.
   - Ist die letzte Änderung an einem offenen Tag noch keine Minute alt, schreibt kein Lauf etwas, auch nicht der nach einer
     Mahlzeit: Ein Eintrag, den man gleich wieder löscht, geht so nie hinaus. Es wartet der ganze Lauf, nicht nur der
     geänderte Tag, weil erst alle offenen Tage gelöscht sein müssen (voriger Punkt).
   - Läuft gerade ein Auftrag, kommt ein neuer hinter ihn (`APPEND_OR_REPLACE`); ein wartender wird ersetzt. Nach dem
     letzten von fünf Versuchen plant die Aufgabe einen späten Lauf in 6 Stunden.
   - Offene Tage älter als 30 Tage (vor heute − 30) verwirft der Lauf, ohne sie zu schreiben. So schreiben
     Wiederherstellen, erster Sync, Nachtragen von Nährwerten oder „Alle Daten löschen“ nicht Hunderte alte Tage. Was
     von älteren Tagen schon in Health Connect steht, bleibt; ein Eintrag, der an einem solchen Tag gelöscht oder
     geändert wird, wird dort nicht nachgezogen. „Foody-Daten aus Health Connect löschen“ räumt alles.
   - So braucht es keine Liste gelöschter Einträge, und ein Abbruch schadet nicht: Der Tag bleibt offen und kommt beim
     nächsten Lauf wieder dran.
   - Die Trigger merken auch bei ausgeschaltetem Schalter vor, `hc_offen` wächst dann; beim Einschalten wird es
     aufgeräumt (Tage vor heute − 30 vergessen).
   - Datenbank 14 mit Migration und Migrationstest. `hc_offen` wird weder synchronisiert noch gesichert. Server und
     Protokoll bleiben unverändert, ein Server-Rebuild ist nicht nötig.
5. **Einschalten und rückwirkend.** Einstellungen › Health Connect, Schalter „Ernährung nach Health Connect schreiben“,
   aus als Standard. Beim Einschalten fragt Foody die Erlaubnis an. Vorschlag: Danach werden die letzten 30 Tage
   geschrieben, dann jede Änderung an Tagen der letzten 30 Tage (ältere: Punkt 4).
6. **Keine Doppelten auf zwei Geräten.** Der Schalter gilt nur für dieses Gerät: Er liegt in den lokalen Einstellungen
   und wird weder synchronisiert noch gesichert. Darunter steht: „Nur auf einem Gerät einschalten, meist dem Handy.
   Einträge vom Tablet kommen über den Sync mit.“ Weil der Sync auch die Einträge des anderen Geräts bringt, schreibt
   das eine Gerät alles. Für Vorschau- und Debug-App gilt dasselbe: Sie sind eigene Apps mit eigener Erlaubnis, der
   Schalter ist aus. Weil jeder Datensatz die Tagebuch-ID als `clientRecordId` trägt, entsteht auch auf einem Gerät
   nichts doppelt.
7. **Berechtigung und Manifest.**
   - Nur `android.permission.health.WRITE_NUTRITION`. Foody liest nichts aus Health Connect und fragt kein Lesen an.
   - Dazu ein `activity-alias` auf die Haupt-Activity für `android.intent.action.VIEW_PERMISSION_USAGE` mit der Kategorie
     `android.intent.category.HEALTH_PERMISSIONS`. Er ist geschützt mit `android.permission.START_VIEW_PERMISSION_USAGE`,
     die nur das System hat, und öffnet die Datenschutz-Erklärung zu Health Connect in Foody.
   - Die Activity für `ACTION_SHOW_PERMISSIONS_RATIONALE` und `<queries>` für die Health-Connect-App braucht es erst unter
     Android 14, sie entfallen.
   - Bibliothek: `androidx.health.connect:connect-client` 1.1.0 (stabil).
   - `docs/security.md` nennt die neue Berechtigung und den Alias.
8. **Ablehnen und Entziehen.**
   - **Abgelehnt:** Der Schalter bleibt aus, darunter steht „Ohne Erlaubnis schreibt Foody nichts nach Health Connect“.
     Ein Knopf „Erlaubnis in Health Connect öffnen“ führt zu den Einstellungen von Health Connect, denn nach zwei
     Ablehnungen zeigt Android den Dialog nicht mehr.
   - **Später entzogen:** Die Aufgabe merkt das vor jedem Lauf (`getGrantedPermissions`) und schreibt nichts. Die
     Einstellungen zeigen „Erlaubnis fehlt“. Die offenen Tage bleiben gemerkt und werden nach erneuter Erlaubnis
     nachgeholt.
   - Sonst ändert sich nichts; das Tagebuch arbeitet weiter wie bisher.
9. **Ausschalten und Löschen.** Ausschalten hört auf zu schreiben; was in Health Connect steht, bleibt. Ein gerade
   laufender Auftrag läuft zu Ende (abgebrochen zwischen Löschen und Schreiben fehlten seine Tage), wartende enden beim
   Start, ohne zu schreiben. Ein eigener
   Knopf „Foody-Daten aus Health Connect löschen“ löscht nach Rückfrage alle Ernährungsdatensätze von Foody.
10. **Modul `:core:gesundheit`** kapselt die Anbindung an Health Connect: Client, Erlaubnis, Aufgabe und Abbildung auf
    `NutritionRecord`. Seit ADR 0030 (V13) liegt der allgemeine Teil (Client, Erlaubnis-Anfrage) in
    `:core:healthconnect`, dem gemeinsamen Baustein für die Sport-App; hier bleibt, was Foodys Tagebuch kennt.

**Folgen:**

- Health Connect hat die Ernährung eines Geräts vollständig und ohne Doppelte. Ändern und Löschen im Tagebuch wirken
  nach etwa einer Minute.
- Die Uhrzeiten sind geschätzt. Wer in Health Connect nach Uhrzeit auswertet, sieht die festen Mahlzeitzeiten.
- Lücken und „geschätzt“ gehen in Health Connect verloren.
- Wird Foody im Play Store veröffentlicht, braucht es eine Gesundheits-App-Erklärung und eine Datenschutzerklärung.
  Für die eigene Nutzung entfällt das.
