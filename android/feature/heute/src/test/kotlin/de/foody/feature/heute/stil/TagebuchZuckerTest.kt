package de.foody.feature.heute.stil

import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.FoodyHintergrund
import de.foody.core.designsystem.komponenten.ZUCKER_INFO
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import de.foody.domain.Mahlzeit
import de.foody.domain.Summe
import de.foody.feature.heute.MitSchrift
import de.foody.feature.heute.pruefeNichtsAbgeschnitten
import de.foody.feature.heute.tagebuch.TagAbschnitt
import de.foody.feature.heute.tagebuch.TagZustand
import de.foody.feature.heute.tagebuch.TagebuchTagInhalt
import de.foody.feature.heute.tagebuch.mahlzeitZucker
import de.foody.feature.heute.tagebuch.zuckerKurz
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNull
import de.foody.domain.TagebuchArt as EintragArt

/**
 * Zucker im Tagebuch (Plan Zucker, Schritt 6): die Tagesbilanz mit der Zuckerzeile des Stils (antippbar, ein Satz für
 * TalkBack), je Mahlzeit und je Eintrag die Gramm Zucker; unbekannt steht nichts, teilweise bekannt „≥“.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w411dp-h2400dp")
class TagebuchZuckerTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun animationenAus() {
        val resolver = ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    private val tag = LocalDate.of(2026, 10, 24)

    private fun eintrag(id: String, m: Mahlzeit, name: String, zucker: String?, vollstaendig: Boolean = zucker != null) = TagebuchEintragEntity(
        id = id, datum = tag, mahlzeit = m.name, art = EintragArt.FREI, name = name, energieKj = BigDecimal("1590"),
        createdAt = 1, updatedAt = 1, zucker = zucker?.let(::BigDecimal), zuckerVollstaendig = vollstaendig,
    )

    // Frühstück mit 12 g, Mittag unbekannt, Snack nur teilweise bekannt (8 g), Abend leer
    private val fruehstueck = eintrag("e1", Mahlzeit.FRUEHSTUECK, "Haferflocken", "12")
    private val mittag = eintrag("e2", Mahlzeit.MITTAGESSEN, "Linsensuppe", null)
    private val snack = eintrag("e3", Mahlzeit.SNACK, "Müsliriegel", "8", vollstaendig = false)

    private var stil by mutableStateOf(FoodyStil.MILCHGLAS)
    private var variante by mutableStateOf(StilVariante.IMMERSIV)
    private var schrift by mutableStateOf(1f)

    private fun zustand() = TagZustand(
        tag,
        Summe(kcal = 1140, eiweiss = 30, kohlenhydrate = 120, fett = 40, vollstaendig = true, zucker = 20, zuckerVollstaendig = false),
        2000,
        listOf(
            TagAbschnitt(Mahlzeit.FRUEHSTUECK, listOf(fruehstueck)),
            TagAbschnitt(Mahlzeit.MITTAGESSEN, listOf(mittag)),
            TagAbschnitt(Mahlzeit.SNACK, listOf(snack)),
            TagAbschnitt(Mahlzeit.ABENDESSEN, emptyList()),
        ),
    )

    private fun zeigen() {
        compose.setContent {
            FoodyTheme(stil = stil, variante = variante, unschaerfe = false) {
                FoodyHintergrund {
                    MitSchrift(schrift) {
                        when (stil) {
                            FoodyStil.MILCHGLAS -> TagebuchTagInhalt(tag, zustand(), {}, {}, {}, {}, {})
                            FoodyStil.SAGE -> TagebuchSage(tag, tag, zustand(), {}, {}, {}, {}, {})
                            else -> TagebuchStil(stil, tag, tag, zustand(), {}, {}, {}, {}, {})
                        }
                    }
                }
            }
        }
    }

    private val varianten = listOf(FoodyStil.MILCHGLAS to StilVariante.IMMERSIV) +
        FoodyStil.entries.filter { it != FoodyStil.MILCHGLAS }.flatMap { s -> StilVariante.entries.map { s to it } }

    private val tagesSatz = "Zucker mindestens 20 von 50 Gramm Richtwert"

    /** Sichtbare Texte (ungemischter Baum). */
    private fun texte(): List<String> = compose.onAllNodes(SemanticsMatcher("alle") { true }, useUnmergedTree = true)
        .fetchSemanticsNodes().flatMap { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } }

    @Test
    fun zuckerTexte() {
        assertEquals("12 g Zucker", zuckerKurz(12, true))
        assertEquals("≥ 8 g Zucker", zuckerKurz(8, false))
        assertEquals("12 g Zucker", mahlzeitZucker(listOf(fruehstueck)))
        assertNull(mahlzeitZucker(listOf(mittag)))
        assertNull(mahlzeitZucker(emptyList()))
        // Ein unbekannter Eintrag macht die Summe der Mahlzeit zur Untergrenze
        assertEquals("≥ 12 g Zucker", mahlzeitZucker(listOf(fruehstueck, mittag)))
        assertEquals("≥ 8 g Zucker", mahlzeitZucker(listOf(snack)))
    }

    @Test
    fun tagMahlzeitUndEintragInAllenStilen() {
        zeigen()
        for ((s, v) in varianten) {
            stil = s
            variante = v
            compose.waitForIdle()
            val tagSaetze = compose.onAllNodes(hasContentDescription(tagesSatz)).fetchSemanticsNodes()
            assertEquals(1, tagSaetze.size, "$s/$v: Tagesbilanz")
            // Je Mahlzeit und je Eintrag: Frühstück 2× „12 g“, Snack 2× „≥ 8 g“, Mittag (unbekannt) nichts
            val zucker = texte().filter { ZUCKER_KURZ.matches(it) }.sorted()
            assertEquals(listOf("12 g Zucker", "12 g Zucker", "≥ 8 g Zucker", "≥ 8 g Zucker"), zucker, "$s/$v")
            // TalkBack hört den Zucker beim Eintrag mit (Szenen und Sage beschreiben die Zeile selbst)
            if (s != FoodyStil.MILCHGLAS) {
                val eintrag = compose.onAllNodes(hasContentDescription("Müsliriegel", substring = true)).fetchSemanticsNodes()
                    .flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
                check(eintrag.any { it.endsWith(", ≥ 8 g Zucker") }) { "$s/$v: $eintrag" }
            }
        }
    }

    @Test
    fun antippenErklaertDenRichtwert() {
        zeigen()
        for ((s, v) in varianten) {
            stil = s
            variante = v
            compose.onNode(hasContentDescription(tagesSatz)).performScrollTo().performClick()
            compose.onNodeWithText(ZUCKER_INFO).assertExists("$s/$v")
            compose.onNodeWithText("Verstanden").performClick()
        }
    }

    @Test
    fun schrift130NichtsAbgeschnitten() {
        schrift = 1.3f
        zeigen()
        for ((s, v) in varianten) {
            stil = s
            variante = v
            compose.waitForIdle()
            compose.pruefeNichtsAbgeschnitten(nur = { it.contains("ucker", ignoreCase = true) || it.contains("Süßen") || it.contains(" / ") })
        }
    }

    private companion object {
        val ZUCKER_KURZ = Regex("""(≥ )?\d+ g Zucker""")
    }
}
