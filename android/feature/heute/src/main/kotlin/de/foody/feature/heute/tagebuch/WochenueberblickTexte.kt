package de.foody.feature.heute.tagebuch

import de.foody.core.designsystem.komponenten.ganzzahlDeutsch
import de.foody.domain.AbdeckungArt
import de.foody.domain.NaehrstoffEinheit
import de.foody.domain.Nutrient
import de.foody.domain.TagArt
import de.foody.domain.UeberblickTag
import de.foody.domain.WertStand
import de.foody.domain.WochenWert
import de.foody.domain.Wochenueberblick
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Feste Texte des Wochenüberblicks (Regel 55). Kein Wort wie „Mangel“: Foody vergleicht die Zufuhr, mehr nicht. */
internal object WochenueberblickTexte {
    const val TITEL = "Wochenüberblick"
    const val TAGE = "Tage"
    const val DURCHSCHNITT = "Durchschnitt"
    const val MIKROS = "Vitamine und Mineralstoffe"
    const val WEITERE = "Weitere"
    const val VERGLEICH = "Menge pro Tag, verglichen mit dem Referenzwert"
    const val NUR_MENGEN = "Menge pro Tag"
    const val WEITERE_VERGLEICH = "Menge pro Tag, Ballaststoffe und Salz mit Richtwert"
    const val HOECHSTWERT_STRICH = "Strich im Balken: Höchstwert für Salz"
    const val KEINE_MIKROS = "Zu keinem Eintrag dieser Woche sind Vitamine oder Mineralstoffe bekannt. Frei eingetragene Werte " +
        "enthalten keine; mit Lebensmitteln aus der Suche oder Rezepten stehen sie hier."
    const val OHNE_PROFIL = "Für den Vergleich mit den Referenzwerten fehlen Geschlecht und Alter. Bis dahin stehen hier nur Mengen."
    const val ZUM_PROFIL = "In den Einstellungen angeben"
    const val QUELLE = "Referenzwerte: DGE/ÖGE 2025. Verglichen werden nur die eingetragenen Lebensmittel, das ist keine Diagnose. " +
        "Vitamin D bildet der Körper auch in der Haut."
    const val QUELLE_OHNE_PROFIL = "Gezählt werden nur die eingetragenen Lebensmittel, das ist keine Diagnose."
    const val LEER_TITEL = "Keine Einträge in dieser Woche"
    const val LEER_TEXT = "Sobald du etwas einträgst, steht hier der Durchschnitt mit Vitaminen und Mineralstoffen."
    const val UNBEKANNT = "unbekannt"
    const val ZU_WENIG_DATEN = "zu wenig Daten"
}

private val TAG = DateTimeFormatter.ofPattern("d.", Locale.GERMAN)
private val TAG_MONAT = DateTimeFormatter.ofPattern("d. MMMM", Locale.GERMAN)
private val TAG_MONAT_JAHR = DateTimeFormatter.ofPattern("d. MMMM yyyy", Locale.GERMAN)
private val TAG_GESPROCHEN = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)

/** „14.–20. Dezember 2026“, über den Monat „30. November – 6. Dezember 2026“, über das Jahr mit beiden Jahren. */
internal fun wochenZeitraum(montag: LocalDate): String {
    val sonntag = montag.plusDays(6)
    val ende = TAG_MONAT_JAHR.format(sonntag)
    return when {
        montag.month == sonntag.month -> "${TAG.format(montag)}–$ende"
        montag.year == sonntag.year -> "${TAG_MONAT.format(montag)} – $ende"
        else -> "${TAG_MONAT_JAHR.format(montag)} – $ende"
    }
}

/** „Ø über 5 Tage mit Einträgen“; [mitHeute]: Der noch laufende Tag ist einer davon. */
internal fun schnittText(tage: Int, mitHeute: Boolean): String =
    "Ø über $tage ${if (tage == 1) "Tag" else "Tage"} mit Einträgen" + if (mitHeute) ", heute mitgezählt" else ""

