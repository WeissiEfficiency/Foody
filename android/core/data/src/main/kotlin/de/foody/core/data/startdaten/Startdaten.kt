package de.foody.core.data.startdaten

import de.foody.core.data.db.ZusatzNaehrwerte
import de.foody.core.data.db.ZutatEntity
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import java.math.BigDecimal

/**
 * Kuratierter Startdatensatz generischer Lebensmittel; IDs wie in der v1 (`SeedData`). Seit Version 12 (ADR 0026,
 * Punkt 8) nimmt jede Zeile mit `bls` alle Werte ihres BLS-4.0-Eintrags ([StartdatenBls], je 100 g): Makros und die
 * übrigen Nährstoffe, Herkunft BLS mit Code. Die übrigen Zeilen behalten ihre Werte; ihr Kommentar „ohne BLS“ nennt den
 * Grund (meist Gewürze, Mischungen und Fertigprodukte, die der BLS nicht führt). Lammkeule und Hähnchenkeule kommen aus
 * anderen amtlichen Datenbanken und tragen deren Mikros. Stückgewichte und Dichten sind eigene Näherungen.
 */
object Startdaten {
    const val QUELLE = NaehrwertHerkunft.STARTDATEN_TEXT

    /** Bei Erweiterung erhöhen: neue Zeilen kommen dann auch in bestehende Installationen. */
    const val VERSION = 12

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

    /**
     * Grundwerte, die der BLS bei diesen Einträgen leer lässt, obwohl sie fachlich 0 sind (Spuren): Fett in Saft, Wein,
     * Bier, Essig und Gewürzgurke, Eiweiß in Öl und Süßstoff, Ballaststoffe in Fett, Käse, Fisch, Honig und Sirup. Als
     * „unbekannt“ machten sie jede Tages- und Rezeptsumme zur Untergrenze („mind.“); bis Startdaten 11 standen sie auf 0.
     */
    private val SPUREN: Map<Nutrient, Set<String>> = mapOf(
        Nutrient.FAT_G to setOf("P2A3000", "P210000", "R125000", "F603600", "F110600", "P163000", "G520802"),
        Nutrient.PROTEIN_G to setOf("S171000", "Q550000"),
        Nutrient.FIBER_G to setOf(
            "Q630000", "Q400000", "M176800", "S120000", "M032100", "M7A6800", "R125000", "T410100", "M5B1600", "M012200", "S151100", "M741600", "T890100", "T121902", "W561000",
        ),
    )

    /** Quellen, unter denen die Startzutat [id] noch ihre Startwerte hat: [QUELLE] und ihre frühere ([FRUEHERE_QUELLEN]). */
    internal fun startquellen(id: String): Set<String> = setOfNotNull(QUELLE, FRUEHERE_QUELLEN[id])

    /** Ist [gramm] das frühere Stückgewicht der Startzutat [id] ([FRUEHERE_STUECKGEWICHTE])? */
    internal fun fruehesStueckgewicht(id: String, gramm: BigDecimal?): Boolean =
        gramm != null && FRUEHERE_STUECKGEWICHTE[id]?.compareTo(gramm) == 0

    private data class Zeile(
        val id: String, val name: String, val category: String,
        val kj: String? = null, val p: String? = null, val c: String? = null, val f: String? = null, val fib: String? = null,
        val sug: String? = null, val salt: String? = null,
        val basis: NutrientBasis = NutrientBasis.PER_100_G, val density: String? = null, val piece: String? = null,
        /** Herkunft der Werte; ohne Angabe [QUELLE]. */
        val src: String? = null,
        /** BLS-Code: Alle Werte kommen dann aus [StartdatenBls], die Zahlen oben bleiben leer. */
        val bls: String? = null,
        /** Übrige Nährstoffe einer Zeile ohne BLS, aus ihrer Quelle [src]. */
        val weitere: Map<Nutrient, String> = emptyMap(),
    )

