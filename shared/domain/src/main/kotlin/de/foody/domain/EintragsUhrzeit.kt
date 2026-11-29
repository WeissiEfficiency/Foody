package de.foody.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Uhrzeit, die Heute und das Tagebuch an einem Eintrag für [datum] zeigen: die Zeit des Eintragens ([angelegtUm],
 * Millisekunden) in [zone], auf Minuten. `null`, wenn der Eintrag an einem anderen Tag angelegt wurde – ein
 * nachgetragenes Frühstück von gestern hätte sonst die Uhrzeit des Nachtragens.
 */
fun eintragsUhrzeit(datum: LocalDate, angelegtUm: Long, zone: ZoneId): LocalTime? {
    val angelegt = Instant.ofEpochMilli(angelegtUm).atZone(zone)
    return angelegt.toLocalTime().truncatedTo(ChronoUnit.MINUTES).takeIf { angelegt.toLocalDate() == datum }
}
