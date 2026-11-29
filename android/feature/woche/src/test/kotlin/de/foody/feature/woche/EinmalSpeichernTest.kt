package de.foody.feature.woche

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Einplanen aus der Planen-Seite: ein Speichern zur Zeit, „danach“ (zurück zum Rezept) genau einmal. */
@OptIn(ExperimentalCoroutinesApi::class)
class EinmalSpeichernTest {
    @Test
    fun doppeltippSpeichertEinmal() = runTest(UnconfinedTestDispatcher()) {
        val einmal = EinmalSpeichern(this)
        val fertig = CompletableDeferred<Unit>()
        var gespeichert = 0
        var danach = 0
        val speichern = { gespeichert++; launch { fertig.await() } }
        einmal.starten(speichern) { danach++ }
        einmal.starten(speichern) { danach++ }
        assertTrue(einmal.laeuft)
        assertEquals(1, gespeichert)
        assertEquals(0, danach)
        fertig.complete(Unit)
        assertEquals(1, danach)
        assertFalse(einmal.laeuft)
    }

    @Test
    fun nachDemSpeichernWiederBereit() = runTest(UnconfinedTestDispatcher()) {
        val einmal = EinmalSpeichern(this)
        var gespeichert = 0
        repeat(2) { einmal.starten({ gespeichert++; launch { } }) {} }
        assertEquals(2, gespeichert)
    }
}
