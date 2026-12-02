package de.foody.core.designsystem.stil.anime

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.versatz
import de.foody.core.designsystem.komponenten.wischUhr
import de.foody.core.designsystem.token.DelaGothicFamilie
import de.foody.core.designsystem.token.MPlusRundFamilie
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Die beiden Wechsel im Anime (Skizze 2026-12-02): Je Wechsel kommt zufällig einer, nie dreimal derselbe. */
enum class AnimeWechsel {
    /** Eine schräge Panelkante schneidet über die Seite, „WUSCH!“. */
    SCHNITT,

    /** Die alte Seite zerfällt in drei Panels, die nacheinander wegfliegen, „ZACK!“. */
    FLIEGEN,
}

/**
 * Wählt die Art des nächsten Wechsels: neu, sobald die Seiten aus der Ruhe kommen, und fest, solange gewischt wird.
 * Zufällig aus [zufall], aber nach zweimal derselben Art kommt die andere.
 */
class AnimeWechselWahl(private val zufall: Random) {
    private var aktuell = AnimeWechsel.entries.random(zufall)
    private var gleiche = 0
    private var inRuhe = true

    /** Die Art für den Stand [unterwegs]; beim Übergang von Ruhe zu unterwegs wird neu gewählt. */
    fun naechster(unterwegs: Boolean): AnimeWechsel {
        if (unterwegs && inRuhe) {
            val neu = if (gleiche >= 2) AnimeWechsel.entries.first { it != aktuell } else AnimeWechsel.entries.random(zufall)
            gleiche = if (neu == aktuell) gleiche + 1 else 1
            aktuell = neu
        }
        inRuhe = !unterwegs
        return aktuell
    }
}

/** Die Art des laufenden Wechsels zwischen den Seiten des [pager]s (für [animeWechsel] und [animeBuehne]). */
@Composable
fun rememberAnimeWechsel(pager: PagerState, zufall: Random = Random.Default): State<AnimeWechsel> {
    val wahl = remember { AnimeWechselWahl(zufall) }
    val art = remember { mutableStateOf(wahl.naechster(unterwegs = false)) }
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPageOffsetFraction != 0f }.collect { art.value = wahl.naechster(it) }
    }
    return art
}

/** Neigung der Panelkante: so viel weiter rechts liegt sie je px nach oben. */
private const val NEIGUNG = 0.22f

/** Kante auf halber Höhe beim Weg [weg] (0 rechts außerhalb, 1 links außerhalb). */
internal fun panelKante(weg: Float, breite: Float): Float = breite * 1.25f - weg * breite * 1.5f

/** x der schrägen Kante [kante] auf der Höhe [y] einer Fläche der Höhe [hoehe]. */
internal fun schnittX(kante: Float, y: Float, hoehe: Float): Float = kante + (hoehe / 2 - y) * NEIGUNG

/** Wie weit Panel [i] (0 oben) beim Weg [weg] fortgeflogen ist, 0 bis 1: das obere zuerst. */
internal fun streifenFortschritt(weg: Float, i: Int): Float {
    val u = ((weg - i * 0.12f) / 0.76f).coerceIn(0f, 1f)
    return u * u * (3 - 2 * u)
}

/**
 * Drei Panels der Seite fliegen fort (AGSL): Für jeden Bildpunkt wird rückwärts gesucht, welches Panel dort liegt
 * (das untere liegt oben), mit Tuschrand [rand] und Steg [steg] dazwischen; daneben ihr Schatten, sonst nichts.
 * [weg] und [dreh] sind je Panel Verschiebung (px) und Drehung um seine Mitte.
 */
