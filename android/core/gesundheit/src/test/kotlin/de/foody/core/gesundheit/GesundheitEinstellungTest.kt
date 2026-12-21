package de.foody.core.gesundheit

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Der Schalter liegt nur auf diesem Gerät (Prefs `gesundheit`), Standard aus; Erfolg sowie Ein- und Ausschalten löschen einen alten Fehler. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class GesundheitEinstellungTest {
    private val kontext: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun standardAusUndGemerkt() {
        kontext.getSharedPreferences("gesundheit", Context.MODE_PRIVATE).edit().clear().commit()
        val e = GesundheitEinstellung(kontext)
        assertFalse(e.an.value)
        assertNull(e.erlaubt.value)
        e.setzen(true)
        // Neue Instanz (Prozessneustart): eingeschaltet, Erlaubnis noch ungeprüft
        val neu = GesundheitEinstellung(kontext)
        assertTrue(neu.an.value)
        assertNull(neu.erlaubt.value)
        neu.fehlgeschlagen("Schreiben fehlgeschlagen")
        assertEquals("Schreiben fehlgeschlagen", GesundheitEinstellung(kontext).fehler.value)
        neu.geschrieben(42)
        val danach = GesundheitEinstellung(kontext)
        assertNull(danach.fehler.value)
        assertEquals(42L, danach.zuletztGeschrieben.value)
    }

    @Test
    fun einUndAusschaltenSetztDenFehlerZurueck() {
        kontext.getSharedPreferences("gesundheit", Context.MODE_PRIVATE).edit().clear().commit()
        val e = GesundheitEinstellung(kontext)
        e.fehlgeschlagen("Schreiben fehlgeschlagen")
        e.setzen(true)
        assertNull(e.fehler.value)
        e.fehlgeschlagen("Schreiben fehlgeschlagen")
        e.setzen(false)
        assertNull(e.fehler.value)
        assertNull(GesundheitEinstellung(kontext).fehler.value)
    }
}
