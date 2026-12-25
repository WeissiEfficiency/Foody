package de.foody.feature.heute.tagebuch

import de.foody.domain.Altersgruppe
import de.foody.domain.EintragAmTag
import de.foody.domain.Geschlecht
import de.foody.domain.Naehrwerte
import de.foody.domain.Nutrient
import de.foody.domain.NutritionResult
import de.foody.domain.Profil
import de.foody.domain.Tagesziele
import de.foody.domain.Wochenueberblick
import java.math.BigDecimal
import java.time.LocalDate

/** Montag der Beispielwoche; „heute“ ist ihr Freitag. */
internal val BEISPIEL_MONTAG: LocalDate = LocalDate.of(2026, 12, 14)
internal val BEISPIEL_FREITAG: LocalDate = BEISPIEL_MONTAG.plusDays(4)

/** Ein erfundener Eintrag: [kern] sind Eiweiß, Kohlenhydrate, Fett und Zucker. */
private fun eintrag(tag: Long, kcal: Int, kern: List<Int>, weitere: Map<Nutrient, String>, luecken: Set<Nutrient> = emptySet(), vollstaendig: Boolean = true) =
    EintragAmTag(
        BEISPIEL_MONTAG.plusDays(tag),
        Naehrwerte(
            NutritionResult.kcalToKj(BigDecimal(kcal)), BigDecimal(kern[0]), BigDecimal(kern[1]), BigDecimal(kern[2]), vollstaendig, BigDecimal(kern[3]),
            weitere = weitere.mapValues { (_, v) -> BigDecimal(v) }, luecken = luecken,
        ),
    )

/** Gekochtes mit fast allen Werten: ohne Vitamin K und Folat, Jod kennt keiner, Zink nur teilweise. */
private val GEKOCHT = mapOf(
    Nutrient.FIBER_G to "24", Nutrient.SALT_G to "6.1", Nutrient.SATURATED_FAT_G to "14", Nutrient.VITAMIN_A_UG to "620",
    Nutrient.VITAMIN_D_UG to "1.4", Nutrient.VITAMIN_E_MG to "9.2", Nutrient.THIAMIN_MG to "0.9", Nutrient.RIBOFLAVIN_MG to "0.95",
    Nutrient.NIACIN_MG to "14", Nutrient.VITAMIN_B6_MG to "1.1", Nutrient.VITAMIN_B12_UG to "2.6", Nutrient.VITAMIN_C_MG to "88",
    Nutrient.POTASSIUM_MG to "2600", Nutrient.CALCIUM_MG to "640", Nutrient.MAGNESIUM_MG to "260", Nutrient.PHOSPHORUS_MG to "980",
    Nutrient.IRON_MG to "8.4", Nutrient.ZINC_MG to "7.5",
)

/** Eine Packung kennt nur, was auf ihr steht, dazu Kalium und Calcium. */
private val PACKUNG = mapOf(
    Nutrient.FIBER_G to "3", Nutrient.SALT_G to "1.9", Nutrient.SATURATED_FAT_G to "6", Nutrient.POTASSIUM_MG to "310", Nutrient.CALCIUM_MG to "150",
)
private val SALAT = PACKUNG + mapOf(Nutrient.VITAMIN_K_UG to "95", Nutrient.FOLATE_UG to "120", Nutrient.VITAMIN_C_MG to "35")
private val ZINK = setOf(Nutrient.ZINC_MG)

/**
 * Lücken des Eintrags mit unvollständiger Energie: ein Rezept von vor Datenbank 12, dessen Makros deshalb auch nur
 * teilweise bekannt sind (Regel 43); Vitamine und Mineralstoffe hat der Nachtrag aus dem heutigen Rezept ergänzt.
 */
private val ALTES_REZEPT = ZINK + setOf(Nutrient.PROTEIN_G, Nutrient.CARBS_G, Nutrient.FAT_G)

/**
 * Beispielwoche mit allem, was vorkommt: vergleichbar (Kalium), „mind.“ (Eisen), „zu wenig Daten“ (Folat, Zink),
 * „unbekannt“ (Jod), Salz über dem Richtwert; Mittwoch ohne Einträge, Samstag und Sonntag kommen noch.
 */
internal fun beispielWoche(profil: Profil = Profil(Geschlecht.FRAU, Altersgruppe.AB_25)) = WochenueberblickZustand(
    Wochenueberblick.berechnen(
        listOf(
            eintrag(0, 1400, listOf(68, 150, 48, 32), GEKOCHT, ZINK), eintrag(0, 450, listOf(12, 60, 18, 24), PACKUNG),
            eintrag(1, 1650, listOf(75, 180, 60, 40), GEKOCHT, ZINK), eintrag(1, 520, listOf(14, 66, 21, 30), PACKUNG),
            eintrag(3, 1500, listOf(70, 160, 52, 35), GEKOCHT, ALTES_REZEPT, vollstaendig = false), eintrag(3, 300, listOf(6, 20, 22, 8), SALAT),
            eintrag(4, 620, listOf(24, 80, 20, 18), SALAT),
        ),
        BEISPIEL_MONTAG, BEISPIEL_FREITAG, profil,
    ),
    ziele = Tagesziele(2000), heute = BEISPIEL_FREITAG,
)
