package de.foody.feature.heute.tagebuch

import androidx.compose.runtime.Composable
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.domain.Mahlzeit
import java.time.LocalDate

/**
 * Das Tagebuch in einem ruhenden Stil (ADR 0025): die Seite „Alle Einträge“, die Mahlzeiten auf dem Tablet und die
 * geplanten Gerichte darunter. Die Umsetzungen liegen in `src/stile/` und werden nur mit `-Pfoody.stile` gebaut; sonst
 * liefert `tagebuchAnsicht()` immer `null`, und das Tagebuch zeigt Milchglas.
 */
internal interface TagebuchAnsicht {
    /** Die ganze Seite eines Tags, mit Datumswahl und Eintragen. */
    @Composable
    fun Seite(
        datum: LocalDate,
        heute: LocalDate,
        zustand: TagZustand?,
        onDatum: (LocalDate) -> Unit,
        onWahl: () -> Unit,
        onAendern: (TagebuchEintragEntity) -> Unit,
        onLoeschen: (TagebuchEintragEntity) -> Unit,
        onEintragen: (Mahlzeit?) -> Unit,
        onZurueck: (() -> Unit)?,
    )

    /** Die Mahlzeiten des Tags; [unter] steht unter jeder Mahlzeit (die geplanten). */
    @Composable
    fun Gruppen(
        z: TagZustand,
        onAendern: (TagebuchEintragEntity) -> Unit,
        onLoeschen: (TagebuchEintragEntity) -> Unit,
        onEintragen: (Mahlzeit) -> Unit,
        unter: @Composable (Mahlzeit) -> Unit,
    )

    /** Ein geplantes Gericht mit „Gegessen?“; [beschreibung] für TalkBack. */
    @Composable
    fun Geplant(titel: String, beschreibung: String, onFragen: () -> Unit)
}
