package de.foody.core.data.sanitas

import android.content.Context
import de.foody.core.data.Einstellungsschluessel
import de.foody.core.data.TageszielSpeicher
import de.foody.domain.Tagesziele
import de.foody.domain.Wochenziel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Schalter „Tagesziel aus Sanitas“ und die gemerkten Ziele (Regel 61). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class SanitasZieleTest {
    private val kontext = RuntimeEnvironment.getApplication()
    private val montag = LocalDate.of(2026, 12, 21)
    private val gelesen = listOf(Wochenziel(montag, 2100), Wochenziel(montag.plusWeeks(1), 2200))
    private var antwort = SanitasAntwort(SanitasLage.GELESEN, gelesen)
    private var gefragt = 0

    /** Wie nach einem Neustart der App: liest Schalter und gemerkte Ziele aus den Prefs. */
    private fun neu() = SanitasZiele(kontext, { antwort.also { gefragt++ } }, CoroutineScope(Dispatchers.Unconfined))

    private suspend fun SanitasZiele.am(tag: LocalDate): Int? = TageszielSpeicher(kontext, this).ziele().first().am(tag)

    @Test
    fun standardAusUndOhneFrage() = runTest {
        val s = neu()
        TageszielSpeicher(kontext).setzen(1800)
        s.anstossen().join()
        assertEquals(SanitasStand(an = false), s.stand.value)
        assertEquals(0, gefragt)
        assertEquals(1800, s.am(montag))
    }

    @Test
    fun einschaltenLiestUndMerkt() = runTest {
        TageszielSpeicher(kontext).setzen(1800)
        val s = neu()
        s.setzen(true)
        assertEquals(SanitasStand(true, SanitasLage.GELESEN, gelesen), s.stand.value)
        assertEquals(listOf(1800, 2100, 2200), listOf(montag.minusDays(1), montag.plusDays(6), montag.plusDays(7)).map { s.am(it) })
        // Nach einem Neustart gelten die gemerkten sofort, schon vor dem ersten Lesen
        val danach = neu()
        assertEquals(SanitasStand(true, null, gelesen), danach.stand.value)
        assertEquals(2100, danach.am(montag))
    }

    @Test
    fun ausschaltenBringtDasEigeneZielZurueck() = runTest {
        TageszielSpeicher(kontext).setzen(1800)
        val s = neu()
        s.setzen(true)
        s.setzen(false)
        assertEquals(1800, s.am(montag))
        assertEquals(1800, TageszielSpeicher(kontext).aktuell())
        assertFalse(neu().stand.value.an)
    }

    @Test
    fun geradeNichtLesbarBehaeltDieGemerkten() = runTest {
        val s = neu()
        s.setzen(true)
        for (lage in listOf(SanitasLage.NICHT_LESBAR, SanitasLage.VERALTET)) {
            antwort = SanitasAntwort(lage)
            s.anstossen().join()
            assertEquals(SanitasStand(true, lage, gelesen), s.stand.value)
        }
        assertEquals(gelesen, neu().stand.value.gemerkt)
    }

    @Test
    fun wegOderFremdVerwirftDieGemerkten() = runTest {
        for (lage in listOf(SanitasLage.NICHT_INSTALLIERT, SanitasLage.FREMD)) {
            antwort = SanitasAntwort(SanitasLage.GELESEN, gelesen)
            val s = neu()
            s.setzen(true)
            antwort = SanitasAntwort(lage)
            s.anstossen().join()
            assertEquals(SanitasStand(true, lage), s.stand.value)
            assertEquals(emptyList(), neu().stand.value.gemerkt)
        }
    }

    /** Foody spiegelt Sanitas: Was dort nicht mehr steht, gilt auch hier nicht mehr. */
    @Test
    fun gelesenesErsetztDieGemerkten() = runTest {
        val s = neu()
        s.setzen(true)
        antwort = SanitasAntwort(SanitasLage.GELESEN, listOf(Wochenziel(montag, 1900)))
        s.anstossen().join()
        assertEquals(listOf(Wochenziel(montag, 1900)), neu().stand.value.gemerkt)
        antwort = SanitasAntwort(SanitasLage.GELESEN)
        s.anstossen().join()
        assertEquals(emptyList(), s.stand.value.gemerkt)
    }

    /** Während des Lesens ausgeschaltet: Das Ergebnis kommt zu spät und ändert nichts mehr. */
    @Test
    fun ausgeschaltetWaehrendDesLesens() = runTest {
        val warten = CompletableDeferred<SanitasAntwort>()
        val s = SanitasZiele(kontext, { warten.await() }, CoroutineScope(Dispatchers.Unconfined))
        s.setzen(true)
        s.setzen(false)
        warten.complete(antwort)
        assertEquals(SanitasStand(an = false), s.stand.value)
        assertEquals(emptyList(), s.stand.value.ziele)
    }

    @Test
    fun gemerkteWerdenBeimLesenGeprueft() {
        val prefs = kontext.getSharedPreferences(Einstellungsschluessel.PREFS, Context.MODE_PRIVATE)
        prefs.edit().putString(Einstellungsschluessel.SANITAS_ZIELE, "2026-12-28=2200,x,2026-12-21=2100,2027-01-04=99999,2027-01-11").commit()
        assertEquals(gelesen, neu().stand.value.gemerkt)
        assertTrue(neu().stand.value.ziele.isEmpty(), "ausgeschaltet gelten sie nicht")
        assertEquals("2026-12-21=2100,2026-12-28=2200", zieleAlsText(gelesen))
        assertEquals(emptyList(), zieleAusText(null))
        assertEquals(Tagesziele(null, gelesen), Tagesziele(null, zieleAusText(zieleAlsText(gelesen))))
    }
}
