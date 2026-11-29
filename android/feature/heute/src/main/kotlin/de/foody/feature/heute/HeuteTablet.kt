package de.foody.feature.heute

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.core.designsystem.komponenten.ueberLeiste
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilAktion
import de.foody.core.designsystem.stil.sage.Sage
import de.foody.core.designsystem.stil.sage.SageNebenknopf
import de.foody.core.designsystem.stil.sage.SageText
import de.foody.core.designsystem.stil.szenenWort
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.designsystem.token.FoodyBreiten
import de.foody.domain.Mahlzeit
import de.foody.feature.heute.stil.TagebuchSageGruppen
import de.foody.feature.heute.stil.TagebuchStilGruppen
import de.foody.feature.heute.stil.TagebuchSzene
import de.foody.feature.heute.stil.tagebuchArt
import de.foody.feature.heute.tagebuch.TagZustand
import de.foody.feature.heute.tagebuch.TagebuchMahlzeiten

/**
 * Der Tag für die rechte Spalte von Heute auf dem Tablet: die Einträge wie in „Alle Einträge“ ([zustand], `null`
 * solange er lädt) und deren Ändern und Löschen. Die App reicht ihn nur in der breiten Ansicht herein.
 */
data class HeuteTag(
    val zustand: TagZustand?,
    val onAendern: (TagebuchEintragEntity) -> Unit,
    val onLoeschen: (TagebuchEintragEntity) -> Unit,
)

/** Test-Tags der beiden Spalten auf dem Tablet. */
internal const val HEUTE_LINKS = "heute-links"
internal const val HEUTE_RECHTS = "heute-rechts"

/**
 * Zwei Spalten für Heute ab [FoodyBreiten.zweispaltig]: höchstens [FoodyBreiten.zweiBereiche] breit und mittig, beide
 * gleich breit, jede scrollt für sich. Ränder wie in [HeuteRahmen] (oben außer [statusLeiste] = false unter der
 * Statusleiste, unten Platz für die Leiste, [innen] ist der Rand des Stils). Den Hintergrund über die ganze Breite
 * zeichnet der Aufrufer dahinter. [links] und [rechts] bekommen den Modifier ihrer Spalte.
 */
@Composable
internal fun HeuteZweiSpalten(
    modifier: Modifier = Modifier,
    statusLeiste: Boolean = true,
    innen: PaddingValues = PaddingValues(0.dp),
    links: @Composable (Modifier) -> Unit,
    rechts: @Composable (Modifier) -> Unit,
) {
    val linksGerollt = rememberScrollState()
    val rechtsGerollt = rememberScrollState()
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Row(
            Modifier.widthIn(max = FoodyBreiten.zweiBereiche).fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s5),
        ) {
            val rand = Modifier
                .then(if (statusLeiste) Modifier.statusBarsPadding() else Modifier)
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .padding(innen)
                .padding(bottom = ueberLeiste(PLATZ_FUER_LEISTE))
            links(Modifier.weight(1f).fillMaxHeight().verticalScroll(linksGerollt).then(rand).testTag(HEUTE_LINKS))
            rechts(Modifier.weight(1f).fillMaxHeight().verticalScroll(rechtsGerollt).then(rand).testTag(HEUTE_RECHTS))
        }
    }
}

/**
 * Die Mahlzeiten des Tages wie in „Alle Einträge“ des aktuellen Stils, unter jeder Mahlzeit ihre geplanten mit
 * „Gegessen?“ ([GeplantZeilen]). Ohne geladenen Tag bleibt sie leer.
 */
@Composable
internal fun HeuteTagListe(tag: HeuteTag, heute: TagebuchHeute?, aktionen: HeuteAktionen) {
    val z = tag.zustand ?: return
    val eintragen: (Mahlzeit) -> Unit = { aktionen.onEintragen(it) }
    val unter: @Composable (Mahlzeit) -> Unit = { m -> GeplantZeilen(heute, m, aktionen) }
    // Wie „Alle Einträge“ (TagebuchTagRoute): Sage mit ihrer Chronik, die Stile R–V mit ihren Gruppen, sonst Karten
    val szene = TagebuchSzene.aktuell()
    when {
        FoodyTheme.stil.szene(FoodyStil.SAGE) -> TagebuchSageGruppen(z, tag.onAendern, tag.onLoeschen, eintragen, unter)
        szene != null -> TagebuchStilGruppen(szene, z, tag.onAendern, tag.onLoeschen, eintragen, unter)
        else -> TagebuchMahlzeiten(z, tag.onAendern, tag.onLoeschen, eintragen, unter)
    }
}

/**
 * Geplante, noch nicht eingetragene Gerichte der Mahlzeit [mahlzeit] mit „Gegessen?“ im Knopf des Stils; die
 * Rückfrage ist [GegessenFrage] (übersteht Drehen).
 */
@Composable
internal fun GeplantZeilen(heute: TagebuchHeute?, mahlzeit: Mahlzeit, aktionen: HeuteAktionen) {
    val vorschlaege = heute?.mahlzeiten?.firstOrNull { it.mahlzeit == mahlzeit }?.vorschlaege.orEmpty()
    if (vorschlaege.isEmpty()) return
    var frage by rememberSaveable(mahlzeit) { mutableStateOf<String?>(null) }
    val name = mahlzeit.anzeigename()
    val szene = TagebuchSzene.aktuell()
    vorschlaege.forEach { v ->
        val fragen = { frage = v.planEintragId }
        val beschreibung = "$name geplant: ${v.titel}. Gegessen?"
        when {
            FoodyTheme.stil.szene(FoodyStil.SAGE) -> StilGeplant(v.titel, Sage.text(SageText.BETONT)) {
                SageNebenknopf(szenenWort("VERZEHRT?", "GEGESSEN?"), beschreibung, fragen, akzent = true)
            }
            szene != null -> StilGeplant(v.titel, tagebuchArt(szene, FoodyTheme.stil.inszeniert).text(15.5f)) {
                StilAktion("Gegessen?", fragen, beschreibung = beschreibung, voll = true)
            }
            else -> VorschlagZeile(name, v, fragen)
        }
    }
    vorschlaege.firstOrNull { it.planEintragId == frage }?.let { v -> GegessenFrage(mahlzeit, v, aktionen) { frage = null } }
}

/** Zeile „<Gericht> · geplant“ in der Schrift des Stils, rechts dessen Knopf. */
@Composable
private fun StilGeplant(titel: String, schrift: TextStyle, knopf: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("$titel · geplant", Modifier.weight(1f), style = schrift, color = FoodyTheme.farben.nebentext)
        knopf()
    }
}
