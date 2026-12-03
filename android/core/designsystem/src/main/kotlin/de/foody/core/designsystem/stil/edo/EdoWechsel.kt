package de.foody.core.designsystem.stil.edo

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.rememberWechselArt
import de.foody.core.designsystem.komponenten.versatz
import de.foody.core.designsystem.token.KaiseiDecolFamilie
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Die beiden Wechsel im Edo (Skizze 2026-12-03): Je Wechsel kommt zufällig einer, nie dreimal derselbe. */
enum class EdoWechsel {
    /** Ein Pinselstrich in Tusche fegt über die Seite, ein roter Stempel, dann zerläuft die Tusche. */
    TUSCHE,

    /** Ein Faltfächer mit roter Sonne klappt auf und auf der anderen Seite wieder zu. */
    FAECHER,
}

/** Die Art des laufenden Wechsels zwischen den Seiten des [pager]s (für [edoWechsel] und [edoBuehne]). */
@Composable
fun rememberEdoWechsel(pager: PagerState, zufall: Random = Random.Default): State<EdoWechsel> =
    rememberWechselArt(pager, EdoWechsel.entries, zufall)

/**
 * Ob eine Seite beim [versatz] zu sehen ist: Die Seiten bleiben liegen, bis zur Mitte des Wegs zeigt sich die alte
 * (die linke, Versatz 0 bis unter ½), ab der Mitte die neue (die rechte, Versatz −½ bis 0). Dazwischen deckt die
 * Tusche oder der Fächer alles zu.
 */
internal fun edoSichtbar(versatz: Float): Boolean = versatz >= -0.5f && versatz < 0.5f

/**
 * Der offene Bogen des Fächers beim Weg [weg] als Winkel von–bis (Bogenmaß, 0 rechts, π links, gegen den Uhrzeiger):
 * Bis zur Mitte geht er von rechts nach links auf, danach klappt er von rechts nach links wieder zu.
 */
internal fun faecherBogen(weg: Float): Pair<Float, Float> {
    val pi = PI.toFloat()
    return if (weg <= 0.5f) 0f to glatt(weg / 0.5f) * pi else glatt((weg - 0.5f) / 0.5f) * pi to pi
}

/** Wie deutlich der rote Stempel auf der Tusche steht: 1 auf halbem Weg, außerhalb von ±0,18 nicht. */
internal fun stempelStaerke(weg: Float): Float = (1f - abs(weg - 0.5f) / 0.18f).coerceIn(0f, 1f)

private fun glatt(u: Float): Float = u.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

/**
 * Tusche über einer Seite (AGSL, Skizze 2026-12-03). [weg] 0..1 zwischen zwei Seiten: Bis zur Mitte fegt ein breiter
 * Pinselstrich von rechts über die Seite, die Kante franst über Rauschen aus und zieht trockene Streifen; ab der Mitte
 * zerläuft die Tusche fleckig ins Papier und gibt die neue Seite frei. Das Raster (64 × 84) gibt die Größe der Flecken.
 */
