package de.foody.feature.einkauf

import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.runtime.Composable
import de.foody.core.data.einkauf.EinkaufsAnsicht

/**
 * Der Einkauf in einem ruhenden Stil (ADR 0025). Die Umsetzungen liegen in `src/stile/` und werden nur mit
 * `-Pfoody.stile` gebaut; sonst liefert `einkaufStil()` immer `null`, und der Einkauf zeigt Milchglas.
 */
internal interface EinkaufStil {
    /** Kopf, Posten und „Hinzufügen“ als Szene des Stils; sonst die normale Ansicht in seinen Farben (Ruhig). */
    val hatSzene: Boolean

    /** Die Abteilungs-Pillen unter „Hinzufügen“; `null` ohne Szene (dann die Klappliste). */
    val pillen: PillenAussehen?

    /** Kopf der Szene; ihr Knopf „Listen“ ist der einzige Weg zu den Listen. */
    fun kopf(raster: LazyGridScope, ansicht: EinkaufsAnsicht?, onListen: () -> Unit)

    /** Die offenen und gekauften Posten der Szene. */
    fun posten(raster: LazyGridScope, ansicht: EinkaufsAnsicht?, onUmschalten: (String, Boolean) -> Unit, onDetails: (String) -> Unit)

    /** Neue Liste, Abgleich und Frühere als eigene Seite mit den Reitern [LISTEN_REITER]; [inhalt] ist das Blatt. */
    @Composable
    fun Listen(blatt: Blatt, mitZeitraum: Boolean, onReiter: (Blatt) -> Unit, onZurueck: () -> Unit, onLoeschen: (() -> Unit)?, inhalt: @Composable () -> Unit)
}

/** Die Blätter, die in den ruhenden Stilen Reiter der Listen-Seite sind, in der Reihenfolge der Entwürfe. */
internal val LISTEN_REITER: List<Blatt> = listOf(Blatt.Vorschau, Blatt.Abgleich, Blatt.Frueher)
