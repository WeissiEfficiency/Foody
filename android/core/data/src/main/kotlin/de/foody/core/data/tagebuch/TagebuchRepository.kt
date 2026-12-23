package de.foody.core.data.tagebuch

import androidx.room.withTransaction
import de.foody.core.data.alsIngredient
import de.foody.core.data.alsRecipe
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.LetzteMenge
import de.foody.core.data.db.TagMitMahlzeit
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.db.TagebuchZeitspanne
import de.foody.core.data.db.ZusatzNaehrwerte
import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.neueId
import de.foody.core.data.zutaten.Packungswerte
import de.foody.core.data.zutaten.nameBereinigt
import de.foody.domain.Ingredient
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.Naehrwerte
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.domain.NutrientProfile
import de.foody.domain.Tagebuch
import de.foody.domain.TagebuchArt
import de.foody.domain.WieAm
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Schreiben und Lesen des Tagebuchs. Werte werden beim Eintragen aus Rezept bzw. Zutat berechnet und festgehalten;
 * spätere Änderungen am Rezept ändern alte Einträge nie (ADR 0007). Ändern skaliert nur im Verhältnis.
 */
class TagebuchRepository(private val db: FoodyDatenbank, private val uhr: () -> Long) {
    private val dao = db.tagebuchDao()

    fun amTag(datum: LocalDate): Flow<List<TagebuchEintragEntity>> = dao.amTag(datum)

    /** Einträge von [von] bis einschließlich [bis], nach Tag und in Eintragsreihenfolge (Wochenüberblick, Regel 55). */
    fun zwischen(von: LocalDate, bis: LocalDate): Flow<List<TagebuchEintragEntity>> = dao.zwischen(von, bis)

    /** Erster und letzter Tag mit Einträgen (Tabelle, Regel 59). */
    fun zeitspanne(): Flow<TagebuchZeitspanne> = dao.zeitspanne()

    /** Zahl der Einträge von [von] bis einschließlich [bis]. */
    fun anzahlZwischen(von: LocalDate, bis: LocalDate): Flow<Int> = dao.anzahlZwischen(von, bis)

    /** Die jüngsten Einträge für „Zuletzt“ ([zuletzt]); genug, damit nach dem Zusammenfassen einige übrig bleiben. */
    fun juengste(): Flow<List<TagebuchEintragEntity>> = dao.juengste(JUENGSTE)

    /** Wie oft jede Zutat eingetragen wurde (Zutat-ID → Anzahl), für „oft gegessen“ in der Suche (Regel 44). */
    fun anzahlJeZutat(): Flow<Map<String, Int>> = dao.anzahlJeZutat().map { l -> l.associate { it.zutatId to it.anzahl } }

    /** Menge und Einheit vom letzten Mal (Regel 47): je Zutat und je Strichcode einer Packung. */
    fun letzteMengen(): Flow<LetzteMengen> = combine(dao.letzteMengeJeZutat(), dao.letzteMengeJeStrichcode()) { z, s ->
        LetzteMengen(z.associateBy { it.schluessel }, s.associateBy { it.schluessel })
    }

    /** Neue ID; `null`, wenn es das Rezept nicht (mehr) gibt. */
    suspend fun ausRezept(datum: LocalDate, mahlzeit: Mahlzeit, rezeptId: String, portionen: BigDecimal): String? =
        rezeptEintrag(datum, mahlzeit, rezeptId, portionen)?.let { speichern(it) }

    /**
     * Neue ID; ohne Nährwerte oder bei nicht umrechenbarer Einheit unvollständig ohne Werte. `null` ohne Zutat. Der
     * Eintrag übernimmt Herkunft und Herkunfts-Code der Zutat; in Stück mit einem Gewicht, das die Zutat noch nicht
     * kannte (geschätzt nach Regel 34 oder getippt), gilt er als geschätzt (Regel 43).
     */
    suspend fun ausZutat(
        datum: LocalDate,
        mahlzeit: Mahlzeit,
        zutatId: String,
        menge: BigDecimal,
        einheit: MeasureUnit,
        stueckG: BigDecimal? = null,
    ): String? = db.withTransaction {
        var zutat = db.zutatDao().nachId(zutatId) ?: return@withTransaction null
        val geschaetzt = einheit == MeasureUnit.PIECE && stueckG != null && stueckG.signum() > 0 && zutat.pieceWeightG == null
        // Gewicht je Stück vom Eintragen (geschätzt oder geändert): Die Zutat merkt es sich, auch für den Abgleich
        if (einheit == MeasureUnit.PIECE && stueckG != null && stueckG.signum() > 0 && zutat.pieceWeightG?.compareTo(stueckG) != 0) {
            zutat = zutat.copy(pieceWeightG = stueckG, updatedAt = uhr())
            db.zutatDao().upsert(zutat)
        }
        speichern(zutatEintrag(datum, mahlzeit, zutat, menge, einheit, geschaetzt))
    }

