package de.foody.feature.rezepte.editor.stil

import androidx.compose.runtime.Composable
import de.foody.feature.rezepte.editor.EditorSzene

/** Ohne `-Pfoody.stile` gibt es keine ruhenden Stile (ADR 0025): Der Editor zeigt immer Milchglas. */
@Composable
internal fun editorSzene(): EditorSzene? = null
