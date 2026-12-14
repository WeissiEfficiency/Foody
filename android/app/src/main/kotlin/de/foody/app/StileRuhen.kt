package de.foody.app

import de.foody.core.data.DarstellungSpeicher
import de.foody.core.designsystem.stil.FoodyStil

/**
 * Die übrigen Stile ruhen (ADR 0024): Ist ein Stil gespeichert, der nicht mehr zur Wahl steht ([FoodyStil.Waehlbar]),
 * wird er Milchglas. App, Widgets und Einstellungen lesen danach nur noch Milchglas; Variante und Akzent bleiben
 * gespeichert und gelten bei Milchglas nicht. Nichts gewählt bleibt nichts gewählt.
 */
internal fun ruhendeStileAus(darstellung: DarstellungSpeicher) {
    val gespeichert = darstellung.stilAktuell().stil ?: return
    if (FoodyStil.ausName(gespeichert) !in FoodyStil.Waehlbar) darstellung.stilSetzen(FoodyStil.Standard.name)
}