    private val zeilen = listOf(
        Zeile("seed-reis", "Reis (roh)", "Trockenwaren", bls = "C352000", density = "0.8"),
        Zeile("seed-nudeln", "Nudeln (roh)", "Trockenwaren", bls = "E401000"),
        // v7: Dichten für Löffelmaße (1 EL Mehl ≈ 8 g, 1 TL Zucker ≈ 4 g, 1 TL Salz ≈ 6 g)
        Zeile("seed-mehl", "Weizenmehl", "Trockenwaren", bls = "C214100", density = "0.55"),
        Zeile("seed-zucker", "Zucker", "Trockenwaren", bls = "S111000", density = "0.85"),
        Zeile("seed-milch", "Milch 3,5 %", "Kühlregal", bls = "M111300", density = "1.03"),
        Zeile("seed-butter", "Butter", "Kühlregal", bls = "Q630000", density = "0.9"),
        // v11: Stück = Ei Größe M ohne Schale (≈ 88 % von 59 g); vorher 60 g mit Schale
        Zeile("seed-ei", "Ei", "Kühlregal", bls = "E111100", piece = "52"),
        Zeile("seed-zwiebel", "Zwiebel", "Obst & Gemüse", bls = "G480100", density = "0.6", piece = "80"),
        Zeile("seed-knoblauch", "Knoblauch", "Obst & Gemüse", bls = "G490100", density = "0.6", piece = "4"),
        Zeile("seed-tomate", "Tomate", "Obst & Gemüse", bls = "G561100", density = "1.0", piece = "100"),
        Zeile("seed-dosentomate", "Dosentomaten", "Konserven", bls = "G568900", density = "1.03"),
        Zeile("seed-tomatenmark", "Tomatenmark", "Konserven", bls = "R160000", density = "1.1", piece = "200"),
        Zeile("seed-kartoffel", "Kartoffel", "Obst & Gemüse", bls = "K110100", piece = "150"),
        Zeile("seed-karotte", "Karotte", "Obst & Gemüse", bls = "G620100", piece = "80"),
        Zeile("seed-paprika", "Paprika", "Obst & Gemüse", bls = "G543100", piece = "150"),
        Zeile("seed-haehnchen", "Hähnchenbrust", "Fleisch & Fisch", bls = "V416100", piece = "150"),
        Zeile("seed-hackfleisch", "Rinderhack", "Fleisch & Fisch", bls = "U010100"),
        Zeile("seed-olivenoel", "Olivenöl", "Öle & Gewürze", bls = "Q120000", density = "0.91"),
        Zeile("seed-salz", "Salz", "Öle & Gewürze", bls = "R114000", density = "1.2"),
        // 1 TL Pfeffer gemahlen ≈ 2,3 g
        Zeile("seed-pfeffer", "Pfeffer", "Öle & Gewürze", bls = "R258100", density = "0.46", piece = "0.05"),
        Zeile("seed-kokosmilch", "Kokosmilch", "Konserven", bls = "H154000", density = "1.0"),
        Zeile("seed-currypaste", "Currypaste", "Öle & Gewürze", "540", "3", "10", "8", "3", "5", "6", density = "1.1"), // ohne BLS: BLS hat keine Currypaste
        Zeile("seed-kaese", "Gouda", "Kühlregal", bls = "M402600", density = "0.4", piece = "25"),
        // Version 2: häufige Zutaten aus importierten Rezepten (Zielnamen von IngredientCatalog)
        Zeile("seed-pflanzenoel", "Pflanzenöl", "Öle & Gewürze", "3700", "0", "0", "100", "0", "0", "0", density = "0.92"), // ohne BLS: Pflanzenöl ist eine Mischung; Raps- und Sonnenblumenöl stehen einzeln da
        Zeile("seed-wasser", "Wasser", "Getränke", bls = "N110000", density = "1.0"),
        Zeile("seed-gemuesebruehe", "Gemüsebrühe", "Öle & Gewürze", bls = "X416243", density = "1.0"),
        // v6: Fleischbrühen getrennt von Gemüsebrühe – gleiche Werte, aber nicht vegetarisch
        Zeile("seed-fleischbruehe", "Fleischbrühe", "Öle & Gewürze", bls = "Y183013", density = "1.0"),
        Zeile("seed-fleischbruehpulver", "Fleischbrühepulver", "Öle & Gewürze", bls = "R811000", density = "0.8"),
        // v4: Stück = Becher (200 g)
        Zeile("seed-sahne", "Sahne", "Kühlregal", bls = "M173800", density = "1.0", piece = "200"),
        Zeile("seed-hack-gemischt", "Hackfleisch, gemischt", "Fleisch & Fisch", bls = "U040100"),
        Zeile("seed-eigelb", "Eigelb", "Kühlregal", bls = "E112100", piece = "18"),
        // v4: Stück = Bund (≈ 30 g)
        Zeile("seed-petersilie", "Petersilie", "Obst & Gemüse", bls = "G250100", density = "0.25", piece = "30"),
        Zeile("seed-senf", "Senf", "Öle & Gewürze", bls = "R132000", density = "1.1"),
        Zeile("seed-vanillezucker", "Vanillezucker", "Trockenwaren", bls = "S114000", density = "0.85", piece = "8"),
        Zeile("seed-paprikapulver", "Paprikapulver", "Öle & Gewürze", "1200", "14", "19", "13", "35", "10", "0.1", density = "0.45"), // ohne BLS: BLS hat kein Paprikapulver
        // Version 4: häufigste Zutaten der importierten Rezepte ohne Nährwerte. Stückgewicht = übliche Einheit
        // im Rezept (Kräuter: Zweig, Milchprodukte: Becher, Hefe: Würfel, Lauch: Stange, Mozzarella: Kugel).
        Zeile("seed-lorbeer", "Lorbeerblatt", "Öle & Gewürze", "1480", "7.6", "49", "8.4", "26", "0", "0", piece = "0.2"), // ohne BLS: BLS hat kein Lorbeerblatt
        Zeile("seed-backpulver", "Backpulver", "Backzutaten", bls = "R421100", density = "0.9"),
        Zeile("seed-rotwein", "Rotwein", "Getränke", bls = "P2A3000", density = "0.99"),
        Zeile("seed-weisswein", "Weißwein", "Getränke", bls = "P210000", density = "0.99"),
        Zeile("seed-hefe", "Hefe", "Kühlregal", bls = "R459000", piece = "42"),
        Zeile("seed-trockenhefe", "Trockenhefe", "Backzutaten", bls = "R458000", density = "0.6"),
        Zeile("seed-sojasauce", "Sojasauce", "Öle & Gewürze", bls = "R143000", density = "1.15"),
        Zeile("seed-margarine", "Margarine", "Kühlregal", bls = "Q400000", density = "0.9"),
        Zeile("seed-champignons", "Champignons", "Obst & Gemüse", bls = "K701100", piece = "20"),
        Zeile("seed-chili", "Chilischote", "Obst & Gemüse", bls = "G554100", piece = "12"),
        Zeile("seed-schalotte", "Schalotte", "Obst & Gemüse", bls = "G485100", piece = "25"),
        Zeile("seed-thymian", "Thymian", "Obst & Gemüse", "440", "5.6", "10", "1.7", "14", "1.7", "0", density = "0.2", piece = "1"), // ohne BLS: BLS hat keinen Thymian
        Zeile("seed-rosmarin", "Rosmarin", "Obst & Gemüse", "500", "3.3", "6.4", "5.9", "14", "0", "0.1", density = "0.2", piece = "1.5"), // ohne BLS: BLS hat keinen Rosmarin
        Zeile("seed-lauch", "Lauch", "Obst & Gemüse", bls = "G470100", piece = "200"),
        Zeile("seed-sesamoel", "Sesamöl", "Öle & Gewürze", bls = "Q230000", density = "0.92"),
        Zeile("seed-sellerie", "Knollensellerie", "Obst & Gemüse", bls = "G660100", piece = "600"),
        Zeile("seed-puderzucker", "Puderzucker", "Backzutaten", bls = "S111100", density = "0.56"),
        Zeile("seed-schmand", "Schmand", "Kühlregal", bls = "M172700", density = "1.0", piece = "200"),
        Zeile("seed-piment", "Pimentkörner", "Öle & Gewürze", "1080", "6", "28", "8.7", "22", "0", "0.2", piece = "0.1"), // ohne BLS: BLS hat keinen Piment
        Zeile("seed-bruehpulver", "Gemüsebrühepulver", "Öle & Gewürze", bls = "R821000", density = "0.8"),
        Zeile("seed-cremefraiche", "Crème fraîche", "Kühlregal", bls = "M176800", density = "1.0", piece = "200"),
        Zeile("seed-honig", "Honig", "Backzutaten", bls = "S120000", density = "1.4"),
        Zeile("seed-staerke", "Speisestärke", "Backzutaten", bls = "C446000", density = "0.65"),
        Zeile("seed-ingwer", "Ingwer", "Obst & Gemüse", bls = "R211200", density = "0.55", piece = "30"),
        Zeile("seed-fruehlingszwiebel", "Frühlingszwiebel", "Obst & Gemüse", bls = "G482100", piece = "15"),
        Zeile("seed-chilipulver", "Chilipulver", "Öle & Gewürze", "1270", "13", "15", "14", "35", "7", "2.5", density = "0.5"), // ohne BLS: BLS hat kein Chilipulver
        Zeile("seed-quark", "Quark", "Kühlregal", bls = "M713100", density = "1.05", piece = "250"),
        Zeile("seed-parmesan", "Parmesan", "Kühlregal", bls = "M306400", density = "0.4"),
        Zeile("seed-puddingpulver", "Vanillepuddingpulver", "Backzutaten", bls = "R481100"),
        Zeile("seed-joghurt", "Joghurt", "Kühlregal", bls = "M141300", density = "1.03", piece = "150"),
        Zeile("seed-currypulver", "Currypulver", "Öle & Gewürze", "1445", "14", "25", "14", "33", "3", "0.1", density = "0.5"), // ohne BLS: BLS hat kein Currypulver
        Zeile("seed-mozzarella", "Mozzarella", "Kühlregal", bls = "M032100", piece = "125"),
        Zeile("seed-butterschmalz", "Butterschmalz", "Öle & Gewürze", bls = "Q683000", density = "0.91"),
        Zeile("seed-rindfleisch", "Rindfleisch", "Fleisch & Fisch", bls = "U171100", piece = "200"),
        Zeile("seed-schweinebraten", "Schweinebraten", "Fleisch & Fisch", bls = "U571100"),
        Zeile("seed-schweinefilet", "Schweinefilet", "Fleisch & Fisch", bls = "U611100", piece = "500"),
        Zeile("seed-kochschinken", "Kochschinken", "Fleisch & Fisch", bls = "W424000", piece = "25"), // Stück = Scheibe
        Zeile("seed-eiweiss", "Eiweiß", "Kühlregal", bls = "E113100", piece = "33"),
        Zeile("seed-mascarpone", "Mascarpone", "Kühlregal", bls = "M7A6800", piece = "250"),
        Zeile("seed-schnittlauch", "Schnittlauch", "Obst & Gemüse", bls = "G081100", density = "0.25", piece = "25"),
        Zeile("seed-pinienkerne", "Pinienkerne", "Trockenwaren", bls = "H320100", density = "0.55"),
        Zeile("seed-balsamico", "Balsamico", "Öle & Gewürze", bls = "R125000", density = "1.06"),
        Zeile("seed-semmelbroesel", "Semmelbrösel", "Trockenwaren", bls = "B821000", density = "0.45"),
        Zeile("seed-broetchen", "Brötchen", "Brot & Backwaren", bls = "B511000", piece = "60"),
        Zeile("seed-brokkoli", "Brokkoli", "Obst & Gemüse", bls = "G312100", piece = "400"),
        Zeile("seed-hokkaido", "Hokkaidokürbis", "Obst & Gemüse", bls = "G581000", piece = "1200"),
        // Version 5: weitere Zutaten der Beispielrezepte
        Zeile("seed-schweineschnitzel", "Schweineschnitzel", "Fleisch & Fisch", bls = "U541100", piece = "150"),
        Zeile("seed-putenbrust", "Putenbrust", "Fleisch & Fisch", bls = "V486100", piece = "150"),
        Zeile("seed-kalbfleisch", "Kalbfleisch", "Fleisch & Fisch", bls = "U401000", piece = "150"),
        Zeile("seed-schweinebauch", "Schweinebauch", "Fleisch & Fisch", bls = "U642100"),
        Zeile("seed-schweinshaxe", "Schweinshaxe", "Fleisch & Fisch", bls = "U693100", piece = "1200"),
        // v12: Lammkeule und Hähnchenkeule aus amtlichen Datenbanken, weil der BLS keine ganze Keule führt
        Zeile(
            "seed-lammkeule", "Lammkeule", "Fleisch & Fisch", "647", "20.2", "0", "8.2", "0", "0", "0.15", piece = "2000",
            src = "Schweizer Nährwertdatenbank (BLV) 351178: Lamm, Gigot, roh",
            weitere = mapOf(
                Nutrient.SATURATED_FAT_G to "3.9", Nutrient.ALCOHOL_G to "0", Nutrient.SODIUM_MG to "61", Nutrient.VITAMIN_A_UG to "9",
                Nutrient.VITAMIN_D_UG to "1.3", Nutrient.VITAMIN_E_MG to "0.4", Nutrient.THIAMIN_MG to "0.18", Nutrient.RIBOFLAVIN_MG to "0.06",
                Nutrient.NIACIN_MG to "10.77", Nutrient.VITAMIN_B6_MG to "0.46", Nutrient.FOLATE_UG to "6", Nutrient.VITAMIN_B12_UG to "3.61",
                Nutrient.VITAMIN_C_MG to "0", Nutrient.POTASSIUM_MG to "327", Nutrient.CALCIUM_MG to "4.7", Nutrient.MAGNESIUM_MG to "20",
                Nutrient.PHOSPHORUS_MG to "191", Nutrient.IRON_MG to "1.6", Nutrient.ZINC_MG to "3.6", Nutrient.IODINE_UG to "0.79",
            ),
        ),
        Zeile("seed-suppenhuhn", "Suppenhuhn", "Fleisch & Fisch", bls = "V434100", piece = "1500"),
        Zeile("seed-entenkeule", "Entenkeule", "Fleisch & Fisch", bls = "V465100", piece = "300"),
        Zeile("seed-wildfleisch", "Wildfleisch", "Fleisch & Fisch", bls = "V212100"),
        Zeile("seed-leber", "Leber", "Fleisch & Fisch", bls = "V531100"),
        Zeile("seed-bratwurst", "Bratwurst", "Fleisch & Fisch", bls = "W222100", piece = "100"),
        Zeile("seed-wiener", "Wiener Würstchen", "Fleisch & Fisch", bls = "W211200", piece = "50"),
        Zeile("seed-speck", "Speck", "Fleisch & Fisch", bls = "W411300", piece = "10"), // Stück = Scheibe
        Zeile("seed-rohschinken", "Rohschinken", "Fleisch & Fisch", bls = "U682700"),
        Zeile("seed-lachs", "Lachs", "Fleisch & Fisch", bls = "T410100", piece = "125"),
        Zeile("seed-kabeljau", "Kabeljau", "Fleisch & Fisch", bls = "T204100", piece = "125"),
        Zeile("seed-emmentaler", "Emmentaler", "Kühlregal", bls = "M304600", density = "0.4"),
        Zeile("seed-camembert", "Camembert", "Kühlregal", bls = "M602700", piece = "125"),
        Zeile("seed-gorgonzola", "Gorgonzola", "Kühlregal", bls = "M5B1600"),
        Zeile("seed-feta", "Feta", "Kühlregal", bls = "M012200", piece = "200"),
        Zeile("seed-frischkaese", "Frischkäse", "Kühlregal", bls = "M710800", density = "1.0", piece = "200"),
        Zeile("seed-schmelzkaese", "Schmelzkäse", "Kühlregal", bls = "M810600", piece = "200"),
        Zeile("seed-sauresahne", "Saure Sahne", "Kühlregal", bls = "M172500", density = "1.0", piece = "200"),
        Zeile("seed-buttermilch", "Buttermilch", "Kühlregal", bls = "M150000", density = "1.03"),
        Zeile("seed-zucchini", "Zucchini", "Obst & Gemüse", bls = "G582100", piece = "200"),
        Zeile("seed-gurke", "Gurke", "Obst & Gemüse", bls = "G520100", piece = "400"),
        Zeile("seed-zitrone", "Zitrone", "Obst & Gemüse", bls = "F601100", piece = "120"),
        Zeile("seed-zitronensaft", "Zitronensaft", "Obst & Gemüse", bls = "F601600", density = "1.03"),
        Zeile("seed-orange", "Orange", "Obst & Gemüse", bls = "F603100", piece = "200"),
        Zeile("seed-orangensaft", "Orangensaft", "Getränke", bls = "F603600", density = "1.04"),
        Zeile("seed-apfelsaft", "Apfelsaft", "Getränke", bls = "F110600", density = "1.04"),
        Zeile("seed-tomatensaft", "Tomatensaft", "Getränke", bls = "G560600", density = "1.03"),
        Zeile("seed-apfel", "Apfel", "Obst & Gemüse", bls = "F110100", piece = "150"),
        Zeile("seed-mango", "Mango", "Obst & Gemüse", bls = "F516100", piece = "400"),
        Zeile("seed-weintrauben", "Weintrauben", "Obst & Gemüse", bls = "F310100"),
        Zeile("seed-spinat", "Spinat", "Obst & Gemüse", bls = "G211100"),
        Zeile("seed-rucola", "Rucola", "Obst & Gemüse", bls = "G130100", piece = "100"),
        Zeile("seed-erbsen", "Erbsen", "Obst & Gemüse", bls = "G760100"),
        Zeile("seed-kidneybohnen", "Kidneybohnen", "Konserven", bls = "H742902"),
        Zeile("seed-mais", "Mais", "Konserven", bls = "G570902"),
        Zeile("seed-kohlrabi", "Kohlrabi", "Obst & Gemüse", bls = "G331100", piece = "300"),
        Zeile("seed-fenchel", "Fenchel", "Obst & Gemüse", bls = "G430100", piece = "250"),
        Zeile("seed-wirsing", "Wirsing", "Obst & Gemüse", bls = "G343100", piece = "800"),
        Zeile("seed-chinakohl", "Chinakohl", "Obst & Gemüse", bls = "G321100", piece = "800"),
        Zeile("seed-rotebete", "Rote Bete", "Obst & Gemüse", bls = "G613100", piece = "150"),
        Zeile("seed-staudensellerie", "Staudensellerie", "Obst & Gemüse", bls = "G220100", piece = "40"),
        Zeile("seed-suppengruen", "Suppengrün", "Obst & Gemüse", bls = "G093100", piece = "400"),
        Zeile("seed-petersilienwurzel", "Petersilienwurzel", "Obst & Gemüse", bls = "G670100", piece = "100"),
        Zeile("seed-basilikum", "Basilikum", "Obst & Gemüse", bls = "G061000", density = "0.2", piece = "20"),
        Zeile("seed-dill", "Dill", "Obst & Gemüse", "220", "3.5", "6", "1.1", "2", "0", "0.1", density = "0.2", piece = "20"), // ohne BLS: BLS hat keinen Dill
        Zeile("seed-zitronengras", "Zitronengras", "Obst & Gemüse", "475", "1.8", "25", "0.5", "0", "0", "0", density = "0.5", piece = "15"), // ohne BLS: BLS hat kein Zitronengras
        Zeile("seed-kakao", "Kakaopulver", "Backzutaten", bls = "S711000", density = "0.5"),
        Zeile("seed-zartbitter", "Schokolade", "Backzutaten", bls = "S570000", density = "0.5", piece = "100"),
        Zeile("seed-vollmilchschoko", "Vollmilchschokolade", "Backzutaten", bls = "S539900", piece = "100"),
        Zeile("seed-loeffelbiskuits", "Löffelbiskuits", "Backzutaten", bls = "D710200", piece = "6"),
        Zeile("seed-haselnuesse", "Haselnüsse", "Trockenwaren", bls = "H130100", density = "0.5"),
        Zeile("seed-mandeln", "Mandeln", "Trockenwaren", bls = "H210100", density = "0.45"),
        Zeile("seed-erdnuesse", "Erdnüsse", "Trockenwaren", bls = "H110600", density = "0.6"),
        Zeile("seed-erdnussbutter", "Erdnussbutter", "Trockenwaren", bls = "H880200", density = "1.0"),
        Zeile("seed-sesam", "Sesam", "Trockenwaren", bls = "H420100", density = "0.6"),
        Zeile("seed-griess", "Grieß", "Trockenwaren", bls = "C218000", density = "0.7"),
        Zeile("seed-polenta", "Polenta", "Trockenwaren", bls = "C346000", density = "0.7"),
        Zeile("seed-roggenmehl", "Roggenmehl", "Trockenwaren", bls = "C223300", density = "0.55"),
        Zeile("seed-dinkelmehl", "Dinkelmehl", "Trockenwaren", bls = "C234000", density = "0.55"),
        Zeile("seed-vollkornmehl", "Weizenvollkornmehl", "Trockenwaren", bls = "C211000", density = "0.55"),
        Zeile("seed-gnocchi", "Gnocchi", "Trockenwaren", bls = "K270000"),
        Zeile("seed-tofu", "Tofu", "Kühlregal", bls = "H861000", piece = "200"),
        Zeile("seed-ahornsirup", "Ahornsirup", "Backzutaten", bls = "S151100", density = "1.32"),
        Zeile("seed-konfituere", "Konfitüre", "Backzutaten", bls = "S132000", density = "1.3"),
        Zeile("seed-preiselbeeren", "Preiselbeeren", "Konserven", bls = "F4A1900", density = "1.2"),
        Zeile("seed-kapern", "Kapern", "Konserven", bls = "G012902", density = "0.6", piece = "60"),
        Zeile("seed-oliven", "Oliven", "Konserven", bls = "H510802", piece = "4"),
        Zeile("seed-pesto", "Pesto", "Konserven", bls = "X372012", density = "1.0", piece = "190"),
        Zeile("seed-sambal", "Sambal Oelek", "Öle & Gewürze", bls = "R146100", density = "1.1"),
        Zeile("seed-misopaste", "Misopaste", "Öle & Gewürze", bls = "H862200", density = "1.1"),
        Zeile("seed-essig", "Essig", "Öle & Gewürze", bls = "R122000", density = "1.01"),
        Zeile("seed-meerrettich", "Meerrettich", "Öle & Gewürze", bls = "G630100", density = "1.0"),
        Zeile("seed-kaffee", "Kaffee", "Getränke", bls = "N410100", density = "1.0"),
        Zeile("seed-bier", "Bier", "Getränke", bls = "P163000", density = "1.01"),
        Zeile("seed-gluehwein", "Glühwein", "Getränke", bls = "P281000", density = "1.03"),
        Zeile("seed-amaretto", "Amaretto", "Getränke", bls = "P540100", density = "1.1"),
        Zeile("seed-majoran", "Majoran", "Öle & Gewürze", "1140", "13", "20", "7", "40", "4", "0.2", density = "0.25"), // ohne BLS: BLS hat keinen Majoran
        Zeile("seed-wacholder", "Wacholderbeere", "Öle & Gewürze", "1190", "4", "30", "10", "30", "0", "0", piece = "0.1"), // ohne BLS: BLS hat keine Wacholderbeeren
        Zeile("seed-zimt", "Zimt", "Öle & Gewürze", "995", "4", "27", "1.2", "53", "2", "0", density = "0.5", piece = "3"), // ohne BLS: BLS hat keinen Zimt
        Zeile("seed-sternanis", "Sternanis", "Öle & Gewürze", "1615", "18", "35", "16", "15", "0", "0", piece = "0.3"), // ohne BLS: BLS hat keinen Sternanis
        Zeile("seed-nelke", "Nelke", "Öle & Gewürze", "1365", "6", "30", "13", "34", "2", "0.6", piece = "0.1"), // ohne BLS: BLS hat keine Gewürznelken
        Zeile("seed-muskat", "Muskat", "Öle & Gewürze", "2080", "6", "28", "36", "21", "3", "0", density = "0.5", piece = "7"), // ohne BLS: BLS hat keine Muskatnuss
        Zeile("seed-kuemmel", "Kümmel", "Öle & Gewürze", "1405", "20", "12", "15", "38", "1", "0", density = "0.45"), // ohne BLS: BLS hat keinen Kümmel
        Zeile("seed-kreuzkuemmel", "Kreuzkümmel", "Öle & Gewürze", "1785", "18", "34", "22", "11", "2", "0.4", density = "0.45"), // ohne BLS: BLS hat keinen Kreuzkümmel
        Zeile("seed-koriander", "Koriander", "Öle & Gewürze", "1425", "12", "13", "18", "42", "0", "0", density = "0.4"), // ohne BLS: BLS hat keine Koriandersamen
        Zeile("seed-kurkuma", "Kurkuma", "Öle & Gewürze", "1165", "8", "44", "3", "21", "3", "0", density = "0.5"), // ohne BLS: BLS hat keine Kurkuma
        Zeile("seed-kardamom", "Kardamom", "Öle & Gewürze", "1350", "11", "40", "7", "28", "0", "0", density = "0.5", piece = "0.2"), // ohne BLS: BLS hat keinen Kardamom
        Zeile("seed-vanilleschote", "Vanilleschote", "Backzutaten", "985", "3", "50", "0.1", "10", "12", "0", piece = "3"), // ohne BLS: BLS hat keine Vanilleschote
        Zeile("seed-knoblauchpulver", "Knoblauchpulver", "Öle & Gewürze", bls = "G490500", density = "0.5"),
        Zeile("seed-rindersteak", "Rindersteak", "Fleisch & Fisch", bls = "U131100", piece = "200"),
        Zeile("seed-rinderroulade", "Rinderroulade", "Fleisch & Fisch", bls = "U163100", piece = "150"),
        Zeile("seed-brot", "Brot", "Brot & Backwaren", "975", "7", "45", "1.2", "6", "2", "1.2", piece = "50"), // ohne BLS: „Brot“ ist keine Sorte; Roggen- und Weizenmischbrot stehen einzeln da
        Zeile("seed-gewuerzgurke", "Gewürzgurke", "Konserven", bls = "G520802", piece = "40"),
        // v8: Zutaten der importierten Rezepte ohne Nährwerte. Was der BLS nicht führt, kommt aus USDA FoodData Central
        // (gemeinfrei): Kohlenhydrate auf „verfügbar“ (ohne Ballaststoffe) umgerechnet, die Energie nach EU-Faktoren.
        Zeile("seed-salz-pfeffer", "Salz und Pfeffer", "Öle & Gewürze", bls = "R111000", density = "1.2"),
        Zeile("seed-fett", "Fett", "Öle & Gewürze", bls = "Q960000", density = "0.92"),
        Zeile("seed-kokosoel", "Kokosöl", "Öle & Gewürze", bls = "Q550000", density = "0.92"),
        Zeile("seed-maiskeimoel", "Maiskeimöl", "Öle & Gewürze", bls = "Q260000", density = "0.92"),
        Zeile("seed-erdnussoel", "Erdnussöl", "Öle & Gewürze", bls = "Q210000", density = "0.91"),
        Zeile("seed-kraeutersalz", "Kräutersalz", "Öle & Gewürze", bls = "R115000", density = "1.1"),
        Zeile("seed-wasabi", "Wasabipaste", "Öle & Gewürze", bls = "R913000", density = "1.1"),
        Zeile("seed-barbecuesauce", "Barbecuesauce", "Öle & Gewürze", bls = "X384143", density = "1.1"),
        Zeile("seed-backmalz", "Backmalz", "Backzutaten", bls = "C549000", density = "0.7"),
        Zeile("seed-mohn", "Mohn", "Backzutaten", bls = "H450100", density = "0.55"),
        Zeile("seed-gelatine", "Gelatine", "Backzutaten", bls = "R468000", piece = "1.7"),
        Zeile("seed-schokostreusel", "Schokostreusel", "Backzutaten", bls = "S660000"),
        Zeile("seed-schokopudding", "Schokoladenpuddingpulver", "Backzutaten", bls = "R481200"),
        Zeile("seed-kuchenglasur", "Kuchenglasur", "Backzutaten", bls = "R9A5200"),
        Zeile("seed-keks", "Keks", "Brot & Backwaren", bls = "D7A2000", piece = "12"),
        Zeile("seed-croutons", "Croûtons", "Brot & Backwaren", bls = "X434442"),
        Zeile("seed-kartoffelpufferteig", "Kartoffelpufferteig", "Kühlregal", bls = "K260200"),
        Zeile("seed-eierspaetzle", "Eierspätzle", "Kühlregal", bls = "X711512"),
        Zeile("seed-graukaese", "Graukäse", "Kühlregal", bls = "M730100"),
        Zeile("seed-raesskaese", "Räßkäse", "Kühlregal", bls = "M302600"),
        Zeile("seed-mangochutney", "Mangochutney", "Konserven", bls = "R144100", density = "1.3"),
        Zeile("seed-entenfond", "Entenfond", "Konserven", bls = "U981700", density = "1.0"),
        Zeile("seed-bambussprossen", "Bambussprossen", "Konserven", bls = "H610902"),
        Zeile("seed-maiskoelbchen", "Maiskölbchen", "Konserven", bls = "G570100", piece = "10"),
        Zeile("seed-sardellenpaste", "Sardellenpaste", "Konserven", bls = "T860100", density = "1.1"),
        Zeile("seed-mixed-pickles", "Mixed Pickles", "Konserven", bls = "G880602"),
        Zeile("seed-palmenherzen", "Palmenherzen", "Konserven", bls = "G440902", piece = "40"),
        Zeile("seed-sojabohnen", "Sojabohnen", "Obst & Gemüse", bls = "G750100"),
        Zeile("seed-mungosprossen", "Mungobohnensprossen", "Obst & Gemüse", bls = "H650100"),
        Zeile("seed-weisse-ruebe", "Weiße Rübe", "Obst & Gemüse", bls = "G614100", piece = "100"),
        Zeile("seed-zuckerschote", "Zuckerschote", "Obst & Gemüse", bls = "G761100", piece = "5"),
        Zeile("seed-chicoree", "Chicorée", "Obst & Gemüse", bls = "G101100", piece = "150"),
        Zeile("seed-baerlauch", "Bärlauch", "Obst & Gemüse", bls = "G492100", piece = "50"),
        Zeile("seed-okra", "Okraschote", "Obst & Gemüse", bls = "G530100", piece = "10"),
        Zeile("seed-blattsalat", "Blattsalat", "Obst & Gemüse", bls = "G105100", piece = "300"),
        Zeile("seed-kraeuter", "Kräuter", "Obst & Gemüse", bls = "G250100", density = "0.25", piece = "30"),
        Zeile("seed-johannisbeersaft", "Johannisbeersaft", "Getränke", bls = "F323600", density = "1.05"),
        Zeile("seed-wermut", "Wermut", "Getränke", bls = "P341300", density = "1.0"),
        Zeile("seed-mehlbutter", "Mehlbutter", "Kühlregal", "2274", "5.82", "36.2", "41.6", "2.65", "0.44", "0.02", src = "berechnet aus BLS 4.0 (MRI): Butter + Weizenmehl Type 405 (1:1)"), // ohne BLS: berechnet aus zwei BLS-Zeilen (Butter + Weizenmehl), keine eigene BLS-Zeile
        Zeile("seed-sauerteig", "Sauerteig", "Backzutaten", "672", "4.42", "29.6", "0.61", "8.83", "0.89", "0", src = "berechnet aus BLS 4.0 (MRI): Roggenmehl Type 1370 + Wasser (1:1)"), // ohne BLS: berechnet aus BLS-Roggenmehl und Wasser, keine eigene BLS-Zeile
        Zeile("seed-oregano", "Oregano", "Öle & Gewürze", "1100", "9", "26.4", "4.28", "42.5", "4.09", "0.06", density = "0.2", src = "USDA FoodData Central 171328: Oregano, getrocknet"), // ohne BLS: BLS hat keinen Oregano
        Zeile("seed-anis", "Anis", "Öle & Gewürze", "1606", "17.6", "35.4", "15.9", "14.6", null, "0.04", density = "0.45", src = "USDA FoodData Central 171316: Anissamen"), // ohne BLS: BLS hat keinen Anis
        Zeile("seed-fenchelsamen", "Fenchelsamen", "Öle & Gewürze", "1351", "15.8", "12.5", "14.9", "39.8", null, "0.22", density = "0.4", src = "USDA FoodData Central 171323: Fenchelsamen"), // ohne BLS: BLS hat keine Fenchelsamen
        Zeile("seed-senfkoerner", "Senfkörner", "Öle & Gewürze", "2151", "26.1", "15.9", "36.2", "12.2", "6.79", "0.03", density = "0.65", src = "USDA FoodData Central 170929: Senfsaat"), // ohne BLS: BLS hat keine Senfkörner
        Zeile("seed-natron", "Natron", "Backzutaten", "0", "0", "0", "0", "0", "0", "68.5", density = "0.9", src = "USDA FoodData Central 175040: Natron (Backsoda)"), // ohne BLS: BLS hat kein Natron
        Zeile("seed-fischsauce", "Fischsauce", "Öle & Gewürze", "148", "5.06", "3.64", "0.01", "0", "3.64", "19.6", density = "1.2", src = "USDA FoodData Central 174531: Fischsauce"), // ohne BLS: BLS hat keine Fischsauce
        Zeile("seed-austernsauce", "Austernsauce", "Öle & Gewürze", "215", "1.35", "10.6", "0.25", "0.3", "0", "6.83", density = "1.2", src = "USDA FoodData Central 174529: Austernsauce"), // ohne BLS: BLS hat keine Austernsauce
        Zeile("seed-teriyakisauce", "Teriyakisauce", "Öle & Gewürze", "366", "5.93", "15.5", "0.02", "0.1", "14.1", "9.57", density = "1.15", src = "USDA FoodData Central 171167: Teriyakisauce"), // ohne BLS: BLS hat keine Teriyakisauce
        Zeile("seed-zitronenschale", "Zitronenschale", "Obst & Gemüse", "213", "1.5", "5.4", "0.3", "10.6", "4.17", "0.01", density = "0.4", piece = "6", src = "USDA FoodData Central 167749: Zitronenschale, roh"), // ohne BLS: BLS hat keine Zitronenschale
        Zeile("seed-orangenschale", "Orangenschale", "Obst & Gemüse", "362", "1.5", "14.4", "0.2", "10.6", null, "0.01", density = "0.4", piece = "10", src = "USDA FoodData Central 169103: Orangenschale, roh"), // ohne BLS: BLS hat keine Orangenschale
        Zeile("seed-koriandergruen", "Koriandergrün", "Obst & Gemüse", "92.6", "2.13", "0.87", "0.52", "2.8", "0.87", "0.12", density = "0.2", piece = "30", src = "USDA FoodData Central 169997: Korianderblätter, roh"), // ohne BLS: BLS hat kein Koriandergrün
        Zeile("seed-strudelteig", "Strudelteig", "Kühlregal", "1220", "7.1", "50.7", "6", "1.9", "0.18", "1.21", src = "USDA FoodData Central 172791: Filoteig"), // ohne BLS: BLS hat keinen Strudel-/Filoteig
        // v9: Brot und Gebäck, häufige Zutaten der Rezepte ohne Katalogeintrag; Dichten und Stückgewichte für Löffel,
        // Scheiben, Becher.
        Zeile("seed-weissbrot", "Weißbrot", "Brot & Backwaren", bls = "B311000", piece = "30"), // Stück = Scheibe
        Zeile("seed-toastbrot", "Toastbrot", "Brot & Backwaren", bls = "B314000", piece = "25"), // Stück = Scheibe
        Zeile("seed-vollkorntoast", "Vollkorntoast", "Brot & Backwaren", bls = "B111200", piece = "28"), // Stück = Scheibe
        Zeile("seed-vollkornbrot", "Vollkornbrot", "Brot & Backwaren", bls = "B101000", piece = "50"), // Stück = Scheibe
        Zeile("seed-brezel", "Brezel", "Brot & Backwaren", bls = "B723000", piece = "80"),
        Zeile("seed-laugenbroetchen", "Laugenbrötchen", "Brot & Backwaren", bls = "B723000", piece = "70"),
        Zeile("seed-vollkornbroetchen", "Vollkornbrötchen", "Brot & Backwaren", bls = "B401000", piece = "65"),
        Zeile("seed-baguette", "Baguette", "Brot & Backwaren", bls = "B781200", piece = "250"), // Stück = ganze Stange
        Zeile("seed-ciabatta", "Ciabatta", "Brot & Backwaren", "1136", "9", "49", "3.5", "2.5", "1.5", "1.4", piece = "300"), // ohne BLS: BLS und amtliche Datenbanken haben kein Ciabatta
        Zeile("seed-croissant", "Croissant", "Brot & Backwaren", bls = "D771600", piece = "60"),
        Zeile("seed-knaeckebrot", "Knäckebrot", "Brot & Backwaren", bls = "B6A2000", piece = "10"), // Stück = Scheibe
        Zeile("seed-fladenbrot", "Fladenbrot", "Brot & Backwaren", bls = "B782100", piece = "400"),
        Zeile("seed-pitabrot", "Pitabrot", "Brot & Backwaren", bls = "B782100", piece = "70"),
        Zeile("seed-naanbrot", "Naanbrot", "Brot & Backwaren", "1244", "9", "48", "7", "2", "3.5", "1.3", piece = "90"), // ohne BLS: BLS hat kein Naanbrot
        Zeile("seed-tortilla", "Tortilla", "Brot & Backwaren", bls = "B783012", piece = "60"), // Weizentortilla/Wrap
        Zeile("seed-burgerbroetchen", "Burgerbrötchen", "Brot & Backwaren", "1174", "9", "48", "5", "2.5", "6", "1.1", piece = "60"), // ohne BLS: BLS hat keine Burgerbrötchen
        Zeile("seed-zwieback", "Zwieback", "Brot & Backwaren", bls = "D038000", piece = "10"),
        Zeile("seed-bagel", "Bagel", "Brot & Backwaren", "1096", "10", "50", "1.5", "2.5", "5", "1.1", piece = "90"), // ohne BLS: BLS hat keine Bagels
        Zeile("seed-blaetterteig", "Blätterteig", "Kühlregal", bls = "D072000", piece = "275"), // Stück = Rolle
        Zeile("seed-pizzateig", "Pizzateig", "Kühlregal", bls = "D079000", piece = "400"), // Stück = Rolle
        Zeile("seed-flammkuchenteig", "Flammkuchenteig", "Kühlregal", "1174", "7", "47", "6.5", "2", "2", "1.3", piece = "260"), // Stück = Rolle; ohne BLS: BLS hat keinen Flammkuchenteig
        Zeile("seed-haferflocken", "Haferflocken", "Trockenwaren", bls = "C133000", density = "0.4"),
        Zeile("seed-linsen", "Linsen", "Trockenwaren", bls = "H725100", density = "0.85"), // getrocknet
        Zeile("seed-couscous", "Couscous", "Trockenwaren", bls = "C119200", density = "0.7"),
        Zeile("seed-bulgur", "Bulgur", "Trockenwaren", bls = "C119100", density = "0.75"),
        Zeile("seed-quinoa", "Quinoa", "Trockenwaren", bls = "C118000", density = "0.75"),
        Zeile("seed-risottoreis", "Risottoreis", "Trockenwaren", bls = "C352000", density = "0.8"),
        Zeile("seed-rosinen", "Rosinen", "Trockenwaren", bls = "F840100", density = "0.65"),
        Zeile("seed-walnuesse", "Walnüsse", "Trockenwaren", bls = "H120100", density = "0.45"),
        Zeile("seed-cashew", "Cashewkerne", "Trockenwaren", bls = "H170100", density = "0.6"),
        Zeile("seed-sonnenblumenkerne", "Sonnenblumenkerne", "Trockenwaren", bls = "H430100", density = "0.55"),
        Zeile("seed-kuerbiskerne", "Kürbiskerne", "Trockenwaren", bls = "H310100", density = "0.55"),
        Zeile("seed-proteinpulver", "Proteinpulver", "Trockenwaren", "1667", "78", "7", "6", "0", "5", "0.5", density = "0.4"), // Molkenprotein; ohne BLS: Proteinpulver hängt vom Produkt ab
        Zeile("seed-kokosraspel", "Kokosraspel", "Backzutaten", bls = "H150400", density = "0.35"),
        Zeile("seed-marzipan", "Marzipan", "Backzutaten", bls = "S421000"), // Rohmasse
        Zeile("seed-sahnesteif", "Sahnesteif", "Backzutaten", bls = "R434000"),
        Zeile("seed-zimtzucker", "Zimtzucker", "Backzutaten", "1664", "0.1", "97", "0", "1.6", "96", "0", density = "0.85"), // ohne BLS: BLS hat keinen Zimtzucker
        Zeile("seed-saucenbinder", "Saucenbinder", "Öle & Gewürze", "2025", "1", "70", "22", "0.5", "1", "3", density = "0.6"), // ohne BLS: BLS hat keinen Soßenbinder
        Zeile("seed-ketchup", "Ketchup", "Öle & Gewürze", bls = "R141100", density = "1.15"),
        Zeile("seed-mayonnaise", "Mayonnaise", "Öle & Gewürze", bls = "Q991000", density = "0.95"), // 80 % Fett
        Zeile("seed-sweetchili", "Sweet-Chili-Sauce", "Öle & Gewürze", "874", "0.5", "50", "0.2", "1", "45", "2.5", density = "1.25"), // ohne BLS: BLS hat keine Sweet-Chili-Sauce
        Zeile("seed-worcester", "Worcestershiresauce", "Öle & Gewürze", "332", "0", "19.5", "0", "0", "10", "2.5", density = "1.1"), // ohne BLS: BLS hat keine Worcestershiresauce
        Zeile("seed-hoisin", "Hoisinsauce", "Öle & Gewürze", "901", "3.3", "41", "3.4", "2.8", "27", "4.4", density = "1.2"), // ohne BLS: BLS hat keine Hoisinsauce
        Zeile("seed-ingwerpulver", "Ingwerpulver", "Öle & Gewürze", "1399", "9", "57.5", "4.2", "14.1", "3.4", "0.1", density = "0.45"), // ohne BLS: BLS hat kein Ingwerpulver
        Zeile("seed-kraeutermischung", "Kräutermischung", "Öle & Gewürze", "1090", "9", "26", "4.3", "42", "4", "0.1", density = "0.25"), // getrocknet; ohne BLS: BLS hat keine getrocknete Kräutermischung
        Zeile("seed-garammasala", "Garam Masala", "Öle & Gewürze", "1445", "14", "25", "14", "33", "3", "0.1", density = "0.5"), // ohne BLS: BLS hat kein Garam Masala
        Zeile("seed-estragon", "Estragon", "Öle & Gewürze", "1458", "22.8", "43.8", "7.2", "7.4", "0", "0.2", density = "0.25"), // getrocknet; ohne BLS: BLS hat keinen Estragon
        Zeile("seed-salbei", "Salbei", "Obst & Gemüse", "206", "2.5", "4", "1.5", "5", "0", "0", piece = "1"), // Stück = Blatt; ohne BLS: BLS hat keinen Salbei
        Zeile("seed-minze", "Minze", "Obst & Gemüse", "164", "3.3", "1.6", "0.7", "6.8", "0", "0", piece = "2"), // Stück = Stiel; ohne BLS: BLS hat keine Minze
        Zeile("seed-banane", "Banane", "Obst & Gemüse", bls = "F503100", piece = "120"),
        Zeile("seed-birne", "Birne", "Obst & Gemüse", bls = "F130100", piece = "170"),
        Zeile("seed-pflaume", "Pflaume", "Obst & Gemüse", bls = "F220100", piece = "35"),
        Zeile("seed-pfirsich", "Pfirsich", "Obst & Gemüse", bls = "F203100", piece = "150"),
        Zeile("seed-mandarine", "Mandarine", "Obst & Gemüse", bls = "F606100", piece = "70"),
        Zeile("seed-kiwi", "Kiwi", "Obst & Gemüse", bls = "F514100", piece = "75"),
        Zeile("seed-ananas", "Ananas", "Obst & Gemüse", bls = "F501100", piece = "600"),
        Zeile("seed-erdbeeren", "Erdbeeren", "Obst & Gemüse", bls = "F301100", piece = "15"),
        Zeile("seed-himbeeren", "Himbeeren", "Obst & Gemüse", bls = "F302100"),
        Zeile("seed-heidelbeeren", "Heidelbeeren", "Obst & Gemüse", bls = "F304100"),
        Zeile("seed-kirschen", "Kirschen", "Obst & Gemüse", bls = "F211100", piece = "6"),
        Zeile("seed-granatapfel", "Granatapfelkerne", "Obst & Gemüse", bls = "F506100"),
        Zeile("seed-avocado", "Avocado", "Obst & Gemüse", bls = "F502100", piece = "150"),
        Zeile("seed-limette", "Limette", "Obst & Gemüse", bls = "F602100", piece = "60"),
        Zeile("seed-aubergine", "Aubergine", "Obst & Gemüse", bls = "G510100", piece = "300"),
        Zeile("seed-spargel", "Spargel", "Obst & Gemüse", bls = "G450100", piece = "20"), // Stück = Stange
        Zeile("seed-weisskohl", "Weißkohl", "Obst & Gemüse", bls = "G342100", piece = "1000"),
        Zeile("seed-rotkohl", "Rotkohl", "Obst & Gemüse", bls = "G341100", piece = "1000"),
        Zeile("seed-gruenebohnen", "Grüne Bohnen", "Obst & Gemüse", bls = "G710100"),
        Zeile("seed-radieschen", "Radieschen", "Obst & Gemüse", bls = "G691100", piece = "10"),
        Zeile("seed-pastinake", "Pastinake", "Obst & Gemüse", bls = "G640100", piece = "150"),
        Zeile("seed-pakchoi", "Pak Choi", "Obst & Gemüse", bls = "G324100", piece = "150"),
        Zeile("seed-eisbergsalat", "Eisbergsalat", "Obst & Gemüse", bls = "G103100", piece = "500"),
        Zeile("seed-cherrytomate", "Cherrytomate", "Obst & Gemüse", bls = "G561100", piece = "15"),
        Zeile("seed-sauerkraut", "Sauerkraut", "Konserven", bls = "G345100"),
        Zeile("seed-kichererbsen", "Kichererbsen", "Konserven", bls = "H720902", piece = "240"), // abgetropft; Stück = Glas
        Zeile("seed-weissebohnen", "Weiße Bohnen", "Konserven", bls = "H740902"), // abgetropft
        Zeile("seed-schattenmorellen", "Schattenmorellen", "Konserven", bls = "F212902", piece = "350"), // Stück = Glas, abgetropft
        Zeile("seed-apfelmus", "Apfelmus", "Konserven", bls = "F921900", density = "1.05"),
        Zeile("seed-ajvar", "Ajvar", "Konserven", bls = "G898400", density = "1.05"),
        Zeile("seed-thunfisch", "Thunfisch", "Konserven", bls = "T121902"), // im eigenen Saft, abgetropft
        Zeile("seed-skyr", "Skyr", "Kühlregal", bls = "M710100", density = "1.05", piece = "150"),
        Zeile("seed-huettenkaese", "Hüttenkäse", "Kühlregal", bls = "M711300", piece = "200"),
        Zeile("seed-ricotta", "Ricotta", "Kühlregal", bls = "M741600", piece = "250"),
        Zeile("seed-sahnequark", "Sahnequark", "Kühlregal", bls = "M713500", density = "1.05", piece = "250"),
        Zeile("seed-cheddar", "Cheddar", "Kühlregal", bls = "M303700", density = "0.4"),
        Zeile("seed-ziegenkaese", "Ziegenkäse", "Kühlregal", bls = "M6A9600", piece = "100"),
        Zeile("seed-vanilleeis", "Vanilleeis", "Kühlregal", bls = "S241000", density = "0.55", piece = "50"), // Stück = Kugel
        Zeile("seed-haferdrink", "Haferdrink", "Kühlregal", bls = "C660000", density = "1.03"),
        Zeile("seed-sojadrink", "Sojadrink", "Kühlregal", bls = "H841100", density = "1.03"),
        Zeile("seed-salami", "Salami", "Fleisch & Fisch", bls = "W140000", piece = "6"), // Stück = Scheibe
        Zeile("seed-chorizo", "Chorizo", "Fleisch & Fisch", "1848", "24", "2", "38", "0", "1", "3.3"), // ohne BLS: BLS hat keine Chorizo
        Zeile("seed-kasseler", "Kasseler", "Fleisch & Fisch", bls = "W511000", piece = "150"),
        Zeile("seed-leberkaese", "Leberkäse", "Fleisch & Fisch", bls = "W256100", piece = "100"), // Stück = Scheibe
        // v12: USDA (gemeinfrei), Energie nach EU-Faktoren. Ohne Niacin (USDA nennt es ohne Tryptophan, der BLS als
        // Niacin-Äquivalent) und ohne Jod, das USDA nicht misst.
        Zeile(
            "seed-haehnchenkeule", "Hähnchenkeule", "Fleisch & Fisch", "874", "16.4", "0.17", "16", "0", "0", "0.21", piece = "200",
            src = "USDA FoodData Central 172378: Hähnchenkeule mit Haut, roh",
            weitere = mapOf(
                Nutrient.SATURATED_FAT_G to "4.37", Nutrient.ALCOHOL_G to "0", Nutrient.SODIUM_MG to "84", Nutrient.VITAMIN_A_UG to "28",
                Nutrient.VITAMIN_D_UG to "0.1", Nutrient.VITAMIN_E_MG to "0.22", Nutrient.VITAMIN_K_UG to "2.3", Nutrient.THIAMIN_MG to "0.073",
                Nutrient.RIBOFLAVIN_MG to "0.141", Nutrient.VITAMIN_B6_MG to "0.318", Nutrient.FOLATE_UG to "4", Nutrient.VITAMIN_B12_UG to "0.56",
                Nutrient.VITAMIN_C_MG to "0.2", Nutrient.POTASSIUM_MG to "203", Nutrient.CALCIUM_MG to "9", Nutrient.MAGNESIUM_MG to "19",
                Nutrient.PHOSPHORUS_MG to "155", Nutrient.IRON_MG to "0.69", Nutrient.ZINC_MG to "1.47",
            ),
        ),
        Zeile("seed-entenbrust", "Entenbrust", "Fleisch & Fisch", "804", "19", "0", "13", "0", "0", "0.2", piece = "300"), // ohne BLS: BLS und amtliche Datenbanken haben keine rohe Entenbrust mit Haut
        Zeile("seed-garnelen", "Garnelen", "Fleisch & Fisch", bls = "T753100", piece = "15"),
        Zeile("seed-rum", "Rum", "Getränke", bls = "P741000", density = "0.95"), // 40 % vol
        Zeile("seed-weinbrand", "Weinbrand", "Getränke", bls = "P620000", density = "0.95"), // 36 % vol
        Zeile("seed-wodka", "Wodka", "Getränke", bls = "P712000", density = "0.95"), // 40 % vol
        Zeile("seed-mineralwasser", "Mineralwasser", "Getränke", bls = "N120000", density = "1.0"),
        Zeile("seed-roestzwiebeln", "Röstzwiebeln", "Trockenwaren", bls = "G860192", density = "0.3"),
        Zeile("seed-spekulatius", "Spekulatius", "Brot & Backwaren", bls = "D730600", piece = "8"),
        Zeile("seed-butterkeks", "Butterkeks", "Brot & Backwaren", bls = "D630400", piece = "6"),
        // v10: Zutaten der Rezepte, die nach v9 noch fehlten (Gewürzmischungen, Aromen, Säfte, Lamm, Nori, Udon …)
        Zeile("seed-schwarzkuemmel", "Schwarzkümmel", "Öle & Gewürze", "1769", "18", "33", "22", "11", "2", "0.1", density = "0.55"), // ohne BLS: BLS hat keinen Schwarzkümmel
        Zeile("seed-fuenfgewuerz", "Fünf-Gewürz-Pulver", "Öle & Gewürze", "1468", "10", "45", "9", "25", "3", "0.1", density = "0.45"), // ohne BLS: BLS hat kein Fünf-Gewürz-Pulver
        Zeile("seed-wildgewuerz", "Wildgewürz", "Öle & Gewürze", "1346", "10", "40", "8", "25", "5", "5", density = "0.45"), // Mischung mit Wacholder, Piment; ohne BLS: BLS hat keine Gewürzmischungen
        Zeile("seed-grillgewuerz", "Grillgewürz", "Öle & Gewürze", "1147", "10", "35", "6", "20", "8", "25", density = "0.5"), // Mischung mit Salz; ohne BLS: BLS hat keine Gewürzmischungen
        Zeile("seed-brotgewuerz", "Brotgewürz", "Öle & Gewürze", "1449", "15", "30", "12", "30", "2", "0.1", density = "0.4"), // Kümmel, Fenchel, Koriander, Anis; ohne BLS: BLS hat keine Gewürzmischungen
        Zeile("seed-liebstoeckel", "Liebstöckel", "Öle & Gewürze", "180", "3.7", "3", "0.7", "5", "1", "0.1", density = "0.2"), // frisch; ohne BLS: BLS hat keinen Liebstöckel
        Zeile("seed-tabasco", "Tabasco", "Öle & Gewürze", "70", "1.3", "0.8", "0.8", "0.6", "0.1", "1.6", NutrientBasis.PER_100_ML, density = "1"), // ohne BLS: BLS hat keine Chilisauce
        Zeile("seed-zitronengraspaste", "Zitronengraspaste", "Öle & Gewürze", "617", "2", "15", "8", "4", "8", "3", density = "1"), // ohne BLS: BLS hat keine Zitronengraspaste
        Zeile("seed-remoulade", "Remoulade", "Öle & Gewürze", bls = "Q999000", density = "0.95"),
        Zeile("seed-salsa", "Salsa", "Öle & Gewürze", "151", "1.5", "6", "0.3", "1.5", "4", "1.5", density = "1.05"), // Tomatensalsa aus dem Glas; ohne BLS: BLS hat keine Tomatensalsa
        Zeile("seed-bratensauce", "Bratensauce", "Öle & Gewürze", bls = "U990100", density = "1"), // zubereitet
        Zeile("seed-lebensmittelfarbe", "Lebensmittelfarbe", "Backzutaten", "0", "0", "0", "0", "0", "0", "0", density = "1"), // Mengen ohne Belang; ohne BLS: ohne Nährwerte
        Zeile("seed-backaroma", "Backaroma", "Backzutaten", "955", "0", "5", "0", "0", "0", "0", NutrientBasis.PER_100_ML, density = "0.95", piece = "2"), // Vanille-, Zitronen-, Bittermandelaroma; Stück = Fläschchen 2 ml; ohne BLS: BLS hat kein Backaroma
        Zeile("seed-vanilleextrakt", "Vanilleextrakt", "Backzutaten", "1017", "0.1", "12.6", "0.1", "0", "12.6", "0", NutrientBasis.PER_100_ML, density = "0.95"), // ohne BLS: BLS hat keinen Vanilleextrakt
        Zeile("seed-erythrit", "Erythrit", "Backzutaten", "0", "0", "0", "0", "0", "0", "0", density = "0.8"), // Polyol ohne verwertbare Energie; ohne BLS: BLS hat kein Erythrit
        Zeile("seed-suessstoff", "Süßstoff", "Backzutaten", bls = "S171000", density = "1"), // flüssig oder Tabletten, Mengen ohne Belang
        Zeile("seed-vanillesaucenpulver", "Vanillesaucenpulver", "Backzutaten", "1462", "0.3", "85", "0.1", "1", "0", "0.3", density = "0.6"), // ohne BLS: BLS hat kein Vanillesoßenpulver
        Zeile("seed-karamellsauce", "Karamellsauce", "Backzutaten", "1384", "2", "62", "8", "0", "55", "0.5", density = "1.3"), // ohne BLS: BLS hat nur Karamellsauce mit Milch
        Zeile("seed-weingummi", "Weingummi", "Backzutaten", bls = "S361000", piece = "3"),
        Zeile("seed-schokokuesse", "Schokoküsse", "Brot & Backwaren", bls = "S582200", piece = "20"),
        Zeile("seed-lebkuchen", "Lebkuchen", "Brot & Backwaren", bls = "D650600", piece = "25"),
        Zeile("seed-reiswein", "Reiswein", "Getränke", "412", "0.5", "5", "0", "0", "2", "0.5", NutrientBasis.PER_100_ML, density = "0.98"), // Shaoxing; ohne BLS: BLS hat keinen Reiswein
        Zeile("seed-marsala", "Marsala", "Getränke", "612", "0.1", "12", "0", "0", "12", "0", NutrientBasis.PER_100_ML, density = "1"), // ohne BLS: BLS hat keinen Marsala
        Zeile("seed-kirschwasser", "Kirschwasser", "Getränke", bls = "P752100", density = "0.95"),
        Zeile("seed-ananassaft", "Ananassaft", "Getränke", bls = "F501600", density = "1.05"),
        Zeile("seed-maracujasaft", "Maracujasaft", "Getränke", bls = "F508600", density = "1.05"),
        Zeile("seed-sojasahne", "Sojasahne", "Kühlregal", bls = "H845000", density = "1"), // Soja Cuisine
        Zeile("seed-cremedouble", "Crème double", "Kühlregal", "1671", "2", "2.7", "43", "0", "2.7", "0.1", density = "0.95"), // ohne BLS: BLS hat keine Crème double
        Zeile("seed-vanillejoghurt", "Vanillejoghurt", "Kühlregal", bls = "M2R8300", density = "1.05", piece = "150"), // Stück = Becher
        Zeile("seed-raeuchertofu", "Räuchertofu", "Kühlregal", "646", "16", "1.5", "9", "2", "0.5", "1.5", piece = "200"), // Stück = Packung; ohne BLS: BLS hat keinen Räuchertofu
        Zeile("seed-veggiehack", "Veggie-Hack", "Kühlregal", "739", "18", "4", "9", "4", "1", "1.4"), // ohne BLS: BLS hat kein Veggie-Hack
        Zeile("seed-schupfnudeln", "Schupfnudeln", "Kühlregal", bls = "E605000"),
        Zeile("seed-hefeteig", "Hefeteig", "Kühlregal", bls = "X9A6030", piece = "400"), // Stück = Rolle
        Zeile("seed-surimi", "Surimi", "Kühlregal", bls = "T890100", piece = "17"), // Stück = Stick
        Zeile("seed-haehnchenaufschnitt", "Hähnchenbrustaufschnitt", "Kühlregal", bls = "W561000", piece = "10"), // Stück = Scheibe
        Zeile("seed-lammhack", "Lammhackfleisch", "Fleisch & Fisch", "1140", "17", "0", "23", "0", "0", "0.2"), // ohne BLS: BLS hat kein Lammhackfleisch
        Zeile("seed-lammkotelett", "Lammkotelett", "Fleisch & Fisch", bls = "U727100", piece = "80"),
        Zeile("seed-kaninchen", "Kaninchen", "Fleisch & Fisch", bls = "V132100", piece = "1500"), // Stück = ganzes Kaninchen
        Zeile("seed-sardellen", "Sardellenfilet", "Fleisch & Fisch", bls = "T104702", piece = "4"), // in Öl, gesalzen
        Zeile("seed-sojaschnetzel", "Sojaschnetzel", "Trockenwaren", bls = "H765000", density = "0.3"), // getrocknet
        Zeile("seed-haferkleie", "Haferkleie", "Trockenwaren", bls = "C138000", density = "0.35"),
        Zeile("seed-hefeflocken", "Hefeflocken", "Trockenwaren", bls = "K762400", density = "0.15"),
        Zeile("seed-nori", "Nori", "Trockenwaren", bls = "G995000", piece = "3"), // Stück = Blatt
        Zeile("seed-udon", "Udon-Nudeln", "Trockenwaren", "424", "2.6", "21", "0.4", "1", "0.3", "0.6", piece = "200"), // vorgegart; Stück = Portion; ohne BLS: BLS hat keine Udon-Nudeln
        Zeile("seed-beerenmischung", "Beerenmischung", "Obst & Gemüse", bls = "F092100", density = "0.6"), // auch TK
        // v12: Sorten statt einer Sammelbezeichnung, die der BLS nicht führt (Pflanzenöl, Brot, Oliven, Hähnchenkeule)
        Zeile("seed-rapsoel", "Rapsöl", "Öle & Gewürze", bls = "Q180000", density = "0.92"),
        Zeile("seed-sonnenblumenoel", "Sonnenblumenöl", "Öle & Gewürze", bls = "Q320000", density = "0.92"),
        Zeile("seed-roggenmischbrot", "Roggenmischbrot", "Brot & Backwaren", bls = "B271000", piece = "50"), // Stück = Scheibe
        Zeile("seed-weizenmischbrot", "Weizenmischbrot", "Brot & Backwaren", bls = "B251000", piece = "50"), // Stück = Scheibe
        Zeile("seed-oliven-gruen", "Grüne Oliven", "Konserven", bls = "H510802", piece = "4"),
        Zeile("seed-oliven-schwarz", "Schwarze Oliven", "Konserven", bls = "H520800", piece = "4"),
        Zeile("seed-haehnchenunterschenkel", "Hähnchenunterschenkel", "Fleisch & Fisch", bls = "V4B5100", piece = "100"),
    )

