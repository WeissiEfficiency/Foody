package de.foody.feature.kochen

import de.foody.feature.kochen.timer.LaufenderTimer
import org.junit.Test
import kotlin.test.assertEquals

/** Anteil des Timer-Bogens im Kreuzer: Rest durch Dauer, ohne Dauer voll, abgelaufen leer. */
class TimerBogenTest {
    private fun timer(endeUm: Long, dauerMs: Long?) = LaufenderTimer("t1", "r1", 2, "Reistopf", "1 Minute", endeUm, dauerMs = dauerMs)

    @Test
    fun viertelUebrig() = assertEquals(0.25f, bogenAnteil(timer(endeUm = 115_000L, dauerMs = 60_000L), jetzt = 100_000L))

    @Test
    fun ohneDauerVoll() = assertEquals(1f, bogenAnteil(timer(endeUm = 115_000L, dauerMs = null), jetzt = 100_000L))

    @Test
    fun abgelaufenLeer() = assertEquals(0f, bogenAnteil(timer(endeUm = 90_000L, dauerMs = 60_000L), jetzt = 100_000L))

    /** Uhr zurückgestellt: nie mehr als voll. */
    @Test
    fun nieUeberVoll() = assertEquals(1f, bogenAnteil(timer(endeUm = 200_000L, dauerMs = 60_000L), jetzt = 100_000L))
}
