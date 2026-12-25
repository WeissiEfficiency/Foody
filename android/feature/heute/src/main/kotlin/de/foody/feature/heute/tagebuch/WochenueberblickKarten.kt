package de.foody.feature.heute.tagebuch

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.foody.core.data.wochentagKurz
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.GlasFlaeche
import de.foody.core.designsystem.komponenten.Abschnittskopf
import de.foody.core.designsystem.komponenten.FoodyKnopf
import de.foody.core.designsystem.komponenten.KnopfArt
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.core.designsystem.komponenten.ganzzahlDeutsch
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.designsystem.token.FoodyMasse
import de.foody.core.designsystem.token.GlasStufe
import de.foody.domain.Nutrient
import de.foody.domain.TagArt
import de.foody.domain.Tagesziele
import de.foody.domain.UeberblickTag
import de.foody.domain.WertStand
import de.foody.domain.WochenWert
import de.foody.domain.Wochenueberblick
import java.time.LocalDate

/** Feste Breiten rechts neben den Balken („mind. 10.800 kcal“, „mind. 1.250 %“): Nur gleich lange Spuren lassen sich vergleichen. */
private val TAG_WERT = 128.dp
private val PROZENT_WERT = 88.dp

/** So viel Prozent des Höchstwerts passen auf den Balken; sein Strich steht damit bei zwei Dritteln. */
private const val HOECHSTWERT_SPUR = 150

@Composable
private fun Karte(titel: String, unterzeile: String? = null, inhalt: @Composable ColumnScope.() -> Unit) {
    GlasFlaeche(GlasStufe.DICHT, Modifier.fillMaxWidth(), unschaerfeErlaubt = false) {
        Column(Modifier.padding(FoodyAbstaende.s4), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
            Column {
                Abschnittskopf(titel)
                unterzeile?.let { Klein(it) }
            }
            inhalt()
        }
    }
}

@Composable
private fun Klein(text: String, modifier: Modifier = Modifier, farbe: Color = FoodyTheme.farben.nebentext) =
    Text(text, modifier, style = MaterialTheme.typography.labelMedium, color = farbe)

/** Sieben Tage mit ihren kcal als Balken; der Strich darin ist das Ziel des Tages. Antippen (Pfeil rechts) öffnet den Tag im Tagebuch. */
@Composable
internal fun TageKarte(w: Wochenueberblick, ziele: Tagesziele, heute: LocalDate, onTag: (LocalDate) -> Unit) {
    // Der längste Balken bzw. das höchste Ziel füllt die Breite
    val voll = w.tage.maxOf { maxOf(it.kcal ?: 0, ziele.am(it.datum) ?: 0) }.coerceAtLeast(1)
    Karte(WochenueberblickTexte.TAGE, strichText(w.tage.map { ziele.am(it.datum) })) {
        Column {
            w.tage.forEachIndexed { i, t ->
                if (i > 0) HorizontalDivider(color = FoodyTheme.farben.balkenSpur)
                TagZeile(t, heute, voll, ziele.am(t.datum)) { onTag(t.datum) }
            }
        }
    }
}

@Composable
private fun TagZeile(t: UeberblickTag, heute: LocalDate, voll: Int, ziel: Int?, onKlick: () -> Unit) {
    val f = FoodyTheme.farben
    val beschreibung = t.satz(ziel, heute)
    val istHeute = t.datum == heute
    Row(
        Modifier.fillMaxWidth().heightIn(min = FoodyMasse.tippflaeche).clickable(onClickLabel = "im Tagebuch öffnen", onClick = onKlick)
            .semantics(mergeDescendants = true) { contentDescription = beschreibung },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2),
    ) {
        Text(
            "${wochentagKurz(t.datum)} ${t.datum.dayOfMonth}.", Modifier.width(52.dp), style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (istHeute) FontWeight.Bold else null, color = if (t.art == TagArt.EINTRAEGE) f.text else f.nebentext, maxLines = 1,
        )
        val kcal = t.kcal
        if (kcal == null) {
            Text(t.standText(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = f.nebentext)
        } else {
            BalkenMitStrich(kcal.toFloat() / voll, f.primaer, ziel?.let { it.toFloat() / voll }, Modifier.weight(1f))
            Text(
                t.standText(), Modifier.width(TAG_WERT), style = MaterialTheme.typography.bodyMedium, color = f.text, textAlign = TextAlign.End,
                maxLines = 1,
            )
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, Modifier.size(18.dp), tint = f.nebentext)
    }
}

/** [Balken] mit einem Strich bei [strich] (0 bis 1), der oben und unten übersteht: Tagesziel oder Höchstwert; `null` ohne. */
@Composable
private fun BalkenMitStrich(anteil: Float, farbe: Color, strich: Float?, modifier: Modifier = Modifier) {
    val strichFarbe = FoodyTheme.farben.text
    Box(
        modifier.drawWithContent {
            drawContent()
            if (strich != null) {
                val x = (size.width * strich).coerceAtMost(size.width - 1.dp.toPx())
                drawLine(strichFarbe, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
            }
        }.padding(vertical = 3.dp),
    ) { Balken(anteil, farbe) }
}

/** Balken von 0 bis 1 auf der Spur; darüber bleibt er voll. */
@Composable
private fun Balken(anteil: Float, farbe: Color, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(FoodyTheme.farben.balkenSpur)) {
        if (anteil > 0f) Box(Modifier.fillMaxWidth(anteil.coerceIn(0f, 1f)).height(8.dp).clip(CircleShape).background(farbe))
    }
}

