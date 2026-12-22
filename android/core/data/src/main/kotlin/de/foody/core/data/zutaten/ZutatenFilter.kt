package de.foody.core.data.zutaten

import de.foody.core.data.db.ZutatEntity
import de.foody.domain.IngredientCatalog
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.NutritionResult
import de.foody.domain.ShoppingCatalog
import de.foody.domain.ZutatArt

/**
 * Eine Zeile des Zutatenkatalogs; [kcal] je 100 g/ml, `null`, wenn sie fehlen; [mitWerten]: kcal oder ein Makro bekannt;
 * [eigen] = keine Startzutat; [herkunft] der Nährwerte, [vonHand] = aus Open Food Facts und danach von Hand geändert.
 */
data class ZutatKurz(
    val id: String,
    val name: String,
    val kategorie: String?,
    val kcal: Int?,
    val rezepte: Int,
    val strichcode: String?,
    val eigen: Boolean,
    val art: ZutatArt = ZutatArt.ZUTAT,
    val marke: String? = null,
    val herkunft: NaehrwertHerkunft? = null,
    val mitWerten: Boolean = kcal != null,
    val vonHand: Boolean = false,
)

/** Filterchips des Katalogs; mehrere gelten zusammen. „Ohne Nährwerte“ findet auch, wo nur die kcal fehlen. */
enum class ZutatFilter { OHNE_NAEHRWERTE, EIGENE, UNBENUTZT, MIT_STRICHCODE }

private fun ZutatFilter.passt(z: ZutatKurz): Boolean = when (this) {
    ZutatFilter.OHNE_NAEHRWERTE -> z.kcal == null
    ZutatFilter.EIGENE -> z.eigen
    ZutatFilter.UNBENUTZT -> z.rezepte == 0
    ZutatFilter.MIT_STRICHCODE -> z.strichcode != null
}

/**
 * Suche (getrimmt) als Teilstring ohne Groß/klein oder über den Katalognamen („Zwiebeln“ findet „Zwiebel“) und alle
 * gewählten Filter; die Reihenfolge der Liste bleibt.
 */
fun filtern(liste: List<ZutatKurz>, suche: String, filter: Set<ZutatFilter>): List<ZutatKurz> {
    val s = suche.trim()
    val katalog = if (s.isEmpty()) "" else IngredientCatalog.canonicalName(s)
    return liste.filter { z ->
        (s.isEmpty() || z.name.contains(s, ignoreCase = true) || z.name.equals(katalog, ignoreCase = true)) &&
            filter.all { it.passt(z) }
    }
}

/** Präfix der IDs aus dem Startkatalog. */
internal const val START_PRAEFIX = "seed-"

internal fun ZutatEntity.kurz(rezepte: Int): ZutatKurz = ZutatKurz(
    id = id,
    name = canonicalName,
    kategorie = ShoppingCatalog.kategorie(category, canonicalName),
    kcal = energyKj?.let { NutritionResult.kcal(it) },
    rezepte = rezepte,
    strichcode = barcode,
    eigen = !id.startsWith(START_PRAEFIX),
    art = art,
    marke = marke,
    herkunft = naehrwertHerkunft,
    mitWerten = hatNaehrwerte(),
    vonHand = NaehrwertHerkunft.vonHandGeaendert(nutrientSource),
)
