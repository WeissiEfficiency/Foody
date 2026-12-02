package de.foody.core.designsystem.stil.sage

import de.foody.core.designsystem.komponenten.MARKIERUNG
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.designsystem.stil.stilWerte
import de.foody.core.designsystem.token.kontrast
import de.foody.core.designsystem.token.mischen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Wo die Wandteppiche beim Wischen hängen (Schritt 4, Alter Geschmack). */
class WandteppichTest {
    /** In Ruhe ist die Seite die Seite, wie sie ist: kein Versatz, keine Verkleinerung. */
    @Test
    fun ruheOhneVeraenderung() {
        assertEquals(TeppichLage(0f, 0f, 1f), teppichLage(0f, 1000f, 2000f))
        assertEquals(0f, teppichLage(1f, 1000f, 2000f).y)
        assertEquals(1f, teppichLage(-1f, 1000f, 2000f).massstab)
    }

    /** Unterwegs hängt der Teppich tiefer und kleiner an der Stange, am meisten auf halbem Weg. */
    @Test
    fun sinktUndSchrumpftUnterwegs() {
        val mitte = teppichLage(0.5f, 1000f, 2000f)
        val anfang = teppichLage(0.1f, 1000f, 2000f)
        assertTrue(mitte.y > anfang.y && anfang.y > 0f)
        assertTrue(mitte.massstab < anfang.massstab && anfang.massstab < 1f)
        assertEquals(teppichLage(0.3f, 1000f, 2000f).y, teppichLage(-0.7f, 1000f, 2000f).y, 1e-3f)
    }

    /** Zwischen den beiden Teppichen bleibt eine Lücke, durch die man die Wand sieht. */
    @Test
    fun lueckeZwischenDenTeppichen() {
        val breite = 1000f
        val links = teppichLage(0.5f, breite, 2000f)
        val rechts = teppichLage(-0.5f, breite, 2000f)
        // Mitte einer Seite: wo der Pager sie hinlegt (−versatz · Breite) plus die eigene Verschiebung
        val randLinks = -0.5f * breite + breite / 2 + links.x + breite * links.massstab / 2
        val randRechts = 0.5f * breite + breite / 2 + rechts.x - breite * rechts.massstab / 2
        assertEquals(breite * LUECKE, randRechts - randLinks, 0.5f)
    }

    /** Die goldene Markierung der Kapitelmarke trägt das Wort in beiden Varianten. */
    @Test
    fun kapitelwortAufDerMarkierung() {
        for (variante in listOf(StilVariante.IMMERSIV, StilVariante.RUHIG)) {
            val werte = stilWerte(FoodyStil.SAGE, variante)
            val grund = mischen(werte.zier.copy(alpha = MARKIERUNG[1] + 0.1f), werte.farben.grund)
            val k = kontrast(werte.farben.text, grund)
            assertTrue(k >= 4.5, "$variante: $k")
        }
    }
}
