package de.foody.feature.rezepte.detail.stil

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.feature.rezepte.detail.DetailAktionen
import de.foody.feature.rezepte.detail.DetailSzene
import de.foody.feature.rezepte.detail.DetailZustand

/** Die Szene des Rezepts: die Sage, eine der Szenen R–V oder `null` (Milchglas, Ruhig). */
@Composable
internal fun detailSzene(): DetailSzene? {
    val stil = if (FoodyTheme.stil.szene(FoodyStil.SAGE)) FoodyStil.SAGE else RezeptSzene.aktuell() ?: return null
    return remember(stil) { StilDetail(stil) }
}

private class StilDetail(private val stil: FoodyStil) : DetailSzene {
    @Composable
    override fun Zeigen(z: DetailZustand.Da, a: DetailAktionen) = if (stil == FoodyStil.SAGE) RezeptSage(z, a) else RezeptStil(stil, z, a)
}
