package de.foody.app

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.DarstellungSpeicher
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Die übrigen Stile ruhen (ADR 0024): Ein gespeicherter ruhender Stil wird beim Start Milchglas. */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
class StileRuhenTest {
    private val darstellung = DarstellungSpeicher(ApplicationProvider.getApplicationContext())

    @Test
    fun ruhenderStilWirdMilchglas() {
        darstellung.stilSetzen("KREUZER")
        darstellung.stilAkzentSetzen("ROT")
        ruhendeStileAus(darstellung)
        assertEquals("MILCHGLAS", darstellung.stilAktuell().stil)
    }

    @Test
    fun milchglasUndNichtsGewaehltBleiben() {
        ruhendeStileAus(darstellung)
        assertNull(darstellung.stilAktuell().stil)
        darstellung.stilSetzen("MILCHGLAS")
        ruhendeStileAus(darstellung)
        assertEquals("MILCHGLAS", darstellung.stilAktuell().stil)
    }
}
