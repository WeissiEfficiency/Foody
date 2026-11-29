package de.foody.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Uhrzeit an einem Tagebuch-Eintrag: die Zeit des Eintragens, nur wenn er am selben Tag angelegt wurde. */
class EintragsUhrzeitTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val tag = LocalDate.of(2026, 11, 29)
    private fun um(datum: LocalDate, zeit: String) = LocalDateTime.of(datum, LocalTime.parse(zeit)).atZone(berlin).toInstant().toEpochMilli()

    @Test fun gleicherTag() = assertEquals(LocalTime.of(12, 40), eintragsUhrzeit(tag, um(tag, "12:40:59"), berlin))

    @Test fun nachgetragenAmNaechstenTag() = assertNull(eintragsUhrzeit(tag, um(tag.plusDays(1), "08:15"), berlin))

    @Test fun kurzNachMitternachtFuerGestern() = assertNull(eintragsUhrzeit(tag.minusDays(1), um(tag, "00:10"), berlin))

    @Test fun vorausGeplant() = assertNull(eintragsUhrzeit(tag.plusDays(1), um(tag, "21:00"), berlin))

    /** Zeitzone zählt: 23:30 in Berlin ist in UTC noch derselbe, in Tokio schon der nächste Tag. */
    @Test fun zoneEntscheidet() {
        val ms = um(tag, "23:30")
        assertEquals(LocalTime.of(23, 30), eintragsUhrzeit(tag, ms, berlin))
        assertNull(eintragsUhrzeit(tag, ms, ZoneId.of("Asia/Tokyo")))
    }
}
