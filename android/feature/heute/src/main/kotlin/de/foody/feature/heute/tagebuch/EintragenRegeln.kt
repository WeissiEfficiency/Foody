package de.foody.feature.heute.tagebuch

import de.foody.core.data.alsIngredient
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.heute.GeplanteMahlzeit
import de.foody.core.data.heute.RezeptKurz
import de.foody.core.data.tagebuch.naehrwerte
import de.foody.core.data.zutaten.EIGENE_ANGABE
import de.foody.core.data.zutaten.Packungswerte
import de.foody.core.data.zutaten.ZutatErgebnis
import de.foody.core.data.zutaten.hinweisText
import de.foody.core.data.zutaten.nameBereinigt
import de.foody.core.data.zutaten.zahlAus
import de.foody.core.data.zutaten.zahlText
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.core.scan.PackungScan
import de.foody.domain.Dubletten
import de.foody.domain.GesagteMenge
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.Mengensatz
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.domain.Packungsgroesse
import de.foody.domain.Packungsinhalt
import de.foody.domain.Plausibilitaet
import de.foody.domain.Produktwerte
import de.foody.domain.Pruefwerte
import de.foody.domain.Quantity
import de.foody.domain.QuantityFormatter
import de.foody.domain.StueckWort
import de.foody.domain.Suchrang
import de.foody.domain.Tagebuch
import de.foody.domain.TagebuchArt
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

internal data class KatalogSicht(
    val zutaten: List<ZutatKurz>,
    val nachId: Map<String, ZutatEntity>,
    val oft: Map<String, Int> = emptyMap(),
    /** Packungsgröße je Strichcode, wie Open Food Facts sie nennt („450 g“). */
    val packungsgroessen: Map<String, String> = emptyMap(),
) {
    /** Die Namen einmal zerlegt, für jede Suche wieder (Regel 44). */
    val suchnamen: Map<String, Suchrang.Suchname> = zutaten.associate { it.id to Suchrang.Suchname(it.name) }

    /** Die Namen einmal zerlegt für „Gibt es schon“ (Regel 49); erst beim ersten Bedarf. */
    val dublettenNamen: Map<String, Dubletten.Name> by lazy { zutaten.associate { it.id to Dubletten.Name(it.name) } }
}

/** Weiter zu Bestätigen; ein Sofort-Start ist damit erledigt. */
internal fun Eingaben.bestaetigen() = copy(schritt = EintragenSchritt.BESTAETIGEN, sofort = null)

/** Erfassen mit Datum, Mahlzeit und Suche; Wahl, Felder, Packung und Foto sind verworfen. */
internal fun Eingaben.erfassenStand() =
    Eingaben(geoeffnet = geoeffnet, datum = datum, mahlzeit = mahlzeit, mahlzeitStart = mahlzeitStart, suche = suche, getippt = getippt)

/** Ein Treffer aus Suche, Geplantem oder „Zuletzt“ ist gewählt: Die Suche davor war nicht erfolglos (Regel 45). */
internal fun Eingaben.trefferGewaehlt() = copy(getippt = "")

/** Menge und Name, wenn in der Suche ein Satz wie „200 Gramm Skyr“ steht (Regel 60). */
internal val Eingaben.gesagt: GesagteMenge? get() = Mengensatz.lesen(suche)

/** Wie [gesagt], aber nicht für einen Treffer, dessen Name so anfängt: „Vier Käse Pizza“ sind nicht 4 Stück. */
internal fun Eingaben.gesagtFuer(name: String?): GesagteMenge? =
    gesagt?.takeUnless { name != null && nameBereinigt(name).startsWith(nameBereinigt(suche), ignoreCase = true) }

/** Heißt ein Treffer genau wie der Text in der Suche? Dann ist eine Zahl darin keine Menge. */
internal val EintragenZustand.genauGefunden: Boolean
    get() = nameBereinigt(eingaben.suche).let { s ->
        zuletzt.any { it.name.equals(s, ignoreCase = true) } || rezepte.any { it.titel.equals(s, ignoreCase = true) } ||
            lebensmittel.any { it.name.equals(s, ignoreCase = true) }
    }

/** Wonach gesucht wird: aus einem Satz mit Menge nur der Name (Regel 60). */
internal val Eingaben.suchname: String get() = gesagt?.name ?: suche.trim()

