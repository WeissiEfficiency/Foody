package de.foody.feature.kochen.stil

import androidx.compose.runtime.Composable
import de.foody.feature.kochen.KochStil

/** Ohne `-Pfoody.stile` gibt es keine ruhenden Stile (ADR 0025): Der Kochmodus zeigt immer Milchglas. */
@Composable
internal fun kochStil(): KochStil? = null