/** Energie und Makros im Durchschnitt über die Tage mit Einträgen; zählt der laufende Tag mit, steht es dabei. */
@Composable
internal fun DurchschnittKarte(w: Wochenueberblick, ziele: Tagesziele, heute: LocalDate) = Karte(
    WochenueberblickTexte.DURCHSCHNITT, schnittText(w.tageMitEintraegen, mitHeute = w.tage.any { it.datum == heute && it.art == TagArt.EINTRAEGE }),
) {
    val f = FoodyTheme.farben
    // Verglichen wird mit dem Ziel derselben Tage, aus denen der Durchschnitt kommt
    val ziel = ziele.ueber(w.tage.filter { it.art == TagArt.EINTRAEGE }.map { it.datum })
    val untergrenze = w.werte[Nutrient.ENERGY_KJ]?.untergrenze == true
    val beschreibung = kcalSchnittSatz(w.kcalProTag, untergrenze, ziel)
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = beschreibung }) {
        Text(kcalSchnittText(w.kcalProTag, untergrenze), style = MaterialTheme.typography.headlineSmall, color = f.text)
        Klein(listOfNotNull("pro Tag", ziel?.text()).joinToString())
    }
    listOf(Nutrient.PROTEIN_G, Nutrient.CARBS_G, Nutrient.FAT_G).forEach { NaehrstoffZeile(w.werte.getValue(it)) }
}

/**
 * Alle 18 Vitamine und Mineralstoffe in der Reihenfolge von [Wochenueberblick.mikronaehrstoffe]; ist keiner bekannt, ein
 * Satz, woran das liegt, statt 18-mal „unbekannt“.
 */
@Composable
internal fun MikroKarte(w: Wochenueberblick) {
    if (w.mikronaehrstoffe.all { it.stand == WertStand.UNBEKANNT }) {
        Karte(WochenueberblickTexte.MIKROS) {
            Text(WochenueberblickTexte.KEINE_MIKROS, style = MaterialTheme.typography.bodyMedium, color = FoodyTheme.farben.text)
        }
        return
    }
    Karte(WochenueberblickTexte.MIKROS, if (w.verglichen) WochenueberblickTexte.VERGLEICH else WochenueberblickTexte.NUR_MENGEN) {
        w.mikronaehrstoffe.forEach { NaehrstoffZeile(it) }
    }
}

/** Ballaststoffe und Salz mit ihrem Richtwert, Zucker und gesättigte Fettsäuren als Menge. */
@Composable
internal fun WeitereKarte(w: Wochenueberblick) = Karte(WochenueberblickTexte.WEITERE, weitereUntertitel(w)) {
    listOf(Nutrient.FIBER_G, Nutrient.SUGAR_G, Nutrient.SALT_G, Nutrient.SATURATED_FAT_G).forEach { NaehrstoffZeile(w.werte.getValue(it)) }
}

/** Ohne Geschlecht und Alter gibt es keine Referenzwerte (Regel 54): Hinweis mit Weg in die Einstellungen. */
@Composable
internal fun OhneProfilKarte(onEinstellungen: () -> Unit) {
    GlasFlaeche(GlasStufe.DICHT, Modifier.fillMaxWidth(), unschaerfeErlaubt = false) {
        Column(Modifier.padding(FoodyAbstaende.s4), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
            Text(WochenueberblickTexte.OHNE_PROFIL, style = MaterialTheme.typography.bodyMedium, color = FoodyTheme.farben.text)
            FoodyKnopf(WochenueberblickTexte.ZUM_PROFIL, onEinstellungen, art = KnopfArt.UMRISS)
        }
    }
}

/**
 * Ein Nährstoff: Name und Menge pro Tag, mit Vergleich darunter ein Balken mit Prozent, dann klein, was dazu zu sagen
 * ist („ganz bekannt für 82 % der kcal“). Der Balken eines Höchstwerts (Salz) hat einen Strich an der Grenze, die anderen
 * füllen sich bis zum Referenzwert. Der Bildschirmleser liest einen Satz; jeder Stand steht auch als Text da.
 */
@Composable
private fun NaehrstoffZeile(w: WochenWert) {
    val f = FoodyTheme.farben
    val beschreibung = w.satz()
    val ueber = w.stand == WertStand.UEBER_HOECHSTWERT
    val warnung = FoodyTheme.stil.warnung
    Column(
        Modifier.fillMaxWidth().padding(vertical = FoodyAbstaende.s1).semantics(mergeDescendants = true) { contentDescription = beschreibung },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
            Text(w.naehrstoff.anzeigename(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = f.text)
            Text(w.mengeText(), style = MaterialTheme.typography.bodyMedium, color = if (w.proTag == null) f.nebentext else f.text)
        }
        w.prozent?.let { prozent ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
                if (w.referenz?.art?.hoechstens == true) {
                    val spur = maxOf(prozent, HOECHSTWERT_SPUR).toFloat()
                    BalkenMitStrich(prozent / spur, if (ueber) warnung else f.primaer, 100 / spur, Modifier.weight(1f))
                } else {
                    Balken(prozent / 100f, f.primaer, Modifier.weight(1f))
                }
                Text(
                    w.prozentText().orEmpty(), Modifier.width(PROZENT_WERT), style = MaterialTheme.typography.labelMedium, color = f.text,
                    textAlign = TextAlign.End, maxLines = 1,
                )
            }
        }
        w.hinweisText()?.let { Klein(it, farbe = if (ueber) warnung else f.nebentext) }
    }
}
