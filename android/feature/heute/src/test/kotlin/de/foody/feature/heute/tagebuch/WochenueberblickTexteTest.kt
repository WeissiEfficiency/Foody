package de.foody.feature.heute.tagebuch

import de.foody.domain.Altersgruppe
import de.foody.domain.EintragAmTag
import de.foody.domain.Geschlecht
import de.foody.domain.Naehrwerte
import de.foody.domain.Nutrient
import de.foody.domain.NutritionResult
import de.foody.domain.Profil
import de.foody.domain.Wochenueberblick
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Texte des Wochenüberblicks (Regel 55), sichtbar und für den Bildschirmleser. */
class WochenueberblickTexteTest {
    private fun eintrag(kcal: Int?, vararg w: Pair<Nutrient, String>) = EintragAmTag(
        BEISPIEL_MONTAG,
        Naehrwerte(kcal?.let { NutritionResult.kcalToKj(BigDecimal(it)) }, null, null, null, kcal != null, weitere = w.associate { (n, v) -> n to BigDecimal(v) }),
    )

    private fun wert(n: Nutrient, vararg e: EintragAmTag) =
        Wochenueberblick.berechnen(e.toList(), BEISPIEL_MONTAG, BEISPIEL_FREITAG, Profil(Geschlecht.MANN, Altersgruppe.AB_25)).werte.getValue(n)

    @Test
    fun zeitraum() {
        assertEquals("14.–20. Dezember 2026", wochenZeitraum(LocalDate.of(2026, 12, 14)))
        assertEquals("30. November – 6. Dezember 2026", wochenZeitraum(LocalDate.of(2026, 11, 30)))
        assertEquals("28. Dezember 2026 – 3. Januar 2027", wochenZeitraum(LocalDate.of(2026, 12, 28)))
    }

    @Test
    fun zahlen() {
        fun z(s: String, untergrenze: Boolean = false) = mengenZahl(BigDecimal(s), untergrenze)
        assertEquals(listOf("1.240", "20", "5,3", "4", "0,85", "0"), listOf("1239.6", "19.97", "5.26", "4.000000", "0.849", "0").map { z(it) })
        // „mind.“ rundet ab: 5,3 wäre mehr, als bekannt ist
        assertEquals(listOf("1.239", "19,9", "5,2", "0,84"), listOf("1239.6", "19.97", "5.26", "0.849").map { z(it, untergrenze = true) })
    }

    @Test
    fun vergleichMitUndOhneLuecke() {
        val ganz = wert(Nutrient.IRON_MG, eintrag(1000, Nutrient.IRON_MG to "5.5"))
        assertEquals("5,5 mg", ganz.mengeText())
        assertEquals("50 %", ganz.prozentText())
        assertNull(ganz.hinweisText())
        assertEquals("Eisen: 5,5 Milligramm pro Tag, 50 Prozent des Referenzwerts", ganz.satz())
        val luecke = wert(Nutrient.IRON_MG, eintrag(820, Nutrient.IRON_MG to "5.5"), eintrag(180))
        assertEquals("mind. 5,5 mg", luecke.mengeText())
        assertEquals("mind. 50 %", luecke.prozentText())
        assertEquals("bekannt für 82 % der kcal", luecke.hinweisText())
        assertEquals("Eisen: mindestens 5,5 Milligramm pro Tag, mindestens 50 Prozent des Referenzwerts, bekannt für 82 Prozent der kcal", luecke.satz())
    }

    @Test
    fun zuWenigUndUnbekannt() {
        val wenig = wert(Nutrient.IRON_MG, eintrag(300, Nutrient.IRON_MG to "2"), eintrag(700))
        assertNull(wenig.prozentText())
        assertEquals("zu wenig Daten · bekannt für 30 % der kcal", wenig.hinweisText())
        assertEquals("zu wenig Daten · bekannt für weniger als 1 % der kcal", wert(Nutrient.IRON_MG, eintrag(5, Nutrient.IRON_MG to "2"), eintrag(2000)).hinweisText())
        assertEquals("zu wenig Daten · nur teilweise bekannt", wert(Nutrient.IRON_MG, eintrag(0, Nutrient.IRON_MG to "2"), eintrag(0)).hinweisText())
        val unbekannt = wert(Nutrient.IRON_MG, eintrag(1000))
        assertEquals("unbekannt", unbekannt.mengeText())
        assertNull(unbekannt.hinweisText())
        assertEquals("Eisen: unbekannt", unbekannt.satz())
    }

    @Test
    fun salzUndBallaststoffe() {
        fun salz(g: String, luecke: Boolean) = wert(Nutrient.SALT_G, *listOfNotNull(eintrag(800, Nutrient.SALT_G to g), if (luecke) eintrag(200) else null).toTypedArray())
        assertEquals("im Rahmen, höchstens 6 g", salz("5", false).hinweisText())
        assertEquals("höchstens 6 g, wegen Lücken nicht sicher eingehalten · bekannt für 80 % der kcal", salz("5", true).hinweisText())
        assertEquals("über dem Richtwert von höchstens 6 g", salz("7.5", false).hinweisText())
        assertEquals(
            "Salz: mindestens 7,5 Gramm pro Tag, mindestens 125 Prozent des Höchstwerts, über dem Richtwert von höchstens 6 Gramm, bekannt für 80 Prozent der kcal",
            salz("7.5", true).satz(),
        )
        assertEquals("Richtwert: mindestens 30 g", wert(Nutrient.FIBER_G, eintrag(1000, Nutrient.FIBER_G to "15")).hinweisText())
    }

    @Test
    fun tage() {
        val tage = beispielWoche().ueberblick.tage
        assertEquals(listOf("1.850 kcal", "2.170 kcal", "keine Einträge", "mind. 1.800 kcal", "620 kcal", "kommt noch", "kommt noch"), tage.map { it.standText() })
        assertEquals("Montag, 14. Dezember: 1.850 kcal von 2.000 kcal Tagesziel", tage[0].satz(2000))
        assertEquals("Mittwoch, 16. Dezember: keine Einträge", tage[2].satz(2000))
        assertEquals("Donnerstag, 17. Dezember: mindestens 1.800 kcal", tage[3].satz(null))
        val unbekannt = Wochenueberblick.berechnen(listOf(eintrag(null)), BEISPIEL_MONTAG, BEISPIEL_FREITAG, Profil()).tage[0]
        assertEquals("unbekannt", unbekannt.standText())
        assertEquals("Montag, 14. Dezember: Energie unbekannt", unbekannt.satz(2000))
    }

    @Test
    fun durchschnitt() {
        assertEquals("Ø über 5 Tage mit Einträgen", schnittText(5))
        assertEquals("Ø über 1 Tag mit Einträgen", schnittText(1))
        assertEquals("mind. 1.610 kcal", kcalSchnittText(1610, true))
        assertEquals("unbekannt", kcalSchnittText(null, true))
        assertEquals("Energie: mindestens 1.610 kcal pro Tag, Tagesziel 2.000 kcal", kcalSchnittSatz(1610, true, 2000))
    }
}
