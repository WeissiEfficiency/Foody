package de.foody.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Montag der Woche, in der [datum] liegt. */
fun montagVon(datum: LocalDate): LocalDate = datum.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

/** Ein Tagebuch-Eintrag mit seinem Tag, so viel der Wochenüberblick (Regel 55) von ihm braucht. */
data class EintragAmTag(val datum: LocalDate, val werte: Naehrwerte)

/** Was der Wochenüberblick über einen Tag sagen kann; ohne Einträge steht nie „0 kcal“ (Regel 55). */
enum class TagArt { EINTRAEGE, KEINE_EINTRAEGE, KUENFTIG }

/** Ein Tag der Woche; [summe] nur mit Einträgen. [energieBekannt]: mindestens ein Eintrag kennt seine Energie. */
data class UeberblickTag(val datum: LocalDate, val art: TagArt, val summe: Summe? = null, val energieBekannt: Boolean = false) {
    /** kcal des Tages; `null` ohne Einträge und wenn keiner seine Energie kennt. */
    val kcal: Int? get() = summe?.kcal?.takeIf { energieBekannt }
}

/** Was sich über den Tagesdurchschnitt eines Nährstoffs sagen lässt (Regel 55). */
enum class WertStand {
    /** Kein Eintrag kennt den Wert, auch nicht teilweise. */
    UNBEKANNT,

    /** Nur die Menge: ohne vollständiges Profil, oder der Nährstoff hat keinen Referenzwert. */
    NUR_MENGE,

    /** Für weniger als die Hälfte der kcal bekannt: kein Prozentvergleich. */
    ZU_WENIG_DATEN,

    /** Verglichen mit einem Wert, den die Zufuhr erreichen soll. */
    VERGLEICH,

    /** Höchstwert (Salz) nicht überschritten, und alle Einträge kennen den Wert. */
    IM_RAHMEN,

    /** Höchstwert nach dem, was bekannt ist, nicht überschritten; mit den Lücken kann er es sein. */
    HOECHSTWERT_OFFEN,

    /** Höchstwert überschritten; das steht auch mit Lücken fest, denn sie machen die Menge nur größer. */
    UEBER_HOECHSTWERT,
}

/** Wie viel der Einträge einen Nährstoff kennt (Regel 55); die Zahl dazu steht in [WochenWert.abdeckung]. */
enum class AbdeckungArt {
    /** Jeder Eintrag kennt den Wert ganz. */
    GANZ,

    /** Ein Teil der Einträge kennt ihn ganz: [WochenWert.abdeckung] Prozent der kcal; 0 nur, wenn diese keine kcal haben. */
    ANTEIL,

    /** Wie [ANTEIL], der Anteil liegt über 0, aber unter 1 %. */
    UNTER_EINEM_PROZENT,

    /** Kein Eintrag kennt ihn ganz, mindestens einer teilweise. */
    NUR_TEILWEISE,

    /** Manche kennen ihn ganz, aber kein Eintrag hat bekannte Energie, an der sich ein Anteil messen ließe. */
    OFFEN,

    /** Kein Eintrag kennt ihn, auch nicht teilweise. */
    KEINE,
}

/**
 * Durchschnitt eines Nährstoffs je Tag mit Einträgen (Regel 55). [proTag] in der Einheit des Nährstoffs, `null` =
 * unbekannt; bei [WertStand.UEBER_HOECHSTWERT] immer größer als der Höchstwert. [untergrenze]: „mind.“, auch für
 * [prozent]. [abdeckung]: für wie viel Prozent der kcal der Wert ganz bekannt ist, abgerundet und mit Lücken höchstens
 * 99; `null`, wenn es sich nicht bestimmen lässt; [abdeckungArt] sagt, was die Zahl bedeutet. [energieVollstaendig]:
 * Jeder Eintrag kennt seine Energie ganz; sonst bezieht sich [abdeckung] nur auf die bekannten kcal. [prozent] des
 * Referenzwerts, abgerundet (100 heißt also: erreicht); `null` ohne Vergleich.
 */
data class WochenWert(
    val naehrstoff: Nutrient,
    val proTag: BigDecimal?,
    val untergrenze: Boolean,
    val abdeckung: Int?,
    val abdeckungArt: AbdeckungArt,
    val energieVollstaendig: Boolean,
    val stand: WertStand,
    val referenz: Referenzwert? = null,
    val prozent: Int? = null,
)

/**
 * Wochenüberblick (Regel 55): sieben [tage] ab [montag] und der Durchschnitt je Nährstoff über die Tage mit Einträgen
 * ([tageMitEintraegen]). Verglichen wird nur die eingetragene Zufuhr mit den Referenzwerten; das ist keine Diagnose.
 */
