package de.foody.feature.heute.tagebuch

import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.heute.RezeptKurz
import de.foody.core.data.zutaten.Packungswerte
import de.foody.core.data.zutaten.hatNaehrwerte
import de.foody.core.designsystem.komponenten.OHNE_NAEHRWERTE
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.core.designsystem.komponenten.fehlendeWerte
import de.foody.core.designsystem.komponenten.markeNebenName
import de.foody.core.designsystem.komponenten.markeZurArt
import de.foody.core.scan.ProduktSuche
import de.foody.domain.BlsTreffer
import de.foody.domain.IngredientCatalog
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.NutrientBasis
import de.foody.domain.NutritionResult
import de.foody.domain.Suchkandidat
import de.foody.domain.Suchrang
import de.foody.domain.Trefferart

/**
 * Eine Zeile unter „Lebensmittel“ in Erfassen: aus dem Katalog ([zutatId]), dem BLS ([bls]) oder Open Food Facts
 * ([off]). [kcal] steht rechts, [info] darunter nennt Quelle und Bezug („Zutat · je 100 ml“, „Open Food Facts · Ferrero ·
 * je 100 g“).
 */
data class Lebensmitteltreffer(
    val name: String,
    val info: String?,
    val kcal: Int? = null,
    val zutatId: String? = null,
    val bls: BlsTreffer? = null,
    val off: Packungswerte? = null,
)

/**
 * Antwort der Markensuche (V5) zum Text [anfrage]; [hinweis], wenn Open Food Facts nicht antwortete oder die Grenze
 * erreicht ist.
 */
internal data class OffSuchergebnis(val anfrage: String, val treffer: List<Packungswerte>, val hinweis: String? = null) {
    companion object {
        val LEER = OffSuchergebnis("", emptyList())

        fun aus(anfrage: String, a: ProduktSuche.NamenAntwort) = when (a) {
            is ProduktSuche.NamenAntwort.Gefunden -> OffSuchergebnis(anfrage, a.treffer)
            ProduktSuche.NamenAntwort.Offline -> OffSuchergebnis(anfrage, emptyList(), OFF_OFFLINE)
            ProduktSuche.NamenAntwort.Gebremst -> OffSuchergebnis(anfrage, emptyList(), OFF_GEBREMST)
            ProduktSuche.NamenAntwort.Aus -> OffSuchergebnis(anfrage, emptyList())
        }
    }
}

/** Produkte aus Open Food Facts für die Suche: gemerkte ([gemerkt], offline) und die der letzten Markensuche. */
internal data class OffSicht(val gemerkt: List<Packungswerte>, val online: OffSuchergebnis) {
    companion object {
        val LEER = OffSicht(emptyList(), OffSuchergebnis.LEER)
    }
}

const val OFF_OFFLINE = "Open Food Facts ist gerade nicht erreichbar."
const val OFF_GEBREMST = "Open Food Facts: viele Suchen in kurzer Zeit, gleich geht es weiter."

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

/**
 * Was die Suche in Erfassen zeigt: Rezepte, Lebensmittel und, wenn nur ein Wort etwas fand, dieses Wort; [offHinweis],
 * wenn die Markensuche zu diesem Text nicht antworten konnte.
 */
internal data class Suchtreffer(
    val rezepte: List<RezeptKurz>,
    val lebensmittel: List<Lebensmitteltreffer>,
    val ersatzFuer: String?,
    val offHinweis: String? = null,
)

/**
 * Rezepte und Lebensmittel zur Suche [s] (Regel 44); BLS-Treffer zu einem anderen Text (die Suche läuft noch) zählen
 * nicht. Treffer einer früheren Markensuche zählen, soweit sie auch zu [s] passen (Regel 46): So verschwinden sie beim
 * Weitertippen nicht, bis die neue Antwort da ist. Ersatz nur, wenn weder Rezept noch Lebensmittel passt.
 */
internal fun suchtreffer(s: String, rezepte: List<RezeptKurz>, k: KatalogSicht, bls: BlsSuchergebnis, off: OffSicht = OffSicht.LEER): Suchtreffer {
    val passend = if (bls.anfrage == s) bls else BlsSuchergebnis.LEER
    val gefundeneRezepte = rezepteZu(s, rezepte)
    val gefunden = lebensmittel(s, k, passend.haupt, offProdukte(k, off))
    val ersatz = if (gefunden.isEmpty() && gefundeneRezepte.isEmpty()) ersatz(s, k, passend) else null
    val hinweis = off.online.hinweis.takeIf { off.online.anfrage == s }
    return Suchtreffer(gefundeneRezepte, ersatz?.second ?: gefunden, ersatz?.first, hinweis)
}

/**
 * Produkte aus Open Food Facts, die in die Suche dürfen: gemerkte vor denen der Markensuche, ohne Produkte, deren
 * Strichcode schon eine eigene Zutat trägt, und ohne Doppelte (gleicher Strichcode oder gleicher Name und Marke).
 */
