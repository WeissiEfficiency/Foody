package de.foody.feature.heute.tagebuch

import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.heute.RezeptKurz
import de.foody.domain.BlsTreffer
import de.foody.domain.IngredientCatalog
import de.foody.domain.NutrientBasis
import de.foody.domain.NutritionResult
import de.foody.domain.Suchkandidat
import de.foody.domain.Suchrang
import de.foody.domain.Trefferart
import de.foody.domain.ZutatArt

/**
 * Eine Zeile unter „Lebensmittel“ in Erfassen: aus dem Katalog ([zutatId]) oder aus dem BLS ([bls]). [info] nennt
 * Quelle und kcal („Zutat · 64 kcal je 100 ml“, „BLS · 357 kcal je 100 g“).
 */
data class Lebensmitteltreffer(val name: String, val info: String?, val zutatId: String? = null, val bls: BlsTreffer? = null)

/**
 * BLS-Treffer zur Suche [anfrage]: für den ganzen Text und, wenn der nichts fand, für jedes Ersatzwort
 * ([Suchrang.ersatzWoerter]).
 */
internal data class BlsSuchergebnis(
    val anfrage: String,
    val haupt: List<Suchkandidat<BlsTreffer>>,
    val ersatz: Map<String, List<Suchkandidat<BlsTreffer>>>,
) {
    companion object {
        val LEER = BlsSuchergebnis("", emptyList(), emptyMap())
    }
}

/** Was die Suche in Erfassen zeigt: Rezepte, Lebensmittel und, wenn nur ein Wort etwas fand, dieses Wort. */
internal data class Suchtreffer(val rezepte: List<RezeptKurz>, val lebensmittel: List<Lebensmitteltreffer>, val ersatzFuer: String?)

/**
 * Rezepte und Lebensmittel zur Suche [s] (Regel 44); BLS-Treffer zu einem anderen Text (die Suche läuft noch) zählen
 * nicht. Ersatz nur, wenn weder Rezept noch Lebensmittel passt.
 */
internal fun suchtreffer(s: String, rezepte: List<RezeptKurz>, k: KatalogSicht, bls: BlsSuchergebnis): Suchtreffer {
    val passend = if (bls.anfrage == s) bls else BlsSuchergebnis.LEER
    val gefundeneRezepte = rezepteZu(s, rezepte)
    val gefunden = lebensmittel(s, k, passend.haupt)
    val ersatz = if (gefunden.isEmpty() && gefundeneRezepte.isEmpty()) ersatz(s, k, passend) else null
    return Suchtreffer(gefundeneRezepte, ersatz?.second ?: gefunden, ersatz?.first)
}

/**
 * Katalog und BLS gemeinsam geordnet (Regel 44): Rang, dann wie oft gegessen ([KatalogSicht.oft]), dann Katalog vor
 * BLS. Ein Katalogname zählt auch über sein Synonym („Semmel“ → „Brötchen“); BLS-Treffer, die so schon im Katalog
 * stehen, fallen weg. Höchstens [MAX_TREFFER].
 */
internal fun lebensmittel(suche: String, k: KatalogSicht, bls: List<Suchkandidat<BlsTreffer>>): List<Lebensmitteltreffer> =
    gerankt(suche, k, bls).map { it.wert }

/** Wie [lebensmittel], mit dem Rang jedes Treffers. */
private fun gerankt(suche: String, k: KatalogSicht, bls: List<Suchkandidat<BlsTreffer>>): List<Suchkandidat<Lebensmitteltreffer>> {
    if (suche.isBlank()) return emptyList()
    val synonym = IngredientCatalog.canonicalName(suche).lowercase()
    val woerter = Suchrang.woerter(suche).map { listOf(it) }
    val katalog = k.zutaten.mapNotNull { z ->
        val name = k.suchnamen[z.id] ?: Suchrang.Suchname(z.name)
        val art = if (z.name.lowercase() == synonym) Trefferart.GLEICH else Suchrang.rang(name, woerter)
        art?.let { Suchkandidat(Lebensmitteltreffer(z.name, katalogInfo(k.nachId[z.id]), zutatId = z.id), it, k.oft[z.id] ?: 0, true, z.name) }
    }
    val namen = k.zutaten.mapTo(HashSet()) { it.name.lowercase() }
    val ausBls = bls.filterNot { it.wert.vorschlagName.lowercase() in namen }.map { c ->
        val treffer = Lebensmitteltreffer(c.wert.vorschlagName, "BLS · " + (blsInfo(c.wert) ?: "ohne Nährwerte"), bls = c.wert)
        Suchkandidat(treffer, c.art, 0, false, c.name, c.vorrang)
    }
    return Suchrang.ordnen(katalog + ausBls).take(MAX_TREFFER)
}

/** Rezepte zur Suche, nach [Suchrang] geordnet; ohne Suchtext alle Vorschläge, wie sie kommen. */
internal fun rezepteZu(suche: String, rezepte: List<RezeptKurz>): List<RezeptKurz> = if (suche.isBlank()) {
    rezepte.take(MAX_TREFFER)
} else {
    Suchrang.ordnen(rezepte.mapNotNull { r -> Suchrang.rang(r.titel, suche)?.let { Suchkandidat(r, it, name = r.titel) } })
        .take(MAX_TREFFER).map { it.wert }
}

/**
 * Ersatz, wenn mehrere Wörter zusammen weder Rezept noch Lebensmittel finden (Regel 44): das erste Ersatzwort
 * ([Suchrang.ersatzWoerter], hinten zuerst), zu dem es Lebensmittel ohne Tippfehler gibt, mit ihnen; sonst `null`.
 */
internal fun ersatz(suche: String, k: KatalogSicht, bls: BlsSuchergebnis): Pair<String, List<Lebensmitteltreffer>>? =
    Suchrang.ersatzWoerter(suche).firstNotNullOfOrNull { w ->
        val echte = gerankt(w, k, bls.ersatz[w].orEmpty()).filter { it.art != Trefferart.AEHNLICH }
        echte.takeIf { it.isNotEmpty() }?.let { w to it.map { c -> c.wert } }
    }

/** Nebenzeile eines Katalogtreffers: Zutat oder Produkt (mit Marke) und kcal je 100 g bzw. 100 ml. */
internal fun katalogInfo(z: ZutatEntity?): String? {
    z ?: return null
    val art = if (z.art == ZutatArt.PRODUKT) listOfNotNull("Produkt", z.marke?.takeIf { it.isNotBlank() }) else listOf("Zutat")
    val basis = if (z.nutrientBasis == NutrientBasis.PER_100_ML) "100 ml" else "100 g"
    val kcal = z.energyKj?.let { "${NutritionResult.kcal(it)} kcal je $basis" } ?: "ohne Nährwerte"
    return (art + kcal).joinToString(" · ")
}
