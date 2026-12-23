package de.foody.feature.heute.tagebuch

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.foody.core.data.datumKurz
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.GlasFlaeche
import de.foody.core.designsystem.komponenten.FoodyKnopf
import de.foody.core.designsystem.komponenten.FoodyMenue
import de.foody.core.designsystem.komponenten.FoodyMenuePunkt
import de.foody.core.designsystem.komponenten.KnopfArt
import de.foody.core.designsystem.komponenten.LeererZustandZeile
import de.foody.core.designsystem.komponenten.MakroUntergrenzen
import de.foody.core.designsystem.komponenten.Zuckerstand
import de.foody.core.designsystem.komponenten.Zuckerzeile
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.core.designsystem.komponenten.ganzzahlDeutsch
import de.foody.core.designsystem.komponenten.grammText
import de.foody.core.designsystem.komponenten.kcalStand
import de.foody.core.designsystem.komponenten.kcalText
import de.foody.core.designsystem.komponenten.kcalZahl
import de.foody.core.designsystem.komponenten.makroSatz
import de.foody.core.designsystem.komponenten.ueberschrift
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.designsystem.token.FoodyMasse
import de.foody.core.designsystem.token.GlasStufe
import de.foody.domain.Mahlzeit
import de.foody.domain.zielAnteil
import de.foody.feature.heute.uhrzeit
import de.foody.feature.heute.uhrzeitText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Tagesbilanz wie im Entwurf: Ring mit den kcal (mit Tagesziel als Anteil, sonst voll), daneben Eiweiß, KH und Fett
 * als Balken. Makroziele gibt es nicht; die Balken zeigen den Anteil an der Energie des Tages. [untergrenzen]: Makros,
 * deren Summe nur eine Untergrenze ist („mind.“, Regel 43).
 */
@Composable
internal fun TagBilanz(
    kcal: Int,
    ziel: Int?,
    eiweiss: Int,
    kh: Int,
    fett: Int,
    vollstaendig: Boolean = true,
    zucker: Zuckerstand? = null,
    untergrenzen: MakroUntergrenzen = MakroUntergrenzen(),
) {
    val f = FoodyTheme.farben
    val hatZiel = ziel != null && ziel > 0
    val anteil = zielAnteil(kcal, ziel) ?: if (kcal > 0) 1f else 0f
    val beschreibung = kcalStand(kcal, ziel, vollstaendig) +
        ": " + makroSatz(eiweiss, kh, fett, untergrenzen = untergrenzen)
    val energie = (eiweiss * 4 + kh * 4 + fett * 9).coerceAtLeast(1)
    GlasFlaeche(GlasStufe.DICHT, Modifier.fillMaxWidth()) {
        Column(Modifier.padding(FoodyAbstaende.s4), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s3)) {
            Row(
                Modifier.semantics(mergeDescendants = true) { contentDescription = beschreibung },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s5),
            ) {
                Box(Modifier.size(RING), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(RING)) {
                        val strich = RING_STRICH.toPx()
                        val stil = Stroke(strich, cap = StrokeCap.Round)
                        drawArc(f.balkenSpur, -90f, 360f, false, style = Stroke(strich))
                        if (anteil > 0f) drawArc(f.primaer, -90f, 360f * anteil, false, style = stil)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(kcalZahl(kcal, vollstaendig), style = MaterialTheme.typography.headlineSmall, color = f.text)
                        Text(
                            if (hatZiel) "von ${ganzzahlDeutsch(ziel)} kcal" else "kcal",
                            style = MaterialTheme.typography.labelSmall,
                            color = f.nebentext,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s3)) {
                    MakroBalken("Eiweiß", grammText(eiweiss, untergrenzen.eiweiss), eiweiss * 4f / energie, f.makro.eiweiss)
                    MakroBalken("KH", grammText(kh, untergrenzen.kohlenhydrate), kh * 4f / energie, f.makro.kohlenhydrate)
                    MakroBalken("Fett", grammText(fett, untergrenzen.fett), fett * 9f / energie, f.makro.fett)
                }
            }
            zucker?.let { Zuckerzeile(it) }
        }
    }
}

/** Der Kalorienring (Durchmesser, Strichbreite) und die Höhe der Balken daneben. */
private val RING = 128.dp
private val RING_STRICH = 14.dp
private val BALKEN = 6.dp

@Composable
private fun MakroBalken(name: String, gramm: String, anteil: Float, farbe: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s1)) {
        Row {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = FoodyTheme.farben.text)
            Text(gramm, style = MaterialTheme.typography.labelMedium, color = FoodyTheme.farben.nebentext)
        }
        Box(Modifier.fillMaxWidth().height(BALKEN).clip(CircleShape).background(FoodyTheme.farben.balkenSpur)) {
            if (anteil > 0f) Box(Modifier.fillMaxWidth(anteil.coerceIn(0f, 1f)).height(BALKEN).clip(CircleShape).background(farbe))
        }
    }
}

/**
 * Eine Mahlzeit als Glaskarte: Titel in Fraunces mit der kcal-Summe, die Einträge (Antippen ändert, der Papierkorb
 * löscht), ohne Einträge ein gestrichelter Platz „Noch nichts eingetragen · Eintragen“.
 */
