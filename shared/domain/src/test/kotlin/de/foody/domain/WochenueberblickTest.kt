package de.foody.domain

import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Regel 55: Wochenüberblick mit Durchschnitt je Tag mit Einträgen, Abdeckung und Vergleich mit den Referenzwerten. */
class WochenueberblickTest {
    private val montag = LocalDate.of(2026, 12, 14)
    private val sonntag = montag.plusDays(6)
    private val mann = Profil(Geschlecht.MANN, Altersgruppe.AB_25)

    /** Ein Eintrag mit [kcal] (`null` = unbekannt); [werte] sind die übrigen Nährstoffe, [luecken] die nur teilweise bekannten. */
    private fun eintrag(
        tag: Int,
        kcal: Int?,
        vararg werte: Pair<Nutrient, String>,
        luecken: Set<Nutrient> = emptySet(),
        vollstaendig: Boolean = kcal != null,
    ) = EintragAmTag(
        montag.plusDays(tag.toLong()),
        Naehrwerte(
            energieKj = kcal?.let { NutritionResult.kcalToKj(BigDecimal(it)) }, eiweiss = null, kohlenhydrate = null, fett = null,
            vollstaendig = vollstaendig, weitere = werte.associate { (n, v) -> n to BigDecimal(v) }, luecken = luecken,
        ),
    )

    private fun rechnen(vararg e: EintragAmTag, heute: LocalDate = sonntag, profil: Profil = mann) =
        Wochenueberblick.berechnen(e.toList(), montag, heute, profil)

    private fun Wochenueberblick.eisen() = werte.getValue(Nutrient.IRON_MG)
    private fun Wochenueberblick.salz() = werte.getValue(Nutrient.SALT_G)
    private fun gleich(erwartet: String, ist: BigDecimal?) = assertEquals(0, BigDecimal(erwartet).compareTo(ist), "erwartet $erwartet, ist $ist")

    @Test
    fun leereWocheHatKeineNullen() {
        val w = rechnen()
        assertEquals(7, w.tage.size)
        assertTrue(w.tage.all { it.art == TagArt.KEINE_EINTRAEGE && it.kcal == null && it.summe == null })
        assertEquals(0, w.tageMitEintraegen)
        assertNull(w.kcalProTag)
        assertTrue(w.werte.isEmpty())
        assertTrue(w.mikronaehrstoffe.isEmpty())
    }

    @Test
    fun durchschnittNurUeberTageMitEintraegen() {
        val w = rechnen(
            eintrag(0, 1000, Nutrient.IRON_MG to "4"), eintrag(0, 1000, Nutrient.IRON_MG to "4"),
            eintrag(2, 1500, Nutrient.IRON_MG to "3"),
        )
        assertEquals(2, w.tageMitEintraegen)
        assertEquals(listOf(2000, null, 1500, null, null, null, null), w.tage.map { it.kcal })
        assertEquals(1750, w.kcalProTag)
        gleich("5.5", w.eisen().proTag)
        // 5,5 von 11 mg
        assertEquals(WertStand.VERGLEICH, w.eisen().stand)
        assertEquals(50, w.eisen().prozent)
        assertEquals(100, w.eisen().abdeckung)
        assertFalse(w.eisen().untergrenze)
    }

    @Test
    fun einTag() {
        val w = rechnen(eintrag(3, 2000, Nutrient.IRON_MG to "11"))
        assertEquals(1, w.tageMitEintraegen)
        assertEquals(2000, w.kcalProTag)
        assertEquals(100, w.eisen().prozent)
    }

    /** Die laufende Woche zählt bis einschließlich heute; Einträge für später und aus anderen Wochen zählen nicht. */
    @Test
    fun kuenftigeUndFremdeEintraegeZaehlenNicht() {
        val w = rechnen(
            eintrag(-1, 900, Nutrient.IRON_MG to "9"), eintrag(1, 1000, Nutrient.IRON_MG to "2"), eintrag(2, 3000, Nutrient.IRON_MG to "9"),
            eintrag(7, 900, Nutrient.IRON_MG to "9"), heute = montag.plusDays(1),
        )
        assertEquals(listOf(TagArt.KEINE_EINTRAEGE, TagArt.EINTRAEGE) + List(5) { TagArt.KUENFTIG }, w.tage.map { it.art })
        assertNull(w.tage[2].kcal)
        assertEquals(1, w.tageMitEintraegen)
        assertEquals(1000, w.kcalProTag)
        gleich("2", w.eisen().proTag)
    }

