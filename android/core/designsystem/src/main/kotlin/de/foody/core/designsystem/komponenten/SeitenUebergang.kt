package de.foody.core.designsystem.komponenten

import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Wie weit [seite] gerade aus der Mitte gewischt ist: 0 = ganz zu sehen, 1 = eine volle Seite daneben; negativ links,
 * positiv rechts. Folgt dem Finger ([PagerState.currentPageOffsetFraction]).
 */
fun PagerState.versatz(seite: Int): Float = (currentPage - seite) + currentPageOffsetFraction

/**
 * Übergang zwischen den Hauptseiten (ADR 0023). Vorerst für alle Stile der von Milchglas: Die Seiten gleiten
 * nebeneinander, die gehende verschwimmt zum Rand hin leicht und wird etwas blasser. Die Stile bekommen ihre eigenen
 * Übergänge in den folgenden Schritten des Plans.
 */
fun Modifier.seitenUebergang(pager: PagerState, seite: Int): Modifier = graphicsLayer {
    val weg = abs(pager.versatz(seite)).coerceIn(0f, 1f)
    alpha = 1f - 0.25f * weg
    val unschaerfe = 10.dp.toPx() * weg
    renderEffect = if (unschaerfe > 0.5f) BlurEffect(unschaerfe, unschaerfe, TileMode.Decal) else null
}
