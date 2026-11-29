package de.foody.core.designsystem.stil.sage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.KnopfArt
import de.foody.core.designsystem.token.CinzelFamilie
import de.foody.core.designsystem.token.EbGaramondFamilie
import de.foody.core.designsystem.token.mitSilbentrennung

/**
 * Schriftstufen der Titel (Cinzel, meist Versalien) in sp. Die Entwürfe nutzten 20 Größen in halben Schritten; die Skala
 * fasst sie zu Stufen zusammen, keine Größe weicht um mehr als 1 sp ab (Review N2, 2026-11-28).
 */
enum class SageTitel(val sp: Float) {
    /** Kleine Versalien: Marken, Untertitel, Zählungen. */
    MARKE(10.5f),

    /** Beschriftungen von Knöpfen, Reitern und Feldern. */
    ETIKETT(12f),

    /** Namen in Zeilen und Menüs, Hauptknöpfe. */
    ZEILE(15f),

    /** Kopf eines Abschnitts oder einer Karte. */
    KAPITEL(16f),

    /** Titel einer Seite oder eines Blatts. */
    TITEL(20f),

    /** Seitenkopf. */
    KOPF(22f),

    /** Große Namen (Rezept, Szene). */
    GROSS(26f),

    /** Größter Schmucktitel. */
    SCHAU(30f),

    /** Schrittzahl im Kochmodus. */
    ZIFFER(64f),
}

/** Schriftstufen des Fließtexts (EB Garamond) in sp; wie [SageTitel] aus den 14 Größen der Entwürfe zusammengefasst. */
enum class SageText(val sp: Float) {
    /** Winzige Zeichen in Kacheln (Raute, Zahl). */
    FEIN(11f),

    /** Nebenzeilen und Hinweise. */
    KLEIN(14f),

    /** Fließtext. */
    TEXT(15f),

    /** Text in Zeilen und Feldern. */
    ZEILE(16f),

    /** Hervorgehobene Zeilen (Posten, Einträge). */
    BETONT(17f),

    /** Große Werte. */
    GROSS(20f),

    /** Text eines Kochschritts. */
    SCHRITT(26f),
}

/**
 * Bausteine der Düsteren Sage (Stil Q), die mehrere Screens in Immersiv teilen: Schriften in den Größen des Entwurfs,
 * der helle Titelton, Seitenkopf, Hauptknopf mit Goldschimmer, Nebenknopf und die Raute als Markierung. Alle Farben
 * kommen aus dem Theme (Akzent = `FoodyTheme.stil.zier`), damit die vier Akzente und der Kontrast-Test gelten.
 */
object Sage {
    /** Cinzel in der Stufe [groesse] mit Laufweite [abstand] (em), wie im Entwurf. */
    fun titel(groesse: SageTitel, abstand: Float, gewicht: FontWeight = FontWeight.SemiBold) =
        TextStyle(fontFamily = CinzelFamilie, fontWeight = gewicht, fontSize = groesse.sp.sp, letterSpacing = abstand.em).mitSilbentrennung()

    /** EB Garamond in der Stufe [groesse]. */
    fun text(groesse: SageText, kursiv: Boolean = false) = TextStyle(
        fontFamily = EbGaramondFamilie,
        fontSize = groesse.sp.sp,
        lineHeight = (groesse.sp * 1.3f).sp,
        fontStyle = if (kursiv) FontStyle.Italic else FontStyle.Normal,
    ).mitSilbentrennung()

    /** Feuer der Laternen, Glut und Flammen (im Entwurf #F59E0B). */
    val feuer = Color(0xFFF59E0B)
}

/** Heller Ton für Titel und Zahlen (im Entwurf #F4EEDD), aus dem Text des Stils. */
@Composable
fun sageHell(): Color = lerp(FoodyTheme.farben.text, Color.White, 0.4f)

/**
 * Seitenkopf: Überzeile und Titel in Cinzel (Titel im Akzent), rechts Platz für Zahl und Knöpfe, darunter eine Linie.
 * TalkBack hört [beschreibung] (der normale Seitenname) statt des Titels der Sage.
 */
