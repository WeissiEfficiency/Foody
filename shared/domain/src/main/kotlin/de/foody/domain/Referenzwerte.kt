package de.foody.domain

import java.math.BigDecimal

/** Geschlecht für die Referenzwerte (Regel 54); fehlt es, gibt es keine Referenzwerte. */
enum class Geschlecht { MANN, FRAU }

/**
 * Altersgruppe der DGE für Erwachsene (Regel 54): [AB_19] = 19 bis 24, [AB_25] = 25 bis 50, [AB_51] = 51 bis 64,
 * [AB_65] = ab 65 Jahren.
 */
enum class Altersgruppe { AB_19, AB_25, AB_51, AB_65 }

/**
 * Was Foody für die Referenzwerte wissen muss (ADR 0029): beides wählbar, beides darf fehlen („Keine Angabe“).
 * Synchronisiert zwischen den Geräten.
 */
data class Profil(val geschlecht: Geschlecht? = null, val altersgruppe: Altersgruppe? = null) {
    /** Erst mit Geschlecht und Altersgruppe gibt es Referenzwerte. */
    val vollstaendig: Boolean get() = geschlecht != null && altersgruppe != null
}

/** Art eines Referenzwerts, wie die DGE sie nennt. */
enum class ReferenzArt(
    /** `true`: Der Wert ist eine Obergrenze, mehr ist nicht besser; sonst soll die Zufuhr ihn erreichen. */
    val hoechstens: Boolean,
) {
    /** Empfohlene Zufuhr: deckt den Bedarf fast aller gesunden Menschen. */
    EMPFEHLUNG(false),

    /** Schätzwert: Der Bedarf ist nicht genau bekannt; die Menge gilt als angemessen. */
    SCHAETZWERT(false),

    /** Richtwert, gemeint als „mindestens“ (Ballaststoffe). */
    RICHTWERT(false),

    /** Orientierungswert, gemeint als „höchstens“ (Salz). */
    HOECHSTENS(true),
}

/** Ein Referenzwert je Tag: [menge] in der Einheit von [naehrstoff] (`Nutrient.einheit`). */
data class Referenzwert(val naehrstoff: Nutrient, val menge: BigDecimal, val art: ReferenzArt)

/**
 * DGE/ÖGE-Referenzwerte für Erwachsene (Regel 54, ADR 0029): „Referenzwerte für die Nährstoffzufuhr“, 3. Auflage 2025,
 * gelesen auf dge.de am 22.12.2026. Fest eingebaut je [Geschlecht] und [Altersgruppe]; Schwangere, Stillende und
 * Kinder kennt Foody nicht. Der Stand der Ableitung steht je Nährstoff.
 *
 * **Natrium** bekommt keinen Wert: Die DGE nennt nur einen Schätzwert (1.500 mg, Stand 2016), und mehr ist nicht
 * besser. Stattdessen steht **Salz** mit dem Orientierungswert der DGE von höchstens 6 g am Tag in der Tabelle
 * (Art [ReferenzArt.HOECHSTENS]).
 */
object Referenzwerte {
    /** Quelle, wie die App sie nennt. */
    const val QUELLE = "DGE/ÖGE, Referenzwerte für die Nährstoffzufuhr, 3. Auflage 2025"

    /**
     * Eine Zeile der Tabelle: je Geschlecht vier Werte in der Reihenfolge von [Altersgruppe] (19, 25, 51, 65).
     * Ein einzelner Wert gilt für alle vier Gruppen.
     */
    private class Zeile(val naehrstoff: Nutrient, val art: ReferenzArt, maenner: List<String>, frauen: List<String>) {
        val maenner = vier(maenner)
        val frauen = vier(frauen)

        private fun vier(werte: List<String>): List<BigDecimal> {
            val alle = if (werte.size == 1) List(4) { werte.single() } else werte
            require(alle.size == Altersgruppe.entries.size) { "$naehrstoff: vier Werte je Geschlecht" }
            return alle.map(::BigDecimal)
        }
    }

    private val E = ReferenzArt.EMPFEHLUNG
    private val S = ReferenzArt.SCHAETZWERT

