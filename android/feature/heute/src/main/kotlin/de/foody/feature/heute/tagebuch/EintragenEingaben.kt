package de.foody.feature.heute.tagebuch

import androidx.lifecycle.SavedStateHandle
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.heute.GeplanteMahlzeit
import de.foody.core.data.heute.RezeptKurz
import de.foody.core.data.zutaten.Packungswerte
import de.foody.core.data.zutaten.nameBereinigt
import de.foody.core.data.zutaten.zahlAus
import de.foody.core.data.zutaten.zahlText
import de.foody.domain.BlsTreffer
import de.foody.domain.FotoVorschlag
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.NutrientBasis
import de.foody.domain.StueckSchaetzung
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

enum class EintragenWeg { REZEPT, ZUTAT, PLAN, FREI }

/** Erfassen: suchen, fotografieren, scannen oder Geplantes wählen. Bestätigen: die Wahl prüfen und eintragen. */
enum class EintragenSchritt { ERFASSEN, BESTAETIGEN }

data class ZutatKurz(val id: String, val name: String)

/** Eingaben der Seite; Zahlen als Text, wie getippt. Serializable: Sie liegen im SavedStateHandle (Prozessende). */
data class Eingaben(
    /**
     * `true`, sobald [EintragenViewModel.oeffnen] lief. Vorher (etwa im Startwert von [EintragenViewModel.zustand],
     * bevor er rechnet) gelten die Angaben des Ziels.
     */
    val geoeffnet: Boolean = false,
    val schritt: EintragenSchritt = EintragenSchritt.ERFASSEN,
    /** Kamera bzw. Scanner gleich beim Öffnen; bricht der Nutzer sie ab, geht die Seite zu. `null`, sobald etwas kam. */
    val sofort: SofortStart? = null,
    val datum: LocalDate = LocalDate.EPOCH,
    val mahlzeit: Mahlzeit = Mahlzeit.ABENDESSEN,
    /** Mahlzeit beim Öffnen; „Zurück“ aus Geplantem stellt sie wieder her (Geplantes nimmt die des Plans). */
    val mahlzeitStart: Mahlzeit = Mahlzeit.ABENDESSEN,
    val weg: EintragenWeg = EintragenWeg.REZEPT,
    val suche: String = "",
    /**
     * Was zuletzt gesucht (aus einem Satz mit Menge nur der Name, Regel 60) und noch nicht über einen Treffer gewählt
     * wurde (Regel 45); leer nach einer Wahl. Anders als [suche], das auch der Name eines gewählten Treffers sein kann.
     */
    val getippt: String = "",
    /** Menge aus dem Satz in der Suche („2 Becher“), die sich für den gewählten Treffer nicht umrechnen lässt (Regel 60). */
    val mengeOffen: String? = null,
    val rezeptId: String? = null,
    val portionen: String = "1",
    val zutatId: String? = null,
    val menge: String = "",
    /** [menge] selbst getippt, nicht vorbelegt oder als Packungsgröße gewählt: Dann lässt ein Wechsel der Einheit sie stehen ([mengeFuer]). */
    val mengeGetippt: Boolean = false,
    val einheit: MeasureUnit = MeasureUnit.GRAM,
    /**
     * Gramm je Stück, solange in Stück eingetragen wird: vorbelegt mit dem der Zutat, sonst geschätzt
     * ([StueckSchaetzung]); änderbar, die Zutat merkt sich den Wert beim Speichern.
     */
    val stueckG: String = "",
    val planEintragId: String? = null,
    val freiName: String = "",
    val freiKcal: String = "",
    val freiEiweiss: String = "",
    val freiKh: String = "",
    val freiFett: String = "",
    /** Zucker in g, optional; die Fotoerkennung schätzt ihn nicht, das Feld bleibt nach einem Foto, wie es ist. */
    val freiZucker: String = "",
    /** Menge in g, für die kcal und Werte gelten; zum Eintragen optional, zum Anlegen nötig. Nach einem Foto geschätzt. */
    val freiMenge: String = "",
    /** Gramm je Stück fürs Produkt, optional. */
    val freiStueckG: String = "",
    /** Gescannte Packung auf dem Weg [EintragenWeg.FREI] (Phase 6e3); die p-Felder sind ihr Formular, Werte je 100 g/ml. */
    val packung: Packungswerte? = null,
    val pName: String = "",
    val pMenge: String = "",
    val pBasis: NutrientBasis = NutrientBasis.PER_100_G,
    val pKcal: String = "",
    val pEiweiss: String = "",
    val pKh: String = "",
    val pFett: String = "",
    /** Zucker je 100 g/ml; zum Eintragen optional, zum Anlegen nötig. */
    val pZucker: String = "",
    /** Gramm je Stück fürs Produkt, optional (nur bei je 100 g). */
    val pStueckG: String = "",
    /**
     * Die Zutat, die „Als Produkt anlegen“ aus diesen Eingaben angelegt bzw. aktualisiert hat; „Eintragen“ trägt dann
     * sie ein. Jede Änderung an Name, Menge oder Werten setzt es zurück (der Knopf zeigt wieder „aktualisieren“).
     */
    val produktId: String? = null,
    /** Vorschlag der Fotoerkennung; markiert die freien Felder, solange sie dem angezeigten Wert gleichen. */
    val foto: FotoStand? = null,
    /** Freie Angabe aus einer KI-Schätzung unter „Zuletzt“ (Regel 38): Sie bleibt beim erneuten Eintragen geschätzt. */
    val freiGeschaetzt: Boolean = false,
    /** Strichcode der Packung, für die „Nehmen“ die Zutat [strichcodeFuer] gewählt hat (Regel 49); kommt beim Eintragen an sie. */
    val strichcodeNehmen: String? = null,
    val strichcodeFuer: String? = null,
    /** Was der Nutzer zum Foto sagt („Reis, Hähnchen“), für „Mit Hinweis erkennen“. */
    val fotoAngabe: String = "",
    /** Uri des Fotos fürs Vorschaubild in Bestätigen. */
    val fotoBild: String? = null,
    /** Datei des Kamerafotos; gelöscht bei „Zurück“ und wenn die Seite endet. */
    val fotoDatei: String? = null,
) : java.io.Serializable

