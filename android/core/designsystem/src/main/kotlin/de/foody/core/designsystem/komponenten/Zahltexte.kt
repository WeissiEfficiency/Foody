package de.foody.core.designsystem.komponenten

import de.foody.domain.Summe
import java.util.Locale

/** Ganzzahl mit deutschem Tausenderpunkt (1240 → „1.240“). */
fun ganzzahlDeutsch(wert: Int): String = String.format(Locale.GERMAN, "%,d", wert)

/** „1.234 kcal“, unvollständig „≥ 717 kcal“, ohne Werte „– kcal“ – überall gleich geschrieben. */
fun kcalText(kcal: Int?, vollstaendig: Boolean = true): String = when {
    kcal == null -> "– kcal"
    !vollstaendig -> "≥ ${ganzzahlDeutsch(kcal)} kcal"
    else -> "${ganzzahlDeutsch(kcal)} kcal"
}

/** kcal-Zahl ohne Einheit; unvollständig „≥ 860“, denn fehlende Werte machen die Summe nur größer (Regel 24). */
fun kcalZahl(kcal: Int, vollstaendig: Boolean = true): String = (if (vollstaendig) "" else "≥ ") + ganzzahlDeutsch(kcal)

/** Rest bis zum Ziel; bei unvollständiger Summe höchstens so viel („≤ 1.140“). */
fun kcalRest(rest: Int, vollstaendig: Boolean = true): String = (if (vollstaendig) "" else "≤ ") + ganzzahlDeutsch(rest)

/** Tagesstand für TalkBack: „860 von 2.000 kcal“, ohne Ziel „860 kcal“, unvollständig mit „≥“. */
fun kcalStand(kcal: Int, ziel: Int?, vollstaendig: Boolean = true): String =
    if (ziel != null && ziel > 0) "${kcalZahl(kcal, vollstaendig)} von ${ganzzahlDeutsch(ziel)} kcal" else kcalText(kcal, vollstaendig)

/**
 * Welche Makro-Summen nur Untergrenzen sind (Regel 43): Einem Eintrag fehlt der Wert, oder er ist nur für einen Teil
 * bekannt. Angezeigt als „mind.“ wie beim Zucker.
 */
data class MakroUntergrenzen(val eiweiss: Boolean = false, val kohlenhydrate: Boolean = false, val fett: Boolean = false) {
    companion object {
        /** Die Untergrenzen einer Summe aus dem Tagebuch. */
        fun aus(s: Summe) = MakroUntergrenzen(!s.eiweissVollstaendig, !s.kohlenhydrateVollstaendig, !s.fettVollstaendig)
    }
}

/** Gramm, als Untergrenze mit „mind.“ davor („mind. 42 g“). */
fun grammText(gramm: Int, untergrenze: Boolean = false): String = (if (untergrenze) "mind. " else "") + "${ganzzahlDeutsch(gramm)} g"

/**
 * „Eiweiß 42 g, Kohlenhydrate 96 g, Fett 31 g“ – so liest TalkBack die Nährwerte überall; Untergrenzen mit
 * „mindestens“; [trenner] für sichtbaren Text.
 */
fun makroSatz(eiweiss: Int, kohlenhydrate: Int, fett: Int, trenner: String = ", ", untergrenzen: MakroUntergrenzen = MakroUntergrenzen()): String {
    fun mind(u: Boolean) = if (u) "mindestens " else ""
    return "Eiweiß ${mind(untergrenzen.eiweiss)}$eiweiss g${trenner}Kohlenhydrate ${mind(untergrenzen.kohlenhydrate)}$kohlenhydrate g" +
        "${trenner}Fett ${mind(untergrenzen.fett)}$fett g"
}

/** „1 Portion“, „4 Portionen“. */
fun portionenText(n: Int): String = if (n == 1) "1 Portion" else "$n Portionen"

/** Römische Zahl für Schritte und Kapitel (I … XXXIX), ab 40 und unter 1 die arabische. */
fun roemisch(n: Int): String {
    if (n !in 1..39) return n.toString()
    return "X".repeat(n / 10) + listOf("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX")[n % 10]
}

private val ROEMISCHE_STUFEN = listOf(
    1000 to "M", 900 to "CM", 500 to "D", 400 to "CD", 100 to "C", 90 to "XC",
    50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I",
)

/** Römische Zahl ohne Grenze für Seitenzahlen (I … MMMCMXCIX, etwa „CCCXXIX“ für den 329. Tag); außerhalb arabisch. */
fun roemischVoll(n: Int): String {
    if (n !in 1..3999) return n.toString()
    var rest = n
    return buildString {
        ROEMISCHE_STUFEN.forEach { (wert, zeichen) ->
            while (rest >= wert) {
                append(zeichen)
                rest -= wert
            }
        }
    }
}
