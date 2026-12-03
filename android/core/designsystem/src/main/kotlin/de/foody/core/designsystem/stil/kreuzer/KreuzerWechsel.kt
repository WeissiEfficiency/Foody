package de.foody.core.designsystem.stil.kreuzer

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.liegtSichtbar
import de.foody.core.designsystem.komponenten.rememberWechselArt
import de.foody.core.designsystem.komponenten.versatz
import de.foody.core.designsystem.komponenten.wischUhr
import de.foody.core.designsystem.stil.HoloBlau
import de.foody.core.designsystem.token.ShareTechMonoFamilie
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Die Wechsel im Sternenkreuzer (Skizze 2026-12-03): Je Wechsel kommt zufällig einer nach seinem [gewicht], meist der
 * Warpsprung, nie dreimal derselbe.
 */
enum class KreuzerWechsel(val gewicht: Int) {
    /** Die Sterne ziehen sich zu Streifen, die alte Seite stürzt in die Mitte, ein Blitz, die neue kommt heran. */
    WARP(3),

    /** Zwei Schotthälften mit Warnstreifen fahren zu, das Schloss leuchtet, sie fahren wieder auf. */
    SCHOTT(1),

    /** Eine Scanlinie läuft herab: darüber die neue Seite als Hologramm, darunter die alte in Störstreifen. */
    SCAN(1),
}

/** Die Art des laufenden Wechsels zwischen den Seiten des [pager]s (für [kreuzerWechsel] und [kreuzerBuehne]). */
@Composable
fun rememberKreuzerWechsel(pager: PagerState, zufall: Random = Random.Default): State<KreuzerWechsel> =
    rememberWechselArt(pager, KreuzerWechsel.entries, zufall) { it.gewicht }

private fun glatt(u: Float): Float = u.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

/** Höhe des Fluchtpunkts im Warp (Anteil der Seite), etwas über der Mitte wie im Entwurf. */
private const val FLUCHT = 0.45f

/**
 * Größe und Deckkraft der Seite, die beim Warpsprung auf dem Weg [weg] zu sehen ist: Bis zur Mitte stürzt die alte in
 * den Fluchtpunkt (auf 8 %) und verblasst, danach kommt die neue aus ihm heran und ist bald ganz da.
 */
internal fun warpSeite(weg: Float): Pair<Float, Float> = if (weg < 0.5f) {
    val q = glatt(weg / 0.5f)
    1f - 0.92f * q to 1f - q * q
} else {
    val q = glatt((weg - 0.5f) / 0.5f)
    0.08f + 0.92f * q to min(1f, q * 1.6f)
}

/** Wie stark sich die Sterne beim Weg [weg] zu Streifen ziehen: 0 in Ruhe, 1 auf halbem Weg. */
internal fun warpTempo(weg: Float): Float = sin(PI.toFloat() * weg.coerceIn(0f, 1f))

/** Der Blitz beim Sprung: 1 auf halbem Weg, außerhalb von ±0,12 nichts. */
internal fun warpBlitz(weg: Float): Float = max(0f, 1f - abs(weg - 0.5f) / 0.12f)

/** Wie weit das Schott beim Weg [weg] zu ist: 0 offen, 1 zu; um die Mitte hält es kurz verriegelt. */
internal fun schottZu(weg: Float): Float =
    if (weg < 0.5f) glatt(weg / 0.5f / 0.8f) else 1f - glatt(((weg - 0.5f) / 0.5f - 0.2f) / 0.8f)

/** Wo die Scanlinie beim Weg [weg] steht (Anteil der Höhe): von knapp über der Seite bis knapp darunter. */
internal fun scanLinie(weg: Float): Float = glatt(weg) * 1.12f - 0.06f

/**
 * Holo-Scan auf einer Seite (AGSL, Skizze 2026-12-03). Die gehende Seite ([alt] 1) zeigt sich nur unter der [linie] und
 * zerreißt direkt darunter in Störstreifen, die nach [takt] springen; die kommende ([alt] 0) nur darüber, zur Linie hin
 * blau getönt und mit dunklen Zeilen wie ein Hologramm. [punkt] ist 1 dp in Pixeln.
 */