/**
 * Die gesagte Menge [g] für [zutat] (Regel 60): wie gesagt, eine Packung oder Dose mit ihrem Inhalt ([groesse] vom
 * Strichcode, sonst aus dem Katalog). `null`, wenn sie sich so nicht rechnen lässt; Portionen gehören zu Rezepten.
 */
internal fun gesagteMenge(g: GesagteMenge, zutat: ZutatEntity?, groesse: String?): Pair<BigDecimal, MeasureUnit>? {
    val einheit = g.einheit ?: return null
    val menge = if (einheit == MeasureUnit.PACKAGE || einheit == MeasureUnit.CAN) {
        val dose = einheit == MeasureUnit.CAN
        val ueblich = zutat?.alsIngredient()?.conversion?.let { if (dose) it.canWeightG else it.packageWeightG }
        val (inhalt, basis) = inhalt(groesse, dose)?.takeIf { it.second in einheiten(zutat) } ?: ueblich?.let { it to MeasureUnit.GRAM } ?: return null
        g.menge * inhalt to basis
    } else {
        g.menge to einheit
    }
    return menge.takeIf { it.second in einheiten(zutat) && (einheit != MeasureUnit.PIECE || stueckRechenbar(zutat)) }
}

/** Hilft ein Gewicht je Stück, [zutat] zu rechnen? Nicht bei je 100 ml ohne Dichte; ohne Energiewerte ist nichts zu rechnen. */
private fun stueckRechenbar(zutat: ZutatEntity?): Boolean = zutat?.energyKj == null ||
    Tagebuch.naehrwerteZutat(zutat.mitStueck(BigDecimal.ONE), BigDecimal.ONE, MeasureUnit.PIECE) != null

/** Wie [gesagteMenge] für eine Packung mit der Einheit [basis] (g oder ml); Stück, Scheibe und Becher kennt sie nicht. */
internal fun gesagtePackungsmenge(g: GesagteMenge, basis: MeasureUnit, groesse: String?): BigDecimal? = when (val einheit = g.einheit) {
    null -> null
    MeasureUnit.PACKAGE, MeasureUnit.CAN -> inhalt(groesse, dose = einheit == MeasureUnit.CAN)?.takeIf { it.second == basis }?.let { g.menge * it.first }
    else -> if (einheit.dimension == basis.dimension) Quantity.of(g.menge, einheit).amountIn(basis) else null
}

/** Portionen eines Rezepts aus der gesagten Menge (Regel 60): „zwei Portionen“, dazu „ein Chili“ als eine; „2 Stück“ und „300 g“ nicht. */
internal fun gesagtePortionen(g: GesagteMenge): BigDecimal? =
    g.menge.takeIf { g.einheit == null || (g.einheit == MeasureUnit.PIECE && it.compareTo(BigDecimal.ONE) == 0) }

/** Inhalt aus der Packungsgröße; eine Dose aus „6 x 330 ml“ ist eine davon. */
private fun inhalt(groesse: String?, dose: Boolean): Pair<BigDecimal, MeasureUnit>? =
    Packungsgroesse.lesen(groesse)?.let { (if (dose) it.jeTeil else it.menge) to it.einheit }

/** „200 g“, „2 Scheiben“, „1 Packung“ (Regel 60); ein Stück heißt nach dem Namen (Regel 57). [gesprochen]: für TalkBack „2 Esslöffel“. */
internal fun mengeText(g: GesagteMenge, gesprochen: Boolean = false): String {
    val eins = g.menge.compareTo(BigDecimal.ONE) == 0
    val einheit = when (val u = g.einheit) {
        null -> if (eins) "Portion" else "Portionen"
        MeasureUnit.PIECE -> StueckWort.fuer(g.name).fuer(g.menge)
        MeasureUnit.PACKAGE -> if (eins) "Packung" else "Packungen"
        MeasureUnit.CAN -> if (eins) "Dose" else "Dosen"
        else -> u.gesprochen().takeIf { gesprochen } ?: u.symbol
    }
    return "${zahlText(g.menge)} $einheit"
}

/** Packung ohne Werte zum Selbst-Ausfüllen; [code] merkt sich die Zutat beim Speichern. */
internal fun leerePackung(code: String?) = Packungswerte(null, null, emptyMap(), code, PackungScan.QUELLE_HAND)

