package de.foody.feature.rezepte.detail.stil

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.dp
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.core.designsystem.komponenten.ganzzahlDeutsch
import de.foody.core.designsystem.stil.anime.Anime
import de.foody.core.designsystem.stil.anime.AnimeText
import de.foody.core.designsystem.stil.anime.AnimeTitel
import de.foody.core.designsystem.stil.anime.animeSchatten
import de.foody.core.designsystem.stil.bayrisch.Bayrisch
import de.foody.core.designsystem.stil.bayrisch.BayrischText
import de.foody.core.designsystem.stil.bayrisch.BayrischTitel
import de.foody.core.designsystem.stil.bayrisch.bayrischBlau
import de.foody.core.designsystem.stil.edo.Edo
import de.foody.core.designsystem.stil.edo.EdoText
import de.foody.core.designsystem.stil.edo.EdoTitel
import de.foody.core.designsystem.stil.edo.edoShu
import de.foody.core.designsystem.stil.grauen.Grauen
import de.foody.core.designsystem.stil.grauen.GrauenText
import de.foody.core.designsystem.stil.grauen.grauenFraktur
import de.foody.core.designsystem.stil.kreuzer.Kreuzer
import de.foody.core.designsystem.stil.kreuzer.KreuzerMono
import de.foody.core.designsystem.stil.kreuzer.kreuzerAmber
import de.foody.core.designsystem.stil.kreuzer.kreuzerForm
import de.foody.core.designsystem.stil.titelGroesse
import de.foody.domain.Nutrient
import de.foody.domain.NutritionResult
import de.foody.feature.rezepte.detail.DetailZustand
import de.foody.feature.rezepte.detail.naehrwertZeilen
import de.foody.feature.rezepte.detail.zeit
import java.util.Locale
import kotlin.math.min

/*
 * Die Titelblöcke der Rezept-Szenen R–V: je Stil Bild oder Zeichen, Einordnung, Name (für TalkBack die Überschrift)
 * und Angaben. Große Titel wachsen mit der Systemschrift nur bis 130 %.
 */

/** Ganze kcal je Portion („540“); `null` ohne Energiewerte. */
internal fun kcalZahl(z: DetailZustand.Da): String? =
    z.voll.naehrwerte.perServing(Nutrient.ENERGY_KJ)?.let { ganzzahlDeutsch(NutritionResult.kcal(it)) }

/** Minuten des Rezepts („45“); `null` ohne Zeit. */
internal fun minuten(z: DetailZustand.Da): Int? =
    listOfNotNull(z.voll.rezept.prepMinutes, z.voll.rezept.cookMinutes).takeIf { it.isNotEmpty() }?.sum()

private fun anfang(z: DetailZustand.Da) = z.voll.rezept.name.trim().firstOrNull()?.uppercase() ?: "?"