/**
 * Vorschlag der Fotoerkennung (Phase 6): [modell] wie erkannt (Schlüssel fürs Gedächtnis), [basis] die
 * Ausgangswerte – die eigenen vom letzten Mal, wenn [ausGedaechtnis] –, [gramm] die Menge, für die die Felder gerechnet
 * sind (anfangs die geschätzte bzw. gemerkte; ohne sie rechnet nichts um).
 */
data class FotoStand(
    val modell: FotoVorschlag,
    val basis: FotoVorschlag,
    val ausGedaechtnis: Boolean,
    val gramm: Int? = basis.gramm,
) : java.io.Serializable {
    /**
     * Was in den Feldern steht bzw. stand: [basis] für die [gramm]. Die Menge bleibt die geschätzte: Selbst getippte
     * Gramm sind keine Schätzung mehr.
     */
    val angezeigt: FotoWerte get() = (gramm?.let(basis::fuerGramm) ?: basis).werte().copy(menge = basis.gramm?.toString().orEmpty())
}

/** Vorschlag der Fotoerkennung als Feldtexte (`""`: kein Wert geliefert). */
data class FotoWerte(val name: String, val kcal: String, val eiweiss: String, val kh: String, val fett: String, val menge: String = "")

/** Feldtexte: Name bereinigt und höchstens 200 Zeichen, Zahlen wie getippt (mit Komma). */
internal fun FotoVorschlag.werte() = FotoWerte(
    nameBereinigt(name).take(MAX_NAME), kcal?.toString().orEmpty(), zahlText(eiweiss), zahlText(kohlenhydrate), zahlText(fett),
    gramm?.toString().orEmpty(),
)

/** Gramm aus dem Mengenfeld, ganzzahlig gerundet; `null`, wenn leer, ungültig oder nicht über 0. */
internal fun grammAus(text: String): Int? =
    zahlAus(text)?.setScale(0, RoundingMode.HALF_UP)?.toInt()?.takeIf { it > 0 }

/** Selbst eingetragene (gewogene) Menge in g; `null`, solange das Feld leer ist oder noch die Schätzung aus dem Foto zeigt. */
internal fun eigeneMenge(e: Eingaben): Int? = grammAus(e.freiMenge)?.takeUnless { wieImFoto(e.freiMenge, e.foto?.angezeigt?.menge) }

/** Markiert, solange das Feld dem Vorschlag aus dem Foto gleicht (und der Vorschlag den Wert hatte). */
internal fun wieImFoto(feld: String, foto: String?) = !foto.isNullOrEmpty() && feld.trim() == foto

