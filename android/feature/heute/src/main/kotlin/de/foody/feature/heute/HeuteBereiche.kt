package de.foody.feature.heute

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import de.foody.core.data.heute.GeplanteMahlzeit
import de.foody.core.data.heute.OffenerEinkauf
import de.foody.core.data.heute.RezeptKurz
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.GlasFlaeche
import de.foody.core.designsystem.komponenten.Abschnittskopf
import de.foody.core.designsystem.komponenten.Augenbraue
import de.foody.core.designsystem.komponenten.FoodyFrage
import de.foody.core.designsystem.komponenten.FoodyKnopf
import de.foody.core.designsystem.komponenten.Kachel
import de.foody.core.designsystem.komponenten.KartenAktion
import de.foody.core.designsystem.komponenten.KnopfArt
import de.foody.core.designsystem.komponenten.LeererZustandZeile
import de.foody.core.designsystem.komponenten.MakroUntergrenzen
import de.foody.core.designsystem.komponenten.Naehrwertbalken
import de.foody.core.designsystem.komponenten.RezeptkarteGross
import de.foody.core.designsystem.komponenten.SyncAnzeige
import de.foody.core.designsystem.komponenten.SyncStatus
import de.foody.core.designsystem.komponenten.Zuckerzeile
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.core.designsystem.komponenten.kcalText
import de.foody.core.designsystem.komponenten.portionenText
import de.foody.core.designsystem.komponenten.rezeptBild
import de.foody.core.designsystem.komponenten.slotName
import de.foody.core.designsystem.komponenten.ueberschrift
import de.foody.core.designsystem.stil.stilText
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.designsystem.token.GlasStufe
import de.foody.feature.heute.tagebuch.SofortStart
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DATUM = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)

/**
 * Augenbraue mit Datum, Titel und Sync-Status (nur verbunden).
 */
@Composable
internal fun HeuteKopf(datum: LocalDate?, sync: SyncAnzeige?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2),
    ) {
        Column(Modifier.weight(1f)) {
            datum?.let { Augenbraue(DATUM.format(it)) }
            val titel = stilText("Heute", anime = "Heute!", bayrisch = "Heid", grauen = "Das Auge", kreuzer = "Tagessystem")
            Text(
                titel, Modifier.ueberschrift().semantics { contentDescription = "Heute" },
                style = MaterialTheme.typography.headlineLarge, color = FoodyTheme.farben.text,
            )
        }
        sync?.let { SyncStatus(it) }
    }
}

@Composable
internal fun NaechsteMahlzeitKarte(n: NaechsteMahlzeit, aktionen: HeuteAktionen) {
    val m = n.mahlzeit
    RezeptkarteGross(
        titel = m.titel,
        meta = meta(m.portionen, m.kcalJePortion, m.zeitMinuten),
        onKlick = { aktionen.onRezept(m.rezeptId) },
        augenbraue = "${slotName(m.slot)} · ${if (n.morgen) "Morgen" else "Heute"}",
        bild = rezeptBild(m.bild),
        aktion = KartenAktion("Kochen") { aktionen.onKochen(m.rezeptId, m.portionen) },
    )
}

@Composable
internal fun InspirationKarte(r: RezeptKurz, onRezept: (String) -> Unit) {
    RezeptkarteGross(
        titel = r.titel,
        meta = meta(null, r.kcalJePortion, r.zeitMinuten),
        onKlick = { onRezept(r.id) },
        augenbraue = "Inspiration",
        bild = rezeptBild(r.bild),
        aktion = KartenAktion("Ansehen") { onRezept(r.id) },
    )
}

/** „2 Portionen · 717 kcal je Portion · 30 Min.“ – fehlende Angaben entfallen. */
internal fun meta(portionen: Int?, kcal: Int?, minuten: Int?): String = listOfNotNull(
    portionen?.let(::portionenText),
    kcal?.let { "$it kcal je Portion" },
    minuten?.let { "$it Min." },
).joinToString(" · ")

/** Tagebuch-Karte wie im Entwurf: Titel und „Alle Einträge“ in der Karte, Bilanz, Einträge je Mahlzeit, geplante Mahlzeiten hervorgehoben. */
@Composable
internal fun TagebuchBereich(t: TagebuchHeute, foto: Boolean, aktionen: HeuteAktionen) {
    GlasFlaeche(GlasStufe.DICHT, Modifier.fillMaxWidth()) {
        Column(Modifier.padding(FoodyAbstaende.s4), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s3)) {
            TagebuchBilanz(t, "Tagebuch", aktionen)
            t.mahlzeiten.forEach { MahlzeitZeilen(it, aktionen) }
            EintragenKnoepfe(foto, aktionen)
        }
    }
}

/**
 * Eintragen in höchstens drei Tipps (V6): „Eintragen“ (Erfassen mit Suche), „Scannen“ (gleich der Strichcode-Scanner)
 * und „Foto“ (gleich die Kamera der Fotoerkennung); ohne Fotoerkennung ([foto] `false`, etwa auf dem Tablet ohne Modell)
 * an dessen Stelle „Nährwerte“ (gleich die Kamera für die Nährwerttabelle). Drei gleich breite, gleich hohe Knöpfe.
 */
