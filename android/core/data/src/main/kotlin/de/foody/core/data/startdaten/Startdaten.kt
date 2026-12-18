package de.foody.core.data.startdaten

import de.foody.core.data.db.ZutatEntity
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.NutrientBasis
import java.math.BigDecimal

/**
 * Kuratierter Startdatensatz generischer Lebensmittel – bis Version 8 1:1 aus der v1 (`SeedData`), damit IDs und Werte
 * auf beiden Seiten gleich sind. Die meisten Zeilen sind gerundete Näherungswerte je 100 g/100 ml (Quelle [QUELLE]); die
 * Zeilen von Version 8 stammen aus amtlichen Datenbanken und nennen ihre Quelle selbst. Version 9 ergänzt Brot und
 * Gebäck, weitere Zutaten der Rezepte sowie Dichten und Stückgewichte bestehender Zeilen; Version 10 die Zutaten der
 * Rezepte, die danach noch fehlten. Version 11 (V14): Ei ohne Schale, Banane und Haferflocken nach BLS 4.0, die
 * BLS-Quellen mit ihrem Namen im BLS 4.0.
 */
object Startdaten {
    const val QUELLE = NaehrwertHerkunft.STARTDATEN_TEXT

    /** Bei Erweiterung erhöhen: neue Zeilen kommen dann auch in bestehende Installationen. */
    const val VERSION = 11

    /**
     * Frühere Quellen umbenannter Quellangaben (v11: Namen wie im BLS 4.0, Werte gleich). Trägt eine Startzutat noch
     * die frühere Quelle, hat niemand ihre Werte geändert: Sie bekommt die neue.
     */
    private val FRUEHERE_QUELLEN: Map<String, String> = mapOf(
        "seed-salz-pfeffer" to "BLS 4.0 (MRI): Speisesalz",
        "seed-fett" to "BLS 4.0 (MRI): Pflanzenfett/Frittierfett",
        "seed-wasabi" to "BLS 4.0 (MRI): Wasabi-Paste",
        "seed-gelatine" to "BLS 4.0 (MRI): Speisegelatine",
        "seed-kuchenglasur" to "BLS 4.0 (MRI): Schokoladenfettglasur",
        "seed-croutons" to "BLS 4.0 (MRI): Weißbrotwürfel geröstet (Croutons)",
        "seed-eierspaetzle" to "BLS 4.0 (MRI): Eier-Frischteigwaren Spätzle, roh",
        "seed-mangochutney" to "BLS 4.0 (MRI): Frucht-Chutney",
        "seed-mixed-pickles" to "BLS 4.0 (MRI): Mixed Pickles, abgetropft",
        "seed-sojabohnen" to "BLS 4.0 (MRI): Sojabohne unreif (Edamame), roh",
        "seed-mungosprossen" to "BLS 4.0 (MRI): Mungbohnensprossen, roh",
        "seed-weisse-ruebe" to "BLS 4.0 (MRI): Weiße Rübe/Wasserrübe, roh",
    )

    /** Frühere Stückgewichte (v11: Ei ohne Schale statt mit). Ein unverändertes bekommt das neue. */
    private val FRUEHERE_STUECKGEWICHTE: Map<String, BigDecimal> = mapOf("seed-ei" to BigDecimal("60"))

    /** Quellen, unter denen die Startzutat [id] noch ihre Startwerte hat: [QUELLE] und ihre frühere ([FRUEHERE_QUELLEN]). */
    internal fun startquellen(id: String): Set<String> = setOfNotNull(QUELLE, FRUEHERE_QUELLEN[id])

    /** Ist [gramm] das frühere Stückgewicht der Startzutat [id] ([FRUEHERE_STUECKGEWICHTE])? */
    internal fun fruehesStueckgewicht(id: String, gramm: BigDecimal?): Boolean =
        gramm != null && FRUEHERE_STUECKGEWICHTE[id]?.compareTo(gramm) == 0

    private data class Zeile(
        val id: String, val name: String, val category: String,
        val kj: String?, val p: String?, val c: String?, val f: String?, val fib: String?, val sug: String?, val salt: String?,
        val basis: NutrientBasis = NutrientBasis.PER_100_G, val density: String? = null, val piece: String? = null,
        /** Herkunft der Werte; ohne Angabe [QUELLE]. */
        val src: String? = null,
    )