    /**
     * Übernimmt einen Plan-Eintrag als gegessen: eine Portion, höchstens einmal (wie v1) – Prüfen und Schreiben in
     * einer Transaktion, damit ein doppelter Tipp keinen zweiten Eintrag erzeugt. `null`, wenn schon übernommen oder
     * Plan-Eintrag bzw. Rezept fehlen.
     */
    suspend fun ausPlan(planEintragId: String): String? = db.withTransaction {
        if (dao.gibtEsFuerPlan(planEintragId)) return@withTransaction null
        val p = db.planEintragDao().nachId(planEintragId) ?: return@withTransaction null
        val (name, werte) = rezeptWerte(p.recipeId, BigDecimal.ONE) ?: return@withTransaction null
        val mahlzeit = Mahlzeit.ausText(p.slotType) ?: Mahlzeit.ABENDESSEN
        val e = neu(p.date, mahlzeit, TagebuchArt.REZEPT, name, werte).copy(herkunft = NaehrwertHerkunft.REZEPT)
        speichern(e.copy(rezeptId = p.recipeId, planEintragId = planEintragId, portionen = BigDecimal.ONE))
    }

    /**
     * Freier Eintrag mit den Werten, wie sie dastehen; [mengeG]: Menge in g, gespeichert nur über 0 (Regel 39).
     * [geschaetzt] mit Herkunft KI-Schätzung (Teller-Foto), sonst eigene Angabe (Regel 43).
     */
    suspend fun frei(
        datum: LocalDate, mahlzeit: Mahlzeit, name: String, kcal: Int,
        eiweiss: BigDecimal?, kohlenhydrate: BigDecimal?, fett: BigDecimal?, zucker: BigDecimal? = null,
        mengeG: BigDecimal? = null, geschaetzt: Boolean = false,
    ): String = speichern(
        neu(datum, mahlzeit, TagebuchArt.FREI, name.trim(), Tagebuch.freiWerte(kcal, eiweiss, kohlenhydrate, fett, zucker))
            .copy(herkunft = if (geschaetzt) NaehrwertHerkunft.KI_SCHAETZUNG else NaehrwertHerkunft.EIGENE_ANGABE, geschaetzt = geschaetzt)
            .mitMenge(mengeG, MeasureUnit.GRAM),
    )

    /**
     * Trägt eine gescannte Packung als freien Eintrag mit den Werten der Menge ein, Menge und Einheit bleiben dabei
     * (Regel 39). [werte]: je 100 g/ml, wie
     * sie im Formular stehen (kJ schon nach der Energie-Regel). Als Produkt angelegt, trägt Eintragen die Zutat über
     * [ausZutat] ein. `null` (nichts geschrieben) ohne Namen oder wenn die Menge nicht berechenbar ist. Herkunft nach
     * der Quelle der Werte (Foto der Packung, Open Food Facts), Herkunfts-Code ist der Strichcode.
     */
    suspend fun ausPackung(
        datum: LocalDate, mahlzeit: Mahlzeit, name: String, menge: BigDecimal, einheit: MeasureUnit, werte: Packungswerte,
    ): String? {
        val n = nameBereinigt(name)
        if (n.isEmpty()) return null
        val profil = NutrientProfile(werte.basis ?: NutrientBasis.PER_100_G, werte.werte, werte.quelle)
        val w = Tagebuch.naehrwerteZutat(Ingredient("", n, nutrients = profil), menge, einheit) ?: return null
        val herkunft = NaehrwertHerkunft.ausQuelle(werte.quelle) ?: NaehrwertHerkunft.EIGENE_ANGABE
        val e = neu(datum, mahlzeit, TagebuchArt.FREI, n, w).copy(herkunft = herkunft, herkunftCode = werte.strichcode?.takeIf { it.isNotBlank() })
        return speichern(e.mitMenge(menge, einheit))
    }

