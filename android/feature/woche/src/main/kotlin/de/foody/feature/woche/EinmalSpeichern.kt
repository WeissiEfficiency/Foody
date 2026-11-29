package de.foody.feature.woche

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Einplanen aus der Planen-Seite: höchstens ein Speichern zur Zeit; [starten] ruft `danach` (Seite schließen, aus dem
 * Rezept zurück) erst, wenn gespeichert ist. Ein zweiter Tipp während des Speicherns zählt nicht.
 */
internal class EinmalSpeichern(private val bereich: CoroutineScope) {
    var laeuft by mutableStateOf(false)
        private set

    fun starten(speichern: () -> Job, danach: () -> Unit) {
        if (laeuft) return
        laeuft = true
        bereich.launch {
            try {
                speichern().join()
            } finally {
                laeuft = false
            }
            danach()
        }
    }
}
