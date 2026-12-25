package de.foody.core.data

/**
 * Namen der SharedPreferences, ihrer Schlüssel und des Fotoordners. Die Werte stammen aus der v1 und dürfen sich nie
 * ändern: Nach dem Update auf die V3 (gleiche App-ID) liest die App dieselben Einträge weiter.
 */
object Einstellungsschluessel {
    /** Name der SharedPreferences-Datei. */
    const val PREFS = "foody"

    /** Version der zuletzt eingespielten Startdaten (Int). */
    const val SEED_VERSION = "seedVersion"

    /** Tagesziel in kcal. */
    const val TAGESZIEL = "dailyKcalGoal"

    /** Ob das Tagesziel aus Sanitas kommt (ADR 0032); fehlt = aus. */
    const val TAGESZIEL_AUS_SANITAS = "tageszielAusSanitas"

    /** Die zuletzt aus Sanitas gelesenen Ziele (`2026-12-21=2100,2026-12-28=2200`). */
    const val SANITAS_ZIELE = "sanitasZiele"

    /** Hell/Dunkel/System. */
    const val DARSTELLUNG = "themeMode"

    /** Gewählte Farbwelt als Name (z. B. `MANGO`); neu in der V3, fehlt = Standard des Designsystems. */
    const val FARBWELT = "farbwelt"

    /** Gewählter Stil als Name (z. B. `SAGE`); fehlt = Milchglas. */
    const val STIL = "stil"

    /** Variante des Stils (`IMMERSIV`, `RUHIG`); fehlt = Immersiv. */
    const val STIL_VARIANTE = "stilVariante"

    /** Akzentfarbe des Stils als Name (z. B. `GOLD`); fehlt oder passt nicht zum Stil = dessen erster Akzent. */
    const val STIL_AKZENT = "stilAkzent"

    /** Ob im Stil Edo beim Blättern eine Shamisen zupft; fehlt = aus. */
    const val EDO_SHAMISEN = "edoShamisen"

    /** Geplante Mahlzeiten mit „Nein“ auf „Gegessen?“ (String-Set `Datum|Plan-ID`); neu in der V3. */
    const val NICHT_GEGESSEN = "nichtGegessen"

    /** Ob beim Scannen online nach Produkten gesucht werden darf. */
    const val ONLINE_SUCHE = "onlineProduktsuche"

    /**
     * BLS-Zutaten ohne Dichte, die das Nachtragen schon geprüft hat (String-Set `Stand:ID@updatedAt`): Festes bekommt
     * nie eine Dichte, und der Auszug soll nicht bei jedem Start gelesen werden.
     */
    const val BLS_DICHTE_GEPRUEFT = "blsDichteGeprueft"

    /** Ob [de.foody.core.data.tagebuch.ZuckerNachtragen] auf diesem Gerät schon gelaufen ist (läuft nur einmal). */
    const val ZUCKER_NACHGETRAGEN = "zuckerNachgetragen"

    /**
     * Ob [de.foody.core.data.tagebuch.NaehrwerteNachtragen] seit Startdaten 12 auf diesem Gerät gelaufen ist (läuft nur
     * einmal). Löst den früheren Merker `naehrwerteNachgetragen` ab, damit Mikros der Startdaten nachkommen.
     */
    const val MIKROS_NACHGETRAGEN = "mikrosNachgetragen"

    /** Ob die vorhandenen Rezeptfotos bereits verkleinert wurden. */
    const val FOTOS_VERKLEINERT = "fotosVerkleinert"

    /** Ordner der Rezeptfotos im App-Speicher. */
    const val FOTO_ORDNER = "recipe_images"
}