    @Test
    fun genauFuenfzigProzentReichenFuerDenVergleich() {
        val w = rechnen(eintrag(0, 500, Nutrient.IRON_MG to "5.5"), eintrag(0, 500))
        assertEquals(50, w.eisen().abdeckung)
        assertEquals(WertStand.VERGLEICH, w.eisen().stand)
        assertTrue(w.eisen().untergrenze)
        assertEquals(50, w.eisen().prozent)
    }

    /** 49,95 %: gerundet wären es 50, die Grenze hängt aber am ungerundeten Wert, und die Anzeige passt dazu. */
    @Test
    fun knappUnterFuenfzigProzentSindZuWenigDaten() {
        val w = rechnen(eintrag(0, 999, Nutrient.IRON_MG to "5.5"), eintrag(0, 1001))
        assertEquals(49, w.eisen().abdeckung)
        assertEquals(WertStand.ZU_WENIG_DATEN, w.eisen().stand)
        assertNull(w.eisen().prozent)
        gleich("5.5", w.eisen().proTag)
        assertTrue(w.eisen().untergrenze)
    }

    @Test
    fun ausLueckenWirdNieHundertProzent() {
        // 99,99 % der kcal bekannt
        assertEquals(99, rechnen(eintrag(0, 9999, Nutrient.IRON_MG to "5"), eintrag(0, 1)).eisen().abdeckung)
        // Der Eintrag ohne Wert hat 0 kcal bzw. gar keine Energie: rechnerisch 100 %, aber mit Lücke
        for (ohneGewicht in listOf(eintrag(0, 0), eintrag(0, null))) {
            val eisen = rechnen(eintrag(0, 1000, Nutrient.IRON_MG to "5"), ohneGewicht).eisen()
            assertEquals(99, eisen.abdeckung)
            assertTrue(eisen.untergrenze)
            assertEquals(WertStand.VERGLEICH, eisen.stand)
        }
    }

    /** Ein teilweise bekannter Wert zählt in der Summe mit, der Eintrag aber nicht als bekannt. */
    @Test
    fun teilweiseBekanntZaehltInDerSummeAberNichtInDerAbdeckung() {
        val w = rechnen(
            eintrag(0, 600, Nutrient.IRON_MG to "4"),
            eintrag(0, 400, Nutrient.IRON_MG to "2", luecken = setOf(Nutrient.IRON_MG)),
        )
        gleich("6", w.eisen().proTag)
        assertTrue(w.eisen().untergrenze)
        assertEquals(60, w.eisen().abdeckung)
    }

    @Test
    fun eintragOhneEnergie() {
        val w = rechnen(eintrag(0, 1000, Nutrient.IRON_MG to "5"), eintrag(1, null))
        assertEquals(TagArt.EINTRAEGE, w.tage[1].art)
        assertNull(w.tage[1].kcal, "unbekannt, nicht 0")
        assertEquals(2, w.tageMitEintraegen)
        assertEquals(500, w.kcalProTag)
        assertTrue(w.werte.getValue(Nutrient.ENERGY_KJ).untergrenze)
        assertTrue(w.eisen().untergrenze)
        gleich("2.5", w.eisen().proTag)
    }

    /** Ein Eintrag ohne Energie, der das Eisen kennt, macht es nicht zu „mind.“: Die Menge steht fest. Nur die Energie bleibt offen. */
    @Test
    fun ohneEnergieAberMitWertIstKeineLuecke() {
        val w = rechnen(eintrag(0, 1000, Nutrient.IRON_MG to "5"), eintrag(1, null, Nutrient.IRON_MG to "1"))
        assertFalse(w.eisen().untergrenze)
        gleich("3", w.eisen().proTag)
        assertEquals(100, w.eisen().abdeckung)
        assertEquals(AbdeckungArt.GANZ, w.eisen().abdeckungArt)
        assertEquals(WertStand.VERGLEICH, w.eisen().stand)
        assertTrue(w.werte.getValue(Nutrient.ENERGY_KJ).untergrenze)
        // Dasselbe beim Höchstwert: „im Rahmen“ statt „nicht sicher“
        assertEquals(WertStand.IM_RAHMEN, rechnen(eintrag(0, 1000, Nutrient.SALT_G to "5"), eintrag(0, null, Nutrient.SALT_G to "0.5")).salz().stand)
    }