    private val zeilen = listOf(
        Zeile("seed-reis", "Reis (roh)", "Trockenwaren", "1500", "7", "78", "0.6", "1.3", "0.1", "0", density = "0.8"),
        Zeile("seed-nudeln", "Nudeln (roh)", "Trockenwaren", "1500", "12", "72", "1.5", "3", "3", "0"),
        // v7: Dichten für Löffelmaße (1 EL Mehl ≈ 8 g, 1 TL Zucker ≈ 4 g, 1 TL Salz ≈ 6 g)
        Zeile("seed-mehl", "Weizenmehl", "Trockenwaren", "1450", "10", "72", "1", "4", "0.7", "0", density = "0.55"),
        Zeile("seed-zucker", "Zucker", "Trockenwaren", "1700", "0", "100", "0", "0", "100", "0", density = "0.85"),
        Zeile("seed-milch", "Milch 3,5 %", "Kühlregal", "270", "3.4", "4.8", "3.5", "0", "4.8", "0.1", NutrientBasis.PER_100_ML, density = "1.03"),
        Zeile("seed-butter", "Butter", "Kühlregal", "3050", "0.7", "0.6", "83", "0", "0.6", "0", density = "0.9"),
        // v11: Stück = Ei Größe M ohne Schale (≈ 88 % von 59 g); vorher 60 g mit Schale
        Zeile("seed-ei", "Ei", "Kühlregal", "580", "13", "0.7", "10", "0", "0.7", "0.3", piece = "52"),
        Zeile("seed-zwiebel", "Zwiebel", "Obst & Gemüse", "170", "1.2", "8", "0.1", "1.8", "4", "0", density = "0.6", piece = "80"),
        Zeile("seed-knoblauch", "Knoblauch", "Obst & Gemüse", "600", "6", "28", "0.1", "2", "1", "0", density = "0.6", piece = "4"),
        Zeile("seed-tomate", "Tomate", "Obst & Gemüse", "80", "0.9", "3", "0.2", "1.2", "2.6", "0", density = "1.0", piece = "100"),
        Zeile("seed-dosentomate", "Dosentomaten", "Konserven", "90", "1.2", "3.5", "0.2", "1", "3", "0.1", density = "1.03"),
        Zeile("seed-tomatenmark", "Tomatenmark", "Konserven", "350", "4.5", "14", "0.5", "4", "12", "0.2", density = "1.1", piece = "200"),
        Zeile("seed-kartoffel", "Kartoffel", "Obst & Gemüse", "320", "2", "16", "0.1", "2", "0.8", "0", piece = "150"),
        Zeile("seed-karotte", "Karotte", "Obst & Gemüse", "150", "0.9", "7", "0.2", "3", "4.7", "0.1", piece = "80"),
        Zeile("seed-paprika", "Paprika", "Obst & Gemüse", "120", "1", "5", "0.3", "2", "4", "0", piece = "150"),
        Zeile("seed-haehnchen", "Hähnchenbrust", "Fleisch & Fisch", "450", "23", "0", "1.5", "0", "0", "0.2", piece = "150"),
        Zeile("seed-hackfleisch", "Rinderhack", "Fleisch & Fisch", "1000", "20", "0", "17", "0", "0", "0.2"),
        // v3: 3.700 kJ gelten je 100 g (nicht je 100 ml) – Basis korrigiert, die Dichte rechnet ml um
        Zeile("seed-olivenoel", "Olivenöl", "Öle & Gewürze", "3700", "0", "0", "100", "0", "0", "0", density = "0.91"),
        Zeile("seed-salz", "Salz", "Öle & Gewürze", "0", "0", "0", "0", "0", "0", "100", density = "1.2"),
        // v4: Werte ergänzt (schwarzer Pfeffer); 1 TL gemahlen ≈ 2,3 g
        Zeile("seed-pfeffer", "Pfeffer", "Öle & Gewürze", "1150", "10", "39", "3.3", "25", "0.6", "0", density = "0.46", piece = "0.05"),
        Zeile("seed-kokosmilch", "Kokosmilch", "Konserven", "800", "2", "3", "19", "0", "2", "0", NutrientBasis.PER_100_ML, density = "1.0"),
        Zeile("seed-currypaste", "Currypaste", "Öle & Gewürze", "540", "3", "10", "8", "3", "5", "6", density = "1.1"),
        Zeile("seed-kaese", "Gouda", "Kühlregal", "1500", "25", "0", "29", "0", "0", "2", density = "0.4", piece = "25"),
        // Version 2: häufige Zutaten aus importierten Rezepten (Zielnamen von IngredientCatalog)
        Zeile("seed-pflanzenoel", "Pflanzenöl", "Öle & Gewürze", "3700", "0", "0", "100", "0", "0", "0", density = "0.92"),
        Zeile("seed-wasser", "Wasser", "Getränke", "0", "0", "0", "0", "0", "0", "0", NutrientBasis.PER_100_ML, density = "1.0"),
        Zeile("seed-gemuesebruehe", "Gemüsebrühe", "Öle & Gewürze", "25", "0.2", "0.6", "0.2", "0", "0.3", "0.9", NutrientBasis.PER_100_ML, density = "1.0"),
        // v6: Fleischbrühen getrennt von Gemüsebrühe – gleiche Werte, aber nicht vegetarisch
        Zeile("seed-fleischbruehe", "Fleischbrühe", "Öle & Gewürze", "25", "0.2", "0.6", "0.2", "0", "0.3", "0.9", NutrientBasis.PER_100_ML, density = "1.0"),
        Zeile("seed-fleischbruehpulver", "Fleischbrühepulver", "Öle & Gewürze", "930", "8", "25", "10", "0", "10", "50", density = "0.8"),
        // v4: Stück = Becher (200 g)
        Zeile("seed-sahne", "Sahne", "Kühlregal", "1210", "2.4", "3.2", "30", "0", "3.2", "0.1", density = "1.0", piece = "200"),
        Zeile("seed-hack-gemischt", "Hackfleisch, gemischt", "Fleisch & Fisch", "1090", "18", "0", "21", "0", "0", "0.2"),
        Zeile("seed-eigelb", "Eigelb", "Kühlregal", "1450", "16", "0.3", "32", "0", "0.3", "0.1", piece = "18"),
        // v4: Stück = Bund (≈ 30 g)
        Zeile("seed-petersilie", "Petersilie", "Obst & Gemüse", "210", "4", "6", "0.4", "4", "1", "0.1", density = "0.25", piece = "30"),
        Zeile("seed-senf", "Senf", "Öle & Gewürze", "370", "6", "5", "4.5", "2", "3", "2.7", density = "1.1"),
        Zeile("seed-vanillezucker", "Vanillezucker", "Trockenwaren", "1680", "0", "99", "0", "0", "99", "0", density = "0.85", piece = "8"),
        Zeile("seed-paprikapulver", "Paprikapulver", "Öle & Gewürze", "1200", "14", "19", "13", "35", "10", "0.1", density = "0.45"),
        // Version 4: häufigste Zutaten der importierten Rezepte ohne Nährwerte. Stückgewicht = übliche Einheit
        // im Rezept (Kräuter: Zweig, Milchprodukte: Becher, Hefe: Würfel, Lauch: Stange, Mozzarella: Kugel).
        Zeile("seed-lorbeer", "Lorbeerblatt", "Öle & Gewürze", "1480", "7.6", "49", "8.4", "26", "0", "0", piece = "0.2"),
        Zeile("seed-backpulver", "Backpulver", "Backzutaten", "400", "0", "23", "0", "0", "0", "25", density = "0.9"),
        Zeile("seed-rotwein", "Rotwein", "Getränke", "340", "0.1", "2.6", "0", "0", "0.6", "0", NutrientBasis.PER_100_ML, density = "0.99"),
        Zeile("seed-weisswein", "Weißwein", "Getränke", "300", "0.1", "2.6", "0", "0", "1", "0", NutrientBasis.PER_100_ML, density = "0.99"),
        Zeile("seed-hefe", "Hefe", "Kühlregal", "365", "12", "4", "1", "7", "0", "0.1", piece = "42"),
        Zeile("seed-trockenhefe", "Trockenhefe", "Backzutaten", "1415", "40", "14", "7.6", "27", "0", "0.1", density = "0.6"),
        Zeile("seed-sojasauce", "Sojasauce", "Öle & Gewürze", "240", "8", "6", "0", "0", "1", "14", NutrientBasis.PER_100_ML, density = "1.15"),
        Zeile("seed-margarine", "Margarine", "Kühlregal", "2970", "0.2", "0.4", "80", "0", "0.4", "0.5", density = "0.9"),
        Zeile("seed-champignons", "Champignons", "Obst & Gemüse", "90", "3.1", "0.6", "0.3", "2", "0.3", "0", piece = "20"),
        Zeile("seed-chili", "Chilischote", "Obst & Gemüse", "175", "1.9", "7", "0.4", "1.5", "5", "0", piece = "12"),
        Zeile("seed-schalotte", "Schalotte", "Obst & Gemüse", "310", "2.5", "14", "0.1", "3.2", "8", "0", piece = "25"),
        Zeile("seed-thymian", "Thymian", "Obst & Gemüse", "440", "5.6", "10", "1.7", "14", "1.7", "0", density = "0.2", piece = "1"),
        Zeile("seed-rosmarin", "Rosmarin", "Obst & Gemüse", "500", "3.3", "6.4", "5.9", "14", "0", "0.1", density = "0.2", piece = "1.5"),
        Zeile("seed-lauch", "Lauch", "Obst & Gemüse", "122", "2.2", "3.3", "0.3", "2.3", "3", "0", piece = "200"),
        Zeile("seed-sesamoel", "Sesamöl", "Öle & Gewürze", "3700", "0", "0", "100", "0", "0", "0", density = "0.92"),
        Zeile("seed-sellerie", "Knollensellerie", "Obst & Gemüse", "110", "1.5", "2.3", "0.3", "4.2", "2", "0.2", piece = "600"),
        Zeile("seed-puderzucker", "Puderzucker", "Backzutaten", "1700", "0", "100", "0", "0", "100", "0", density = "0.56"),
        Zeile("seed-schmand", "Schmand", "Kühlregal", "995", "2.7", "3.5", "24", "0", "3.5", "0.1", density = "1.0", piece = "200"),
        Zeile("seed-piment", "Pimentkörner", "Öle & Gewürze", "1080", "6", "28", "8.7", "22", "0", "0.2", piece = "0.1"),
        Zeile("seed-bruehpulver", "Gemüsebrühepulver", "Öle & Gewürze", "930", "8", "25", "10", "0", "10", "50", density = "0.8"),
        Zeile("seed-cremefraiche", "Crème fraîche", "Kühlregal", "1195", "2.4", "2.6", "30", "0", "2.6", "0.1", density = "1.0", piece = "200"),
        Zeile("seed-honig", "Honig", "Backzutaten", "1365", "0.4", "80", "0", "0", "80", "0", density = "1.4"),
        Zeile("seed-staerke", "Speisestärke", "Backzutaten", "1480", "0.4", "86", "0.1", "1", "0", "0", density = "0.65"),
        Zeile("seed-ingwer", "Ingwer", "Obst & Gemüse", "345", "1.8", "15.8", "0.8", "2", "1.7", "0", density = "0.55", piece = "30"),
        Zeile("seed-fruehlingszwiebel", "Frühlingszwiebel", "Obst & Gemüse", "139", "1.8", "4.7", "0.2", "2.6", "2.3", "0", piece = "15"),
        Zeile("seed-chilipulver", "Chilipulver", "Öle & Gewürze", "1270", "13", "15", "14", "35", "7", "2.5", density = "0.5"),
        Zeile("seed-quark", "Quark", "Kühlregal", "285", "12", "4", "0.3", "0", "4", "0.1", density = "1.05", piece = "250"),
        Zeile("seed-parmesan", "Parmesan", "Kühlregal", "1620", "32", "0", "29", "0", "0", "1.6", density = "0.4"),
        Zeile("seed-puddingpulver", "Vanillepuddingpulver", "Backzutaten", "1450", "0.3", "85", "0.1", "0", "0", "0.4"),
        Zeile("seed-joghurt", "Joghurt", "Kühlregal", "270", "3.8", "4.4", "3.5", "0", "4.4", "0.1", density = "1.03", piece = "150"),
        Zeile("seed-currypulver", "Currypulver", "Öle & Gewürze", "1445", "14", "25", "14", "33", "3", "0.1", density = "0.5"),
        Zeile("seed-mozzarella", "Mozzarella", "Kühlregal", "1060", "18", "1", "20", "0", "1", "0.5", piece = "125"),
        Zeile("seed-butterschmalz", "Butterschmalz", "Öle & Gewürze", "3680", "0.3", "0", "99.5", "0", "0", "0", density = "0.91"),
        Zeile("seed-rindfleisch", "Rindfleisch", "Fleisch & Fisch", "580", "21", "0", "6", "0", "0", "0.1", piece = "200"),
        Zeile("seed-schweinebraten", "Schweinebraten", "Fleisch & Fisch", "860", "18", "0", "15", "0", "0", "0.2"),
        Zeile("seed-schweinefilet", "Schweinefilet", "Fleisch & Fisch", "450", "22", "0", "2", "0", "0", "0.1", piece = "500"),
        Zeile("seed-kochschinken", "Kochschinken", "Fleisch & Fisch", "490", "19", "1", "4", "0", "1", "2.3", piece = "25"), // Stück = Scheibe
        Zeile("seed-eiweiss", "Eiweiß", "Kühlregal", "205", "11", "0.7", "0.2", "0", "0.7", "0.4", piece = "33"),
        Zeile("seed-mascarpone", "Mascarpone", "Kühlregal", "1765", "4.6", "3.6", "44", "0", "3.6", "0.1", piece = "250"),
        Zeile("seed-schnittlauch", "Schnittlauch", "Obst & Gemüse", "160", "3.6", "1.6", "0.7", "6", "1.6", "0", density = "0.25", piece = "25"),
        Zeile("seed-pinienkerne", "Pinienkerne", "Trockenwaren", "2850", "14", "4", "68", "4", "3.6", "0", density = "0.55"),
        Zeile("seed-balsamico", "Balsamico", "Öle & Gewürze", "290", "0.5", "17", "0", "0", "15", "0", NutrientBasis.PER_100_ML, density = "1.06"),
        Zeile("seed-semmelbroesel", "Semmelbrösel", "Trockenwaren", "1535", "12", "72", "2", "4", "4", "1.2", density = "0.45"),
        Zeile("seed-broetchen", "Brötchen", "Brot & Backwaren", "1150", "9", "53", "2", "3", "2", "1.2", piece = "60"),
        Zeile("seed-brokkoli", "Brokkoli", "Obst & Gemüse", "136", "3", "2.7", "0.4", "3", "1.7", "0", piece = "400"),
        Zeile("seed-hokkaido", "Hokkaidokürbis", "Obst & Gemüse", "200", "1.7", "8.8", "0.5", "2.3", "4", "0", piece = "1200"),
        // Version 5: weitere Zutaten der Beispielrezepte. Energie aus Makros berechnet (EU-Faktoren, Alkohol 29 kJ/g)
        Zeile("seed-schweineschnitzel", "Schweineschnitzel", "Fleisch & Fisch", "465", "22", "0", "2.5", "0", "0", "0.15", piece = "150"),
        Zeile("seed-putenbrust", "Putenbrust", "Fleisch & Fisch", "445", "24", "0", "1", "0", "0", "0.15", piece = "150"),
        Zeile("seed-kalbfleisch", "Kalbfleisch", "Fleisch & Fisch", "450", "21", "0", "2.5", "0", "0", "0.2", piece = "150"),
        Zeile("seed-schweinebauch", "Schweinebauch", "Fleisch & Fisch", "1105", "17", "0", "22", "0", "0", "0.15"),
        Zeile("seed-schweinshaxe", "Schweinshaxe", "Fleisch & Fisch", "950", "19", "0", "17", "0", "0", "0.2", piece = "1200"),
        Zeile("seed-lammkeule", "Lammkeule", "Fleisch & Fisch", "785", "20", "0", "12", "0", "0", "0.2", piece = "2000"),
        Zeile("seed-suppenhuhn", "Suppenhuhn", "Fleisch & Fisch", "805", "19", "0", "13", "0", "0", "0.2", piece = "1500"),
        Zeile("seed-entenkeule", "Entenkeule", "Fleisch & Fisch", "955", "17", "0", "18", "0", "0", "0.2", piece = "300"),
        Zeile("seed-wildfleisch", "Wildfleisch", "Fleisch & Fisch", "470", "21", "0", "3", "0", "0", "0.15"),
        Zeile("seed-leber", "Leber", "Fleisch & Fisch", "555", "20", "4", "4", "0", "0", "0.2"),
        Zeile("seed-bratwurst", "Bratwurst", "Fleisch & Fisch", "1235", "13", "1", "27", "0", "0.5", "2", piece = "100"),
        Zeile("seed-wiener", "Wiener Würstchen", "Fleisch & Fisch", "1125", "13", "1", "24", "0", "0.5", "2.3", piece = "50"),
        Zeile("seed-speck", "Speck", "Fleisch & Fisch", "1745", "15", "0.5", "40", "0", "0.5", "3.5", piece = "10"), // Stück = Scheibe
        Zeile("seed-rohschinken", "Rohschinken", "Fleisch & Fisch", "960", "26", "0", "14", "0", "0", "5.5"),
        Zeile("seed-lachs", "Lachs", "Fleisch & Fisch", "820", "20", "0", "13", "0", "0", "0.1", piece = "125"),
        Zeile("seed-kabeljau", "Kabeljau", "Fleisch & Fisch", "330", "18", "0", "0.7", "0", "0", "0.2", piece = "125"),
        Zeile("seed-emmentaler", "Emmentaler", "Kühlregal", "1585", "28", "0", "30", "0", "0", "0.4", density = "0.4"),
        Zeile("seed-camembert", "Camembert", "Kühlregal", "1230", "20", "0", "24", "0", "0", "1.8", piece = "125"),
        Zeile("seed-gorgonzola", "Gorgonzola", "Kühlregal", "1470", "19", "0", "31", "0", "0", "2.5"),
        Zeile("seed-feta", "Feta", "Kühlregal", "1110", "17", "0.5", "22", "0", "0.5", "2.5", piece = "200"),
        Zeile("seed-frischkaese", "Frischkäse", "Kühlregal", "1040", "6", "3", "24", "0", "3", "0.8", density = "1.0", piece = "200"),
        Zeile("seed-schmelzkaese", "Schmelzkäse", "Kühlregal", "1010", "11", "5", "20", "0", "5", "2.5", piece = "200"),
        Zeile("seed-sauresahne", "Saure Sahne", "Kühlregal", "490", "3", "4", "10", "0", "4", "0.1", density = "1.0", piece = "200"),
        Zeile("seed-buttermilch", "Buttermilch", "Kühlregal", "145", "3.5", "4", "0.5", "0", "4", "0.1", NutrientBasis.PER_100_ML, density = "1.03"),
        Zeile("seed-zucchini", "Zucchini", "Obst & Gemüse", "85", "1.6", "2", "0.4", "1.1", "1.7", "0", piece = "200"),
        Zeile("seed-gurke", "Gurke", "Obst & Gemüse", "50", "0.6", "1.8", "0.2", "0.5", "1.7", "0", piece = "400"),
        Zeile("seed-zitrone", "Zitrone", "Obst & Gemüse", "100", "0.7", "3", "0.6", "2", "2.5", "0", piece = "120"),
        Zeile("seed-zitronensaft", "Zitronensaft", "Obst & Gemüse", "50", "0.4", "2.4", "0.1", "0", "2.4", "0", NutrientBasis.PER_100_ML, density = "1.03"),
        Zeile("seed-orange", "Orange", "Obst & Gemüse", "175", "1", "8", "0.2", "2", "8", "0", piece = "200"),
        Zeile("seed-orangensaft", "Orangensaft", "Getränke", "170", "0.7", "9", "0.2", "0", "9", "0", NutrientBasis.PER_100_ML, density = "1.04"),
        Zeile("seed-apfelsaft", "Apfelsaft", "Getränke", "175", "0.1", "10", "0.1", "0", "10", "0", NutrientBasis.PER_100_ML, density = "1.04"),
        Zeile("seed-tomatensaft", "Tomatensaft", "Getränke", "75", "0.8", "3", "0.1", "0.6", "3", "0.5", NutrientBasis.PER_100_ML, density = "1.03"),
        Zeile("seed-apfel", "Apfel", "Obst & Gemüse", "230", "0.3", "12", "0.2", "2", "10", "0", piece = "150"),
        Zeile("seed-mango", "Mango", "Obst & Gemüse", "260", "0.6", "13", "0.4", "1.7", "13", "0", piece = "400"),
        Zeile("seed-weintrauben", "Weintrauben", "Obst & Gemüse", "305", "0.7", "16", "0.2", "1.5", "16", "0"),
        Zeile("seed-spinat", "Spinat", "Obst & Gemüse", "90", "2.9", "0.6", "0.4", "2.2", "0.4", "0.2"),
        Zeile("seed-rucola", "Rucola", "Obst & Gemüse", "115", "2.6", "2", "0.7", "1.6", "2", "0.1", piece = "100"),
        Zeile("seed-erbsen", "Erbsen", "Obst & Gemüse", "330", "6", "10", "0.5", "5", "4", "0"),
        Zeile("seed-kidneybohnen", "Kidneybohnen", "Konserven", "425", "8", "13", "0.5", "6", "1", "0.5"),
        Zeile("seed-mais", "Mais", "Konserven", "370", "3", "15", "1.2", "2.5", "4", "0.5"),
        Zeile("seed-kohlrabi", "Kohlrabi", "Obst & Gemüse", "115", "2", "4", "0.1", "1.4", "4", "0", piece = "300"),
        Zeile("seed-fenchel", "Fenchel", "Obst & Gemüse", "105", "1.2", "3", "0.2", "3", "3", "0", piece = "250"),
        Zeile("seed-wirsing", "Wirsing", "Obst & Gemüse", "130", "3", "2.5", "0.4", "2.8", "2.5", "0", piece = "800"),
        Zeile("seed-chinakohl", "Chinakohl", "Obst & Gemüse", "65", "1.2", "1.5", "0.2", "1.5", "1.4", "0", piece = "800"),
        Zeile("seed-rotebete", "Rote Bete", "Obst & Gemüse", "185", "1.5", "8", "0.1", "2.5", "8", "0.2", piece = "150"),
        Zeile("seed-staudensellerie", "Staudensellerie", "Obst & Gemüse", "65", "0.7", "2", "0.2", "1.6", "1.8", "0.2", piece = "40"),
        Zeile("seed-suppengruen", "Suppengrün", "Obst & Gemüse", "120", "1.3", "4", "0.2", "2.5", "3.5", "0", piece = "400"),
        Zeile("seed-petersilienwurzel", "Petersilienwurzel", "Obst & Gemüse", "190", "2.3", "6", "0.5", "4", "3", "0", piece = "100"),
        Zeile("seed-basilikum", "Basilikum", "Obst & Gemüse", "105", "3.2", "1", "0.6", "1.6", "0.3", "0", density = "0.2", piece = "20"),
        Zeile("seed-dill", "Dill", "Obst & Gemüse", "220", "3.5", "6", "1.1", "2", "0", "0.1", density = "0.2", piece = "20"),
        Zeile("seed-zitronengras", "Zitronengras", "Obst & Gemüse", "475", "1.8", "25", "0.5", "0", "0", "0", density = "0.5", piece = "15"),
        Zeile("seed-kakao", "Kakaopulver", "Backzutaten", "1545", "20", "11", "21", "30", "1", "0.1", density = "0.5"),
        Zeile("seed-zartbitter", "Schokolade", "Backzutaten", "2330", "8", "33", "42", "10", "29", "0", density = "0.5", piece = "100"),
        Zeile("seed-vollmilchschoko", "Vollmilchschokolade", "Backzutaten", "2270", "7", "56", "32", "2", "55", "0.2", piece = "100"),
        Zeile("seed-loeffelbiskuits", "Löffelbiskuits", "Backzutaten", "1570", "8", "75", "4", "1.5", "40", "0.2", piece = "6"),
        Zeile("seed-haselnuesse", "Haselnüsse", "Trockenwaren", "2680", "15", "6", "61", "8", "4", "0", density = "0.5"),
        Zeile("seed-mandeln", "Mandeln", "Trockenwaren", "2460", "21", "5", "52", "12", "4", "0", density = "0.45"),
        Zeile("seed-erdnuesse", "Erdnüsse", "Trockenwaren", "2440", "25", "8", "49", "8", "4", "0", density = "0.6"),
        Zeile("seed-erdnussbutter", "Erdnussbutter", "Trockenwaren", "2545", "25", "13", "50", "6", "6", "1", density = "1.0"),
        Zeile("seed-sesam", "Sesam", "Trockenwaren", "2420", "18", "10", "50", "12", "0.3", "0", density = "0.6"),
        Zeile("seed-griess", "Grieß", "Trockenwaren", "1430", "11", "69", "1", "4", "0.5", "0", density = "0.7"),
        Zeile("seed-polenta", "Polenta", "Trockenwaren", "1470", "8", "74", "1.2", "4", "0.5", "0", density = "0.7"),
        Zeile("seed-roggenmehl", "Roggenmehl", "Trockenwaren", "1365", "9", "62", "1.5", "13", "1", "0", density = "0.55"),
        Zeile("seed-dinkelmehl", "Dinkelmehl", "Trockenwaren", "1455", "13", "66", "2", "5", "0.5", "0", density = "0.55"),
        Zeile("seed-vollkornmehl", "Weizenvollkornmehl", "Trockenwaren", "1395", "12", "60", "2.4", "10", "0.5", "0", density = "0.55"),
        Zeile("seed-gnocchi", "Gnocchi", "Trockenwaren", "665", "4", "33", "0.5", "2", "0.5", "1"),
        Zeile("seed-tofu", "Tofu", "Kühlregal", "585", "15", "1.5", "8", "1", "0.5", "0", piece = "200"),
        Zeile("seed-ahornsirup", "Ahornsirup", "Backzutaten", "1140", "0", "67", "0", "0", "60", "0", density = "1.32"),
        Zeile("seed-konfituere", "Konfitüre", "Backzutaten", "1035", "0.4", "60", "0", "1", "58", "0", density = "1.3"),
        Zeile("seed-preiselbeeren", "Preiselbeeren", "Konserven", "710", "0.3", "40", "0.3", "2", "38", "0", density = "1.2"),
        Zeile("seed-kapern", "Kapern", "Konserven", "125", "2.4", "1.7", "0.9", "3", "0.4", "7", density = "0.6", piece = "60"),
        Zeile("seed-oliven", "Oliven", "Konserven", "615", "1", "1", "15", "3", "0", "3", piece = "4"),
        Zeile("seed-pesto", "Pesto", "Konserven", "1870", "5", "6", "45", "2", "3", "2.5", density = "1.0", piece = "190"),
        Zeile("seed-sambal", "Sambal Oelek", "Öle & Gewürze", "180", "2", "5", "1", "3", "4", "8", density = "1.1"),
        Zeile("seed-misopaste", "Misopaste", "Öle & Gewürze", "840", "12", "22", "6", "5", "6", "12", density = "1.1"),
        Zeile("seed-essig", "Essig", "Öle & Gewürze", "10", "0", "0.6", "0", "0", "0.4", "0", NutrientBasis.PER_100_ML, density = "1.01"),
        Zeile("seed-meerrettich", "Meerrettich", "Öle & Gewürze", "370", "2.5", "10", "3", "6", "6", "1.5", density = "1.0"),
        Zeile("seed-kaffee", "Kaffee", "Getränke", "2", "0.1", "0", "0", "0", "0", "0", NutrientBasis.PER_100_ML, density = "1.0"),
        Zeile("seed-bier", "Bier", "Getränke", "175", "0.5", "3", "0", "0", "0.5", "0", NutrientBasis.PER_100_ML, density = "1.01"),
        Zeile("seed-gluehwein", "Glühwein", "Getränke", "385", "0.1", "9", "0", "0", "9", "0", NutrientBasis.PER_100_ML, density = "1.03"),
        Zeile("seed-amaretto", "Amaretto", "Getränke", "1150", "0", "30", "0", "0", "30", "0", NutrientBasis.PER_100_ML, density = "1.1"),
        Zeile("seed-majoran", "Majoran", "Öle & Gewürze", "1140", "13", "20", "7", "40", "4", "0.2", density = "0.25"),
        Zeile("seed-wacholder", "Wacholderbeere", "Öle & Gewürze", "1190", "4", "30", "10", "30", "0", "0", piece = "0.1"),
        Zeile("seed-zimt", "Zimt", "Öle & Gewürze", "995", "4", "27", "1.2", "53", "2", "0", density = "0.5", piece = "3"),
        Zeile("seed-sternanis", "Sternanis", "Öle & Gewürze", "1615", "18", "35", "16", "15", "0", "0", piece = "0.3"),
        Zeile("seed-nelke", "Nelke", "Öle & Gewürze", "1365", "6", "30", "13", "34", "2", "0.6", piece = "0.1"),
        Zeile("seed-muskat", "Muskat", "Öle & Gewürze", "2080", "6", "28", "36", "21", "3", "0", density = "0.5", piece = "7"),
        Zeile("seed-kuemmel", "Kümmel", "Öle & Gewürze", "1405", "20", "12", "15", "38", "1", "0", density = "0.45"),
        Zeile("seed-kreuzkuemmel", "Kreuzkümmel", "Öle & Gewürze", "1785", "18", "34", "22", "11", "2", "0.4", density = "0.45"),
        Zeile("seed-koriander", "Koriander", "Öle & Gewürze", "1425", "12", "13", "18", "42", "0", "0", density = "0.4"),
        Zeile("seed-kurkuma", "Kurkuma", "Öle & Gewürze", "1165", "8", "44", "3", "21", "3", "0", density = "0.5"),
        Zeile("seed-kardamom", "Kardamom", "Öle & Gewürze", "1350", "11", "40", "7", "28", "0", "0", density = "0.5", piece = "0.2"),
        Zeile("seed-vanilleschote", "Vanilleschote", "Backzutaten", "985", "3", "50", "0.1", "10", "12", "0", piece = "3"),
        Zeile("seed-knoblauchpulver", "Knoblauchpulver", "Öle & Gewürze", "1460", "17", "63", "0.7", "9", "2", "0.1", density = "0.5"),
        Zeile("seed-rindersteak", "Rindersteak", "Fleisch & Fisch", "560", "22", "0", "5", "0", "0", "0.15", piece = "200"),
        Zeile("seed-rinderroulade", "Rinderroulade", "Fleisch & Fisch", "580", "21", "0", "6", "0", "0", "0.15", piece = "150"),
        Zeile("seed-brot", "Brot", "Brot & Backwaren", "975", "7", "45", "1.2", "6", "2", "1.2", piece = "50"),
        Zeile("seed-gewuerzgurke", "Gewürzgurke", "Konserven", "60", "0.5", "2", "0.2", "1", "2", "1.5", piece = "40"),
        // v8: Zutaten der importierten Rezepte ohne Nährwerte, Werte aus amtlichen Datenbanken (Quelle je Zeile):
        // BLS 4.0 des Max Rubner-Instituts (frei nutzbar, DOI 10.25826/Data20251217-134202-0), ergänzend USDA
        // FoodData Central (gemeinfrei) für Gewürze, asiatische Saucen und Zitrusschale, die der BLS nicht führt.
        // USDA-Kohlenhydrate sind auf „verfügbar“ (ohne Ballaststoffe) umgerechnet, die Energie nach EU-Faktoren.
        Zeile("seed-salz-pfeffer", "Salz und Pfeffer", "Öle & Gewürze", "0", "0", "0", "0", "0", "0", "95.4", density = "1.2", src = "BLS 4.0 (MRI): Speisesalz/Siedesalz/Tafelsalz"),
        Zeile("seed-fett", "Fett", "Öle & Gewürze", "3700", "0", "0", "100", "0", "0", "0", density = "0.92", src = "BLS 4.0 (MRI): Pflanzenfett/Frittierfett, pflanzlich"),
        Zeile("seed-kokosoel", "Kokosöl", "Öle & Gewürze", "3700", "0", "0", "100", "0", "0", "0", density = "0.92", src = "BLS 4.0 (MRI): Kokosöl"),
        Zeile("seed-maiskeimoel", "Maiskeimöl", "Öle & Gewürze", "3700", "0", "0", "100", "0", "0", "0", density = "0.92", src = "BLS 4.0 (MRI): Maiskeimöl"),
        Zeile("seed-erdnussoel", "Erdnussöl", "Öle & Gewürze", "3696", "0", "0", "99.9", "0", "0", "0", density = "0.91", src = "BLS 4.0 (MRI): Erdnussöl"),
        Zeile("seed-kraeutersalz", "Kräutersalz", "Öle & Gewürze", "157", "3", "3.3", "0.5", "3.6", "3.3", "81.1", density = "1.1", src = "BLS 4.0 (MRI): Gewürzsalz/Kräutersalz"),
        Zeile("seed-wasabi", "Wasabipaste", "Öle & Gewürze", "394", "5.4", "10.2", "2.23", "4.1", "7.2", "4.8", density = "1.1", src = "BLS 4.0 (MRI): Wasabi-Paste Konserve"),
        Zeile("seed-barbecuesauce", "Barbecuesauce", "Öle & Gewürze", "466", "1.15", "9.24", "7.27", "1.4", "9.11", "0.61", density = "1.1", src = "BLS 4.0 (MRI): Barbecuesauce/Grillsauce"),
        Zeile("seed-backmalz", "Backmalz", "Backzutaten", "1515", "4.4", "73.8", "0", null, "50.6", "0.03", density = "0.7", src = "BLS 4.0 (MRI): Gerstenmalzextrakt"),
        Zeile("seed-mohn", "Mohn", "Backzutaten", "2181", "23.8", "2.99", "42.2", "20.5", "2.99", "0.05", density = "0.55", src = "BLS 4.0 (MRI): Mohn"),
        Zeile("seed-gelatine", "Gelatine", "Backzutaten", "1450", "85.1", "0", "0.1", "0", "0", "0.41", piece = "1.7", src = "BLS 4.0 (MRI): Gelatine/Speisegelatine"),
        Zeile("seed-schokostreusel", "Schokostreusel", "Backzutaten", "1992", "4.06", "68", "19.7", "4.73", "66.2", "0.14", src = "BLS 4.0 (MRI): Schokoladenstreusel"),
        Zeile("seed-schokopudding", "Schokoladenpuddingpulver", "Backzutaten", "1437", "5.98", "68.8", "2.9", "7.34", "1.05", "0.95", src = "BLS 4.0 (MRI): Puddingpulver Schokolade, ungezuckert"),
        Zeile("seed-kuchenglasur", "Kuchenglasur", "Backzutaten", "1782", "4.14", "35.4", "28.9", "5.26", "33.5", "0.02", src = "BLS 4.0 (MRI): Schokoladenfettglasur für Gebäck/Torten"),
        Zeile("seed-keks", "Keks", "Brot & Backwaren", "2043", "6.48", "64", "22.2", "2.98", "37.8", "0.19", piece = "12", src = "BLS 4.0 (MRI): Cookies mit Schokoladenstückchen"),
        Zeile("seed-croutons", "Croûtons", "Brot & Backwaren", "2049", "7.44", "40.8", "32.4", "3.21", "3.43", "1.15", src = "BLS 4.0 (MRI): Weißbrotwürfel geröstet in Butter (Croutons)"),
        Zeile("seed-kartoffelpufferteig", "Kartoffelpufferteig", "Kühlregal", "631", "4", "28.5", "1.65", "2.2", "1.28", "0.95", src = "BLS 4.0 (MRI): Kartoffelpuffer tiefgefroren"),
        Zeile("seed-eierspaetzle", "Eierspätzle", "Kühlregal", "929", "9.3", "35.5", "3.93", "2.62", "0.25", "0.8", src = "BLS 4.0 (MRI): Eier-Frischteigwaren Spätzle, selbstgemacht, roh"),
        Zeile("seed-graukaese", "Graukäse", "Kühlregal", "543", "30", "0", "0.47", "0", "0", "2.64", src = "BLS 4.0 (MRI): Sauermilchkäse < 10 % Fett i. Tr."),
        Zeile("seed-raesskaese", "Räßkäse", "Kühlregal", "1640", "28.9", "0", "30.8", "0", "0", "0.75", src = "BLS 4.0 (MRI): Bergkäse mind. 45 % Fett i. Tr."),
        Zeile("seed-mangochutney", "Mangochutney", "Konserven", "1199", "0.6", "68", "0.33", "1.4", "66.4", "2.96", density = "1.3", src = "BLS 4.0 (MRI): Frucht-Chutney, Würzsoße"),
        Zeile("seed-entenfond", "Entenfond", "Konserven", "33", "1.48", "0", "0.22", "0", "0", "0.64", density = "1.0", src = "BLS 4.0 (MRI): Fleischfond Konserve"),
        Zeile("seed-bambussprossen", "Bambussprossen", "Konserven", "46", "1.72", "0.56", "0.21", "0", "0.56", "0.49", src = "BLS 4.0 (MRI): Bambussprossen Konserve, abgetropft"),
        Zeile("seed-maiskoelbchen", "Maiskölbchen", "Konserven", "281", "3.28", "9.4", "1.23", "2.8", "3.4", "0.01", piece = "10", src = "BLS 4.0 (MRI): Zuckermais roh"),
        Zeile("seed-sardellenpaste", "Sardellenpaste", "Konserven", "1264", "17.1", "0", "26.3", "0", "0", "13.6", density = "1.1", src = "BLS 4.0 (MRI): Sardellenpaste"),
        Zeile("seed-mixed-pickles", "Mixed Pickles", "Konserven", "183", "1.17", "7.5", "0.37", "1.5", "6.75", "1.13", src = "BLS 4.0 (MRI): Mixed Pickles gesäuert, abgetropft"),
        Zeile("seed-palmenherzen", "Palmenherzen", "Konserven", "99", "2.2", "2.74", "0.1", "1.3", "2.62", "0.54", piece = "40", src = "BLS 4.0 (MRI): Palmenherz Konserve, abgetropft"),
        Zeile("seed-sojabohnen", "Sojabohnen", "Obst & Gemüse", "612", "13", "6.2", "6.8", "4.2", "1.3", "0.04", src = "BLS 4.0 (MRI): Sojabohne unreif (Edamame) roh"),
        Zeile("seed-mungosprossen", "Mungobohnensprossen", "Obst & Gemüse", "80", "3.2", "0.3", "0.3", "1.24", "0.3", "0.01", src = "BLS 4.0 (MRI): Mungbohnensprossen/Mungbohnenkeimlinge, roh"),
        Zeile("seed-weisse-ruebe", "Weiße Rübe", "Obst & Gemüse", "169", "0.99", "6.58", "0.22", "3.49", "5.67", "0.14", piece = "100", src = "BLS 4.0 (MRI): Weiße Rübe/Wasserrübe/Herbstrübe, roh"),
        Zeile("seed-zuckerschote", "Zuckerschote", "Obst & Gemüse", "159", "3.6", "4.4", "0.2", "2", "3.16", "0.04", piece = "5", src = "BLS 4.0 (MRI): Zuckererbse roh"),
        Zeile("seed-chicoree", "Chicorée", "Obst & Gemüse", "84", "2.39", "1.3", "0.18", "1.3", "0.92", "0.12", piece = "150", src = "BLS 4.0 (MRI): Chicoree roh"),
        Zeile("seed-baerlauch", "Bärlauch", "Obst & Gemüse", "110", "1.9", "2.93", "0.19", "2.18", "2.89", "0.03", piece = "50", src = "BLS 4.0 (MRI): Bärlauch roh"),
        Zeile("seed-okra", "Okraschote", "Obst & Gemüse", "134", "2.1", "3.05", "0.2", "4.9", "3.05", "0.01", piece = "10", src = "BLS 4.0 (MRI): Okra roh"),
        Zeile("seed-blattsalat", "Blattsalat", "Obst & Gemüse", "76", "1.5", "1.7", "0.22", "1.4", "1.7", "0.08", piece = "300", src = "BLS 4.0 (MRI): Kopfsalat roh"),
        Zeile("seed-kraeuter", "Kräuter", "Obst & Gemüse", "139", "4.09", "1.31", "0.36", "4.25", "0.85", "0.31", density = "0.25", piece = "30", src = "BLS 4.0 (MRI): Petersilienblatt roh"),
        Zeile("seed-johannisbeersaft", "Johannisbeersaft", "Getränke", "235", "1.24", "10", "0.18", "0.4", "10", "0", density = "1.05", src = "BLS 4.0 (MRI): Johannisbeersaft schwarz"),
        Zeile("seed-wermut", "Wermut", "Getränke", "436", "0.1", "3", "0", "0", "3", "0.03", density = "1.0", src = "BLS 4.0 (MRI): Wermutwein trocken"),
        Zeile("seed-mehlbutter", "Mehlbutter", "Kühlregal", "2274", "5.82", "36.2", "41.6", "2.65", "0.44", "0.02", src = "berechnet aus BLS 4.0 (MRI): Butter + Weizenmehl Type 405 (1:1)"),
        Zeile("seed-sauerteig", "Sauerteig", "Backzutaten", "672", "4.42", "29.6", "0.61", "8.83", "0.89", "0", src = "berechnet aus BLS 4.0 (MRI): Roggenmehl Type 1370 + Wasser (1:1)"),
        Zeile("seed-oregano", "Oregano", "Öle & Gewürze", "1100", "9", "26.4", "4.28", "42.5", "4.09", "0.06", density = "0.2", src = "USDA FoodData Central 171328: Oregano, getrocknet"),
        Zeile("seed-anis", "Anis", "Öle & Gewürze", "1606", "17.6", "35.4", "15.9", "14.6", null, "0.04", density = "0.45", src = "USDA FoodData Central 171316: Anissamen"),
        Zeile("seed-fenchelsamen", "Fenchelsamen", "Öle & Gewürze", "1351", "15.8", "12.5", "14.9", "39.8", null, "0.22", density = "0.4", src = "USDA FoodData Central 171323: Fenchelsamen"),
        Zeile("seed-senfkoerner", "Senfkörner", "Öle & Gewürze", "2151", "26.1", "15.9", "36.2", "12.2", "6.79", "0.03", density = "0.65", src = "USDA FoodData Central 170929: Senfsaat"),
        Zeile("seed-natron", "Natron", "Backzutaten", "0", "0", "0", "0", "0", "0", "68.5", density = "0.9", src = "USDA FoodData Central 175040: Natron (Backsoda)"),
        Zeile("seed-fischsauce", "Fischsauce", "Öle & Gewürze", "148", "5.06", "3.64", "0.01", "0", "3.64", "19.6", density = "1.2", src = "USDA FoodData Central 174531: Fischsauce"),
        Zeile("seed-austernsauce", "Austernsauce", "Öle & Gewürze", "215", "1.35", "10.6", "0.25", "0.3", "0", "6.83", density = "1.2", src = "USDA FoodData Central 174529: Austernsauce"),
        Zeile("seed-teriyakisauce", "Teriyakisauce", "Öle & Gewürze", "366", "5.93", "15.5", "0.02", "0.1", "14.1", "9.57", density = "1.15", src = "USDA FoodData Central 171167: Teriyakisauce"),
        Zeile("seed-zitronenschale", "Zitronenschale", "Obst & Gemüse", "213", "1.5", "5.4", "0.3", "10.6", "4.17", "0.01", density = "0.4", piece = "6", src = "USDA FoodData Central 167749: Zitronenschale, roh"),
        Zeile("seed-orangenschale", "Orangenschale", "Obst & Gemüse", "362", "1.5", "14.4", "0.2", "10.6", null, "0.01", density = "0.4", piece = "10", src = "USDA FoodData Central 169103: Orangenschale, roh"),
        Zeile("seed-koriandergruen", "Koriandergrün", "Obst & Gemüse", "92.6", "2.13", "0.87", "0.52", "2.8", "0.87", "0.12", density = "0.2", piece = "30", src = "USDA FoodData Central 169997: Korianderblätter, roh"),
        Zeile("seed-strudelteig", "Strudelteig", "Kühlregal", "1220", "7.1", "50.7", "6", "1.9", "0.18", "1.21", src = "USDA FoodData Central 172791: Filoteig"),
        // v9: Brot und Gebäck, häufige Zutaten der Rezepte ohne Katalogeintrag. Gerundete Näherungswerte (BLS/USDA),
        // Energie aus Makros berechnet (EU-Faktoren, Alkohol 29 kJ/g); Dichten und Stückgewichte für Löffel, Scheiben,
        // Becher. Dazu Dichten und Stückgewichte bestehender Zeilen, damit EL/TL und Stückangaben rechnen.
        Zeile("seed-weissbrot", "Weißbrot", "Brot & Backwaren", "1048", "8", "49", "1.5", "3", "2.5", "1.3", piece = "30"), // Stück = Scheibe
        Zeile("seed-toastbrot", "Toastbrot", "Brot & Backwaren", "1108", "8", "48", "3.5", "3.3", "4.5", "1.2", piece = "25"), // Stück = Scheibe
        Zeile("seed-vollkorntoast", "Vollkorntoast", "Brot & Backwaren", "1050", "9", "41", "4", "6.5", "3.5", "1.1", piece = "28"), // Stück = Scheibe
        Zeile("seed-vollkornbrot", "Vollkornbrot", "Brot & Backwaren", "884", "7", "38", "1.5", "8", "3", "1.1", piece = "50"), // Stück = Scheibe
        Zeile("seed-brezel", "Brezel", "Brot & Backwaren", "1204", "9", "54", "3", "2.8", "1.5", "2.4", piece = "80"),
        Zeile("seed-laugenbroetchen", "Laugenbrötchen", "Brot & Backwaren", "1204", "9", "54", "3", "2.8", "1.5", "2.4", piece = "70"),
        Zeile("seed-vollkornbroetchen", "Vollkornbrötchen", "Brot & Backwaren", "1064", "10", "43", "3", "6.5", "2.5", "1.2", piece = "65"),
        Zeile("seed-baguette", "Baguette", "Brot & Backwaren", "1107", "9", "52", "1.3", "2.7", "2", "1.4", piece = "250"), // Stück = ganze Stange
        Zeile("seed-ciabatta", "Ciabatta", "Brot & Backwaren", "1136", "9", "49", "3.5", "2.5", "1.5", "1.4", piece = "300"),
        Zeile("seed-croissant", "Croissant", "Brot & Backwaren", "1714", "8", "44", "22", "2", "7", "1", piece = "60"),
        Zeile("seed-knaeckebrot", "Knäckebrot", "Brot & Backwaren", "1416", "10", "63", "1.5", "15", "2", "1.1", piece = "10"), // Stück = Scheibe
        Zeile("seed-fladenbrot", "Fladenbrot", "Brot & Backwaren", "1106", "8.5", "51", "2", "2.5", "2", "1.3", piece = "400"),
        Zeile("seed-pitabrot", "Pitabrot", "Brot & Backwaren", "1106", "8.5", "51", "2", "2.5", "2", "1.3", piece = "70"),
        Zeile("seed-naanbrot", "Naanbrot", "Brot & Backwaren", "1244", "9", "48", "7", "2", "3.5", "1.3", piece = "90"),
        Zeile("seed-tortilla", "Tortilla", "Brot & Backwaren", "1262", "8.5", "48", "7.5", "3", "3", "1.3", piece = "60"), // Weizentortilla/Wrap
        Zeile("seed-burgerbroetchen", "Burgerbrötchen", "Brot & Backwaren", "1174", "9", "48", "5", "2.5", "6", "1.1", piece = "60"),
        Zeile("seed-zwieback", "Zwieback", "Brot & Backwaren", "1618", "10", "73", "4.5", "5", "11", "0.6", piece = "10"),
        Zeile("seed-bagel", "Bagel", "Brot & Backwaren", "1096", "10", "50", "1.5", "2.5", "5", "1.1", piece = "90"),
        Zeile("seed-blaetterteig", "Blätterteig", "Kühlregal", "1626", "5.5", "35", "25", "1.5", "1", "1.1", piece = "275"), // Stück = Rolle
        Zeile("seed-pizzateig", "Pizzateig", "Kühlregal", "1095", "6.5", "45", "5.5", "2", "2", "1.5", piece = "400"), // Stück = Rolle
        Zeile("seed-flammkuchenteig", "Flammkuchenteig", "Kühlregal", "1174", "7", "47", "6.5", "2", "2", "1.3", piece = "260"), // Stück = Rolle
        // v11: Werte nach BLS 4.0 (vorher Näherung, +7 % kcal)
        Zeile("seed-haferflocken", "Haferflocken", "Trockenwaren", "1465", "13.22", "53.3", "6.65", "10.983", "0.74", "0.005", density = "0.4", src = "BLS 4.0 (MRI): Hafer Flocken"),
        Zeile("seed-linsen", "Linsen", "Trockenwaren", "1288", "23.5", "41", "1.5", "17", "1.5", "0", density = "0.85"), // getrocknet
        Zeile("seed-couscous", "Couscous", "Trockenwaren", "1456", "12.8", "67", "1.6", "5", "0.5", "0", density = "0.7"),
        Zeile("seed-bulgur", "Bulgur", "Trockenwaren", "1428", "12.3", "63", "1.3", "12.5", "0.4", "0", density = "0.75"),
        Zeile("seed-quinoa", "Quinoa", "Trockenwaren", "1485", "14", "57", "6", "7", "0", "0", density = "0.75"),
        Zeile("seed-risottoreis", "Risottoreis", "Trockenwaren", "1478", "7", "78", "0.6", "1.3", "0.1", "0", density = "0.8"),
        Zeile("seed-rosinen", "Rosinen", "Trockenwaren", "1228", "2.5", "66", "0.6", "5.2", "66", "0", density = "0.65"),
        Zeile("seed-walnuesse", "Walnüsse", "Trockenwaren", "2836", "15.2", "7", "65", "6.7", "2.6", "0", density = "0.45"),
        Zeile("seed-cashew", "Cashewkerne", "Trockenwaren", "2419", "18", "27", "44", "3.3", "6", "0", density = "0.6"),
        Zeile("seed-sonnenblumenkerne", "Sonnenblumenkerne", "Trockenwaren", "2443", "21", "12", "49", "8.6", "2.6", "0", density = "0.55"),
        Zeile("seed-kuerbiskerne", "Kürbiskerne", "Trockenwaren", "2456", "30", "5", "49", "6", "1.4", "0", density = "0.55"),
        Zeile("seed-proteinpulver", "Proteinpulver", "Trockenwaren", "1667", "78", "7", "6", "0", "5", "0.5", density = "0.4"), // Molkenprotein
        Zeile("seed-kokosraspel", "Kokosraspel", "Backzutaten", "2733", "6.9", "6.4", "64.5", "15", "6", "0", density = "0.35"),
        Zeile("seed-marzipan", "Marzipan", "Backzutaten", "1913", "8", "48", "25", "4.5", "47", "0"), // Rohmasse
        Zeile("seed-sahnesteif", "Sahnesteif", "Backzutaten", "1615", "0", "95", "0", "0", "30", "0"),
        Zeile("seed-zimtzucker", "Zimtzucker", "Backzutaten", "1664", "0.1", "97", "0", "1.6", "96", "0", density = "0.85"),
        Zeile("seed-saucenbinder", "Saucenbinder", "Öle & Gewürze", "2025", "1", "70", "22", "0.5", "1", "3", density = "0.6"),
        Zeile("seed-ketchup", "Ketchup", "Öle & Gewürze", "421", "1.2", "23.2", "0.1", "0.3", "22.8", "1.8", density = "1.15"),
        Zeile("seed-mayonnaise", "Mayonnaise", "Öle & Gewürze", "2964", "1.1", "1.3", "79", "0", "1", "1.3", density = "0.95"), // 80 % Fett
        Zeile("seed-sweetchili", "Sweet-Chili-Sauce", "Öle & Gewürze", "874", "0.5", "50", "0.2", "1", "45", "2.5", density = "1.25"),
        Zeile("seed-worcester", "Worcestershiresauce", "Öle & Gewürze", "332", "0", "19.5", "0", "0", "10", "2.5", density = "1.1"),
        Zeile("seed-hoisin", "Hoisinsauce", "Öle & Gewürze", "901", "3.3", "41", "3.4", "2.8", "27", "4.4", density = "1.2"),
        Zeile("seed-ingwerpulver", "Ingwerpulver", "Öle & Gewürze", "1399", "9", "57.5", "4.2", "14.1", "3.4", "0.1", density = "0.45"),
        Zeile("seed-kraeutermischung", "Kräutermischung", "Öle & Gewürze", "1090", "9", "26", "4.3", "42", "4", "0.1", density = "0.25"), // getrocknet
        Zeile("seed-garammasala", "Garam Masala", "Öle & Gewürze", "1445", "14", "25", "14", "33", "3", "0.1", density = "0.5"),
        Zeile("seed-estragon", "Estragon", "Öle & Gewürze", "1458", "22.8", "43.8", "7.2", "7.4", "0", "0.2", density = "0.25"), // getrocknet
        Zeile("seed-salbei", "Salbei", "Obst & Gemüse", "206", "2.5", "4", "1.5", "5", "0", "0", piece = "1"), // Stück = Blatt
        Zeile("seed-minze", "Minze", "Obst & Gemüse", "164", "3.3", "1.6", "0.7", "6.8", "0", "0", piece = "2"), // Stück = Stiel
        // v11: Werte nach BLS 4.0 (vorher Näherung, +15 % kcal)
        Zeile("seed-banane", "Banane", "Obst & Gemüse", "335", "1.319", "15.89", "0.4", "2", "13.89", "0.001", piece = "120", src = "BLS 4.0 (MRI): Banane roh"),
        Zeile("seed-birne", "Birne", "Obst & Gemüse", "254", "0.4", "12.4", "0.3", "3.1", "10", "0", piece = "170"),
        Zeile("seed-pflaume", "Pflaume", "Obst & Gemüse", "200", "0.6", "10", "0.2", "1.6", "10", "0", piece = "35"),
        Zeile("seed-pfirsich", "Pfirsich", "Obst & Gemüse", "185", "0.8", "9", "0.1", "1.9", "9", "0", piece = "150"),
        Zeile("seed-mandarine", "Mandarine", "Obst & Gemüse", "207", "0.7", "10", "0.3", "1.8", "10", "0", piece = "70"),
        Zeile("seed-kiwi", "Kiwi", "Obst & Gemüse", "209", "1", "9", "0.6", "2.1", "9", "0", piece = "75"),
        Zeile("seed-ananas", "Ananas", "Obst & Gemüse", "227", "0.5", "12", "0.1", "1.4", "12", "0", piece = "600"),
        Zeile("seed-erdbeeren", "Erdbeeren", "Obst & Gemüse", "135", "0.8", "5.5", "0.4", "1.6", "5.5", "0", piece = "15"),
        Zeile("seed-himbeeren", "Himbeeren", "Obst & Gemüse", "168", "1.3", "4.8", "0.3", "6.7", "4.8", "0"),
        Zeile("seed-heidelbeeren", "Heidelbeeren", "Obst & Gemüse", "197", "0.6", "7.4", "0.6", "4.9", "7.4", "0"),
        Zeile("seed-kirschen", "Kirschen", "Obst & Gemüse", "263", "0.9", "13.3", "0.3", "1.3", "13", "0", piece = "6"),
        Zeile("seed-granatapfel", "Granatapfelkerne", "Obst & Gemüse", "388", "1.7", "16.6", "1.2", "4", "13.7", "0"),
        Zeile("seed-avocado", "Avocado", "Obst & Gemüse", "673", "2", "1.8", "15", "6.7", "0.7", "0", piece = "150"),
        Zeile("seed-limette", "Limette", "Obst & Gemüse", "88", "0.6", "3", "0.3", "2", "1.7", "0", piece = "60"),
        Zeile("seed-aubergine", "Aubergine", "Obst & Gemüse", "93", "1.2", "2.5", "0.2", "2.8", "2.5", "0", piece = "300"),
        Zeile("seed-spargel", "Spargel", "Obst & Gemüse", "81", "1.9", "2", "0.1", "1.4", "1.9", "0", piece = "20"), // Stück = Stange
        Zeile("seed-weisskohl", "Weißkohl", "Obst & Gemüse", "127", "1.4", "4.2", "0.2", "3", "4", "0", piece = "1000"),
        Zeile("seed-rotkohl", "Rotkohl", "Obst & Gemüse", "112", "1.5", "3.5", "0.2", "2.5", "3.5", "0", piece = "1000"),
        Zeile("seed-gruenebohnen", "Grüne Bohnen", "Obst & Gemüse", "142", "2", "5", "0.2", "2", "2.4", "0"),
        Zeile("seed-radieschen", "Radieschen", "Obst & Gemüse", "69", "1", "2.1", "0.1", "1.6", "2", "0", piece = "10"),
        Zeile("seed-pastinake", "Pastinake", "Obst & Gemüse", "280", "1.3", "12", "0.4", "4.9", "4.8", "0", piece = "150"),
        Zeile("seed-pakchoi", "Pak Choi", "Obst & Gemüse", "61", "1.5", "1.2", "0.2", "1", "1.2", "0", piece = "150"),
        Zeile("seed-eisbergsalat", "Eisbergsalat", "Obst & Gemüse", "59", "0.9", "1.8", "0.1", "1.2", "1.8", "0", piece = "500"),
        Zeile("seed-cherrytomate", "Cherrytomate", "Obst & Gemüse", "83", "0.9", "3", "0.2", "1.2", "2.6", "0", piece = "15"),
        Zeile("seed-sauerkraut", "Sauerkraut", "Konserven", "70", "1.5", "0.8", "0.3", "2.5", "0.8", "1"),
        Zeile("seed-kichererbsen", "Kichererbsen", "Konserven", "490", "7", "14", "2.5", "5", "1", "0.5", piece = "240"), // abgetropft; Stück = Glas
        Zeile("seed-weissebohnen", "Weiße Bohnen", "Konserven", "390", "6.5", "12.5", "0.5", "6", "0.5", "0.5"), // abgetropft
        Zeile("seed-schattenmorellen", "Schattenmorellen", "Konserven", "313", "0.7", "17", "0.1", "1", "16", "0", piece = "350"), // Stück = Glas, abgetropft
        Zeile("seed-apfelmus", "Apfelmus", "Konserven", "308", "0.2", "17", "0.1", "1.5", "16", "0", density = "1.05"),
        Zeile("seed-ajvar", "Ajvar", "Konserven", "312", "1.5", "7", "4", "2.5", "6", "1.5", density = "1.05"),
        Zeile("seed-thunfisch", "Thunfisch", "Konserven", "479", "26", "0", "1", "0", "0", "0.9"), // im eigenen Saft, abgetropft
        Zeile("seed-skyr", "Skyr", "Kühlregal", "262", "11", "4", "0.2", "0", "4", "0.1", density = "1.05", piece = "150"),
        Zeile("seed-huettenkaese", "Hüttenkäse", "Kühlregal", "416", "12.5", "2.6", "4.3", "0", "2.6", "0.7", piece = "200"),
        Zeile("seed-ricotta", "Ricotta", "Kühlregal", "620", "9", "3.5", "11", "0", "3.5", "0.3", piece = "250"),
        Zeile("seed-sahnequark", "Sahnequark", "Kühlregal", "626", "9", "3", "11.4", "0", "3", "0.1", density = "1.05", piece = "250"),
        Zeile("seed-cheddar", "Cheddar", "Kühlregal", "1668", "25", "1.3", "33", "0", "0.5", "1.8", density = "0.4"),
        Zeile("seed-ziegenkaese", "Ziegenkäse", "Kühlregal", "1228", "19", "1", "24", "0", "1", "1.5", piece = "100"),
        Zeile("seed-vanilleeis", "Vanilleeis", "Kühlregal", "874", "3.5", "24", "11", "0", "21", "0.15", density = "0.55", piece = "50"), // Stück = Kugel
        Zeile("seed-haferdrink", "Haferdrink", "Kühlregal", "193", "1", "6.7", "1.5", "0.8", "4", "0.1", NutrientBasis.PER_100_ML, density = "1.03"),
        Zeile("seed-sojadrink", "Sojadrink", "Kühlregal", "170", "3.3", "2.5", "1.8", "0.6", "2.5", "0.1", NutrientBasis.PER_100_ML, density = "1.03"),
        Zeile("seed-salami", "Salami", "Fleisch & Fisch", "1578", "20", "1", "33", "0", "0.5", "4.5", piece = "6"), // Stück = Scheibe
        Zeile("seed-chorizo", "Chorizo", "Fleisch & Fisch", "1848", "24", "2", "38", "0", "1", "3.3"),
        Zeile("seed-kasseler", "Kasseler", "Fleisch & Fisch", "624", "21", "0.5", "7", "0", "0.5", "2.3", piece = "150"),
        Zeile("seed-leberkaese", "Leberkäse", "Fleisch & Fisch", "1154", "12.5", "1", "25", "0", "0.5", "2", piece = "100"), // Stück = Scheibe
        Zeile("seed-haehnchenkeule", "Hähnchenkeule", "Fleisch & Fisch", "713", "18", "0", "11", "0", "0", "0.2", piece = "200"),
        Zeile("seed-entenbrust", "Entenbrust", "Fleisch & Fisch", "804", "19", "0", "13", "0", "0", "0.2", piece = "300"),
        Zeile("seed-garnelen", "Garnelen", "Fleisch & Fisch", "353", "19", "0", "0.8", "0", "0", "0.5", piece = "15"),
        Zeile("seed-rum", "Rum", "Getränke", "916", "0", "0", "0", "0", "0", "0", NutrientBasis.PER_100_ML, density = "0.95"), // 40 % vol
        Zeile("seed-weinbrand", "Weinbrand", "Getränke", "841", "0", "1", "0", "0", "1", "0", NutrientBasis.PER_100_ML, density = "0.95"), // 36 % vol
        Zeile("seed-wodka", "Wodka", "Getränke", "916", "0", "0", "0", "0", "0", "0", NutrientBasis.PER_100_ML, density = "0.95"), // 40 % vol
        Zeile("seed-mineralwasser", "Mineralwasser", "Getränke", "0", "0", "0", "0", "0", "0", "0", NutrientBasis.PER_100_ML, density = "1.0"),
        Zeile("seed-roestzwiebeln", "Röstzwiebeln", "Trockenwaren", "2433", "6", "39", "44", "5", "10", "1.2", density = "0.3"),
        Zeile("seed-spekulatius", "Spekulatius", "Brot & Backwaren", "1960", "6", "67", "19", "2", "32", "0.6", piece = "8"),
        Zeile("seed-butterkeks", "Butterkeks", "Brot & Backwaren", "1833", "7.5", "73", "12", "2.5", "23", "0.8", piece = "6"),
        // v10: Zutaten der Rezepte, die nach v9 noch fehlten (Gewürzmischungen, Aromen, Säfte, Lamm, Nori, Udon …).
        // Gerundete Näherungswerte (BLS/USDA), Energie aus Makros (EU-Faktoren, Alkohol 29 kJ/g).
        Zeile("seed-schwarzkuemmel", "Schwarzkümmel", "Öle & Gewürze", "1769", "18", "33", "22", "11", "2", "0.1", density = "0.55"),
        Zeile("seed-fuenfgewuerz", "Fünf-Gewürz-Pulver", "Öle & Gewürze", "1468", "10", "45", "9", "25", "3", "0.1", density = "0.45"),
        Zeile("seed-wildgewuerz", "Wildgewürz", "Öle & Gewürze", "1346", "10", "40", "8", "25", "5", "5", density = "0.45"), // Mischung mit Wacholder, Piment
        Zeile("seed-grillgewuerz", "Grillgewürz", "Öle & Gewürze", "1147", "10", "35", "6", "20", "8", "25", density = "0.5"), // Mischung mit Salz
        Zeile("seed-brotgewuerz", "Brotgewürz", "Öle & Gewürze", "1449", "15", "30", "12", "30", "2", "0.1", density = "0.4"), // Kümmel, Fenchel, Koriander, Anis
        Zeile("seed-liebstoeckel", "Liebstöckel", "Öle & Gewürze", "180", "3.7", "3", "0.7", "5", "1", "0.1", density = "0.2"), // frisch
        Zeile("seed-tabasco", "Tabasco", "Öle & Gewürze", "70", "1.3", "0.8", "0.8", "0.6", "0.1", "1.6", NutrientBasis.PER_100_ML, density = "1"),
        Zeile("seed-zitronengraspaste", "Zitronengraspaste", "Öle & Gewürze", "617", "2", "15", "8", "4", "8", "3", density = "1"),
        Zeile("seed-remoulade", "Remoulade", "Öle & Gewürze", "1973", "1", "6", "50", "0.5", "5", "1.6", density = "0.95"),
        Zeile("seed-salsa", "Salsa", "Öle & Gewürze", "151", "1.5", "6", "0.3", "1.5", "4", "1.5", density = "1.05"), // Tomatensalsa aus dem Glas
        Zeile("seed-bratensauce", "Bratensauce", "Öle & Gewürze", "143", "1", "4", "1.5", "0.3", "0.5", "1.2", NutrientBasis.PER_100_ML, density = "1"), // zubereitet
        Zeile("seed-lebensmittelfarbe", "Lebensmittelfarbe", "Backzutaten", "0", "0", "0", "0", "0", "0", "0", density = "1"), // Mengen ohne Belang
        Zeile("seed-backaroma", "Backaroma", "Backzutaten", "955", "0", "5", "0", "0", "0", "0", NutrientBasis.PER_100_ML, density = "0.95", piece = "2"), // Vanille-, Zitronen-, Bittermandelaroma; Stück = Fläschchen 2 ml
        Zeile("seed-vanilleextrakt", "Vanilleextrakt", "Backzutaten", "1017", "0.1", "12.6", "0.1", "0", "12.6", "0", NutrientBasis.PER_100_ML, density = "0.95"),
        Zeile("seed-erythrit", "Erythrit", "Backzutaten", "0", "0", "0", "0", "0", "0", "0", density = "0.8"), // Polyol ohne verwertbare Energie
        Zeile("seed-suessstoff", "Süßstoff", "Backzutaten", "0", "0", "0", "0", "0", "0", "0", density = "1"), // flüssig oder Tabletten, Mengen ohne Belang
        Zeile("seed-vanillesaucenpulver", "Vanillesaucenpulver", "Backzutaten", "1462", "0.3", "85", "0.1", "1", "0", "0.3", density = "0.6"),
        Zeile("seed-karamellsauce", "Karamellsauce", "Backzutaten", "1384", "2", "62", "8", "0", "55", "0.5", density = "1.3"),
        Zeile("seed-weingummi", "Weingummi", "Backzutaten", "1422", "6", "77", "0.2", "0.5", "47", "0.1", piece = "3"),
        Zeile("seed-schokokuesse", "Schokoküsse", "Brot & Backwaren", "1607", "3", "63", "13", "0.5", "58", "0.1", piece = "20"),
        Zeile("seed-lebkuchen", "Lebkuchen", "Brot & Backwaren", "1678", "5.5", "70", "10", "3", "40", "0.3", piece = "25"),
        Zeile("seed-reiswein", "Reiswein", "Getränke", "412", "0.5", "5", "0", "0", "2", "0.5", NutrientBasis.PER_100_ML, density = "0.98"), // Shaoxing
        Zeile("seed-marsala", "Marsala", "Getränke", "612", "0.1", "12", "0", "0", "12", "0", NutrientBasis.PER_100_ML, density = "1"),
        Zeile("seed-kirschwasser", "Kirschwasser", "Getränke", "916", "0", "0", "0", "0", "0", "0", NutrientBasis.PER_100_ML, density = "0.95"),
        Zeile("seed-ananassaft", "Ananassaft", "Getränke", "216", "0.4", "12", "0.1", "0.2", "12", "0", NutrientBasis.PER_100_ML, density = "1.05"),
        Zeile("seed-maracujasaft", "Maracujasaft", "Getränke", "236", "0.6", "13", "0.1", "0.2", "13", "0", NutrientBasis.PER_100_ML, density = "1.05"),
        Zeile("seed-sojasahne", "Sojasahne", "Kühlregal", "644", "3", "2", "15", "0.5", "1", "0.2", NutrientBasis.PER_100_ML, density = "1"), // Soja Cuisine
        Zeile("seed-cremedouble", "Crème double", "Kühlregal", "1671", "2", "2.7", "43", "0", "2.7", "0.1", density = "0.95"),
        Zeile("seed-vanillejoghurt", "Vanillejoghurt", "Kühlregal", "392", "3.5", "13", "3", "0", "12", "0.1", density = "1.05", piece = "150"), // Stück = Becher
        Zeile("seed-raeuchertofu", "Räuchertofu", "Kühlregal", "646", "16", "1.5", "9", "2", "0.5", "1.5", piece = "200"), // Stück = Packung
        Zeile("seed-veggiehack", "Veggie-Hack", "Kühlregal", "739", "18", "4", "9", "4", "1", "1.4"),
        Zeile("seed-schupfnudeln", "Schupfnudeln", "Kühlregal", "776", "4", "37", "1.5", "3", "1", "1"),
        Zeile("seed-hefeteig", "Hefeteig", "Kühlregal", "1156", "7", "47", "6", "2", "5", "1.1", piece = "400"), // Stück = Rolle
        Zeile("seed-surimi", "Surimi", "Kühlregal", "434", "7", "15", "1.5", "0.5", "6", "1.7", piece = "17"), // Stück = Stick
        Zeile("seed-haehnchenaufschnitt", "Hähnchenbrustaufschnitt", "Kühlregal", "438", "21", "1.5", "1.5", "0", "1", "2", piece = "10"), // Stück = Scheibe
        Zeile("seed-lammhack", "Lammhackfleisch", "Fleisch & Fisch", "1140", "17", "0", "23", "0", "0", "0.2"),
        Zeile("seed-lammkotelett", "Lammkotelett", "Fleisch & Fisch", "1046", "18", "0", "20", "0", "0", "0.2", piece = "80"),
        Zeile("seed-kaninchen", "Kaninchen", "Fleisch & Fisch", "560", "21", "0", "5.5", "0", "0", "0.1", piece = "1500"), // Stück = ganzes Kaninchen
        Zeile("seed-sardellen", "Sardellenfilet", "Fleisch & Fisch", "795", "25", "0", "10", "0", "0", "10", piece = "4"), // in Öl, gesalzen
        Zeile("seed-sojaschnetzel", "Sojaschnetzel", "Trockenwaren", "1304", "50", "15", "1.5", "18", "8", "0", density = "0.3"), // getrocknet
        Zeile("seed-haferkleie", "Haferkleie", "Trockenwaren", "1518", "17", "50", "7", "15", "1.5", "0", density = "0.35"),
        Zeile("seed-hefeflocken", "Hefeflocken", "Trockenwaren", "1474", "47", "20", "4.5", "21", "1", "0.1", density = "0.15"),
        Zeile("seed-nori", "Nori", "Trockenwaren", "1126", "41", "5", "1.5", "36", "0.5", "1.3", piece = "3"), // Stück = Blatt
        Zeile("seed-udon", "Udon-Nudeln", "Trockenwaren", "424", "2.6", "21", "0.4", "1", "0.3", "0.6", piece = "200"), // vorgegart; Stück = Portion
        Zeile("seed-beerenmischung", "Beerenmischung", "Obst & Gemüse", "183", "1", "7", "0.4", "4", "6", "0", density = "0.6"), // auch TK
    )

