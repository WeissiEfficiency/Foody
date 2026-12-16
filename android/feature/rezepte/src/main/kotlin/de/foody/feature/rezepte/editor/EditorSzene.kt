package de.foody.feature.rezepte.editor

import androidx.compose.runtime.Composable

/**
 * Der Editor in einem ruhenden Stil (ADR 0025): eine Szene mit demselben Zustand und demselben ViewModel.
 * Die Umsetzungen liegen in `src/stile/` und werden nur mit
 * `-Pfoody.stile` gebaut; sonst liefert `editorSzene()` immer `null`, und der Editor zeigt Milchglas.
 */
internal interface EditorSzene {
    /** [hinweise]: Texte über den Feldern, `true` = Fehler. */
    @Composable
    fun Zeigen(
        neu: Boolean,
        z: EditorZustand,
        hinweise: List<Pair<String, Boolean>>,
        speichernMoeglich: Boolean,
        onZurueck: () -> Unit,
        onSpeichern: () -> Unit,
        vm: EditorViewModel,
    )
}
