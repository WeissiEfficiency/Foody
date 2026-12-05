package de.foody.core.data.tagebuch

import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.domain.TagebuchArt

/** Wie viele Einträge „Zuletzt“ beim Eintragen höchstens zeigt. */
const val ZULETZT_MAX = 6

/** Wie viele der jüngsten Einträge für „Zuletzt“ gelesen werden. */
internal const val JUENGSTE = 200

/**
 * „Zuletzt“ beim Eintragen (Regel 38): je Rezept, Zutat bzw. freiem Namen (ohne Groß/klein) nur der jüngste Eintrag,
 * zuletzt angelegte zuerst, höchstens [max]. Ausgelassen wird, was sich so nicht wieder eintragen lässt: ein Rezept, das
 * es nicht mehr gibt ([rezepte]), eine Zutat, die nicht mehr im Katalog steht ([zutaten]), ein Eintrag ohne Portionen
 * bzw. Menge und Einheit und ein freier Eintrag ohne Namen oder kcal.
 */
fun zuletzt(
    juengste: List<TagebuchEintragEntity>,
    rezepte: Set<String>,
    zutaten: Set<String>,
    max: Int = ZULETZT_MAX,
): List<TagebuchEintragEntity> = juengste
    .sortedWith(compareByDescending<TagebuchEintragEntity> { it.createdAt }.thenByDescending { it.id })
    .filter { e ->
        when (e.art) {
            TagebuchArt.REZEPT -> e.rezeptId in rezepte && (e.portionen?.signum() ?: 0) > 0
            TagebuchArt.ZUTAT -> e.zutatId in zutaten && (e.menge?.signum() ?: 0) > 0 && e.einheit != null
            TagebuchArt.FREI -> e.name.isNotBlank() && e.energieKj != null
        }
    }
    .distinctBy { e ->
        when (e.art) {
            TagebuchArt.REZEPT -> "r:${e.rezeptId}"
            TagebuchArt.ZUTAT -> "z:${e.zutatId}"
            TagebuchArt.FREI -> "f:${e.name.trim().lowercase()}"
        }
    }
    .take(max)
