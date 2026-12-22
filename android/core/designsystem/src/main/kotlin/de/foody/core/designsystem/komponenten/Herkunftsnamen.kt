package de.foody.core.designsystem.komponenten

import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.ZutatArt

/**
 * Anzeigename der Herkunft von Nährwerten („BLS“, „Open Food Facts“), mit [vonHand] „Open Food Facts, geändert“
 * (Regel 42). Gespeichert wird der Enum-Name.
 */
fun NaehrwertHerkunft.anzeigename(vonHand: Boolean = false): String = when (this) {
    NaehrwertHerkunft.EIGENE_ANGABE -> "Eigene Angabe"
    NaehrwertHerkunft.STARTDATEN -> "Startdaten"
    NaehrwertHerkunft.BLS -> "BLS"
    NaehrwertHerkunft.OPEN_FOOD_FACTS -> if (vonHand) "Open Food Facts, geändert" else "Open Food Facts"
    NaehrwertHerkunft.NAEHRWERTTABELLE -> "Nährwerttabelle"
    NaehrwertHerkunft.KI_SCHAETZUNG -> "Foto-Schätzung"
    NaehrwertHerkunft.REZEPT -> "Rezept"
}

/** Quelle und Lizenz der Produktdaten; die ODbL verlangt beides (ADR 0026). */
const val OPEN_FOOD_FACTS_LIZENZ = "Open Food Facts (openfoodfacts.org), Lizenz ODbL"

/** Steht in einer Zeile anstelle der kcal bzw. der Herkunft, wenn die Zutat keine Nährwerte hat. */
const val OHNE_NAEHRWERTE = "ohne Nährwerte"

/** Was einer Katalog-Zutat fehlt: „ohne Nährwerte“, „ohne kcal“, wenn nur die fehlen; sonst `null`. */
fun fehlendeWerte(mitKcal: Boolean, mitWerten: Boolean): String? = when {
    mitKcal -> null
    mitWerten -> "ohne kcal"
    else -> OHNE_NAEHRWERTE
}

/** Anzeigename der Art: „Zutat“ oder „Produkt“. */
fun ZutatArt.anzeigename(): String = when (this) {
    ZutatArt.ZUTAT -> "Zutat"
    ZutatArt.PRODUKT -> "Produkt"
}

/** Marke, die eine Zeile zur Art nennt: nur beim Produkt; `null` ohne. */
fun markeZurArt(art: ZutatArt, marke: String?): String? = marke?.trim()?.takeIf { art == ZutatArt.PRODUKT && it.isNotEmpty() }

/**
 * Marke für die Zeile unter [name]; `null`, wenn der Name sie schon nennt („Kellogg's Cornflakes“ mit Marke
 * „Kellogg S“). Verglichen werden ganze Wörter: „Sojajoghurt“ nennt die Marke „ja!“ nicht.
 */
fun markeNebenName(marke: String?, name: String): String? {
    val gesucht = marke.orEmpty().lowercase().filter(Char::isLetterOrDigit)
    if (gesucht.isEmpty()) return null
    val woerter = name.lowercase().split(KEIN_WORTZEICHEN).filter { it.isNotEmpty() }
    val genannt = woerter.indices.any { von ->
        woerter.drop(von).runningReduce(String::plus).any { it == gesucht }
    }
    return marke?.trim().takeUnless { genannt }
}

private val KEIN_WORTZEICHEN = Regex("""[^\p{L}\p{N}]+""")
