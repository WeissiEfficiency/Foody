package de.foody.core.designsystem.komponenten

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.bayrisch.rautenband
import de.foody.core.designsystem.stil.edo.Edo
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.designsystem.token.FoodyMasse
import de.foody.core.designsystem.token.ShareTechMonoFamilie
import de.foody.core.designsystem.token.kontrast

/** Ein Kapitel der [Kapitelmarke]: Wort des Stils; [beschreibung] liest TalkBack, wenn das Wort anders lautet („Heid“). */
data class Kapitel(val text: String, val beschreibung: String? = null)

/**
 * Die Zeile oben über den vier Hauptseiten (ADR 0023): links die Kapitel als Reiter (antippen blättert dorthin), rechts
 * „Eintragen“ und das Zahnrad. Ersetzt die Leiste unten; passen die Kapitel nicht in die Breite, lassen sie
 * sich seitlich schieben, statt die Knöpfe zu verdrängen.
 */
@Composable
fun Kapitelmarke(
    kapitel: List<Kapitel>,
    aktiv: Int,
    onKapitel: (Int) -> Unit,
    onEintragen: () -> Unit,
    onEinstellungen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(start = FoodyAbstaende.s2, end = FoodyAbstaende.s1)
            .testTag(KAPITELMARKE_TAG),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            kapitel.forEachIndexed { i, k -> Kapitelwort(k, i == aktiv, i + 1) { onKapitel(i) } }
        }
        RunderKnopf(Icons.Outlined.AddCircleOutline, "Eintragen", onEintragen)
        EinstellungenKnopf(onEinstellungen)
    }
}

/** Deckkraft der Markierung (Grauen, Alter Geschmack): oben am Bildrand, hinter dem Wort (Mitte), unten ausgelaufen. */
internal val MARKIERUNG = listOf(0.45f, 0.2f, 0f)

/** Die Markierung eines Kapitels in [farbe], vom oberen Bildrand ([oben] über der Marke) bis unter das Wort. */
private fun DrawScope.kapitelMarkierung(farbe: Color, oben: Float) {
    val pinsel = Brush.verticalGradient(MARKIERUNG.map { farbe.copy(alpha = it) }, startY = -oben, endY = size.height)
    drawRect(pinsel, Offset(0f, -oben), Size(size.width, size.height + oben))
}

/**
 * Das Etikett eines Kapitels im Anime: ein schräges Schild in [farbe] mit Tuschrand und hartem Schatten in [tinte],
 * wie ein Sticker (Skizze 2026-12-02).
 */
private fun DrawScope.kapitelEtikett(farbe: Color, tinte: Color) {
    val oben = 10.dp.toPx()
    val unten = size.height - 8.dp.toPx()
    val schraeg = (unten - oben) * 0.25f
    val links = 2.dp.toPx()
    val rechts = size.width - 2.dp.toPx()
    val schild = Path().apply {
        moveTo(links + schraeg / 2, oben)
        lineTo(rechts + schraeg / 2, oben)
        lineTo(rechts - schraeg / 2, unten)
        lineTo(links - schraeg / 2, unten)
        close()
    }
    translate(3.dp.toPx(), 3.dp.toPx()) { drawPath(schild, tinte) }
    drawPath(schild, farbe)
    drawPath(schild, tinte, style = Stroke(2.5.dp.toPx()))
}

/**
 * Farbe des Pinselstrichs hinter dem Kapitelwort im Edo: die Zier [zier], so weit zur [tinte] hin abgedunkelt, dass das
 * Wort in Papier darauf lesbar bleibt (4,5 : 1; das helle Moos braucht das).
 */
internal fun kapitelPinsel(zier: Color, tinte: Color): Color {
    var anteil = 0f
    while (anteil < 1f && kontrast(Edo.papier, lerp(zier, tinte, anteil)) < 4.5) anteil += 0.05f
    return lerp(zier, tinte, anteil.coerceAtMost(1f))
}

/** Ein breiter Pinselstrich in [farbe] hinter dem Kapitelwort im Edo, mit ausgefranstem Schwanz (Skizze 2026-12-03). */
private fun DrawScope.kapitelPinselStrich(farbe: Color) {
    val links = -2.dp.toPx()
    val breite = size.width + 4.dp.toPx()
    val oben = size.height / 2 - 14.dp.toPx()
    val hoehe = 28.dp.toPx()

    // Entworfen in einem Feld 100 × 30
    fun x(v: Float) = links + v / 100f * breite
    fun y(v: Float) = oben + v / 30f * hoehe
    val strich = Path().apply {
        moveTo(x(3f), y(9f))
        cubicTo(x(20f), y(4f), x(45f), y(6f), x(70f), y(5f))
        cubicTo(x(95f), y(4f), x(95f), y(6f), x(98f), y(10f))
        cubicTo(x(99f), y(16f), x(97f), y(22f), x(93f), y(25f))
        cubicTo(x(70f), y(27f), x(40f), y(25f), x(12f), y(27f))
        cubicTo(x(5f), y(26f), x(1f), y(20f), x(2f), y(15f))
        close()
    }
    drawPath(strich, farbe)
    val schwanz = Path().apply {
        moveTo(x(60f), y(26f))
        cubicTo(x(75f), y(27f), x(88f), y(28f), x(97f), y(24f))
    }
    drawPath(schwanz, farbe.copy(alpha = 0.6f), style = Stroke(1.5.dp.toPx()))
}

