package de.foody.feature.kochen.stil

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.roemisch
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.grauen.GrauenSeite
import de.foody.core.designsystem.stil.grauen.umblaettern
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.feature.kochen.KochAktionen
import de.foody.feature.kochen.KochStil
import de.foody.feature.kochen.KochZustand
import de.foody.feature.kochen.TimerBoegen
import de.foody.feature.kochen.timer.LaufenderTimer

/** Der Kochmodus des gewählten ruhenden Stils: die Sage, einer der Stile R–V in Immersiv oder `null` (Milchglas). */
@Composable
internal fun kochStil(): KochStil? {
    val werte = FoodyTheme.stil
    if (werte.szene(FoodyStil.SAGE)) return SageKoch
    val stil = KochSzene.aktuell() ?: return null
    val inszeniert = werte.inszeniert
    return remember(stil, inszeniert) { SzenenKoch(stil, kochArt(stil, inszeniert), inszeniert) }
}

private object SageKoch : KochStil {
    @Composable
    override fun Kopf(z: KochZustand.Da, seite: Int, onSchliessen: () -> Unit) = KochKopfSage(z, seite, onSchliessen)

    @Composable
    override fun Seite(pager: PagerState, seite: Int, z: KochZustand.Da, a: KochAktionen) = SeitenRahmen(pager, seite, buch = false) {
        val schritt = z.schritt(seite)
        if (schritt == null) {
            BereitlegenSage(z, a)
        } else {
            SchrittSage(schritt, seite + if (z.hatBereitlegen) 0 else 1, z.schritte.size, z.abgehakt, a, z.schritt(seite + 1)?.text)
        }
    }

    @Composable
    override fun Knoepfe(seite: Int, seitenzahl: Int, onSeite: (Int) -> Unit, onFertig: () -> Unit) =
        KochKnoepfeSage(seite, seitenzahl, onSeite, onFertig)
}

/** Die Stile R–V; Grauen in Immersiv als Buch, in dem jeder Schritt ein Blatt ist (Runde 2 G2), Kreuzer mit Timer-Bögen. */
private class SzenenKoch(private val stil: FoodyStil, private val art: KochArt, inszeniert: Boolean) : KochStil {
    private val buch = stil == FoodyStil.GRAUEN && inszeniert

    @Composable
    override fun Kopf(z: KochZustand.Da, seite: Int, onSchliessen: () -> Unit) = KochKopfStil(art, z, seite, onSchliessen)

    @Composable
    override fun Seite(pager: PagerState, seite: Int, z: KochZustand.Da, a: KochAktionen) = SeitenRahmen(pager, seite, buch) {
        val schritt = z.schritt(seite)
        val nummer = seite + if (z.hatBereitlegen) 0 else 1
        val inhalt = @Composable {
            if (schritt == null) {
                BereitlegenStil(art, z, a)
            } else {
                SchrittStil(art, schritt, nummer, z.schritte.size, z.abgehakt, a, z.schritt(seite + 1)?.text)
            }
        }
        if (buch) GrauenSeite(null, roemisch(seite + 1), eselsohr = seite < pager.pageCount - 1) { inhalt() } else inhalt()
    }

    @Composable
    override fun Knoepfe(seite: Int, seitenzahl: Int, onSeite: (Int) -> Unit, onFertig: () -> Unit) =
        KochKnoepfeStil(art, seite, seitenzahl, onSeite, onFertig)

    @Composable
    override fun Timer(timer: List<LaufenderTimer>, rezeptId: String?, jetzt: Long, onEntfernen: (String) -> Unit): Boolean {
        if (stil != FoodyStil.KREUZER) return false
        TimerBoegen(timer, rezeptId, jetzt, onEntfernen)
        return true
    }
}

@Composable
private fun SeitenRahmen(pager: PagerState, seite: Int, buch: Boolean, inhalt: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().then(if (buch) Modifier.umblaettern(pager, seite) else Modifier).verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = FoodyAbstaende.s3),
    content = inhalt,
)