@Composable
internal fun MahlzeitKarte(
    a: TagAbschnitt,
    datum: LocalDate,
    heute: LocalDate,
    onAendern: (TagebuchEintragEntity) -> Unit,
    onLoeschen: (TagebuchEintragEntity) -> Unit,
    aktionen: MahlzeitAktionen = MahlzeitAktionen(),
    onEintragen: () -> Unit,
) {
    val summe = a.eintraege.sumOf { it.werte().kcal ?: 0 }
    val vollstaendig = a.eintraege.all { it.vollstaendig && it.werte().kcal != null }
    GlasFlaeche(GlasStufe.DICHT, Modifier.fillMaxWidth(), unschaerfeErlaubt = false) {
        Column(Modifier.padding(FoodyAbstaende.s4), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    a.mahlzeit.anzeigename(),
                    Modifier.weight(1f).ueberschrift(),
                    style = MaterialTheme.typography.titleLarge,
                    color = FoodyTheme.farben.text,
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(kcalText(summe, vollstaendig), style = MaterialTheme.typography.labelLarge, color = FoodyTheme.farben.nebentext)
                    mahlzeitZucker(a.eintraege)?.let {
                        Text(it, style = MaterialTheme.typography.labelMedium, color = FoodyTheme.farben.nebentext)
                    }
                }
                if (a.eintraege.isNotEmpty()) MahlzeitMenue(a.mahlzeit) { aktionen.onAlsVorlage(datum, a) }
            }
            a.eintraege.forEach { e ->
                HorizontalDivider(color = FoodyTheme.farben.balkenSpur)
                EintragKartenZeile(e, onAendern = { onAendern(e) }, onLoeschen = { onLoeschen(e) })
            }
            if (a.eintraege.isEmpty()) {
                LeererZustandZeile("Noch nichts eingetragen", "Eintragen", onEintragen)
                SchnellKnoepfe(a, datum, heute, aktionen)
            }
        }
    }
}

/** Menü ⋮ einer Mahlzeit mit Einträgen: „Als Vorlage speichern“ (Regel 52). */
@Composable
private fun MahlzeitMenue(mahlzeit: Mahlzeit, onAlsVorlage: () -> Unit) {
    var offen by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { offen = true }) {
            Icon(Icons.Outlined.MoreVert, contentDescription = "Weitere Aktionen für ${mahlzeit.anzeigename()}", tint = FoodyTheme.farben.nebentext)
        }
        FoodyMenue(offen, onSchliessen = { offen = false }) {
            FoodyMenuePunkt("Als Vorlage speichern", { offen = false; onAlsVorlage() })
        }
    }
}

/** Unter einer leeren Mahlzeit: „Wie gestern“ (Regel 51) und ihre Vorlagen (Regel 52), je ein Tipp. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SchnellKnoepfe(a: TagAbschnitt, datum: LocalDate, heute: LocalDate, aktionen: MahlzeitAktionen) {
    if (a.wieAm == null && a.vorlagen.isEmpty()) return
    val name = a.mahlzeit.anzeigename()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
        a.wieAm?.let { quelle ->
            val beschreibung = "$name ${wieAmBeschreibung(quelle, datum, heute)} übernehmen"
            FoodyKnopf(
                wieAmText(quelle, datum, heute), { aktionen.onWieAm(datum, a) },
                Modifier.semantics { contentDescription = beschreibung }, art = KnopfArt.UMRISS, kompakt = true,
            )
        }
        a.vorlagen.forEach { v ->
            FoodyKnopf(
                v.name, { aktionen.onVorlage(datum, a, v) },
                Modifier.semantics { contentDescription = "Vorlage ${v.name} als $name eintragen" }, art = KnopfArt.UMRISS, kompakt = true,
            )
        }
    }
}

/**
 * Zeile in der Mahlzeitkarte: Name, darunter Herkunft der Werte und Menge ([herkunftZeile], Regel 43), rechts die kcal
 * und der Papierkorb.
 */
@Composable
internal fun EintragKartenZeile(e: TagebuchEintragEntity, onAendern: () -> Unit, onLoeschen: () -> Unit) {
    val zeit = e.uhrzeit()?.let(::uhrzeitText)
    Row(
        Modifier.fillMaxWidth().heightIn(min = FoodyMasse.tippflaeche).clickable(onClickLabel = "ändern", onClick = onAendern)
            .semantics(mergeDescendants = true) { contentDescription = "${e.name}${zeit?.let { ", um $it" }.orEmpty()} ändern" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        zeit?.let {
            Text(it, Modifier.padding(end = FoodyAbstaende.s2), style = MaterialTheme.typography.bodyMedium, color = FoodyTheme.farben.nebentext)
        }
        Column(Modifier.weight(1f)) {
            Text(e.name, style = MaterialTheme.typography.bodyLarge, color = FoodyTheme.farben.text)
            herkunftZeile(e)?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = FoodyTheme.farben.nebentext) }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(kcalText(e.werte().kcal, e.vollstaendig), style = MaterialTheme.typography.titleSmall, color = FoodyTheme.farben.text)
            mahlzeitZucker(listOf(e))?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = FoodyTheme.farben.nebentext) }
        }
        IconButton(onClick = onLoeschen) {
            Icon(Icons.Outlined.Delete, contentDescription = "${e.name} löschen", tint = FoodyTheme.farben.nebentext)
        }
    }
}

/** Knopftext für „Wie gestern“ (Regel 51): „Wie gestern“ heute vom Vortag, sonst mit Datum („Wie am Mo 21.12.“). */
internal fun wieAmText(quelle: LocalDate, datum: LocalDate, heute: LocalDate): String =
    if (datum == heute && quelle == heute.minusDays(1)) "Wie gestern" else "Wie am ${datumKurz(quelle)}"

private val TAG_AUSGESCHRIEBEN = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)

/** Wie [wieAmText] für den Bildschirmleser, das Datum ausgeschrieben („wie am Montag, 21. Dezember“). */
internal fun wieAmBeschreibung(quelle: LocalDate, datum: LocalDate, heute: LocalDate): String =
    if (datum == heute && quelle == heute.minusDays(1)) "wie gestern" else "wie am ${TAG_AUSGESCHRIEBEN.format(quelle)}"
