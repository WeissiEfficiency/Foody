package de.foody.core.data.zutaten

import de.foody.core.data.db.ZusatzNaehrwerte
import de.foody.core.data.db.ZutatEntity
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.domain.NutritionResult
import de.foody.domain.ZutatArt
import java.math.BigDecimal
import java.math.RoundingMode

/** Quelle von Nährwerten, die im Editor eingegeben wurden (wie v1). */
const val EIGENE_ANGABE = "Eigene Angabe"

/**
 * Überträgt nur die Felder, deren Text sich von [vorher] zu [nachher] geändert hat, auf diesen (aktuellen) Stand:
 * Unberührtes bleibt exakt, auch ein Sync-Stand, der während des Bearbeitens kam. Wurden Nährwerte geändert: ohne Werte
 * keine Basis und keine Quelle; mit Werten Basis mindestens „je 100 g“ und – wenn die Quelle unberührt blieb –
 * [EIGENE_ANGABE] (sonst gälte eine bearbeitete Startzutat beim nächsten Startdaten-Update als unverändert). Nur Open
 * Food Facts bleibt als Quelle stehen, mit dem Zusatz „von Hand geändert“ ([NaehrwertHerkunft.mitVonHand], Regel 42).
 *
 * Mit [scan] (Packung im Editor übernommen): kcal wie gescannt → genauer kJ-Wert der Packung ([energieKj]); steht die
 * Quelle des Scans im Entwurf, bleibt sie – auch beim erneuten Scan einer Zutat, die sie schon trägt – und übrige
 * Nährwerte, Herkunfts-Code und Marke folgen der Packung ([mitPackungsherkunft], Regel 42). Weicht der Entwurf danach
 * von der Packung ab, bekommt Open Food Facts denselben Zusatz. Wechselt die Basis ohne übernommene Packung, fallen
 * übrige Nährwerte und Herkunfts-Code weg: Sie galten für die alte Basis.
 */
internal fun ZutatEntity.mitAenderungen(
    vorher: ZutatEntwurf,
    nachher: ZutatEntwurf,
    mitName: Boolean = true,
    scan: Packungswerte? = null,
): ZutatEntity {
    fun zahl(alt: String, neu: String, wert: BigDecimal?): BigDecimal? = if (alt == neu) wert else zahlAus(neu)
    fun text(alt: String, neu: String, wert: String?): String? = if (alt == neu) wert else neu.trim().ifEmpty { null }

    // Mit Scan zählt auch ein gleicher kcal-Text (1500 statt 1502 kJ ergeben beide „359“): der genaue Packungswert gilt
    val kcalNeu = nachher.kcal != vorher.kcal ||
        (scan != null && scan.kcalWieGescannt(nachher.kcal) && energyKj != scan.werte[Nutrient.ENERGY_KJ])
    var z = copy(
        canonicalName = if (mitName && nachher.name != vorher.name) nameBereinigt(nachher.name) else canonicalName,
        category = if (nachher.kategorie != vorher.kategorie) nachher.kategorie else category,
        nutrientBasis = if (nachher.basis != vorher.basis) nachher.basis else nutrientBasis,
        energyKj = if (kcalNeu) energieKj(nachher.kcal, scan) else energyKj,
        protein = zahl(vorher.eiweiss, nachher.eiweiss, protein),
        carbs = zahl(vorher.kohlenhydrate, nachher.kohlenhydrate, carbs),
        sugar = zahl(vorher.zucker, nachher.zucker, sugar),
        fat = zahl(vorher.fett, nachher.fett, fat),
        fiber = zahl(vorher.ballaststoffe, nachher.ballaststoffe, fiber),
        salt = zahl(vorher.salz, nachher.salz, salt),
        densityGPerMl = zahl(vorher.dichte, nachher.dichte, densityGPerMl),
        pieceWeightG = zahl(vorher.stueckgewicht, nachher.stueckgewicht, pieceWeightG),
        barcode = text(vorher.strichcode, nachher.strichcode, barcode),
        nutrientSource = text(vorher.quelle, nachher.quelle, nutrientSource),
    )
    val naehrwerteGeaendert = kcalNeu || nachher.basis != vorher.basis || NAEHRWERTFELDER.any { it(vorher) != it(nachher) }
    val packungUebernommen = scan != null && nachher.quelle.trim() == scan.quelle
    if (packungUebernommen) {
        z = z.mitPackungsherkunft(scan, neueBasis = nutrientBasis != null && z.nutrientBasis != nutrientBasis, vorherQuelle = nutrientSource)
        if (nachher.andereNaehrwerteAls(vorher.mitPackung(scan).first)) z = z.vonHandGeaendert()
    } else if (nachher.basis != vorher.basis) {
        z = z.copy(zusatz = ZusatzNaehrwerte(), herkunftCode = null)
    }
    if (!naehrwerteGeaendert) return z
    // Ohne Makros keine Basis; übrige Werte und Herkunfts-Code hingen an ihr
    if (!z.hatNaehrwerte()) return z.copy(nutrientBasis = null, nutrientSource = null, zusatz = ZusatzNaehrwerte(), herkunftCode = null)
    z = z.copy(nutrientBasis = z.nutrientBasis ?: NutrientBasis.PER_100_G)
    return when {
        packungUebernommen || nachher.quelle != vorher.quelle -> z
        NaehrwertHerkunft.ausQuelle(z.nutrientSource) != NaehrwertHerkunft.OPEN_FOOD_FACTS -> z.copy(nutrientSource = EIGENE_ANGABE)
        nachher.andereNaehrwerteAls(vorher) -> z.vonHandGeaendert()
        else -> z
    }
}

