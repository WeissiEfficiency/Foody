package de.foody.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * `true`, solange die Seite verdeckt bleiben soll: Mit [anfangs] (ein Widget- oder Link-Start, der gleich Kamera oder
 * Scanner öffnet) bis [oeffnen] das Ziel obenauf gelegt hat, sonst nie. Danach läuft [danach] (der Link-Eingang).
 * Beides startet einmal je [schluessel], nicht bei jeder Neuzusammensetzung.
 */
@Composable
internal fun verdecktBisGeoeffnet(anfangs: Boolean, schluessel: Any, oeffnen: suspend () -> Unit, danach: suspend () -> Unit): Boolean {
    var verdeckt by remember { mutableStateOf(anfangs) }
    LaunchedEffect(schluessel) {
        oeffnen()
        verdeckt = false
        danach()
    }
    return verdeckt
}
