# ADR 0029: Profil für Referenzwerte

Status: angenommen (2026-12-22, V4, V12 Teil A). Ergänzt ADR 0026 (Nährstoffe) und 0027 (Protokoll 5).

**Kontext:** Der Wochenüberblick (V12) soll die Mikronährstoffe der Woche mit den Referenzwerten der DGE vergleichen.
Die Werte hängen von Geschlecht und Alter ab (etwa Eisen 11 mg bei Männern, 14 bis 16 mg bei Frauen). Foody kannte
bisher weder das eine noch das andere. Einstellungen wie das Tagesziel liegen nur auf dem Gerät.

**Entscheidung:**

1. **Profil mit Geschlecht und Altersgruppe**, beides wählbar und beides optional („Keine Angabe“): `Geschlecht`
   (`MANN`, `FRAU`) und `Altersgruppe` (`AB_19` = 19–24, `AB_25` = 25–50, `AB_51` = 51–64, `AB_65` = ab 65) in
   `:domain` (`Referenzwerte.kt`, Regel 54). Ohne Geschlecht oder ohne Altersgruppe gibt es keine Referenzwerte; der
   Wochenüberblick zeigt dann nur Mengen. Gewählt wird in den Einstellungen unter dem Tagesziel.
2. **Synchronisiert:** Entscheidung des Nutzers vom 22.12.2026. Tabelle `profil` (Datenbank 15) mit genau einer Zeile
   (`id` fest `profil`, `geschlecht`, `altersgruppe` als Enum-Namen oder `null`, `createdAt`, `updatedAt`), Migration
   14 → 15 mit Migrationstest, Sync-Trigger wie bei jeder Wurzeltabelle. Neue Datensatz-Art `profil`
   (`ProfilPayload`); der `PayloadValidator` lässt nur die feste ID und bekannte Namen zu. Neue Werte für Geschlecht
   oder Altersgruppe brauchen deshalb ein neues Protokoll. Konflikte löst der generische Abgleich: `updatedAt` zählt
   nur, wenn ein Gerät das Profil zum ersten Mal sendet (ohne `baseRev`) und der Server schon eines hat; dann gewinnt
   das jüngere, bei Gleichstand das des Servers (wie bei den Startzutaten). Danach gewinnt, wer zuletzt sendet, auch
   mit veraltetem `baseRev` und älterem `updatedAt`, und zwar mit dem ganzen Datensatz: Ändert ein Gerät offline das
   Geschlecht und das andere inzwischen das Alter, gilt am Ende das Profil des Geräts, das später abgleicht, mit
   beiden Angaben. **Protokoll 6 ist zugleich das Minimum:** Eine App mit Protokoll 5 kennt die Art nicht und
   scheiterte sonst am Pull; sie bekommt „App zu alt“.
3. **Sicherung Format 6** mit dem Profil; Format 5, 4 und 3 werden weiter gelesen. Ältere Formate lassen ein
   vorhandenes Profil stehen: Anders als bei den Vorlagen (Format 4 ersetzt alles, auch die Vorlagen) ist das Profil
   eine Angabe zur Person, keine angesammelten Daten, und eine Sicherung von vor dem Profil hat dazu nichts zu sagen.
   Ab Format 6 gilt das Profil der Sicherung, auch „keins“. „Alle Daten löschen“ und „Ersetzen“ beim ersten
   Verbinden löschen es mit (beim Ersetzen kommt das des Servers).
4. **Die Werte** stehen fest im Code, aus „Referenzwerte für die Nährstoffzufuhr“ der DGE/ÖGE, 3. Auflage 2025,
   gelesen auf dge.de am 22.12.2026 (Stand der Ableitung je Nährstoff im KDoc): Vitamin A, D, E, K, B1, B2, Niacin,
   B6, Folat, B12, C, Kalium, Calcium, Magnesium, Phosphor, Eisen, Zink, Jod, dazu Ballaststoffe (Richtwert
   „mindestens 30 g“). Jeder Wert trägt seine Art (Empfehlung, Schätzwert, Richtwert, höchstens).
   - **Eisen:** Frauen von 25 bis 64 nennt die DGE prämenopausal 16 mg, postmenopausal 14 mg. Foody nimmt 16: Ein zu
     niedriger Wert übersähe einen Mangel, ein zu hoher zeigt nach den Wechseljahren höchstens eine Lücke, die keine
     ist. Ab 65 gilt 14.
   - **Zink:** bei mittlerer Phytatzufuhr (Männer 14 mg, Frauen 8 mg).
   - **Vitamin E:** Die DGE nennt 8 mg RRR-α-Tocopherol, der BLS liefert α-Tocopherol-Äquivalente; der Vergleich ist
     eine Näherung.
   - **Natrium und Salz:** Natrium bekommt keinen Prozentvergleich, denn der Schätzwert (1.500 mg) ist kein Ziel und
     mehr ist nicht besser. Stattdessen steht Salz mit dem Orientierungswert der DGE von höchstens 6 g am Tag in der
     Tabelle (Art „höchstens“).

**Verworfen:**
- *Nur auf dem Gerät wie das Tagesziel:* kein Protokoll und kein Server-Rebuild, aber Handy und Tablet zeigten
  verschiedene Vergleiche; der Nutzer hat sich für den Abgleich entschieden.
- *Fest eingebaute Gruppe* (etwa „Erwachsene“ mit gemittelten Werten): keine Angabe zur Person nötig, aber bei Eisen,
  Zink, Vitamin C oder Magnesium liegen Männer und Frauen so weit auseinander, dass der Vergleich für eine der beiden
  Gruppen falsch wäre.

**Folgen:**
- **Server neu bauen** und vor den Apps ausrollen (`server/README.md`); die Server-Datenbank ändert sich nicht. Der
  CI-Smoke-Test spricht Protokoll 6.
- Das Tagesziel bleibt vorerst nur auf dem Gerät.
- Schwangere, Stillende und Kinder kennt Foody nicht; dafür gäbe es eigene Werte.
