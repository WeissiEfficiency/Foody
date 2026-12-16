package de.foody.feature.rezepte

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.fotos.FotoAblage
import de.foody.core.data.rezepte.RezeptRepository
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.testing.ViewModelHalter
import de.foody.feature.rezepte.detail.RezeptDetailViewModel
import de.foody.feature.rezepte.editor.EditorViewModel
import de.foody.feature.rezepte.liste.RezeptListeViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Rezepte auf dem Tablet in den ruhenden Stilen (ADR 0025): die Wahl öffnet das Rezept rechts. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class RezepteBereichStileTest {
    private val halter = ViewModelHalter()

    @get:Rule
    val compose = createComposeRule()

    private lateinit var db: FoodyDatenbank
    private val geoeffnet = mutableListOf<String>()
    private var einkauf = 0

    @Before
    fun setUp() {
        db = testDatenbank()
        runBlocking { db.bestand() }
    }

    @After
    fun tearDown() {
        halter.schliessen()
        db.close()
    }

    private fun zeigen(stil: FoodyStil = FoodyStil.MILCHGLAS) {
        val ablage = FotoAblage(RuntimeEnvironment.getApplication())
        val repo = RezeptRepository(db, ablage, EmptyCoroutineContext) { 1L }
        val liste = halter.behalten(RezeptListeViewModel(repo))
        val detail = halter.behalten(RezeptDetailViewModel(repo, db.einkauf()))
        val editor = halter.behalten(EditorViewModel(SavedStateHandle(), repo, db, ablage))
        compose.setContent {
            FoodyTheme(stil = stil, variante = StilVariante.IMMERSIV) {
                RezepteBereich(
                    onOeffnen = { geoeffnet += it }, onNeu = {}, onKochen = { _, _ -> }, onEinkauf = { einkauf++ },
                    listeVm = liste, detailVm = detail, editorVm = editor,
                )
            }
        }
    }

    /**
     * Szenen R–V auf dem Tablet: Die Wahl öffnet das Rezept rechts. Vorher wählte der Tipp nur aus, rechts blieb
     * „Wähle ein Rezept“ (Gerätetest Tablet 2026-11-17). Die Bibliothek des Grauens hat keine Wahl, der Band schlägt
     * direkt auf.
     */
    private fun szeneOeffnetRechts(stil: FoodyStil) {
        zeigen(stil)
        compose.warteAufText("Wähle ein Rezept")
        val rezept = if (stil == FoodyStil.GRAUEN) hasContentDescription("Öffnen: Reispfanne", substring = true) else isSelectable()
        compose.onAllNodes(rezept and hasContentDescription("Reispfanne", substring = true))[0].performClick()
        compose.warteAufText("400 g")
        assertEquals(emptyList(), geoeffnet)
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun tabletEdoOeffnetRechts() = szeneOeffnetRechts(FoodyStil.EDO)

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun tabletBayrischOeffnetRechts() = szeneOeffnetRechts(FoodyStil.BAYRISCH)

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun tabletGrauenOeffnetRechts() = szeneOeffnetRechts(FoodyStil.GRAUEN)

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun tabletKreuzerOeffnetRechts() = szeneOeffnetRechts(FoodyStil.KREUZER)
}
