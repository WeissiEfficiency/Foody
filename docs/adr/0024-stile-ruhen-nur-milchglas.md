# ADR 0024: Die Stile ruhen, nur Milchglas

Status: angenommen (2026-12-14). Setzt ADR 0020 (wählbare Stile) und ADR 0022 (Grauen) aus, ohne sie aufzuheben.
Seit ADR 0025 (2026-12-16) wird der Code der Stile nur noch mit `-Pfoody.stile` gebaut und getestet.

**Kontext:** Neben Milchglas gibt es sechs Stile (Alter Geschmack, Anime, Edo, Bayrisch, Kosmisches Grauen,
Sternenkreuzer), jeder mit eigenen Übergängen beim Seitenwechsel. Nach 3.13.1 läuft Milchglas im Alltag sauber, in den
anderen Stilen hakelt es noch. Als Nächstes soll Foody mit anderen Apps zusammenarbeiten; dafür ist eine solide
Grundlage in einem Design wichtiger als sieben Designs, die alle gepflegt und geprüft werden müssen.

**Entscheidung:**
- **Nur Milchglas steht zur Wahl** (`FoodyStil.Waehlbar`). Einstellungen › Darstellung zeigt keine Stilwahl mehr, nur
  Farbwelt und Modus.
- **Ein gespeicherter ruhender Stil wird beim Start Milchglas** (`ruhendeStileAus` in `FoodyApp`); App, Widgets und
  Einstellungen sehen danach nur noch Milchglas.
- **Der Code bleibt.** Stile, Übergänge, Widget-Aussehen und ihre Tests bleiben im Repo und laufen weiter mit; nur die
  Kachel-Tests der Stilwahl sind ausgesetzt (`@Ignore`), weil es mit einem Stil nichts zu wählen gibt. Neue Arbeit
  zielt nur auf Milchglas; die ruhenden Stile müssen bei neuen Bildschirmen nicht mitgezogen werden.
- **Wiederaufnehmen** entscheidet der Nutzer ausdrücklich. Dann: mit `-Pfoody.stile` bauen und die Brüche beheben (ADR 0025), Stil in `FoodyStil.Waehlbar` eintragen, die Kachel-Tests
  wieder einschalten, `STILE` im Baseline-Profil füllen, Hakeln beim Seitenwechsel prüfen und Lücken neuer Bildschirme
  im Stil nachziehen.

**Verworfen:**
- *Stile löschen:* Der Nutzer will sie später wieder aufnehmen; der Code ist fertig und getestet.
- *Nur die Auswahl verstecken, gespeicherten Stil lassen:* Wer schon einen anderen Stil gewählt hat, käme nicht mehr
  zurück zu Milchglas.

**Folgen:** Wer einen ruhenden Stil gewählt hatte, sieht nach dem Update Milchglas mit der zuletzt gewählten Farbwelt.
Variante und Akzent bleiben gespeichert. Kein Server-Rebuild.
