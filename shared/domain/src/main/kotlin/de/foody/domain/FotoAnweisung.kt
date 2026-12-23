package de.foody.domain

/**
 * Anweisung ans Bild-Sprach-Modell der Fotoerkennung (ADR 0017, Nachtrag 2026-11-08; Regel 29). Englisch, weil das
 * Modell so am verlässlichsten JSON liefert; nur der Gerichtname kommt auf Deutsch.
 */
object FotoAnweisung {
    /**
     * Für Qwen3-VL-4B: Gericht, Zutaten mit Gramm und Nährwerte als JSON. Mit der Zutatenliste schätzt das Modell die
     * kcal deutlich besser als ohne (Messung 2026-11-08: 91 % statt 73 % plausibel); die Summe ihrer Gramm ist die
     * geschätzte Menge ([FotoVorschlag.gramm]).
     */
    const val GERICHT = "Look at this photo of a meal. Identify the dish and estimate what was served. " +
        "Answer with JSON only, no other text, in exactly this form: " +
        "{\"dish_name\": string, \"ingredients\": [{\"name\": string, \"grams\": number}], " +
        "\"calories_kcal\": number, \"protein_g\": number, \"carbs_g\": number, \"fat_g\": number}. " +
        "Write dish_name in German, as the dish is usually called in Germany."

    /** Höchstlänge des Hinweises, den der Nutzer dem Modell mitgibt. */
    const val MAX_HINWEIS = 120

    /** Anweisung fürs Foto; sagt der Nutzer dazu, was drauf ist ([hinweis]), geht das vor. */
    fun fuer(hinweis: String): String {
        val angabe = bereinigt(hinweis)
        if (angabe.isEmpty()) return GERICHT
        return "$GERICHT The user describes the meal in German: \"$angabe\". " +
            "Trust this description for what is on the plate and estimate the amounts from the photo."
    }

    /**
     * Getippter Hinweis, wie er ins Modell geht: eine Zeile, ohne Zeichen, die Anweisung oder Chat-Format aufbrechen, und
     * ohne Emoji (die JNI-Hülle liest Modified UTF-8, dort kämen sie als ungültige Bytes an).
     */
    fun bereinigt(text: String): String =
        String(CharArray(text.length) { i -> if (text[i].isSurrogate()) ' ' else text[i] })
            .replace(STOERENDES, " ").replace(LEERRAUM, " ").trim().take(MAX_HINWEIS).trim()

    private val STOERENDES = Regex("""[<>|"\\{}\p{Cntrl}\p{Cf}\uFE0F]""")
    private val LEERRAUM = Regex("""\s+""")
}
