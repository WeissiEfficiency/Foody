package de.foody.core.healthconnect

import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Der Weg zur Rechteverwaltung von Health Connect: erst die Rechte der App, dann die Einstellungen, sonst `false`. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class HealthConnectOberflaecheTest {
    /** Kontext, dessen `startActivity` je Aufruf das nächste Ergebnis aus [fehler] wirft (`null` = geöffnet). */
    private class Kontext(private val fehler: List<RuntimeException?>) : ContextWrapper(RuntimeEnvironment.getApplication()) {
        val gestartet = mutableListOf<String?>()

        override fun startActivity(intent: Intent) {
            val f = fehler[gestartet.size]
            gestartet += intent.action
            f?.let { throw it }
        }
    }

    @Test
    fun securityExceptionVersuchtDieNaechsteSeite() {
        val k = Kontext(listOf(SecurityException("verlangt eine Berechtigung"), null))
        assertTrue(erlaubnisseOeffnen(k))
        assertEquals(2, k.gestartet.size)
    }

    @Test
    fun nichtsZuOeffnenGibtFalse() {
        assertFalse(erlaubnisseOeffnen(Kontext(listOf(SecurityException("nein"), SecurityException("nein")))))
        assertFalse(erlaubnisseOeffnen(Kontext(listOf(ActivityNotFoundException(), SecurityException("nein")))))
    }

    @Test
    fun ersteSeiteGeoeffnet() {
        assertTrue(erlaubnisseOeffnen(Kontext(listOf(null))))
    }
}
