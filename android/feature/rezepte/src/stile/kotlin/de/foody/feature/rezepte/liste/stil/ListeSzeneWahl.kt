package de.foody.feature.rezepte.liste.stil

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.feature.rezepte.liste.ListeFilter
import de.foody.feature.rezepte.liste.ListeSzene
import de.foody.feature.rezepte.liste.ListeZustand

/** Die Szene der Rezeptliste: das Grimoire der Sage, eine der Szenen R–V oder `null` (Milchglas, Ruhig). */
@Composable
internal fun listeSzene(): ListeSzene? {
    val stil = if (FoodyTheme.stil.szene(FoodyStil.SAGE)) FoodyStil.SAGE else RezepteSzene.aktuell() ?: return null
    return remember(stil) { StilListe(stil) }
}

private class StilListe(private val stil: FoodyStil) : ListeSzene {
    @Composable
    override fun Zeigen(
        z: ListeZustand,
        aendern: ((ListeFilter) -> ListeFilter) -> Unit,
        zuruecksetzen: () -> Unit,
        onOeffnen: (String) -> Unit,
        onNeu: () -> Unit,
        offen: String?,
        nebenDetail: Boolean,
        onWoche: (String) -> Unit,
    ) {
        if (stil == FoodyStil.SAGE) {
            RezepteSage(z, aendern, zuruecksetzen, onOeffnen, onNeu, onWoche)
        } else {
            RezepteStil(stil, z, aendern, zuruecksetzen, onOeffnen, onNeu, offen = offen, nebenDetail = nebenDetail, onWoche = onWoche)
        }
    }
}