private const val FLIEGEN = """
uniform shader inhalt;
uniform float2 groesse;
uniform float3 weg;
uniform float3 dreh;
uniform float steg;
uniform float rand;
uniform float2 schatten;
layout(color) uniform half4 tinte;

float grenze(int i, float x) {
    float t = clamp(x / groesse.x, 0.0, 1.0);
    if (i == 0) return 0.0;
    if (i == 1) return mix(0.36, 0.30, t) * groesse.y;
    if (i == 2) return mix(0.68, 0.74, t) * groesse.y;
    return groesse.y;
}

// Abstand zum Rand des Panels i, an dem p liegt (q die Stelle auf der Seite), oder -1 daneben
float panel(int i, float2 p, float dx, float r, out float2 q) {
    float my = (grenze(i, 0.0) + grenze(i + 1, 0.0)) * 0.5;
    float2 d = p - float2(groesse.x * 0.5 + dx, my);
    float c = cos(-r);
    float s = sin(-r);
    q = float2(d.x * c - d.y * s, d.x * s + d.y * c) + float2(groesse.x * 0.5, my);
    float o = grenze(i, q.x) + (i > 0 ? steg : 0.0);
    float u = grenze(i + 1, q.x) - (i < 2 ? steg : 0.0);
    if (q.x < 0.0 || q.x > groesse.x || q.y < o || q.y > u) return -1.0;
    return min(min(q.x, groesse.x - q.x), min(q.y - o, u - q.y));
}

half4 farbe(float2 q, float d) {
    if (d < rand) return half4(tinte.rgb, 1.0);
    return inhalt.eval(q);
}

half4 main(float2 p) {
    float2 q;
    float d = panel(2, p, weg.z, dreh.z, q);
    if (d >= 0.0) return farbe(q, d);
    d = panel(1, p, weg.y, dreh.y, q);
    if (d >= 0.0) return farbe(q, d);
    d = panel(0, p, weg.x, dreh.x, q);
    if (d >= 0.0) return farbe(q, d);
    float2 s = p - schatten;
    if (panel(2, s, weg.z, dreh.z, q) >= 0.0 || panel(1, s, weg.y, dreh.y, q) >= 0.0 || panel(0, s, weg.x, dreh.x, q) >= 0.0) {
        return half4(tinte.rgb * 0.35, 0.35);
    }
    return half4(0.0);
}
"""

/** Wie sehr gerade gewechselt wird beim Weg [weg]: in Ruhe nicht, auf halbem Weg ganz. */
private fun hub(weg: Float): Float = sin(PI.toFloat() * weg).coerceAtLeast(0f)

/**
 * Seite [seite] des [pager]s wechselt im Anime wie ein Manga (Schritt 5 von ADR 0023), in der Art [art]:
 * [AnimeWechsel.SCHNITT] zeigt sie als Panel bis zur schrägen Kante und lässt sie nur ein Stück mitrücken,
 * [AnimeWechsel.FLIEGEN] lässt die gehende Seite in drei Panels fortfliegen über der kommenden, die leicht
 * heranzoomt. Die Seite braucht einen deckenden Grund; Steg, Speedlines und Lautwort malt [animeBuehne].
 */
