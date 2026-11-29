package de.foody.core.designsystem.stil

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.Hyphens
import de.foody.core.designsystem.stil.anime.Anime
import de.foody.core.designsystem.stil.anime.AnimeText
import de.foody.core.designsystem.stil.anime.AnimeTitel
import de.foody.core.designsystem.stil.bayrisch.Bayrisch
import de.foody.core.designsystem.stil.bayrisch.BayrischText
import de.foody.core.designsystem.stil.bayrisch.BayrischTitel
import de.foody.core.designsystem.stil.edo.Edo
import de.foody.core.designsystem.stil.edo.EdoText
import de.foody.core.designsystem.stil.edo.EdoTitel
import de.foody.core.designsystem.stil.grauen.Grauen
import de.foody.core.designsystem.stil.grauen.GrauenMaschine
import de.foody.core.designsystem.stil.grauen.GrauenText
import de.foody.core.designsystem.stil.grauen.GrauenTitel
import de.foody.core.designsystem.stil.kreuzer.Kreuzer
import de.foody.core.designsystem.stil.kreuzer.KreuzerMono
import de.foody.core.designsystem.stil.kreuzer.KreuzerTitel
import de.foody.core.designsystem.stil.sage.Sage
import de.foody.core.designsystem.stil.sage.SageText
import de.foody.core.designsystem.stil.sage.SageTitel
import org.junit.Test
import kotlin.test.assertEquals

/**
 * Die Schriften der Stile trennen deutsch wie das Theme: Ohne Silbentrennung brachen lange Wörter in schmalen Kacheln
 * der Szenen ohne Strich mitten im Wort um („Kokosmilc|h“ in der Woche von Anime, Gerätetest 2026-11-16).
 */
class StilSchriftTest {
    private val schriften: Map<String, TextStyle> = mapOf(
        "Anime.titel" to Anime.titel(AnimeTitel.TITEL),
        "Anime.text" to Anime.text(AnimeText.ZEILE),
        "Bayrisch.titel" to Bayrisch.titel(BayrischTitel.KOPF),
        "Bayrisch.fraktur" to Bayrisch.fraktur(30f),
        "Bayrisch.text" to Bayrisch.text(BayrischText.TEXT),
        "Edo.titel" to Edo.titel(EdoTitel.TITEL),
        "Edo.text" to Edo.text(EdoText.ZEILE),
        "Edo.kopf" to Edo.kopf(),
        "Grauen.titel" to Grauen.titel(GrauenTitel.TITEL),
        "Grauen.name" to Grauen.name(20f),
        "Grauen.text" to Grauen.text(GrauenText.TEXT),
        "Grauen.maschine" to Grauen.maschine(GrauenMaschine.ZEILE),
        "Kreuzer.titel" to Kreuzer.titel(KreuzerTitel.TITEL),
        "Kreuzer.mono" to Kreuzer.mono(KreuzerMono.KLEIN),
        "Sage.titel" to Sage.titel(SageTitel.TITEL, 0.1f),
        "Sage.text" to Sage.text(SageText.KLEIN),
    )

    @Test
    fun alleSchriftenTrennenDeutsch() {
        schriften.forEach { (name, stil) ->
            assertEquals(Hyphens.Auto, stil.hyphens, "$name ohne Silbentrennung")
            assertEquals(LocaleList("de-DE"), stil.localeList, "$name ohne deutsche Sprache")
        }
    }
}
