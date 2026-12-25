package de.foody.domain

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Regel 53: was Foody für einen Tagebucheintrag nach Health Connect schreibt, und um welche Uhrzeit. */
class GesundheitsdatenTest {
    private fun bd(s: String) = BigDecimal(s)

    private fun werte(
        energieKj: String? = "836.8",
        eiweiss: String? = null,
        weitere: Map<Nutrient, BigDecimal> = emptyMap(),
        luecken: Set<Nutrient> = emptySet(),
    ) = Naehrwerte(energieKj?.let(::bd), eiweiss?.let(::bd), null, null, vollstaendig = true, weitere = weitere, luecken = luecken)

    private fun eintrag(id: String, mahlzeit: String, angelegt: Long, w: Naehrwerte = werte()) = GesundheitsEintrag(id, mahlzeit, angelegt, w)

    @Test
    fun geschriebenWerden26Naehrstoffe() {
        assertEquals(26, Gesundheitsdaten.GESCHRIEBEN.size)
        assertFalse(Nutrient.SALT_G in Gesundheitsdaten.GESCHRIEBEN)
        assertFalse(Nutrient.ALCOHOL_G in Gesundheitsdaten.GESCHRIEBEN)
        assertEquals(Nutrient.entries.size - 2, Gesundheitsdaten.GESCHRIEBEN.size)
    }

    @Test
    fun nurBekannteWerteNie0StattNull() {
        val w = Naehrwerte(
            bd("1000"), bd("12.5"), null, bd("0"), vollstaendig = false, zucker = null,
            weitere = mapOf(Nutrient.IRON_MG to bd("2.1"), Nutrient.FIBER_G to bd("3")),
        )
        assertEquals(
            mapOf(Nutrient.ENERGY_KJ to bd("1000"), Nutrient.PROTEIN_G to bd("12.5"), Nutrient.FAT_G to bd("0"), Nutrient.IRON_MG to bd("2.1"), Nutrient.FIBER_G to bd("3")),
            Gesundheitsdaten.werte(w),
        )
    }

    @Test
    fun lueckenSchreibenIhreBekanntenWerte() {
        val w = werte(eiweiss = "8", luecken = setOf(Nutrient.PROTEIN_G, Nutrient.ENERGY_KJ))
        assertEquals(mapOf(Nutrient.ENERGY_KJ to bd("836.8"), Nutrient.PROTEIN_G to bd("8")), Gesundheitsdaten.werte(w))
    }

    @Test
    fun alkoholUndSalzWerdenNichtGeschrieben() {
        val w = werte(weitere = mapOf(Nutrient.ALCOHOL_G to bd("14"), Nutrient.SALT_G to bd("1"), Nutrient.SODIUM_MG to bd("380")))
        val ergebnis = Gesundheitsdaten.werte(w)
        assertNull(ergebnis[Nutrient.ALCOHOL_G])
        assertNull(ergebnis[Nutrient.SALT_G])
        // Natrium aus dem Natrium-Wert, nicht aus dem Salz
        assertEquals(bd("380"), ergebnis[Nutrient.SODIUM_MG])
    }

    @Test
    fun natriumAusSalzWennEsFehlt() {
        // 1,5 g Salz ÷ 2,5 = 0,6 g = 600 mg Natrium
        val ergebnis = Gesundheitsdaten.werte(werte(weitere = mapOf(Nutrient.SALT_G to bd("1.5"))))
        assertEquals(0, bd("600").compareTo(ergebnis.getValue(Nutrient.SODIUM_MG)))
        assertEquals(0, bd("400").compareTo(Plausibilitaet.natriumAusSalz(BigDecimal.ONE)))
    }

    @Test
    fun ohneBekannteWerteNichts() {
        assertEquals(emptyMap(), Gesundheitsdaten.werte(Naehrwerte(null, null, null, null, vollstaendig = false)))
        // Nur Alkohol: davon schreibt Health Connect nichts
        assertEquals(emptyMap(), Gesundheitsdaten.werte(werte(energieKj = null, weitere = mapOf(Nutrient.ALCOHOL_G to bd("10")))))
        val tag = Gesundheitsdaten.tag(listOf(eintrag("a", "FRUEHSTUECK", 1, Naehrwerte(null, null, null, null, false))))
        assertEquals(emptyList(), tag)
    }

    @Test
    fun werteAusserhalbDerGrenzenVonHealthConnectFallenWeg() {
        val w = werte(
            energieKj = "418401",
            eiweiss = "100000",
            weitere = mapOf(Nutrient.SODIUM_MG to bd("100001"), Nutrient.IODINE_UG to bd("100000000"), Nutrient.FIBER_G to bd("-1")),
        )
        assertEquals(mapOf(Nutrient.PROTEIN_G to bd("100000"), Nutrient.IODINE_UG to bd("100000000")), Gesundheitsdaten.werte(w))
    }

