# Status Foody V4

Stand: 15.12.2026. Konzepte und Abhaklisten: `C:\Dev\Ernährung und Fitness Planung` (bewusst außerhalb des Repos).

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

## Offen

- **Freigabe für das Aufräumen** (Schritt 2): Gelöscht wird erst nach deinem OK.
- **12 Sicherheitswarnungen von GitHub (Dependabot)** sind offen, darunter eine kritische. Alle stecken nur in Werkzeugen
  zum Bauen und Prüfen, nicht in der App oder im Server; behoben werden sie mit A20–A23 (Kann).
- **Prüfbericht, Status und Struktur-Check sind noch nicht committet.** Sie liegen nur im Worktree
  `foody-v4-bestandsaufnahme-d65836` (Branch `Weissi/foody-v4-bestandsaufnahme-d65836`). Bis sie per PR in `main`
  sind, muss die nächste Session dort weiterarbeiten.
- **Nicht geprüft:**
  - Release-Build
  - Docker-Image
  - Genauigkeit der Teller-Fotoerkennung
  - Verhalten am echten Gerät
  - Android 17

## Nächste Session startet mit

1. Prüfbericht und Status per PR nach `main` bringen, falls das nicht schon geschehen ist.
2. **Schritt 2 – Aufräumen**, beginnend mit **A1**: Git-Tag `v3-final` und Sicherung der echten Foody-Daten. Danach
   A2–A10 und A13 der Reihe nach, in kleinen PRs gegen `main`. Gelöscht wird jeweils nach deiner Freigabe.
3. Abnahme von Schritt 2: Repo-Struktur-Check ohne Rot, `CLAUDE.md` für V4 neu geschrieben.