/** Titel bzw. Name der Wahl aus den ganzen Listen, nicht den Treffern der Suche. */
internal fun auswahlName(e: Eingaben, rezepte: List<RezeptKurz>, zutaten: Map<String, ZutatEntity>, plan: List<GeplanteMahlzeit>): String? =
    when (e.weg) {
        EintragenWeg.REZEPT -> rezepte.firstOrNull { it.id == e.rezeptId }?.titel
        EintragenWeg.ZUTAT -> e.zutatId?.let(zutaten::get)?.canonicalName
        EintragenWeg.PLAN -> plan.firstOrNull { it.planEintragId == e.planEintragId }?.titel
        EintragenWeg.FREI -> null
    }

/**
 * kcal der Wahl wie [auswahlName] aus den ganzen Listen: Rezept je Portion × Portionen (kaufmännisch gerundet), Zutat
 * in Menge und Einheit, Geplantes je Portion. `null` ohne Wahl, ohne Menge > 0 oder ohne Energiewerte.
 */
internal fun kcalDazu(e: Eingaben, rezepte: List<RezeptKurz>, zutaten: Map<String, ZutatEntity>, plan: List<GeplanteMahlzeit>): Int? =
    when (e.weg) {
        EintragenWeg.REZEPT -> {
            val jePortion = rezepte.firstOrNull { it.id == e.rezeptId }?.kcalJePortion
            val portionen = zahlAus(e.portionen)?.takeIf { it.positiv() }
            if (jePortion == null || portionen == null) null else (BigDecimal(jePortion) * portionen).setScale(0, RoundingMode.HALF_UP).toInt()
        }
        EintragenWeg.ZUTAT -> {
            val zutat = e.zutatId?.let(zutaten::get)
            val menge = zahlAus(e.menge)?.takeIf { it.positiv() }
            if (zutat == null || menge == null) null else Tagebuch.naehrwerteZutat(zutat.mitStueck(stueckGewicht(e)), menge, e.einheit)?.kcal
        }
        EintragenWeg.PLAN -> plan.firstOrNull { it.planEintragId == e.planEintragId }?.kcalJePortion
        EintragenWeg.FREI -> null
    }

internal fun BigDecimal?.positiv() = this != null && signum() > 0

/** Leeres optionales Feld → `null`; sonst die Zahl (ungültig ist schon in [gueltig] ausgeschlossen). */
internal fun optional(text: String): BigDecimal? = zahlAus(text)

private fun optionalGueltig(text: String) = text.isBlank() || zahlAus(text)?.let { it.signum() >= 0 } == true

private fun optionalPositiv(text: String) = text.isBlank() || zahlAus(text).positiv()

/**
 * Portionen > 0, Menge > 0, frei mit Name und kcal ≥ 0 (ganzzahlig), Makros und Zucker leer oder ≥ 0, Menge und
 * Stückgewicht leer oder > 0; Packung: [packungGueltig].
 */
internal fun gueltig(e: Eingaben): Boolean = when (e.weg) {
    EintragenWeg.REZEPT -> e.rezeptId != null && zahlAus(e.portionen).positiv()
    EintragenWeg.ZUTAT -> e.zutatId != null && zahlAus(e.menge).positiv() && (e.einheit != MeasureUnit.PIECE || zahlAus(e.stueckG).positiv())
    EintragenWeg.PLAN -> e.planEintragId != null
    EintragenWeg.FREI if e.packung != null -> packungGueltig(e)
    EintragenWeg.FREI -> e.freiName.isNotBlank() && e.freiName.trim().length <= MAX_NAME && (e.freiKcal.trim().toIntOrNull() ?: -1) >= 0 &&
        optionalGueltig(e.freiEiweiss) && optionalGueltig(e.freiKh) && optionalGueltig(e.freiFett) && optionalGueltig(e.freiZucker) &&
        optionalPositiv(e.freiMenge) && optionalPositiv(e.freiStueckG)
}

private val HUNDERT = BigDecimal(100)
private val TAUSEND = BigDecimal(1000)

private fun imBereich(text: String, max: BigDecimal) = zahlAus(text)?.let { it.signum() >= 0 && it <= max } == true

/**
 * Wie der Zutateneditor (6e2): Name 1–200 Zeichen, Menge > 0, kcal Pflicht 0–1.000, Makros und Zucker leer oder
 * 0–100, Stückgewicht leer oder > 0.
 */
