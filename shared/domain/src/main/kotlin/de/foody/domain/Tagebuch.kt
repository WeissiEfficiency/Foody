package de.foody.domain

import java.math.BigDecimal
import java.math.RoundingMode

enum class TagebuchArt { REZEPT, ZUTAT, FREI }

/**
 * Nährwerte eines Tagebuch-Eintrags; beim Eintragen berechnet und danach festgehalten.
 * `null` = unbekannt. [vollstaendig] ist false, wenn beim Berechnen Energiewerte fehlten (Anzeige „≥“).
 * [zucker] ist Gesamtzucker in g (Regel 36); [zuckerVollstaendig] ist false, wenn er nur für einen Teil der Zutaten
 * bekannt war oder ganz fehlt. [weitere] hält alle übrigen Nährstoffe (Ballaststoffe, Salz, Mikros; fehlend =
 * unbekannt), [luecken] die Nährstoffe, deren Wert nur für einen Teil des Eintrags bekannt ist (Regel 43).
 */
data class Naehrwerte(
    val energieKj: BigDecimal?,
    val eiweiss: BigDecimal?,
    val kohlenhydrate: BigDecimal?,
    val fett: BigDecimal?,
    val vollstaendig: Boolean,
    val zucker: BigDecimal? = null,
    val zuckerVollstaendig: Boolean = zucker != null,
    val weitere: Map<Nutrient, BigDecimal> = emptyMap(),
    val luecken: Set<Nutrient> = emptySet(),
) {
    val kcal: Int? get() = energieKj?.let(NutritionResult::kcal)

    /** Der Wert von [n], auch wenn er nur für einen Teil bekannt ist; `null` = unbekannt. */
    fun wert(n: Nutrient): BigDecimal? = when (n) {
        Nutrient.ENERGY_KJ -> energieKj
        Nutrient.PROTEIN_G -> eiweiss
        Nutrient.CARBS_G -> kohlenhydrate
        Nutrient.FAT_G -> fett
        Nutrient.SUGAR_G -> zucker
        else -> weitere[n]
    }

    /** Ist [n] ganz bekannt? Nicht, wenn der Wert fehlt oder nur für einen Teil gilt („mind.“, Regeln 36 und 43). */
    fun kennt(n: Nutrient): Boolean = wert(n) != null && n !in luecken && when (n) {
        Nutrient.ENERGY_KJ -> vollstaendig
        Nutrient.SUGAR_G -> zuckerVollstaendig
        else -> true
    }
}

data class EintragWerte(val mahlzeit: Mahlzeit, val werte: Naehrwerte)

/**
 * Summe von Einträgen. [zucker] in ganzen g; [zuckerVollstaendig] ist false, sobald bei einem Eintrag Zucker fehlt
 * oder nur teilweise bekannt war (Anzeige „mind.“). Dasselbe gilt für Eiweiß, Kohlenhydrate und Fett (Regel 43).
 */
data class Summe(
    val kcal: Int,
    val eiweiss: Int,
    val kohlenhydrate: Int,
    val fett: Int,
    val vollstaendig: Boolean,
    val zucker: Int = 0,
    val zuckerVollstaendig: Boolean = true,
    val eiweissVollstaendig: Boolean = true,
    val kohlenhydrateVollstaendig: Boolean = true,
    val fettVollstaendig: Boolean = true,
)

/** Kcal-Basis des Zucker-Richtwerts ohne Tagesziel. */
private const val ZUCKER_BASIS_KCAL = 2000

/**
 * Richtwert für Zucker in g (Regel 36): 10 % der Energie des Tagesziels [kcalZiel] (4 kcal je g), kaufmännisch auf
 * ganze g; ohne sinnvolles Ziel (fehlt oder ≤ 0) für 2.000 kcal, also 50 g. Nach WHO und DGE/DAG/DDG gilt die Grenze
 * für freie Zucker; Foody misst Gesamtzucker daran, also bewusst streng.
 */
fun zuckerRichtwert(kcalZiel: Int?): Int {
    val kcal = kcalZiel?.takeIf { it > 0 } ?: ZUCKER_BASIS_KCAL
    return BigDecimal(kcal).multiply(BigDecimal("0.025")).setScale(0, RoundingMode.HALF_UP).toInt()
}

/** Wie weit [kcal] das Tagesziel [ziel] füllt, von 0 bis 1 (darüber 1); `null` ohne sinnvolles Ziel (fehlt oder ≤ 0). */
fun zielAnteil(kcal: Int, ziel: Int?): Float? = ziel?.takeIf { it > 0 }?.let { (kcal.toFloat() / it).coerceIn(0f, 1f) }

/** Tagessumme und Summen je Mahlzeit (nur Mahlzeiten mit Einträgen). */
data class TagesBilanz(val tag: Summe, val jeMahlzeit: Map<Mahlzeit, Summe>)