private const val TUSCHE = """
uniform shader inhalt;
uniform float2 groesse;
uniform float weg;
layout(color) uniform half4 tusche;

float zufall(float2 p) {
    return fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453);
}

float rauschen(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(zufall(i), zufall(i + float2(1.0, 0.0)), u.x),
               mix(zufall(i + float2(0.0, 1.0)), zufall(i + float2(1.0, 1.0)), u.x), u.y);
}

float wolke(float2 p) {
    return rauschen(p) * 0.55 + rauschen(p * 2.1) * 0.28 + rauschen(p * 4.3) * 0.17;
}

half4 main(float2 p) {
    // Nur auf der Seite: Der Effekt darf nicht über die Ränder malen
    if (p.x < 0.0 || p.y < 0.0 || p.x > groesse.x || p.y > groesse.y) return half4(0.0);
    half4 c = inhalt.eval(p);
    float2 uv = p / groesse;
    float2 g = uv * float2(64.0, 84.0);
    float al;
    if (weg <= 0.5) {
        float q = weg / 0.5;
        float front = 1.15 - q * 1.5 + (uv.y - 0.5) * 0.18 + (wolke(g * float2(0.05, 0.11)) - 0.5) * 0.25;
        float e = uv.x - front;
        al = clamp(e * 9.0, 0.0, 1.0);
        // Trockener Pinsel: An der Kante reißt der Strich in Streifen auf
        float strich = wolke(float2(1.3, g.y * 0.35));
        float zeile = 0.55 + 0.45 * rauschen(float2(7.7, g.y * 0.9));
        if (e > 0.0 && e < 0.12 && zeile <= 0.62 && strich <= 0.5) al *= 0.25 + zeile;
    } else {
        float q = (weg - 0.5) / 0.5;
        float n = wolke(g * 0.09 + float2(3.0, 0.0));
        al = clamp((n - q * 1.4 + 0.35) * 5.0, 0.0, 1.0) * (1.0 - q * 0.3);
    }
    float a = al * 0.97;
    // Dünne Tusche ist etwas heller und wärmer
    half3 farbe = tusche.rgb + (1.0 - al) * half3(0.08, 0.06, 0.04);
    return half4(c.rgb * (1.0 - a) + farbe * a, c.a * (1.0 - a) + a);
}
"""

/**
 * Seite [seite] des [pager]s wechselt im Edo (Schritt 6 von ADR 0023) in der Art [art]: Sie gleitet nicht, sondern
 * bleibt liegen und ist nur bis zur Mitte des Wegs zu sehen (die alte) oder ab da (die neue, [edoSichtbar]). Bei
 * [EdoWechsel.TUSCHE] liegt die Tusche auf der Seite; Stempel und Fächer malt [edoBuehne].
 */
fun Modifier.edoWechsel(pager: PagerState, seite: Int, art: State<EdoWechsel>): Modifier = composed {
    val tusche = FoodyTheme.farben.text.toArgb()
    val shader = remember { RuntimeShader(TUSCHE) }
    graphicsLayer {
        val versatz = pager.versatz(seite)
        if (versatz == 0f || abs(versatz) >= 1f) return@graphicsLayer
        translationX = versatz * size.width
        if (!edoSichtbar(versatz)) {
            alpha = 0f
            return@graphicsLayer
        }
        if (art.value == EdoWechsel.TUSCHE) {
            shader.setFloatUniform("groesse", size.width, size.height)
            shader.setFloatUniform("weg", versatz - floor(versatz))
            shader.setColorUniform("tusche", tusche)
            renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "inhalt").asComposeRenderEffect()
        }
    }
}

/**
 * Was beim Wechsel im Edo über den Seiten des [pager]s liegt (zu [edoWechsel]): bei der Tusche um die Mitte ein roter
 * Stempel „頁“ (Seite), beim Fächer der Fächer selbst, der von unten aufklappt, mit Papierfeldern, roter Sonne,
 * Goldflocken und Deckstäben aus Holz.
 */
fun Modifier.edoBuehne(pager: PagerState, art: State<EdoWechsel>): Modifier = composed {
    val messer = rememberTextMeasurer()
    val tinte = FoodyTheme.farben.text
    val zier = FoodyTheme.stil.zier
    drawWithContent {
        drawContent()
        val pos = pager.currentPage + pager.currentPageOffsetFraction
        val weg = pos - floor(pos)
        if (weg == 0f) return@drawWithContent
        when (art.value) {
            EdoWechsel.TUSCHE -> stempel(messer, stempelStaerke(weg), zier)
            // Der Fächer ist größer als die Seite: nicht über die Kapitelmarke malen
            EdoWechsel.FAECHER -> clipRect { faecher(weg, zier, tinte) }
        }
    }
}

