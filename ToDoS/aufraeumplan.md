# Aufräum- und Optimierungsplan nach dem Umstieg

Stand: 2026-10-28, `main` 71c887c. Server, Handy und Tablet laufen auf der V3 (Umstieg am 28.10., #137; danach ein
Import, Server jetzt bei Revision 890). Damit braucht vieles nicht mehr zu existieren, was für die v1, die Web-App und den Umstieg selbst
gebaut wurde. Dieser Plan sammelt alles an einer Stelle: Altlasten, Doku und offene Review-Befunde
(Gesamt-Review vom 28.10., IDs **W…/N…** wie im Chat „Zutatenkatalog V3 Phase 6e2“).

**Rückweg-Frist:** Ursprünglich bis **2026-11-25** (4 Wochen Alltag ohne Probleme); Stufe 3 wurde auf den 31.10.
vorgezogen und ist erledigt. Rückweg ist nur noch das Tag `v1-final`.

Legende: 👤 = machst du (Gerät, Homeserver), 🤖 = Claude, PR = eigener kleiner PR gegen `main`. ✅ = erledigt.

**Stand 2026-11-01** (`main` nach #175, Version 3.1.0): **Alle Stufen erledigt** bis auf E6 (nur beobachten:
`:core:data` hat 6.250 von 19.400 Zeilen der App). Server läuft auf #157; spätere Änderungen unter `server/` sind nur
Formatierung und CI, kein Rebuild nötig. Die signierte `foody.apk` 3.1.0 liegt in OpenCloud. Kleine Reste:
- ✅ D1: alte Tablet-Anmeldung (27.10.) ist seit dem 31.10. widerrufen (`geraete`, 01.11.). Aktiv sind noch 4 Einträge
  vom Handy und 2 vom Tablet (Neuanmeldungen); in einer Woche mit `abmelden-ungenutzt 5` die nicht mehr genutzten widerrufen
- 👤 V4: Fotos in der Server-Sicherung nachsehen, sobald Rezeptfotos synchronisiert sind

Als Nächstes: Test und Abnahme der Fotoerkennung (`ToDoS/foto-erkennung-plan.md`, Phase 5). Die KI-Hilfe über den
Server ist gestrichen (ADR 0019).

**Stand 2026-11-09** (Version 3.7.1): Gesamtprüfung ohne kritischen oder wichtigen Befund; offen sind die
Kleinigkeiten P1–P6 und die Ideen O1–O4 in Stufe 8.

**Stand 2026-11-28** (Version 3.11.0, `main` 4968ed1): Repo-Durchsicht in Stufe 9. Zwei wichtige Befunde: Netty im
Server ist veraltet (S1, Rebuild nötig), und die CI wird oft rot, weil Robolectric beim Testen herunterlädt (S2). Der
Rest sind Kleinigkeiten; P2 aus Stufe 8 ist erledigt, P1 und P3 sind weiter offen.