    /**
     * Ändert Menge (Portionen bzw. Zutatmenge), Mahlzeit und Tag. Rezept- und Zutatwerte werden im Verhältnis
     * skaliert ([Tagebuch.skaliert]), auch die übrigen Nährwerte; freie Einträge übernehmen [freiWerte], wenn angegeben,
     * und eine neue Menge in ihrer Einheit (ohne Einheit in g); `null` lässt sie, wie sie ist (Regel 39). Hat jemand
     * Werte getippt ([freiGetippt]), gelten nur sie: übrige Werte unbekannt, Herkunft eigene Angabe (Regel 43).
     */
    suspend fun aendern(
        id: String, menge: BigDecimal?, mahlzeit: Mahlzeit, datum: LocalDate, freiWerte: Naehrwerte?, freiGetippt: Boolean = false,
    ) {
        db.withTransaction {
            val alt = dao.nachId(id) ?: return@withTransaction
            val werte = alt.naehrwerte()
            val neu = when (alt.art) {
                TagebuchArt.REZEPT -> alt.mit(Tagebuch.skaliert(alt.art, werte, alt.portionen, menge)).copy(portionen = menge ?: alt.portionen)
                TagebuchArt.ZUTAT -> alt.mit(Tagebuch.skaliert(alt.art, werte, alt.menge, menge)).copy(menge = menge ?: alt.menge)
                TagebuchArt.FREI -> {
                    val w = freiWerte?.let { Tagebuch.freiGeaendert(werte, it, alt.menge, menge, freiGetippt) } ?: werte
                    val e = alt.mit(w).mitMenge(menge ?: alt.menge, alt.einheit ?: MeasureUnit.GRAM)
                    if (freiWerte != null && freiGetippt) e.copy(herkunft = NaehrwertHerkunft.EIGENE_ANGABE, herkunftCode = null, geschaetzt = false) else e
                }
            }
            dao.upsert(neu.copy(mahlzeit = mahlzeit.name, datum = datum, updatedAt = uhr()))
        }
    }

    /**
     * Tag für „Wie gestern“ je Mahlzeit (Regel 51): der jüngste der Woche vor [datum] mit Einträgen dieser Mahlzeit.
     * Mahlzeiten ohne solchen Tag fehlen.
     */
    fun wieAmQuellen(datum: LocalDate): Flow<Map<Mahlzeit, LocalDate>> =
        dao.tageMitMahlzeit(datum.minusDays(WieAm.TAGE), datum).map { tage ->
            tage.groupBy({ it.mahlzeitOderSnack() }, { it.datum }).mapNotNull { (m, d) -> WieAm.quelle(datum, d)?.let { m to it } }.toMap()
        }

    /**
     * „Wie gestern“ (Regel 51): übernimmt die Einträge der [mahlzeit] von [von] nach [nach], in ihrer Reihenfolge, nur
     * solange die Mahlzeit an [nach] leer ist (ein doppelter Tipp trägt nichts doppelt ein). Zutaten und Rezepte werden
     * wie beim Eintragen aus dem heutigen Katalog gerechnet (ADR 0007); freie Einträge und solche, deren Zutat oder
     * Rezept es nicht mehr gibt oder deren Zutat die Menge nicht mehr rechnen kann, behalten ihre festgehaltenen Werte.
     * Liefert die neuen IDs (für „Rückgängig“).
     */
    suspend fun wieAm(von: LocalDate, nach: LocalDate, mahlzeit: Mahlzeit): List<String> = db.withTransaction {
        if (dao.amTagEinmal(nach).any { it.mahlzeitOderSnack() == mahlzeit }) return@withTransaction emptyList()
        val jetzt = uhr()
        dao.amTagEinmal(von).filter { it.mahlzeitOderSnack() == mahlzeit }.mapIndexed { i, alt ->
            val neu = when (alt.art) {
                TagebuchArt.ZUTAT -> {
                    val zutat = alt.zutatId?.let { db.zutatDao().nachId(it) }
                    // Kann die Zutat nicht mehr rechnen (etwa ohne Stückgewicht), bleiben die festgehaltenen Werte
                    if (zutat == null || alt.menge == null || alt.einheit == null) {
                        null
                    } else {
                        zutatEintrag(nach, mahlzeit, zutat, alt.menge, alt.einheit).takeIf { it.energieKj != null || alt.energieKj == null }
                    }
                }
                TagebuchArt.REZEPT -> alt.rezeptId?.let { rezeptEintrag(nach, mahlzeit, it, alt.portionen ?: BigDecimal.ONE) }
                TagebuchArt.FREI -> null
            } ?: alt.copy(id = neueId(), planEintragId = null)
            // Eine Millisekunde Abstand hält die Reihenfolge von [von]
            neu.copy(datum = nach, mahlzeit = mahlzeit.name, createdAt = jetzt + i, updatedAt = jetzt + i).also { dao.upsert(it) }.id
        }
    }

