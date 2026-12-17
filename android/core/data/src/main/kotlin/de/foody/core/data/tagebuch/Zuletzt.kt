package de.foody.core.data.tagebuch

import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.domain.Suchrang
import de.foody.domain.TagebuchArt
import de.foody.domain.Trefferart
import java.time.LocalDate

/** Wie viele Einträge „Zuletzt & oft“ beim Eintragen höchstens zeigt. */
const val ZULETZT_MAX = 8

/** Wie viele der jüngsten Einträge für „Zuletzt & oft“ gelesen werden (gut ein Monat bei üblichem Eintragen). */
internal const val JUENGSTE = 300

/** „Oft“ zählt, was in so vielen Tagen bis heute mindestens zweimal eingetragen wurde. */
const val OFT_TAGE = 30L

/** Ein wieder eintragbarer Eintrag (der jüngste seines Rezepts, seiner Zutat bzw. seines Namens) und wie oft er in [OFT_TAGE] kam. */
data class ZuletztKandidat(val eintrag: TagebuchEintragEntity, val anzahl: Int)

/**
 * Kandidaten für „Zuletzt & oft“ (Regel 38), jüngste zuerst: je Rezept, Zutat bzw. freiem Namen (ohne Groß/klein) der
 * jüngste Eintrag mit der Anzahl seiner Einträge seit [heute] − [OFT_TAGE]. Ausgelassen wird, was sich so nicht wieder
 * eintragen lässt: ein Rezept, das es nicht mehr gibt ([rezepte]), eine Zutat, die nicht mehr im Katalog steht
 * ([zutaten]), ein Eintrag ohne Portionen bzw. Menge und Einheit und ein freier Eintrag ohne Namen oder kcal.
 */
fun zuletztKandidaten(
    juengste: List<TagebuchEintragEntity>,
    rezepte: Set<String>,
    zutaten: Set<String>,
    heute: LocalDate,
): List<ZuletztKandidat> {
    val ab = heute.minusDays(OFT_TAGE)
    val anzahl = juengste.filter { !it.datum.isBefore(ab) }.groupingBy(::schluessel).eachCount()
    return juengste
        .sortedWith(compareByDescending<TagebuchEintragEntity> { it.createdAt }.thenByDescending { it.id })
        .filter { e ->
            when (e.art) {
                TagebuchArt.REZEPT -> e.rezeptId in rezepte && (e.portionen?.signum() ?: 0) > 0
                TagebuchArt.ZUTAT -> e.zutatId in zutaten && (e.menge?.signum() ?: 0) > 0 && e.einheit != null
                TagebuchArt.FREI -> e.name.isNotBlank() && e.energieKj != null
            }
        }
        .distinctBy(::schluessel)
        .map { ZuletztKandidat(it, anzahl[schluessel(it)] ?: 0) }
}

/**
 * „Zuletzt & oft“ (Regel 38). Ohne [suche]: die halbe Liste die jüngsten, dann was mindestens zweimal kam (häufigste
 * zuerst), dann weitere jüngste; höchstens [max]. Mit [suche]: alle Kandidaten, deren Name passt ([Suchrang], ohne
 * Tippfehler-Ähnliche), nach Rang, dann wie oft, dann wie jung.
 */
fun zuletztUndOft(kandidaten: List<ZuletztKandidat>, suche: String = "", max: Int = ZULETZT_MAX): List<TagebuchEintragEntity> {
    if (suche.isNotBlank()) {
        return kandidaten.mapNotNull { k -> Suchrang.rang(k.eintrag.name, suche)?.takeIf { it != Trefferart.AEHNLICH }?.let { k to it } }
            .sortedWith(compareBy<Pair<ZuletztKandidat, Trefferart>> { it.second }.thenByDescending { it.first.anzahl })
            .take(max)
            .map { it.first.eintrag }
    }
    val liste = LinkedHashSet<TagebuchEintragEntity>()
    kandidaten.take(max / 2).forEach { liste += it.eintrag }
    kandidaten.filter { it.anzahl >= 2 }.sortedByDescending { it.anzahl }.forEach { if (liste.size < max) liste += it.eintrag }
    kandidaten.forEach { if (liste.size < max) liste += it.eintrag }
    return liste.toList()
}

private fun schluessel(e: TagebuchEintragEntity) = when (e.art) {
    TagebuchArt.REZEPT -> "r:${e.rezeptId}"
    TagebuchArt.ZUTAT -> "z:${e.zutatId}"
    TagebuchArt.FREI -> "f:${e.name.trim().lowercase()}"
}
