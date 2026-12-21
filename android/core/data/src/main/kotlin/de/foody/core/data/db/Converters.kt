package de.foody.core.data.db

import androidx.room.TypeConverter
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Typwandler wie in Schema 9: [BigDecimal] als Text (verlustfrei, `toPlainString`), [LocalDate] als Epoch-Tag.
 * Aufzählungen speichert Room selbst als Namen (Text). Seit Version 13 die Positionen einer Mahlzeit-Vorlage als
 * JSON-Liste ([VorlagePosition]).
 */
class Converters {
    @TypeConverter fun ausBigDecimal(wert: BigDecimal?): String? = wert?.toPlainString()

    @TypeConverter fun zuBigDecimal(wert: String?): BigDecimal? = wert?.let(::BigDecimal)

    @TypeConverter fun ausDatum(wert: LocalDate?): Long? = wert?.toEpochDay()

    @TypeConverter fun zuDatum(wert: Long?): LocalDate? = wert?.let(LocalDate::ofEpochDay)

    @TypeConverter fun ausPositionen(wert: List<VorlagePosition>): String = VorlagePosition.alsJson(wert)

    /**
     * Kaputtes JSON (etwa von Hand oder durch einen Fehler geschrieben) ergibt eine leere Liste statt einer Ausnahme:
     * Room ruft den Wandler auch in den Flows der Vorlagen auf, und eine Ausnahme dort brächte Tagebuch, Erfassen und
     * Einstellungen zum Absturz. Die Vorlage bleibt sichtbar und lässt sich löschen; eintragen lässt sich dann nichts.
     */
    @TypeConverter fun zuPositionen(wert: String): List<VorlagePosition> = try {
        VorlagePosition.ausJson(wert)
    } catch (_: IllegalArgumentException) {
        // SerializationException ist eine IllegalArgumentException
        emptyList()
    }
}