/** Was unter „Weitere“ steht: mit Vergleich, welche Werte einen Richtwert haben und was der Strich beim Salz heißt. */
internal fun weitereUntertitel(w: Wochenueberblick): String = when {
    !w.verglichen -> WochenueberblickTexte.NUR_MENGEN
    w.werte[Nutrient.SALT_G]?.prozent == null -> WochenueberblickTexte.WEITERE_VERGLEICH
    else -> "${WochenueberblickTexte.WEITERE_VERGLEICH}\n${WochenueberblickTexte.HOECHSTWERT_STRICH}"
}

/** Name eines Nährstoffs im Überblick. */
internal fun Nutrient.ueberblickName(): String = when (this) {
    Nutrient.ENERGY_KJ -> "Energie"
    Nutrient.PROTEIN_G -> "Eiweiß"
    Nutrient.CARBS_G -> "Kohlenhydrate"
    Nutrient.FAT_G -> "Fett"
    Nutrient.FIBER_G -> "Ballaststoffe"
    Nutrient.SUGAR_G -> "Zucker"
    Nutrient.SALT_G -> "Salz"
    Nutrient.SATURATED_FAT_G -> "Gesättigte Fettsäuren"
    Nutrient.ALCOHOL_G -> "Alkohol"
    Nutrient.SODIUM_MG -> "Natrium"
    Nutrient.VITAMIN_A_UG -> "Vitamin A"
    Nutrient.VITAMIN_D_UG -> "Vitamin D"
    Nutrient.VITAMIN_E_MG -> "Vitamin E"
    Nutrient.VITAMIN_K_UG -> "Vitamin K"
    Nutrient.THIAMIN_MG -> "Vitamin B1"
    Nutrient.RIBOFLAVIN_MG -> "Vitamin B2"
    Nutrient.NIACIN_MG -> "Niacin"
    Nutrient.VITAMIN_B6_MG -> "Vitamin B6"
    Nutrient.FOLATE_UG -> "Folat"
    Nutrient.VITAMIN_B12_UG -> "Vitamin B12"
    Nutrient.VITAMIN_C_MG -> "Vitamin C"
    Nutrient.POTASSIUM_MG -> "Kalium"
    Nutrient.CALCIUM_MG -> "Calcium"
    Nutrient.MAGNESIUM_MG -> "Magnesium"
    Nutrient.PHOSPHORUS_MG -> "Phosphor"
    Nutrient.IRON_MG -> "Eisen"
    Nutrient.ZINC_MG -> "Zink"
    Nutrient.IODINE_UG -> "Jod"
}

private val ZWANZIG = BigDecimal(20)

/**
 * Zahl mit so vielen Stellen, wie sie etwas sagt: ab 20 ganz („1.240“), ab 1 mit einer („5,3“), darunter mit zwei
 * („0,85“) Nachkommastellen, ohne überflüssige Nullen. Eine Untergrenze rundet ab, damit „mind.“ stimmt.
 *
 * Mehr als 0 steht nie als „0“ da: Ein Kleinstwert ist „unter 0,01“, als Untergrenze (die nicht „mind. unter“ heißen
 * kann) zeigt er seine erste Stelle, „0,004“. Liegt der Wert über der Grenze [ueber], bekommt er so viele Stellen, dass man es
 * sieht: „6,04“ statt „6“ bei höchstens 6.
 */
internal fun mengenZahl(wert: BigDecimal, untergrenze: Boolean, ueber: BigDecimal? = null): String {
    val stellen = if (wert >= ZWANZIG) 0 else if (wert >= BigDecimal.ONE) 1 else 2
    val rundung = if (untergrenze) RoundingMode.DOWN else RoundingMode.HALF_UP
    val grenze = ueber ?: BigDecimal.ZERO
    val gerundet = wert.setScale(stellen, rundung)
    if (wert <= grenze || gerundet > grenze) return zahlText(gerundet)
    if (ueber == null && !untergrenze) return "unter ${zahlText(BigDecimal.ONE.movePointLeft(stellen))}"
    // Mit allen Stellen des Werts ist der Unterschied sicher zu sehen
    return zahlText((stellen + 1..wert.scale()).asSequence().map { wert.setScale(it, rundung) }.first { it > grenze })
}