@Composable
internal fun EintragenKnoepfe(foto: Boolean, aktionen: HeuteAktionen, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
        val knopf = Modifier.weight(1f).fillMaxHeight()
        FoodyKnopf("Eintragen", { aktionen.onEintragen(null) }, knopf.testTag(HEUTE_EINTRAGEN), art = KnopfArt.UMRISS, kompakt = true)
        FoodyKnopf("Scannen", { aktionen.onSofort(SofortStart.SCANNEN) }, knopf.testTag(HEUTE_SCANNEN), art = KnopfArt.UMRISS, kompakt = true)
        if (foto) {
            FoodyKnopf("Foto", { aktionen.onSofort(SofortStart.FOTO) }, knopf.testTag(HEUTE_FOTO), art = KnopfArt.UMRISS, kompakt = true)
        } else {
            // „Nährwerttabelle“ bräche auf dem Handy mitten im Wort um; TalkBack liest, was der Knopf tut
            FoodyKnopf(
                "Nährwerte", { aktionen.onSofort(SofortStart.TABELLE) },
                knopf.testTag(HEUTE_TABELLE).semantics { contentDescription = "Nährwerttabelle fotografieren" }, art = KnopfArt.UMRISS, kompakt = true,
            )
        }
    }
}

/** Test-Tags der drei Knöpfe zum Eintragen auf Heute. */
const val HEUTE_EINTRAGEN = "heute-eintragen"
const val HEUTE_SCANNEN = "heute-scannen"
const val HEUTE_FOTO = "heute-foto"
const val HEUTE_TABELLE = "heute-tabelle"

/**
 * Bilanz des Tages für Heute auf dem Tablet (links): eigene Karte mit „Bilanz“ und „Alle Einträge“; die Mahlzeiten
 * stehen dort rechts.
 */
@Composable
internal fun TagebuchBilanzKarte(t: TagebuchHeute, aktionen: HeuteAktionen) {
    GlasFlaeche(GlasStufe.DICHT, Modifier.fillMaxWidth()) {
        Column(Modifier.padding(FoodyAbstaende.s4), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s3)) {
            TagebuchBilanz(t, "Bilanz", aktionen)
        }
    }
}

@Composable
private fun TagebuchBilanz(t: TagebuchHeute, titel: String, aktionen: HeuteAktionen) {
    Abschnittskopf(titel, linkText = "Alle Einträge", onLink = aktionen.onAlleEintraege)
    Naehrwertbalken(
        t.summe.kcal, t.ziel, t.summe.eiweiss, t.summe.kohlenhydrate, t.summe.fett,
        vollstaendig = t.summe.vollstaendig, untergrenzen = MakroUntergrenzen.aus(t.summe),
    )
    Zuckerzeile(t.zucker)
}

/** Geplant, noch nicht eingetragen: hervorgehoben mit „Gegessen?“ wie im Entwurf ([name] ist die Mahlzeit). */
@Composable
internal fun VorschlagZeile(name: String, v: GeplanteMahlzeit, onGegessen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(FoodyTheme.formen.mittel).background(FoodyTheme.farben.primaerBehaelter.copy(alpha = 0.6f))
            .padding(horizontal = FoodyAbstaende.s3, vertical = FoodyAbstaende.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Augenbraue("$name · geplant", farbe = FoodyTheme.farben.aufPrimaerBehaelter)
            Text(v.titel, style = MaterialTheme.typography.bodyLarge, color = FoodyTheme.farben.aufPrimaerBehaelter)
        }
        FoodyKnopf("Gegessen?", onGegessen)
    }
}

@Composable
private fun MahlzeitZeilen(a: MahlzeitAbschnitt, aktionen: HeuteAktionen) {
    val name = a.mahlzeit.anzeigename()
    // Plan-Eintrag, zu dem gerade „Gegessen?“ gefragt wird; übersteht Drehen
    var frage by rememberSaveable { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s1)) {
        if (a.eintraege.isNotEmpty() || a.vorschlaege.isEmpty()) Augenbraue(name)
        a.eintraege.forEach { e ->
            // TalkBack liest erst den Namen, dann „um 12:40“ (wie in den Stilen), obwohl die Uhrzeit vorne steht
            Row(Modifier.semantics { isTraversalGroup = true }, verticalAlignment = Alignment.CenterVertically) {
                e.uhrzeit?.let {
                    val zeit = uhrzeitText(it)
                    Text(
                        zeit,
                        Modifier.padding(end = FoodyAbstaende.s2).semantics {
                            traversalIndex = 1f
                            contentDescription = "um $zeit"
                        },
                        style = MaterialTheme.typography.bodyMedium, color = FoodyTheme.farben.nebentext,
                    )
                }
                Text(e.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = FoodyTheme.farben.text)
                Spacer(Modifier.padding(FoodyAbstaende.s1))
                Text(kcalText(e.kcal, e.vollstaendig), style = MaterialTheme.typography.titleSmall, color = FoodyTheme.farben.text)
            }
        }
        a.vorschlaege.forEach { v -> VorschlagZeile(name, v) { frage = v.planEintragId } }
        a.vorschlaege.firstOrNull { it.planEintragId == frage }?.let { v -> GegessenFrage(a.mahlzeit, v, aktionen) { frage = null } }
        if (a.eintraege.isEmpty() && a.vorschlaege.isEmpty()) {
            LeererZustandZeile("Noch kein $name", "Eintragen", { aktionen.onEintragen(a.mahlzeit) })
        }
    }
}

/** Bis zu sechs offene Artikel der jüngsten Liste als Kacheln, zwei je Reihe. */
@Composable
internal fun EinkaufBereich(e: OffenerEinkauf, onEinkauf: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
        Abschnittskopf("Einkauf", linkText = "${e.anzahl} offen", onLink = { onEinkauf(e.listeId) })
        e.artikel.take(MAX_KACHELN).chunked(2).forEach { reihe ->
            Row(horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
                reihe.forEach { a -> Kachel(a.name, a.menge.orEmpty(), { onEinkauf(e.listeId) }, Modifier.weight(1f)) }
                if (reihe.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private const val MAX_KACHELN = 6
