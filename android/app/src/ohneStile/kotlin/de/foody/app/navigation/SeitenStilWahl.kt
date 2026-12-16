package de.foody.app.navigation

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable

// Ohne `-Pfoody.stile` gibt es keine ruhenden Stile (ADR 0025): Die Seiten wechseln wie in Milchglas, ohne Klang.

@Composable
internal fun seitenStil(@Suppress("UNUSED_PARAMETER") pager: PagerState): SeitenStil? = null

@Composable
internal fun StilKlang(@Suppress("UNUSED_PARAMETER") an: Boolean, inhalt: @Composable () -> Unit) = inhalt()
