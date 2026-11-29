# Fehlende Entwurfsteile – Design

Stand: 2026-11-29. Kurzes Design (kleine Änderungen), mit dem Nutzer im Gespräch festgelegt.

## Absicht

Die Entwürfe im Canvas sind der Soll-Zustand (seit 2026-11-13). Fünf Teile fehlen in der App, weil es die Funktion
nicht gab (`ToDoS/stile-plan.md`, „Bewusst nicht gemacht“). Vier davon kommen jetzt, je als kleiner PR. Die Reiter
„Selbst · Link · Foto · Text“ im Editor sind ein eigenes Projekt (neue Importwege, Link über den Server laut
`docs/roadmap.md`) und folgen später nach Tablet-Heute.

Nicht-Ziele: keine neuen Daten auf dem Server, kein neues Protokollfeld, keine Migration.

## Teile

1. **Abgleich-Karte in den Einstellungen.** Ist die App verbunden, stehen auf der Karte „Konto“ (Wort des Stils als
   Überschrift) unter Status und „Zuletzt synchronisiert“ zwei Knöpfe: „Jetzt abgleichen“ und „Trennen“. „Trennen“
   fragt wie im Verbinden-Bildschirm („Sync trennen?“). Tippen auf die Statuszeile öffnet weiter „Server verbinden“.
   Ohne Verbindung bleibt die Karte wie heute. In den Stilen `StilAktion`, sonst `FoodyKnopf`.
2. **Timer-Bogen im Kreuzer (Immersiv, Kochen).** Die Leiste der laufenden Timer zeigt im Kreuzer jeden Timer als
   Bogen, der sich mit der Zeit leert, die Restzeit in der Mitte, Name darunter, „✕“ beendet ihn. Dafür merkt sich
   ein laufender Timer seine Gesamtdauer (`dauerMs`); ältere gespeicherte Timer ohne Dauer zeigen einen vollen Ring.
   Andere Stile unverändert.
3. **„In die Woche“ auf Rezeptkarte und Rezept.** Im Rezept (alle Stile und Milchglas) und auf der Karte des
   gewählten Rezepts in den Listen-Szenen R–V ein Knopf mit dem Wort des Stils (wie „Einplanen“ in der Woche:
   Sage „Auf die Karte setzen“, Anime „In die Woche! ▶“ …). Er öffnet die Planen-Seite der Woche mit dem Rezept schon
   gewählt; Tag und Mahlzeit wählt man dort (Vorgabe: heute, nächste Mahlzeit wie beim „+“ in der Woche). Die
   Features kennen sich nicht: Die App-Hülle verbindet Rezept → Woche über die Navigation; `PlanenStart` bekommt die
   Rezept-ID dazu.
4. **Uhrzeiten in Heute und Tagebuch.** Entscheidung des Nutzers: Zeit des Eintragens. Jeder Tagebuch-Eintrag hat
   `createdAt`; die Uhrzeit („12:40“) steht an der Zeile in Heute und im Tagebuch. Eigene Entscheidung: Nur wenn
   der Eintrag am selben Tag angelegt wurde, sonst keine Zeit (ein nachgetragenes Frühstück von gestern hätte sonst
   die Uhrzeit des Nachtragens). Vom anderen Gerät empfangene Einträge tragen die Zeit ihrer letzten Änderung
   (Sync überträgt `createdAt` nicht); das reicht, ein Protokollfeld lohnt nicht. TalkBack liest „um 12:40“ mit.

## Ansätze

- Uhrzeit: Zeit des Eintragens (gewählt, ohne Migration) gegen eigenes Feld „gegessen um“ (genauer, aber Migration
  und ein Feld mehr beim Eintragen).
- „In die Woche“: Planen-Seite mit Vorauswahl (gewählt, nutzt die bestehende Wahl) gegen ein eigenes Blatt im
  Rezept (doppelte Logik, Feature-Abhängigkeit Rezepte → Woche).
- Timer-Bogen: Gesamtdauer im laufenden Timer (gewählt) gegen Rückrechnen aus den Schritten (bricht bei Timern
  anderer Rezepte und nach Portionenwechsel).

## Dem Bauenden überlassen

Genaue Platzierung und Größen im Rahmen der Stile, Wörter der Knöpfe je Stil (vorhandene Wörter wiederverwenden),
Tests: je Teil ein Test, der vorher rot ist, dazu die Referenzbilder.