internal fun offProdukte(k: KatalogSicht, off: OffSicht): List<Packungswerte> {
    if (off.gemerkt.isEmpty() && off.online.treffer.isEmpty()) return emptyList()
    val eigene = k.nachId.values.mapNotNullTo(HashSet()) { it.barcode }
    val codes = HashSet<String>()
    val namen = HashSet<String>()
    return (off.gemerkt + off.online.treffer).filter { p ->
        val code = p.strichcode ?: return@filter false
        val name = p.name ?: return@filter false
        code !in eigene && codes.add(code) && namen.add(name.lowercase() + "|" + p.marke?.lowercase())
    }
}

/**
 * Katalog, BLS und Open Food Facts gemeinsam geordnet (Regel 44, 46): Rang, dann wie oft gegessen ([KatalogSicht.oft]),
 * dann Katalog vor BLS und Open Food Facts. Ein Katalogname zählt auch über sein Synonym („Semmel“ → „Brötchen“);
 * BLS-Treffer, die so schon im Katalog stehen, fallen weg. Ein Produkt passt über seinen Namen oder „Marke Name“.
 * Höchstens [MAX_TREFFER].
 */
internal fun lebensmittel(
    suche: String,
    k: KatalogSicht,
    bls: List<Suchkandidat<BlsTreffer>>,
    off: List<Packungswerte> = emptyList(),
): List<Lebensmitteltreffer> = gerankt(suche, k, bls, off).map { it.wert }

/** Wie [lebensmittel], mit dem Rang jedes Treffers. */
private fun gerankt(
    suche: String,
    k: KatalogSicht,
    bls: List<Suchkandidat<BlsTreffer>>,
    off: List<Packungswerte> = emptyList(),
): List<Suchkandidat<Lebensmitteltreffer>> {
    if (suche.isBlank()) return emptyList()
    val synonym = IngredientCatalog.canonicalName(suche).lowercase()
    val woerter = Suchrang.woerter(suche).map { listOf(it) }
    val katalog = k.zutaten.mapNotNull { z ->
        val e = k.nachId[z.id]
        val name = k.suchnamen[z.id] ?: Suchrang.Suchname(z.name)
        val art = if (z.name.lowercase() == synonym) Trefferart.GLEICH else Suchrang.rang(name, woerter)
        art?.let { Suchkandidat(Lebensmitteltreffer(z.name, katalogInfo(e), katalogKcal(e), zutatId = z.id), it, k.oft[z.id] ?: 0, true, z.name) }
    }
    val namen = k.zutaten.mapTo(HashSet()) { it.name.lowercase() }
    val ausBls = bls.filterNot { it.wert.vorschlagName.lowercase() in namen }.map { c ->
        Suchkandidat(Lebensmitteltreffer(c.wert.vorschlagName, blsInfo(c.wert), blsKcal(c.wert), bls = c.wert), c.art, 0, false, c.name, c.vorrang)
    }
    val ausOff = off.mapNotNull { p ->
        val name = p.name ?: return@mapNotNull null
        val mitMarke = p.marke?.let { Suchrang.rang("$it $name", woerter) }
        val art = listOfNotNull(Suchrang.rang(name, woerter), mitMarke).minOrNull() ?: return@mapNotNull null
        Suchkandidat(Lebensmitteltreffer(name, offInfo(p), p.kcal, off = p), art, 0, false, name)
    }
    return Suchrang.ordnen(katalog + ausBls + ausOff).take(MAX_TREFFER)
}

/**
 * Nebenzeile eines Produkts aus Open Food Facts: Quelle (Lizenz ODbL), Marke (nicht, wenn der Name sie schon nennt,
 * [markeNebenName]), Bezug der kcal-Zahl („je 100 g“ bzw. „je 100 ml“).
 */
internal fun offInfo(p: Packungswerte): String {
    val bezug = if (p.kcal != null) bezug(p.basis) else OHNE_NAEHRWERTE
    return listOfNotNull(Packungswerte.QUELLE_OFF, markeNebenName(p.marke, p.name.orEmpty()), bezug).joinToString(" · ")
}

private fun bezug(basis: NutrientBasis?) = if (basis == NutrientBasis.PER_100_ML) "je 100 ml" else "je 100 g"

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

/**
 * Nebenzeile eines Katalogtreffers: Zutat oder Produkt (mit Marke wie [offInfo]), bei Werten aus Open Food Facts die
 * Quelle (ADR 0026, Punkt 7; auch „…, geändert“) und Bezug der kcal-Zahl.
 */
internal fun katalogInfo(z: ZutatEntity?): String? {
    z ?: return null
    val bezug = if (z.energyKj != null) bezug(z.nutrientBasis) else fehlendeWerte(mitKcal = false, mitWerten = z.hatNaehrwerte())
    val quelle = z.naehrwertHerkunft?.takeIf { it == NaehrwertHerkunft.OPEN_FOOD_FACTS }?.anzeigename(NaehrwertHerkunft.vonHandGeaendert(z.nutrientSource))
    return listOfNotNull(z.art.anzeigename(), markeNebenName(markeZurArt(z.art, z.marke), z.canonicalName), quelle, bezug).joinToString(" · ")
}

/** kcal einer Zutat je 100 g bzw. 100 ml. */
internal fun katalogKcal(z: ZutatEntity?): Int? = z?.energyKj?.let(NutritionResult::kcal)