private fun zahlText(z: BigDecimal): String = String.format(Locale.GERMAN, "%,.${z.stripTrailingZeros().scale().coerceAtLeast(0)}f", z)

private fun NaehrstoffEinheit.kurz(): String = when (this) {
    NaehrstoffEinheit.KJ -> "kJ"
    NaehrstoffEinheit.G -> "g"
    NaehrstoffEinheit.MG -> "mg"
    NaehrstoffEinheit.UG -> "µg"
}

private fun NaehrstoffEinheit.gesprochen(): String = when (this) {
    NaehrstoffEinheit.KJ -> "Kilojoule"
    NaehrstoffEinheit.G -> "Gramm"
    NaehrstoffEinheit.MG -> "Milligramm"
    NaehrstoffEinheit.UG -> "Mikrogramm"
}

private fun mind(untergrenze: Boolean) = if (untergrenze) "mind. " else ""

private fun mindestens(untergrenze: Boolean) = if (untergrenze) "mindestens " else ""

/** Die Zahl der Menge pro Tag; über dem Höchstwert so genau, dass man es sieht. */
private fun WochenWert.mengeZahl(menge: BigDecimal): String =
    mengenZahl(menge, untergrenze, referenz?.menge?.takeIf { stand == WertStand.UEBER_HOECHSTWERT })

/** Menge pro Tag („mind. 5,3 mg“), ohne bekannten Wert „unbekannt“, nie 0. */
internal fun WochenWert.mengeText(): String =
    proTag?.let { "${mind(untergrenze)}${mengeZahl(it)} ${naehrstoff.einheit.kurz()}" } ?: WochenueberblickTexte.UNBEKANNT

/**
 * Die Prozentzahl mit [mind] („mind. “ oder „mindestens “) davor, wenn sie eine Untergrenze ist; `null` ohne Vergleich.
 * Knapp über dem Höchstwert „über 100“, nie „100“; ein Kleinstwert ist „unter 1“ bzw. „mind. 0,4“, nie „0“.
 */
private fun WochenWert.prozentZahl(mind: String): String? {
    val p = prozent ?: return null
    val menge = requireNotNull(proTag)
    return when {
        stand == WertStand.UEBER_HOECHSTWERT && p <= 100 -> "über 100"
        p > 0 || menge.signum() == 0 -> mind + ganzzahlDeutsch(p)
        !untergrenze -> "unter 1"
        else -> mind + mengenZahl(menge.movePointRight(2).divide(requireNotNull(referenz).menge, MathContext.DECIMAL64), untergrenze = true)
    }
}

/** „mind. 48 %“; `null` ohne Vergleich. */
internal fun WochenWert.prozentText(): String? = prozentZahl(mind(untergrenze))?.let { "$it %" }

private fun WochenWert.grenze(einheit: String): String = "${mengenZahl(requireNotNull(referenz).menge, false)} $einheit"

/** Was der Stand außer Menge und Prozent sagt; [einheit] geschrieben oder gesprochen. */
private fun WochenWert.standText(einheit: String): String? = when (stand) {
    WertStand.UNBEKANNT, WertStand.NUR_MENGE -> null
    WertStand.ZU_WENIG_DATEN -> WochenueberblickTexte.ZU_WENIG_DATEN
    WertStand.VERGLEICH -> if (naehrstoff == Nutrient.FIBER_G) "Richtwert: mindestens ${grenze(einheit)}" else null
    WertStand.IM_RAHMEN -> "im Rahmen, höchstens ${grenze(einheit)}"
    WertStand.HOECHSTWERT_OFFEN -> "höchstens ${grenze(einheit)}, wegen Lücken nicht sicher eingehalten"
    WertStand.UEBER_HOECHSTWERT -> "über dem Richtwert von höchstens ${grenze(einheit)}"
}

