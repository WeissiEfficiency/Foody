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
         * Herkunft aus dem bisherigen Freitext `nutrientSource`: „BLS 4.0 (MRI): …“ → BLS; „Näherungswert
         * (Startdaten)“ und die übrigen mitgelieferten Quellen der Startdaten („USDA FoodData Central …“, „Schweizer
         * Nährwertdatenbank …“, „berechnet aus BLS 4.0 (MRI): …“) → Startdaten; „Open Food Facts…“, „Packung (Foto)“;
         * sonst eigene Angabe; ohne Text keine. Die Migration 11 → 12 ordnet dieselben Muster in SQL zu (ohne den
         * Schweizer, den es erst seit Startdaten 12 gibt).
         */
        fun ausQuelle(quelle: String?): NaehrwertHerkunft? {
            val q = quelle?.trim().orEmpty()
            return when {
                q.isEmpty() -> null
                q.startsWith(BLS_PRAEFIX) -> BLS
                q == STARTDATEN_TEXT || q.startsWith(USDA_PRAEFIX) || q.startsWith(CH_PRAEFIX) || q.startsWith(BERECHNET_PRAEFIX) -> STARTDATEN
                q.startsWith(OFF_TEXT) -> OPEN_FOOD_FACTS
                q == FOTO_TEXT -> NAEHRWERTTABELLE
                else -> EIGENE_ANGABE
            }
        }

        /**
         * Wurden Werte aus Open Food Facts danach von Hand geändert? Das steht als [VON_HAND] am Ende des Quellentexts,
         * ohne eigene Spalte (Regel 42); die Herkunft bleibt [OPEN_FOOD_FACTS]. Bei jeder anderen Herkunft nie.
         */
        fun vonHandGeaendert(quelle: String?): Boolean = ausQuelle(quelle) == OPEN_FOOD_FACTS && quelle.orEmpty().trim().endsWith(VON_HAND)

        /** Quellentext mit dem Zusatz [VON_HAND], höchstens einmal und nie länger als [QUELLE_MAX]. */
        fun mitVonHand(quelle: String): String = quelle.trim().removeSuffix(VON_HAND).take(QUELLE_MAX - VON_HAND.length) + VON_HAND

        /** Zusatz im Quellentext eines Produkts aus Open Food Facts, dessen Werte von Hand geändert wurden. */
        const val VON_HAND = ", von Hand geändert"

        /** Längster Quellentext, den der Sync annimmt. */
        private const val QUELLE_MAX = 200

        const val BLS_PRAEFIX = "BLS 4.0 (MRI): "
        const val STARTDATEN_TEXT = "Näherungswert (Startdaten)"
        const val USDA_PRAEFIX = "USDA FoodData Central "

        /** Seit Startdaten 12 (Lammkeule); ältere Daten tragen ihn nicht, die Migration 11 → 12 braucht ihn nicht. */
        const val CH_PRAEFIX = "Schweizer Nährwertdatenbank "
        const val BERECHNET_PRAEFIX = "berechnet aus BLS 4.0 (MRI): "
        const val OFF_TEXT = "Open Food Facts"
        const val FOTO_TEXT = "Packung (Foto)"
    }
}