/** Der rote Stempel „頁“ in [zier] mitten auf der Tusche; mit der [staerke] fällt er auf und steht dann. */
private fun DrawScope.stempel(messer: TextMeasurer, staerke: Float, zier: Color) {
    if (staerke <= 0f) return
    val auf = min(1f, staerke * 2f)
    val kante = size.width * 0.2f * (1.3f - 0.3f * auf)
    val zeichen = messer.measure(
        "頁",
        TextStyle(fontFamily = KaiseiDecolFamilie, fontWeight = FontWeight.Bold, fontSize = (kante * 0.6f).toSp()),
    )
    withTransform({
        translate(size.width * 0.5f, size.height * 0.45f)
        rotate(-3.5f, Offset.Zero)
    }) {
        drawRect(zier.copy(alpha = auf * 0.95f), Offset(-kante / 2, -kante / 2), Size(kante, kante))
        drawText(zeichen, Edo.papier.copy(alpha = auf), Offset(-zeichen.size.width / 2f, -zeichen.size.height / 2f))
    }
}

/** Felder des Fächers. */
private const val FELDER = 14

/** Der Fächer beim Weg [weg] ([faecherBogen]): Drehpunkt knapp unter der Seite, die Sonne in [zier]. */
private fun DrawScope.faecher(weg: Float, zier: Color, tinte: Color) {
    val (von, bis) = faecherBogen(weg)
    if (bis - von < 0.001f) return
    val pi = PI.toFloat()
    val mitte = Offset(size.width / 2, size.height * 1.03f)
    val r = hypot(mitte.x, mitte.y) * 1.04f
    val bogen = Rect(mitte, r)
    fun keil(a: Float, b: Float) = Path().apply {
        moveTo(mitte.x, mitte.y)
        arcToRad(bogen, -b, b - a, forceMoveTo = false)
        close()
    }
    fun punkt(winkel: Float, abstand: Float) = Offset(mitte.x + cos(winkel) * abstand, mitte.y - sin(winkel) * abstand)
    clipPath(keil(von, bis)) {
        for (i in 0 until FELDER) {
            drawPath(keil(i * pi / FELDER, (i + 1) * pi / FELDER), if (i % 2 == 0) FAECHER_HELL else FAECHER_DUNKEL)
        }
        drawCircle(zier, size.width * 0.2f, Offset(size.width * 0.5f, size.height * 0.42f))
        val flocke = 2.5.dp.toPx()
        for (n in 0 until 70) {
            val p = punkt(zufall(n * 2.7f) * pi, r * (0.35f + zufall(n * 4.1f) * 0.6f))
            drawRect(GOLD, p, Size(flocke * (0.8f + zufall(n.toFloat())), flocke * (0.8f + zufall(n * 9f))))
        }
        for (i in 0..FELDER) drawLine(Edo.holz.copy(alpha = 0.35f), mitte, punkt(i * pi / FELDER, r), 1.dp.toPx())
    }
    // Deckstäbe an den Kanten, die gerade wandern (nicht am Rand, wo der Fächer festliegt)
    for ((winkel, aussen) in listOf(von to -0.02f, bis to 0.02f)) {
        if (winkel <= 0.001f || winkel >= pi - 0.001f) continue
        drawLine(tinte.copy(alpha = 0.25f), mitte, punkt(winkel + aussen, r), 10.dp.toPx())
        drawLine(Edo.holz, mitte, punkt(winkel, r), 5.dp.toPx(), StrokeCap.Round)
    }
    val niete = mitte - Offset(0f, 5.dp.toPx())
    drawCircle(Edo.holz, 7.dp.toPx(), niete)
    drawCircle(GOLD_NIETE, 2.5.dp.toPx(), niete)
}

private val FAECHER_HELL = Color(0xFFF7EEDB)
private val FAECHER_DUNKEL = Color(0xFFEFE3C8)
private val GOLD = Color(0x8CB8963C)
private val GOLD_NIETE = Color(0xFFC9A24A)

private fun zufall(x: Float): Float = (sin(x * 127.1f) * 43758.547f).let { it - floor(it) }