    @Test
    fun festeUhrzeitJeMahlzeit() {
        assertEquals(LocalTime.of(8, 0), Gesundheitsdaten.uhrzeit(Mahlzeit.FRUEHSTUECK))
        assertEquals(LocalTime.of(12, 30), Gesundheitsdaten.uhrzeit(Mahlzeit.MITTAGESSEN))
        assertEquals(LocalTime.of(15, 30), Gesundheitsdaten.uhrzeit(Mahlzeit.SNACK))
        assertEquals(LocalTime.of(19, 0), Gesundheitsdaten.uhrzeit(Mahlzeit.ABENDESSEN))
    }

    @Test
    fun unbekannteMahlzeitGiltAlsSnack() {
        val d = Gesundheitsdaten.tag(listOf(eintrag("a", "Mitternachtsimbiss", 1))).single()
        assertEquals(Mahlzeit.SNACK, d.mahlzeit)
        assertEquals(LocalTime.of(15, 30), d.beginn)
        assertEquals(Mahlzeit.FRUEHSTUECK, Gesundheitsdaten.tag(listOf(eintrag("b", "Frühstück", 1))).single().mahlzeit)
    }

    @Test
    fun eintraegeEinerMahlzeitMinuteFuerMinuteInDerReihenfolgeDesTages() {
        val tag = Gesundheitsdaten.tag(
            listOf(
                eintrag("m1", "MITTAGESSEN", 50),
                eintrag("f2", "FRUEHSTUECK", 20),
                eintrag("f1", "FRUEHSTUECK", 10),
                // Gleichstand bei angelegt: die ID entscheidet
                eintrag("f4", "FRUEHSTUECK", 30),
                eintrag("f3", "FRUEHSTUECK", 30),
            ),
        )
        assertEquals(listOf("f1", "f2", "f3", "f4", "m1"), tag.map { it.id })
        assertEquals(listOf(LocalTime.of(8, 0), LocalTime.of(8, 1), LocalTime.of(8, 2), LocalTime.of(8, 3), LocalTime.of(12, 30)), tag.map { it.beginn })
        assertTrue(tag.all { it.ende == it.beginn.plusMinutes(1) })
    }

    @Test
    fun eintragOhneWerteBelegtKeineMinute() {
        val tag = Gesundheitsdaten.tag(
            listOf(eintrag("a", "SNACK", 1), eintrag("leer", "SNACK", 2, Naehrwerte(null, null, null, null, false)), eintrag("b", "SNACK", 3)),
        )
        assertEquals(listOf("a" to LocalTime.of(15, 30), "b" to LocalTime.of(15, 31)), tag.map { it.id to it.beginn })
    }

    @Test
    fun spaetestensBis2359() {
        val tag = Gesundheitsdaten.tag((0 until 400).map { eintrag("e%03d".format(it), "ABENDESSEN", it.toLong()) })
        assertEquals(LocalTime.of(23, 58), tag.last().beginn)
        assertEquals(LocalTime.of(23, 59), tag.last().ende)
        assertTrue(tag.all { it.beginn < it.ende })
    }

    @Test
    fun schreibbarErstNachDemEndeInDerOrtszeit() {
        val abendessen = Gesundheitsdaten.tag(listOf(eintrag("a", "ABENDESSEN", 1))).single()
        val berlin = ZoneId.of("Europe/Berlin")
        assertEquals(Instant.parse("2026-12-21T18:01:00Z"), Gesundheitsdaten.schreibbarAb(LocalDate.of(2026, 12, 21), abendessen, berlin))
        assertEquals(Instant.parse("2026-07-01T17:01:00Z"), Gesundheitsdaten.schreibbarAb(LocalDate.of(2026, 7, 1), abendessen, berlin))
    }

    private val berlin = ZoneId.of("Europe/Berlin")
    private val tag = LocalDate.of(2026, 12, 21)

    /** Zeiträume um [uhr] Ortszeit als „id 18:59:30-19:00:30“, in der Reihenfolge des Schreibens. */
    private fun zeitraeume(uhr: String, vararg eintraege: GesundheitsEintrag, datum: LocalDate = tag): Pair<List<String>, Instant?> {
        val jetzt = datum.atTime(LocalTime.parse(uhr)).atZone(berlin).toInstant()
        val t = Gesundheitsdaten.zeitraeume(tag, Gesundheitsdaten.tag(eintraege.toList()), berlin, jetzt)
        for (z in t.schreibbar) {
            assertTrue(z.beginn < z.ende, "$uhr: ${z.datensatz.id} ohne Dauer")
            assertTrue(z.ende.toInstant() <= jetzt, "$uhr: ${z.datensatz.id} endet in der Zukunft")
            assertEquals(tag, z.beginn.toLocalDate(), "$uhr: ${z.datensatz.id} beginnt an einem anderen Tag")
        }
        return t.schreibbar.map { "${it.datensatz.id} ${it.beginn.toLocalTime()}-${it.ende.toLocalTime()}" } to t.wartetBis
    }