data class Wochenueberblick(
    val montag: LocalDate,
    val tage: List<UeberblickTag>,
    /**
     * Ø kcal aus den Tagessummen in [tage], damit beides zusammenpasst; abgerundet, wenn Energie fehlt („mind.“).
     * `null`, wenn kein Eintrag seine Energie kennt.
     */
    val kcalProTag: Int?,
    /** Durchschnitt je Nährstoff ([NAEHRSTOFFE]); leer ohne Einträge. */
    val werte: Map<Nutrient, WochenWert>,
    /** Mit Referenzwerten verglichen (vollständiges Profil). */
    val verglichen: Boolean,
) {
    val tageMitEintraegen: Int get() = tage.count { it.art == TagArt.EINTRAEGE }

    /**
     * Die Vitamine und Mineralstoffe: Vergleichbare mit dem niedrigsten Anteil zuerst, dann „zu wenig Daten“, dann
     * „unbekannt“. Ohne Profil in der festen Reihenfolge von [MIKRONAEHRSTOFFE].
     */
    val mikronaehrstoffe: List<WochenWert>
        get() {
            val alle = MIKRONAEHRSTOFFE.mapNotNull { werte[it] }
            if (!verglichen) return alle
            return alle.sortedWith(compareBy<WochenWert> { rang(it.stand) }.thenBy { if (it.stand == WertStand.VERGLEICH) anteil(it) else BigDecimal.ZERO })
        }

    companion object {
        /** Die 18 Vitamine und Mineralstoffe mit Referenzwert, in der Reihenfolge der Tabelle (Regel 54). */
        val MIKRONAEHRSTOFFE: List<Nutrient> = Referenzwerte.NAEHRSTOFFE.filter { it != Nutrient.FIBER_G && it != Nutrient.SALT_G }

        /** Alle Nährstoffe des Überblicks. */
        val NAEHRSTOFFE: List<Nutrient> = listOf(
            Nutrient.ENERGY_KJ, Nutrient.PROTEIN_G, Nutrient.CARBS_G, Nutrient.FAT_G, Nutrient.SUGAR_G, Nutrient.FIBER_G,
            Nutrient.SALT_G, Nutrient.SATURATED_FAT_G,
        ) + MIKRONAEHRSTOFFE

        private val HUNDERT = BigDecimal(100)

        /** Höchste Abdeckung in Prozent, solange ein Eintrag eine Lücke hat. */
        private const val MIT_LUECKEN = 99

        /**
         * Rechnet die Woche ab [montag]. Es zählen nur [eintraege] der Woche bis einschließlich [heute]; der
         * Durchschnitt teilt durch die Tage mit Einträgen. Ohne vollständiges [profil] gibt es keinen Vergleich.
         */
        fun berechnen(eintraege: List<EintragAmTag>, montag: LocalDate, heute: LocalDate, profil: Profil): Wochenueberblick {
            require(montag.dayOfWeek == DayOfWeek.MONDAY) { "kein Montag: $montag" }
            val jeTag = eintraege.groupBy({ it.datum }, { it.werte })
            val tage = (0L..6L).map { montag.plusDays(it) }.map { d ->
                val werte = jeTag[d].orEmpty()
                when {
                    d > heute -> UeberblickTag(d, TagArt.KUENFTIG)
                    werte.isEmpty() -> UeberblickTag(d, TagArt.KEINE_EINTRAEGE)
                    else -> UeberblickTag(d, TagArt.EINTRAEGE, Tagebuch.summe(werte), werte.any { it.energieKj != null })
                }
            }
            val gezaehlt = tage.filter { it.art == TagArt.EINTRAEGE }
            val werte = gezaehlt.flatMap { jeTag.getValue(it.datum) }
            val referenzen = Referenzwerte.fuer(profil)
            // „mind.“ darf nicht mehr sagen, als bekannt ist
            val rundung = if (werte.all { it.kennt(Nutrient.ENERGY_KJ) }) RoundingMode.HALF_UP else RoundingMode.DOWN
            return Wochenueberblick(
                montag = montag,
                tage = tage,
                kcalProTag = if (gezaehlt.none { it.energieBekannt }) {
                    null
                } else {
                    BigDecimal(gezaehlt.sumOf { it.kcal ?: 0 }).divide(BigDecimal(gezaehlt.size), 0, rundung).toInt()
                },
                werte = if (gezaehlt.isEmpty()) emptyMap() else NAEHRSTOFFE.associateWith { wert(it, werte, gezaehlt.size, referenzen?.get(it)) },
                verglichen = referenzen != null,
            )
        }

        private fun wert(n: Nutrient, werte: List<Naehrwerte>, tage: Int, referenz: Referenzwert?): WochenWert {
            val untergrenze = werte.any { !it.kennt(n) }
            val abdeckung = abdeckung(n, werte)
            val energieVollstaendig = werte.all { it.kennt(Nutrient.ENERGY_KJ) }
            fun ergebnis(proTag: BigDecimal?, stand: WertStand, prozent: Int? = null) =
                WochenWert(n, proTag, untergrenze, abdeckung.prozent, abdeckung.art, energieVollstaendig, stand, referenz, prozent)
            val bekannt = werte.mapNotNull { it.wert(n) }
            if (bekannt.isEmpty()) return ergebnis(null, WertStand.UNBEKANNT)
            val summe = bekannt.fold(BigDecimal.ZERO, BigDecimal::add)
            fun proTag(rundung: RoundingMode) = summe.divide(BigDecimal(tage), MATH_SCALE, rundung)
            if (referenz == null) return ergebnis(proTag(RoundingMode.HALF_UP), WertStand.NUR_MENGE)
            // Mit der ungeteilten Summe verglichen, damit kein gerundeter Durchschnitt über die Grenze entscheidet
            val soll = referenz.menge.multiply(BigDecimal(tage))
            val stand = when {
                referenz.art.hoechstens && summe > soll -> WertStand.UEBER_HOECHSTWERT
                !abdeckung.reicht -> WertStand.ZU_WENIG_DATEN
                !referenz.art.hoechstens -> WertStand.VERGLEICH
                untergrenze -> WertStand.HOECHSTWERT_OFFEN
                else -> WertStand.IM_RAHMEN
            }
            val prozent = if (abdeckung.reicht) summe.multiply(HUNDERT).divide(soll, 0, RoundingMode.DOWN).toInt() else null
            // Über dem Höchstwert aufgerundet, damit die Menge auch in der letzten Stelle noch darüber liegt
            return ergebnis(proTag(if (stand == WertStand.UEBER_HOECHSTWERT) RoundingMode.UP else RoundingMode.HALF_UP), stand, prozent)
        }

        /** [reicht]: mindestens 50 %, am ungerundeten Wert gemessen. */
        private class Abdeckung(val art: AbdeckungArt, val prozent: Int?, val reicht: Boolean)

        /**
         * kcal der Einträge, die [n] ganz kennen, geteilt durch die kcal aller Einträge mit Energie; eine nur teilweise
         * bekannte Energie zählt mit dem, was von ihr bekannt ist. Haben alle zusammen keine Energie (nur Wasser, nur
         * Unbekanntes), gibt es kein Gewicht: Kennen alle Einträge den Wert, ist er trotzdem ganz bekannt (100 %), sonst
         * bleibt die Abdeckung offen und gilt als zu wenig, statt eine Zahl zu erfinden.
         */
        private fun abdeckung(n: Nutrient, werte: List<Naehrwerte>): Abdeckung {
            fun kj(w: List<Naehrwerte>) = w.fold(BigDecimal.ZERO) { acc, x -> acc + (x.energieKj ?: BigDecimal.ZERO) }
            val ganz = werte.filter { it.kennt(n) }
            val luecken = ganz.size < werte.size
            val alle = kj(werte)
            val bekannt = kj(ganz)
            fun art(prozent: Int?) = when {
                !luecken -> AbdeckungArt.GANZ
                werte.all { it.wert(n) == null } -> AbdeckungArt.KEINE
                ganz.isEmpty() -> AbdeckungArt.NUR_TEILWEISE
                prozent == null -> AbdeckungArt.OFFEN
                prozent == 0 && bekannt.signum() > 0 -> AbdeckungArt.UNTER_EINEM_PROZENT
                else -> AbdeckungArt.ANTEIL
            }
            if (alle.signum() <= 0) return if (luecken) Abdeckung(art(null), null, false) else Abdeckung(art(100), 100, true)
            // Abgerundet: 49,9 % steht als 49 % da, passend zur Grenze, und aus Lücken wird nie 100 %
            val prozent = bekannt.multiply(HUNDERT).divide(alle, 0, RoundingMode.DOWN).toInt()
            return Abdeckung(art(prozent), if (luecken) minOf(prozent, MIT_LUECKEN) else prozent, bekannt + bekannt >= alle)
        }

        private fun rang(s: WertStand): Int = when (s) {
            WertStand.UNBEKANNT -> 2
            WertStand.ZU_WENIG_DATEN -> 1
            else -> 0
        }

        /** Ungerundeter Anteil am Referenzwert, nur zum Sortieren. */
        private fun anteil(w: WochenWert): BigDecimal =
            requireNotNull(w.proTag).divide(requireNotNull(w.referenz).menge, MATH_SCALE, RoundingMode.HALF_UP)
    }
}