    /** „Rückgängig“ nach [wieAm]: löscht die Einträge mit den IDs [ids], die seitdem niemand geändert hat. */
    suspend fun entfernen(ids: List<String>) = db.withTransaction {
        ids.forEach { id -> if (dao.nachId(id)?.let { it.updatedAt == it.createdAt } == true) dao.loeschen(id) }
    }

    /** Löscht und liefert den Eintrag für „Rückgängig“. */
    suspend fun loeschen(id: String): TagebuchEintragEntity? = db.withTransaction {
        dao.nachId(id)?.also { dao.loeschen(id) }
    }

    suspend fun wiederherstellen(e: TagebuchEintragEntity) = dao.upsert(e)

    private suspend fun rezeptEintrag(datum: LocalDate, mahlzeit: Mahlzeit, rezeptId: String, portionen: BigDecimal): TagebuchEintragEntity? {
        val (name, werte) = rezeptWerte(rezeptId, portionen) ?: return null
        return neu(datum, mahlzeit, TagebuchArt.REZEPT, name, werte)
            .copy(herkunft = NaehrwertHerkunft.REZEPT, rezeptId = rezeptId, portionen = portionen)
    }

    private fun zutatEintrag(
        datum: LocalDate, mahlzeit: Mahlzeit, zutat: ZutatEntity, menge: BigDecimal, einheit: MeasureUnit, geschaetzt: Boolean = false,
    ): TagebuchEintragEntity {
        val werte = Tagebuch.naehrwerteZutat(zutat.alsIngredient(), menge, einheit) ?: Naehrwerte(null, null, null, null, false)
        return neu(datum, mahlzeit, TagebuchArt.ZUTAT, zutat.canonicalName, werte).copy(
            herkunft = zutat.naehrwertHerkunft, herkunftCode = zutat.herkunftCode, geschaetzt = geschaetzt,
            zutatId = zutat.id, menge = menge, einheit = einheit,
        )
    }

    private suspend fun rezeptWerte(rezeptId: String, portionen: BigDecimal): Pair<String, Naehrwerte>? {
        val r = db.rezeptDao().nachId(rezeptId) ?: return null
        val katalog = db.zutatDao().alle().associate { it.id to it.alsIngredient() }
        val rezept = r.alsRecipe(db.rezeptZutatDao().nachRezept(rezeptId))
        return r.name to Tagebuch.naehrwerteRezept(rezept, katalog, portionen)
    }

    private fun neu(datum: LocalDate, mahlzeit: Mahlzeit, art: TagebuchArt, name: String, w: Naehrwerte): TagebuchEintragEntity {
        val jetzt = uhr()
        return TagebuchEintragEntity(
            id = neueId(), datum = datum, mahlzeit = mahlzeit.name, art = art, name = name,
            energieKj = null, eiweiss = null, kohlenhydrate = null, fett = null,
            vollstaendig = false, createdAt = jetzt, updatedAt = jetzt,
        ).mit(w)
    }

    /** Menge und Einheit, nur mit einer Menge über 0; sonst beides leer. */
    private fun TagebuchEintragEntity.mitMenge(menge: BigDecimal?, einheit: MeasureUnit): TagebuchEintragEntity =
        if (menge != null && menge.signum() > 0) copy(menge = menge, einheit = einheit) else copy(menge = null, einheit = null)

    private suspend fun speichern(e: TagebuchEintragEntity): String {
        dao.upsert(e)
        return e.id
    }
}