    private val tabelle: List<Zeile> = listOf(
        // Vitamin A als Retinol-Aktivitäts-Äquivalent, Stand 2020.
        Zeile(Nutrient.VITAMIN_A_UG, E, listOf("850", "850", "850", "800"), listOf("700")),

        // Vitamin D, Stand 2012: gilt bei fehlender Bildung in der Haut; die Ernährung allein deckt ihn nicht.
        Zeile(Nutrient.VITAMIN_D_UG, S, listOf("20"), listOf("20")),

        // Vitamin E, Stand 2024: Die DGE nennt 8 mg RRR-α-Tocopherol. Die Werte im BLS sind α-Tocopherol-Äquivalente;
        // der Vergleich ist deshalb eine Näherung.
        Zeile(Nutrient.VITAMIN_E_MG, S, listOf("8"), listOf("8")),

        // Vitamin K, Stand 2000.
        Zeile(Nutrient.VITAMIN_K_UG, S, listOf("70", "70", "80", "80"), listOf("60", "60", "65", "65")),

        // Thiamin (B1), Stand 2015: aus dem Energiebedarf abgeleitet (Richtwerte für die Energiezufuhr).
        Zeile(Nutrient.THIAMIN_MG, E, listOf("1.3", "1.2", "1.2", "1.1"), listOf("1.0")),

        // Riboflavin (B2), Stand 2015: aus dem Energiebedarf abgeleitet.
        Zeile(Nutrient.RIBOFLAVIN_MG, E, listOf("1.4", "1.4", "1.3", "1.3"), listOf("1.1", "1.1", "1.0", "1.0")),

        // Niacin als Niacin-Äquivalent, Stand 2015: an den Energiebedarf gekoppelt.
        Zeile(Nutrient.NIACIN_MG, E, listOf("16", "15", "15", "14"), listOf("13", "12", "11", "11")),

        // Vitamin B6, Stand 2019.
        Zeile(Nutrient.VITAMIN_B6_MG, E, listOf("1.6"), listOf("1.4")),

        // Folat als Folat-Äquivalent, Stand 2015.
        Zeile(Nutrient.FOLATE_UG, E, listOf("300"), listOf("300")),

        // Vitamin B12, Stand 2018.
        Zeile(Nutrient.VITAMIN_B12_UG, S, listOf("4"), listOf("4")),

        // Vitamin C, Stand 2015 (für Nichtraucher).
        Zeile(Nutrient.VITAMIN_C_MG, E, listOf("110"), listOf("95")),

        // Kalium, Stand 2016.
        Zeile(Nutrient.POTASSIUM_MG, S, listOf("4000"), listOf("4000")),

        // Calcium, Stand 2013.
        Zeile(Nutrient.CALCIUM_MG, E, listOf("1000"), listOf("1000")),

        // Magnesium, Stand 2021.
        Zeile(Nutrient.MAGNESIUM_MG, S, listOf("350"), listOf("300")),

        // Phosphor, Stand 2022.
        Zeile(Nutrient.PHOSPHORUS_MG, S, listOf("550"), listOf("550")),

        // Eisen, Stand 2023. Frauen von 25 bis 64 nennt die DGE prämenopausal 16 mg, postmenopausal 14 mg. Foody kennt
        // den Unterschied nicht und nimmt 16: Ein zu niedriger Wert ließe einen Mangel bei menstruierenden Frauen
        // übersehen, ein zu hoher zeigt nach den Wechseljahren höchstens eine Lücke, die keine ist. Ab 65 gilt 14.
        Zeile(Nutrient.IRON_MG, E, listOf("11"), listOf("16", "16", "16", "14")),

        // Zink, Stand 2019: bei mittlerer Phytatzufuhr (660 mg am Tag); bei niedriger 11/7, bei hoher 16/10 mg.
        Zeile(Nutrient.ZINC_MG, E, listOf("14"), listOf("8")),

        // Jod, Stand 2025.
        Zeile(Nutrient.IODINE_UG, E, listOf("150"), listOf("150")),

        // Ballaststoffe, Richtwert „mindestens 30 g“, Stand 2021.
        Zeile(Nutrient.FIBER_G, ReferenzArt.RICHTWERT, listOf("30"), listOf("30")),

        // Salz: Orientierungswert der DGE von höchstens 6 g am Tag (nicht Teil der Referenzwert-Tabellen; dort steht nur
        // der Schätzwert für Natrium).
        Zeile(Nutrient.SALT_G, ReferenzArt.HOECHSTENS, listOf("6"), listOf("6")),
    )

    /** Alle Nährstoffe mit Referenzwert, in der Reihenfolge der Tabelle. */
    val NAEHRSTOFFE: List<Nutrient> = tabelle.map { it.naehrstoff }

    /** Die Referenzwerte je Nährstoff für [profil]; `null` ohne Geschlecht oder ohne Altersgruppe. */
    fun fuer(profil: Profil): Map<Nutrient, Referenzwert>? {
        val geschlecht = profil.geschlecht ?: return null
        val gruppe = profil.altersgruppe ?: return null
        return tabelle.associate { z ->
            val spalte = if (geschlecht == Geschlecht.MANN) z.maenner else z.frauen
            z.naehrstoff to Referenzwert(z.naehrstoff, spalte[gruppe.ordinal], z.art)
        }
    }
}