private fun packungGueltig(e: Eingaben): Boolean {
    val name = nameBereinigt(e.pName)
    return name.isNotEmpty() && name.length <= MAX_NAME && zahlAus(e.pMenge).positiv() && imBereich(e.pKcal, TAUSEND) &&
        listOf(e.pEiweiss, e.pKh, e.pFett, e.pZucker).all { it.isBlank() || imBereich(it, HUNDERT) } &&
        (e.pStueckG.isBlank() || zahlAus(e.pStueckG).positiv())
}

/** Was „Als Produkt anlegen“ speichert: Name, Werte je 100 g/ml und Stückgewicht. */
internal data class ProduktDaten(val name: String, val werte: Packungswerte, val stueckG: BigDecimal?)

/**
 * Das Produkt aus den Eingaben; `null`, solange etwas fehlt (Regel 37): gültig zum Eintragen und dazu Menge, Eiweiß,
 * Kohlenhydrate, Fett und Zucker. Mit Packung die Werte je 100 wie im Formular, das Stückgewicht nur bei je 100 g;
 * frei bzw. nach einem Foto die Werte der Menge auf 100 g umgerechnet ([Produktwerte]).
 */
internal fun produktAusEingaben(e: Eingaben): ProduktDaten? {
    if (e.weg != EintragenWeg.FREI || !gueltig(e)) return null
    if (e.packung != null) {
        if (listOf(e.pEiweiss, e.pKh, e.pFett, e.pZucker).any { it.isBlank() }) return null
        val stueck = if (e.pBasis == NutrientBasis.PER_100_G) zahlAus(e.pStueckG)?.takeIf { it.signum() > 0 } else null
        return ProduktDaten(nameBereinigt(e.pName), formularWerte(e), stueck)
    }
    val menge = zahlAus(e.freiMenge)?.takeIf { it.signum() > 0 } ?: return null
    val felder = listOf(Nutrient.PROTEIN_G to e.freiEiweiss, Nutrient.CARBS_G to e.freiKh, Nutrient.FAT_G to e.freiFett, Nutrient.SUGAR_G to e.freiZucker)
    val werte = mutableMapOf(Nutrient.ENERGY_KJ to Produktwerte.kjJe100(e.freiKcal.trim().toInt(), menge))
    for ((n, text) in felder) werte[n] = Produktwerte.je100(zahlAus(text) ?: return null, menge)
    val packung = Packungswerte(null, NutrientBasis.PER_100_G, werte, null, EIGENE_ANGABE)
    return ProduktDaten(nameBereinigt(e.freiName), packung, zahlAus(e.freiStueckG)?.takeIf { it.signum() > 0 })
}

/** Der Knopf zu den Eingaben: Text nach gleichnamiger Zutat (ohne Groß/klein) bzw. „Angelegt“, aktiv mit allen Pflichtfeldern. */
internal fun produktKnopf(e: Eingaben, zutaten: List<ZutatKurz>): ProduktKnopf {
    val name = nameBereinigt(if (e.packung != null) e.pName else e.freiName)
    val vorhanden = zutaten.firstOrNull { name.isNotEmpty() && it.name.equals(name, ignoreCase = true) }?.name
    val angelegt = e.produktId != null
    return ProduktKnopf(produktText(vorhanden, angelegt), aktiv = !angelegt && produktAusEingaben(e) != null, angelegt = angelegt)
}

/** Kennt die Zutat ihr Stückgewicht und lässt sich in Stück rechnen (bei je 100 ml braucht es die Dichte)? */
internal fun startetInStueck(z: ZutatEntity): Boolean =
    z.pieceWeightG != null && Tagebuch.naehrwerteZutat(z.alsIngredient(), BigDecimal.ONE, MeasureUnit.PIECE) != null

/** Gramm je Stück aus den Eingaben, nur beim Eintragen in Stück und wenn > 0. */
internal fun stueckGewicht(e: Eingaben): BigDecimal? =
    if (e.einheit == MeasureUnit.PIECE) zahlAus(e.stueckG)?.takeIf { it.signum() > 0 } else null

/** Die Zutat als [de.foody.domain.Ingredient], mit [stueckG] statt ihres eigenen Stückgewichts, falls angegeben. */
private fun ZutatEntity.mitStueck(stueckG: BigDecimal?) = alsIngredient().let { i ->
    if (stueckG == null) i else i.copy(conversion = i.conversion.copy(pieceWeightG = stueckG))
}