    /** Mehrere Einträge ohne Energie: Der Anteil bezieht sich nur auf die bekannten kcal, und das ist zu sehen. */
    @Test
    fun abdeckungBeiFehlenderEnergie() {
        val fehlt = rechnen(eintrag(0, 1000, Nutrient.IRON_MG to "5"), eintrag(0, null), eintrag(1, null), eintrag(2, null)).eisen()
        assertEquals(99, fehlt.abdeckung)
        assertFalse(fehlt.energieVollstaendig)
        val teilweise = rechnen(eintrag(0, 600, Nutrient.IRON_MG to "5"), eintrag(0, 400, vollstaendig = false)).eisen()
        assertEquals(60, teilweise.abdeckung)
        assertFalse(teilweise.energieVollstaendig)
        assertTrue(rechnen(eintrag(0, 600, Nutrient.IRON_MG to "5"), eintrag(0, 400)).eisen().energieVollstaendig)
    }

    /** „Weniger als 1 %“, „0 %“ und „nur teilweise“ sind drei verschiedene Fälle, auch wenn abgerundet überall 0 steht. */
    @Test
    fun abdeckungsArten() {
        fun art(vararg e: EintragAmTag) = rechnen(*e).eisen().abdeckungArt
        val teils = eintrag(0, 1000, Nutrient.IRON_MG to "5", luecken = setOf(Nutrient.IRON_MG))
        assertEquals(AbdeckungArt.GANZ, art(eintrag(0, 1000, Nutrient.IRON_MG to "5")))
        assertEquals(AbdeckungArt.ANTEIL, art(eintrag(0, 500, Nutrient.IRON_MG to "5"), eintrag(0, 500)))
        assertEquals(AbdeckungArt.UNTER_EINEM_PROZENT, art(eintrag(0, 5, Nutrient.IRON_MG to "5"), eintrag(0, 2000)))
        assertEquals(AbdeckungArt.NUR_TEILWEISE, art(teils, eintrag(0, 500)))
        assertEquals(AbdeckungArt.KEINE, art(eintrag(0, 1000)))
        assertEquals(AbdeckungArt.OFFEN, art(eintrag(0, 0, Nutrient.IRON_MG to "5"), eintrag(0, 0)))
        // Ganz bekannt nur bei einem Eintrag ohne kcal: wirklich 0 %, nicht „weniger als 1 %“
        assertEquals(AbdeckungArt.ANTEIL, art(eintrag(0, 0, Nutrient.IRON_MG to "5"), eintrag(0, 1000)))
    }

    /** 1001 kcal an zwei Tagen: 500,5, also „501“, aber „mind. 500“, wenn Energie fehlt. */
    @Test
    fun kcalDurchschnittMitLueckenAbgerundet() {
        assertEquals(501, rechnen(eintrag(0, 1000), eintrag(1, 1)).kcalProTag)
        assertEquals(500, rechnen(eintrag(0, 1000), eintrag(1, 1, vollstaendig = false)).kcalProTag)
        assertEquals(500, rechnen(eintrag(0, 1000), eintrag(1, 1), eintrag(1, null)).kcalProTag)
    }

    /** Nur teilweise bekannte Energie: Der Tag ist „mind.“, das Bekannte bleibt Gewicht. */
    @Test
    fun energieTeilweiseBekannt() {
        val w = rechnen(eintrag(0, 500, vollstaendig = false), eintrag(0, 500, Nutrient.IRON_MG to "5"))
        assertFalse(w.tage[0].summe!!.vollstaendig)
        assertTrue(w.werte.getValue(Nutrient.ENERGY_KJ).untergrenze)
        assertEquals(50, w.eisen().abdeckung)
    }

