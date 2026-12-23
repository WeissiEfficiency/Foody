# ADR 0031: Eintrag per Sprache über das Suchfeld

Status: angenommen (2026-12-23, V25). Baut auf ADR 0021 (Eintragen in zwei Schritten) auf.

**Kontext:** „200 Gramm Skyr“ sagen statt suchen und die Menge wählen. Zwei Bedingungen stehen fest: Gespeichert wird erst
nach dem Bestätigen, und nichts geht an einen Cloud-Dienst. Heute sucht das Suchfeld den ganzen Text; „200 Gramm Skyr“
findet nur über das Ersatzwort „Skyr“ etwas, und die Menge geht verloren.

**Zwei Wege:**

| | A: Satz im Suchfeld | B: eigener Mikrofon-Knopf |
|---|---|---|
| Sprechen | Mikrofontaste der Tastatur | Knopf in Foody, `SpeechRecognizer` von Android |
| Berechtigung | keine | Mikrofon (`RECORD_AUDIO`) |
| Hilft auch beim Tippen | ja | nur, wenn A dazukommt |
| Wer hört zu | die Tastatur, nach ihren eigenen Einstellungen | der Erkennungsdienst des Handys |
| Bleibt die Aufnahme auf dem Gerät? | Foody kann es weder prüfen noch erzwingen | heute ja, mit `createOnDeviceSpeechRecognizer`; siehe unten |
| Fehlt Deutsch offline | merkt Foody nicht | Knopf bleibt aus, bis das Sprachpaket geladen ist |
| Aufwand | klein: Zerlegen und Vorbelegen | A und dazu Berechtigung, Zustände, Fehlertexte, Sprachpaket, Tests |

Zu B: Android beschreibt `SpeechRecognizer` als Dienst, der die Aufnahme wahrscheinlich an einen Server schickt. Nur
`createOnDeviceSpeechRecognizer` (seit Android 12) bleibt auf dem Gerät. Die Online-Referenz führt genau diese Funktion
schon als künftig veraltet und verweist auf `EXTRA_PREFER_OFFLINE`; das ist nur eine Bitte, die ein Erkennungsdienst
ignorieren darf. Im SDK 37.1, mit dem Foody baut, ist sie noch nicht veraltet. Die Zusage „nur auf dem Gerät“ stünde bei B
also auf einer Funktion, die Android ablösen will.

**Entscheidung: A.** Beide Wege brauchen dasselbe Zerlegen; A kommt ohne neue Berechtigung aus und hilft auch
beim Tippen. Ob die Tastatur offline zuhört, entscheidet der Nutzer in ihren Einstellungen. B lässt sich später
aufsetzen, ohne etwas wegzuwerfen.

1. **Zerlegen in `:domain`** (`Mengensatz`, Regel 60): Menge, Einheit und Name aus einem Satz.
   - Zahlen („200“, „1,5“, „½“), Zahlwörter („zwei“, „zweihundert“, „ein“, „eine“), „halb“, „ein halber“, „eineinhalb“,
     „anderthalb“, „viertel“.
   - Einheiten aus Regel 57 mit ihren Wörtern: Gramm, Kilo, Milliliter, Liter, Stück, EL, TL, Scheibe, Becher, Packung,
     Dose; dazu Portion für Rezepte (beim Bau ergänzt: Ein Rezept lässt sich nur in Portionen eintragen).
   - Menge vorn („200 g Skyr“) oder mit Einheit hinten („Skyr 200 g“). Eine Zahl ohne Einheit zählt nur vorn („zwei
     Eier“ = 2 Stück).
   - Zahlen, die zum Namen gehören, bleiben dort: „Milch 1,5“, „7Up“, „5-Korn-Brot“. Im Zweifel gilt der ganze Text als
     Name, wie heute.
2. **Suche mit dem Namen allein**, auch online: Open Food Facts bekommt „Skyr“ statt „200 Gramm Skyr“, und nur bei
   eingeschalteter Online-Produktsuche (Regel 46). Über den Treffern steht die erkannte Menge („Menge: 200 g“).
3. **Ein Tipp auf den Treffer öffnet Bestätigen** mit dieser Menge; sie geht vor der vom letzten Mal (Regel 47). Passt die
   Einheit nicht (Stück ohne Gewicht), gilt Regel 34. Lässt sie sich gar nicht umrechnen (ml ohne Dichte), bleibt die
   vorbelegte Menge, und Bestätigen sagt es. Gespeichert wird erst mit „Eintragen“.
4. **Hinweis in den Einstellungen und der README:** Gesprochen wird über die Tastatur; damit nichts das Handy verlässt,
   muss dort die Offline-Spracherkennung für Deutsch geladen sein.

**Verworfen:**
- *B statt A:* mehr Berechtigung und Code für denselben Satz, mit unsicherer Zukunft der On-Device-Zusage.
- *Mehrere Lebensmittel in einem Satz* („Brot mit Käse und ein Apfel“): zu oft falsch getrennt; ein Satz ist ein Eintrag.
- *Spracherkennung mit eigenem Modell in Foody:* weiteres Modell zum Laden und Pflegen, für eine Aufgabe, die die
  Tastatur schon löst.

**Folgen:** Kein neues Modul, keine Schemaänderung, kein Server-Rebuild, keine neue Berechtigung. Foody verspricht
nicht, dass die Aufnahme auf dem Gerät bleibt; wer das als Zusage der App will, braucht B.
