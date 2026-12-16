package de.foody.feature.einkauf.stil

import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import de.foody.core.data.einkauf.EinkaufsAnsicht
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.feature.einkauf.Blatt
import de.foody.feature.einkauf.EinkaufStil
import de.foody.feature.einkauf.ListenSeite
import de.foody.feature.einkauf.PillenAussehen

/** Der Einkauf des gewählten ruhenden Stils; `null` bei Milchglas. */
@Composable
internal fun einkaufStil(): EinkaufStil? {
    val werte = FoodyTheme.stil
    if (werte.stil == FoodyStil.MILCHGLAS) return null
    val szene = EinkaufSzene.aktuell()
    return remember(szene, werte.inszeniert) { StilEinkauf(szene, werte.inszeniert) }
}

/** [szene]: der Stil, dessen Szene der Einkauf zeigt (Sage „Der Händler“, R–V); `null` = die normale Ansicht. */
private class StilEinkauf(private val szene: FoodyStil?, private val inszeniert: Boolean) : EinkaufStil {
    override val hatSzene: Boolean get() = szene != null

    override val pillen: PillenAussehen? get() = when (szene) {
        FoodyStil.SAGE -> sagePillen
        FoodyStil.ANIME -> animePillen
        FoodyStil.EDO -> edoPillen
        FoodyStil.BAYRISCH -> bayrischPillen
        FoodyStil.GRAUEN -> grauenPillen
        FoodyStil.KREUZER -> kreuzerPillen
        FoodyStil.MILCHGLAS, null -> null
    }

    override fun kopf(raster: LazyGridScope, ansicht: EinkaufsAnsicht?, onListen: () -> Unit) = when (szene) {
        FoodyStil.SAGE -> raster.haendlerKopf(ansicht, onListen)
        FoodyStil.ANIME -> raster.animeKopf(ansicht, onListen)
        FoodyStil.EDO -> raster.edoKopf(ansicht, onListen)
        FoodyStil.BAYRISCH -> raster.bayrischKopf(ansicht, onListen)
        FoodyStil.GRAUEN -> raster.grauenKopf(ansicht, onListen)
        FoodyStil.KREUZER -> raster.kreuzerKopf(ansicht, onListen)
        FoodyStil.MILCHGLAS, null -> Unit
    }

    override fun posten(raster: LazyGridScope, ansicht: EinkaufsAnsicht?, onUmschalten: (String, Boolean) -> Unit, onDetails: (String) -> Unit) =
        when (szene) {
            FoodyStil.SAGE -> raster.haendlerPosten(ansicht, inszeniert, onUmschalten, onDetails)
            FoodyStil.ANIME -> raster.animePosten(ansicht, onUmschalten, onDetails)
            FoodyStil.EDO -> raster.edoPosten(ansicht, onUmschalten, onDetails)
            FoodyStil.BAYRISCH -> raster.bayrischPosten(ansicht, onUmschalten, onDetails)
            FoodyStil.GRAUEN -> raster.grauenPosten(ansicht, onUmschalten, onDetails)
            FoodyStil.KREUZER -> raster.kreuzerPosten(ansicht, onUmschalten, onDetails)
            FoodyStil.MILCHGLAS, null -> Unit
        }

    @Composable
    override fun Listen(
        blatt: Blatt,
        mitZeitraum: Boolean,
        onReiter: (Blatt) -> Unit,
        onZurueck: () -> Unit,
        onLoeschen: (() -> Unit)?,
        inhalt: @Composable () -> Unit,
    ) = ListenSeite(blatt, mitZeitraum, onReiter, onZurueck, onLoeschen, inhalt)
}