fun Modifier.animeWechsel(pager: PagerState, seite: Int, art: State<AnimeWechsel>): Modifier = composed {
    val tinte = FoodyTheme.farben.text.toArgb()
    val shader = remember { RuntimeShader(FLIEGEN) }
    // Die gehende Seite liegt oben (ihre Panels fliegen über die kommende)
    val oben by remember(pager, seite) { derivedStateOf { pager.versatz(seite) >= 0f } }
    zIndex(if (oben) 1f else 0f).graphicsLayer {
        val versatz = pager.versatz(seite)
        if (versatz == 0f || abs(versatz) >= 1f) return@graphicsLayer
        val weg = versatz - floor(versatz)
        val h = hub(weg)
        val links = versatz > 0f
        when (art.value) {
            AnimeWechsel.SCHNITT -> {
                val dx = if (links) -weg * size.width * 0.25f else (1f - weg) * size.width * 0.25f
                translationX = versatz * size.width + dx
                val kante = panelKante(weg, size.width)
                val steg = 7.dp.toPx() * min(1f, h * 3f)
                clip = true
                shape = GenericShape { groesse, _ ->
                    val oben0 = schnittX(kante, 0f, groesse.height)
                    val unten0 = schnittX(kante, groesse.height, groesse.height)
                    if (links) {
                        moveTo(-dx, 0f)
                        lineTo(oben0 - steg - dx, 0f)
                        lineTo(unten0 - steg - dx, groesse.height)
                        lineTo(-dx, groesse.height)
                    } else {
                        moveTo(oben0 + steg - dx, 0f)
                        lineTo(groesse.width - dx, 0f)
                        lineTo(groesse.width - dx, groesse.height)
                        lineTo(unten0 + steg - dx, groesse.height)
                    }
                    close()
                }
            }
            AnimeWechsel.FLIEGEN -> if (links) {
                translationX = versatz * size.width
                val f = FloatArray(3) { streifenFortschritt(weg, it) }
                shader.setFloatUniform("groesse", size.width, size.height)
                shader.setFloatUniform("weg", -f[0] * size.width * 1.25f, -f[1] * size.width * 1.25f, -f[2] * size.width * 1.25f)
                shader.setFloatUniform("dreh", f[0] * 0.12f, -f[1] * 0.12f, f[2] * 0.12f)
                shader.setFloatUniform("steg", 5.dp.toPx() * min(1f, h * 4f))
                shader.setFloatUniform("rand", 3.dp.toPx() * min(1f, h * 4f))
                shader.setFloatUniform("schatten", 6.dp.toPx(), 6.dp.toPx())
                shader.setColorUniform("tinte", tinte)
                renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "inhalt").asComposeRenderEffect()
            } else {
                translationX = versatz * size.width + (1f - weg) * size.width * 0.08f
                val zoom = 1.06f - 0.06f * min(1f, weg * 1.4f)
                scaleX = zoom
                scaleY = zoom
            }
        }
    }
}

/**
 * Was beim Wechsel im Anime über den Seiten des [pager]s liegt (zu [animeWechsel]): beim Schnitt der weiße Steg mit
 * Tuschrand und Speedlines von der Kante weg, beim Fliegen Speedlines über der kommenden Seite; dazu springt das
 * Lautwort auf. Die Speedlines laufen auf [wischUhr] und stehen bei „Animationen entfernen“.
 */
fun Modifier.animeBuehne(pager: PagerState, art: State<AnimeWechsel>): Modifier = composed {
    val messer = rememberTextMeasurer()
    val tinte = FoodyTheme.farben.text
    val zier = FoodyTheme.stil.zier
    val unterwegs by remember(pager) { derivedStateOf { pager.currentPageOffsetFraction != 0f } }
    val zeit = wischUhr(unterwegs)
    drawWithContent {
        drawContent()
        val pos = pager.currentPage + pager.currentPageOffsetFraction
        val weg = pos - floor(pos)
        val h = hub(weg)
        if (h < 0.001f) return@drawWithContent
        val richtung = if (pager.lastScrolledBackward) 1f else -1f
        val t = zeit.floatValue
        when (art.value) {
            AnimeWechsel.SCHNITT -> {
                val kante = panelKante(weg, size.width)
                val steg = 7.dp.toPx() * min(1f, h * 3f)
                val o = schnittX(kante, 0f, size.height)
                val u = schnittX(kante, size.height, size.height)
                val fuge = Path().apply {
                    moveTo(o - steg, 0f)
                    lineTo(o + steg, 0f)
                    lineTo(u + steg, size.height)
                    lineTo(u - steg, size.height)
                    close()
                }
                drawPath(fuge, Color.White)
                for (seite in listOf(-steg, steg)) drawLine(tinte, Offset(o + seite, 0f), Offset(u + seite, size.height), 3.dp.toPx())
                for (n in 0 until 26) {
                    val y = zufall(n * 3.7f) * size.height
                    val ph = (t * 2.2f + zufall(n * 9.1f)).let { it - floor(it) }
                    val laenge = (30 + zufall(n * 5.3f) * 90).dp.toPx() * h
                    val x0 = schnittX(kante, y, size.height) + richtung * (20.dp.toPx() + ph * size.width * 0.6f)
                    drawLine(
                        tinte.copy(alpha = h * (1 - ph) * 0.8f),
                        Offset(x0, y),
                        Offset(x0 + richtung * laenge, y),
                        (0.8f + zufall(n * 2.2f) * 2f).dp.toPx(),
                    )
                }
                val pop = aufspringen(h, 0.25f)
                if (pop > 0f) {
                    val y = size.height * 0.47f
                    lautwort(messer, "WUSCH!", "シュッ", Offset(schnittX(kante, y, size.height), y), -8f * richtung, pop, tinte, zier)
                }
            }
            AnimeWechsel.FLIEGEN -> {
                for (n in 0 until 22) {
                    val y = zufall(n * 4.1f) * size.height
                    val ph = (t * 2.5f + zufall(n * 8.3f)).let { it - floor(it) }
                    val x0 = size.width * (1 - ph)
                    val laenge = (40 + zufall(n * 2.7f) * 110).dp.toPx() * h
                    drawLine(
                        tinte.copy(alpha = h * 0.55f * (1 - abs(ph - 0.5f) * 2)),
                        Offset(x0, y),
                        Offset(x0 + laenge, y),
                        (1f + zufall(n * 1.9f) * 2f).dp.toPx(),
                    )
                }
                val pop = aufspringen(h, 0.3f)
                if (pop > 0f) lautwort(messer, "ZACK!", "ザッ", Offset(size.width * 0.6f, size.height * 0.52f), -7f, pop, tinte, zier)
            }
        }
    }
}