    fun zutaten(jetzt: Long): List<ZutatEntity> = zeilen.map { z ->
        val b = z.bls?.let(StartdatenBls::lebensmittel)
        val werte: Map<Nutrient, BigDecimal> = b?.let { l ->
            l.werte + SPUREN.filterValues { l.code in it }.keys.filter { it !in l.werte }.associateWith { BigDecimal.ZERO }
        } ?: buildMap {
            listOf(
                Nutrient.ENERGY_KJ to z.kj, Nutrient.PROTEIN_G to z.p, Nutrient.CARBS_G to z.c, Nutrient.FAT_G to z.f,
                Nutrient.FIBER_G to z.fib, Nutrient.SUGAR_G to z.sug, Nutrient.SALT_G to z.salt,
            ).forEach { (n, v) -> if (v != null) put(n, BigDecimal(v)) }
            z.weitere.forEach { (n, v) -> put(n, BigDecimal(v)) }
        }
        val mitNaehrwerten = Nutrient.ENERGY_KJ in werte
        val quelle = when {
            !mitNaehrwerten -> null
            b != null -> NaehrwertHerkunft.BLS_PRAEFIX + b.name
            else -> z.src ?: QUELLE
        }
        ZutatEntity(
            id = z.id,
            canonicalName = z.name,
            category = z.category,
            densityGPerMl = z.density?.let(::BigDecimal),
            pieceWeightG = z.piece?.let(::BigDecimal),
            // Der BLS gilt je 100 g; die Dichte rechnet ml um
            nutrientBasis = if (!mitNaehrwerten) null else if (b != null) NutrientBasis.PER_100_G else z.basis,
            energyKj = werte[Nutrient.ENERGY_KJ],
            protein = werte[Nutrient.PROTEIN_G],
            carbs = werte[Nutrient.CARBS_G],
            fat = werte[Nutrient.FAT_G],
            fiber = werte[Nutrient.FIBER_G],
            sugar = werte[Nutrient.SUGAR_G],
            salt = werte[Nutrient.SALT_G],
            nutrientSource = quelle,
            createdAt = jetzt,
            updatedAt = jetzt,
            zusatz = ZusatzNaehrwerte.aus(werte),
            naehrwertHerkunft = NaehrwertHerkunft.ausQuelle(quelle),
            herkunftCode = b?.code,
        )
    }
}

/**
 * Hat diese Zutat noch genau die Werte des Starteintrags [start]? Zeitpunkte und Version zählen nicht, Zahlen nach Wert
 * (`0.60` = `0.6`).
 */
internal fun ZutatEntity.wieStart(start: ZutatEntity): Boolean {
    fun gleich(a: BigDecimal?, b: BigDecimal?) = if (a == null || b == null) a == b else a.compareTo(b) == 0
    val zusatzGleich = ZusatzNaehrwerte.NAEHRSTOFFE.all { gleich(zusatz.werte()[it], start.zusatz.werte()[it]) }
    return id == start.id && canonicalName == start.canonicalName && category == start.category &&
        nutrientBasis == start.nutrientBasis && nutrientSource == start.nutrientSource && barcode == start.barcode &&
        herkunftCode == start.herkunftCode && zusatzGleich &&
        gleich(densityGPerMl, start.densityGPerMl) && gleich(pieceWeightG, start.pieceWeightG) &&
        gleich(energyKj, start.energyKj) && gleich(protein, start.protein) && gleich(carbs, start.carbs) &&
        gleich(fat, start.fat) && gleich(fiber, start.fiber) && gleich(sugar, start.sugar) && gleich(salt, start.salt)
}
