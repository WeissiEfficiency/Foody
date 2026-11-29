package de.foody.app

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/**
 * Widget „KI-Foto“ und „Scannen“: Die Seite darunter (Heute oder die von vorher) bleibt unsichtbar, bis das Ziel
 * geöffnet ist; danach läuft der Link-Eingang weiter, ohne dass das Öffnen noch einmal startet.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class VerdecktTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun verdecktBisDasZielOffenIst() {
        val ziel = CompletableDeferred<Unit>()
        var geoeffnet = 0
        var danach = 0
        var neu by mutableIntStateOf(0)
        compose.setContent {
            val verdeckt = verdecktBisGeoeffnet(
                anfangs = true, schluessel = Unit,
                oeffnen = {
                    geoeffnet++
                    ziel.await()
                },
                danach = {
                    danach++
                    awaitCancellation()
                },
            )
            Text("verdeckt=$verdeckt neu=$neu")
        }
        compose.onNodeWithText("verdeckt=true neu=0").assertExists()
        neu = 1
        compose.onNodeWithText("verdeckt=true neu=1").assertExists()
        ziel.complete(Unit)
        compose.onNodeWithText("verdeckt=false neu=1").assertExists()
        neu = 2
        compose.onNodeWithText("verdeckt=false neu=2").assertExists()
        compose.runOnIdle {
            assertEquals(1, geoeffnet)
            assertEquals(1, danach)
        }
    }

    /** Ohne Sofort-Start (normaler Start, Link ohne Kamera) ist nichts verdeckt, auch nicht kurz. */
    @Test
    fun ohneSofortStartNieVerdeckt() {
        compose.setContent {
            val verdeckt = verdecktBisGeoeffnet(anfangs = false, schluessel = Unit, oeffnen = { awaitCancellation() }, danach = {})
            Text("verdeckt=$verdeckt")
        }
        compose.onNodeWithText("verdeckt=false").assertExists()
    }
}
