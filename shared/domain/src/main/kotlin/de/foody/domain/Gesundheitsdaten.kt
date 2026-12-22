package de.foody.domain

import java.math.BigDecimal
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Ein Tagebucheintrag, wie Regel 53 ihn liest: [mahlzeit] als gespeicherter Text, [angelegtUm] in Millisekunden. */
data class GesundheitsEintrag(val id: String, val mahlzeit: String, val angelegtUm: Long, val werte: Naehrwerte)

/**
 * Was Foody für einen Eintrag nach Health Connect schreibt: [beginn] und [ende] als Ortszeit des Tages, [werte] nur die
 * bekannten der [Gesundheitsdaten.GESCHRIEBEN], nie leer.
 */
data class GesundheitsDatensatz(
    val id: String,
    val mahlzeit: Mahlzeit,
    val beginn: LocalTime,
    val ende: LocalTime,
    val werte: Map<Nutrient, BigDecimal>,
)

/**
 * Ernährung nach Health Connect (Regel 53, ADR 0028): Werte, feste Uhrzeiten je Mahlzeit und wie weit Foody beim
 * Einschalten zurückschreibt.
 */
object Gesundheitsdaten {
    /** Die 26 Nährstoffe, die Health Connect kennt: alle außer Salz und Alkohol. */
    val GESCHRIEBEN: List<Nutrient> = Nutrient.entries.filter { it != Nutrient.SALT_G && it != Nutrient.ALCOHOL_G }

    /** So viele Tage vor heute schreibt Foody beim Einschalten nach. */
    const val RUECKWIRKEND_TAGE = 30L

    /** Jeder Eintrag dauert eine Minute. */
    private const val DAUER_MINUTEN = 1L

    /** Spätester Beginn: Auch der letzte Eintrag endet noch am selben Tag. */
    private val SPAETESTENS = LocalTime.of(23, 58)

    /** Größte Energie, die Health Connect annimmt: 100.000 kcal. */
    private val MAX_KJ = BigDecimal("418400")

    /** Größte Masse für Eiweiß, Kohlenhydrate, Zucker, Ballaststoffe und Fette: 100 kg. */
    private val MAX_GRAMM = BigDecimal("100000")

    /** Größte Masse für Mineralstoffe und Vitamine: 100 g, in mg bzw. µg. */
    private val MAX_MG = BigDecimal("100000")
    private val MAX_UG = BigDecimal("100000000")

    /** Feste Uhrzeit der Mahlzeit: Frühstück 8:00, Mittagessen 12:30, Snack 15:30, Abendessen 19:00. */
    fun uhrzeit(m: Mahlzeit): LocalTime = when (m) {
        Mahlzeit.FRUEHSTUECK -> LocalTime.of(8, 0)
        Mahlzeit.MITTAGESSEN -> LocalTime.of(12, 30)
        Mahlzeit.SNACK -> LocalTime.of(15, 30)
        Mahlzeit.ABENDESSEN -> LocalTime.of(19, 0)
    }

    /** Mahlzeit wie in der Tagesanzeige: ein unbekannter Text gilt als Snack. */
    fun mahlzeit(text: String): Mahlzeit = Mahlzeit.ausText(text) ?: Mahlzeit.SNACK

    /**
     * Die Werte eines Eintrags für Health Connect: nur bekannte, nie 0 statt unbekannt; Lücken („mind.“) schreiben ihren
     * bekannten Wert. Natrium kommt aus dem Natrium-Wert, fehlt er, aus dem Salz ([Plausibilitaet.natriumAusSalz]).
     * Werte unter 0 oder über den Grenzen von Health Connect fallen weg, damit ein falsch getippter Wert nicht den ganzen
     * Tag scheitern lässt. Leer, wenn nichts bekannt ist.
     */
    fun werte(w: Naehrwerte): Map<Nutrient, BigDecimal> {
        val alle = buildMap {
            w.energieKj?.let { put(Nutrient.ENERGY_KJ, it) }
            w.eiweiss?.let { put(Nutrient.PROTEIN_G, it) }
            w.kohlenhydrate?.let { put(Nutrient.CARBS_G, it) }
            w.fett?.let { put(Nutrient.FAT_G, it) }
            w.zucker?.let { put(Nutrient.SUGAR_G, it) }
            putAll(w.weitere)
            if (Nutrient.SODIUM_MG !in w.weitere) w.weitere[Nutrient.SALT_G]?.let { put(Nutrient.SODIUM_MG, Plausibilitaet.natriumAusSalz(it)) }
        }
        return GESCHRIEBEN.mapNotNull { n -> alle[n]?.takeIf { it.signum() >= 0 && it <= obergrenze(n) }?.let { n to it } }.toMap()
    }

    private fun obergrenze(n: Nutrient): BigDecimal = when (n.einheit) {
        NaehrstoffEinheit.KJ -> MAX_KJ
        NaehrstoffEinheit.G -> MAX_GRAMM
        NaehrstoffEinheit.MG -> MAX_MG
        NaehrstoffEinheit.UG -> MAX_UG
    }

    /**
     * Die Datensätze eines Tages in der Reihenfolge der Tagesanzeige (angelegt, bei Gleichstand die ID). Einträge ohne
     * bekannte Werte fallen weg und belegen keine Minute; die übrigen einer Mahlzeit beginnen zu deren fester Uhrzeit,
     * Minute für Minute, höchstens bis 23:58.
     */
    fun tag(eintraege: List<GesundheitsEintrag>): List<GesundheitsDatensatz> {
        val belegt = mutableMapOf<Mahlzeit, Long>()
        return eintraege.sortedWith(compareBy<GesundheitsEintrag> { it.angelegtUm }.thenBy { it.id }).mapNotNull { e ->
            val werte = werte(e.werte).takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val m = mahlzeit(e.mahlzeit)
            val schritt = belegt.getOrDefault(m, 0L).also { belegt[m] = it + 1 }
            val beginn = spaetestens(uhrzeit(m), schritt)
            GesundheitsDatensatz(e.id, m, beginn, beginn.plusMinutes(DAUER_MINUTEN), werte)
        }
    }

    /** [start] plus [minuten], aber nicht über [SPAETESTENS] und nicht über Mitternacht hinaus. */
    private fun spaetestens(start: LocalTime, minuten: Long): LocalTime {
        val rest = Duration.between(start, SPAETESTENS).toMinutes()
        return start.plusMinutes(minOf(minuten, rest))
    }

    /**
     * Wann [d] am Tag [datum] zu Ende ist. Erst dann lässt er sich schreiben: Health Connect lehnt Zeiten in der Zukunft
     * ab, und wer das Abendessen um 18 Uhr einträgt, liegt vor dessen fester Uhrzeit.
     */
    fun schreibbarAb(datum: LocalDate, d: GesundheitsDatensatz, zone: ZoneId): Instant = ZonedDateTime.of(datum, d.ende, zone).toInstant()

    /** Erster Tag, den Foody beim Einschalten nachschreibt: 30 Tage vor [heute]. */
    fun rueckwirkendAb(heute: LocalDate): LocalDate = heute.minusDays(RUECKWIRKEND_TAGE)
}