/** „Geschätzt aus dem Foto – bitte prüfen“, solange noch ein Feld dem Vorschlag gleicht. */
internal fun fotoHinweis(e: Eingaben): Boolean {
    val f = e.foto?.angezeigt ?: return false
    return listOf(e.freiName to f.name, e.freiKcal to f.kcal, e.freiEiweiss to f.eiweiss, e.freiKh to f.kh, e.freiFett to f.fett, e.freiMenge to f.menge)
        .any { (feld, wert) -> wieImFoto(feld, wert) }
}

/** Eingaben plus Trefferlisten, geordnet nach Regel 44, höchstens [MAX_TREFFER]. */
data class EintragenZustand(
    val eingaben: Eingaben,
    val rezepte: List<RezeptKurz>,
    /** Katalog, BLS und Open Food Facts gemeinsam geordnet (Regel 44, 46). */
    val lebensmittel: List<Lebensmitteltreffer>,
    val plan: List<GeplanteMahlzeit>,
    /** Knopf „Als Produkt anlegen“ auf dem Weg [EintragenWeg.FREI] (Packung, Foto, frei); sonst `null`. */
    val produkt: ProduktKnopf? = null,
    /** Ersatzwort, wenn die ganze Suche nichts fand und [lebensmittel] Treffer für dieses Wort sind (Regel 44). */
    val ersatzFuer: String? = null,
    /** Titel des gewählten Rezepts bzw. Geplanten oder Name der Zutat; `null` bei [EintragenWeg.FREI] oder ohne Wahl. */
    val auswahlName: String? = null,
    /** kcal, die der Eintrag dazubringt (Rezept × Portionen, Zutat in der Menge, Geplantes je Portion); sonst `null`. */
    val kcalDazu: Int? = null,
    /** Einheiten der gewählten Zutat, in denen sich ihre Werte rechnen lassen; Stück immer (mit [Eingaben.stueckG]). */
    val einheiten: List<MeasureUnit> = EINTRAGEN_EINHEITEN,
    /** Bekannte Packungsgrößen zum Antippen, für die gewählte Zutat bzw. die gescannte Packung (Regel 57). */
    val packungsMengen: List<PackungsMenge> = emptyList(),
    /** Die Zutat kennt kein eigenes Stückgewicht: [Eingaben.stueckG] ist geschätzt bzw. noch leer. */
    val stueckGeschaetzt: Boolean = false,
    /** „Zuletzt“: die jüngsten Einträge zum erneuten Eintragen (Regel 38), nur ohne Suchtext. */
    val zuletzt: List<TagebuchEintragEntity> = emptyList(),
    /** Die Markensuche zum Suchtext kam nicht durch (offline, zu viele Suchen); sonst `null`. */
    val offHinweis: String? = null,
    /** „Gibt es schon“ vor „Als Produkt anlegen“ (V9, [dublette]); `null` ohne Treffer oder nach dem Anlegen. */
    val dublette: ZutatKurz? = null,
) {
    val mahlzeit: Mahlzeit get() = eingaben.mahlzeit

    /** Die Katalogtreffer unter [lebensmittel], in ihrer Reihenfolge. */
    val zutaten: List<ZutatKurz> get() = lebensmittel.mapNotNull { t -> t.zutatId?.let { ZutatKurz(it, t.name) } }

    /** Die BLS-Treffer unter [lebensmittel], in ihrer Reihenfolge. */
    val bls: List<BlsTreffer> get() = lebensmittel.mapNotNull { it.bls }
}

const val MAX_TREFFER = 30

/** Einheiten zur Auswahl beim Eintragen einer Zutat. */
val EINTRAGEN_EINHEITEN = listOf(
    MeasureUnit.GRAM, MeasureUnit.KILOGRAM, MeasureUnit.MILLILITER, MeasureUnit.LITER, MeasureUnit.PIECE, MeasureUnit.TABLESPOON,
    MeasureUnit.TEASPOON,
)

/** Eine Packungsgröße als Knopf unter der Menge, etwa „½ Packung · 225 g“; ein Tipp setzt [menge] in [einheit] (g oder ml). */
data class PackungsMenge(val name: String, val menge: BigDecimal, val einheit: MeasureUnit) {
    val text: String get() = "$name · ${zahlText(menge)} ${einheit.symbol}"
}
