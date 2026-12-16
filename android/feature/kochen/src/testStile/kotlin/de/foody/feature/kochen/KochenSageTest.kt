package de.foody.feature.kochen

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

/** Kochmodus der Sage (ruhender Stil, ADR 0025): „Lege bereit“, Schritte und die Sanduhr. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w411dp-h891dp")
class KochenSageTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var db: FoodyDatenbank
    private lateinit var u: KochTestUmgebung
    private var geschlossen = 0

    @Before
    fun setUp() {
        KochTestUmgebung.leeren()
        db = testDatenbank()
        u = KochTestUmgebung(db)
        runBlocking { db.reistopf() }
    }

    @After
    fun tearDown() {
        u.viewModels.schliessen()
        db.close()
    }

    private fun zeigen() {
        val vm = u.vm()
        compose.setContent {
            FoodyTheme(stil = FoodyStil.SAGE) { KochenRoute("r1", null, onRezeptAnpassen = { _, _ -> }, onSchliessen = { geschlossen++ }, vm = vm) }
        }
    }

    @Test
    fun sageLegeBereitUndSchritte() {
        zeigen()
        compose.warteAufText("LEGE BEREIT")
        compose.warteAufText("0 von 2 bereit")
        compose.onNodeWithText("Reis").performClick()
        compose.warteAufText("1 von 2 bereit")
        compose.onNodeWithText("BEGINNEN").performClick()
        compose.warteAufText("SCHRITT 1 VON 3")
        compose.onNodeWithText("von 400 g").assertExists()
        compose.onNodeWithContentDescription("Zurück").performClick()
        compose.warteAufText("LEGE BEREIT")
        compose.onNodeWithContentDescription("Kochen beenden").performClick()
        assertEquals(1, geschlossen)
    }

    @Test
    fun sageSanduhrStartetTimer() {
        zeigen()
        compose.warteAufText("LEGE BEREIT")
        compose.onNodeWithText("BEGINNEN").performClick()
        compose.onNodeWithText("WEITER").performClick()
        compose.warteAufText("SCHRITT 2 VON 3")
        compose.onNodeWithText("Sanduhr", substring = true).performClick()
        compose.waitUntil(5_000) { u.timer.timer.value.isNotEmpty() }
        compose.onNodeWithContentDescription("Timer 20 Minuten beenden").assertExists()
    }
}
