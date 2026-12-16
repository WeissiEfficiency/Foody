package de.foody.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Regel 44: Rang eines Namens zur Eingabe und gemeinsame Reihenfolge von Katalog und BLS (V4). */
class SuchrangTest {
    private fun rang(name: String, eingabe: String) = Suchrang.rang(name, eingabe)

    @Test fun genauGleichVorWortanfangVorAnfangVorWortVorTeil() {
        assertEquals(Trefferart.GLEICH, rang("Milch", "milch"))
        assertEquals(Trefferart.GLEICH, rang("Reis (roh)", "Reis"), "Klammer und Komma gehören nicht zum Namen")
        assertEquals(Trefferart.WORTANFANG, rang("Milch 3,5 %", "Milch"))
        assertEquals(Trefferart.WORTANFANG, rang("Müsli Basismischung", "Müsli"))
        assertEquals(Trefferart.ANFANG, rang("Milchreis", "Milch"))
        assertEquals(Trefferart.ANFANG, rang("Müsli-Riegel", "Müsli"), "Bindestrich verbindet zu einem Wort")
        assertEquals(Trefferart.WORT, rang("Fettarme Milch", "Milch"))
        assertEquals(Trefferart.TEIL, rang("Buttermilch", "Milch"))
        assertEquals(Trefferart.TEIL, rang("Preiselbeeren", "Reis"))
        assertNull(rang("Apfel", "Banane"))
        assertNull(rang("Mischpilze roh", "Zero"), "ein Teilwort nicht über Wortgrenzen hinweg")
    }

    @Test fun zusammengesetzteWoerterUeberLeerzeichenHinweg() {
        assertEquals(Trefferart.GLEICH, rang("Hafer Flocken", "Haferflocken"))
        assertEquals(Trefferart.GLEICH, rang("Hafer Flocken, gekocht", "Haferflocken"))
        assertEquals(Trefferart.ANFANG, rang("Haferflockenplätzchen", "Haferflocken"))
        assertEquals(Trefferart.ANFANG, rang("Hähnchen Brustfilet, roh", "Hähnchenbrust"))
        assertEquals(Trefferart.ANFANG, rang("Hähnchenbrustfilet gebraten", "Hähnchen Brust"))
    }

    @Test fun umlauteUndGrossschreibungZaehlenNicht() {
        assertEquals(Trefferart.GLEICH, rang("Müsli", "musli"))
        assertEquals(Trefferart.GLEICH, rang("Weißwurst", "WEISSWURST"))
    }

    @Test fun tippfehlerAbVierZeichen() {
        assertEquals(Trefferart.AEHNLICH, rang("Haferflocken", "Haferflockn"))
        assertEquals(Trefferart.AEHNLICH, rang("Banane", "Bananne"))
        assertEquals(Trefferart.AEHNLICH, rang("Brot", "Brto"), "vertauschte Buchstaben")
        assertEquals(Trefferart.AEHNLICH, rang("Mozzarella", "Mozarela"), "ab acht Zeichen zwei Fehler")
        assertEquals(Trefferart.AEHNLICH, rang("Hähnchen Brustfilet, roh", "Hänchen"))
        assertNull(rang("Eis", "Ein"), "unter vier Zeichen keine Toleranz")
        assertNull(rang("Mozzarella", "Mazurella"), "drei Fehler sind zu viel")
        // Nicht über Wortgrenzen hinweg, außer im zusammengezogenen Namen
        assertNull(rang("Grießauflauf mit Käse", "Milka"))
        assertNull(rang("Sahnepudding aus Pulver, Milch", "Müllermilch"))
        assertEquals(Trefferart.AEHNLICH, rang("Hähnchen Brust, roh", "Hänchenbrust"))
    }

    @Test fun zahlenZaehlenAuchEinstellig() {
        assertEquals(Trefferart.GLEICH, rang("Milch 1,5 %", "Milch 1,5"))
        assertNull(rang("Milch 3,5 %", "Milch 1,5"))
    }

