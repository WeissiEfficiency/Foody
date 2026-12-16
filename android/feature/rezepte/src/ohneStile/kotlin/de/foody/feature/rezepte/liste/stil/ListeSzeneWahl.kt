package de.foody.feature.rezepte.liste.stil

import androidx.compose.runtime.Composable
import de.foody.feature.rezepte.liste.ListeSzene

/** Ohne `-Pfoody.stile` gibt es keine ruhenden Stile (ADR 0025): Die Rezeptliste zeigt immer Milchglas. */
@Composable
internal fun listeSzene(): ListeSzene? = null