Am selben Tag umgesetzt: S2 (#347), S1 (#348, **Server-Rebuild nötig**), S5 mit P1/P3 und S6 (#349), S7 (#350), S8
und S10 (#351), S9 (#352). Danach: CI-Downloads über Googles Maven-Central-Spiegel (#354, gegen „429 Too Many
Requests“) und die liegengebliebenen Updates aus S13 in vier PRs (#355 Server, **Server-Rebuild nötig**; #356 Build;
#357 App; #358 Tests). Offen sind S3, S4, S11 und S12 (alles 👤), bei S13 der Grund, warum Dependabot keine PRs anlegt
(👤). Compose 1.13 (S14) folgte mit #360. Ein Wackler im Zwischenbild des Grauen-Auges danach: #361 (0,5 % Toleranz
nur für diese zwei Bilder); P6 geprüft, kein Umbau nötig.

**Stand 2026-12-05:** S11 und S12 erledigt, S3 bewusst gelassen. Was ein Projekt neu bringt, was dadurch veraltet und
wann es weg kann, steht ab jetzt laufend in [`aufraeumliste.md`](aufraeumliste.md) – ein Hinweis als Ausgangspunkt fürs
Aufräumen, keine vollständige Liste.

Zusätzlich erledigt: **Z1** Release stürzte bei „Frei“ im Tagebuch ab – R8 entfernte die Konstruktoren der
ML-Kit-Registrare (`firebase-components` 16.1.0 behält nur die Klasse); Keep-Regel in `proguard-rules.pro` (#139).

---

## Stufe 1 – Sofort, ohne Risiko (kein Code)

| ID | Was | Wer | Hinweis |
|---|---|---|---|
| ✅ A1 | Alte Apps auf den Geräten deinstallieren, falls noch da: die bis 18.10. verbundene App auf dem Handy und die bis 27.10. verbundene auf dem Tablet (beide haben sich beim Umstieg nicht als Update gemeldet) | 👤 | Vorher kurz öffnen: Liegt dort seitdem etwas Ungesendetes, das du brauchst? Mit der Deinstallation ist es weg |
| ✅ A2 | Lokale Build-Reste im Repo-Ordner löschen: `app/`, `domain/`, `sync-protocol/` (nur `build/`, von Git nicht verfolgt) **Erledigt 31.10.: `app/`, `domain/`, `sync-protocol/`, `android/app3/`, `shared/sync-protocol/` (nur `build/`) gelöscht.** | 🤖 | Rest der alten Modulpfade |
| ✅ A3 | Alte Worktrees entfernen: `.claude/worktrees/` (3 Stück, Stand v2) und der Temp-Worktree `v3-befunde` **Erledigt 31.10.: `v3-befunde`, `youthful-visvesvaraya` und `server-d1-d4` entfernt; es bleiben die Worktrees laufender Sitzungen.** | 🤖 | `git worktree remove`, danach `git worktree prune` |
| ✅ A4 | Lokale Branches löschen, deren Inhalt in `main` ist: alle 16 `claude/*` (web-teil1–4, v2-phase0, projektstruktur, aufraeumen, v3-befunde-review …) **Erledigt 31.10.: 21 Branches gelöscht, alle mit gemergtem PR (#81–#155) oder ohne eigenen Commit.** | 🤖 | Squash-Merges, Git hält sie deshalb für „nicht gemergt“; vorher je Branch prüfen, dass der PR gemergt ist |
| ✅ A5 | Remote-Branches `origin/claude/phase8-probelauf` und `…/phase8-umstieg` löschen **Erledigt: beide waren schon weg; ebenso die Remote-Branches der gemergten PRs #152–#155.** | 🤖 | PRs gemergt |
| ✅ A6 | Probelauf-Ordner `~/foody-probelauf-20261028-1829/` auf dem Homeserver löschen | 👤 / 🤖 | Enthält eine Kopie der echten Datenbank – auch aus Datenschutzsicht besser weg |
| ✅ A7 | Zwei Checkouts → einer. **Entschieden (31.10.): `E:\OpenCloud\…\Foody` bleibt**, dort und in seinen Worktrees wird weitergearbeitet. `C:\Users\Stefan\Downloads\Foody` wird gelöscht, sobald #150 gemergt ist (dessen Worktree liegt noch dort). Darin liegt nichts, was nicht auf GitHub ist: alle lokalen Branches sind gemergt oder überholt (`claude/v3-vorschau-build` betraf das alte `app3`), keine Schlüssel, kein Stash **Erledigt 31.10.: `Downloads\Foody` gelöscht.** | 👤 / 🤖 | Spart den doppelten `git pull` nach jedem Merge und Verwechslungen; im OpenCloud-Ordner synchronisiert jeder Build Hunderte MB mit (in Kauf genommen) |

## Stufe 2 – Repo aufräumen (Doku, Build), je ein PR

| ID | Was | Wer | Folge, wenn man es lässt |
|---|---|---|---|
| ✅ B1 | **Alte Pläne archivieren (= W6):** `docs/superpowers/` (44 Dateien) – Sync-Etappen, Essenstracking, Scan, Einordnung, Projektstruktur, Web-Teil 1–4 nach `docs/superpowers/archiv/`; ebenso `ToDoS/v2-plan.md`, `v2-abnahme.md`, `web-frontend-plan.md`, `optimierungsplan.md`, `projektstruktur-regeln.md` nach `ToDoS/archiv/` | 🤖 PR | Eine neue Session findet bei „Tagebuch“ oder „Sync“ den alten Plan mit Haushalt und Vorrat und baut danach (dieser PR) |
| ✅ B2 | `docs/STRUKTUR-CHECK.md` (Stand 27.10., vor dem Umstieg) ins Archiv oder löschen; die offenen Punkte stehen in `v3-plan.md` (jetzt hier, R6) | 🤖 PR | Doppelte, veraltete Befundliste (dieser PR) |
| ✅ B3 | **Doku auf „nach dem Umstieg“:** `CLAUDE.md`, `README.md` und `server/README.md` sind mit #137 schon nachgezogen. Offen: `docs/architecture.md:16`, `docs/roadmap.md` (Stand 17.10.), `docs/installation.md` (Abschnitt „Umstieg von der v1“ auf einen Satz + Verweis auf die Git-Historie kürzen) | 🤖 PR | Neue Sessions arbeiten mit falschem Stand (dieser PR) |
| ✅ B4 | Phase 8 in `ToDoS/v3-plan.md` abschließen: Umstieg ist mit #137 abgehakt; offen ist das Abschluss-Review – abhaken, Befunde W1–W6/N1–N5 eintragen und auf diesen Plan verweisen | 🤖 PR | Plan zeigt das Review als offen, die Befunde stehen nur im Chat (dieser PR) |
| ~~B5~~ | Ungenutzte Einträge im Versionskatalog entfernen: `androidx-lifecycle-runtime-compose`, `compose-ui-tooling`, `compose-ui-tooling-preview` (laut Suche in allen `*.kts` nicht referenziert – vor dem Löschen per Build bestätigen) | 🤖 PR | Nur Ballast, Renovate/Updates prüfen sie mit — **entfällt:** `build-logic` (`AndroidFeatureConventionPlugin`) bindet alle drei für jedes Compose-Modul ein |
| ✅ B6 | `proguard-rules.pro:1`: Kommentar „Nur für die Variante vorschau“ ist falsch, die Regeln gelten auch fürs Release | 🤖 PR | Wer dem Kommentar glaubt und die Regeln löscht, bricht Sicherung und Sync im Release (#139) |
| ✅ B7 | Room-Schemata `1.json`–`8.json` in `android/core/data/schemas/` löschen; `9.json` (Migrationstest) und `10.json` bleiben | 🤖 PR | ~8 Dateien Ballast; die V3 kennt nur die Migration 9 → 10 (dieser PR) |
| ✅ B8 | `Platzhalter.kt` und `Bildschirme.platzhalter` aus dem Produktivcode in die Tests von `:app` verschieben; Text „Kommt in Phase 6“ entfällt | 🤖 PR | Bauzeit-Gerüst landet im Release (R8 entfernt es zwar, aber es liest sich wie unfertiger Code) (dieser PR) |
| ✅ B9 | Doppelte Konstante `SEEDED_ALT` (`Einstellungsschluessel.kt:15` und `StartdatenLader.kt:74`) auf eine reduzieren | 🤖 PR | Klein (dieser PR) |

## Stufe 3 – Rückweg zur v1 schließen (vorgezogen auf 2026-10-31)

Erst, wenn vier Wochen nichts schiefging. Danach gibt es keinen Weg zurück zur v1 mehr – das ist gewollt.

| ID | Was | Wer | Hinweis |
|---|---|---|---|
| ✅ C1 | Branch `v1-server` auf GitHub und Forgejo löschen (vorher Tag `v1-final` setzen, damit der Stand auffindbar bleibt) **Erledigt 31.10.: Tag `v1-final` (auf `580dc23`) auf GitHub und Forgejo, Branch `v1-server` dort gelöscht; Doku nennt den Tag.** | 🤖 | `CLAUDE.md` und `server/README.md` (Rückweg) nennen ihn – im selben Schritt anpassen |
| ✅ C2 | `foody-v1.apk` aus OpenCloud löschen; die v1-Sicherungsdateien der Geräte noch behalten oder ins Archiv **Erledigt: `foody-v1.apk` liegt nicht mehr in OpenCloud.** | 👤 | |
| ✅ C3 | Server: Sicherung `vor-migration-2-*.db` im Daten-Volume löschen **Erledigt: Im Daten-Volume liegt keine `vor-migration-2-*.db` mehr.** | 👤 / 🤖 | Enthält den Stand vor der Umwandlung |
| ✅ C4 | Server: Altlast-Route `/api/v1/{...}` für Protokoll 1/2 (`Application.kt:100`) entfernen **Erledigt 31.10.: Route entfernt, `/api/v1/…` antwortet mit `404`.** | 🤖 PR, Server-Rebuild | Gibt alten Apps „Bitte aktualisieren“; nach A1 gibt es keine mehr |
| ✅ C5 | Server: Migration 1 → 2 (Haushalt → Konto, `Migrations.kt:69-180`), Vorprüfung, `haushalt_umzug` und `FotoUmzug` samt Tests entfernen. Die Migrationsliste beginnt dann mit einem Grundschema in Version 2 **Erledigt 31.10.: Grundschema in Version 2, Version 1 bricht den Start ab; Migration 3 → 4 löscht `haushalt_umzug`; `FotoUmzug`, `MigrationKontoTest` und `FotoUmzugTest` entfernt.** | 🤖 PR, Server-Rebuild | ~250 Zeilen Code + Tests weniger. Danach lässt sich eine Server-Sicherung von vor dem 28.10. nicht mehr einspielen – deshalb erst nach C3 |
| ✅ C6 | App: Abmelden der v1-WorkManager-Aufträge (`SyncAusloeser.kt:60-61`, `ALTER_AUFTRAG`, `ALTER_EINMALAUFTRAG`) entfernen **Erledigt 31.10. (#158).** | 🤖 PR | Beide Geräte sind mehrfach gestartet, die Aufträge sind längst weg |
| ✅ C7 | App: Lesen des alten Schlüssels `seeded` (`StartdatenLader.kt`) entfernen **Erledigt 31.10. (#158).** | 🤖 PR | Wie C6 |
| ✅ C8 | App: Einspielen von **v1-Sicherungen** (Vorrat überspringen, alte Feldnamen in `SicherungFormat.kt`/`Sicherung.kt`) prüfen – nur entfernen, wenn du die v1-Sicherungsdateien nicht mehr brauchst **Erledigt 01.11. (#166):** Die App liest nur noch Sicherungen im Format 3 und lehnt v1-Sicherungen mit Hinweis ab; Rückweg bleibt das Tag `v1-final` | 🤖 PR | Bewusst die letzte Stufe: Das ist dein letzter Rettungsweg für Daten von vor dem Umstieg |

**Bewusst behalten (auch nach der Frist):**
- Migration 9 → 10 in der App (`Migration9auf10.kt`) samt Tests: Wird eine alte „Foody Debug“ oder eine v1-Datenbank
  aus einer Gerätesicherung je wieder geöffnet, verhindert sie Datenverlust. Kostet nur ~80 Zeilen.
- Die Namen der SharedPreferences und Schlüssel aus der v1 (`Einstellungsschluessel.kt`): Sie *sind* jetzt die
  Schlüssel der V3, ein Umbenennen bräuchte wieder eine Migration.
- ADRs zu v1/v2: Entscheidungen bleiben Geschichte, sie werden nicht archiviert.

## Stufe 4 – Server-Betrieb nach dem Umstieg

| ID | Was | Wer | Folge, wenn man es lässt |
|---|---|---|---|
| ✅ D1 | Drei verwaiste Anmeldungen (Handy und Tablet vom 11.10., „Browser (Chrome)“ vom 18.10.) widerrufen. Dafür fehlt ein Befehl: `foody-admin abmelden-ungenutzt <tage>` (widerruft Tokens ohne Anfrage seit n Tagen) | 🤖 PR, Server-Rebuild | Alte Tokens bleiben unbegrenzt gültig; geht ein altes Gerät verloren, hat es weiter Zugriff. **Befehl da:** `geraete` und `abmelden-ungenutzt <tage>`. **Ausgeführt 2026-10-31** (`abmelden-ungenutzt 4`): altes Handy und Browser (beide zuletzt 18.10.) widerrufen. Das alte Tablet (zuletzt 27.10. abends) liegt zu nah am aktuellen (28.10.) – sobald die V3-App auf dem Tablet wieder synchronisiert hat, `abmelden-ungenutzt 3` |
| ✅ D2 | Leeres Konto „stefan“ löschen; dafür ebenfalls ein Admin-Befehl `konto-loeschen` (nur für leere Konten) | 🤖 PR, Server-Rebuild | Ein zweites, ungenutztes Login am Server. **Befehl da:** `konto-loeschen` (nur ohne Datensätze und Fotos). **Ausgeführt 2026-10-31:** Konto „stefan“ gelöscht |
| ✅ D3 | Offenes aus dem ersten Review: `backup.sh` mit `PRAGMA integrity_check` und eine Restore-Anleitung | 🤖 PR | Eine kaputte Sicherung fällt erst beim Einspielen auf. **Erledigt:** `foody-admin backup` prüft jede Kopie, `pruefen <datei>`, Anleitung in `server/README.md` („Sicherung einspielen“) |
| ✅ D4 | **W5** vor der ersten Wiederherstellung des Servers: Admin-Befehl, der nach dem Einspielen alle Gerätestände ungültig macht, und App sendet Datensätze mit höherer Revision erneut statt sie zu löschen | 🤖 PR, Server-Rebuild | Nach einer Wiederherstellung gehen Daten auf den Geräten verloren. **Erledigt:** `foody-admin wiederhergestellt` (Revisionssprung, Migration 3), Pull meldet `verloren`, der Voll-Abgleich sendet Neueres erneut (auch Löschungen) |
| ✅ D5 | **N3** Speicher im Container: `docker inspect` auf OOMKilled prüfen; Healthcheck ohne zweite JVM (z. B. `wget`/`curl`) | 👤 / 🤖 | Bei 512 MB knapp, mit 296 Rezepten mehr Last als vorher. **Geprüft 2026-10-31:** 206 MB von 512 MB, kein Handlungsbedarf beim Limit. **Erledigt:** Healthcheck mit `curl` (liegt im Basis-Image), alle 30 s; der Befehl `foody-server healthcheck` entfällt |

## Stufe 5 – Optimierung (Review-Befunde aus dem Alltag)

Reihenfolge wie im Gesamt-Review empfohlen; jede Korrektur mit einem Test, der vorher fehlschlägt.

| ID | Was | Warum jetzt |
|---|---|---|
| ✅ **W1** | Einkauf: Einheit je Zutat unabhängig von der Reihenfolge der Planzeilen wählen (`Shopping.kt:53`), Regel 7/10 in `docs/domain-rules.md`. **Erledigt:** feste Rangfolge Stück → Packung → Dose → Gewicht → Volumen (Regel 7) | Gekauftes erscheint nach einer Planänderung wieder als „neu“ – bei Zwiebel, Ei, Knoblauch der Normalfall |
| ✅ **W2** | Sync: abgelehnte Datensätze unter Einstellungen → Konto anzeigen (`SyncDao.probleme()` ist schon da), fehlgeschlagene Abholungen wiederholen, bei vollem Speicher abbrechen. **Erledigt:** Liste unter „Konto“, erneutes Holen nach einem Tag, Abbruch mit `speicher_voll` | Datensätze bleiben still auf einem Gerät liegen; nach dem Import von 435 Rezepten wahrscheinlicher |
| ✅ **W3 + W4** | Nährwerte nicht auf dem Haupt-Thread: `flowOn(rechnen)` in `HeuteRepository.kt:44`, `RezeptRepository.kt:38/51`, Rezept-Flow teilen; `WhileSubscribed(5_000)` statt `Eagerly` in `EintragenViewModel`/`EditorViewModel`, fester Schlüssel für den Tablet-Editor. **Erledigt:** beide Repositories mit `flowOn`, „Heute“ und Eintragen teilen den Rezept-Flow; Eintragen nur noch sichtbar; Tablet-Editor mit festem Schlüssel (ein ViewModel, neuer Auftrag beginnt frisch) – der Editor bleibt `Eagerly`, weil `speichern()` `zustand.value` liest. Gemessen: ~20 ms je Neuberechnung auf dem PC (300 Rezepte, 500 Zutaten), bisher auf dem Haupt-Thread und auf „Heute“ doppelt | Mit jetzt 296 Rezepten und 494 Zutaten spürbar; vorher einmal mit dem Baseline-Profil messen (Start, Wechsel auf „Heute“), damit der Gewinn belegt ist |
| ✅ N1 | Server: nach `compact` kein Voll-Download bei jedem Start (`SyncService.kt:43`). **Erledigt:** Die letzte Pull-Seite endet auf `last_rev` (mit D4, das es braucht) | Akku/Datenvolumen |
| ✅ N2 | Speichern-Knöpfe nach Drehen nicht gesperrt lassen (`EditorViewModel.kt:162`, `KochenViewModel.kt:167`, `EintragenViewModel.kt:224`). **Erledigt:** Das Schreiben läuft in `withContext(NonCancellable)` zu Ende, auch wenn der Bildschirm mittendrin gedreht wird; nur ein Fehler gibt den Knopf wieder frei (ein Freigeben bei jedem Abbruch legte nach dem Drehen doppelt an). Tests `fehlerBeimSpeichernGibtSpeichernFrei` | Selten, aber ärgerlich |
| ✅ N4 | Login-Bremse auch je IP, Fehlversuche loggen (`LoginThrottle.kt:19`) **Erledigt (#157):** zusätzlich höchstens 20 Fehlversuche je IP; Fehlversuche mit Name und IP im Log | Heimnetz, geringe Wirkung |
| ✅ N5 | Rezeptkopf ohne feste Höhe 260 dp (`DetailBereiche.kt:96`). **Erledigt:** mindestens 260 dp, wächst mit dem Namen; Pfeil und Namensfeld liegen untereinander. Test `schrift200LangerNameImKopf`, Referenzbilder unverändert | Bei großer Schrift abgeschnitten |
| ✅ E1 | CI: doppelt laufende Tests zusammenlegen; Basis-Image und Gradle-Download pinnen **Erledigt (#160):** Unit-Tests nur in Debug, Bildvergleich im selben Lauf (CI ~3,5 min); `ubuntu-24.04`, Prüfsumme für den Wrapper, Basis-Images auf Digests mit Dependabot | Schnellere, reproduzierbare CI |
| ✅ E2 | Gradle-Deprecations (`--warning-mode all`) und die Manifest-Warnung zu `WorkManagerInitializer` (`AndroidManifest.xml:39`) beheben **Erledigt (#160), ohne Codeänderung:** `Configuration.setVisible` kommt aus AGP und verschwindet mit dessen nächstem Update; die Manifest-Warnung erscheint nur beim Unit-Test-Manifest, im App-Manifest wird der Initializer wie gewollt entfernt | Vor dem nächsten Gradle-Hauptversionswechsel |
| ✅ E4 | **CI: Release einmal starten**, nicht nur bauen: Kurztest der R8-Variante auf dem Emulator (Start, „Frei“ im Tagebuch öffnen) **Erledigt (#165):** `ReleaseStartTest` startet „Foody Vorschau“ (`benchmarkVorschau`, R8 wie im Release) auf dem Managed Device und öffnete damals „Frei“. **Seit #297** (Eintragen als eigene Seite, ADR 0021) öffnet er Eintragen und wartet auf „Scannen“ in Erfassen, das die Scan-Module vorlädt | Z1 fiel erst auf dem Handy auf – der Release-Build war grün |
| ✅ E5 | Referenzbilder (111 PNG, 36 MB) in Git LFS oder kleiner aufnehmen **Erledigt (#171):** halbe Auflösung über `FoodyBildvergleich` (`:core:testing`), 47 → 16 MB; LFS nicht nötig | Jedes Neuaufnehmen vergrößert das Repo dauerhaft; im OpenCloud-Checkout wird alles mitsynchronisiert |
| E6 | `:core:data` (6.000 Zeilen, ein Drittel der App) beobachten; bei weiterem Wachstum die Sicherung als `:core:sicherung` abtrennen | Jede Änderung dort baut alle Features neu – heute noch kein Handlungsbedarf |
| ✅ E3 | Rest der Liste „Weitere aus dem Review“ (erstes V3-Review): Kochmodus rekomponiert sekündlich, Tagesziel speichert Zwischenstände, verwaiste Fotos nach Sync, 4 A11y-Lücken (SeitenListe, Timer-Chip, Quellen-Link, Überschriften), falscher Leer-Grund bei „Leere Tage füllen“, Argon2 auf Request-Threads, Docker ohne Gradle-Cache, toter `RecordStore.lebende()` (nur noch im Test), ktlint/detekt **Erledigt bis auf ktlint/detekt (#157, #162, #163, #164);** der Linter ist jetzt E7 | Beim nächsten Anfassen der Bereiche |
| ✅ E7 | Linter für Stilfehler in der CI. **Teil 1 erledigt (#168):** ktlint 1.8.0, `./gradlew ktlintPruefen` in der CI, Regeln in `.editorconfig` (Stil wie bisher, Zeilen bis 160). **Teil 2 erledigt (#172):** Import-Reihenfolge und Leerzeilen per `ktlintKorrigieren` (~150 Dateien), dann die vier dafür abgeschalteten Regeln wieder an | Rest aus E3; Teil 2 nach dem Design-Umbau, damit der Format-Lauf nicht mit dessen Branch kollidiert |

### Nachprüfung 2026-10-31 (neu, klein)

| ID | Was | Warum |
|---|---|---|
| ✅ N6 | `KochenViewModel.fertig()`: `fertigGetippt` wird vor `gekochtMarkieren` gesetzt; wirft die Datenbank, bleibt „Fertig“ gesperrt, ohne dass etwas markiert wurde. Zusammen mit N2 beheben. **Erledigt** mit N2, Test `fehlerBeiFertigGibtFertigFrei` | Selten, dann aber ohne Ausweg bis zum Neustart |
| ✅ N7 | Server `Compactor.kt:42-58`: Änderungszeit der Fotos wird vor der Referenzabfrage gelesen; ein `/photos/missing` dazwischen verhindert das Löschen nicht. Zeit direkt vor `delete` erneut prüfen **Erledigt (#157):** Änderungszeit direkt vor dem Löschen erneut geprüft (`PhotoStore.loeschenWennAelter`) | Sehr kleines Zeitfenster; dann fehlt ein Foto dauerhaft auf dem anderen Gerät |
| ✅ N8 | `SyncSpeicher.vollabgleich`: unbenutzte Zutaten, die der Server nicht kennt (unveränderte Startzutaten nach „Zusammenführen“, alle nach „Ersetzen“), werden nach einem `410` still gelöscht **Erledigt (#161):** Datensätze ohne bekannte Revision hat der Server nie gekannt; sie bleiben lokal und ungesendet | Nur nach Wiederherstellung des Servers oder > 90 Tagen offline |
| ✅ N9 | `docs/security.md:75`: Datenbank und Sicherungs-ZIP als „keine sensiblen Daten“ eingestuft, enthalten aber das Ernährungstagebuch (Gesundheitsdaten). Einstufung korrigieren, optional Passwort für die Sicherung **Erledigt (#157):** als Gesundheitsdaten eingestuft (Restrisiken in `docs/security.md`); ein Passwort für die Sicherung bleibt optional | Sicherung liegt unverschlüsselt im Cloud-Ordner |

### Aus V3-Plan und Abnahme (R6, 2026-10-31)

Beim Archivieren von `v3-plan.md` und `v3-abnahme.md` noch offen:

| ID | Was | Wer |
|---|---|---|
| ~~V1~~ | Android-Studio-Profiler auf Handy und Tablet (Start, Scrollen, Speicher); das Baseline-Profil vom 28.10. stammt vom Emulator. Zusammen mit der Messung vor W3+W4 — **gestrichen:** kein bekanntes Leistungsproblem; nur nachholen, wenn sich etwas langsam anfühlt | 👤 |
| ✅ V2 | TalkBack-Durchlauf und Schriftgröße 200 % (dazu N5 und die A11y-Lücken aus E3). **🤖-Teil erledigt 01.11. (dieser PR):** alle Bereiche bei 200 % auf dem Emulator; behoben: Leiste verdeckte das Ende jeder Seite (`ueberLeiste`), Heute-Kopf („He-ute“), Farbwelt-Namen, „Zu-rück“ im Kochmodus, „Rezep-te“ in der Leiste. Accessibility-Baum aller Hauptbildschirme: jedes tippbare Element beschriftet und mindestens 48 dp. Ein TalkBack-Durchlauf auf dem Handy ist freiwillig: 200 % und TalkBack nutzt du nicht, beides ist „nice to have“ (01.11.) | 👤 / 🤖 |
| ✅ V3 | Abnahme „Opt-in: ohne Verbindung keine Netzwerkzugriffe“ prüfen: frisch installiert, nicht angemeldet – kein Aufruf an Server oder Open Food Facts außer auf Knopfdruck **Geprüft 31.10. im Code:** Sync nur mit eingerichtetem Konto, Open Food Facts nur nach einem Scan, Coil ohne Netzwerkmodul. Ausnahme: Die Play-Dienste laden die ML-Kit-Module, sobald ein Scan-Knopf sichtbar ist, und ML Kit meldet beim Scannen Nutzungsdaten an Google (steht jetzt in `docs/security.md`) | 🤖 |
| ✅ V4 | Abnahme „Betrieb“: Speicherlimit (512 MB) ist im Compose; nachzuweisen sind der nächtliche Lauf von `backup.sh` (Cron) und dass die Sicherung im OpenCloud-Ordner ankommt; dazu D3 und D5 **Geprüft 31.10. auf dem Server (nur lesend):** Cron 03:30 ruft `~/docker/backup/foody-backup.sh` (`backup.sh`, Integritätsprüfung, GPG, OpenCloud, 14 Stände); Läufe 29.–31.10. erfolgreich, die Dateien liegen in OpenCloud. Die Sicherungen enthalten bisher 0 Fotos – nachsehen, sobald Rezeptfotos synchronisiert sind | 👤 |
| ✅ V5 | Abnahme „Signierte Release-APK im OpenCloud-Ordner“ (`:app:apkNachOpenCloud`): ablegen und abhaken, sobald 3.0.0 dort liegt **Erledigt: `foody.apk` 3.0.0 (`de.foody.app`, versionCode 300) liegt seit dem 28.10. in OpenCloud.** | 👤 |
| ~~V6~~ | **R2-N3** Maschinenspezifisches (JAVA_HOME, ö-Pfad, Emulator) aus `CLAUDE.md` in eine nicht eingecheckte `CLAUDE.local.md`? — **entfällt:** `CLAUDE.md` enthält nichts Maschinenspezifisches mehr (nur „JDK 21+, JBR“); Pfade, Emulator und Schlüssel stehen im Gedächtnis der Sitzungen | — |

## Stufe 6 – Gesamtprüfung 2026-10-31: Best Practice und Altbestand

Bisherige Reviews (27.10. R, 28.10. R2 und Gesamt-Review W/N, 31.10. Nachprüfung) suchten Fehler und Sicherheitslücken.
Diese Prüfung schaut auf Aufbau, Wiederverwendung und Hardcoding im ganzen V3-Code (App, `:domain`, Server) und auf
Altbestand. Werkzeug: Suche über alle `src/main`-Dateien; ein Linter (ktlint/detekt, E3) würde das künftig automatisch
prüfen.

### Teil 1 – Code-Qualität

| ID | Befund | Vorschlag | Prio |
|---|---|---|---|
| ✅ Q1 | **Abstände hart kodiert:** `FoodyAbstaende` (4-dp-Raster, `FoodyFormen.kt:14`) wird nirgends benutzt; in Features und `:app` stehen 313 feste `.dp`, davon 8.dp 84×, 16.dp 78×, 12.dp 33×, 24.dp 15× | Werte des Rasters durch `FoodyAbstaende.s1…s6` ersetzen (deckt ~230 Stellen), Rest bleibt bewusst. **Erledigt:** 243 Stellen in `padding`, `spacedBy`, `PaddingValues` und `Spacer` (auch im Designsystem und `:katalog`); Größen, Ecken und andere Werte bleiben `.dp`. Bilder unverändert | mittel |
| ✅ Q2 | **Breiten mehrfach:** 840 dp (zwei Spalten/Rail) 4× als eigene Konstante (`Hauptgeruest`, `EinkaufScreen`, `KochenScreen`, `RezepteBereich`), 720 dp (Inhaltsbreite) 3× zusätzlich zu `INHALT_MAX_BREITE` im Designsystem | Eine Stelle im Designsystem (`FoodyBreiten.zweispaltig`, `.inhalt`). **Erledigt:** dazu `.zweiBereiche` (1100 dp, Woche und Einkauf); 15 eigene Konstanten weg | mittel |
| ✅ Q3 | **`STOPP_MS = 5_000L` 5× definiert**, dazu `SharingStarted.Eagerly` an 17 Stellen in 8 ViewModels | Eine gemeinsame Konstante in `:core`, `Eagerly` → `WhileSubscribed` (zusammen mit W4). **Erledigt:** `SolangeSichtbar` in `:core:designsystem`, Eintragen umgestellt. Im Folge-PR (Wunsch des Nutzers: bei offener App darf alles laufen und gespeichert bleiben, geschlossen nichts) daraus `SolangeAppOffen`: läuft, solange die App offen ist oder jemand zusieht; jetzt in allen ViewModels außer dem Kochmodus (`Eagerly`, hält den Bildschirm an). Einkauf liest die angezeigte Liste in Aktionen frisch. Der Sync plant nur bei offener App; beim Schließen geht eine wartende Änderung einmal sofort hinaus | mittel |
| ✅ Q4 | **Doppelte Hilfen:** `kcalText` 2× und **uneinheitlich** (Tagebuch „1.234 kcal“, Zutaten „1234 kcal“), `zahlText` 2× gleich (`ZutatEntwurf`, `EintragZeile`), `tagKurz` 2× mit verschiedenem Format, `neueId` 2×, Textfeld `Feld` 3× (Verbinden, Rezept-Editor, Zutat-Editor), `LoeschenFrage` 2× | Zahlen- und kcal-Texte an einer Stelle (`:core:data` bzw. `:domain`), Textfeld und Frage-Dialog ins Designsystem. **Erledigt:** `kcalText` im Designsystem (Zutaten jetzt auch „1.234 kcal“), `zahlText`/`zahlAus`, `wochentagKurz`/`datumKurz` und `neueId` in `:core:data`; `FoodyTextfeld` (3 `Feld` und 5 einfache Felder) und `FoodyFrage` (5 Rückfragen) im Designsystem | mittel |
| ✅ Q5 | **Dispatcher fest verdrahtet:** `Dispatchers.IO/Default` direkt in 14 Dateien, nur `EinkaufRepository` und `WocheRepository` nehmen einen `rechnen`-Kontext an | Hilt-Qualifier `@Rechnen`/`@EinAusgabe` und überall injizieren; macht W3 einfach und Tests schneller. **Erledigt:** Qualifier `@Rechnen` (`:core:data`, `DatenModul.rechnen`) für Rezept-, Heute-, Woche- und Einkauf-Repository und den Sync-Bereich, ohne Standardwert; Tests geben `EmptyCoroutineContext`. `@EinAusgabe` bewusst nicht: Dateizugriffe (`withContext(Dispatchers.IO)`) rechnen nichts und laufen in Tests genauso | mittel |
| ✅ Q6 | **UI-Texte im Code:** keine `strings.xml`-Texte, rund 70 `Text("…")` plus Texte als Parameter **Erledigt (#167):** ADR 0016 | Für eine deutschsprachige Ein-Nutzer-App vertretbar; als ADR festhalten statt umbauen | niedrig |
| ✅ Q7 | `:baselineprofile` setzt `compileSdk/minSdk/targetSdk` und Java 17 selbst statt über `build-logic` **Erledigt (#165):** Convention-Plugin `foody.android.test` setzt SDKs und Java wie bei den anderen Modulen | Werte aus dem Convention-Plugin nehmen | niedrig |
| ✅ Q8 | Schrift `fraunces.ttf` 312 KB (Variable Font, alle Schriftsysteme) **Erledigt (#171):** nur `wght` 600–700, übrige Achsen fest auf Standard; 360 → 118 KB, alle Zeichen bleiben | Auf Latein beschneiden (~60 KB) | niedrig |

Gut: Build-Cache, Configuration-Cache und parallele Builds an, alle Versionen im Katalog, keine festen Farben
außerhalb des Designsystems, keine `.sp` außerhalb, nur zwei feste URLs (Open Food Facts, lokaler Healthcheck),
Ressourcen schlank (381 KB), Features ohne Querverweise.

### Teil 2 – Was weg kann

**Code ohne Nutzen in der V3** (nur noch von Tests oder gar nicht benutzt; mit den Tests entfernen):

| ID | Was | Hinweis |
|---|---|---|
| ✅ R1 | `:domain`: `RecipeSort`, `IngredientCatalog.assumedAtHome`, `RecipeProfile.carbsPerServing`/`reliable`, `NutritionResult.overallCompleteness`/`missingIngredientIds`/`lineGaps`/`lineEnergyPerServingKj`, `Mahlzeit.vorschlagFuer`, `DateRange.days` | Reste der v1-Oberfläche; vor dem Löschen je Regel in `docs/domain-rules.md` prüfen (dieser PR) |
| ✅ R2 | `SyncDao.loeschenRevision`, `Einstellungsschluessel.EINKAUF_ANSICHT` | ungenutzt (dieser PR) |
| ~~R3~~ | `FoodyAbstaende` | entfällt: mit Q1 benutzt |
| ✅ R4 | B5, B7–B9 und Stufe 3 (C1–C8) | stehen oben, alle erledigt |

**Doku:**

| ID | Was | Vorschlag |
|---|---|---|
| ✅ R5 | 22 Pläne und Specs der V3-Phasen 2–6e3 (3.900 Zeilen) – alle umgesetzt, beschreiben Zwischenstände (`app3`, Platzhalter) | nach `docs/superpowers/archiv/v3/`; `architecture.md` beschreibt den Ist-Stand |
| ✅ R6 | `ToDoS/v3-plan.md` (430 Zeilen, 6 offene Punkte) und `v3-abnahme.md` (3 offen) | übernommen unter „Aus V3-Plan und Abnahme“, beide in `ToDoS/archiv/` |
| ✅ R7 | `docs/architecture.md` (451 Zeilen): Abschnitte nach Phasen benannt, Tabelle „Datenbank: Vorgeschichte“ der v1 | nach Bereichen (Modulen) gegliedert, v1-Tabelle als Anhang ans Ende; kürzen mit Stufe 3 |
| ✅ R8 | ADR 0005 (Bring!) nennt `ShoppingListExporter`, den es seit der V3 nicht mehr gibt (Teilen als Text gestrichen) | Status „abgelöst durch ADR 0011“ |
| ✅ R9 | `server/README.md`, `installation.md`: Rückweg zur v1 **Erledigt 31.10. mit C1.** | mit Stufe 3 entfernen |
| ✅ R10 | `PortionenNachtrag` (`:core:data`) samt Hilt-Bereitstellung: in der App ohne Knopf (geplant für Phase 6, nie gebaut). Re-Importe laufen über die Dublettenerkennung **Erledigt 31.10.: Knopf „Portionen nachtragen“ im Import-Blatt (#159).** | 👤 entscheidet: Knopf in den Einstellungen bauen oder entfernen (auch `RezeptImport.portionenNachtragen` in `:domain`) |

✅ **Lokal (kein Repo), erledigt mit A2 und A7:** der Checkout in `Downloads` (A7) samt `.claude\worktrees\offene-fehler` (283 MB, lose v1-Kopie vom
11.10.) und seinen geparkten Worktrees; im E:-Checkout Build-Reste `app/`, `domain/`, `sync-protocol/`, `android/app3/`.

## Stufe 7 – Repo-Durchsicht 2026-11-01: Überbleibsel

Suche über das ganze Repo (740 Dateien): jede Deklaration in `src/main` gegen alle Aufrufer, Versionskatalog gegen
alle `*.kts`, Ressourcen gegen Code und XML, Pfade in der Doku gegen die Dateien, alte Begriffe (v1, Web, `app3`,
Haushalt, Vorrat) außerhalb des Archivs, Branches, Tags und Build-Reste.

**Sauber:** kein ungenutzter Code (übrig blieben nur Hilt-Module und Test-Hilfen in `:core:testing`), kein
ungenutzter Katalog-Eintrag, alle 15 Ressourcen in Gebrauch, keine toten Pfade in der Doku (außer in alten ADRs, die
Geschichte sind). „Vorrat“ und „Haushalt“ stehen nur noch bei der bewusst behaltenen Migration 9 → 10 und ihren Tests.

| ID | Was | Wer |
|---|---|---|
| ✅ F1 | Pläne, Specs und Prüflisten der v1, v2 und Web-App gelöscht: `docs/superpowers/archiv/plans`, `…/specs` (22) und sechs Dateien in `ToDoS/archiv/` (v2-Plan und -Abnahme, Web-Plan, Optimierungsplan, Projektstruktur-Regeln, Struktur-Check), zusammen 4.800 Zeilen. Verweise in ADR 0007–0010, `architecture.md` und `CLAUDE.md` nennen den Git-Verlauf. Die V3-Archive bleiben (dieser PR) | 🤖 PR |
| ✅ F2 | Gerenderte Design-Entwürfe `docs/design/milchglas/*.png` (20 Bilder, 5,8 MB) gelöscht; #170 übernahm nur Farben, Glas und Formen, die Layouts nach Entwurf folgten mit #180–#186; den Ist-Stand zeigen die Referenzbilder. `README.md` mit den Farbwerten und `abgleich.md` bleiben (dieser PR) | 🤖 PR |
| ✅ F3 | `architecture.md`: Tabelle der v1-Schemata 1–9 aus dem Anhang (Verweis auf den Git-Verlauf, die Trigger-Regeln bleiben); `roadmap.md`: Aufräumen erledigt, jetzt KI-Hilfe (dieser PR) | 🤖 PR |
| ✅ F4 | Kommentare: `:app3` in `ScanModul.kt`, Verweis auf die v1 in `SyncKonto.kt`, „v1-Sicherungen lesen“ in `SicherungTest.kt` (seit C8 abgelehnt) (dieser PR) | 🤖 PR |
| ✅ F5 | Lokaler Build-Rest `server/build/` im E:-Checkout (alter Ort des Moduls `:server`, heute `server/start`) gelöscht; dazu der verwaiste Temp-Worktree auf `claude/plan-stufe5` samt Branch | 🤖 |
| ✅ F6 | GitHub: zehn Remote-Branches gemergter PRs (#156–#173) löschen; lokal fünf gemergte Branches (`e3-app`, `r10-portionen-nachtrag`, `server-n4-n7-e3`, `v1-rueckweg-app`, `v1-rueckweg-server`) **Erledigt 01.11.:** die Remote-Branches hatte GitHub beim Mergen schon gelöscht, die lokalen sind weg | 👤 |
| ✅ F7 | Tag `v1-server` auf GitHub und Forgejo löschen: Er ist ein Vorfahr von `v1-final`, den die Doku nennt **Erledigt 01.11.** (GitHub, Forgejo, lokal) | 👤 |
| ✅ F8 | Zwei Worktrees abgeschlossener Sitzungen („Design-Visualisierung“, #170; „Alte Dateien aufräumen“, ohne Commit): Sitzungen archivieren, die App räumt die Worktrees mit weg **Geschlossen 04.11.:** alle fünf Worktrees unter `.claude/worktrees/` geprüft, ihr Inhalt ist in `main` (#170, #177, #192/#193, #201); sie gehen beim Archivieren der Sitzungen mit weg | 👤 |
| ✅ F9 | Außerhalb des Repos, im OpenCloud-Ordner: `androidApp-debug.apk` (21.10., 40 MB, Stand v2) und `foody-vorschau.apk` (31.10.) löschen, falls nicht mehr gebraucht **Erledigt 04.11.:** beide gelöscht, nur `foody.apk` 3.4.1 bleibt | 👤 |

## Stufe 8 – Gesamtprüfung 2026-11-09 (`main` e85801e, Version 3.7.1)

Geprüft mit `./gradlew check ktlintPruefen` (1.500 Tests grün, ktlint ohne Befund, Lint 0 Fehler und 22 Warnungen) und
`:app:assembleRelease` (R8, APK 11,2 MB); gelesen vor allem das Neue seit Stufe 7: Fotoerkennung (Kotlin und C++),
BLS-Nachschlagen, Eintragen-Blatt, Widget „Scannen“, Einstellungen, dazu Build, CI und Docker. Sync und Server nur
stichprobenartig. Nicht gelaufen: Emulator-Tests, Bildvergleich, Fotoerkennung auf dem Handy.

**Ergebnis:** kein kritischer und kein wichtiger Befund. Offen sind nur Kleinigkeiten (P, im Chat N1–N5) und Ideen (O).

| ID | Was | Vorschlag | Wer |
|---|---|---|---|
| ✅ P1 | (erledigt 2026-11-28, S5) **Reste eines abgebrochenen Modell-Imports** (`ModellDateien.kt:53`): Endet der Prozess mitten im Import, bleiben `import-0.teil` und `import-1.teil` in `filesDir/modell/` liegen – bis zu 2,95 GB, in den Einstellungen nicht sichtbar, weg erst beim nächsten Import | Beim Start (oder beim ersten Lesen des Stands) alle `import-*.teil` löschen; Test, der vorher fehlschlägt | 🤖 PR |
| ✅ P2 | **Gerätewechsel** (erledigt: `data_extraction_rules.xml` sperrt das Cloud-Backup ganz und lässt beim Gerätewechsel alles außer dem Sync-Token zu) (`AndroidManifest.xml:9`, Lint `DataExtractionRules`): `allowBackup="false"` sperrt nur das Cloud-Backup. Eine Direktübertragung aufs neue Handy könnte Datenbank (mit Tagebuch) und Modell trotzdem kopieren; `docs/security.md` sagt, Daten verlassen das Gerät nur über Sicherung oder Sync | `dataExtractionRules` anlegen und dort bewusst ausschließen oder zulassen, in `security.md` festhalten. Vorher prüfen, ob das Handy diesen Weg überhaupt nutzt | 👤 entscheidet, 🤖 PR |
| ✅ P3 | (erledigt 2026-11-28, S5) **Doku hinkt der Fotoerkennung hinterher:** `docs/security.md:17` nennt beim FileProvider `cache/mahlzeit/` nicht (`kamera_pfade.xml` gibt es frei); „1,5 GB“ statt 2,95 GB in `ModellVerwaltung.kt:39` und `EinstellungenViewModel.kt:118`; `README.md:8` mit „Stand (2026-10-28)“ | nachziehen | 🤖 PR (mit P1) |
| P4 | **Worktrees:** unter `.claude/worktrees` liegen sieben von gemergten PRs (#206–#213: `bls-dichte`, `foto-4b`, `foto-text`, `makro-farben`, `portionen-gebaeck`, `scan-widget`, `widget-sichtbar`) und vier ohne Branch. `bold-poincare-7e26f0` (Widget „Foto“) ist seit #214 ebenfalls in `main`; #214 kam nach dieser Prüfung und ist nicht mitgeprüft | Sitzungen archivieren, die App räumt die Worktrees mit weg (wie F8) | 👤 |
| P5 | **Arbeiten mit Claude:** Ein Worktree hat keine `local.properties`, `JAVA_HOME` und `ANDROID_HOME` sind auf dem Rechner nicht gesetzt; die Sitzung musste beides suchen (seit dem Umzug nach `C:\Dev` war das Gedächtnis der Sitzungen leer, vgl. V6). Die Pfade stehen jetzt wieder dort | Optional: `.claude/settings.json` im Projekt mit erlaubten Gradle-Befehlen, falls nicht schon global erlaubt | 👤 |
| P6 | (geprüft 2026-11-28: Die `sleep`-Stellen sind entweder Warteschleifen mit Zeitlimit oder prüfen danach, dass *nichts mehr* passiert, und können so nicht fälschlich rot werden; `UseKtx` seit #351 weg. `SyncSpeicher.kt` am 2026-12-05 geteilt, siehe `aufraeumliste.md`) Klein: `Thread.sleep` in acht Testdateien (Nebenläufigkeit; können wackeln), `SyncSpeicher.kt` mit 803 Zeilen, 13 Lint-Hinweise `UseKtx` | Beim nächsten Anfassen der Stellen | 🤖 |

**Ideen zur Optimierung** (Einschätzung, nicht gemessen; keine davon ist nötig):

| ID | Was | Hinweis |
|---|---|---|
| O1 | Fotoerkennung: den Gerichtnamen eintragen, sobald das Modell ihn geschrieben hat, statt auf die ganze Antwort zu warten (Median 34 s). Der Name steht vorne, die Zutatenliste danach kostet die meisten der bis zu 600 Tokens | Braucht eine Rückmeldung je Token aus `foody_erkennung.cpp`; nach der Abnahme (Phase 5), wenn die Wartezeit im Alltag stört |
| O2 | Modell nach einer Erkennung kurz geladen lassen: Bei zwei Fotos hintereinander entfiele das zweite Laden | Hält rund 3,7 GB Arbeitsspeicher belegt – erst auf dem Handy messen |
| O3 | E6 ist erreicht: `:core:data` hat 6.640 Zeilen (beobachtet ab 6.250). Die Sicherung als `:core:sicherung` abtrennen | Bei 2 Minuten für den ganzen Check noch kein Muss |
| O4 | `libfoody_erkennung.so` in der CI von Hand nachbauen und mit der eingecheckten vergleichen (Restrisiko in `docs/security.md`) | Vorher klären, ob der Bau bitgenau wiederholbar ist |

**Gemessen, kein Handlungsbedarf:** `BlsDichteNachtragen` liest den BLS-Auszug bei jedem Start (24 Startzutaten mit
BLS-Herkunft bleiben ohne Dichte Kandidaten): 9 ms auf dem PC, im Hintergrund. Der Katalogfilter im Eintragen-Blatt
läuft je Tastendruck auf dem Haupt-Thread: 0,75 ms für 500 Zutaten.

## Stufe 9 – Repo-Durchsicht 2026-11-28 (`main` 4968ed1, Version 3.11.0)

Seit Stufe 8 (3.7.1) sind rund 57.000 Zeilen dazugekommen, fast alles Oberfläche: die Stile Q–V, Eintragen neu
(ADR 0021), Grauen mit zwei Gesichtern (ADR 0022). Geprüft wurden:
- `./gradlew check ktlintPruefen` lokal: grün, rund 3 Minuten. Lint hat 0 Fehler und 10 Warnungen, ktlint keinen
  Befund.
- `verifyRoborazziDebug`: alle 260 Referenzbilder werden verglichen, keins ist verwaist.
- Build, Versionskatalog, CI, Manifest, Netzwerk- und Backup-Regeln, Dependabot.
- Die aufgelösten Abhängigkeiten von `:server` und `:app`.
- Im Code gezielt: Fehlerbehandlung, Coroutines, Widgets, Start der Activity und Animationen.

Nicht gelaufen sind Emulator-Tests und ein Test am Handy.

**Wichtig**

| ID | Was | Vorschlag | Wer |
|---|---|---|---|
| ✅ S1 | (erledigt 2026-11-28: `netty-bom` 4.2.21.Final in `:server-sync`; **Server-Rebuild nötig**) **Netty im Server ist veraltet.** Ktor 3.5.0 zieht Netty `4.2.13.Final` (`:server:dependencies`, runtimeClasspath). Dependabot meldet dafür offene Lücken (kritisch: SNI-Routing; hoch: HTTP/1- und HTTP/2-Decoder, Speicherlecks), behoben ab `4.2.17.Final`. Traefik davor mildert vieles, aber der Server parst weiter HTTP/1.1. Dependabot hebt die transitive Version nicht selbst an | In `server/sync/build.gradle.kts` `platform("io.netty:netty-bom:4.2.17.Final")` (oder neuer) erzwingen, Server-Tests, Docker-Smoke-Test in der CI. Danach den Server neu bauen | 🤖 PR, 👤 Rebuild |
| ✅ S2 | (erledigt 2026-11-28: Gradle lädt das Jar, Robolectric läuft offline, siehe `docs/architecture.md` „Build“) **CI oft rot ohne Codefehler.** Robolectric lädt seine Android-Jars (`android-all-instrumented`) erst beim Testen von Maven Central (`MavenArtifactFetcher`). `setup-gradle` hält diesen Ordner nicht vor. Seit 14.11. waren 20 von 100 CI-Läufen rot, 12 davon nur deshalb, darunter `main` am 27.11. und der alte Stand von #314 | Im Job `build` `~/.m2/repository/org/robolectric` mit `actions/cache` (auf SHA festgenagelt) vorhalten, Schlüssel aus Robolectric-Version und SDK. Alternativ die Jars als Gradle-Abhängigkeit laden und `robolectric.offline=true` setzen | 🤖 PR |

**Mittel**

| ID | Was | Vorschlag | Wer |
|---|---|---|---|
| ➖ S3 | (Bewusst gelassen, Nutzer 2026-12-05: läuft alles) **Dependabot-Liste ist unübersichtlich:** rund 45 offene Warnungen. Ein Teil ist längst behoben, bleibt aber offen: `bcprov` steht auf 1.86, `logback` auf 1.5.37. Ein anderer Teil gehört nur zum Build-Werkzeug (AGP/Lint): `guava`, `wire-runtime`, `jose4j`, `jdom2`, `httpclient`, `commons-lang3`, `kotlin-gradle-plugin`. Echte Laufzeit-Lücken fallen so nicht auf | Nach S1 die Liste durchgehen. Was nicht in App oder Server landet, auf GitHub als „nicht ausgeliefert“ schließen | 👤 |
| ✅ S4 | (erledigt 2026-11-28: eigene Start-Themes `Theme.Foody` / `.Hell` / `.Dunkel`, `StartbildPassend` merkt das passende per `setSplashScreenTheme` für den nächsten Kaltstart; auf dem Emulator geprüft) **Heller Start bei dunklem Stil (unbestätigt):** Das Fenster-Theme ist `Theme.Material.Light.NoActionBar` (`AndroidManifest.xml`). Startbildschirm und Fenster bleiben hell, bis Compose den ersten Frame zeichnet. Bei Sage, Sternenkreuzer und dunklem Milchglas könnte es kurz hell aufblitzen | Am Handy beim Kaltstart ansehen. Falls ja: in `MainActivity.onCreate` vor `setContent` den Fenstergrund aus dem gespeicherten Stil setzen (`window.setBackgroundDrawable`), dazu ein DayNight-Theme | 👤 prüft, 🤖 PR |
| ✅ S5 | (erledigt 2026-11-28: `ModellVerwaltung` räumt beim Start auf, Test `resteEinesAbgebrochenenImportsVerschwindenBeimStart`; Größen, README, `security.md`) **P1 und P3 aus Stufe 8 sind weiter offen** (im Code nachgesehen). Teile eines abgebrochenen Modell-Imports werden nur im Fehlerzweig gelöscht, nicht beim Start. In `ModellVerwaltung.kt:39` und `EinstellungenViewModel.kt:136` steht noch „1,5 GB“ statt 2,95 GB. Die README hat noch den „Stand (2026-10-28)“ | Wie in Stufe 8, ein PR | 🤖 PR |
| ✅ S13 | (Updates eingespielt 2026-11-28: #355 Ktor 3.6.2, logback 1.6.8, sqlite-jdbc 3.54.1.0, Bouncy Castle 1.87; #356 Gradle 9.9.3, AGP 9.5.3, Kotlin 2.4.21, KSP 2.3.14, Serialization 1.13.0; #357 Lifecycle 2.11.1, Haze 2.1.0, Play Services, uiautomator; #358 Robolectric 4.18.1, Roborazzi 1.79.0. Ursache 2026-11-28 gefunden und behoben: Das Ruleset „Protect Main Branch“ galt für alle Branches (`~ALL`), Dependabot durfte seine Branches nicht anlegen; jetzt nur noch `~DEFAULT_BRANCH`. Google-Bibliotheken (AGP u. a.) schlägt Dependabot weiter nicht vor, weil ihm das Veröffentlichungsdatum fehlt – die von Hand prüfen. Compose-BOM 2026.11.01 → S14) **Dependabot legt keine Update-PRs an** (gefunden 2026-11-28): Der wöchentliche Gradle-Lauf meldet „created“ für 13 PRs (u. a. Ktor 3.6.1, AGP 9.5.3, Compose-BOM 2026.11.01, Robolectric 4.18.1, Gradle 9.9.2). Auf GitHub gibt es aber keinen davon, auch keinen `dependabot/*`-Branch. Der letzte echte Dependabot-PR war #37 am 2026-10-03. Alle Bibliotheken stehen also auf dem Stand von Anfang Oktober | Auf GitHub unter Insights › Dependency graph › Dependabot (bzw. Settings › Code security) die Fehlermeldung ansehen. Danach die Updates gruppenweise einspielen. Robolectric 4.18 braucht ein neues `robolectricAndroidAll` | 👤 schaut nach, 🤖 PRs |
| ✅ S14 | (erledigt 2026-11-28, #360: compileSdk 37.1, Suchfeld und StilFeld über `FeldBruecke` mit `TextFieldState`, Text bleibt beim Aufrufer; `GlasBlatt` mit `rememberBottomSheetState`; Passwort mit `OutlinedSecureTextField`; keine Vergleichsbilder geändert) **Compose 1.13 (BOM 2026.11.01, Material 3 1.5) ist ein Umbau, kein Update** (gefunden 2026-11-28): `foundation` 1.13 verlangt compileSdk **37.1** (bisher 37.0). Mit `allWarningsAsErrors` brechen außerdem veraltete APIs den Build: das wertbasierte `BasicTextField(value, onValueChange)` (`Suchfeld`, `StilFelder`, wohl weitere in den Features) und `rememberModalBottomSheetState` (`GlasBlatt`) | compileSdk 37.1 (SDK lokal und in der CI), Textfelder auf `TextFieldState` umstellen (Eingaben im `SavedStateHandle` beachten), Bottom-Sheet auf `rememberBottomSheetState`; Vergleichsbilder prüfen. Eigener PR | 🤖 |

**Klein** (beim nächsten Anfassen)

| ID | Was | Vorschlag |
|---|---|---|
| ✅ S6 | (erledigt 2026-11-28) `imHintergrund` (`WidgetDaten.kt`) gibt den Empfänger per `goAsync` erst nach der Arbeit frei, ohne Zeitlimit. Android lässt einem Empfänger etwa 10 s | `withTimeout(9_000)` um `arbeit()` |
| ✅ S7 | (erledigt 2026-11-28, #350: einmal je `FoodyTheme`, neu bei jedem Wechsel des Lebenszyklus) `animationenErlaubt()` fragt `Settings.Global` bei jeder Recomposition ab. Es gibt 15 Aufrufe, einige in Szenen mit Endlos-Animation | Einmal in `FoodyTheme` lesen und als CompositionLocal weitergeben, oder `remember` |
| ✅ S8 | (erledigt 2026-11-28, #351: Lint 0 Befunde; `FoodyTextfeld` und `Oben` begründet unterdrückt) Lint-Warnungen: 7 zu Modifier-Konventionen (`FoodyTextfeld`, `ListeBereiche`, `RezepteStile`, `StilFelder`, `WocheAnime`), 1 `ComposableNaming` (`StilBausteine.kt:97`), 2 im Katalog-Manifest, 1 zur ABI für ChromeOS (für Foody bedeutungslos) | Beheben, die ChromeOS-Prüfung in der Lint-Konfiguration abschalten |
| ✅ S9 | (erledigt 2026-11-28, #352: `EintragenViewModel` und `StartdatenLader`; Composables reichen „jetzt“ schon als Parameter weiter) Uhrzeit nicht überall eingespeist: 15 direkte `now()`-Aufrufe, etwa `LocalTime.now()` als Standardwert in `EintragenViewModel.oeffnen`, während `EinstellungenViewModel` eine `Clock` bekommt | Beim Anfassen auf die eingespeiste `Clock` umstellen |
| ✅ S10 | (erledigt 2026-11-28, #351) Versionskatalog: `play-services-*` und `androidx-test-core` haben feste Versionen in `[libraries]` statt in `[versions]`. Der Kommentar „Geprüft … (2026-10)“ ist veraltet | In `[versions]` ziehen |
| ✅ S11 | (Zeile auf dem Rechner gelöscht 2026-12-05) Gradle: Die Warnung zu `by creating` (fällt mit Gradle 10 weg) kommt aus einem Plugin, nicht aus eigenen Skripten. `android.overridePathCheck=true` in `~/.gradle/gradle.properties` braucht der Checkout seit dem Umzug nach `C:\Dev` nicht mehr | Plugins aktuell halten; die Zeile auf dem Rechner löschen (👤) |
| ✅ S12 | (2026-12-05: „Automatically delete head branches“ war schon an, auf GitHub liegen nur noch Branches offener PRs; 27 gemergte lokale Branches gelöscht, `git gc`, keine `tmp_obj`-Reste mehr) Repo: 98 gemergte Branches liegen noch auf GitHub. Das Pack ist 147 MiB groß, vor allem durch den Verlauf der Referenzbilder. Im Hauptcheckout liegen `tmp_obj`-Reste | Auf GitHub „Automatically delete head branches“ einschalten, alte Branches löschen, `git gc` im Hauptcheckout (👤) |
| — | Weiter aus Stufe 8, P6: `Thread.sleep` in 8 Testdateien, `SyncSpeicher.kt` mit 803 Zeilen; dazu jetzt `EintragenViewModel.kt` mit 682 Zeilen | Beim Anfassen |

**Geprüft, in Ordnung**
- Modulgrenzen eingehalten: Kein Feature kennt ein anderes, `:core` hängt nur nach unten ab, `:core:testing` nur in
  Tests.
- Kein `runBlocking`, `GlobalScope` oder `printStackTrace`, kein destruktiver Room-Fallback, keine Abfragen auf dem
  Haupt-Thread.
- Wo `Exception` gefangen wird, geht `CancellationException` vorher weiter, oder der Block läuft bewusst
  `NonCancellable`.
- Flows durchgängig mit `collectAsStateWithLifecycle` (60 Stellen, kein `collectAsState`).
- Endlos-Animationen stehen still, wenn Animationen systemweit aus sind.
- Sicherheit:
  - nur HTTPS, die eigene CA gilt nur für `foody.homeserver.lan`;
  - kein Cloud-Backup, beim Gerätewechsel ohne Sync-Token;
  - Argon2id im Server;
  - CI-Actions auf Commits festgenagelt, `permissions: contents: read`.
- Kaum doppelter Code in den Stilen: Die Logik ist gemeinsam, je Stil ändert sich nur die Darstellung. Die festen
  dp-Werte stehen fast nur in den Szenen, die bewusst den Entwürfen folgen.
- `allWarningsAsErrors`, Java-17-Bytecode und SDK-Stände sind zentral in `build-logic` gesetzt; Konfigurations-Cache
  und Build-Cache sind an.

## Empfohlene Reihenfolge

1. **Diese Woche:** ✅ Doku-PR B1–B4 (#140), ✅ Z1 (#139), A3/A4 größtenteils erledigt. ✅ B7–B9, R1–R2 (B5 entfällt),
   ✅ Doku-PR R5–R8 (#143).
2. **Danach:** W1 und W2 (je ein PR), dann W3+W4 zusammen mit Q3 und Q5 (gleiche Stellen), mit Messung vorher/nachher.
   ✅ Q1, Q2 und Q4 als ein Designsystem-PR (Bilder blieben gleich).
3. ✅ **Server, ein Rebuild für alles:** D1–D5 zusammen (mit N1). Server läuft seit 2026-10-31 auf #154 (Migration 3, Sicherung `vor-migration-3-2026-10-31-1959.db`).
4. ✅ **Vorgezogen auf 31.10./01.11.:** Stufe 3 C1–C8 (#156, #158, #166), Stufe 5 bis auf E6 (beobachten). Nach dem
   Design-Umbau (#170) folgten E5 und Q8 (#171) und E7 Teil 2 (Format-Lauf).
5. Danach: Fotoerkennung (ADR 0017) und BLS (ADR 0018) in 3.4.1; die KI-Hilfe über den Server ist gestrichen (ADR 0019).
6. ✅ Stufe 9 (Code): S2, S1, S5 + S6, S7, S8 + S10, S9 am 2026-11-28. Ursprüngliche Reihenfolge: zuerst S2 (CI zuverlässig), dann S1 (Netty, mit Server-Rebuild), dann P1 und P3 zusammen mit S6. S4 erst
   nach dem Blick aufs Handy.

**Geschätzter Gewinn (geschätzt, nicht gemessen):** ~45 Doku-Dateien aus dem Suchpfad neuer Sessions, ~300 Zeilen
Server- und ~60 Zeilen App-Code weniger, 3 Katalog-Einträge und 8 Schemadateien weniger, 16 Branches und 4
Worktrees weg, ein Checkout statt zwei.
