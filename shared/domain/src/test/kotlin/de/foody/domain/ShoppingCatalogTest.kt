package de.foody.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShoppingCatalogTest {
    @Test fun noDuplicateItemsAcrossSections() {
        val keys = ShoppingCatalog.sections.flatMap { s -> s.items.map { IngredientCatalog.canonicalName(it.name).lowercase() } }
        val duplicates = keys.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        assertTrue(duplicates.isEmpty(), "Doppelt im Katalog: $duplicates")
    }

    @Test fun recipeIngredientsMatchCatalogTiles() {
        // Planer-Einträge tragen kanonische Namen – die passende Kachel muss sie erkennen
        assertTrue(ShoppingCatalog.sameItem("Zwiebeln", "Zwiebel"))
        assertTrue(ShoppingCatalog.sameItem("Mehl", "Weizenmehl"))
        assertEquals("🧅", ShoppingCatalog.emojiFor("Zwiebel"))
    }

    @Test fun sectionsComeFromCatalogThenFromOldCategories() {
        assertEquals("Obst & Gemüse", ShoppingCatalog.sectionFor(null, "Tomate"))
        assertEquals("Milch & Käse", ShoppingCatalog.sectionFor("Kühlregal", "Skyr"))
        assertEquals("Zutaten & Gewürze", ShoppingCatalog.sectionFor("Öle & Gewürze", "Garam Masala"))
        assertEquals(ShoppingCatalog.OWN_ITEMS, ShoppingCatalog.sectionFor(null, "schoki"))
    }

    @Test fun searchPrefersWordStart() {
        val hits = ShoppingCatalog.search("milch").map { it.first.name }
        assertEquals("Milch", hits.first())
        assertTrue("Hafermilch" in hits)
    }

    /** Regel 58: Zutatenkatalog und Einkaufsliste nennen dieselbe Abteilung; ältere Kategorien werden übersetzt. */
    @Test fun kategorieWieDieEinkaufsliste() {
        assertEquals("Milch & Käse", ShoppingCatalog.kategorie("Kühlregal", "Skyr"))
        assertEquals("Zutaten & Gewürze", ShoppingCatalog.kategorie("Kühlregal", "Hefe"), "wie in der Einkaufsliste")
        assertEquals("Getränke", ShoppingCatalog.kategorie("Getränke", "Hefe"), "selbst gewählt gilt")
        for (name in listOf("Dinkelmehl", "Haselnüsse", "Weizenmehl")) {
            assertEquals("Zutaten & Gewürze", ShoppingCatalog.kategorie("Trockenwaren", name), "$name: alle Mehle und Nüsse zusammen")
        }
        assertEquals("Getreideprodukte", ShoppingCatalog.kategorie("Trockenwaren", "Bulgur"))
        assertEquals("Meine Ecke", ShoppingCatalog.kategorie("Meine Ecke", "Hefe"))
        assertNull(ShoppingCatalog.kategorie(null, "Hefe"))
        for (alt in listOf("Kühlregal", "Öle & Gewürze", "Konserven", "Backzutaten", "Trockenwaren", "Brot & Backwaren")) {
            for (name in listOf("Skyr", "Hefe", "Mais", "Reis")) {
                assertEquals(ShoppingCatalog.sectionFor(alt, name), ShoppingCatalog.kategorie(alt, name), "$alt, $name")
            }
        }
    }

    /** Was Foody rät, steht auch zur Wahl. */
    @Test fun geratenIstWaehlbar() {
        val essen = ShoppingCatalog.sections.filter { it.name in ShoppingCatalog.lebensmittel }.flatMap { it.items }
        for (artikel in essen) assertTrue(IngredientCatalog.guessCategory(artikel.name) in ShoppingCatalog.lebensmittel, artikel.name)
        assertEquals("Getränke", ShoppingCatalog.lebensmittel.last())
    }
}
