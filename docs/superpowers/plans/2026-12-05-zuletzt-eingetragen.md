# „Zuletzt“ beim Eintragen – Plan

Entwurf: `docs/superpowers/specs/2026-12-05-zuletzt-eingetragen-design.md`. Ein PR gegen `main` mit Auto-Merge; keine
Room-Migration, kein Server-Rebuild.

## Schritte

1. ✅ Daten: `TagebuchDao.juengste`, `TagebuchRepository.juengste`, `zuletzt(...)` mit `ZuletztTest` und
   `TagebuchRepositoryTest.juengsteNachAnlegen`.
2. ✅ ViewModel: `EintragenZustand.zuletzt` (nur ohne Suchtext), `zuletztWaehlen` für Rezept, Zutat und Frei,
   `EintragenZuletztTest` (Liste, Nebenzeile, Übernahme, Prozessende).
3. ✅ Erfassen: Abschnitt „Zuletzt“ mit den Treffer-Zeilen des Stils; Bilder `eintragen_<stil>_erfassen_zuletzt`.
4. ✅ Doku: Regel 38 (`docs/domain-rules.md`), `docs/architecture.md` (Erfassen), `ToDoS/aufraeumliste.md`.

## Ergebnis

Gebaut am 2026-12-05. Auf dem Gerät noch nicht ausprobiert; kommt mit dem nächsten Build.
