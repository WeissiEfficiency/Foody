package de.foody.domain

import java.time.LocalDate
import java.time.format.DateTimeParseException

/** Ein Tagesziel aus Sanitas: [kcal] je Tag, gültig ab [ab] bis zum nächsten (Regel 61). */
data class Wochenziel(val ab: LocalDate, val kcal: Int)

/** Das Ziel über mehrere Tage: an jedem Tag dasselbe ([einheitlich]) oder [kcal] im Durchschnitt. */
data class ZielSchnitt(val kcal: Int, val einheitlich: Boolean)

/**
 * Welches Tagesziel an welchem Tag gilt (Regel 61, ADR 0032): das jüngste aus [sanitas] (aufsteigend nach
 * [Wochenziel.ab]), das an dem Tag schon galt; davor und ohne Ziele aus Sanitas das [eigenes] (`null` = keins).
 */
data class Tagesziele(val eigenes: Int?, val sanitas: List<Wochenziel> = emptyList()) {
    /** Das Ziel aus Sanitas für [tag]; `null`, wenn für ihn das eigene gilt. */
    fun ausSanitas(tag: LocalDate): Int? = sanitas.lastOrNull { it.ab <= tag }?.kcal

    /** Das Ziel in kcal für [tag]; `null` = keins. */
    fun am(tag: LocalDate): Int? = ausSanitas(tag) ?: eigenes

    /** Das Ziel über [tage], im Durchschnitt kaufmännisch gerundet; `null` ohne Tage oder wenn einem das Ziel fehlt. */
    fun ueber(tage: List<LocalDate>): ZielSchnitt? {
        val ziele = tage.map { am(it) ?: return null }
        if (ziele.isEmpty()) return null
        val summe = ziele.sumOf { it.toLong() }
        return ZielSchnitt(((summe * 2 + ziele.size) / (ziele.size * 2L)).toInt(), einheitlich = ziele.distinct().size == 1)
    }

    companion object {
        /** So viele Zeilen liest Foody höchstens, das sind rund 19 Jahre. */
        const val MAX_ZEILEN = 1_000

        private val DATUM = Regex("""\d{4}-\d{2}-\d{2}""")

        /**
         * Eine fremde Zeile als Ziel: [ab] genau als `yyyy-MM-dd` und ein echter Kalendertag, [kcal] innerhalb von
         * [erlaubt]. Sonst `null`: Die Zeile wird verworfen, die übrigen gelten.
         */
        fun zeile(ab: String?, kcal: Long?, erlaubt: IntRange): Wochenziel? {
            if (ab == null || kcal == null || !DATUM.matches(ab)) return null
            if (kcal < erlaubt.first || kcal > erlaubt.last) return null
            return try {
                Wochenziel(LocalDate.parse(ab), kcal.toInt())
            } catch (_: DateTimeParseException) {
                null
            }
        }

        /** Aufsteigend nach Datum und je Datum ein Ziel; stehen zwei da, gilt das spätere in [ziele]. */
        fun geordnet(ziele: List<Wochenziel>): List<Wochenziel> = ziele.associateBy { it.ab }.values.sortedBy { it.ab }
    }
}