/** Test-Kennzeichen der [Kapitelmarke]. */
const val KAPITELMARKE_TAG = "kapitelmarke"

/**
 * HUD-Klammern um das Kapitelwort im Sternenkreuzer in [farbe], darunter seine [nummer] in Mono (Skizze 2026-12-03).
 */
private fun DrawScope.kapitelKlammern(farbe: Color, nummer: TextLayoutResult) {
    val oben = 9.dp.toPx()
    val unten = size.height - 9.dp.toPx()
    val arm = 7.dp.toPx()
    val rand = 2.dp.toPx()
    for (links in listOf(true, false)) {
        val x = if (links) rand else size.width - rand
        val innen = if (links) x + arm else x - arm
        drawPath(
            Path().apply {
                moveTo(innen, oben)
                lineTo(x, oben)
                lineTo(x, unten)
                lineTo(innen, unten)
            },
            farbe,
            style = Stroke(2.dp.toPx()),
        )
    }
    drawText(nummer, topLeft = Offset((size.width - nummer.size.width) / 2f, size.height - nummer.size.height - 1.dp.toPx()))
}

/**
 * Ein Kapitelwort: das aktive fett in der Hauptfarbe mit einem kurzen Strich in der Zier des Stils darunter. Beim
 * Grauen und im Alten Geschmack statt des Strichs eine Markierung in der Zier, die vom oberen Bildrand herabläuft und
 * unter dem Wort ausläuft (Necronomicon in Blut, Skizze 2026-12-01; Ominös grün glimmend, Alter Geschmack im Akzent,
 * 2026-12-02); im Anime liegt es auf einem schrägen Etikett in der Zier ([kapitelEtikett]). Das Wort steht dann in
 * der Textfarbe. Im Edo liegt es in Papier auf einem Pinselstrich in der Zier ([kapitelPinselStrich]); im Bayrischen
 * liegt statt des Strichs ein Band weiß-blauer Rauten in der Zier darunter ([rautenband]); im Sternenkreuzer steht es
 * in der Textfarbe zwischen HUD-Klammern in Holo-Blau, darunter die [nummer] ([kapitelKlammern]).
 */
@Composable
private fun Kapitelwort(k: Kapitel, gewaehlt: Boolean, nummer: Int, onKlick: () -> Unit) {
    val farben = FoodyTheme.farben
    val strich = FoodyTheme.stil.zier
    val markiert = gewaehlt && FoodyTheme.stil.stil.let { it == FoodyStil.GRAUEN || it == FoodyStil.SAGE }
    val etikett = gewaehlt && FoodyTheme.stil.stil == FoodyStil.ANIME
    val pinsel = gewaehlt && FoodyTheme.stil.stil == FoodyStil.EDO
    val rauten = gewaehlt && FoodyTheme.stil.stil == FoodyStil.BAYRISCH
    val klammern = gewaehlt && FoodyTheme.stil.stil == FoodyStil.KREUZER
    val messer = rememberTextMeasurer()
    val oben = WindowInsets.safeDrawing.getTop(LocalDensity.current).toFloat()
    Box(
        Modifier
            .heightIn(min = FoodyMasse.tippflaeche)
            .then(if (markiert) Modifier.drawBehind { kapitelMarkierung(strich, oben) } else Modifier)
            .then(if (etikett) Modifier.drawBehind { kapitelEtikett(strich, farben.text) } else Modifier)
            .then(if (pinsel) Modifier.drawBehind { kapitelPinselStrich(kapitelPinsel(strich, farben.text)) } else Modifier)
            .then(
                if (klammern) {
                    Modifier.drawBehind {
                        val ziffer = messer.measure(
                            nummer.toString().padStart(2, '0'),
                            TextStyle(fontFamily = ShareTechMonoFamilie, fontSize = 10.sp, letterSpacing = 0.1.em, color = strich),
                        )
                        kapitelKlammern(strich, ziffer)
                    }
                } else {
                    Modifier
                },
            )
            .selectable(selected = gewaehlt, onClick = onKlick, role = Role.Tab)
            .then(if (k.beschreibung != null) Modifier.semantics { contentDescription = k.beschreibung } else Modifier)
            .padding(horizontal = FoodyAbstaende.s2),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            k.text,
            Modifier.drawBehind {
                if (rauten) {
                    val rand = 2.dp.toPx()
                    rautenband(strich, -rand, size.height + 1.dp.toPx(), size.width + 2 * rand, 7.dp.toPx())
                } else if (gewaehlt && !markiert && !etikett && !pinsel && !klammern) {
                    val y = size.height + 3.dp.toPx()
                    drawLine(strich, Offset(size.width * 0.15f, y), Offset(size.width * 0.85f, y), 2.dp.toPx(), StrokeCap.Round)
                }
            },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (gewaehlt) FontWeight.Bold else FontWeight.Medium,
            color = if (pinsel) Edo.papier else if (markiert || etikett || klammern) farben.text else if (gewaehlt) farben.primaer else farben.nebentext,
            maxLines = 1,
        )
    }
}
