package de.foody.feature.rezepte.detail.stil

import androidx.compose.runtime.Composable
import de.foody.feature.rezepte.detail.DetailSzene

/** Ohne `-Pfoody.stile` gibt es keine ruhenden Stile (ADR 0025): Das Rezept zeigt immer Milchglas. */
@Composable
internal fun detailSzene(): DetailSzene? = null
