package de.foody.feature.einstellungen

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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
        compose.warteAufText(ReferenzwerteTexte.HINWEIS)
        return vm
    }

    private fun chip(text: String) = compose.onNodeWithText(text).performScrollTo()

    /** „Keine Angabe“ gibt es zweimal; eindeutig ist nur die Beschreibung für den Bildschirmleser. */
    private fun ohneAngabe(beschreibung: String) = compose.onNodeWithContentDescription(beschreibung).performScrollTo()

    private fun gespeichert() = runBlocking { u.db.profilDao().nachId(ProfilPayload.ID) }

    @Test
    fun ohneProfilKeineAngabeUndHinweis() {
        zeigen()
        compose.onNodeWithText(ReferenzwerteTexte.TITEL, ignoreCase = true).performScrollTo()
        ohneAngabe(GESCHLECHT_OHNE).assertIsSelected()
        ohneAngabe(ALTER_OHNE).assertIsSelected()
        chip("Mann").assertIsNotSelected()
        chip("Frau").assertIsNotSelected()
        for (a in Altersgruppe.entries) chip(ReferenzwerteTexte.text(a)).assertIsNotSelected()
        chip(ReferenzwerteTexte.HINWEIS)
        assertNull(gespeichert())
    }

    /** V15: Geschlecht und Alter sind je eine Gruppe, aus der genau eins gilt. */
    @Test
    fun auswahlgruppen() {
        zeigen()
        val option = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        val gruppe = hasAnyAncestor(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup))
        for (c in listOf(ohneAngabe(GESCHLECHT_OHNE), chip("Mann"), ohneAngabe(ALTER_OHNE), chip("ab 65"))) c.assert(option).assert(gruppe)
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
        ohneAngabe(GESCHLECHT_OHNE).assertIsNotSelected()
        ohneAngabe(ALTER_OHNE).assertIsNotSelected()
        assertEquals(Profil(Geschlecht.FRAU, Altersgruppe.AB_25), vm.zustand.value.profil)

        // „Keine Angabe“ nimmt nur das Geschlecht zurück; die Altersgruppe bleibt
        ohneAngabe(GESCHLECHT_OHNE).performClick()
        compose.waitUntil(5_000) { gespeichert()?.geschlecht == null }
        assertEquals("AB_25", gespeichert()?.altersgruppe)
        compose.waitForIdle()
        ohneAngabe(GESCHLECHT_OHNE).assertIsSelected()
        chip("25–50").assertIsSelected()
    }

    /** Auch das Alter lässt sich zurücknehmen; das Geschlecht bleibt. */
    @Test
    fun alterZuruecksetzen() {
        runBlocking { u.db.profilDao().upsert(ProfilEntity(geschlecht = "FRAU", altersgruppe = "AB_25", createdAt = 1, updatedAt = 1)) }
        zeigen()
        compose.waitUntil(5_000) { runCatching { chip("25–50").assertIsSelected() }.isSuccess }
        ohneAngabe(ALTER_OHNE).assertIsNotSelected().performClick()
        compose.waitUntil(5_000) { gespeichert()?.altersgruppe == null }
        assertEquals("FRAU", gespeichert()?.geschlecht)
        compose.waitForIdle()
        ohneAngabe(ALTER_OHNE).assertIsSelected()
        chip("25–50").assertIsNotSelected()
        chip("Frau").assertIsSelected()
    }

    /** Was das andere Gerät gewählt hat (per Sync in der Datenbank), zeigt der Abschnitt sofort. */
    @Test
    fun profilVomAnderenGeraetErscheint() {
        zeigen()
        runBlocking { u.db.profilDao().upsert(ProfilEntity(geschlecht = "MANN", altersgruppe = "AB_65", createdAt = 1, updatedAt = 1)) }
        compose.waitUntil(5_000) { runCatching { chip("Mann").assertIsSelected() }.isSuccess }
        chip("ab 65").assertIsSelected()
        ohneAngabe(GESCHLECHT_OHNE).assertIsNotSelected()
        ohneAngabe(ALTER_OHNE).assertIsNotSelected()
    }

    private companion object {
        const val GESCHLECHT_OHNE = "Geschlecht: keine Angabe"
        const val ALTER_OHNE = "Alter: keine Angabe"
    }
}