/** Quelle Open Food Facts mit dem Zusatz „von Hand geändert“; jede andere Quelle bleibt. */
private fun ZutatEntity.vonHandGeaendert(): ZutatEntity = nutrientSource
    ?.takeIf { NaehrwertHerkunft.ausQuelle(it) == NaehrwertHerkunft.OPEN_FOOD_FACTS }
    ?.let { copy(nutrientSource = NaehrwertHerkunft.mitVonHand(it)) } ?: this

private val NAEHRWERTFELDER: List<(ZutatEntwurf) -> String> =
    listOf({ it.kcal }, { it.eiweiss }, { it.kohlenhydrate }, { it.zucker }, { it.fett }, { it.ballaststoffe }, { it.salz })

/** Andere Nährwerte oder eine andere Basis als [andere]? „7,0“ ist dasselbe wie „7“, ohne Basis gilt je 100 g. */
private fun ZutatEntwurf.andereNaehrwerteAls(andere: ZutatEntwurf): Boolean {
    fun gleich(a: String, b: String) = a.trim() == b.trim() || zahlAus(a)?.let { x -> zahlAus(b)?.compareTo(x) } == 0
    return (basis ?: NutrientBasis.PER_100_G) != (andere.basis ?: NutrientBasis.PER_100_G) || NAEHRWERTFELDER.any { !gleich(it(this), it(andere)) }
}

/**
 * Art, Marke und Herkunft einer Zutat, wie sie nach dem Speichern dastehen; [bisher] ist die gespeicherte Herkunft,
 * [mitWerten], ob sie dann Nährwerte hat. [vonHand] und [bisherVonHand]: Werte aus Open Food Facts, von Hand geändert.
 */
data class ZutatAngaben(
    val art: ZutatArt,
    val marke: String?,
    val herkunft: NaehrwertHerkunft?,
    val bisher: NaehrwertHerkunft?,
    val mitWerten: Boolean,
    val vonHand: Boolean = false,
    val bisherVonHand: Boolean = false,
)

/**
 * Was [ZutatenRepository.speichern] mit denselben Angaben aus Art, Marke und Herkunft macht: Der Editor zeigt damit
 * schon vor dem Speichern, was gespeichert wird. Von Hand geänderte Werte werden [EIGENE_ANGABE]; Open Food Facts bleibt
 * die Herkunft, mit [ZutatAngaben.vonHand] – auch, wenn die Packung erst in dieser Bearbeitung gescannt wurde ([scan])
 * und danach ein Wert geändert wird. Art und Herkunft folgen wie in `ZutatDao.upsert` aus Strichcode und Quelle (Regel 42).
 */
fun ZutatEntity.angabenNach(vorher: ZutatEntwurf, nachher: ZutatEntwurf, scan: Packungswerte? = null): ZutatAngaben {
    val neu = mitAenderungen(vorher, nachher, scan = scan)
    return ZutatAngaben(
        art = if (neu.barcode.isNullOrBlank()) neu.art else ZutatArt.PRODUKT,
        marke = neu.marke,
        herkunft = NaehrwertHerkunft.ausQuelle(neu.nutrientSource),
        bisher = naehrwertHerkunft,
        mitWerten = neu.hatNaehrwerte(),
        vonHand = NaehrwertHerkunft.vonHandGeaendert(neu.nutrientSource),
        bisherVonHand = NaehrwertHerkunft.vonHandGeaendert(nutrientSource),
    )
}

/** Energie oder ein Makro bekannt? Sonst steht die Zutat „ohne Nährwerte“ da. */
fun ZutatEntity.hatNaehrwerte(): Boolean = listOf(energyKj, protein, carbs, sugar, fat, fiber, salt).any { it != null }

/** kcal → kJ; ×4,184 hängt drei Nachkommastellen an, die Sync-Grenze erlaubt höchstens [KJ_STELLEN]. */
internal fun kjAusKcal(kcal: BigDecimal): BigDecimal =
    NutritionResult.kcalToKj(kcal).let { if (it.scale() > KJ_STELLEN) it.setScale(KJ_STELLEN, RoundingMode.HALF_UP) else it }

private const val KJ_STELLEN = 20
