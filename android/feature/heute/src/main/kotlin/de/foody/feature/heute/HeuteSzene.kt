package de.foody.feature.heute

import androidx.compose.runtime.Composable

/**
 * Die Startseite in einem ruhenden Stil (ADR 0025): eine Szene mit demselben Zustand und denselben Aktionen. Die
 * Umsetzungen liegen in `src/stile/` und werden nur mit `-Pfoody.stile` gebaut; sonst liefert `heuteSzene()` immer
 * `null`, und Heute zeigt Milchglas.
 */
internal interface HeuteSzene {
    /** [tag]: der Tag daneben, nur auf breitem Schirm. */
    @Composable
    fun Zeigen(zustand: HeuteZustand?, aktionen: HeuteAktionen, tag: HeuteTag?)
}
