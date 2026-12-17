package de.foody.core.data.tagebuch

import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.domain.MeasureUnit
import de.foody.domain.TagebuchArt
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.assertEquals

/** „Zuletzt & oft“ beim Eintragen (Regel 38). */
class ZuletztTest {
    private val tag = LocalDate.of(2026, 12, 5)

    /** Ohne Suchtext bzw. mit [suche]: die IDs der Liste „Zuletzt & oft“. */
    private fun zuletzt(liste: List<TagebuchEintragEntity>, rezepte: Set<String>, zutaten: Set<String>, suche: String = "") =
        zuletztUndOft(zuletztKandidaten(liste, rezepte, zutaten, tag), suche).map { it.id }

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
        datum: LocalDate = tag,
    ) = TagebuchEintragEntity(
        id = id, datum = datum, mahlzeit = "SNACK", art = art, name = name, rezeptId = rezeptId, portionen = portionen?.let(::BigDecimal),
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
        assertEquals(listOf("f", "b", "d"), zuletzt(liste, setOf("r1"), setOf("z1")))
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
        assertEquals(listOf("gut"), zuletzt(liste, setOf("r1"), setOf("z1")))
    }

    @Test
    fun hoechstensMaxUndNeuesteZuerst() {
        val liste = (1..10).map { eintrag("e$it", it.toLong(), TagebuchArt.FREI, name = "Frei $it") }
        assertEquals(listOf("e10", "e9", "e8", "e7", "e6", "e5", "e4", "e3"), zuletzt(liste.shuffled(), emptySet(), emptySet()))
        assertEquals(ZULETZT_MAX, 8)
    }

    @Test
    fun gleicheZeitNachId() {
        val liste = listOf(eintrag("a", 1, TagebuchArt.FREI, name = "A"), eintrag("b", 1, TagebuchArt.FREI, name = "B"))
        assertEquals(listOf("b", "a"), zuletzt(liste, emptySet(), emptySet()))
    }

    /** Die jüngsten vier, dann was in den letzten 30 Tagen mindestens zweimal kam (häufigste zuerst), dann weitere jüngste. */
    @Test
    fun juengsteUndHaeufigsteGemischt() {
        val alt = tag.minusDays(31)
        val liste = (1..6).map { eintrag("neu$it", 100L + it, TagebuchArt.FREI, name = "Neu $it") } +
            (1..3).map { eintrag("kaffee$it", it.toLong(), TagebuchArt.FREI, name = "Kaffee") } +
            (1..2).map { eintrag("tee$it", 10L + it, TagebuchArt.FREI, name = "Tee") } +
            (1..5).map { eintrag("altbrot$it", 20L + it, TagebuchArt.FREI, name = "Altes Brot", datum = alt) }
        assertEquals(
            listOf("neu6", "neu5", "neu4", "neu3", "kaffee3", "tee2", "neu2", "neu1"),
            zuletzt(liste, emptySet(), emptySet()),
        )
    }

    /** Beim Tippen: alles Passende (nicht nur die angezeigten acht), nach Rang, dann wie oft, dann wie jung. */
    @Test
    fun filtertBeimTippen() {
        val liste = (1..10).map { eintrag("x$it", 100L + it, TagebuchArt.FREI, name = "Anderes $it") } +
            listOf(
                eintrag("skyr", 1, TagebuchArt.ZUTAT, name = "Skyr Natur", zutatId = "z1", menge = "150", einheit = MeasureUnit.GRAM),
                eintrag("joghurt1", 2, TagebuchArt.FREI, name = "Joghurt mit Skyr"),
                eintrag("sky", 3, TagebuchArt.FREI, name = "Sky Beer"),
            )
        assertEquals(listOf("skyr", "joghurt1"), zuletzt(liste, emptySet(), setOf("z1"), suche = "Skyr"))
        assertEquals(emptyList(), zuletzt(liste, emptySet(), setOf("z1"), suche = "Brezel"))
    }
}