private const val SCAN = """
uniform shader inhalt;
uniform float2 groesse;
uniform float linie;
uniform float alt;
uniform float takt;
uniform float punkt;
layout(color) uniform half4 holo;

float zufall(float2 p) {
    return fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453);
}

half4 main(float2 p) {
    if (p.x < 0.0 || p.y < 0.0 || p.x > groesse.x || p.y > groesse.y) return half4(0.0);
    if (alt > 0.5) {
        if (p.y < linie) return half4(0.0);
        float band = groesse.y * 0.16;
        float abstand = p.y - linie;
        if (abstand < band) {
            float zeile = floor(p.y / (punkt * 5.0));
            if (zufall(float2(zeile, takt)) > 0.62) {
                float staerke = 1.0 - abstand / band;
                float dx = (zufall(float2(zeile * 1.7, takt + 3.1)) - 0.5) * groesse.x * 0.12 * staerke;
                half4 c = inhalt.eval(float2(p.x + dx, p.y));
                return half4(mix(c.rgb, holo.rgb * c.a, 0.25), c.a);
            }
        }
        return inhalt.eval(p);
    }
    if (p.y > linie) return half4(0.0);
    half4 c = inhalt.eval(p);
    float tief = min(linie, groesse.y * 0.4);
    float n = clamp(1.0 - (linie - p.y) / max(tief, 1.0), 0.0, 1.0);
    half3 farbe = mix(c.rgb, holo.rgb * c.a, 0.4 * n);
    if (mod(p.y, punkt * 3.0) < punkt * 1.2) farbe *= 1.0 - 0.35 * n;
    return half4(farbe, c.a);
}
"""

/**
 * Seite [seite] des [pager]s wechselt im Sternenkreuzer (Schritt 8 von ADR 0023) in der Art [art]. Sie gleitet nie:
 * Beim [KreuzerWechsel.WARP] stürzt die alte in den Fluchtpunkt und die neue kommt aus ihm heran ([warpSeite]), mit
 * blauem Rand; beim [KreuzerWechsel.SCHOTT] bleibt sie liegen ([liegtSichtbar]); beim [KreuzerWechsel.SCAN] liegen
 * beide, getrennt an der Scanlinie (AGSL). Die Seite braucht einen deckenden Grund; Sterne, Blitz, Schott und Linie
 * malt [kreuzerBuehne].
 */
fun Modifier.kreuzerWechsel(pager: PagerState, seite: Int, art: State<KreuzerWechsel>): Modifier = composed {
    val holo = HoloBlau
    val shader = remember { RuntimeShader(SCAN) }
    val unterwegs by remember(pager, seite) { derivedStateOf { abs(pager.versatz(seite)).let { it > 0f && it < 1f } } }
    val zeit = wischUhr(unterwegs)
    graphicsLayer {
        val versatz = pager.versatz(seite)
        if (versatz == 0f || abs(versatz) >= 1f) return@graphicsLayer
        translationX = versatz * size.width
        val weg = versatz - floor(versatz)
        when (art.value) {
            KreuzerWechsel.WARP -> {
                if (!liegtSichtbar(versatz)) {
                    alpha = 0f
                    return@graphicsLayer
                }
                val (groesse, deckung) = warpSeite(weg)
                transformOrigin = TransformOrigin(0.5f, FLUCHT)
                scaleX = groesse
                scaleY = groesse
                alpha = deckung
            }
            KreuzerWechsel.SCHOTT -> if (!liegtSichtbar(versatz)) alpha = 0f
            KreuzerWechsel.SCAN -> {
                shader.setFloatUniform("groesse", size.width, size.height)
                shader.setFloatUniform("linie", scanLinie(weg) * size.height)
                shader.setFloatUniform("alt", if (versatz > 0f) 1f else 0f)
                shader.setFloatUniform("takt", floor(zeit.floatValue * 24f) + floor(weg * 60f))
                shader.setFloatUniform("punkt", 1.dp.toPx())
                shader.setColorUniform("holo", holo.toArgb())
                renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "inhalt").asComposeRenderEffect()
            }
        }
    }.drawWithContent {
        drawContent()
        // Beim Warp leuchtet der Rand der stürzenden Seite, je kleiner sie wird, desto mehr
        val versatz = pager.versatz(seite)
        if (art.value != KreuzerWechsel.WARP || versatz == 0f || abs(versatz) >= 1f || !liegtSichtbar(versatz)) return@drawWithContent
        val (groesse, _) = warpSeite(versatz - floor(versatz))
        val glanz = (1f - groesse) * 0.85f
        if (glanz > 0.01f) {
            val breite = 3.dp.toPx() / max(groesse, 0.08f)
            drawRect(holo.copy(alpha = glanz), Offset(breite / 2, breite / 2), Size(size.width - breite, size.height - breite), style = Stroke(breite))
        }
    }
}

/**
 * Was beim Wechsel im Sternenkreuzer über und unter den Seiten des [pager]s liegt (zu [kreuzerWechsel]): beim Warp
 * hinter den Seiten der schwarze Raum mit Sternen, die sich zu Streifen ziehen, und auf halbem Weg ein Blitz; beim
 * Schott die zwei Hälften mit Warnstreifen in [kreuzerAmber] und dem Schloss; beim Scan die leuchtende Linie. Die
 * Sterne fließen auf [wischUhr] und stehen bei „Animationen entfernen“.
 */
