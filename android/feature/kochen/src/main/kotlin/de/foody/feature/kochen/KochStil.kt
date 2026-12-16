package de.foody.feature.kochen

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import de.foody.feature.kochen.timer.LaufenderTimer

/**
 * Kochmodus in einem ruhenden Stil (ADR 0025). Die Umsetzungen liegen in `src/stile/` und werden nur mit
 * `-Pfoody.stile` gebaut; sonst liefert `kochStil()` immer `null`, und der Kochmodus zeigt Milchglas.
 */
internal interface KochStil {
    /** Kopf über dem Pager: Schließen, Überzeile, Rezept, Segmente. */
    @Composable
    fun Kopf(z: KochZustand.Da, seite: Int, onSchliessen: () -> Unit)

    /** Eine Seite im Pager (Bereitlegen oder ein Schritt) samt Rand und Scrollen. */
    @Composable
    fun Seite(pager: PagerState, seite: Int, z: KochZustand.Da, a: KochAktionen)

    /** Zurück und Weiter bzw. Fertig unter dem Pager. */
    @Composable
    fun Knoepfe(seite: Int, seitenzahl: Int, onSeite: (Int) -> Unit, onFertig: () -> Unit)

    /** Laufende Timer in der Art des Stils; `false`, wenn der Stil die normale Leiste nimmt. */
    @Composable
    fun Timer(timer: List<LaufenderTimer>, rezeptId: String?, jetzt: Long, onEntfernen: (String) -> Unit): Boolean = false
}
