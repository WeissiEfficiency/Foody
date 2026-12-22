package de.foody.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IngredientCatalogTest {
    @Test fun mapsFrequentImportNamesToCanonicalIngredients() {
        assertEquals("Weizenmehl", IngredientCatalog.canonicalName("Mehl"))
        assertEquals("Milch 3,5 %", IngredientCatalog.canonicalName("Milch"))
        assertEquals("Knoblauch", IngredientCatalog.canonicalName("Knoblauchzehe"))
        assertEquals("Paprika", IngredientCatalog.canonicalName("Paprikaschote"))
        assertEquals("Reis (roh)", IngredientCatalog.canonicalName("Reis"))
        assertEquals("Pflanzenöl", IngredientCatalog.canonicalName("Öl"))
        assertEquals("Hähnchenbrust", IngredientCatalog.canonicalName("Hähnchenbrustfilet"))
    }

    @Test fun matchingIgnoresCaseSpacesAndPluralsButKeepsUnknownNames() {
        assertEquals("Zwiebel", IngredientCatalog.canonicalName("  zwiebeln "))
        assertEquals("Weizenmehl", IngredientCatalog.canonicalName("Weizenmehl"))
        // Unbekannt → unverändert (nur getrimmt)
        assertEquals("Drachenfrucht", IngredientCatalog.canonicalName(" Drachenfrucht"))
        // Kein Freitext-Fuzzy-Matching: saure Sahne ist nicht Sahne (sondern eine eigene Startzutat)
        assertEquals("Saure Sahne", IngredientCatalog.canonicalName("saure Sahne"))
    }

    @Test fun breadAndPastriesHaveTheirOwnEntries() {
        // v9: Weißbrot ist kein Mischbrot, Toast kein Brötchen; Semmel bleibt Brötchen
        assertEquals("Weißbrot", IngredientCatalog.canonicalName("Weißbrot"))
        assertEquals("Weißbrot", IngredientCatalog.canonicalName("Scheibe Weißbrot"))
        assertEquals("Toastbrot", IngredientCatalog.canonicalName("Toast"))
        assertEquals("Brötchen", IngredientCatalog.canonicalName("Semmeln"))
        assertEquals("Brezel", IngredientCatalog.canonicalName("Laugenbrezel"))
        assertEquals("Brezel", IngredientCatalog.canonicalName("Brezn"))
        assertEquals("Laugenbrötchen", IngredientCatalog.canonicalName("Laugenstange"))
        assertEquals("Tortilla", IngredientCatalog.canonicalName("Wraps"))
        assertEquals("Brot", IngredientCatalog.canonicalName("Bauernbrot"))
    }

    @Test fun namesThatLostTheirBracketsStillMatch() {
        // Der Web-Clipper macht aus „Mehl (Weißmehl)“ „Mehl Weißmehl“ und aus „Brezel (TK)“ „Brezel TK“
        assertEquals("Weizenmehl", IngredientCatalog.canonicalName("Mehl Weißmehl"))
        assertEquals("Brezel", IngredientCatalog.canonicalName("Brezel TK"))
        assertEquals("Himbeeren", IngredientCatalog.canonicalName("Himbeeren TK"))
        assertEquals("Ei", IngredientCatalog.canonicalName("Ei K. M"))
        assertEquals("Parmesan", IngredientCatalog.canonicalName("Käse Parmesan"))
        // Cherrytomaten sind eigene Zutaten (Stückgewicht 15 g statt 100 g)
        assertEquals("Cherrytomate", IngredientCatalog.canonicalName("Kirschtomaten"))
        assertEquals("Tomate", IngredientCatalog.canonicalName("Strauchtomaten"))
    }

    @Test fun recipeIngredientsMissingAfterV9HaveEntries() {
        // v10: Lücken aus der Korpus-Analyse der Rezepte, auch mit verlorener Klammer („Öl (Raps-)“ → „Öl Raps-“)
        assertEquals("Schwarzkümmel", IngredientCatalog.canonicalName("Schwarzkümmel"))
        assertEquals("Fünf-Gewürz-Pulver", IngredientCatalog.canonicalName("Five Spice"))
        assertEquals("Backaroma", IngredientCatalog.canonicalName("Bittermandelaroma"))
        assertEquals("Nori", IngredientCatalog.canonicalName("Noriblätter Algenblätter"))
        assertEquals("Lammhackfleisch", IngredientCatalog.canonicalName("Lammhack"))
        assertEquals("Crème double", IngredientCatalog.canonicalName("Creme double"))
        assertEquals("Pflanzenöl", IngredientCatalog.canonicalName("Öl Raps-"))
        assertEquals("Fladenbrot", IngredientCatalog.canonicalName("Kebab-Brot"))
        assertEquals("Hokkaidokürbis", IngredientCatalog.canonicalName("Kürbisfleisch Butternuss-"))
        assertEquals("Weißwein", IngredientCatalog.canonicalName("Wein"))
    }

    @Test fun waterIsNeverBought() {
        assertTrue(IngredientCatalog.neverBuy("Wasser"))
        assertTrue(IngredientCatalog.neverBuy("Leitungswasser"))
        assertFalse(IngredientCatalog.neverBuy("Mineralwasser"))
    }

    @Test fun guessesSupermarketCategory() {
        assertEquals("Zutaten & Gewürze", IngredientCatalog.guessCategory("Paprikapulver"))
        assertEquals("Milch & Käse", IngredientCatalog.guessCategory("Schmand"))
        assertEquals("Obst & Gemüse", IngredientCatalog.guessCategory("Zucchini"))
        assertEquals("Fleisch & Fisch", IngredientCatalog.guessCategory("Schweinebraten"))
        assertEquals("Zutaten & Gewürze", IngredientCatalog.guessCategory("Kokosmilch"))
        assertEquals("Milch & Käse", IngredientCatalog.guessCategory("Ei"))
        assertEquals("Brot & Gebäck", IngredientCatalog.guessCategory("Vollkornbrot"))
        assertEquals("Zutaten & Gewürze", IngredientCatalog.guessCategory("Kartoffelmehl"))
        assertEquals("Obst & Gemüse", IngredientCatalog.guessCategory("Zuckermais, tiefgekühlt"))
        assertEquals("Zutaten & Gewürze", IngredientCatalog.guessCategory("Rohrohrzucker"))
        assertNull(IngredientCatalog.guessCategory("Backpapier"), "kein Lebensmittel")
        // Mehl und Hefe im Namen machen aus Fleisch und Käse keine Backzutat, Zwiebel und Milch aus Brot kein anderes
        assertEquals("Fleisch & Fisch", IngredientCatalog.guessCategory("Kalbsschnitzel mehliert, gebraten"))
        assertEquals("Milch & Käse", IngredientCatalog.guessCategory("Käsekuchen (Hefeteig)"))
        assertEquals("Brot & Gebäck", IngredientCatalog.guessCategory("Zwiebelbrot"))
        assertEquals("Brot & Gebäck", IngredientCatalog.guessCategory("Milchbrötchen, abgepackt"))
        assertEquals("Getreideprodukte", IngredientCatalog.guessCategory("Maisgrieß"))
        assertEquals("Zutaten & Gewürze", IngredientCatalog.guessCategory("Maismehl"))
        assertNull(IngredientCatalog.guessCategory("Drachenfrucht"))
    }
}
