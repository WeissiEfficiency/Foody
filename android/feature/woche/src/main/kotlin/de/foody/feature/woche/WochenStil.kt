package de.foody.feature.woche

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import de.foody.core.data.woche.PlanEintrag
import de.foody.core.data.woche.WochenAnsicht
import java.time.LocalDate

/**
 * Die Woche in einem ruhenden Stil (ADR 0025). Die Umsetzungen liegen in `src/stile/` und werden nur mit
 * `-Pfoody.stile` gebaut; sonst liefert `wochenStil()` immer `null`, und die Woche zeigt Milchglas.
 */
internal interface WochenStil {
    /** Ob der Stil statt der Liste eine eigene Szene zeigt ([Szene]). */
    val hatSzene: Boolean

    /** Die Szene der Woche; die Blätter (Mahlzeit, Wahl, Füllen) bleiben in der Route. */
    @Composable
    fun Szene(woche: WochenAnsicht?, heute: LocalDate, zeigtHeute: Boolean, aktionen: WocheSageAktionen, unten: Dp)

    /** Wochentag auf der Planen-Seite und in den Vorschlägen in der Art des Stils („月“, „MO“, „Mo“). */
    fun tagKuerzel(tag: LocalDate): String

    /** Sätze über den Vorschlägen von „Leere Tage füllen“. */
    @Composable
    fun Einleitung()

    /** Ein Vorschlag in der Zeile des Stils: Tag, Rezept, „↻“; Antippen wählt ab und wieder an. */
    @Composable
    fun Vorschlag(tag: LocalDate, tagText: String, name: String?, gewaehlt: Boolean, nr: Int, onUmschalten: () -> Unit, onNeu: () -> Unit)
}

/** Was eine Szene der Woche auslösen kann; die Blätter (Mahlzeit, Wahl, Füllen) liegen weiter in der Route. */
internal class WocheSageAktionen(
    val onBlaettern: (Long) -> Unit,
    val onHeute: () -> Unit,
    val onEintrag: (PlanEintrag) -> Unit,
    val onPlus: (LocalDate) -> Unit,
    val onFuellen: () -> Unit,
)
