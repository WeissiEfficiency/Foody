package de.foody.feature.heute.stil

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilAktion
import de.foody.core.designsystem.stil.sage.Sage
import de.foody.core.designsystem.stil.sage.SageNebenknopf
import de.foody.core.designsystem.stil.sage.SageText
import de.foody.core.designsystem.stil.szenenWort
import de.foody.domain.Mahlzeit
import de.foody.feature.heute.HeuteAktionen
import de.foody.feature.heute.HeuteSzene
import de.foody.feature.heute.HeuteTag
import de.foody.feature.heute.HeuteZustand
import de.foody.feature.heute.tagebuch.ErfassenStil
import de.foody.feature.heute.tagebuch.TagZustand
import de.foody.feature.heute.tagebuch.TagebuchAnsicht
import de.foody.feature.heute.tagebuch.Werkzeug
import java.time.LocalDate

/** Die Szene der Startseite: die des gewählten Stils, wenn er eine zeigt; sonst `null` (Milchglas, Ruhig). */
@Composable
internal fun heuteSzene(): HeuteSzene? {
    val stil = FoodyTheme.stil.stil
    if (stil == FoodyStil.MILCHGLAS || !FoodyTheme.stil.szene(stil)) return null
    return remember(stil) { StilHeute(stil) }
}

private class StilHeute(private val stil: FoodyStil) : HeuteSzene {
    @Composable
    override fun Zeigen(zustand: HeuteZustand?, aktionen: HeuteAktionen, tag: HeuteTag?) = when (stil) {
        FoodyStil.SAGE -> HeuteSage(zustand, aktionen, tag = tag)
        FoodyStil.GRAUEN -> HeuteGrauen(zustand, aktionen, tag = tag)
        FoodyStil.KREUZER -> HeuteKreuzer(zustand, aktionen, tag = tag)
        FoodyStil.BAYRISCH -> HeuteBayrisch(zustand, aktionen, tag = tag)
        FoodyStil.ANIME -> HeuteAnime(zustand, aktionen, tag = tag)
        FoodyStil.EDO -> HeuteEdo(zustand, aktionen, tag = tag)
        FoodyStil.MILCHGLAS -> Unit
    }
}

/** Das Tagebuch: die Chronik der Sage, eine der Szenen R–V oder `null` (Milchglas, Ruhig). */
@Composable
internal fun tagebuchAnsicht(): TagebuchAnsicht? {
    val stil = if (FoodyTheme.stil.szene(FoodyStil.SAGE)) FoodyStil.SAGE else TagebuchSzene.aktuell() ?: return null
    val inszeniert = FoodyTheme.stil.inszeniert
    return remember(stil, inszeniert) { StilTagebuch(stil, inszeniert) }
}

private class StilTagebuch(private val stil: FoodyStil, private val inszeniert: Boolean) : TagebuchAnsicht {
    private val sage get() = stil == FoodyStil.SAGE

    @Composable
    override fun Seite(
        datum: LocalDate,
        heute: LocalDate,
        zustand: TagZustand?,
        onDatum: (LocalDate) -> Unit,
        onWahl: () -> Unit,
        onAendern: (TagebuchEintragEntity) -> Unit,
        onLoeschen: (TagebuchEintragEntity) -> Unit,
        onEintragen: (Mahlzeit?) -> Unit,
        onZurueck: (() -> Unit)?,
    ) = if (sage) {
        TagebuchSage(datum, heute, zustand, onDatum, onWahl, onAendern, onLoeschen, onEintragen, onZurueck)
    } else {
        TagebuchStil(stil, datum, heute, zustand, onDatum, onWahl, onAendern, onLoeschen, onEintragen, onZurueck)
    }

    @Composable
    override fun Gruppen(
        z: TagZustand,
        onAendern: (TagebuchEintragEntity) -> Unit,
        onLoeschen: (TagebuchEintragEntity) -> Unit,
        onEintragen: (Mahlzeit) -> Unit,
        unter: @Composable (Mahlzeit) -> Unit,
    ) = if (sage) {
        TagebuchSageGruppen(z, onAendern, onLoeschen, onEintragen, unter)
    } else {
        TagebuchStilGruppen(stil, z, onAendern, onLoeschen, onEintragen, unter)
    }

    @Composable
    override fun Geplant(titel: String, beschreibung: String, onFragen: () -> Unit) = if (sage) {
        StilGeplant(titel, Sage.text(SageText.BETONT)) {
            SageNebenknopf(szenenWort("VERZEHRT?", "GEGESSEN?"), beschreibung, onFragen, akzent = true)
        }
    } else {
        StilGeplant(titel, tagebuchArt(stil, inszeniert).text(15.5f)) {
            StilAktion("Gegessen?", onFragen, beschreibung = beschreibung, voll = true)
        }
    }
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

/** Erfassen in Sage Immersiv: die Wege als Inventarfelder, Abschnitte und Treffer im Stil; sonst `null`. */
@Composable
internal fun erfassenStil(): ErfassenStil? = SageErfassen.takeIf { FoodyTheme.stil.immersiv(FoodyStil.SAGE) }

private object SageErfassen : ErfassenStil {
    @Composable
    override fun Werkzeuge(felder: List<Werkzeug?>) = SageWerkzeuge(felder)

    @Composable
    override fun Abschnitt(text: String) = SageAbschnitt(text)

    @Composable
    override fun Treffer(titel: String, info: String?, onWahl: () -> Unit) = SageTreffer(titel, info, onWahl)
}
