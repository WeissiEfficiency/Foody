package de.foody.feature.heute.stil

import androidx.compose.runtime.Composable
import de.foody.core.designsystem.komponenten.Zuckerstand
import de.foody.core.designsystem.komponenten.Zuckerzeile
import de.foody.core.designsystem.stil.FoodyStil

/** Die Zuckerzeile des Stils [stil] wie auf Heute, für die Tagesbilanz im Tagebuch. */
@Composable
internal fun ZuckerSzene(stil: FoodyStil, z: Zuckerstand) = when (stil) {
    FoodyStil.MILCHGLAS -> Zuckerzeile(z)
    FoodyStil.SAGE -> ZuckerSage(z)
    FoodyStil.ANIME -> ZuckerWuerfel(z)
    FoodyStil.EDO -> ZuckerEdo(z)
    FoodyStil.BAYRISCH -> ZuckerBayrisch(z)
    FoodyStil.GRAUEN -> ZuckerGrauen(z)
    FoodyStil.KREUZER -> ZuckerKreuzer(z)
}
