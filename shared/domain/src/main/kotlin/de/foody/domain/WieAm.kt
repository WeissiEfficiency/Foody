package de.foody.domain

import java.time.LocalDate

/** „Wie gestern“ (V7, Regel 51): von welchem Tag eine leere Mahlzeit ihre Einträge übernimmt. */
object WieAm {
    /** So viele Tage sucht „Wie gestern“ zurück. */
    const val TAGE = 7L

    /** Angeboten nur bis [heute]: Was man noch nicht gegessen hat, gehört in den Plan, nicht ins Tagebuch. */
    fun angeboten(datum: LocalDate, heute: LocalDate): Boolean = !datum.isAfter(heute)

    /** Der jüngste Tag vor [datum], höchstens [TAGE] zurück, unter den Tagen [tage] mit Einträgen der Mahlzeit; `null` ohne. */
    fun quelle(datum: LocalDate, tage: Collection<LocalDate>): LocalDate? =
        tage.filter { it < datum && !it.isBefore(datum.minusDays(TAGE)) }.maxOrNull()
}