    /** Ohne Energie gibt es kein Gewicht: ganz bekannt bleibt bekannt, mit Lücken ist die Abdeckung offen. */
    @Test
    fun nurWasser() {
        val ganz = rechnen(eintrag(0, 0, Nutrient.CALCIUM_MG to "100")).werte.getValue(Nutrient.CALCIUM_MG)
        assertEquals(100, ganz.abdeckung)
        assertEquals(WertStand.VERGLEICH, ganz.stand)
        assertEquals(10, ganz.prozent)
        val luecke = rechnen(eintrag(0, 0, Nutrient.CALCIUM_MG to "100"), eintrag(0, 0)).werte.getValue(Nutrient.CALCIUM_MG)
        assertNull(luecke.abdeckung)
        assertEquals(WertStand.ZU_WENIG_DATEN, luecke.stand)
        val nichts = rechnen(eintrag(0, null))
        assertNull(nichts.kcalProTag)
        assertTrue(nichts.werte.values.all { it.stand == WertStand.UNBEKANNT && it.proTag == null })
    }

    @Test
    fun niemandKenntDenWert() {
        val eisen = rechnen(eintrag(0, 1000)).eisen()
        assertEquals(WertStand.UNBEKANNT, eisen.stand)
        assertNull(eisen.proTag, "unbekannt, nicht 0")
        assertNull(eisen.prozent)
        // Eine bekannte 0 ist dagegen eine 0
        val null0 = rechnen(eintrag(0, 1000, Nutrient.IRON_MG to "0")).eisen()
        assertEquals(WertStand.VERGLEICH, null0.stand)
        gleich("0", null0.proTag)
        assertEquals(0, null0.prozent)
    }

    @Test
    fun ohneProfilNurMengen() {
        for (p in listOf(Profil(), Profil(geschlecht = Geschlecht.FRAU))) {
            val w = rechnen(eintrag(0, 1000, Nutrient.IRON_MG to "5", Nutrient.SALT_G to "9"), profil = p)
            assertFalse(w.verglichen)
            assertTrue(w.werte.values.all { it.prozent == null && it.referenz == null })
            assertEquals(WertStand.NUR_MENGE, w.eisen().stand)
            assertEquals(WertStand.NUR_MENGE, w.salz().stand)
            gleich("5", w.eisen().proTag)
            assertEquals(Wochenueberblick.MIKRONAEHRSTOFFE, w.mikronaehrstoffe.map { it.naehrstoff })
        }
    }

    @Test
    fun prozentRundetAbDamitHundertErreichtHeisst() {
        assertEquals(99, rechnen(eintrag(0, 1000, Nutrient.IRON_MG to "10.99")).eisen().prozent)
        assertEquals(250, rechnen(eintrag(0, 1000, Nutrient.IRON_MG to "27.5")).eisen().prozent)
    }

    @Test
    fun salzIstEinHoechstwert() {
        assertEquals(WertStand.IM_RAHMEN, rechnen(eintrag(0, 1000, Nutrient.SALT_G to "5")).salz().stand)
        assertEquals(WertStand.IM_RAHMEN, rechnen(eintrag(0, 1000, Nutrient.SALT_G to "6")).salz().stand, "genau 6 g sind nicht darüber")
        assertEquals(WertStand.UEBER_HOECHSTWERT, rechnen(eintrag(0, 1000, Nutrient.SALT_G to "6.01")).salz().stand)
        // Über drei Tage gemittelt knapp darüber: verglichen wird ungerundet
        val drei = rechnen(eintrag(0, 900, Nutrient.SALT_G to "18.0000001"), eintrag(1, 900, Nutrient.SALT_G to "0"), eintrag(2, 900, Nutrient.SALT_G to "0"))
        assertEquals(WertStand.UEBER_HOECHSTWERT, drei.salz().stand)
        // So knapp, dass der gerundete Durchschnitt genau 6 wäre: Die Menge liegt trotzdem darüber
        val haar = rechnen(eintrag(0, 900, Nutrient.SALT_G to "18.${"0".repeat(20)}1"), eintrag(1, 900, Nutrient.SALT_G to "0"), eintrag(2, 900, Nutrient.SALT_G to "0"))
        assertEquals(WertStand.UEBER_HOECHSTWERT, haar.salz().stand)
        assertTrue(haar.salz().proTag!! > BigDecimal(6))
    }

