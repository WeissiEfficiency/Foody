package de.foody.core.designsystem.stil.sage

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.versatz
import de.foody.core.designsystem.komponenten.wischUhr
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/**
 * Der Teppich schwingt (AGSL): Jede Zeile wird um [nachlauf] zur Seite versetzt, nach unten stärker (oben hält ihn die
 * Stange), dazu eine Welle mit [welle], die mit [zeit] wandert. Was neben dem Teppich liegt, bleibt durchsichtig.
 */
private const val WEHEN = """
uniform shader inhalt;
uniform float2 groesse;
uniform float nachlauf;
uniform float welle;
uniform float zeit;

half4 main(float2 p) {
    float r = clamp(p.y / groesse.y, 0.0, 1.0);
    float x = p.x - nachlauf * pow(r, 1.6) - sin(r * 6.0 - zeit * 5.0) * welle * r;
    if (x < 0.0 || x > groesse.x || p.y < 0.0 || p.y > groesse.y) return half4(0.0);
    return inhalt.eval(float2(x, p.y));
}
"""

/** Um so viel (Anteil) wird der Teppich auf halbem Weg kleiner. */
private const val SCHRUMPFEN = 0.1f

/** So tief (Anteil der Höhe) hängt er auf halbem Weg. */
private const val SENKEN = 0.055f

/** Lücke zwischen zwei Teppichen auf halbem Weg (Anteil der Breite), durch die die Wand zu sehen ist. */
internal const val LUECKE = 0.06f

/** So weit (Anteil der Breite) bleibt der untere Rand auf halbem Weg zurück. */
private const val NACHLAUF = 0.05f

/** Wie weit die Wand mitwandert, gemessen am Weg der Seiten (Parallaxe). */
private const val WAND_WEG = 0.35f

/** Weg zwischen den beiden Seiten um [versatz], gleich für beide (0 = linke ganz, 1 = rechte ganz). */
internal fun teppichWeg(versatz: Float): Float = versatz - floor(versatz)

/** Wie sehr die Seiten auf dem Weg [weg] Teppiche sind: in Ruhe gar nicht, auf halbem Weg ganz. */
internal fun teppichHub(weg: Float): Float = sin(PI.toFloat() * weg).coerceAtLeast(0f)

/** Lage eines Teppichs: Verschiebung zur Lage des Pagers in px und Maßstab um die Mitte der Oberkante. */
internal data class TeppichLage(val x: Float, val y: Float, val massstab: Float)

/**
 * Lage der Seite bei [versatz] auf einer Fläche [breite] × [hoehe]: Unterwegs hängt sie kleiner und tiefer, die beiden
 * Teppiche rücken bis auf eine [LUECKE] zusammen; in Ruhe liegt sie, wie der Pager sie legt.
 */
internal fun teppichLage(versatz: Float, breite: Float, hoehe: Float): TeppichLage {
    val hub = teppichHub(teppichWeg(versatz))
    val massstab = 1f - SCHRUMPFEN * hub
    val abstand = breite * massstab + breite * LUECKE * hub
    return TeppichLage(versatz * (breite - abstand), hoehe * SENKEN * hub, massstab)
}

/**
 * Seite [seite] des [pager]s wechselt im Alten Geschmack als Wandteppich (Schritt 4 von ADR 0023, Skizze 2026-12-02):
 * Unterwegs hängt sie kleiner an einer Stange in der Zier des Stils, mit Fransen und Schatten, und gleitet weiter;
 * der untere Rand bleibt in Wischrichtung zurück und wellt sich, solange gewischt wird. Die Seite braucht einen
 * deckenden Grund; dahinter zeigt [wandteppichWand] die Wand.
 */
