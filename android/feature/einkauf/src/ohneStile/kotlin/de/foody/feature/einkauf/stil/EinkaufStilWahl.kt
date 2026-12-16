package de.foody.feature.einkauf.stil

import androidx.compose.runtime.Composable
import de.foody.feature.einkauf.EinkaufStil

/** Ohne `-Pfoody.stile` gibt es keine ruhenden Stile (ADR 0025): Der Einkauf zeigt immer Milchglas. */
@Composable
internal fun einkaufStil(): EinkaufStil? = null