    fun zutaten(jetzt: Long): List<ZutatEntity> = zeilen.map { z ->
        val mitNaehrwerten = z.kj != null
        ZutatEntity(
            id = z.id,
            canonicalName = z.name,
            category = z.category,
            densityGPerMl = z.density?.let(::BigDecimal),
            pieceWeightG = z.piece?.let(::BigDecimal),
            nutrientBasis = if (mitNaehrwerten) z.basis else null,
            energyKj = z.kj?.let(::BigDecimal),
            protein = z.p?.let(::BigDecimal),
            carbs = z.c?.let(::BigDecimal),
            fat = z.f?.let(::BigDecimal),
            fiber = z.fib?.let(::BigDecimal),
            sugar = z.sug?.let(::BigDecimal),
            salt = z.salt?.let(::BigDecimal),
            nutrientSource = if (mitNaehrwerten) z.src ?: QUELLE else null,
            createdAt = jetzt,
            updatedAt = jetzt,
        )
    }
}

/**
 * Hat diese Zutat noch genau die Werte des Starteintrags [start]? Zeitpunkte und Version zählen nicht, Zahlen nach Wert
 * (`0.60` = `0.6`).
 */
internal fun ZutatEntity.wieStart(start: ZutatEntity): Boolean {
    fun gleich(a: BigDecimal?, b: BigDecimal?) = if (a == null || b == null) a == b else a.compareTo(b) == 0
    return id == start.id && canonicalName == start.canonicalName && category == start.category &&
        nutrientBasis == start.nutrientBasis && nutrientSource == start.nutrientSource && barcode == start.barcode &&
        gleich(densityGPerMl, start.densityGPerMl) && gleich(pieceWeightG, start.pieceWeightG) &&
        gleich(energyKj, start.energyKj) && gleich(protein, start.protein) && gleich(carbs, start.carbs) &&
        gleich(fat, start.fat) && gleich(fiber, start.fiber) && gleich(sugar, start.sugar) && gleich(salt, start.salt)
}