fun Modifier.wandteppich(pager: PagerState, seite: Int): Modifier = composed {
    val gold = FoodyTheme.stil.zier
    val shader = remember { RuntimeShader(WEHEN) }
    val unterwegs by remember(pager, seite) { derivedStateOf { abs(pager.versatz(seite)).let { it > 0f && it < 1f } } }
    val zeit = wischUhr(unterwegs)
    drawWithContent {
        val versatz = pager.versatz(seite)
        val hub = teppichHub(teppichWeg(versatz))
        if (abs(versatz) >= 1f || hub < 0.001f) {
            drawContent()
            return@drawWithContent
        }
        val lage = teppichLage(versatz, size.width, size.height)
        val w = size.width * lage.massstab
        val h = size.height * lage.massstab
        val links = size.width / 2 + lage.x - w / 2
        val oben = lage.y
        drawRect(Color.Black.copy(alpha = 0.55f * hub), Offset(links + 6.dp.toPx(), oben + 8.dp.toPx()), Size(w, h))
        drawContent()
        // Fransen: am unteren Rand, so weit zurück wie er
        val unten = (nachlauf(pager, size.width, hub) + sin(6f - zeit.floatValue * 5f) * welle(size.width, hub)) * lage.massstab
        val schritt = 5.dp.toPx()
        var fx = 4.dp.toPx()
        while (fx < w - 2.dp.toPx()) {
            val schwung = sin(fx * 0.7f + zeit.floatValue * 4f) * 1.5.dp.toPx()
            drawLine(
                gold.copy(alpha = 0.8f * hub),
                Offset(links + fx + unten, oben + h),
                Offset(links + fx + unten + schwung, oben + h + 12.dp.toPx() * hub),
                1.dp.toPx(),
            )
            fx += schritt
        }
        // Die Stange mit Knäufen
        val stange = gold.copy(alpha = hub)
        drawRect(stange, Offset(links - 10.dp.toPx(), oben - 5.dp.toPx()), Size(w + 20.dp.toPx(), 4.dp.toPx()))
        drawCircle(stange, 4.dp.toPx(), Offset(links - 12.dp.toPx(), oben - 3.dp.toPx()))
        drawCircle(stange, 4.dp.toPx(), Offset(links + w + 12.dp.toPx(), oben - 3.dp.toPx()))
    }.graphicsLayer {
        val versatz = pager.versatz(seite)
        val hub = teppichHub(teppichWeg(versatz))
        if (abs(versatz) >= 1f || hub < 0.001f) return@graphicsLayer
        val lage = teppichLage(versatz, size.width, size.height)
        translationX = lage.x
        translationY = lage.y
        scaleX = lage.massstab
        scaleY = lage.massstab
        transformOrigin = TransformOrigin(0.5f, 0f)
        shader.setFloatUniform("groesse", size.width, size.height)
        shader.setFloatUniform("nachlauf", nachlauf(pager, size.width, hub))
        shader.setFloatUniform("welle", welle(size.width, hub))
        shader.setFloatUniform("zeit", zeit.floatValue)
        renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "inhalt").asComposeRenderEffect()
    }
}

/** Wie weit der untere Rand zurückbleibt: gegen die Richtung, in die die Seiten gerade laufen. */
private fun nachlauf(pager: PagerState, breite: Float, hub: Float): Float =
    breite * NACHLAUF * hub * if (pager.lastScrolledBackward) -1f else 1f

private fun welle(breite: Float, hub: Float): Float = breite * 0.006f * hub

/**
 * Die Wand hinter den Teppichen der Seiten des [pager]s (für [wandteppich]): dunkle Quader, an denen Kerzen flackern,
 * langsamer als die Seiten ([WAND_WEG]); ihr Schein fällt warm auf die Teppiche, Funken steigen von den Kerzen und aus
 * der Lücke zwischen den Teppichen. In Ruhe ist nichts davon zu sehen.
 */
fun Modifier.wandteppichWand(pager: PagerState): Modifier = composed {
    val unterwegs by remember(pager) { derivedStateOf { pager.currentPageOffsetFraction != 0f } }
    val zeit = wischUhr(unterwegs)
    drawWithContent {
        val pos = pager.currentPage + pager.currentPageOffsetFraction
        val weg = pos - floor(pos)
        val hub = teppichHub(weg)
        if (hub < 0.001f) {
            drawContent()
            return@drawWithContent
        }
        val t = zeit.floatValue
        val wand = pos * size.width * WAND_WEG
        drawRect(Color(0xFF080706))
        mauer(wand)
        val kerzen = kerzen(wand)
        kerzen.forEach { (k, x) -> kerze(x, size.height * 0.42f, flackern(t, k)) }
        drawContent()
        // Kerzenschein auf den Teppichen
        kerzen.forEach { (k, x) ->
            val f = flackern(t, k)
            drawRect(
                Brush.radialGradient(
                    listOf(Color(0xFFFF963C).copy(alpha = 0.07f * hub * f), Color.Transparent),
                    Offset(x, size.height * 0.42f),
                    size.width * 0.6f,
                ),
                blendMode = BlendMode.Plus,
            )
        }
        // Funken: aus den Flammen und aus der Lücke zwischen den Teppichen
        val richtung = if (pager.lastScrolledBackward) 1f else -1f
        kerzen.forEach { (k, x) ->
            for (n in 0 until 5) funke(x, size.height * 0.42f - 10.dp.toPx(), k * 7 + n, t, hub, richtung, 0.3f)
        }
        val abstand = size.width * (1f - SCHRUMPFEN * hub) + size.width * LUECKE * hub
        val luecke = size.width / 2 + abstand * (0.5f - weg)
        for (n in 0 until 12) {
            funke(luecke, size.height * (0.1f + 0.8f * zufall(n * 3.1f)), 1000 + n, t, hub, richtung, 1f)
        }
    }
}

