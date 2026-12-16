package de.foody.feature.einstellungen

import androidx.compose.runtime.Composable

/** Ohne `-Pfoody.stile` gibt es keine ruhenden Stile (ADR 0025): Die Einstellungen zeigen immer Milchglas. */
@Composable
internal fun einstellungenStil(): EinstellungenStil? = null
