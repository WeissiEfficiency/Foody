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
 * Dauer eines Seitenwechsels der Hauptseiten in ms, nach Kapitel-Tipp wie nach dem Loslassen beim Wischen (Wunsch des
 * Nutzers 2026-12-05: gut eine Sekunde; die Federung von Compose brauchte eine knappe halbe). Alle Übergänge der Stile
 * folgen dem Stand des Pagers und werden damit gleich langsamer.
 */
const val SEITENWECHSEL_MS = 1200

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
 * Ob eine Seite, die beim Wechsel liegen bleibt (Edo, Bayrisch), beim [versatz] zu sehen ist: bis zur Mitte des Wegs
 * die alte (die linke, Versatz 0 bis unter ½), ab der Mitte die neue (die rechte, Versatz −½ bis 0). Dazwischen deckt
 * der Übergang alles zu.
 */
fun liegtSichtbar(versatz: Float): Boolean = versatz >= -0.5f && versatz < 0.5f

/**
 * Seite [seite] des [pager]s gleitet nicht, sondern bleibt liegen und ist nur zu sehen, solange [liegtSichtbar] gilt.
 * Was sie dabei zudeckt, malt der Stil über den Pager (etwa die Fensterläden im Bayrischen).
 */
fun Modifier.seiteLiegt(pager: PagerState, seite: Int): Modifier = graphicsLayer {
    val versatz = pager.versatz(seite)
    if (versatz == 0f || abs(versatz) >= 1f) return@graphicsLayer
    translationX = versatz * size.width
    if (!liegtSichtbar(versatz)) alpha = 0f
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
 * Wählt die Art des nächsten Wechsels aus [arten] (Anime, Edo, Kreuzer): neu, sobald die Seiten aus der Ruhe kommen,
 * und fest, solange gewischt wird. Zufällig aus [zufall] nach dem [gewicht] je Art (Kreuzer: meist der Warpsprung),
 * aber nach zweimal derselben Art kommt eine andere.
 */
class WechselWahl<T>(private val arten: List<T>, private val zufall: Random, private val gewicht: (T) -> Int = { 1 }) {
    private var aktuell = ziehen(arten)
    private var gleiche = 0
    private var inRuhe = true

    /** Die Art für den Stand [unterwegs]; beim Übergang von Ruhe zu unterwegs wird neu gewählt. */
    fun naechster(unterwegs: Boolean): T {
        if (unterwegs && inRuhe) {
            val neu = if (gleiche >= 2) ziehen(arten.filter { it != aktuell }) else ziehen(arten)
            gleiche = if (neu == aktuell) gleiche + 1 else 1
            aktuell = neu
        }
        inRuhe = !unterwegs
        return aktuell
    }

    /** Eine Art aus [aus] nach ihrem Gewicht; bleibt nur eine, ohne den Zufall zu fragen. */
    private fun ziehen(aus: List<T>): T {
        if (aus.size == 1) return aus.first()
        var rest = zufall.nextInt(aus.sumOf(gewicht))
        for (art in aus) {
            rest -= gewicht(art)
            if (rest < 0) return art
        }
        return aus.last()
    }
}

/**
 * Die Art des laufenden Wechsels zwischen den Seiten des [pager]s, je Wechsel zufällig aus [arten] nach [gewicht]
 * ([WechselWahl]).
 */
@Composable
fun <T> rememberWechselArt(
    pager: PagerState,
    arten: List<T>,
    zufall: Random = Random.Default,
    gewicht: (T) -> Int = { 1 },
): State<T> {
    val wahl = remember { WechselWahl(arten, zufall, gewicht) }
    val art = remember { mutableStateOf(wahl.naechster(unterwegs = false)) }
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPageOffsetFraction != 0f }.collect { art.value = wahl.naechster(it) }
    }
    return art
}