/** Kerzen (Nummer, x auf dem Bild) der Wand, die bei [wand] px verschoben ist, nur die sichtbaren. */
private fun DrawScope.kerzen(wand: Float): List<Pair<Int, Float>> =
    (0..5).map { it to (0.35f + it * 0.8f) * size.width - wand }.filter { it.second > -size.width * 0.5f && it.second < size.width * 1.5f }

/** Quader der Wand: Reihen von 30 dp, Steine 60–120 dp, jede zweite Reihe versetzt. */
private fun DrawScope.mauer(wand: Float) {
    val reihe = 30.dp.toPx()
    val fuge = 2.dp.toPx()
    var y = 0f
    var r = 0
    while (y < size.height) {
        var x = if (r % 2 == 0) 0f else -40.dp.toPx()
        var n = 0
        while (x - wand < size.width) {
            val b = (60 + zufall(r * 31.7f + n * 7.3f) * 60).dp.toPx()
            if (x + b - wand > 0f) {
                val v = 14 + (zufall(r * 13.1f + n * 3.7f) * 10).toInt()
                drawRect(Color(v + 4, v + 1, v - 3), Offset(x - wand + fuge, y + fuge), Size(b - 2 * fuge, reihe - 2 * fuge))
            }
            x += b
            n++
        }
        y += reihe
        r++
    }
}

/** Eine Kerze mit Halter bei ([x], [y] = Docht), Flamme und Schein in der Stärke [f]. */
private fun DrawScope.kerze(x: Float, y: Float, f: Float) {
    val schein = listOf(Color(0xFFFFAA50).copy(alpha = 0.22f * f), Color(0xFFC86E28).copy(alpha = 0.08f * f), Color.Transparent)
    drawRect(Brush.radialGradient(schein, Offset(x, y), size.width * 0.5f * f))
    drawRect(Color(0xFF3A3428), Offset(x - 14.dp.toPx(), y + 26.dp.toPx()), Size(28.dp.toPx(), 5.dp.toPx()))
    drawRect(Color(0xFF3A3428), Offset(x - 3.dp.toPx(), y + 31.dp.toPx()), Size(6.dp.toPx(), 16.dp.toPx()))
    drawRect(Color(0xFFD8CCB0), Offset(x - 5.dp.toPx(), y), Size(10.dp.toPx(), 26.dp.toPx()))
    val flamme = Path().apply {
        moveTo(x, y - 14.dp.toPx() * f)
        quadraticTo(x + 5.dp.toPx(), y - 3.dp.toPx(), x, y + 1.dp.toPx())
        quadraticTo(x - 5.dp.toPx(), y - 3.dp.toPx(), x, y - 14.dp.toPx() * f)
    }
    drawPath(flamme, Color(0xFFFFC86E))
}

/**
 * Ein Funke Nummer [n] zur Zeit [t]: steigt von ([x], [y]) auf, treibt gegen die Wischrichtung und verglimmt; ohne
 * laufende Uhr steht er an einer festen Stelle seines Wegs. [streuung] verteilt die Startpunkte (1 = ganze Lücke).
 */
private fun DrawScope.funke(x: Float, y: Float, n: Int, t: Float, hub: Float, richtung: Float, streuung: Float) {
    val dauer = 1.2f + zufall(n * 1.7f)
    val phase = (t / dauer + zufall(n * 5.3f)).let { it - floor(it) }
    val px = x + (zufall(n * 2.9f) - 0.5f) * 10.dp.toPx() * streuung + richtung * phase * 40.dp.toPx() +
        sin(phase * 6f + n) * 6.dp.toPx()
    val py = y - phase * 90.dp.toPx()
    val a = (1f - phase) * hub
    drawCircle(Color(0xFFFF7828).copy(alpha = 0.25f * a), 4.dp.toPx() * a + 1.dp.toPx(), Offset(px, py))
    drawCircle(Color(1f, (140 + 80 * a) / 255f, 60 / 255f, a), 1.2.dp.toPx() + a.dp.toPx(), Offset(px, py))
}

/** Flackern der Kerze [k] zur Zeit [t], um 1. */
private fun flackern(t: Float, k: Int): Float = 0.75f + 0.25f * rauschen(t * 7f + k * 13f) + 0.1f * sin(t * 23f + k)

private fun zufall(x: Float): Float = (sin(x * 127.1f) * 43758.547f).let { it - floor(it) }

private fun rauschen(x: Float): Float {
    val i = floor(x)
    val f = x - i
    val u = f * f * (3 - 2 * f)
    return zufall(i) * (1 - u) + zufall(i + 1) * u
}
