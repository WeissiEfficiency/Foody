package de.foody.feature.einstellungen

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.api.protocol.ProfilPayload
import de.foody.core.data.db.ProfilEntity
import de.foody.core.designsystem.FoodyTheme
import de.foody.domain.Altersgruppe
import de.foody.domain.Geschlecht
import de.foody.domain.Profil
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Abschnitt „Für die Referenzwerte (DGE)“ (ADR 0029): Wahl von Geschlecht und Altersgruppe, sofort gespeichert. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "h1600dp")
class ReferenzwerteAbschnittTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var u: EinstellungenTestUmgebung
    private val keineDateien: @Composable ((Uri) -> Unit, (Uri) -> Unit) -> Dateiwahl = { _, _ -> remember { Dateiwahl({}, {}) } }

    @Before
    fun setUp() {
        u = EinstellungenTestUmgebung()
    }

    @After
    fun tearDown() = u.schliessen()

    private fun zeigen(): EinstellungenViewModel {
        val vm = u.vm()
        compose.setContent { FoodyTheme { EinstellungenRoute({}, {}, {}, vm = vm, dateiwahl = keineDateien) } }
        compose.warteAufText(Referenzwerte.HINWEIS)
        return vm
    }

    private fun chip(text: String) = compose.onNodeWithText(text).performScrollTo()

    private fun gespeichert() = runBlocking { u.db.profilDao().nachId(ProfilPayload.ID) }

    @Test
    fun ohneProfilKeineAngabeUndHinweis() {
        zeigen()
        compose.onNodeWithText(Referenzwerte.TITEL, ignoreCase = true).performScrollTo()
        chip(Referenzwerte.KEINE_ANGABE).assertIsSelected()
        chip("Mann").assertIsNotSelected()
        chip("Frau").assertIsNotSelected()
        for (a in Altersgruppe.entries) chip(Referenzwerte.text(a)).assertIsNotSelected()
        chip(Referenzwerte.HINWEIS)
        assertNull(gespeichert())
    }

    @Test
    fun wahlWirdSofortGespeichert() {
        val vm = zeigen()
        chip("Frau").performClick()
        compose.waitUntil(5_000) { gespeichert()?.geschlecht == "FRAU" }
        chip("25–50").performClick()
        compose.waitUntil(5_000) { gespeichert()?.altersgruppe == "AB_25" }
        compose.waitForIdle()
        chip("Frau").assertIsSelected()
        chip("25–50").assertIsSelected()
        chip(Referenzwerte.KEINE_ANGABE).assertIsNotSelected()
        assertEquals(Profil(Geschlecht.FRAU, Altersgruppe.AB_25), vm.zustand.value.profil)

        // „Keine Angabe“ nimmt nur das Geschlecht zurück; die Altersgruppe bleibt
        chip(Referenzwerte.KEINE_ANGABE).performClick()
        compose.waitUntil(5_000) { gespeichert()?.geschlecht == null }
        assertEquals("AB_25", gespeichert()?.altersgruppe)
        compose.waitForIdle()
        chip(Referenzwerte.KEINE_ANGABE).assertIsSelected()
        chip("25–50").assertIsSelected()
    }

    /** Was das andere Gerät gewählt hat (per Sync in der Datenbank), zeigt der Abschnitt sofort. */
    @Test
    fun profilVomAnderenGeraetErscheint() {
        zeigen()
        runBlocking { u.db.profilDao().upsert(ProfilEntity(geschlecht = "MANN", altersgruppe = "AB_65", createdAt = 1, updatedAt = 1)) }
        compose.waitUntil(5_000) { runCatching { chip("Mann").assertIsSelected() }.isSuccess }
        chip("ab 65").assertIsSelected()
        chip(Referenzwerte.KEINE_ANGABE).assertIsNotSelected()
    }
}