@Composable
fun SageKopf(unter: String, titel: String, beschreibung: String, modifier: Modifier = Modifier, rechts: @Composable RowScope.() -> Unit = {}) {
    val f = FoodyTheme.farben
    Row(
        modifier.fillMaxWidth().drawBehind { drawLine(f.lichtkante, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
            .padding(bottom = 10.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(unter, style = Sage.titel(SageTitel.MARKE, 0.26f, FontWeight.Medium), color = f.nebentext)
            Text(
                titel,
                Modifier.semantics {
                    heading()
                    contentDescription = beschreibung
                },
                style = Sage.titel(SageTitel.SCHAU, 0.1f),
                color = FoodyTheme.farben.primaer,
            )
        }
        rechts()
    }
}

/** Hauptknopf: Rahmen im Akzent, Goldschimmer zur Mitte, Cinzel in Versalien ([schrift]); mindestens 50 dp hoch. */
@Composable
fun SageHauptknopf(
    text: String,
    beschreibung: String,
    onKlick: () -> Unit,
    modifier: Modifier = Modifier,
    schrift: TextStyle = Sage.titel(SageTitel.ZEILE, 0.18f),
    aktiv: Boolean = true,
) {
    val glut = if (aktiv) FoodyTheme.stil.zier else FoodyTheme.farben.lichtkante
    Box(
        modifier.fillMaxWidth().heightIn(min = 50.dp).border(1.dp, glut)
            .background(Brush.horizontalGradient(listOf(glut.copy(alpha = 0f), glut.copy(alpha = 0.24f), glut.copy(alpha = 0f))))
            .clickable(enabled = aktiv, role = Role.Button, onClick = onKlick)
            .semantics(mergeDescendants = true) { contentDescription = beschreibung }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = schrift, color = if (aktiv) sageHell() else FoodyTheme.farben.nebentext, textAlign = TextAlign.Center)
    }
}

/** Nebenknopf: schmaler Rahmen in der Kantenfarbe, Cinzel klein ([schrift] etwa groß für Pfeile, [farbe] für Warnungen); mindestens 48 dp hoch. */
@Composable
fun SageNebenknopf(
    text: String,
    beschreibung: String,
    onKlick: () -> Unit,
    modifier: Modifier = Modifier,
    akzent: Boolean = false,
    schrift: TextStyle = Sage.titel(SageTitel.ETIKETT, 0.12f),
    farbe: Color? = null,
) {
    val f = FoodyTheme.farben
    Box(
        modifier.heightIn(min = 48.dp).border(1.dp, if (akzent) FoodyTheme.stil.zier else f.lichtkante)
            .clickable(role = Role.Button, onClick = onKlick)
            .semantics(mergeDescendants = true) { contentDescription = beschreibung }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = schrift, color = farbe ?: if (akzent) f.primaer else f.text, textAlign = TextAlign.Center)
    }
}

/** Raute als Markierung: Rahmen im Akzent, [gefuellt] = ausgefüllt; [glanz] leuchtet (heute). Nur Grafik. */
@Composable
fun SageRaute(groesse: Dp, gefuellt: Boolean, modifier: Modifier = Modifier, fuellung: Color = FoodyTheme.stil.zier, glanz: Boolean = false) {
    val glut = FoodyTheme.stil.zier
    Box(
        modifier.size(groesse).rotate(45f)
            .then(if (glanz) Modifier.shadow(10.dp, RectangleShape, ambientColor = fuellung, spotColor = fuellung) else Modifier)
            .background(if (gefuellt) fuellung else Color.Transparent)
            .border(1.5.dp, glut),
    )
}

/** Feine Linie unter einer Zeile, in der Farbe der Balkenspur. */
fun Modifier.sageLinieUnten(farbe: Color): Modifier =
    drawBehind { drawLine(farbe, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }

/**
 * [de.foody.core.designsystem.komponenten.FoodyKnopf] in der Düsteren Sage: eckig, Cinzel; Primär mit Rahmen im Akzent
 * und Goldschimmer, Umriss mit feiner Kante, Text nur in Akzentfarbe. Mindestens 48 dp hoch, inaktiv gedämpft.
 */
@Composable
internal fun SageKnopf(text: String, onKlick: () -> Unit, modifier: Modifier, art: KnopfArt, aktiv: Boolean) {
    val f = FoodyTheme.farben
    val glut = FoodyTheme.stil.zier
    val primaer = art == KnopfArt.PRIMAER
    val rand = when {
        art == KnopfArt.TEXT -> null
        !aktiv -> f.balkenSpur
        primaer -> glut
        else -> f.lichtkante
    }
    val schimmer = Brush.horizontalGradient(listOf(glut.copy(alpha = 0.06f), glut.copy(alpha = 0.26f), glut.copy(alpha = 0.06f)))
    Box(
        modifier.heightIn(min = 48.dp)
            .then(if (rand != null) Modifier.border(1.dp, rand) else Modifier)
            .then(if (primaer && aktiv) Modifier.background(schimmer) else Modifier)
            .clickable(enabled = aktiv, role = Role.Button, onClick = onKlick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = Sage.titel(if (primaer) SageTitel.ZEILE else SageTitel.ETIKETT, 0.12f),
            color = when {
                !aktiv -> f.nebentext
                primaer -> sageHell()
                art == KnopfArt.UMRISS -> f.text
                else -> f.primaer
            },
            textAlign = TextAlign.Center,
        )
    }
}
