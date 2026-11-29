package de.foody.core.designsystem.stil.bayrisch

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.token.AlegreyaFamilie
import de.foody.core.designsystem.token.AlegreyaSansFamilie
import de.foody.core.designsystem.token.UnifrakturFamilie
import de.foody.core.designsystem.token.mitSilbentrennung

/** Schriftstufen Titel (Alegreya) in sp, aus den Größen der Entwürfe zusammengefasst (Review N2, 2026-11-28). */
object BayrischTitel {
    const val ETIKETT = 13f
    const val ZEILE = 15f
    const val KAPITEL = 16f
    const val TITEL = 18f
    const val KOPF = 20f
    const val GROSS = 22f
    const val SCHAU = 26f
}

/** Schriftstufen Text (Alegreya Sans) in sp, aus den Größen der Entwürfe zusammengefasst (Review N2, 2026-11-28). */
object BayrischText {
    const val KLEIN = 12.5f
    const val TEXT = 14f
    const val ZEILE = 15f
}

/**
 * Bausteine des Bayrischen Stils (T) in Immersiv. Der Entwurf setzt UnifrakturCook (Seitentitel), Alegreya und
 * Alegreya Sans. Das Blau ist der gewählte Akzent (auch Grün, Rot oder Braun), Text und Linien das dunkle Braun des Stils.
 */
object Bayrisch {
    /** Creme des Papiers (im Entwurf #FBF6EA) und die Linie darauf (#CDBB9C). */
    val creme = Color(0xFFFBF6EA)
    val linie = Color(0xFFCDBB9C)

    /** Alegreya für Titel, Überschriften und Knöpfe. */
    fun titel(groesse: Float, gewicht: FontWeight = FontWeight.Bold) =
        TextStyle(fontFamily = AlegreyaFamilie, fontWeight = gewicht, fontSize = groesse.sp, lineHeight = (groesse * 1.15f).sp).mitSilbentrennung()

    /** Fraktur (UnifrakturCook) nur für den Seitentitel („Heid“, „’s Standl“, „Eistellunga“). */
    fun fraktur(groesse: Float) =
        TextStyle(fontFamily = UnifrakturFamilie, fontWeight = FontWeight.Bold, fontSize = groesse.sp, lineHeight = (groesse * 1.1f).sp).mitSilbentrennung()

    /** Alegreya Sans für Fließtext und Angaben. */
    fun text(groesse: Float, gewicht: FontWeight = FontWeight.Normal) =
        TextStyle(fontFamily = AlegreyaSansFamilie, fontWeight = gewicht, fontSize = groesse.sp, lineHeight = (groesse * 1.3f).sp).mitSilbentrennung()

    /** Form der Knöpfe (10 dp) und der Karten (14 dp) wie im Entwurf. */
    val knopfForm = RoundedCornerShape(10.dp)
    val kartenForm = RoundedCornerShape(14.dp)
}

/**
 * Schrift der großen Titel in den bayrischen Szenen: Fraktur in Immersiv, in Ruhig wie in den Entwürfen `T-*`
 * Alegreya in derselben Größe.
 */
@Composable
fun bayrischSzenenTitel(groesse: Float): TextStyle = if (FoodyTheme.stil.inszeniert) Bayrisch.fraktur(groesse) else Bayrisch.titel(groesse)

/** Das Blau des Stils: der gewählte Akzent, als Text lesbar ([StilWerte.akzentFarbe]). */
@Composable
fun bayrischBlau(): Color = FoodyTheme.stil.akzentFarbe

/**
 * Knopf des Bayrischen Stils: [voll] = Akzent mit weißer Serife, sonst weiß mit dunklem Rahmen (2 dp). Ecken 10 dp,
 * mindestens 48 dp hoch; TalkBack hört [beschreibung], falls gesetzt.
 */
@Composable
fun BayrischKnopf(
    text: String,
    onKlick: () -> Unit,
    modifier: Modifier = Modifier,
    voll: Boolean = true,
    beschreibung: String? = null,
    aktiv: Boolean = true,
) {
    val f = FoodyTheme.farben
    val form = Bayrisch.knopfForm
    Box(
        modifier.heightIn(min = 48.dp).alpha(if (aktiv) 1f else 0.38f).clip(form)
            .then(if (voll) Modifier.background(bayrischBlau()) else Modifier.background(Color.White).border(2.dp, f.text, form))
            .clickable(enabled = aktiv, role = Role.Button, onClick = onKlick)
            .then(if (beschreibung != null) Modifier.semantics { contentDescription = beschreibung } else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = if (voll) Bayrisch.titel(BayrischTitel.KAPITEL) else Bayrisch.text(BayrischText.ZEILE, FontWeight.Bold),
            color = if (voll) Color.White else f.text,
            textAlign = TextAlign.Center,
        )
    }
}
