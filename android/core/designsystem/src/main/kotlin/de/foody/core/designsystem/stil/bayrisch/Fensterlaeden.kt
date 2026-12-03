package de.foody.core.designsystem.stil.bayrisch

import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.math.floor

/**
 * Wie weit die Fensterläden beim Weg [weg] (0..1 zwischen zwei Seiten) offen stehen: 1 offen, 0 zu. Bis zur Mitte
 * klappen sie zu, danach wieder auf.
 */
internal fun ladenOffen(weg: Float): Float = if (weg <= 0.5f) 1f - glatt(weg / 0.5f) else glatt((weg - 0.5f) / 0.5f)

private fun glatt(u: Float): Float = u.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

/**
 * Der Wechsel im Bayrischen (Schritt 7 von ADR 0023, Skizze 2026-12-03) über den Seiten des [pager]s: Zwei grüne
 * Fensterläden mit ausgesägtem Herz klappen von den Rändern zu und gehen wieder auf ([ladenOffen]). Die Seiten
 * bleiben dabei liegen ([de.foody.core.designsystem.komponenten.seiteLiegt]); durch das Herz sieht man die alte, beim
 * Aufgehen die neue.
 */
fun Modifier.fensterlaeden(pager: PagerState): Modifier = drawWithContent {
    drawContent()
    val pos = pager.currentPage + pager.currentPageOffsetFraction
    val weg = pos - floor(pos)
    if (weg == 0f) return@drawWithContent
    val zu = 1f - ladenOffen(weg)
    if (zu < 0.001f) return@drawWithContent
    // Die Scharniere stehen über den Rand: nicht über die Kapitelmarke malen
    clipRect {
        laden(links = true, zu)
        laden(links = false, zu)
    }
}

/**
 * Ein Laden über der halben Seite, am Rand angeschlagen; [zu] 0..1 ist, wie weit er zur Mitte hin zugeklappt ist
 * (von der Seite gesehen schmaler und dunkler, solange er schräg steht).
 */
private fun DrawScope.laden(links: Boolean, zu: Float) {
    val b = size.width / 2
    val h = size.height
    withTransform({
        translate(left = if (links) 0f else size.width)
        scale(scaleX = if (links) zu else -zu, scaleY = 1f, pivot = Offset.Zero)
    }) {
        clipPath(herz(Offset(b / 2, h * 0.44f), b * 0.13f), ClipOp.Difference) {
            drawRect(Brush.horizontalGradient(listOf(LADEN_DUNKEL, LADEN_HELL), 0f, b), size = Size(b, h))
            // Lamellen, außer im Feld mit dem Herz
            val abstand = 14.dp.toPx()
            val rand = 10.dp.toPx()
            var y = abstand
            while (y < h) {
                if (y <= h * FELD_OBEN || y >= h * FELD_UNTEN) {
                    drawLine(LAMELLE, Offset(rand, y), Offset(b - rand, y), 2.dp.toPx())
                }
                y += abstand
            }
            val rahmen = 8.dp.toPx()
            drawRect(RAHMEN, Offset(rahmen / 2, rahmen / 2), Size(b - rahmen, h - rahmen), style = Stroke(rahmen))
            for (q in listOf(FELD_OBEN, FELD_UNTEN)) drawLine(RAHMEN, Offset(rahmen / 2, h * q), Offset(b - rahmen / 2, h * q), rahmen)
            // Die Bänder der Scharniere
            for (q in listOf(0.15f, 0.85f)) {
                drawRect(SCHARNIER, Offset(-2.dp.toPx(), h * q - 5.dp.toPx()), Size(b * 0.45f, 10.dp.toPx()))
            }
            drawRect(Color.Black.copy(alpha = 0.35f * (1f - zu)), size = Size(b, h))
        }
    }
}

/** Das ausgesägte Herz um [mitte] mit der Größe [r]. */
private fun herz(mitte: Offset, r: Float) = Path().apply {
    val (x, y) = mitte
    moveTo(x, y + r * 1.1f)
    cubicTo(x - r * 1.6f, y, x - r * 0.9f, y - r * 1.2f, x, y - r * 0.4f)
    cubicTo(x + r * 0.9f, y - r * 1.2f, x + r * 1.6f, y, x, y + r * 1.1f)
    close()
}

/** Das Feld mit dem Herz zwischen zwei Querriegeln (Anteile der Höhe). */
private const val FELD_OBEN = 0.36f
private const val FELD_UNTEN = 0.52f

private val LADEN_DUNKEL = Color(0xFF2E5E3A)
private val LADEN_HELL = Color(0xFF3B7348)
private val RAHMEN = Color(0xFF22452B)
private val LAMELLE = Color(0x40000000)
private val SCHARNIER = Color(0xFF8A8A8A)

/**
 * Ein Band bayrischer Rauten von [links]/[oben] mit [breite] × [hoehe]: Rauten in [farbe] auf Weiß, mit Rand in
 * [farbe]; unter dem Kapitelwort im Bayrischen.
 */
internal fun DrawScope.rautenband(farbe: Color, links: Float, oben: Float, breite: Float, hoehe: Float) {
    clipRect(links, oben, links + breite, oben + hoehe) {
        drawRect(Color.White, Offset(links, oben), Size(breite, hoehe))
        val schritt = hoehe * 1.4f
        var x = links - schritt
        while (x < links + breite + schritt) {
            drawPath(
                Path().apply {
                    moveTo(x, oben)
                    lineTo(x + schritt / 2, oben + hoehe / 2)
                    lineTo(x, oben + hoehe)
                    lineTo(x - schritt / 2, oben + hoehe / 2)
                    close()
                },
                farbe,
            )
            x += schritt
        }
    }
    drawRect(farbe, Offset(links, oben), Size(breite, hoehe), style = Stroke(1.dp.toPx()))
}
