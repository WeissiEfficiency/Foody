package de.foody.app.navigation

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Das Blättern zwischen den Hauptseiten in einem ruhenden Stil (ADR 0025): Bühne hinter den Seiten, Wechsel der Seite
 * und Klang danach. Die Umsetzung liegt in `src/stile/` und wird nur mit `-Pfoody.stile` gebaut; sonst liefert
 * `seitenStil()` immer `null`, und die Seiten wechseln wie in Milchglas.
 */
internal interface SeitenStil {
    /** Hinter allen Seiten, etwa die Wand des Wandteppichs. */
    @Composable
    fun buehne(pager: PagerState): Modifier

    /** Die Seite [seite] mit ihrem Wechsel. */
    @Composable
    fun Seite(pager: PagerState, seite: Int, inhalt: @Composable () -> Unit)

    /** Die Seite [seite] liegt nach dem Wischen (Edo: die Shamisen, falls eingeschaltet). */
    fun geblaettert(seite: Int) = Unit
}
