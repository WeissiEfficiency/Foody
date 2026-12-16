package de.foody.feature.heute.stil

import de.foody.domain.Mahlzeit
import de.foody.domain.Summe
import de.foody.feature.heute.EintragKurz
import de.foody.feature.heute.MahlzeitAbschnitt
import de.foody.feature.heute.TagebuchHeute
import de.foody.feature.heute.gegessenText
import de.foody.feature.heute.uhrzeitText
import org.junit.Test
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Uhrzeiten in Heute: je Mahlzeit die des ersten Eintrags vor den Namen, in allen Szenen gleich. */
class UhrzeitTexteTest {
    private fun abschnitt(vararg e: EintragKurz) = MahlzeitAbschnitt(Mahlzeit.MITTAGESSEN, e.toList(), emptyList())

    private val suppe = EintragKurz("e1", "Linsensuppe", 480, true, uhrzeit = LocalTime.of(12, 40))
    private val apfel = EintragKurz("e2", "Apfel", 80, true, uhrzeit = LocalTime.of(7, 5))
    private val ohne = EintragKurz("e3", "Tee", 0, true)

    @Test fun text() = assertEquals("7:05", uhrzeitText(LocalTime.of(7, 5)))

    @Test fun ersteUhrzeitDerMahlzeit() = assertEquals(LocalTime.of(7, 5), abschnitt(suppe, apfel, ohne).uhrzeit)

    @Test fun ohneUhrzeit() = assertNull(abschnitt(ohne).uhrzeit)

    @Test fun gegessen() = assertEquals("7:05 · Linsensuppe, Apfel", abschnitt(suppe, apfel).gegessenText())

    @Test fun gegessenOhneUhrzeit() = assertEquals("Tee", abschnitt(ohne).gegessenText())

    @Test fun edoZeile() = assertEquals("12:40 · Linsensuppe", folgeText(abschnitt(suppe)))

    @Test fun bayrischSchild() = assertEquals("12:40 · Linsensuppe · 480", schildText(abschnitt(suppe)))

    @Test fun kreuzerPlanet() = assertEquals("480 kcal · gelandet · 12:40", planeten(TagebuchHeute(Summe(480, 0, 0, 0, true), null, listOf(abschnitt(suppe)))).single().info)
}
