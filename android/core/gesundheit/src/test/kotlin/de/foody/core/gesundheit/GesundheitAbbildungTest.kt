package de.foody.core.gesundheit

import androidx.health.connect.client.records.MealType
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.db.ZusatzNaehrwerte
import de.foody.domain.Mahlzeit
import de.foody.domain.TagebuchArt
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Abbildung eines Tages auf `NutritionRecord`s (Regel 53, ADR 0028). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class GesundheitAbbildungTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val handy = geraet(411, "Google", "Pixel 9")

    private fun eintrag(id: String, mahlzeit: String, angelegt: Long, kj: String? = "1000", salz: String? = null, zusatz: ZusatzNaehrwerte = ZusatzNaehrwerte()) =
        TagebuchEintragEntity(
            id = id, datum = LocalDate.of(2026, 7, 1), mahlzeit = mahlzeit, art = TagebuchArt.FREI, name = "Name $id",
            energieKj = kj?.let(::BigDecimal), eiweiss = BigDecimal("12.5"), createdAt = angelegt, updatedAt = 4711 + angelegt,
            salz = salz?.let(::BigDecimal), zusatz = zusatz,
        )

    private fun datensaetze(datum: LocalDate, eintraege: List<TagebuchEintragEntity>, zone: ZoneId, geraet: Device) =
        tagesdaten(datum, eintraege, zone, geraet, datum.plusDays(1).atStartOfDay(zone).toInstant()).datensaetze

    @Test
    fun wasNochBevorstehtStehtVorerstMitDerAktuellenZeitDa() {
        val tag = LocalDate.of(2026, 7, 1)
        val eintraege = listOf(eintrag("a", "ABENDESSEN", 1), eintrag("s", "SNACK", 2), eintrag("f", "FRUEHSTUECK", 3))
        // 14:00 in Berlin: Das Frühstück ist vorbei, als Nächstes ist der Snack um 15:31 so weit
        val jetzt = Instant.parse("2026-07-01T12:00:00Z")
        val nachmittag = tagesdaten(tag, eintraege, berlin, handy, jetzt)
        assertEquals(listOf("a", "s", "f"), nachmittag.datensaetze.map { it.metadata.clientRecordId })
        assertEquals(listOf(jetzt, jetzt.minusSeconds(60), Instant.parse("2026-07-01T06:01:00Z")), nachmittag.datensaetze.map { it.endTime })
        assertEquals(MealType.MEAL_TYPE_DINNER, nachmittag.datensaetze.first().mealType)
        assertEquals(ZoneOffset.ofHours(2), nachmittag.datensaetze.first().endZoneOffset)
        assertEquals(Instant.parse("2026-07-01T13:31:00Z"), nachmittag.wartetBis)
        val abends = tagesdaten(tag, eintraege, berlin, handy, Instant.parse("2026-07-01T17:01:00Z"))
        assertEquals(listOf("17:01", "13:31", "06:01").map { Instant.parse("2026-07-01T$it:00Z") }, abends.datensaetze.map { it.endTime })
        assertEquals(null, abends.wartetBis)
    }

    @Test
    fun einDatensatzJeEintragMitNameMahlzeitUndMetadaten() {
        val tag = LocalDate.of(2026, 7, 1)
        val d = datensaetze(tag, listOf(eintrag("t1", "FRUEHSTUECK", 1), eintrag("t2", "FRUEHSTUECK", 2), eintrag("t3", "ABENDESSEN", 3)), berlin, handy)
        assertEquals(listOf("t1", "t2", "t3"), d.map { it.metadata.clientRecordId })
        assertEquals(listOf(4712L, 4713L, 4714L), d.map { it.metadata.clientRecordVersion })
        assertEquals(listOf("Name t1", "Name t2", "Name t3"), d.map { it.name })
        assertEquals(listOf(MealType.MEAL_TYPE_BREAKFAST, MealType.MEAL_TYPE_BREAKFAST, MealType.MEAL_TYPE_DINNER), d.map { it.mealType })
        assertEquals(Metadata.RECORDING_METHOD_MANUAL_ENTRY, d.first().metadata.recordingMethod)
        assertEquals(Device.TYPE_PHONE, d.first().metadata.device?.type)
        // Sommerzeit: 8:00 und 8:01 in Berlin sind 6:00 und 6:01 UTC, Offset +2
        assertEquals(LocalDateTime.of(2026, 7, 1, 6, 1).toInstant(ZoneOffset.UTC), d[1].startTime)
        assertEquals(LocalDateTime.of(2026, 7, 1, 6, 2).toInstant(ZoneOffset.UTC), d[1].endTime)
        assertEquals(ZoneOffset.ofHours(2), d[1].startZoneOffset)
        assertEquals(LocalDateTime.of(2026, 7, 1, 17, 0).toInstant(ZoneOffset.UTC), d[2].startTime)
    }

    @Test
    fun winterzeitNimmtDenOffsetDesTages() {
        val tag = LocalDate.of(2026, 12, 21)
        val d = datensaetze(tag, listOf(eintrag("t1", "Mittagessen", 1)), berlin, handy).single()
        assertEquals(ZoneOffset.ofHours(1), d.startZoneOffset)
        assertEquals(LocalDateTime.of(2026, 12, 21, 11, 30).toInstant(ZoneOffset.UTC), d.startTime)
    }

    @Test
    fun werteInDerPassendenEinheit() {
        val d = datensaetze(
            LocalDate.of(2026, 7, 1),
            listOf(eintrag("t1", "SNACK", 1, salz = "1.5", zusatz = ZusatzNaehrwerte(vitaminD = BigDecimal("2.5"), eisen = BigDecimal("3.2")))),
            berlin, handy,
        ).single()
        assertEquals(1000.0, d.energy!!.inKilojoules, 1e-9)
        assertEquals(12.5, d.protein!!.inGrams, 1e-9)
        // Natrium aus 1,5 g Salz: 600 mg
        assertEquals(600.0, d.sodium!!.inMilligrams, 1e-9)
        assertEquals(2.5, d.vitaminD!!.inMicrograms, 1e-9)
        assertEquals(3.2, d.iron!!.inMilligrams, 1e-9)
        assertNull(d.totalFat)
        assertNull(d.sugar)
        assertEquals(MealType.MEAL_TYPE_SNACK, d.mealType)
    }

    @Test
    fun eintragOhneWerteFehlt() {
        val leer = eintrag("leer", "SNACK", 1, kj = null).copy(eiweiss = null)
        assertEquals(emptyList(), datensaetze(LocalDate.of(2026, 7, 1), listOf(leer), berlin, handy))
    }

    @Test
    fun tabletIstUnbekannt() {
        assertEquals(Device.TYPE_UNKNOWN, geraet(800, "Samsung", "Tab").type)
        assertEquals(Device.TYPE_PHONE, geraet(599, null, null).type)
        assertEquals("Samsung", geraet(800, "Samsung", "Tab").manufacturer)
    }

    @Test
    fun mahlzeitTypen() {
        assertEquals(
            listOf(MealType.MEAL_TYPE_BREAKFAST, MealType.MEAL_TYPE_LUNCH, MealType.MEAL_TYPE_DINNER, MealType.MEAL_TYPE_SNACK),
            listOf(Mahlzeit.FRUEHSTUECK, Mahlzeit.MITTAGESSEN, Mahlzeit.ABENDESSEN, Mahlzeit.SNACK).map(::mahlzeitTyp),
        )
    }
}