/**
 * Einheiten, in denen sich [zutat] rechnen lässt (Masse und Volumen je nach Basis und Dichte); Stück immer, weil das
 * Gewicht je Stück beim Eintragen dazukommt. Ohne Zutat oder ohne rechenbare Einheit alle.
 */
internal fun einheiten(zutat: ZutatEntity?): List<MeasureUnit> {
    val i = zutat?.alsIngredient() ?: return EINTRAGEN_EINHEITEN
    val rechenbar = EINTRAGEN_EINHEITEN.filter { u -> u != MeasureUnit.PIECE && Tagebuch.naehrwerteZutat(i, BigDecimal.ONE, u) != null }
    return if (rechenbar.isEmpty()) EINTRAGEN_EINHEITEN else EINTRAGEN_EINHEITEN.filter { it == MeasureUnit.PIECE || it in rechenbar }
}

/**
 * Menge nach dem Wechsel zur Einheit [nach] (Regel 57): Eine getippte bleibt stehen („2“, dann „Stück“). Eine nur
 * vorbelegte rechnet zwischen g und kg bzw. ml und l um; sonst beginnt sie neu mit 100 g/ml, 0,1 kg/l oder 1.
 */
internal fun mengeFuer(e: Eingaben, nach: MeasureUnit): String {
    if (e.mengeGetippt || nach == e.einheit) return e.menge
    val menge = zahlAus(e.menge)?.takeIf { it.signum() > 0 }
    if (menge != null && nach in METRISCH && e.einheit in METRISCH && nach.dimension == e.einheit.dimension) {
        return zahlText(Quantity.of(menge, e.einheit).amountIn(nach))
    }
    return when (nach) {
        MeasureUnit.GRAM, MeasureUnit.MILLILITER -> STANDARD_MENGE
        MeasureUnit.KILOGRAM, MeasureUnit.LITER -> "0,1"
        else -> "1"
    }
}

private val METRISCH = setOf(MeasureUnit.GRAM, MeasureUnit.KILOGRAM, MeasureUnit.MILLILITER, MeasureUnit.LITER)

/** Knöpfe zu einer Packung mit [inhalt]: ein Teil einer Mehrfachpackung („1 von 4“), sonst die halbe, und die ganze. */
internal fun packungsMengen(inhalt: Packungsinhalt?): List<PackungsMenge> {
    if (inhalt == null) return emptyList()
    val teil = if (inhalt.teile > 1) {
        PackungsMenge("1 von ${inhalt.teile}", inhalt.jeTeil, inhalt.einheit)
    } else {
        PackungsMenge("½ Packung", inhalt.haelfte, inhalt.einheit)
    }
    return listOf(teil, PackungsMenge("Packung", inhalt.menge, inhalt.einheit))
}

/**
 * Packungsgrößen zur Wahl (Regel 57), nur in g oder ml, die sich rechnen lassen: bei einer gescannten Packung ihre
 * eigene; bei einer Zutat die ihres Strichcodes, sonst die übliche Packung und Dose aus dem Katalog.
 */
internal fun packungsMengen(e: Eingaben, k: KatalogSicht): List<PackungsMenge> = when {
    e.weg == EintragenWeg.FREI -> gescannteMengen(e.packung, k.packungsgroessen).filter { it.einheit == packungsEinheit(e.pBasis) }
    e.weg == EintragenWeg.ZUTAT -> e.zutatId?.let(k.nachId::get)?.let { z ->
        val gescannt = packungsMengen(Packungsgroesse.lesen(z.barcode?.let(k.packungsgroessen::get)))
        val ueblich = z.alsIngredient().conversion.let { c ->
            listOfNotNull(
                c.packageWeightG?.let { PackungsMenge("Packung", it, MeasureUnit.GRAM) }, c.canWeightG?.let { PackungsMenge("Dose", it, MeasureUnit.GRAM) },
            )
        }
        val rechenbar = einheiten(z)
        listOf(gescannt, ueblich).map { l -> l.filter { it.einheit in rechenbar } }.firstOrNull { it.isNotEmpty() }
    }.orEmpty()
    else -> emptyList()
}