/** Mahlzeit wie in der Anzeige: unbekannter Text (neuere App) gilt als Snack. */
private fun TagebuchEintragEntity.mahlzeitOderSnack() = Mahlzeit.ausText(mahlzeit) ?: Mahlzeit.SNACK

private fun TagMitMahlzeit.mahlzeitOderSnack() = Mahlzeit.ausText(mahlzeit) ?: Mahlzeit.SNACK

/** Die festgehaltenen Nährwerte des Eintrags, mit allen übrigen Nährstoffen und Lücken (auch [makroLueckenVorVersion12]). */
fun TagebuchEintragEntity.naehrwerte() = Naehrwerte(
    energieKj, eiweiss, kohlenhydrate, fett, vollstaendig, zucker, zucker != null && zuckerVollstaendig,
    weitere = weitereWerte(), luecken = lueckenAus(unvollstaendig).let { it + makroLueckenVorVersion12(it) },
)

/**
 * Lücken bei Eiweiß, Kohlenhydraten und Fett, die ein alter Rezepteintrag nicht festgehalten hat (Regel 43): Vor
 * Version 12 gab es nur [TagebuchEintragEntity.vollstaendig] für die Energie. Fehlte sie bei einer Zutat, fehlten dort
 * in aller Regel auch die Makros; sie gelten deshalb als nur teilweise bekannt.
 *
 * Woran man alte Einträge erkennt: keine Herkunft (die Migration 11 → 12 lässt sie leer), Energie unvollständig, aber
 * keine Lücke bei Energie oder Makros. Seit Version 12 steht eine unvollständige Energie immer auch in den Lücken. Lücken
 * bei anderen Nährstoffen zählen nicht dagegen, denn die trägt [NaehrwerteNachtragen] auch bei alten Einträgen ein.
 */
private fun TagebuchEintragEntity.makroLueckenVorVersion12(luecken: Set<Nutrient>): Set<Nutrient> {
    val makros = mapOf(Nutrient.PROTEIN_G to eiweiss, Nutrient.CARBS_G to kohlenhydrate, Nutrient.FAT_G to fett)
    val alt = herkunft == null && !vollstaendig && Nutrient.ENERGY_KJ !in luecken && makros.keys.none { it in luecken }
    return if (alt) makros.filterValues { it != null }.keys else emptySet()
}

/** Ballaststoffe, Salz und die übrigen Nährstoffe des Eintrags, nur die bekannten. */
fun TagebuchEintragEntity.weitereWerte(): Map<Nutrient, BigDecimal> =
    (zusatz.werte() + mapOf(Nutrient.FIBER_G to ballaststoffe, Nutrient.SALT_G to salz))
        .mapNotNull { (n, v) -> v?.let { n to it } }.toMap()

/** Schreibt [w] samt übrigen Nährstoffen und Lücken in den Eintrag. */
internal fun TagebuchEintragEntity.mit(w: Naehrwerte) = copy(
    energieKj = w.energieKj, eiweiss = w.eiweiss, kohlenhydrate = w.kohlenhydrate, fett = w.fett, vollstaendig = w.vollstaendig,
    zucker = w.zucker, zuckerVollstaendig = w.zucker != null && w.zuckerVollstaendig,
    ballaststoffe = w.weitere[Nutrient.FIBER_G], salz = w.weitere[Nutrient.SALT_G], zusatz = ZusatzNaehrwerte.aus(w.weitere),
    unvollstaendig = lueckenText(w.luecken),
)

/** Lücken als Text für `unvollstaendig`: Schlüssel in fester Reihenfolge, kommagetrennt; `null` ohne Lücken. */
internal fun lueckenText(luecken: Set<Nutrient>): String? =
    Nutrient.entries.filter { it in luecken }.joinToString(",") { it.schluessel }.ifEmpty { null }

/** Lücken aus `unvollstaendig`; unbekannte Schlüssel (neuere App) fallen weg. */
internal fun lueckenAus(text: String?): Set<Nutrient> =
    text?.split(',')?.mapNotNull { Nutrient.ausSchluessel(it.trim()) }?.toSet().orEmpty()

/** Menge und Einheit vom letzten Mal je Zutat-ID ([zutat]) und je Strichcode einer Packung ([strichcode]). */
data class LetzteMengen(val zutat: Map<String, LetzteMenge> = emptyMap(), val strichcode: Map<String, LetzteMenge> = emptyMap())
