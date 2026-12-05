package de.foody.core.data.tagebuch

import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.domain.MeasureUnit
import de.foody.domain.TagebuchArt
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.assertEquals

/** „Zuletzt“ beim Eintragen (Regel 38). */
class ZuletztTest {
    private val tag = LocalDate.of(2026, 12, 5)

    private fun eintrag(
        id: String,
        angelegt: Long,
        art: TagebuchArt,
        name: String = id,
        rezeptId: String? = null,
        portionen: String? = null,
        zutatId: String? = null,
        menge: String? = null,
        einheit: MeasureUnit? = null,
        kj: String? = "418.4",
    ) = TagebuchEintragEntity(
        id = id, datum = tag, mahlzeit = "SNACK", art = art, name = name, rezeptId = rezeptId, portionen = portionen?.let(::BigDecimal),
        zutatId = zutatId, menge = menge?.let(::BigDecimal), einheit = einheit, energieKj = kj?.let(::BigDecimal),
        createdAt = angelegt, updatedAt = angelegt,
    )

    @Test
    fun jeRezeptZutatUndNameNurDerJuengste() {
        val liste = listOf(
            eintrag("a", 1, TagebuchArt.REZEPT, rezeptId = "r1", portionen = "1"),
            eintrag("b", 5, TagebuchArt.REZEPT, rezeptId = "r1", portionen = "2"),
            eintrag("c", 2, TagebuchArt.ZUTAT, zutatId = "z1", menge = "250", einheit = MeasureUnit.GRAM),
            eintrag("d", 4, TagebuchArt.ZUTAT, zutatId = "z1", menge = "1", einheit = MeasureUnit.PIECE),
            eintrag("e", 3, TagebuchArt.FREI, name = "Kaffee"),
            eintrag("f", 6, TagebuchArt.FREI, name = " kaffee "),
        )
        assertEquals(listOf("f", "b", "d"), zuletzt(liste, setOf("r1"), setOf("z1")).map { it.id })
    }

    @Test
    fun auslassenWasSichNichtWiederEintragenLaesst() {
        val liste = listOf(
            eintrag("weg", 9, TagebuchArt.REZEPT, rezeptId = "geloescht", portionen = "1"),
            eintrag("ohnePortionen", 8, TagebuchArt.REZEPT, rezeptId = "r1"),
            eintrag("nullPortionen", 7, TagebuchArt.REZEPT, rezeptId = "r1", portionen = "0"),
            eintrag("zutatWeg", 6, TagebuchArt.ZUTAT, zutatId = "geloescht", menge = "1", einheit = MeasureUnit.GRAM),
            eintrag("ohneEinheit", 5, TagebuchArt.ZUTAT, zutatId = "z1", menge = "1"),
            eintrag("ohneKcal", 4, TagebuchArt.FREI, name = "Tee", kj = null),
            eintrag("ohneName", 3, TagebuchArt.FREI, name = " "),
            eintrag("gut", 2, TagebuchArt.REZEPT, rezeptId = "r1", portionen = "1"),
        )
        assertEquals(listOf("gut"), zuletzt(liste, setOf("r1"), setOf("z1")).map { it.id })
    }

    @Test
    fun hoechstensMaxUndNeuesteZuerst() {
        val liste = (1..10).map { eintrag("e$it", it.toLong(), TagebuchArt.FREI, name = "Frei $it") }
        assertEquals(listOf("e10", "e9", "e8", "e7", "e6", "e5"), zuletzt(liste.shuffled(), emptySet(), emptySet()).map { it.id })
        assertEquals(ZULETZT_MAX, 6)
    }

    @Test
    fun gleicheZeitNachId() {
        val liste = listOf(eintrag("a", 1, TagebuchArt.FREI, name = "A"), eintrag("b", 1, TagebuchArt.FREI, name = "B"))
        assertEquals(listOf("b", "a"), zuletzt(liste, emptySet(), emptySet()).map { it.id })
    }
}