/** Rechenregeln des Tagebuchs. Gerechnet wird pro Person: eine Portion je Eintrag ist, was eine Person isst. */
object Tagebuch {
    /** Nachkommastellen beim Skalieren festgehaltener Werte. */
    private const val NACHKOMMA = 6

    /** Nährstoffe mit eigenem Feld in [Naehrwerte]; alle anderen stehen in [Naehrwerte.weitere]. */
    val KERN: Set<Nutrient> = setOf(Nutrient.ENERGY_KJ, Nutrient.PROTEIN_G, Nutrient.CARBS_G, Nutrient.FAT_G, Nutrient.SUGAR_G)

    /** Die Nährstoffe in [Naehrwerte.weitere]. */
    val WEITERE: List<Nutrient> = Nutrient.entries.filter { it !in KERN }

    /** Übrige Werte eines Eintrags und die Lücken des ganzen Eintrags, nach [weitereErgaenzt]. */
    data class Ergaenzung(val weitere: Map<Nutrient, BigDecimal>, val luecken: Set<Nutrient>)

    /**
     * Übrige Werte ([weitere], [luecken]) eines festgehaltenen Eintrags, ergänzt um die von [heute] (Nachtrag, Regel 43):
     * Ein Wert, der fehlt oder nur teilweise bekannt war, nimmt den heutigen samt dessen Lücke; ein ganz bekannter bleibt.
     * Energie, Makros und Zucker und ihre Lücken bleiben, wie sie festgehalten wurden (ADR 0007). `null` ohne Änderung.
     */
    fun weitereErgaenzt(weitere: Map<Nutrient, BigDecimal>, luecken: Set<Nutrient>, heute: Naehrwerte): Ergaenzung? {
        val neu = WEITERE.filter { n -> heute.weitere[n] != null && (weitere[n] == null || n in luecken) }
        if (neu.isEmpty()) return null
        val ergebnis = Ergaenzung(
            weitere = weitere.filterKeys { it in WEITERE } + neu.associateWith { heute.weitere.getValue(it) },
            luecken = luecken - neu.toSet() + neu.filter { it in heute.luecken },
        )
        val vorher = Ergaenzung(weitere.filterKeys { it in WEITERE }, luecken)
        return ergebnis.takeIf { e -> e.luecken != vorher.luecken || e.weitere.any { (n, v) -> vorher.weitere[n]?.compareTo(v) != 0 } }
    }

    /**
     * Werte für [portionen] des Rezepts: alle Nährstoffe, die für mindestens eine Zutat bekannt sind; nur teilweise
     * bekannte stehen in [Naehrwerte.luecken] (Regel 43).
     */
    fun naehrwerteRezept(rezept: Recipe, zutaten: Map<String, Ingredient>, portionen: BigDecimal): Naehrwerte {
        val n = NutritionCalculator.calculate(rezept, zutaten)
        fun mal(x: Nutrient) = n.perServing(x)?.multiply(portionen)
        val weitere = WEITERE.mapNotNull { x -> mal(x)?.let { x to it } }.toMap()
        val luecken = Nutrient.entries.filter { x -> n.perServing(x) != null && !n.isComplete(x) }.toSet()
        return Naehrwerte(mal(Nutrient.ENERGY_KJ), mal(Nutrient.PROTEIN_G), mal(Nutrient.CARBS_G), mal(Nutrient.FAT_G),
            n.isComplete(Nutrient.ENERGY_KJ), mal(Nutrient.SUGAR_G), n.isComplete(Nutrient.SUGAR_G), weitere, luecken)
    }

    /**
     * Eine Zutat mit Menge als einzeiliges Rezept mit einer Portion – so gelten dieselben Umrechnungen (Dichte,
     * Stückgewicht) wie in Rezepten. `null`, wenn die Menge nicht umrechenbar ist oder Energiewerte fehlen.
     */
    fun naehrwerteZutat(zutat: Ingredient, menge: BigDecimal, einheit: MeasureUnit): Naehrwerte? {
        val rezept = Recipe("", zutat.name, 1, listOf(RecipeIngredient("z", zutat.id, menge, einheit)))
        val w = naehrwerteRezept(rezept, mapOf(zutat.id to zutat), BigDecimal.ONE)
        return w.takeIf { it.energieKj != null }
    }

