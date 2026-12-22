package de.foody.feature.heute.tagebuch

import de.foody.core.designsystem.komponenten.ganzzahlDeutsch
import de.foody.domain.NaehrstoffEinheit
import de.foody.domain.Nutrient
import de.foody.domain.TagArt
import de.foody.domain.UeberblickTag
import de.foody.domain.WertStand
import de.foody.domain.WochenWert
import java.math.BigDecimal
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

/** „Ø über 5 Tage mit Einträgen“. */
internal fun schnittText(tage: Int): String = "Ø über $tage ${if (tage == 1) "Tag" else "Tage"} mit Einträgen"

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
 */
internal fun mengenZahl(wert: BigDecimal, untergrenze: Boolean): String {
    val stellen = if (wert >= ZWANZIG) 0 else if (wert >= BigDecimal.ONE) 1 else 2
    val gerundet = wert.setScale(stellen, if (untergrenze) RoundingMode.DOWN else RoundingMode.HALF_UP)
    return String.format(Locale.GERMAN, "%,.${gerundet.stripTrailingZeros().scale().coerceAtLeast(0)}f", gerundet)
}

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

/** Menge pro Tag („mind. 5,3 mg“), ohne bekannten Wert „unbekannt“, nie 0. */
internal fun WochenWert.mengeText(): String =
    proTag?.let { "${mind(untergrenze)}${mengenZahl(it, untergrenze)} ${naehrstoff.einheit.kurz()}" } ?: WochenueberblickTexte.UNBEKANNT

/** „mind. 48 %“; `null` ohne Vergleich. */
internal fun WochenWert.prozentText(): String? = prozent?.let { "${mind(untergrenze)}${ganzzahlDeutsch(it)} %" }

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

/** „bekannt für 82 % der kcal“, nur wenn etwas fehlt; ohne jeden Wert steht schon „unbekannt“ da. */
private fun WochenWert.abdeckungText(prozentZeichen: String): String? = when {
    stand == WertStand.UNBEKANNT || !untergrenze -> null
    abdeckung == null -> "nur teilweise bekannt"
    abdeckung == 0 -> "bekannt für weniger als 1 $prozentZeichen der kcal"
    else -> "bekannt für $abdeckung $prozentZeichen der kcal"
}

/** Die kleine Zeile unter einem Nährstoff; `null`, wenn es nichts zu sagen gibt. */
internal fun WochenWert.hinweisText(): String? =
    listOfNotNull(standText(naehrstoff.einheit.kurz()), abdeckungText("%")).joinToString(" · ").ifEmpty { null }

/** Der Nährstoff als ein Satz für den Bildschirmleser. */
internal fun WochenWert.satz(): String {
    val einheit = naehrstoff.einheit.gesprochen()
    val menge = proTag?.let { "${mindestens(untergrenze)}${mengenZahl(it, untergrenze)} $einheit pro Tag" } ?: WochenueberblickTexte.UNBEKANNT
    val bezug = if (referenz?.art?.hoechstens == true) "Höchstwerts" else "Referenzwerts"
    val anteil = prozent?.let { "${mindestens(untergrenze)}${ganzzahlDeutsch(it)} Prozent des $bezug" }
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

/** Der Tag als ein Satz für den Bildschirmleser. */
internal fun UeberblickTag.satz(ziel: Int?): String {
    val stand = when {
        art != TagArt.EINTRAEGE -> standText()
        kcal == null -> "Energie unbekannt"
        else -> "${mindestens(summe?.vollstaendig == false)}${ganzzahlDeutsch(requireNotNull(kcal))} kcal" +
            ziel?.let { " von ${ganzzahlDeutsch(it)} kcal Tagesziel" }.orEmpty()
    }
    return "${TAG_GESPROCHEN.format(datum)}: $stand"
}