/** Größe des Lautworts ab [ab]: springt über, federt nach und steht dann. */
private fun aufspringen(hub: Float, ab: Float): Float {
    if (hub < ab) return 0f
    val s = ((hub - ab) / 0.25f).coerceAtMost(1f)
    return if (s < 1f) 1.25f - 0.25f * s + 0.15f * sin(s * 9f) * (1 - s) else 1f
}

/** Ein Lautwort wie im Manga: [wort] in der Zier mit Tuschrand und weißem Hof, daneben klein [klein]. */
private fun DrawScope.lautwort(
    messer: TextMeasurer,
    wort: String,
    klein: String,
    mitte: Offset,
    drehung: Float,
    pop: Float,
    tinte: Color,
    zier: Color,
) {
    val gross = messer.measure(wort, TextStyle(fontFamily = DelaGothicFamilie, fontSize = (size.width * 0.13f).toSp()))
    val kleinMass = messer.measure(
        klein,
        TextStyle(fontFamily = MPlusRundFamilie, fontWeight = FontWeight.ExtraBold, fontSize = (size.width * 0.06f).toSp()),
    )
    withTransform({
        translate(mitte.x, mitte.y)
        rotate(drehung, Offset.Zero)
        scale(pop, pop, Offset.Zero)
    }) {
        val ecke = Offset(-gross.size.width / 2f, -gross.size.height / 2f)
        drawText(gross, Color.White, ecke, drawStyle = Stroke(10.dp.toPx(), join = StrokeJoin.Round))
        drawText(gross, tinte, ecke, drawStyle = Stroke(5.dp.toPx(), join = StrokeJoin.Round))
        // Füllung ausdrücklich: Ohne Angabe malt Android mit dem Strich des vorigen Aufrufs weiter
        drawText(gross, zier, ecke, drawStyle = Fill)
        val kleinEcke = Offset(size.width * 0.18f - kleinMass.size.width / 2f, -size.width * 0.1f - kleinMass.size.height / 2f)
        drawText(kleinMass, Color.White, kleinEcke, drawStyle = Stroke(5.dp.toPx(), join = StrokeJoin.Round))
        drawText(kleinMass, tinte, kleinEcke, drawStyle = Fill)
    }
}

private fun zufall(x: Float): Float = (sin(x * 127.1f) * 43758.547f).let { it - floor(it) }
