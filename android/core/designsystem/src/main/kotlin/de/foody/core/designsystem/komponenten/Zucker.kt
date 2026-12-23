package de.foody.core.designsystem.komponenten

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.designsystem.token.FoodyMasse

/**
 * Zucker des Tages gegen den Richtwert ([de.foody.domain.zuckerRichtwert], Regel 36). [vollstaendig] `false`: Bei
 * einem Eintrag ist der Zucker unbekannt, die Summe ist dann „mind.“.
 */
@Immutable
data class Zuckerstand(val gramm: Int, val richtwert: Int, val vollstaendig: Boolean = true) {
    /** Füllung des Balkens 0–1; darüber voll. */
    val anteil: Float get() = if (richtwert > 0) (gramm.toFloat() / richtwert).coerceIn(0f, 1f) else 0f

    /** Über dem Richtwert (genau am Richtwert noch nicht). */
    val ueber: Boolean get() = richtwert > 0 && gramm > richtwert

    /** „32“, unvollständig „mind. 32“. */
    val zahl: String get() = (if (vollstaendig) "" else "mind. ") + ganzzahlDeutsch(gramm)

    /** „32 / 50 g“. */
    val stand: String get() = "$zahl / ${ganzzahlDeutsch(richtwert)} g"

    /** So liest TalkBack den Zucker überall. */
    val satz: String
        get() = "Zucker ${if (vollstaendig) "" else "mindestens "}$gramm von $richtwert Gramm Richtwert" +
            if (ueber) ", über dem Richtwert" else ""
}

/** Erklärung des Richtwerts: beim Antippen des Zuckers ([ZuckerInfo]). */
const val ZUCKER_INFO =
    "Richtwert: 10 % deines kcal-Ziels, ohne Ziel 50 g. Zucker aus Obst und Milch zählt mit – deshalb ist er bewusst streng."

/** Hinweis unter dem kcal-Ziel in den Einstellungen. */
fun zuckerHinweis(richtwert: Int): String = "Zucker-Richtwert: $richtwert g (10 % des Ziels; Obst und Milch zählen mit)"

/**
 * Macht [inhalt] (die Zuckerzeile eines Stils) antippbar: Ein Tipp erklärt den Richtwert ([ZUCKER_INFO]). TalkBack liest
 * [stand] als einen Satz (statt der einzelnen Texte); die Fläche ist mindestens 48 dp hoch.
 */
@Composable
fun ZuckerInfo(
    stand: Zuckerstand,
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(FoodyAbstaende.s1, Alignment.CenterVertically),
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    inhalt: @Composable ColumnScope.() -> Unit,
) {
    var offen by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier
            .heightIn(min = FoodyMasse.tippflaeche)
            // Zusammengefasst statt geleert: TalkBack liest den Satz, die Texte bleiben für Prüfungen sichtbar
            .semantics(mergeDescendants = true) {
                contentDescription = stand.satz
                role = Role.Button
                onClick(ERKLAEREN) {
                    offen = true
                    true
                }
            }
            .clickable(onClickLabel = ERKLAEREN) { offen = true },
        verticalArrangement = verticalArrangement,
        horizontalAlignment = horizontalAlignment,
        content = inhalt,
    )
    if (offen) {
        AlertDialog(
            onDismissRequest = { offen = false },
            title = { Text("Zucker") },
            text = { Text(ZUCKER_INFO) },
            confirmButton = { FoodyKnopf("Verstanden", { offen = false }, art = KnopfArt.TEXT) },
        )
    }
}

private const val ERKLAEREN = "Richtwert erklären"

/**
 * Balken bis zum Richtwert auf [spur]: gestreift in [farbe] (Zucker ist ein Teil der Kohlenhydrate, Standard deren
 * Farbe), über dem Richtwert voll in der [Warnfarbe][de.foody.core.designsystem.stil.StilWerte.warnung].
 */
@Composable
fun ZuckerBalken(
    stand: Zuckerstand,
    spur: Color,
    modifier: Modifier = Modifier,
    hoehe: Dp = 6.dp,
    form: Shape = RectangleShape,
    farbe: Color = FoodyTheme.farben.makro.kohlenhydrate,
) {
    val warnung = FoodyTheme.stil.warnung
    Box(
        modifier.fillMaxWidth().height(hoehe).clip(form).background(spur).drawBehind {
            if (stand.ueber) drawRect(warnung) else zuckerStreifen(farbe, stand.anteil)
        },
    )
}

/** Zeichnet [anteil] der Breite in [farbe] mit Schrägstreifen in [hell] (Standard: [farbe] aufgehellt). */
fun DrawScope.zuckerStreifen(farbe: Color, anteil: Float, hell: Color = lerp(farbe, Color.White, 0.45f)) {
    val breite = size.width * anteil.coerceIn(0f, 1f)
    if (breite <= 0f) return
    drawRect(farbe, size = Size(breite, size.height))
    val abstand = 7.dp.toPx()
    val strich = 2.5.dp.toPx()
    clipRect(right = breite) {
        var x = -size.height
        while (x < breite) {
            drawLine(hell, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = strich)
            x += abstand
        }
    }
}

/**
 * Zuckerzeile im Milchglas (Heute und Tagebuch): „Zucker“ und „32 / 50 g Richtwert“, darunter der [ZuckerBalken].
 * Über dem Richtwert „64 / 50 g · über Richtwert“ in der Warnfarbe.
 */
@Composable
fun Zuckerzeile(stand: Zuckerstand, modifier: Modifier = Modifier) {
    val f = FoodyTheme.farben
    ZuckerInfo(stand, modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Zucker", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = f.text)
            Text(
                buildAnnotatedString {
                    if (stand.ueber) {
                        withStyle(SpanStyle(color = FoodyTheme.stil.warnung)) { append("${stand.stand} · über Richtwert") }
                    } else {
                        append(stand.stand)
                        withStyle(SpanStyle(color = f.nebentext)) { append(" Richtwert") }
                    }
                },
                style = MaterialTheme.typography.bodyMedium, color = f.text,
            )
        }
        ZuckerBalken(stand, f.balkenSpur, form = CircleShape, modifier = Modifier.clipToBounds())
    }
}