/** R: Comic-Panel mit Speedlines und Anfangsbuchstabe, Pille mit Einordnung, schräger Name, Werte als Abzeichen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AnimeHeld(z: DetailZustand.Da) {
    val f = FoodyTheme.farben
    val r = z.voll.rezept
    val form = RoundedCornerShape(20.dp)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.fillMaxWidth().padding(end = 5.dp, bottom = 5.dp).height(150.dp).animeSchatten(form, f.text, 5.dp)
                .clip(form).background(FoodyTheme.stil.zier).border(2.5.dp, f.text, form).clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) {
            // Ruhig wie im Entwurf ohne Strahlen und Anfangsbuchstabe
            if (FoodyTheme.stil.inszeniert) {
                Canvas(Modifier.fillMaxSize()) {
                    val mitte = Offset(size.width / 2, size.height / 2)
                    for (i in 0 until 16) {
                        val w = Math.toRadians(i * 22.5).toFloat()
                        val ende = Offset(mitte.x + kotlin.math.cos(w) * size.width, mitte.y + kotlin.math.sin(w) * size.width)
                        drawLine(Color.White.copy(alpha = 0.3f), mitte, ende, 3.dp.toPx(), StrokeCap.Round)
                    }
                }
                Text(anfang(z), style = Anime.titel(AnimeTitel.ZIFFER, 0f), color = f.text)
            }
        }
        val pille = listOfNotNull(if (r.favorite) "★ FAVORIT" else null, einordnungGross(z)).joinToString(" · ")
        if (pille.isNotEmpty()) {
            Text(
                pille, Modifier.background(f.text, Anime.pille).padding(horizontal = 10.dp, vertical = 3.dp),
                style = Anime.text(AnimeText.KLEIN, FontWeight.ExtraBold), color = Color.White,
            )
        }
        Text(
            r.name, Modifier.semantics { heading() },
            style = Anime.titel(titelGroesse(26f), 0f).copy(textGeometricTransform = TextGeometricTransform(skewX = -0.1f)), color = f.text,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            minuten(z)?.let { Abzeichen("ZEIT", "$it′", Anime.gelb) }
            kcalZahl(z)?.let { Abzeichen("KCAL/PORT.", it, Color.White) }
        }
    }
}

@Composable
private fun Abzeichen(name: String, wert: String, grund: Color) {
    val f = FoodyTheme.farben
    val form = RoundedCornerShape(12.dp)
    Column(
        Modifier.padding(end = 3.dp, bottom = 3.dp).animeSchatten(form, f.text, 3.dp).background(grund, form).border(2.dp, f.text, form)
            .semantics(mergeDescendants = true) { }.padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Text(name, style = Anime.text(AnimeText.FEIN, FontWeight.ExtraBold), color = f.text)
        Text(wert, style = Anime.titel(AnimeTitel.TITEL, 0f), color = f.text)
    }
}

/** S: Einordnung, Name und Angaben auf Papier, rechts ein Stempel in Zinnober mit dem Anfangsbuchstaben. */
@Composable
internal fun EdoHeld(z: DetailZustand.Da) {
    val f = FoodyTheme.farben
    val r = z.voll.rezept
    val shu = edoShu()
    Row(
        Modifier.fillMaxWidth().background(Edo.papier, Edo.form).border(1.dp, Edo.papierRand, Edo.form).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            einordnungGross(z)?.let { Text(it, style = Edo.kopf(), color = f.nebentext) }
            Text(r.name, Modifier.semantics { heading() }, style = Edo.titel(titelGroesse(26f)), color = f.text)
            val angaben = listOfNotNull(angabenZeile(z), if (r.favorite) "Favorit" else null).joinToString(" · ")
            if (angaben.isNotEmpty()) Text(angaben, style = Edo.text(EdoText.ZEILE), color = f.nebentext)
        }
        // Ruhig wie im Entwurf ohne den Stempel
        if (FoodyTheme.stil.inszeniert) {
            Box(
                Modifier.size(56.dp).rotate(-4f).background(shu, Edo.form).border(2.dp, Color.White.copy(alpha = 0.5f), Edo.form)
                    .clearAndSetSemantics { },
                contentAlignment = Alignment.Center,
            ) { Text(anfang(z), style = Edo.titel(EdoTitel.GROSS), color = Color.White) }
        }
    }
}

/** T: Rautenband in Weiß-Blau, Art und Herz, Name und Angaben. */
@Composable
internal fun BayrischHeld(z: DetailZustand.Da) {
    val f = FoodyTheme.farben
    val r = z.voll.rezept
    val blau = bayrischBlau()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Das Rautenband nur in Immersiv, wie im Entwurf
        if (FoodyTheme.stil.inszeniert) Rautenband(blau)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                (einordnungGross(z) ?: "AUS DA KUCHL"), Modifier.weight(1f),
                style = Bayrisch.text(BayrischText.KLEIN, FontWeight.Bold), color = f.nebentext,
            )
            if (r.favorite) Text("♥", Modifier.clearAndSetSemantics { }, style = Bayrisch.titel(BayrischTitel.GROSS), color = Color(0xFFB8322A))
        }
        Text(r.name, Modifier.semantics { heading() }, style = Bayrisch.titel(titelGroesse(28f)), color = f.text)
        angabenZeile(z)?.let { Text(it, style = Bayrisch.text(BayrischText.ZEILE), color = f.nebentext) }
    }
}

/** Weiß-blaues Rautenband über dem Rezept. */
@Composable
private fun Rautenband(blau: Color) {
    Canvas(Modifier.fillMaxWidth().height(14.dp).clearAndSetSemantics { }) {
        val b = size.height
        var x = 0f
        var i = 0
        while (x < size.width) {
            val raute = Path().apply {
                moveTo(x + b / 2, 0f)
                lineTo(x + b, b / 2)
                lineTo(x + b / 2, b)
                lineTo(x, b / 2)
                close()
            }
            drawPath(raute, if (i % 2 == 0) blau else Color.White)
            x += b * 0.75f
            i++
        }
    }
}

