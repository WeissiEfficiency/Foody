package de.foody.core.designsystem.komponenten

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.random.Random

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

/**
 * Uhr in Sekunden für Übergänge, die unterwegs von selbst weiterleben (der Nebel im Ominösen wabert, die Kerzen im
 * Alten Geschmack flackern), auch wenn der Finger stillsteht. Sie läuft nur, solange [unterwegs] gilt, als endlose
 * Animation, auf die Tests nicht warten; bei „Animationen entfernen“ steht sie. Gelesen wird sie erst beim Zeichnen.
 */
@Composable
fun wischUhr(unterwegs: Boolean): FloatState {
    val zeit = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(unterwegs) {
        if (!unterwegs || coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        while (true) withInfiniteAnimationFrameNanos { zeit.floatValue = (it / 1_000_000L % 100_000L) / 1000f }
    }
    return zeit
}

/**
 * Wählt die Art des nächsten Wechsels aus [arten] (Anime, Edo): neu, sobald die Seiten aus der Ruhe kommen, und fest,
 * solange gewischt wird. Zufällig aus [zufall], aber nach zweimal derselben Art kommt eine andere.
 */
class WechselWahl<T>(private val arten: List<T>, private val zufall: Random) {
    private var aktuell = arten.random(zufall)
    private var gleiche = 0
    private var inRuhe = true

    /** Die Art für den Stand [unterwegs]; beim Übergang von Ruhe zu unterwegs wird neu gewählt. */
    fun naechster(unterwegs: Boolean): T {
        if (unterwegs && inRuhe) {
            val neu = if (gleiche >= 2) arten.first { it != aktuell } else arten.random(zufall)
            gleiche = if (neu == aktuell) gleiche + 1 else 1
            aktuell = neu
        }
        inRuhe = !unterwegs
        return aktuell
    }
}

/** Die Art des laufenden Wechsels zwischen den Seiten des [pager]s, je Wechsel zufällig aus [arten] ([WechselWahl]). */
@Composable
fun <T> rememberWechselArt(pager: PagerState, arten: List<T>, zufall: Random = Random.Default): State<T> {
    val wahl = remember { WechselWahl(arten, zufall) }
    val art = remember { mutableStateOf(wahl.naechster(unterwegs = false)) }
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPageOffsetFraction != 0f }.collect { art.value = wahl.naechster(it) }
    }
    return art
}
