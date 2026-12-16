# Status Foody V4

Stand: 16.12.2026. Konzepte und Abhaklisten: `C:\Dev\Ernährung und Fitness Planung` (bewusst außerhalb des Repos).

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
  - Zucker-Richtwert zählt weiter allen Zucker; Fruchtzucker ausnehmen wird geprüft (V20).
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

## Offen

- **Etappe 2 – Aufräumen** (Schritt 2), Rest: A7 → A3+A5 → A6+A11, in kleinen PRs gegen `main`. Gelöscht wird
  jeweils erst nach deiner Freigabe des Pakets.
- **12 Sicherheitswarnungen von GitHub (Dependabot)** sind offen, darunter eine kritische. Alle stecken nur in Werkzeugen
  zum Bauen und Prüfen, nicht in der App oder im Server; behoben werden sie mit A20–A23 (Kann).
- **Nicht geprüft:**
  - Release-Build
  - Docker-Image
  - Genauigkeit der Teller-Fotoerkennung
  - Verhalten am echten Gerät
  - Android 17

## Nächste Session startet mit

1. Etappe 2 mit A7 fortsetzen (ADRs bereinigen), dann A3+A5 und A6+A11.
2. Abnahme von Schritt 2: Repo-Struktur-Check ohne Rot, `CLAUDE.md` für V4 neu geschrieben.
