package de.foody.domain

/** Zutat (Grundlebensmittel) oder Produkt (Packung, Marke) im Katalog (ADR 0026). */
enum class ZutatArt { ZUTAT, PRODUKT }

/**
 * Woher die Nährwerte einer Zutat oder eines Tagebucheintrags stammen (Regel 42, ADR 0026). Die Namen stehen so in
 * Datenbank, Sicherung und Sync – nie umbenennen.
 */
enum class NaehrwertHerkunft {
    EIGENE_ANGABE,
    STARTDATEN,
    BLS,
    OPEN_FOOD_FACTS,

    /** Foto der Nährwerttabelle einer Packung. */
    NAEHRWERTTABELLE,

    /** Teller-Foto, von der KI auf dem Handy geschätzt. */
    KI_SCHAETZUNG,

    /** Aus mehreren Zutaten gerechnet. */
    REZEPT,
    ;

    companion object {
        /**
         * Herkunft aus dem bisherigen Freitext `nutrientSource`: „BLS 4.0 (MRI): …“, „Näherungswert (Startdaten)“,
         * „Open Food Facts“, „Packung (Foto)“, sonst eigene Angabe; ohne Text keine. Die Migration 11 → 12 ordnet
         * dieselben Muster in SQL zu.
         */
        fun ausQuelle(quelle: String?): NaehrwertHerkunft? {
            val q = quelle?.trim().orEmpty()
            return when {
                q.isEmpty() -> null
                q.startsWith(BLS_PRAEFIX) -> BLS
                q == STARTDATEN_TEXT -> STARTDATEN
                q.startsWith(OFF_TEXT) -> OPEN_FOOD_FACTS
                q == FOTO_TEXT -> NAEHRWERTTABELLE
                else -> EIGENE_ANGABE
            }
        }

        const val BLS_PRAEFIX = "BLS 4.0 (MRI): "
        const val STARTDATEN_TEXT = "Näherungswert (Startdaten)"
        const val OFF_TEXT = "Open Food Facts"
        const val FOTO_TEXT = "Packung (Foto)"
    }
}