    @Test
    fun salzMitLuecken() {
        val darunter = rechnen(eintrag(0, 800, Nutrient.SALT_G to "5"), eintrag(0, 200)).salz()
        assertEquals(WertStand.HOECHSTWERT_OFFEN, darunter.stand)
        assertEquals(83, darunter.prozent)
        assertTrue(darunter.untergrenze)
        assertEquals(WertStand.UEBER_HOECHSTWERT, rechnen(eintrag(0, 800, Nutrient.SALT_G to "7"), eintrag(0, 200)).salz().stand)
        // Unter 50 % kein Prozentvergleich, aber „darüber“ steht auch dann fest
        val wenig = rechnen(eintrag(0, 200, Nutrient.SALT_G to "7"), eintrag(0, 800)).salz()
        assertEquals(WertStand.UEBER_HOECHSTWERT, wenig.stand)
        assertNull(wenig.prozent)
        assertEquals(WertStand.ZU_WENIG_DATEN, rechnen(eintrag(0, 200, Nutrient.SALT_G to "5"), eintrag(0, 800)).salz().stand)
    }

    /** Energie, Makros und Zucker haben eigene Felder für „ganz bekannt“; sie gelten wie die Lücken der übrigen. */
    @Test
    fun makrosUndZucker() {
        fun werte(zuckerVollstaendig: Boolean, luecken: Set<Nutrient> = emptySet()) = EintragAmTag(
            montag,
            Naehrwerte(
                BigDecimal("4184"), BigDecimal("40"), BigDecimal("100"), null, vollstaendig = true, zucker = BigDecimal("20"),
                zuckerVollstaendig = zuckerVollstaendig, luecken = luecken,
            ),
        )
        val w = rechnen(werte(true), werte(false, setOf(Nutrient.PROTEIN_G)))
        val zucker = w.werte.getValue(Nutrient.SUGAR_G)
        gleich("40", zucker.proTag)
        assertTrue(zucker.untergrenze)
        assertEquals(50, zucker.abdeckung)
        assertEquals(WertStand.NUR_MENGE, zucker.stand, "Zucker hat keinen DGE-Referenzwert")
        val eiweiss = w.werte.getValue(Nutrient.PROTEIN_G)
        gleich("80", eiweiss.proTag)
        assertTrue(eiweiss.untergrenze)
        assertFalse(w.werte.getValue(Nutrient.CARBS_G).untergrenze)
        assertEquals(WertStand.UNBEKANNT, w.werte.getValue(Nutrient.FAT_G).stand)
        // Die Tagessumme rechnet genauso
        val tag = w.tage[0].summe!!
        assertEquals(listOf(false, true, false, false), listOf(tag.eiweissVollstaendig, tag.kohlenhydrateVollstaendig, tag.fettVollstaendig, tag.zuckerVollstaendig))
    }

    @Test
    fun sortierungNiedrigsteZuerstDannZuWenigDannUnbekannt() {
        val w = rechnen(
            eintrag(
                0, 1000, Nutrient.IRON_MG to "5.5", Nutrient.VITAMIN_C_MG to "11", Nutrient.CALCIUM_MG to "900", Nutrient.ZINC_MG to "1",
                luecken = setOf(Nutrient.ZINC_MG),
            ),
        )
        assertEquals(
            listOf(Nutrient.VITAMIN_C_MG, Nutrient.IRON_MG, Nutrient.CALCIUM_MG, Nutrient.ZINC_MG),
            w.mikronaehrstoffe.take(4).map { it.naehrstoff },
        )
        assertEquals(18, w.mikronaehrstoffe.size)
        assertTrue(w.mikronaehrstoffe.drop(4).all { it.stand == WertStand.UNBEKANNT })
    }

    @Test
    fun montagDerWoche() {
        assertEquals(LocalDate.of(2026, 10, 26), montagVon(LocalDate.of(2026, 11, 1)), "Sonntag, über den Monat")
        assertEquals(LocalDate.of(2026, 10, 26), montagVon(LocalDate.of(2026, 10, 26)), "der Montag selbst")
        assertEquals(LocalDate.of(2026, 12, 28), montagVon(LocalDate.of(2027, 1, 1)), "über das Jahr")
    }

    @Test
    fun wocheBeginntAmMontag() {
        assertFailsWith<IllegalArgumentException> { Wochenueberblick.berechnen(emptyList(), montag.plusDays(1), sonntag, mann) }
    }
}
