# ADR 0032: Tagesziel aus Sanitas

Status: angenommen (2026-12-26, Foody 4.4.0; Plan vom Nutzer am 25.12.2026 entschieden). Ergänzt ADR 0028 (Ernährung nach Health
Connect) um den Rückweg.

**Kontext:** Foody (Essen) und Sanitas (Sport-App, Paket `de.gesundheit.training`) sollen für denselben Tag dieselben
Kalorien und dasselbe Tagesziel zeigen. Die Mahlzeiten kommen über Health Connect zu Sanitas. Sanitas berechnet je Woche
ein Ziel; Health Connect hat dafür keinen Datentyp. Bis 4.3.0 kannte Foody nur eine Zahl, die für alle Tage galt, auch
für vergangene.

**Entscheidung:**

1. **Schalter „Tagesziel aus Sanitas“** in Einstellungen › Tagesziel, aus als Standard, nur für dieses Gerät. Das eigene
   Ziel (`dailyKcalGoal`) bleibt immer gespeichert.
2. **Vertrag.** Sanitas bietet einen ContentProvider an, Foody liest ihn:
   - Adresse `content://de.gesundheit.training.ziele/tagesziel`, Authority im Paket `de.gesundheit.training`
   - eine Zeile je Woche, Spalten `ab` (TEXT, genau `yyyy-MM-dd`, erster Tag, an dem das Ziel gilt) und `kcal` (INTEGER)
   - Ein Ziel gilt ab `ab` bis zum nächsten `ab`. Die Reihenfolge der Zeilen ist egal; steht ein Datum doppelt da, gilt die
     spätere Zeile.
   - Foody fragt genau diese zwei Spalten ohne Filter ab, liest höchstens 1.000 Zeilen und schreibt nie.
   - Keine Zeile heißt: Sanitas hat noch kein Ziel.
   - Leseschutz mit der Berechtigung `de.gesundheit.training.permission.TAGESZIEL_LESEN`, die Sanitas anlegt und vergibt.
3. **Nur das echte Sanitas.** Foody prüft vor jedem Lesen, dass die Authority dem Paket `de.gesundheit.training` gehört und
   dieses mit dem Auslieferungs-Schlüssel von Sanitas signiert ist (`hasSigningCertificate`, SHA-256
   `0f42b2bdb9824e4b1767bcbe1c2e56580c6b10e12927e790bf102bf912306937`). Der Fingerabdruck steht fest im Code und gilt in
   allen Varianten: Auch „Foody Debug“ nimmt kein Sanitas mit Debug-Schlüssel an.
4. **Ziel je Tag** (Regel 61, `Tagesziele` in `:domain`): Für einen Tag gilt das jüngste Ziel aus Sanitas, das an ihm schon
   galt, davor das eigene. Heute, Tagebuch, Wochenüberblick, Wochenplan, Widgets und der Zucker-Richtwert nehmen es.
5. **Gemerkte Ziele.** Foody merkt sich die zuletzt gelesenen Ziele in den Prefs `foody` und spiegelt damit Sanitas: Neu
   Gelesenes ersetzt alles Gemerkte.

   | Lage | Ziel |
   |---|---|
   | Schalter aus | eigenes |
   | gelesen | aus Sanitas, vor dem ersten `ab` das eigene |
   | Sanitas nicht installiert, falscher Schlüssel, Authority bei einer anderen App | eigenes, Gemerktes wird gelöscht |
   | Sanitas ohne Provider (0.1.0) oder gerade nicht lesbar (Erlaubnis fehlt, Absturz, unverständliche Antwort) | die gemerkten, ohne gemerkte das eigene |

   Einzelne kaputte Zeilen fallen weg. Stimmt keine, gilt Sanitas als nicht lesbar, damit ein Fehler dort nicht die
   gemerkten Ziele löscht.
6. **Wann gelesen wird:** beim Einschalten, wenn die App oder die Einstellungen nach vorn kommen und vor dem Zeichnen der
   Widgets „Heute“ und „Kalorien“ (dort höchstens 3 Sekunden). Nie auf dem Hauptthread. Kein Beobachter und kein Zeitplan.
7. **Anzeige.** Das Feld ist nur gesperrt, wenn heute wirklich ein Ziel aus Sanitas gilt; dann zeigt es dieses mit „aus
   Sanitas“. Sonst bleibt das eigene Feld bedienbar, und unter dem Schalter steht, warum das eigene gilt. Abweichung vom
   Plan (dort: gesperrt, sobald der Schalter an ist), weil man sonst ohne Provider ein geltendes Ziel nicht ändern könnte.
8. **Unverändert:** Datenbank, Sicherung, Sync-Protokoll und Server. Das Tablet hat seinen eigenen Schalter; ohne Sanitas
   dort gilt sein eigenes Ziel.

**Folgen:**

- Ändert Sanitas ein vergangenes Ziel, ändert sich auch Foodys Anzeige für diese Wochen.
- Wechselt Sanitas den Signaturschlüssel, braucht Foody ein Update. Bei einer Rotation mit Nachweis (APK Signature Scheme
  v3) erkennt Android den alten Schlüssel weiter an.
- Mit dem echten Sanitas prüfbar erst ab dessen Version 0.2.0: das Lesen über den fremden Schlüssel und ob die Erlaubnis
  auch dann ankommt, wenn Foody zuerst installiert war.
