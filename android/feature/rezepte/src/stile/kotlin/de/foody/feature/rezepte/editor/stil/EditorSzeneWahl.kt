package de.foody.feature.rezepte.editor.stil

import androidx.compose.runtime.Composable
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.szenenStil
import de.foody.feature.rezepte.editor.EditorSzene
import de.foody.feature.rezepte.editor.EditorViewModel
import de.foody.feature.rezepte.editor.EditorZustand

/** Die Szene des Editors: die Sage, eine der Szenen R–V oder `null` (Milchglas, Ruhig). */
@Composable
internal fun editorSzene(): EditorSzene? = when {
    FoodyTheme.stil.szene(FoodyStil.SAGE) -> SageEditor
    szenenStil() != null -> StilEditor
    else -> null
}

private object SageEditor : EditorSzene {
    @Composable
    override fun Zeigen(
        neu: Boolean,
        z: EditorZustand,
        hinweise: List<Pair<String, Boolean>>,
        speichernMoeglich: Boolean,
        onZurueck: () -> Unit,
        onSpeichern: () -> Unit,
        vm: EditorViewModel,
    ) = EditorSage(neu, z, hinweise, speichernMoeglich, onZurueck, onSpeichern, vm)
}

private object StilEditor : EditorSzene {
    @Composable
    override fun Zeigen(
        neu: Boolean,
        z: EditorZustand,
        hinweise: List<Pair<String, Boolean>>,
        speichernMoeglich: Boolean,
        onZurueck: () -> Unit,
        onSpeichern: () -> Unit,
        vm: EditorViewModel,
    ) = EditorStil(neu, z, hinweise, speichernMoeglich, onZurueck, onSpeichern, vm)
}
