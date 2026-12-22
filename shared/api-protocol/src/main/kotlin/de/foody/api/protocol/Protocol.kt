package de.foody.api.protocol

import kotlinx.serialization.json.Json

/** Konstanten und gemeinsame JSON-Konfiguration des API-Protokolls (Server und App). */
object Protocol {
    /**
     * 3: Konto statt Haushalt, ohne Vorrat (ADR 0011).
     * 4: alle Nährwerte, Herkunft, Produkte und `off_produkt` (ADR 0026). Eine App mit Protokoll 3 kennt den neuen
     *    Datensatztyp nicht und muss aktualisiert werden.
     * 5: Mahlzeit-Vorlagen (`mahlzeit_vorlage`, ADR 0027); auch das Minimum, aus demselben Grund wie bei 4.
     * 6: Profil für die Referenzwerte (`profil`, ADR 0029); auch das Minimum, aus demselben Grund wie bei 4.
     */
    const val VERSION = 6
    const val MIN_VERSION = 6

    /** Header, den jede `/api/v3`-Anfrage mit der Protokollversion des Clients trägt. */
    const val HEADER = "X-Foody-Protocol"
    const val MAX_PUSH_RECORDS = 500
    const val MAX_PUSH_BYTES = 5_242_880L
    const val MAX_PULL_LIMIT = 500

    /** Größte erlaubte Fotodatei (Upload und Download). */
    const val MAX_PHOTO_BYTES = 10_485_760L

    /** Unbekannte Felder werden ignoriert (Vorwärtskompatibilität); `null`-Felder entfallen im JSON. */
    val json: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }
}
