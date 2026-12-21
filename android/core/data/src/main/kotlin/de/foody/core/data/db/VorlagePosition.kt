package de.foody.core.data.db

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Eine Position einer Mahlzeit-Vorlage (Spalte `positionen` in `mahlzeit_vorlage`, seit Version 13, ADR 0027).
 *
 * Liegt in `:core:data`, nicht in `:domain`: Sie ist die Speicherform der JSON-Spalte (Zahlen als Text wie
 * `toPlainString`, Aufzählungen als Namen, damit ein unbekannter Wert einer neueren App das Lesen nicht scheitern lässt)
 * und braucht kotlinx.serialization, das `:domain` als reines Kotlin nicht kennt. Gerechnet wird mit ihr nichts; das
 * Eintragen nutzt die Rechenlogik aus `:domain` (`Tagebuch`).
 *
 * - [art]: Name von `TagebuchArt` (`ZUTAT`, `REZEPT`, `FREI`).
 * - Zutat: [zutatId], [menge] und [einheit] (Name von `MeasureUnit`); Rezept: [rezeptId] und [portionen]. Ihre Werte
 *   rechnet das Eintragen aus dem heutigen Katalog (ADR 0007).
 * - Frei: ohne Katalogbezug, deshalb mit eigenen [werte] (Schlüssel `Nutrient.schluessel`, auch Energie und Makros,
 *   wie `TagebuchPayload.naehrwerte`), ihrer [herkunft] (Name von `NaehrwertHerkunft`) mit [herkunftCode],
 *   [geschaetzt], den [luecken] (Schlüssel kommagetrennt wie `unvollstaendig` im Eintrag) und ob Energie
 *   ([vollstaendig]) und Zucker ([zuckerVollstaendig]) für alles bekannt sind; Menge und Einheit wie im Eintrag. So
 *   gleicht ein Eintrag aus der Vorlage dem Eintrag, aus dem sie entstand.
 */
@Serializable
data class VorlagePosition(
    val art: String,
    val name: String,
    val zutatId: String? = null,
    val rezeptId: String? = null,
    val menge: String? = null,
    val einheit: String? = null,
    val portionen: String? = null,
    val werte: Map<String, String>? = null,
    val herkunft: String? = null,
    val herkunftCode: String? = null,
    val geschaetzt: Boolean = false,
    val luecken: String? = null,
    val vollstaendig: Boolean = true,
    val zuckerVollstaendig: Boolean = false,
) {
    companion object {
        /**
         * Unbekannte Felder (von einer neueren App) werden beim Lesen ignoriert, nicht erhalten: Schreibt diese App die
         * Vorlage neu (etwa beim Umbenennen), fehlen sie danach. `null`-Felder und Standardwerte entfallen.
         */
        private val json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }
        private val liste = ListSerializer(serializer())

        /** Positionen als JSON-Liste für die Spalte. */
        fun alsJson(positionen: List<VorlagePosition>): String = json.encodeToString(liste, positionen)

        /** Umkehrung von [alsJson]; wirft bei kaputtem JSON (abgefangen in [Converters.zuPositionen]). */
        fun ausJson(text: String): List<VorlagePosition> = json.decodeFromString(liste, text)
    }
}
