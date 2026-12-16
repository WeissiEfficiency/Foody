package de.foody.feature.rezepte.liste

import androidx.compose.runtime.Composable

/**
 * Die Rezeptliste in einem ruhenden Stil (ADR 0025): eine Szene mit derselben Liste, denselben Filtern und Zielen.
 * Die Umsetzungen liegen in `src/stile/` und werden nur mit
 * `-Pfoody.stile` gebaut; sonst liefert `listeSzene()` immer `null`, und die Liste zeigt Milchglas.
 */
internal interface ListeSzene {
    /** [offen]: das Rezept, das daneben offen ist ([nebenDetail], Tablet). */
    @Composable
    fun Zeigen(
        z: ListeZustand,
        aendern: ((ListeFilter) -> ListeFilter) -> Unit,
        zuruecksetzen: () -> Unit,
        onOeffnen: (String) -> Unit,
        onNeu: () -> Unit,
        offen: String?,
        nebenDetail: Boolean,
        onWoche: (String) -> Unit,
    )
}
