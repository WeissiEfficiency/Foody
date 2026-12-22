package de.foody.feature.zutaten

import de.foody.core.data.zutaten.Angleichung
import de.foody.core.data.zutaten.ZutatAngaben
import de.foody.core.data.zutaten.ZutatKurz
import de.foody.core.designsystem.komponenten.OHNE_NAEHRWERTE
import de.foody.core.designsystem.komponenten.OPEN_FOOD_FACTS_LIZENZ
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.core.designsystem.komponenten.fehlendeWerte
import de.foody.core.designsystem.komponenten.markeNebenName
import de.foody.core.designsystem.komponenten.markeZurArt
import de.foody.domain.NaehrwertHerkunft

private fun anzahl(n: Int, eins: String, viele: String) = "$n ${if (n == 1) eins else viele}"

/** „unbenutzt“, „in 1 Rezept“, „in 3 Rezepten“. */
fun verwendungText(rezepte: Int): String = if (rezepte == 0) "unbenutzt" else "in ${anzahl(rezepte, "Rezept", "Rezepten")}"

/**
 * Nebenzeile im Katalog, geteilt für schmale Bildschirme: [art], [marke] (darf kürzen und entfallen), [herkunft] samt
 * fehlenden Werten und [verwendung]. [text] ist die ganze Zeile, wie sie auch vorgelesen wird.
 */
data class KatalogZeile(val art: String, val marke: String?, val herkunft: String?, val verwendung: String) {
    val text: String get() = listOfNotNull(art, marke, herkunft, verwendung).joinToString(TRENNER)
}

internal const val TRENNER = " · "

/**
 * „Zutat · BLS · in 2 Rezepten“, „Produkt · Ferrero · Open Food Facts · unbenutzt“, „Zutat · ohne Nährwerte ·
 * unbenutzt“, „… · BLS · ohne kcal · …“, wenn nur die fehlen; Werte ohne Quelle zeigen keine Herkunft. Die Marke fehlt,
 * wenn der Name sie schon nennt.
 */
fun katalogZeile(z: ZutatKurz): KatalogZeile = KatalogZeile(
    art = z.art.anzeigename(),
    marke = markeNebenName(markeZurArt(z.art, z.marke), z.name),
    herkunft = listOfNotNull(z.herkunft?.anzeigename(z.vonHand), fehlendeWerte(mitKcal = z.kcal != null, mitWerten = z.mitWerten))
        .joinToString(TRENNER).ifEmpty { null },
    verwendung = verwendungText(z.rezepte),
)

/** „Art: Zutat“, „Art: Produkt · Ferrero“. */
fun artText(a: ZutatAngaben): String = "Art: " + listOfNotNull(a.art.anzeigename(), markeZurArt(a.art, a.marke)).joinToString(TRENNER)

/**
 * „Herkunft: BLS“, bei Open Food Facts mit Lizenz und nach einer Änderung „…, von Hand geändert“; ändert das Speichern
 * sie, „Herkunft nach dem Speichern: Eigene Angabe (bisher BLS)“.
 */
fun herkunftText(a: ZutatAngaben): String {
    val herkunft = when (a.herkunft) {
        NaehrwertHerkunft.OPEN_FOOD_FACTS -> OPEN_FOOD_FACTS_LIZENZ + if (a.vonHand) NaehrwertHerkunft.VON_HAND else ""
        null -> "nicht angegeben".takeIf { a.mitWerten }
        else -> a.herkunft?.anzeigename()
    }
    val text = listOfNotNull(herkunft, OHNE_NAEHRWERTE.takeIf { !a.mitWerten }).joinToString(TRENNER)
    val bisher = a.bisher?.takeIf { it != a.herkunft || a.bisherVonHand != a.vonHand } ?: return "Herkunft: $text"
    return "Herkunft nach dem Speichern: $text (bisher ${bisher.anzeigename(a.bisherVonHand)})"
}

/** „249 Zutaten · 12 ohne Nährwerte“ (der zweite Teil nur, wenn es welche gibt; wo nur die kcal fehlen, zählt nicht). */
fun zaehlzeile(treffer: List<ZutatKurz>): String {
    val ohne = treffer.count { !it.mitWerten }
    return anzahl(treffer.size, "Zutat", "Zutaten") + if (ohne > 0) " · $ohne ohne Nährwerte" else ""
}

/** Vorschau von „Namen vereinheitlichen“: Umbenennen und Zusammenführen, höchstens [max] Zeilen, dann „und n weitere“. */
fun vorschauZeilen(a: List<Angleichung>, max: Int = 8): List<String> {
    val zeilen = a.mapNotNull {
        when (it) {
            is Angleichung.Umbenennen -> "${it.alt} → ${it.neu}"
            is Angleichung.Zusammenfuehren -> "${it.vonName} → ${it.nachName} (zusammenführen)"
            is Angleichung.KategorieErgaenzen -> null
        }
    }
    return if (zeilen.size <= max) zeilen else zeilen.take(max) + "und ${zeilen.size - max} weitere"
}

fun kategorienText(n: Int): String = anzahl(n, "Kategorie", "Kategorien") + " ergänzt"

fun angepasstText(n: Int): String = anzahl(n, "Zutat", "Zutaten") + " angepasst"

/** „Verwendet in: A, B und 1 weiteres“ – höchstens zwei Namen. */
fun verwendetInText(namen: List<String>): String {
    if (namen.isEmpty()) return "Noch in keinem Rezept"
    val rest = namen.size - 2
    val weitere = when {
        rest <= 0 -> ""
        rest == 1 -> " und 1 weiteres"
        else -> " und $rest weitere"
    }
    return "Verwendet in: " + namen.take(2).joinToString(", ") + weitere
}

fun zusammenfuehrenFrage(von: String, nach: String, rezepte: Int): String {
    val umgestellt = when (rezepte) {
        0 -> ""
        1 -> "1 Rezept wird umgestellt, "
        else -> "$rezepte Rezepte werden umgestellt, "
    }
    return "„$von“ in „$nach“ zusammenführen? $umgestellt„$von“ wird gelöscht."
}

fun inVerwendungText(rezepte: Int): String =
    "In ${anzahl(rezepte, "Rezept", "Rezepten")} verwendet. Zum Entfernen mit einer anderen Zutat zusammenführen."