    /**
     * Ändern eines Eintrags: Die Werte bleiben festgehalten. Ändern sich Portionen (Rezept) bzw. Menge (Zutat), werden
     * sie im Verhältnis [neu] ÷ [alt] skaliert – nie aus dem heutigen Rezept neu berechnet (ADR 0007). Unverändert ohne
     * Änderung, ohne brauchbaren alten Wert (> 0) und bei freien Einträgen.
     */
    fun skaliert(art: TagebuchArt, werte: Naehrwerte, alt: BigDecimal?, neu: BigDecimal?): Naehrwerte {
        if (art == TagebuchArt.FREI || neu == null || alt == null || alt.signum() <= 0 || neu.compareTo(alt) == 0) return werte
        // Wert × neu ÷ alt in einem Schritt, auf 6 Stellen: kein gerundeter Zwischenfaktor, und wiederholtes Ändern
        // bläht die Nachkommastellen nicht auf (der Abgleich erlaubt höchstens 20)
        fun BigDecimal?.mal() = this?.multiply(neu)?.divide(alt, NACHKOMMA, RoundingMode.HALF_UP)?.stripTrailingZeros()
        return werte.copy(
            energieKj = werte.energieKj.mal(), eiweiss = werte.eiweiss.mal(), kohlenhydrate = werte.kohlenhydrate.mal(),
            fett = werte.fett.mal(), zucker = werte.zucker.mal(),
            weitere = werte.weitere.mapValues { (_, v) -> requireNotNull(v.mal()) },
        )
    }

    /**
     * Ändern eines freien Eintrags (Regel 43): Energie, Makros und Zucker kommen aus den Feldern [neu]. Hat niemand
     * Werte getippt ([getippt] false), bleiben die übrigen Werte und Lücken von [alt], bei neuer Menge im Verhältnis
     * [neuMenge] ÷ [altMenge]; auch Energie und Zucker bleiben unvollständig, wenn sie es waren (etwa ein Rezept, das
     * über eine Vorlage frei eingetragen wurde). Getippte Werte gelten allein, die übrigen sind dann unbekannt.
     */
    fun freiGeaendert(alt: Naehrwerte, neu: Naehrwerte, altMenge: BigDecimal?, neuMenge: BigDecimal?, getippt: Boolean): Naehrwerte {
        if (getippt) return neu
        val weitere = skaliert(TagebuchArt.ZUTAT, Naehrwerte(null, null, null, null, false, weitere = alt.weitere), altMenge, neuMenge).weitere
        return neu.copy(
            weitere = weitere, luecken = alt.luecken, vollstaendig = alt.vollstaendig,
            // Kannte der alte Eintrag keinen Zucker, gibt es nichts zu erhalten
            zuckerVollstaendig = if (alt.zucker == null) neu.zuckerVollstaendig else neu.zucker != null && alt.zuckerVollstaendig,
        )
    }

    /**
     * Freier Eintrag: kcal wie eingegeben (als kJ gespeichert). Gilt immer als vollständig, auch wenn Eiweiß,
     * Kohlenhydrate oder Fett fehlen; Zucker nur, wenn angegeben.
     */
    fun freiWerte(kcal: Int, eiweiss: BigDecimal?, kohlenhydrate: BigDecimal?, fett: BigDecimal?, zucker: BigDecimal? = null): Naehrwerte =
        Naehrwerte(BigDecimal(kcal).multiply(NutritionResult.KJ_JE_KCAL), eiweiss, kohlenhydrate, fett, vollstaendig = true, zucker = zucker)

    fun bilanz(eintraege: List<EintragWerte>): TagesBilanz =
        TagesBilanz(summe(eintraege.map { it.werte }), eintraege.groupBy { it.mahlzeit }.mapValues { (_, e) -> summe(e.map { it.werte }) })

    /** Plan-Einträge, die noch nicht als gegessen übernommen wurden, in Eingangsreihenfolge. */
    fun <S> offeneVorschlaege(planEintraege: List<S>, id: (S) -> String, uebernommen: Set<String>): List<S> =
        planEintraege.filter { id(it) !in uebernommen }

    /** Summe von Einträgen eines Tages; auch der Wochenüberblick rechnet seine Tage damit (Regel 55). */
    internal fun summe(werte: List<Naehrwerte>): Summe {
        fun total(f: (Naehrwerte) -> BigDecimal?) = werte.fold(BigDecimal.ZERO) { acc, w -> acc + (f(w) ?: BigDecimal.ZERO) }
        fun BigDecimal.ganz() = setScale(0, RoundingMode.HALF_UP).toInt()
        return Summe(
            // Summe der gerundeten Zeilen: passt zu dem, was je Eintrag angezeigt wird (sonst ±1 durch doppeltes Runden).
            kcal = werte.sumOf { it.kcal ?: 0 },
            eiweiss = total { it.eiweiss }.ganz(),
            kohlenhydrate = total { it.kohlenhydrate }.ganz(),
            fett = total { it.fett }.ganz(),
            vollstaendig = werte.all { it.kennt(Nutrient.ENERGY_KJ) },
            zucker = total { it.zucker }.ganz(),
            zuckerVollstaendig = werte.all { it.kennt(Nutrient.SUGAR_G) },
            eiweissVollstaendig = werte.all { it.kennt(Nutrient.PROTEIN_G) },
            kohlenhydrateVollstaendig = werte.all { it.kennt(Nutrient.CARBS_G) },
            fettVollstaendig = werte.all { it.kennt(Nutrient.FAT_G) },
        )
    }
}
