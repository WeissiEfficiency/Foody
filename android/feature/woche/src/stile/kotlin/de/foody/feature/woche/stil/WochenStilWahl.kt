package de.foody.feature.woche.stil

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import de.foody.core.data.woche.WochenAnsicht
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.feature.woche.WocheSageAktionen
import de.foody.feature.woche.WochenStil
import java.time.LocalDate

/** Die Woche des gewählten ruhenden Stils; `null` bei Milchglas. */
@Composable
internal fun wochenStil(): WochenStil? {
    val werte = FoodyTheme.stil
    if (werte.stil == FoodyStil.MILCHGLAS) return null
    val szene = if (werte.szene(FoodyStil.SAGE)) FoodyStil.SAGE else WocheSzene.aktuell()
    return remember(werte.stil, werte.inszeniert, szene) { StilWoche(werte.stil, werte.inszeniert, szene) }
}

private class StilWoche(private val stil: FoodyStil, private val inszeniert: Boolean, private val szene: FoodyStil?) : WochenStil {
    override val hatSzene: Boolean get() = szene != null

    @Composable
    override fun Szene(woche: WochenAnsicht?, heute: LocalDate, zeigtHeute: Boolean, aktionen: WocheSageAktionen, unten: Dp) {
        when (szene) {
            null -> Unit
            FoodyStil.SAGE -> WocheSage(woche, heute, zeigtHeute, aktionen, unten)
            else -> WocheStil(szene, woche, heute, zeigtHeute, aktionen, unten)
        }
    }

    override fun tagKuerzel(tag: LocalDate): String = planenTag(stil, tag, inszeniert)

    @Composable
    override fun Einleitung() {
        if (FoodyTheme.stil.immersiv(FoodyStil.SAGE)) {
            Text(
                "Für jeden leeren Tag wählt das Grimoire ein Mahl, das du länger nicht hattest.",
                style = MaterialTheme.typography.bodyLarge, color = FoodyTheme.farben.nebentext,
            )
        }
        planenEinleitung()?.let { (satz, schrift) -> Text(satz, style = schrift, color = FoodyTheme.farben.nebentext) }
    }

    @Composable
    override fun Vorschlag(tag: LocalDate, tagText: String, name: String?, gewaehlt: Boolean, nr: Int, onUmschalten: () -> Unit, onNeu: () -> Unit) =
        VorschlagStil(tag, tagText, name, gewaehlt, nr, onUmschalten, onNeu)
}