    @Test
    fun vorDerFestenUhrzeitGiltVorerstDieAktuelle() {
        val abend = eintrag("abend", "ABENDESSEN", 1)
        assertEquals(listOf("abend 12:09:30-12:10:30") to Instant.parse("2026-12-21T18:01:00Z"), zeitraeume("12:10:30.750", abend))
        // Während seiner eigenen Minute noch die aktuelle, danach die feste, und der Tag ist fertig
        assertEquals(listOf("abend 18:59:59-19:00:59"), zeitraeume("19:00:59", abend).first)
        assertEquals(listOf("abend 19:00-19:01") to null, zeitraeume("19:01", abend))
    }

    @Test
    fun mehrereFrueheEintraegeEndenNacheinanderVorJetzt() {
        val (zeiten, bis) = zeitraeume(
            "10:00:00",
            eintrag("a1", "ABENDESSEN", 1), eintrag("f", "FRUEHSTUECK", 2), eintrag("m", "MITTAGESSEN", 3), eintrag("a2", "ABENDESSEN", 4),
        )
        // Das Frühstück ist vorbei; Mittagessen vor Abendessen, auch wenn das Abendessen zuerst eingetragen wurde
        assertEquals(listOf("a1 09:58-09:59", "f 08:00-08:01", "m 09:57-09:58", "a2 09:59-10:00"), zeiten)
        assertEquals(Instant.parse("2026-12-21T11:31:00Z"), bis)
    }

    @Test
    fun kurzNachMitternachtNieImVortag() {
        val drei = arrayOf(eintrag("f", "FRUEHSTUECK", 1), eintrag("m", "MITTAGESSEN", 2), eintrag("a", "ABENDESSEN", 3))
        assertEquals(listOf("f 00:00-00:00:30", "m 00:00-00:00:30", "a 00:00-00:00:30"), zeitraeume("00:00:30", *drei).first)
        assertEquals(listOf("f 00:00-00:01", "m 00:00:30-00:01:30", "a 00:01:30-00:02:30"), zeitraeume("00:02:30", *drei).first)
        // In der ersten Sekunde des Tages ist noch kein Platz: Alles wartet
        assertEquals(emptyList<String>() to Instant.parse("2026-12-21T07:01:00Z"), zeitraeume("00:00:00.500", *drei))
    }

    @Test
    fun eintraegeFuerMorgenWartenGanz() {
        val morgen = eintrag("f", "FRUEHSTUECK", 1)
        assertEquals(emptyList<String>() to Instant.parse("2026-12-21T07:01:00Z"), zeitraeume("23:59:59", morgen, datum = tag.minusDays(1)))
        assertEquals(listOf("f 08:00-08:01") to null, zeitraeume("00:00", morgen, datum = tag.plusDays(1)))
    }

    /** In der Nacht zur Sommerzeit folgt 3:00 auf 1:59: Eine Minute vor 3:00:30 ist 1:59:30, nicht 3:59:30. */
    @Test
    fun umstellungAufSommerzeit() {
        val nacht = LocalDate.of(2026, 3, 29)
        val jetzt = Instant.parse("2026-03-29T01:00:30Z")
        val z = Gesundheitsdaten.zeitraeume(nacht, Gesundheitsdaten.tag(listOf(eintrag("a", "ABENDESSEN", 1))), berlin, jetzt).schreibbar.single()
        assertEquals(jetzt, z.ende.toInstant())
        assertEquals(jetzt.minusSeconds(60), z.beginn.toInstant())
        assertEquals(LocalTime.of(1, 59, 30), z.beginn.toLocalTime())
    }

    @Test
    fun ersteMinuteNachEinerAenderungWartet() {
        val jetzt = Instant.parse("2026-12-21T12:00:00Z")
        fun vor(sekunden: Long) = jetzt.minusSeconds(sekunden).toEpochMilli()
        assertNull(Gesundheitsdaten.ruhigAb(emptyList(), jetzt))
        assertNull(Gesundheitsdaten.ruhigAb(listOf(vor(60), vor(5000)), jetzt))
        assertEquals(jetzt.plusSeconds(50), Gesundheitsdaten.ruhigAb(listOf(vor(5000), vor(10), vor(40)), jetzt))
        // Die Uhr des anderen Geräts geht vor: hält nichts auf, verdeckt aber auch nichts
        assertNull(Gesundheitsdaten.ruhigAb(listOf(vor(-3600)), jetzt))
        assertEquals(jetzt.plusSeconds(50), Gesundheitsdaten.ruhigAb(listOf(vor(-3600), vor(10)), jetzt))
    }

    @Test
    fun rueckwirkend30TageVorHeute() {
        assertEquals(LocalDate.of(2026, 11, 21), Gesundheitsdaten.rueckwirkendAb(LocalDate.of(2026, 12, 21)))
        assertEquals(LocalDate.of(2026, 2, 1), Gesundheitsdaten.rueckwirkendAb(LocalDate.of(2026, 3, 3)))
    }
}