fun Modifier.kreuzerBuehne(pager: PagerState, art: State<KreuzerWechsel>): Modifier = composed {
    val messer = rememberTextMeasurer()
    val amber = FoodyTheme.stil.akzentFarbe
    val unterwegs by remember(pager) { derivedStateOf { pager.currentPageOffsetFraction != 0f } }
    val zeit = wischUhr(unterwegs)
    drawWithContent {
        val pos = pager.currentPage + pager.currentPageOffsetFraction
        val weg = pos - floor(pos)
        if (weg == 0f) {
            drawContent()
            return@drawWithContent
        }
        clipRect {
            when (art.value) {
                KreuzerWechsel.WARP -> {
                    drawRect(WELTRAUM)
                    warpSterne(warpTempo(weg), zeit.floatValue)
                    this@drawWithContent.drawContent()
                    blitzMalen(warpBlitz(weg))
                }
                KreuzerWechsel.SCHOTT -> {
                    this@drawWithContent.drawContent()
                    schott(schottZu(weg), amber, messer, floor(pos).toInt() + 2)
                }
                KreuzerWechsel.SCAN -> {
                    this@drawWithContent.drawContent()
                    scanLinieMalen(scanLinie(weg) * size.height, messer)
                }
            }
        }
    }
}

/** Sterne für den Warp. */
private const val STERNE = 170

/**
 * Die Sterne um den Fluchtpunkt: Sie fliegen nach außen, schneller und zu längeren Streifen gezogen, je größer das
 * [tempo]; jeder vierte in Holo-Blau.
 */
private fun DrawScope.warpSterne(tempo: Float, zeit: Float) {
    val mitte = Offset(size.width / 2, size.height * FLUCHT)
    val weite = hypot(size.width, size.height) * 0.62f
    for (n in 0 until STERNE) {
        val winkel = zufall(n * 1.7f) * 2 * PI.toFloat()
        val d = (zufall(n * 3.1f) + zeit * (0.05f + tempo * 0.9f)).let { it - floor(it) }
        val r = d * d * weite
        val laenge = max(1.2.dp.toPx(), r * tempo * 0.7f)
        val richtung = Offset(cos(winkel), sin(winkel))
        drawLine(
            (if (n % 4 == 0) HoloBlau else STERN).copy(alpha = 0.25f + 0.75f * d),
            mitte + richtung * r,
            mitte + richtung * (r - laenge),
            (0.6f + 1.6f * d).dp.toPx(),
            StrokeCap.Round,
        )
    }
}

/** Der Blitz am Fluchtpunkt mit der Stärke [staerke]: weiß in der Mitte, nach außen Holo-Blau. */
private fun DrawScope.blitzMalen(staerke: Float) {
    if (staerke <= 0f) return
    val mitte = Offset(size.width / 2, size.height * FLUCHT)
    drawRect(
        Brush.radialGradient(
            0f to Color.White.copy(alpha = staerke),
            0.35f to HoloBlau.copy(alpha = staerke * 0.8f),
            1f to HoloBlau.copy(alpha = 0f),
            center = mitte,
            radius = size.width * (0.2f + staerke * 0.9f),
        ),
    )
}

/**
 * Das Schott, [zu] 0..1 geschlossen: zwei Hälften aus Stahl mit Fugen und Nieten, an den Kanten Warnstreifen in
 * [amber]; ganz zu leuchtet das Schloss in der Mitte, darunter „SCHOTT 0x · VERRIEGELT“; das Schott [nummer] liegt
 * vor der Seite mit dieser Nummer (ab 1), also zwischen ihr und der davor.
 */
private fun DrawScope.schott(zu: Float, amber: Color, messer: TextMeasurer, nummer: Int) {
    if (zu <= 0f) return
    drawRect(Color.Black.copy(alpha = 0.4f * zu))
    schotthaelfte(links = true, zu, amber)
    schotthaelfte(links = false, zu, amber)
    // Das Schloss leuchtet erst, wenn die Hälften fast aneinander sind
    val schloss = glatt((zu - 0.9f) / 0.1f)
    if (schloss < 0.02f) return
    val mitte = Offset(size.width / 2, size.height * FLUCHT)
    val r = size.width * 0.09f
    drawCircle(KREUZER_GLAS.copy(alpha = schloss), r * 1.25f, mitte)
    drawCircle(amber.copy(alpha = schloss * 0.35f), r * 1.15f, mitte, style = Stroke(10.dp.toPx()))
    drawCircle(amber.copy(alpha = schloss), r, mitte, style = Stroke(4.dp.toPx()))
    drawCircle(amber.copy(alpha = schloss), r * 0.45f, mitte)
    val schrift = messer.measure(
        "SCHOTT 0$nummer · VERRIEGELT",
        TextStyle(fontFamily = ShareTechMonoFamilie, fontSize = 12.sp, letterSpacing = 0.08.em, color = amber.copy(alpha = schloss)),
    )
    val oben = mitte.y + r * 1.6f
    val schild = Size(schrift.size.width + 16.dp.toPx(), schrift.size.height + 8.dp.toPx())
    val links = mitte.x - schild.width / 2
    drawRect(KREUZER_GLAS.copy(alpha = schloss), Offset(links, oben), schild)
    drawRect(amber.copy(alpha = schloss), Offset(links, oben), schild, style = Stroke(1.dp.toPx()))
    drawText(schrift, topLeft = Offset(mitte.x - schrift.size.width / 2f, oben + 4.dp.toPx()))
}

