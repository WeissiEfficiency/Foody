package de.foody.app

import de.foody.core.data.Darstellung
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante

/**
 * Ob der nächste Kaltstart dunkel beginnt (S4): Stile haben einen festen Grund, Milchglas mit fester Darstellung auch;
 * `null` heißt, Milchglas folgt dem System – dann gilt `Theme.Foody` aus dem Manifest mit seiner Nachtvariante.
 * Umgesetzt von [StartbildPassend].
 */
internal fun startDunkel(stil: FoodyStil, variante: StilVariante, d: Darstellung): Boolean? =
    if (stil == FoodyStil.MILCHGLAS && d == Darstellung.SYSTEM) null else stil.dunkel(variante, d == Darstellung.DUNKEL)