/**
 * „ganz bekannt für 82 % der kcal“, nur wenn etwas fehlt; ohne jeden Wert steht schon „unbekannt“ da. Fehlt bei einem
 * Eintrag Energie, ist es der Anteil an „der bekannten kcal“.
 */
private fun WochenWert.abdeckungText(prozentZeichen: String): String? {
    val kcal = if (energieVollstaendig) "der kcal" else "der bekannten kcal"
    return when (abdeckungArt) {
        AbdeckungArt.GANZ, AbdeckungArt.KEINE -> null
        AbdeckungArt.NUR_TEILWEISE, AbdeckungArt.OFFEN -> "nur teilweise bekannt"
        AbdeckungArt.UNTER_EINEM_PROZENT -> "ganz bekannt für weniger als 1 $prozentZeichen $kcal"
        AbdeckungArt.ANTEIL -> "ganz bekannt für $abdeckung $prozentZeichen $kcal"
    }
}

/** Die kleine Zeile unter einem Nährstoff; `null`, wenn es nichts zu sagen gibt. */
internal fun WochenWert.hinweisText(): String? =
    listOfNotNull(standText(naehrstoff.einheit.kurz()), abdeckungText("%")).joinToString(" · ").ifEmpty { null }

/** Der Nährstoff als ein Satz für den Bildschirmleser. */
internal fun WochenWert.satz(): String {
    val einheit = naehrstoff.einheit.gesprochen()
    val menge = proTag?.let { "${mindestens(untergrenze)}${mengeZahl(it)} $einheit pro Tag" } ?: WochenueberblickTexte.UNBEKANNT
    val bezug = if (referenz?.art?.hoechstens == true) "Höchstwerts" else "Referenzwerts"
    val anteil = prozentZahl(mindestens(untergrenze))?.let { "$it Prozent des $bezug" }
    return "${naehrstoff.ueberblickName()}: " + listOfNotNull(menge, anteil, standText(einheit), abdeckungText("Prozent")).joinToString(", ")
}

/** Durchschnitt der Energie: „mind. 1.850 kcal“ bzw. „unbekannt“. */
internal fun kcalSchnittText(kcal: Int?, untergrenze: Boolean): String =
    kcal?.let { "${mind(untergrenze)}${ganzzahlDeutsch(it)} kcal" } ?: WochenueberblickTexte.UNBEKANNT

/** Die Energie des Durchschnitts als ein Satz für den Bildschirmleser. */
internal fun kcalSchnittSatz(kcal: Int?, untergrenze: Boolean, ziel: Int?): String {
    val menge = kcal?.let { "${mindestens(untergrenze)}${ganzzahlDeutsch(it)} kcal pro Tag" } ?: WochenueberblickTexte.UNBEKANNT
    return "Energie: $menge" + ziel?.let { ", Tagesziel ${ganzzahlDeutsch(it)} kcal" }.orEmpty()
}

/** Was rechts neben dem Tag steht: kcal („mind.“ bei Lücken), „unbekannt“, „keine Einträge“ oder „kommt noch“. */
internal fun UeberblickTag.standText(): String = when (art) {
    TagArt.KUENFTIG -> "kommt noch"
    TagArt.KEINE_EINTRAEGE -> "keine Einträge"
    TagArt.EINTRAEGE -> kcalSchnittText(kcal, summe?.vollstaendig == false)
}

/** Der Tag als ein Satz für den Bildschirmleser; am heutigen beginnt er mit „Heute“. */
internal fun UeberblickTag.satz(ziel: Int?, heute: LocalDate): String {
    val stand = when {
        art != TagArt.EINTRAEGE -> standText()
        kcal == null -> "Energie unbekannt"
        else -> "${mindestens(summe?.vollstaendig == false)}${ganzzahlDeutsch(requireNotNull(kcal))} kcal" +
            ziel?.let { " von ${ganzzahlDeutsch(it)} kcal Tagesziel" }.orEmpty()
    }
    return "${if (datum == heute) "Heute, " else ""}${TAG_GESPROCHEN.format(datum)}: $stand"
}
