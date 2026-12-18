package de.foody.feature.heute.tagebuch

import de.foody.domain.Mahlzeit
import java.time.LocalDate

/**
 * Eintragen beginnt gleich mit der Kamera für die Fotoerkennung ([FOTO]), dem Strichcode-Scanner ([SCANNEN]) bzw. der
 * Kamera für das Foto der Nährwerttabelle ([TABELLE]).
 */
enum class SofortStart { FOTO, SCANNEN, TABELLE }

/** Wie Eintragen beginnt: [sofort] `null` = Erfassen, sonst gleich Kamera bzw. Scanner. */
data class EintragenStart(val datum: LocalDate, val mahlzeit: Mahlzeit? = null, val sofort: SofortStart? = null)
