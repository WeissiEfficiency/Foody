package de.foody.feature.woche.stil

import androidx.compose.runtime.Composable
import de.foody.feature.woche.WochenStil

/** Ohne `-Pfoody.stile` gibt es keine ruhenden Stile (ADR 0025): Die Woche zeigt immer Milchglas. */
@Composable
internal fun wochenStil(): WochenStil? = null