/** Eine Schotthälfte, von ihrer Seite um [zu] × halbe Breite hereingefahren. */
private fun DrawScope.schotthaelfte(links: Boolean, zu: Float, amber: Color) {
    val b = size.width / 2
    val h = size.height
    val x0 = if (links) -b + b * zu else size.width - b * zu
    translate(left = x0) {
        drawRect(
            Brush.horizontalGradient(if (links) listOf(STAHL_DUNKEL, STAHL_HELL) else listOf(STAHL_HELL, STAHL_DUNKEL), 0f, b),
            size = Size(b, h),
        )
        var y = h * 0.12f
        while (y < h) {
            drawLine(Color.Black.copy(alpha = 0.45f), Offset(0f, y), Offset(b, y), 2.dp.toPx())
            drawLine(HoloBlau.copy(alpha = 0.18f), Offset(0f, y + 2.dp.toPx()), Offset(b, y + 2.dp.toPx()), 1.dp.toPx())
            y += h * 0.19f
        }
        var ny = h * 0.05f
        while (ny < h) {
            for (nx in listOf(12.dp.toPx(), b * 0.5f, b - 12.dp.toPx())) drawCircle(NIETE, 2.6.dp.toPx(), Offset(nx, ny))
            ny += h * 0.19f
        }
        // Warnstreifen an der Kante, die zur Mitte fährt
        val sw = size.width * 0.06f
        val kx = if (links) b - sw else 0f
        clipRect(kx, 0f, kx + sw, h) {
            drawRect(amber, Offset(kx, 0f), Size(sw, h))
            val neigung = sw * 0.7f * (if (links) 1f else -1f)
            var sy = -sw * 2
            while (sy < h + sw) {
                drawPath(
                    Path().apply {
                        moveTo(kx, sy)
                        lineTo(kx + sw, sy - neigung)
                        lineTo(kx + sw, sy - neigung + sw * 0.6f)
                        lineTo(kx, sy + sw * 0.6f)
                        close()
                    },
                    WARN_SCHWARZ,
                )
                sy += sw * 1.2f
            }
        }
        drawRect(Color.Black.copy(alpha = 0.5f), Offset(if (links) b - 1.dp.toPx() else 0f, 0f), Size(1.dp.toPx(), h))
    }
}

/** Die leuchtende Scanlinie bei [y] mit dem Stand in Prozent darüber. */
private fun DrawScope.scanLinieMalen(y: Float, messer: TextMeasurer) {
    val glanz = 10.dp.toPx()
    drawRect(
        Brush.verticalGradient(
            0f to HoloBlau.copy(alpha = 0f),
            0.5f to HoloBlau.copy(alpha = 0.55f),
            1f to HoloBlau.copy(alpha = 0f),
            startY = y - glanz,
            endY = y + glanz,
        ),
        Offset(0f, y - glanz),
        Size(size.width, glanz * 2),
    )
    drawRect(HoloBlau, Offset(0f, y - 1.5.dp.toPx()), Size(size.width, 3.dp.toPx()))
    val stand = (y / size.height).coerceIn(0f, 1f) * 100
    val schrift = messer.measure(
        "SCAN ${stand.toInt().toString().padStart(3, '0')} %",
        TextStyle(fontFamily = ShareTechMonoFamilie, fontSize = 11.sp, letterSpacing = 0.08.em, color = HoloBlau),
    )
    drawText(
        schrift,
        topLeft = Offset(size.width - schrift.size.width - 16.dp.toPx(), max(4.dp.toPx(), y - schrift.size.height - 6.dp.toPx())),
    )
}

private val WELTRAUM = Color(0xFF02040A)
private val STERN = Color(0xFFE9EEF2)
private val STAHL_DUNKEL = Color(0xFF141C2C)
private val STAHL_HELL = Color(0xFF26324A)
private val NIETE = Color(0xFF3A4762)
private val WARN_SCHWARZ = Color(0xFF111111)
private val KREUZER_GLAS = Color(0xFF0A1222)

private fun zufall(x: Float): Float = (sin(x * 127.1f) * 43758.547f).let { it - floor(it) }
