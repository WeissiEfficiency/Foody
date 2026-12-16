package de.foody.feature.rezepte.detail

import androidx.compose.runtime.Composable

/**
 * Ein Rezept in einem ruhenden Stil (ADR 0025): eine Szene mit demselben Zustand und denselben Aktionen.
 * Die Umsetzungen liegen in `src/stile/` und werden nur mit
 * `-Pfoody.stile` gebaut; sonst liefert `detailSzene()` immer `null`, und das Rezept zeigt Milchglas.
 */
internal interface DetailSzene {
    @Composable
    fun Zeigen(z: DetailZustand.Da, a: DetailAktionen)
}
