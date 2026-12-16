package de.foody.feature.heute.stil

import androidx.compose.runtime.Composable
import de.foody.feature.heute.HeuteSzene
import de.foody.feature.heute.tagebuch.ErfassenStil
import de.foody.feature.heute.tagebuch.TagebuchAnsicht

// Ohne `-Pfoody.stile` gibt es keine ruhenden Stile (ADR 0025): Heute und das Tagebuch zeigen immer Milchglas.

@Composable
internal fun heuteSzene(): HeuteSzene? = null

@Composable
internal fun tagebuchAnsicht(): TagebuchAnsicht? = null

@Composable
internal fun erfassenStil(): ErfassenStil? = null