/** Packungsgrößen von [packung]; kennt sie ihre selbst nicht (aus „Zuletzt“), nach ihrem Strichcode in [gemerkt]. */
internal fun gescannteMengen(packung: Packungswerte?, gemerkt: Map<String, String>): List<PackungsMenge> =
    packungsMengen(Packungsgroesse.lesen(packung?.packungsgroesse ?: packung?.strichcode?.let(gemerkt::get)))

/** Die Basis der Packung bestimmt die Einheit der Menge. */
internal fun packungsEinheit(b: NutrientBasis): MeasureUnit = if (b == NutrientBasis.PER_100_ML) MeasureUnit.MILLILITER else MeasureUnit.GRAM

/**
 * Packungswerte, wie sie im Formular stehen: kJ nach der Energie-Regel ([Packungswerte.kjFuer]), Eiweiß, KH, Fett und
 * Zucker aus den Feldern (leer → keiner), alles andere (Ballaststoffe, Salz) unverändert aus der Packung. Weichen Werte
 * oder Basis von einer Packung aus Open Food Facts ab, sagt die Quelle „von Hand geändert“ (Regel 42).
 */
internal fun formularWerte(e: Eingaben): Packungswerte {
    val p = requireNotNull(e.packung)
    val werte = p.werte.toMutableMap()
    val felder = listOf(
        Nutrient.ENERGY_KJ to p.kjFuer(e.pKcal),
        Nutrient.PROTEIN_G to zahlAus(e.pEiweiss),
        Nutrient.CARBS_G to zahlAus(e.pKh),
        Nutrient.FAT_G to zahlAus(e.pFett),
        Nutrient.SUGAR_G to zahlAus(e.pZucker),
    )
    for ((n, wert) in felder) if (wert == null) werte.remove(n) else werte[n] = wert
    val vonHand = e.pBasis != (p.basis ?: NutrientBasis.PER_100_G) ||
        felder.any { (n, wert) -> p.werte[n].let { alt -> if (alt == null || wert == null) alt != wert else alt.compareTo(wert) != 0 } }
    val quelle = if (vonHand && p.quelle == Packungswerte.QUELLE_OFF) NaehrwertHerkunft.mitVonHand(p.quelle) else p.quelle
    return p.copy(basis = e.pBasis, werte = werte, quelle = quelle)
}

/**
 * Ein freier Eintrag aus einer Packung (Open Food Facts, Foto der Nährwerttabelle, von Hand mit Strichcode) unter
 * „Zuletzt“ als Packung je 100 g bzw. ml zurückgerechnet (Regel 38): So trägt ihn Eintragen wieder mit Herkunft,
 * Strichcode und allen festgehaltenen Werten ein, und eine andere Menge rechnet sie mit. `null` für andere Einträge
 * und ohne Menge in g oder ml.
 */
internal fun alsPackung(e: TagebuchEintragEntity): Packungswerte? {
    val quelle = when (e.herkunft) {
        NaehrwertHerkunft.OPEN_FOOD_FACTS -> Packungswerte.QUELLE_OFF
        NaehrwertHerkunft.NAEHRWERTTABELLE -> NaehrwertHerkunft.FOTO_TEXT
        else -> PackungScan.QUELLE_HAND.takeIf { e.herkunftCode != null && e.herkunft == NaehrwertHerkunft.EIGENE_ANGABE }
    }
    val basis = when (e.einheit) {
        MeasureUnit.GRAM -> NutrientBasis.PER_100_G
        MeasureUnit.MILLILITER -> NutrientBasis.PER_100_ML
        else -> null
    }
    val menge = e.menge
    if (e.art != TagebuchArt.FREI || quelle == null || basis == null || menge == null || menge.signum() <= 0) return null
    val w = Tagebuch.skaliert(TagebuchArt.ZUTAT, e.naehrwerte(), menge, BigDecimal(100))
    val werte = buildMap {
        w.energieKj?.let { put(Nutrient.ENERGY_KJ, it) }
        w.eiweiss?.let { put(Nutrient.PROTEIN_G, it) }
        w.kohlenhydrate?.let { put(Nutrient.CARBS_G, it) }
        w.fett?.let { put(Nutrient.FAT_G, it) }
        w.zucker?.let { put(Nutrient.SUGAR_G, it) }
        putAll(w.weitere)
    }
    return Packungswerte(e.name, basis, werte, e.herkunftCode, quelle)
}

