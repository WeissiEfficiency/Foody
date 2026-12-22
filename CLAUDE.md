# Foody – Hinweise für Claude

Offline-first Android-App für Rezepte, Nährwerte, Tagebuch, Wochenplan und Einkaufsliste, mit optionalem eigenem
Sync-Server (Ktor). Ein Nutzer, zwei Geräte (Handy, Tablet). Überblick, Bedienung und Module: `README.md`; Ist-Stand je
Modul: `docs/architecture.md`.

## Wo neue Arbeit hingehört

- **V4** ist gebaut und abgenommen (22.12.2026), der Umstieg auf den Geräten steht an. Stand und nächste Schritte:
  `docs/STATUS.md`; Befund, Abnahme und Aufgabenliste: `docs/PRUEFBERICHT-V3.md`.
  Konzepte und Abhaklisten liegen bewusst außerhalb des Repos (`C:\Dev\Ernährung und Fitness Planung`), die Prüf-Tests
  lokal in `C:\Dev\Foody-Pruefung\`. Beides nicht ins Repo holen.
- **Design: nur Milchglas** (ADR 0024). Die sechs übrigen Stile (Anime, Bayrisch, Edo, Grauen, Kreuzer, Sage) ruhen
  hinter dem Schalter `-Pfoody.stile` (ADR 0025):
  ihr Code liegt je Modul in `src/stile/`, ihre Tests in `src/testStile/`. Neue Arbeit zieht sie nicht mit; Milchglas-Code
  ruft Stil-Code nie direkt auf. Wiederaufnehmen nur, wenn der Nutzer es ausdrücklich will.
- App-Code in `:app` (Hülle), `:feature:*` und `:core:*` unter `android/`; `:domain` und `:api-protocol` unter `shared/`;
  Server unter `server/`.
- Abhängigkeiten nur nach unten: `:app` → `:feature:*` → `:core:*` → `:domain`/`:api-protocol`. **Features kennen sich
  nicht**; was zwei Features brauchen, kommt in ein `:core`-Modul (ADR 0013): Daten und Repositories nach
  `:core:data`, UI-Bausteine nach `:core:designsystem`, Neues mit eigener Aufgabe in ein eigenes `:core`-Modul.
- Rechenlogik gehört nach `:domain` (reines Kotlin); jede Korrektur mit einem Test, der vorher fehlschlägt.
- Neues Android-Modul: in `settings.gradle.kts` mit `modul(name, ordner)` eintragen, Plugin aus `build-logic/`
  (`foody.android.library`, mit Compose `foody.android.feature`). `:domain`, `:api-protocol` und die Server-Module
  stehen dort mit `include` (der Server baut auch ohne Android SDK).
- KI läuft nur auf dem Handy (Fotoerkennung, ADR 0017); eine Server-KI gibt es nicht (ADR 0019).

## Bauen und Testen

JDK 21+ (`JAVA_HOME` auf das JBR von Android Studio), Android SDK mit Plattform 37.1. Befehle in PowerShell mit
`.\gradlew`. Ein Worktree braucht eine Kopie von `local.properties` aus dem Hauptordner.

```bash
./gradlew :domain:test                              # Rechenkern, schnell
./gradlew :feature:<bereich>:test                   # ein Bereich (Robolectric)
./gradlew :feature:<bereich>:verifyRoborazziDebug   # Bildvergleich wie in der CI
./gradlew :feature:<bereich>:recordRoborazziDebug   # Bilder nach gewollter UI-Änderung neu aufnehmen
./gradlew :app:recordRoborazziDebug                 # Widget-Bilder; danach nach res/drawable-nodpi/widget_vorschau_* kopieren
./gradlew check "-Proborazzi.test.verify=true"     # alles + Lint + Bildvergleich, wie die CI
./gradlew ktlintPruefen                             # Kotlin-Stil (Regeln in .editorconfig), wie die CI
./gradlew ktlintKorrigieren                         # behebt, was ktlint selbst kann
./gradlew check "-Pfoody.stile"                     # mit den ruhenden Stilen (nur wenn man sie anfasst)
./gradlew :core:data:connectedCheck                 # Room/Migration auf dem Emulator (ANDROID_SERIAL setzen!)
./gradlew :core:erkennung:nativUebernehmen "-Pfoody.nativ"   # llama.cpp-Hülle neu bauen (NDK), Ergebnis in nativ/ einchecken
./gradlew :api-protocol:test :server-sync:test      # Server
```

- Nach jeder Code-Änderung: `check`, `ktlintPruefen` und die betroffenen `verifyRoborazziDebug` – oder in einem Lauf
  `check "-Proborazzi.test.verify=true"` (ohne den Schalter vergleicht `check` keine Bilder).
- **Emulator-Tests nur mit `ANDROID_SERIAL`** (z. B. `$env:ANDROID_SERIAL = "emulator-5556"`), vorher mit
  `adb devices` prüfen. Ohne die Variable laufen `connected…`-Tests auf allen verbundenen Geräten, auch auf dem Handy.
- Emulator-Sync gegen den Test-Server: `server/README.md`, Abschnitt „Test-Server“.
- Varianten „Foody“, „Foody Vorschau“ (`.vorschau`), „Foody Debug“ (`.debug`); APKs, Schlüssel und Update:
  `docs/installation.md`. Release-Builds nie aufs Alltags-Handy installieren, das macht der Nutzer selbst.

## Konventionen

- **Bezeichner, Kommentare (KDoc) und Texte auf Deutsch** (`Sicherung`, `ZutatenRepository`). Älterer `:domain`-Code
  hat englische Bezeichner; bestehende nicht umbenennen. Code liest sich wie der umgebende Code.
- `allWarningsAsErrors` ist überall an; Bytecode Java 17.
- Tests mit ViewModels und Room im Speicher: ViewModels in einen `ViewModelHalter` (`:core:testing`), in `@After` erst
  `schliessen()`, dann `db.close()` (ADR 0014).
- Eingaben, die ein Prozessende überstehen müssen, liegen im `SavedStateHandle`; Tests prüfen das mit
  `SavedStateHandle.nachProzessende()` aus `:core:testing`.
- Nur die Standard-Schriftgröße zählt; große Schrift wird weder getestet noch berücksichtigt.
- Room: nie ein destruktiver Fallback; jede Schemaänderung mit Migration und Migrationstest.
- Änderungen unter `shared/api-protocol/` oder `server/` → Server neu bauen; jeder PR sagt, ob ein Server-Rebuild
  nötig ist (`server/README.md`, Update).
- Kleine PRs gegen `main`.

## Doku mitpflegen (schlank)

- `docs/architecture.md` beschreibt den Ist-Stand je Modul: Wer ein Modul wesentlich ändert, passt dessen Abschnitt an.
  Kein Verlauf, keine Phasen-Protokolle.
- Strukturentscheidungen (neues Modul, Umzug, gestrichene Funktion, neues Datenmodell) als ADR in `docs/adr/`.
- Fachliche Regeln mit ihren Tests in `docs/domain-rules.md`; Sicherheit (Manifest, Netz, fremde Eingaben) in
  `docs/security.md`; neue Module in die Tabelle in `README.md`.
- Am Ende eines Vorhabens: `docs/STATUS.md` nachziehen und in `ToDoS/aufraeumliste.md` notieren, was offen blieb oder
  wahrscheinlich veraltet ist.
- Specs und Pläne sind freiwillig. Wer einen braucht, löscht ihn, wenn die Arbeit fertig ist.
- Was nicht mehr stimmt, wird gelöscht, nicht archiviert; der Git-Verlauf reicht.
