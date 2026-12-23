package de.foody.domain

import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Ein Tagebucheintrag als Zeile der Tabelle (Regel 59): [mahlzeit], [einheit] und [herkunft] schon als Wort, [menge]
 * bei Rezepten in Portionen. `null` = unbekannt.
 */
data class CsvEintrag(
    val datum: LocalDate,
    val mahlzeit: String,
    val name: String,
    val menge: BigDecimal?,
    val einheit: String?,
    val werte: Naehrwerte,
    val herkunft: String?,
    val geschaetzt: Boolean,
)

/**
 * Das Tagebuch als CSV-Tabelle für ein deutsches Excel (Regel 59): UTF-8 mit [BOM] (sonst liest Excel Umlaute falsch),
 * Semikolon als Trennzeichen, Dezimalkomma ohne Tausenderpunkt, Datum als 23.12.2026.
 */
object TagebuchCsv {
    private const val BOM = "\uFEFF"
    private const val ZEILENENDE = "\r\n"
    private val DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    /** Womit Excel, LibreOffice und Google Tabellen eine Formel beginnen, auch in voller Breite. */
    private const val FORMELZEICHEN = """=+\-@＝＋－＠"""

    /**
     * Formelzeichen am Anfang oder nach einem Trennzeichen im Text: Ein Excel mit Komma als Trennzeichen teilt den Text
     * dort und läse den Rest als eigene Zelle; Leer- und Anführungszeichen dazwischen ändern daran nichts.
     */
    private val FORMEL = Regex("""((?:^|[,;])[\s"]*)([$FORMELZEICHEN])""")

    /**
     * Kopfzeile und eine Zeile je Eintrag. [spalte] ist die Überschrift eines Nährstoffs („Eiweiß (g)“). Fehlende Werte
     * bleiben leer, nie 0; was nur für einen Teil des Eintrags bekannt ist (Regel 43), nennt die Spalte „Nur teilweise bekannt“.
     */
    fun text(eintraege: List<CsvEintrag>, spalte: (Nutrient) -> String): String = buildString {
        append(BOM)
        zeile(
            listOf("Datum", "Mahlzeit", "Name", "Menge", "Einheit", "Energie (kcal)") + Nutrient.entries.map(spalte) +
                listOf("Nur teilweise bekannt", "Herkunft", "Geschätzt"),
        )
        for (e in eintraege) {
            val teilweise = Nutrient.entries.filter { e.werte.wert(it) != null && !e.werte.kennt(it) }
            zeile(
                listOf(DATUM.format(e.datum), e.mahlzeit, e.name, zahl(e.menge), e.einheit.orEmpty(), e.werte.kcal?.toString().orEmpty()) +
                    Nutrient.entries.map { zahl(e.werte.wert(it)) } +
                    listOf(teilweise.joinToString(", ", transform = spalte), e.herkunft.orEmpty(), if (e.geschaetzt) "ja" else "nein"),
            )
        }
    }

    private fun StringBuilder.zeile(felder: List<String>) {
        felder.joinTo(this, ";", transform = ::feld)
        append(ZEILENENDE)
    }

    /** Der gespeicherte Wert ungerundet, mit Dezimalkomma; `null` bleibt leer. */
    private fun zahl(wert: BigDecimal?): String = wert?.stripTrailingZeros()?.toPlainString()?.replace('.', ',').orEmpty()

    /**
     * Text als Feld: Steuerzeichen werden zu Leerzeichen, unsichtbare Formatzeichen fallen weg, und vor einem Zeichen, mit
     * dem eine Formel beginnen könnte, steht ein Apostroph. Namen kommen auch aus Open Food Facts und Rezeptdateien, sie
     * dürfen in Excel nichts ausführen (docs/security.md).
     */
    internal fun feld(text: String): String {
        val lesbar = text.filter { it.category != CharCategory.FORMAT }.map { if (it.isISOControl()) ' ' else it }.joinToString("").trim()
        val sicher = FORMEL.replace(lesbar) { "${it.groupValues[1]}'${it.groupValues[2]}" }
        return if (sicher.any { it == ';' || it == '"' }) "\"${sicher.replace("\"", "\"\"")}\"" else sicher
    }
}