    @Test fun mehrereWoerterMuessenAllePassen() {
        // Ein Tippfehler im Zusammengezogenen verdrängt nicht den besseren Rang der einzelnen Wörter
        assertEquals(Trefferart.TEIL, rang("Rinderhackfleisch", "Rind Hack"))
        assertEquals(Trefferart.WORT, rang("Spaghetti, roh, Vollkorn", "Vollkorn Spaghetti"))
        assertNull(rang("Spaghetti, roh", "Barilla Spaghetti"))
        assertEquals(listOf("Spaghetti", "Barilla"), Suchrang.ersatzWoerter("Barilla Spaghetti"))
        assertEquals(emptyList(), Suchrang.ersatzWoerter("Spaghetti"), "ein Wort hat keinen Ersatz")
        assertEquals(listOf("Spicker", "Schinken", "Mühle"), Suchrang.ersatzWoerter("Rügenwalder Mühle Schinken Spicker").take(3), "Produktwort hinten, Marke vorn")
    }

    @Test fun reihenfolgeRangDannOftDannKatalogDannKuerzer() {
        val liste = listOf(
            Suchkandidat("BLS: Milch, roh", Trefferart.GLEICH, oft = 0, ausKatalog = false, name = "Milch, roh"),
            Suchkandidat("Buttermilch", Trefferart.TEIL, oft = 9, ausKatalog = true, name = "Buttermilch"),
            Suchkandidat("Milch 3,5 %", Trefferart.WORTANFANG, oft = 0, ausKatalog = true, name = "Milch 3,5 %"),
            Suchkandidat("Milch 1,5 %", Trefferart.WORTANFANG, oft = 4, ausKatalog = true, name = "Milch 1,5 %"),
            Suchkandidat("Milch", Trefferart.GLEICH, oft = 0, ausKatalog = true, name = "Milch"),
        )
        assertEquals(
            listOf("Milch", "BLS: Milch, roh", "Milch 1,5 %", "Milch 3,5 %", "Buttermilch"),
            Suchrang.ordnen(liste).map { it.wert },
        )
    }

    /** Regel 45: Begriff einer erfolglosen Suche – klein, Leerraum zusammengezogen, mindestens zwei Zeichen. */
    @Test fun begriffEinerErfolglosenSuche() {
        assertEquals("barilla spaghetti", Suchrang.lueckenBegriff("  Barilla   Spaghetti "))
        assertEquals("müsli", Suchrang.lueckenBegriff("Müsli"), "Umlaute bleiben, so wie getippt")
        assertNull(Suchrang.lueckenBegriff(" a "))
        assertNull(Suchrang.lueckenBegriff(""))
    }

    @Test fun vorrangNurUnterBlsTreffern() {
        val liste = listOf(
            Suchkandidat("BLS Weizenbrötchen", Trefferart.GLEICH, ausKatalog = false, name = "Weizenbrötchen", vorrang = true),
            Suchkandidat("BLS Brötchen glutenfrei", Trefferart.GLEICH, ausKatalog = false, name = "Brötchen"),
            Suchkandidat("Katalog Brötchen", Trefferart.GLEICH, ausKatalog = true, name = "Brötchen"),
        )
        assertEquals(listOf("Katalog Brötchen", "BLS Weizenbrötchen", "BLS Brötchen glutenfrei"), Suchrang.ordnen(liste).map { it.wert })
    }

    @Test fun aehnlicheNurAlsRueckfall() {
        val gut = (1..3).map { Suchkandidat("gut$it", Trefferart.TEIL, name = "gut$it") }
        val tippfehler = Suchkandidat("tipp", Trefferart.AEHNLICH, name = "tipp")
        assertEquals(gut.map { it.wert }, Suchrang.ordnen(gut + tippfehler).map { it.wert }, "genug echte Treffer: keine ähnlichen")
        assertEquals(listOf("gut1", "tipp"), Suchrang.ordnen(gut.take(1) + tippfehler).map { it.wert })
    }
}