private val PERGAMENT = Grauen.pergament
private val TINTE = Grauen.tinte
private val TINTE_NEBEN = Grauen.tinteNeben
private val BLUT = Color(0xFF5C2318)

/** U: eine Pergamentseite, die im Dunkel glüht: Band, Name, Angaben. */
@Composable
internal fun GrauenHeld(z: DetailZustand.Da) {
    val glut = FoodyTheme.stil.zier
    val r = z.voll.rezept
    val form = RoundedCornerShape(2.dp)
    // Ruhig wie im Entwurf: eine helle Seite ohne den Schein der Glut
    val blatt = if (FoodyTheme.stil.inszeniert) {
        Modifier.shadow(18.dp, form, ambientColor = glut, spotColor = glut).background(PERGAMENT, form)
    } else {
        Modifier.background(Color.White.copy(alpha = 0.45f), form).border(1.dp, FoodyTheme.farben.lichtkante, form)
    }
    Column(
        Modifier.fillMaxWidth().then(blatt)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val band = listOfNotNull(einordnungZeile(z), if (r.favorite) "♦ Favorit" else null).joinToString(" · ")
        if (band.isNotEmpty()) Text(band, style = Grauen.text(GrauenText.TEXT, kursiv = true), color = TINTE_NEBEN)
        // Fraktur-Initiale in getrocknetem Blut (Plan „Zwei Gesichter“, Schritt 3)
        val groesse = titelGroesse(26f)
        Text(grauenFraktur(r.name, BLUT, groesse), Modifier.semantics { heading() }, style = Grauen.name(groesse), color = TINTE)
        angabenZeile(z)?.let { Text(it, style = Grauen.text(GrauenText.ZEILE), color = TINTE_NEBEN) }
    }
}

/** V: Karte mit abgeschnittenen Ecken in Amber: Sektor, Name, FLUGZEIT · ENERGIE · EIWEISS. */
@Composable
internal fun KreuzerHeld(z: DetailZustand.Da) {
    val f = FoodyTheme.farben
    val r = z.voll.rezept
    val amber = kreuzerAmber()
    val form = kreuzerForm()
    // Ruhig wie im Entwurf: eine schlichte Karte ohne Amber, „REZEPT“ statt „SYSTEM“, ZEIT und KCAL
    val inszeniert = FoodyTheme.stil.inszeniert
    Column(
        Modifier.fillMaxWidth().background(if (inszeniert) amber.copy(alpha = 0.07f) else Kreuzer.karteRuhig, form)
            .border(1.dp, if (inszeniert) amber.copy(alpha = 0.45f) else Kreuzer.randRuhig, form)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(kreuzerSektor(z, inszeniert), style = Kreuzer.mono(KreuzerMono.KLEIN, 0.1f), color = f.primaer)
        Text(r.name, Modifier.semantics { heading() }, style = Kreuzer.titel(titelGroesse(24f)), color = f.text)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Kennwert(if (inszeniert) "FLUGZEIT" else "ZEIT", zeit(r.prepMinutes, r.cookMinutes) ?: "–", Modifier.weight(1f))
            Kennwert(if (inszeniert) "ENERGIE" else "KCAL", kcalZahl(z)?.let { "$it kcal" } ?: "–", Modifier.weight(1f))
            Kennwert("EIWEISS", naehrwertZeilen(z.voll, 1).firstOrNull { it.name == "Eiweiß" }?.jePortion ?: "–", Modifier.weight(1f))
        }
    }
}

/** „SYSTEM · ABENDESSEN · FAVORIT“: die Kopfzeile der Karte. */
internal fun kreuzerSektor(z: DetailZustand.Da, inszeniert: Boolean = true): String =
    listOfNotNull(
        if (inszeniert) "SYSTEM" else "REZEPT",
        z.voll.einordnung.mahlzeiten.minByOrNull { it.ordinal }?.anzeigename(),
        if (z.voll.rezept.favorite) "FAVORIT" else null,
    ).joinToString(" · ").uppercase(Locale.GERMAN)

@Composable
private fun Kennwert(name: String, wert: String, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) { }) {
        Text(name, style = Kreuzer.mono(KreuzerMono.FEIN, 0.12f), color = FoodyTheme.farben.nebentext)
        Text(wert, style = Kreuzer.mono(KreuzerMono.ZEILE), color = FoodyTheme.stil.zier)
    }
}
