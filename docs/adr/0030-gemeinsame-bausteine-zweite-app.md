# ADR 0030: Gemeinsame Bausteine für eine zweite App

Status: angenommen (2026-12-22, V4, V13). Ändert Punkt 10 von ADR 0028.

**Kontext:** Eine Sport-App soll später im selben Gradle-Projekt entstehen und Designsystem, Rechenkern und Health
Connect mitnutzen. `:domain` und `:core:designsystem` kennen Foodys Datenbank nicht; `:katalog` nutzt das
Designsystem schon ohne sie. `:core:gesundheit` dagegen hängt an `:core:data`, also an Room und dem Tagebuch, obwohl
nur ein kleiner Teil davon Foody betrifft.

**Entscheidung:**

1. **Neues Modul `:core:healthconnect`** mit dem allgemeinen Zugang, ohne `:core:data` und ohne Hilt:
   - `HealthConnectZugang`: verfügbar, erlaubt (die Erlaubnisse nennt die App), beliebige `Record`s in Stücken zu
     höchstens 1.000 schreiben, eigene Datensätze einer Art in einem Zeitraum löschen. `HealthConnectClientZugang` ist
     die echte Umsetzung.
   - `erlaubnisVertrag` und `erlaubnisseOeffnen` (Rechteverwaltung der laufenden App).
2. **`:core:gesundheit` bleibt Foodys Teil** und baut darauf auf: Erlaubnis „Ernährung schreiben“, Tag und alles
   löschen, Abbildung, Schreiber, Planer, Auftrag, Steuerung, Einstellung. Das Verhalten ist unverändert.
3. **Regel:** `:domain`, `:core:designsystem` und `:core:healthconnect` hängen nie an `:core:data`, an einem anderen
   Modul mit Foodys Daten oder an einem Feature. Eine automatische Prüfung der Modul-Abhängigkeiten gibt es im Projekt
   nicht; die Regel steht hier und in `docs/architecture.md`, geprüft wird sie im Review.
4. **Manifest bleibt bei der App:** Berechtigungen und der Alias für die Datenschutz-Erklärung stehen in `:app`. Stünden
   sie im Modul, bekäme jede App Foodys Erlaubnis.

**Was eine zweite App bekommt:** Theme, Farbwelten, Milchglas und Komponenten, den Rechenkern, den Zugang zu Health
Connect und die Convention-Plugins aus `build-logic`.

**Was sie selbst mitbringt:**
- Manifest mit eigenen `android.permission.health.*`-Berechtigungen und eigenem Alias für `VIEW_PERMISSION_USAGE`
- eigene Daten, Abbildung auf `Record`s, Zeitplanung und die Bindung des Zugangs in Hilt
- `AppOffen.setzen(…)` in der App-Hülle, wenn ihre ViewModels `SolangeAppOffen` nutzen
- eine eigene Kopfzeile, wenn „Eintragen“ und das Zahnrad der `Kapitelmarke` nicht passen

**Bewusst nicht vorbereitet:**
- Lesen aus Health Connect: Das ergänzt die Sport-App, wenn es sie gibt.
- `:domain` und `:core:designsystem` in allgemeine und Foody-eigene Teile trennen: Rezept- und Nährwertcode stört eine
  andere App nicht, und R8 entfernt Ungenutztes.
- Namen (`FoodyTheme`, `de.foody.…`): Sie hindern nicht.
- Ruhende Stile: Ihre Bausteine, Schriften und Bilder im Designsystem (zusammen rund 1,8 MB) kommen in die zweite App
  mit, soweit R8 sie nicht entfernt.

**Verworfen:** `:core:gesundheit` mit einem Schalter oder austauschbarer Datenquelle für beide Apps. Room und das
Tagebuch kämen trotzdem mit in die zweite App.

**Folgen:** Ein `:core`-Modul mehr. `:feature:einstellungen` hängt für die Erlaubnis-Anfrage zusätzlich an
`:core:healthconnect`. Server und Datenbank ändern sich nicht.
