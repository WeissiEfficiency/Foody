package de.foody.feature.heute.tagebuch

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Der Schritt Erfassen in einem ruhenden Stil (ADR 0025): die Wege als Inventar, Abschnitte und Treffer im Stil. Die
 * Umsetzung liegt in `src/stile/` und wird nur mit `-Pfoody.stile` gebaut; sonst liefert `erfassenStil()` immer `null`.
 */
internal interface ErfassenStil {
    /** Die Wege (Foto, Scannen, …); `null` = leeres Feld, solange offen ist, ob es ein Modell gibt. */
    @Composable
    fun Werkzeuge(felder: List<Werkzeug?>)

    @Composable
    fun Abschnitt(text: String)

    /** Ein Treffer; [info] als Nebenzeile. */
    @Composable
    fun Treffer(titel: String, info: String?, onWahl: () -> Unit)
}

/**
 * Ein Gegenstand im Inventar: [name] für TalkBack, [kurz] steht unter dem Feld (in Sage kürzer, damit vier in eine Reihe
 * passen), [tag] als Test-Tag.
 */
internal class Werkzeug(
    val name: String,
    val kurz: String,
    val symbol: ImageVector,
    val onKlick: () -> Unit,
    val aktiv: Boolean = true,
    val laeuft: Boolean = false,
    val tag: String? = null,
)
