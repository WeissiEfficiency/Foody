package de.foody.core.data.zutaten

import de.foody.domain.Auffaelligkeit
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.domain.Plausibilitaet
import de.foody.domain.Pruefwerte
import java.math.BigDecimal
import java.util.Locale

/*
 * Texte der Werteprüfung (Regel 40, V9) für Eintragen und den Zutateneditor: je Auffälligkeit ein Satz, der mit
 * „bitte prüfen“ endet. Gespeichert wird nach einer Rückfrage trotzdem.
 */

const val UEBER_HUNDERT = "Die Nährstoffe ergeben zusammen mehr als 100 g je 100 – bitte prüfen."

const val ZUCKER_UEBER_KH = "Mehr Zucker als Kohlenhydrate – bitte prüfen."

const val GESAETTIGTE_UEBER_FETT = "Mehr gesättigte Fettsäuren als Fett – bitte prüfen."

/** Hinweis, wenn die kcal nicht zu den Makros passen; [ausMakros]: kcal aus den Makros. */
fun kcalHinweisText(ausMakros: Int): String =
    "kcal passen nicht zu den Nährwerten (≈ ${String.format(Locale.GERMAN, "%,d", ausMakros)} kcal) – bitte prüfen."

/** Hinweis, wenn die Nährstoffe einer freien Angabe mehr wiegen als ihre [gramm]. */
fun ueberMengeText(gramm: BigDecimal): String = "Die Nährstoffe ergeben zusammen mehr als die ${zahlText(gramm)} g – bitte prüfen."

/** Hinweis, wenn Salz und Natrium nicht zusammenpassen; [ausNatrium]: Salz in g aus dem Natrium. */
fun salzHinweisText(ausNatrium: BigDecimal): String = "Salz passt nicht zum Natrium (≈ ${zahlText(ausNatrium)} g) – bitte prüfen."

/** Der Satz zu [a]; [jeHundert]: Die Werte gelten je 100 g bzw. ml (sonst für die Menge einer freien Angabe). */
fun hinweisText(a: Auffaelligkeit, jeHundert: Boolean): String = when (a) {
    is Auffaelligkeit.MehrAlsMenge -> if (jeHundert) UEBER_HUNDERT else ueberMengeText(a.menge)
    is Auffaelligkeit.KcalPasstNicht -> kcalHinweisText(a.ausMakros)
    Auffaelligkeit.ZuckerUeberKohlenhydrate -> ZUCKER_UEBER_KH
    Auffaelligkeit.GesaettigteUeberFett -> GESAETTIGTE_UEBER_FETT
    is Auffaelligkeit.SalzPasstNicht -> salzHinweisText(a.ausNatrium)
}

/** Nährwertfelder des Editors und ihr Nährstoff. */
private val NAEHRWERTE: List<Pair<Nutrient, (ZutatEntwurf) -> String>> = listOf(
    Nutrient.ENERGY_KJ to ZutatEntwurf::kcal, Nutrient.PROTEIN_G to ZutatEntwurf::eiweiss,
    Nutrient.CARBS_G to ZutatEntwurf::kohlenhydrate, Nutrient.SUGAR_G to ZutatEntwurf::zucker, Nutrient.FAT_G to ZutatEntwurf::fett,
    Nutrient.FIBER_G to ZutatEntwurf::ballaststoffe, Nutrient.SALT_G to ZutatEntwurf::salz,
)

/** Werte, die der Editor nicht zeigt, die aber mitgeprüft werden. */
private val UNSICHTBAR = listOf(Nutrient.SATURATED_FAT_G, Nutrient.ALCOHOL_G, Nutrient.SODIUM_MG)

/**
 * Werte prüfen im Zutateneditor (V9): gemeldet wird nur, was aus einem gegenüber [vorher] geänderten Nährwert folgt –
 * unveränderte Werte (Startdaten, BLS: Johannisbeere mit Fruchtsäuren) fragen nicht bei jedem Umbenennen nach. Geprüft
 * wird je 100 g bzw. ml; gesättigte Fettsäuren, Alkohol und Natrium kommen aus einer übernommenen [packung] (dann
 * gelten sie als geändert), sonst aus den [gespeichert]en Werten der Zutat. Je 100 ml wird das Gewicht nicht verglichen.
 */
fun werteHinweise(vorher: ZutatEntwurf, entwurf: ZutatEntwurf, packung: Packungswerte?, gespeichert: Map<Nutrient, BigDecimal> = emptyMap()): List<String> {
    val geaendert = NAEHRWERTE.filter { (_, feld) -> feld(vorher).trim() != feld(entwurf).trim() }.map { it.first }.toSet() +
        (if (packung != null) UNSICHTBAR else emptyList())
    if (geaendert.isEmpty()) return emptyList()
    val zusatz = packung?.werte ?: gespeichert
    val w = Pruefwerte(
        kcal = zahlAus(entwurf.kcal), eiweiss = zahlAus(entwurf.eiweiss), kohlenhydrate = zahlAus(entwurf.kohlenhydrate),
        fett = zahlAus(entwurf.fett), ballaststoffe = zahlAus(entwurf.ballaststoffe), zucker = zahlAus(entwurf.zucker),
        salz = zahlAus(entwurf.salz), gesaettigte = zusatz[Nutrient.SATURATED_FAT_G], alkohol = zusatz[Nutrient.ALCOHOL_G],
        natriumMg = zusatz[Nutrient.SODIUM_MG], menge = BigDecimal(100).takeIf { entwurf.basis != NutrientBasis.PER_100_ML },
    )
    return Plausibilitaet.pruefen(w).filter { a -> a.betrifft.any { it in geaendert } }.map { hinweisText(it, jeHundert = true) }
}