/** Menge eines Eintrags, auch unter „Zuletzt & oft“: „2 Portionen“ beim Rezept, sonst mit Einheit („250 g“, „2 Scheiben“); `null` ohne. */
internal fun mengeText(e: TagebuchEintragEntity): String? = when (e.art) {
    TagebuchArt.REZEPT -> e.portionen?.let { p -> zahlText(p) + if (p.compareTo(BigDecimal.ONE) == 0) " Portion" else " Portionen" }
    TagebuchArt.ZUTAT, TagebuchArt.FREI -> e.menge?.let { m ->
        when (val u = e.einheit) {
            null -> null
            MeasureUnit.PIECE -> "${zahlText(m.setScale(2, RoundingMode.HALF_UP))} ${StueckWort.fuer(e.name).fuer(m)}"
            // Drei Stellen: 0,125 kg sind nicht 0,13 kg
            MeasureUnit.KILOGRAM, MeasureUnit.LITER -> "${zahlText(m.setScale(3, RoundingMode.HALF_UP))} ${u.symbol}"
            else -> QuantityFormatter.format(Quantity.of(m, u), u)
        }
    }
}

/**
 * Nebenzeile eines Eintrags in der Mahlzeitkarte (Regel 43): Herkunft der Werte, „geschätzt“ (geschätztes Stückgewicht)
 * und die Menge, etwa „BLS · 80 g“, „Rezept · 2 Portionen“; Einträge von vor V4 haben keine Herkunft und zeigen nur die
 * Menge. `null`, wenn nichts davon bekannt ist.
 */
internal fun herkunftZeile(e: TagebuchEintragEntity): String? = listOfNotNull(
    e.herkunft?.anzeigename(),
    "geschätzt".takeIf { e.geschaetzt && e.herkunft != NaehrwertHerkunft.KI_SCHAETZUNG },
    mengeText(e),
).joinToString(" · ").ifEmpty { null }

/** Makro eines Eintrags fürs Formular, aufs Zehntel (berechnete Werte haben mehr Stellen). */
internal fun zehntelText(wert: BigDecimal?): String = zahlText(wert?.setScale(1, RoundingMode.HALF_UP))

/**
 * Werte zum Prüfen (Regel 40), nur auf dem freien Weg: bei einer Packung je 100 die Felder und, was die Packung darüber
 * hinaus mitbringt (Ballaststoffe, Salz, gesättigte Fettsäuren, Alkohol, Natrium); frei die Felder für die Menge in g
 * (ohne Menge, und je 100 ml, wird das Gewicht nicht verglichen: Sirup wiegt mehr als 100 g je 100 ml). Sonst `null`:
 * Katalog, BLS, Rezept und Plan prüft niemand nach.
 */
internal fun pruefwerte(e: Eingaben): Pruefwerte? {
    if (e.weg != EintragenWeg.FREI) return null
    val p = e.packung ?: return Pruefwerte(
        kcal = zahlAus(e.freiKcal), eiweiss = zahlAus(e.freiEiweiss), kohlenhydrate = zahlAus(e.freiKh), fett = zahlAus(e.freiFett),
        zucker = zahlAus(e.freiZucker), menge = zahlAus(e.freiMenge)?.takeIf { it.signum() > 0 },
    )
    return Pruefwerte(
        kcal = zahlAus(e.pKcal), eiweiss = zahlAus(e.pEiweiss), kohlenhydrate = zahlAus(e.pKh), fett = zahlAus(e.pFett),
        zucker = zahlAus(e.pZucker), ballaststoffe = p.werte[Nutrient.FIBER_G], salz = p.werte[Nutrient.SALT_G],
        gesaettigte = p.werte[Nutrient.SATURATED_FAT_G], alkohol = p.werte[Nutrient.ALCOHOL_G], natriumMg = p.werte[Nutrient.SODIUM_MG],
        menge = BigDecimal(100).takeIf { e.pBasis == NutrientBasis.PER_100_G },
    )
}

/**
 * Werte prüfen in Bestätigen (Regel 40, V9): je Auffälligkeit eine Zeile, leer, wenn nichts auffällt. Die Zeilen stehen
 * unter den Werten; „Eintragen“ und „Als Produkt anlegen“ fragen dann erst nach ([WertePruefung]).
 */
internal fun werteHinweise(e: Eingaben): List<String> {
    val w = pruefwerte(e) ?: return emptyList()
    return Plausibilitaet.pruefen(w).map { hinweisText(it, jeHundert = e.packung != null) }
}

