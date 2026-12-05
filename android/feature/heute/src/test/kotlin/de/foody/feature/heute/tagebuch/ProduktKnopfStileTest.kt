package de.foody.feature.heute.tagebuch

import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.heute.HeuteRepository
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.zutaten.ZutatenRepository
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.FoodyHintergrund
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.testing.FoodyBildvergleich
import de.foody.core.testing.ViewModelHalter
import de.foody.domain.Mahlzeit
import de.foody.feature.heute.MitSchrift
import de.foody.feature.heute.haferflocken
import de.foody.feature.heute.keinErkenner
import de.foody.feature.heute.pruefeNichtsAbgeschnitten
import de.foody.feature.heute.testBls
import de.foody.feature.heute.testDatenbank
import de.foody.feature.heute.testErkennung
import de.foody.feature.heute.testGedaechtnis
import de.foody.feature.heute.testScan
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * „Als Produkt anlegen“ und „Eintragen“ in allen Stilen (Plan Produkt anlegen, Schritt 6): volle Breite, gleich breit
 * untereinander, Text in einer Zeile mittig – „Als Produkt anlegen“ und „Produkt aktualisieren“ bei Schrift 100 und
 * 130 %, auf dem Handy und dem Tablet. Bilder `eintragen_<stil>_produkt.png` (Handy, Immersiv, 100 %).
 */
@OptIn(ExperimentalRoborazziApi::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w360dp-h800dp")
class ProduktKnopfStileTest {
    private val halter = ViewModelHalter()

    @get:Rule
    val compose = createComposeRule()

    private val tag = LocalDate.of(2026, 10, 24)
    private lateinit var db: FoodyDatenbank
    private lateinit var vm: EintragenViewModel

    private var stil by mutableStateOf(FoodyStil.MILCHGLAS)
    private var variante by mutableStateOf(StilVariante.IMMERSIV)
    private var schrift by mutableFloatStateOf(1f)

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        db = testDatenbank()
        vm = halter.behalten(
            EintragenViewModel(
                SavedStateHandle(), HeuteRepository(db, EmptyCoroutineContext), TagebuchRepository(db) { 1L }, db, testScan(), keinErkenner,
                testErkennung(), testGedaechtnis(), testBls(), ZutatenRepository(db) { 1L },
            ),
        )
    }

    @After
    fun tearDown() {
        halter.schliessen()
        db.close()
    }

    private fun zeigen(vorhanden: Boolean) {
        if (vorhanden) runBlocking { db.zutatDao().upsert(ZutatEntity(id = "r", canonicalName = "MY-Müsli Riegel", createdAt = 1, updatedAt = 1)) }
        val start = EintragenStart(tag, Mahlzeit.FRUEHSTUECK)
        compose.setContent {
            FoodyTheme(dunkel = false, stil = stil, variante = variante, unschaerfe = false) {
                MitSchrift(schrift) { FoodyHintergrund { EintragenRoute(start, "auftrag-1", {}, vm) } }
            }
        }
        compose.runOnIdle {
            vm.packungUebernehmen(haferflocken(name = "MY-Müsli Riegel"))
            vm.pMenge("40")
        }
        val text = if (vorhanden) "Produkt aktualisieren" else "Als Produkt anlegen"
        compose.waitUntil(5_000) { vm.zustand.value.produkt?.text == text }
    }

    private val varianten = FoodyStil.entries.flatMap { s -> StilVariante.entries.map { s to it } }

    private fun knoten(tag: String): SemanticsNode = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().single()

    /** Text unter dem Knopf [tag]: Lage und Satz. */
    private fun textIn(tag: String): Pair<Rect, TextLayoutResult> {
        val n = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)
            .fetchSemanticsNodes().single()
        val satz = mutableListOf<TextLayoutResult>()
        n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(satz)
        return n.boundsInRoot to satz.single()
    }

    private fun pruefen(wo: String) {
        val dichte = compose.density.density
        for ((s, v) in varianten) {
            stil = s
            variante = v
            compose.waitForIdle()
            compose.onAllNodesWithTag(PRODUKT_ANLEGEN).onFirst().performScrollTo()
            compose.waitForIdle()
            val produkt = knoten(PRODUKT_ANLEGEN).boundsInRoot
            val eintragen = knoten(EINTRAGEN_SPEICHERN).boundsInRoot
            val name = "$wo $s/$v"
            assertTrue(abs(produkt.left - eintragen.left) <= dichte && abs(produkt.right - eintragen.right) <= dichte, "$name: gleich breit $produkt / $eintragen")
            for (k in listOf(PRODUKT_ANLEGEN, EINTRAGEN_SPEICHERN)) {
                val knopf = knoten(k).boundsInRoot
                val (lage, satz) = textIn(k)
                assertEquals(1, satz.lineCount, "$name $k: eine Zeile")
                // Grauen: „Eintragen“ steht mit dem Siegel davor, mittig ist beides zusammen (46 dp + 10 dp Abstand)
                val siegel = if (s == FoodyStil.GRAUEN && k == EINTRAGEN_SPEICHERN) 28 * dichte else 0f
                assertTrue(abs(lage.center.x - siegel - knopf.center.x) <= 2 * dichte, "$name $k: waagrecht mittig ${lage.center.x} / ${knopf.center.x}")
                // Grauen setzt unter den Text einen Schwung (7 dp), der zum Text gehört
                assertTrue(abs(lage.center.y - knopf.center.y) <= 4 * dichte, "$name $k: senkrecht mittig ${lage.center.y} / ${knopf.center.y}")
            }
            compose.pruefeNichtsAbgeschnitten(nur = { "Produkt" in it || "aktualisieren" in it || it == "Eintragen" })
        }
    }

    @Test
    fun handy() {
        zeigen(vorhanden = true)
        pruefen("100 %")
        schrift = 1.3f
        pruefen("130 %")
    }

    @Test
    fun handyNeu130() {
        schrift = 1.3f
        zeigen(vorhanden = false)
        pruefen("130 % neu")
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp")
    fun tablet() {
        schrift = 1.3f
        zeigen(vorhanden = true)
        pruefen("Tablet 130 %")
    }

    @Test
    fun bilder() {
        zeigen(vorhanden = false)
        FoodyStil.entries.forEach {
            stil = it
            compose.waitForIdle()
            compose.onAllNodesWithTag(PRODUKT_ANLEGEN).onFirst().performScrollTo()
            compose.waitForIdle()
            captureScreenRoboImage("src/test/screenshots/eintragen_${it.name.lowercase()}_produkt.png", roborazziOptions = FoodyBildvergleich)
        }
    }
}