/**
 * „Gibt es schon“ (V9, keine Dubletten): die Zutat, die vor „Als Produkt anlegen“ vorgeschlagen wird – gleicher
 * Strichcode der Packung oder sehr ähnlicher Name ([Dubletten]). Ein Name aus [packungVom] zählt nicht: Er sagt nichts
 * über das Produkt. `null`, wenn keine passt.
 */
internal fun dublette(e: Eingaben, k: KatalogSicht): ZutatKurz? {
    val name = nameBereinigt(if (e.packung != null) e.pName else e.freiName).takeUnless(::istPackungVom).orEmpty()
    val code = e.packung?.strichcode
    if (name.isEmpty() && code.isNullOrBlank()) return null
    return Dubletten.finden(name, code, k.zutaten, { k.dublettenNamen.getValue(it.id) }) { k.nachId[it.id]?.barcode }
}

/**
 * Was „Als Produkt anlegen“ noch fehlt, solange „Eintragen“ schon geht (Regel 37): leere Pflichtfelder in der Reihenfolge
 * des Formulars, etwa „Zum Anlegen fehlt: Fett, Zucker“; `null`, wenn sich anlegen lässt oder Eintragen selbst nicht geht.
 */
internal fun produktFehlt(e: Eingaben): String? {
    if (e.weg != EintragenWeg.FREI || !gueltig(e) || produktAusEingaben(e) != null) return null
    val packung = e.packung != null
    val felder = buildList {
        if (!packung && zahlAus(e.freiMenge)?.signum()?.let { it > 0 } != true) add("Menge")
        if ((if (packung) e.pEiweiss else e.freiEiweiss).isBlank()) add("Eiweiß")
        if ((if (packung) e.pKh else e.freiKh).isBlank()) add("Kohlenhydrate")
        if ((if (packung) e.pFett else e.freiFett).isBlank()) add("Fett")
        if ((if (packung) e.pZucker else e.freiZucker).isBlank()) add("Zucker")
    }
    return if (felder.isEmpty()) "Zum Anlegen passt noch ein Wert nicht" else "Zum Anlegen fehlt: ${felder.joinToString()}"
}

/** Was nach „Als Produkt anlegen“ unter dem Knopf steht, wenn nichts angelegt wurde; `null` bei Erfolg. */
internal fun anlegenMeldung(r: ZutatErgebnis): String? = when (r) {
    is ZutatErgebnis.Gespeichert -> null
    is ZutatErgebnis.Ungueltig -> r.fehler.values.firstOrNull()?.let { "Nicht angelegt: $it" } ?: "Nicht angelegt"
    is ZutatErgebnis.NameVergeben -> "Nicht angelegt: „${r.name}“ gibt es schon"
    else -> "Nicht angelegt"
}

/** „Packung vom 16.12.“ nach dem Tag des Eintrags (V8, Regel 48). */
internal fun packungVom(datum: LocalDate): String = "Packung vom ${datum.dayOfMonth}.${datum.monthValue}."

private val PACKUNG_VOM = Regex("""Packung vom \d{1,2}\.\d{1,2}\.( \(\d+\))?""")

/** Ein Name, wie ihn [namensVorschlag] aus dem Datum macht: „Packung vom 16.12.“, auch mit „(2)“. */
internal fun istPackungVom(name: String): Boolean = PACKUNG_VOM.matches(name)

/**
 * Namensvorschlag einer Packung ohne Namen (V8, Regel 48): der zuletzt gesuchte Text [getippt] (bereinigt, höchstens
 * [max] Zeichen), sonst [packungVom], bei Bedarf mit „(2)“, „(3)“ … Nie ein Name, den schon eine Zutat trägt
 * ([vergeben]): „Als Produkt anlegen“ überschriebe sie sonst ohne bewusstes Tippen.
 */
internal fun namensVorschlag(getippt: String, datum: LocalDate, max: Int, vergeben: (String) -> Boolean): String {
    nameBereinigt(getippt).take(max).takeIf { it.isNotEmpty() && !vergeben(it) }?.let { return it }
    val basis = packungVom(datum)
    return (sequenceOf(basis) + generateSequence(2) { it + 1 }.map { "$basis ($it)" }).first { !vergeben(it) }
}
