package de.foody.core.data.db

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.Upsert
import de.foody.domain.MeasureUnit
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.ZutatArt
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import java.time.LocalDate

/*
 * Grund-DAOs je Fachtabelle für Sync und Sicherung. `upsert` nutzt Room-`@Upsert` (INSERT, bei Konflikt UPDATE) –
 * nie `REPLACE`, das als DELETE + INSERT Kindzeilen per CASCADE löschen und Lösch-Trigger auslösen würde.
 * Abfragen für die Oberfläche kommen mit den Bereichs-Repositories.
 */

/** Eine Zutat mit der Zahl der Rezepte, die sie verwenden (Zutatenkatalog). */
data class ZutatMitVerwendung(@Embedded val zutat: ZutatEntity, val rezepte: Int)

/** Zutaten (`ingredient`). */
@Dao
interface ZutatDao {
    @Query("SELECT * FROM ingredient ORDER BY id") suspend fun alle(): List<ZutatEntity>

    @Query("SELECT * FROM ingredient WHERE id = :id") suspend fun nachId(id: String): ZutatEntity?

    /** Zutaten ohne Dichte, deren Herkunft mit [anfang] beginnt (Nachtragen der BLS-Dichte beim Start). */
    @Query("SELECT * FROM ingredient WHERE densityGPerMl IS NULL AND substr(nutrientSource, 1, length(:anfang)) = :anfang ORDER BY id")
    suspend fun ohneDichteAus(anfang: String): List<ZutatEntity>

    /** Alle Zutaten als Flow (Nährwertberechnung der Oberfläche). */
    @Query("SELECT * FROM ingredient ORDER BY id") fun alleFlow(): Flow<List<ZutatEntity>>

    /** Namenstreffer ohne Groß-/Kleinschreibung (wie v1 `findByName`). */
    @Query("SELECT * FROM ingredient WHERE canonicalName = :name COLLATE NOCASE LIMIT 1")
    suspend fun nachNameOhneGross(name: String): ZutatEntity?

    /** Nur über [upsert]: so bleiben Herkunft und Art zur Quelle und zum Strichcode passend. */
    @Upsert suspend fun upsertGenau(e: ZutatEntity)

    /**
     * Speichert [e] (einzige Schreibstelle der Tabelle). Die Herkunft folgt aus dem Freitext `nutrientSource`
     * ([NaehrwertHerkunft.ausQuelle], wie in der Migration 11 → 12); mit Strichcode ist die Zutat ein Produkt.
     */
    suspend fun upsert(e: ZutatEntity) = upsertGenau(
        e.copy(
            naehrwertHerkunft = NaehrwertHerkunft.ausQuelle(e.nutrientSource),
            art = if (e.barcode.isNullOrBlank()) e.art else ZutatArt.PRODUKT,
        ),
    )

    // Zutatenkatalog (Phase 6e2)

    /** Alle Zutaten mit der Zahl der Rezepte, die sie verwenden. */
    @Query(
        "SELECT i.*, (SELECT COUNT(DISTINCT ri.recipeId) FROM recipe_ingredient ri WHERE ri.ingredientId = i.id) AS rezepte " +
            "FROM ingredient i",
    )
    fun mitVerwendungFlow(): Flow<List<ZutatMitVerwendung>>

    @Query("SELECT COUNT(*) FROM ingredient") fun anzahlFlow(): Flow<Int>

    @Query("SELECT * FROM ingredient WHERE id = :id") fun nachIdFlow(id: String): Flow<ZutatEntity?>

    /** Namen der Rezepte mit der Zutat, ohne Groß/klein sortiert. */
    @Query(
        "SELECT DISTINCT r.name FROM recipe r JOIN recipe_ingredient ri ON ri.recipeId = r.id " +
            "WHERE ri.ingredientId = :id ORDER BY r.name COLLATE NOCASE",
    )
    fun rezeptNamenFlow(id: String): Flow<List<String>>

    /** Eine andere Zutat als [ausser] mit diesem Strichcode. */
    @Query("SELECT * FROM ingredient WHERE barcode = :code AND id != :ausser LIMIT 1")
    suspend fun nachStrichcode(code: String, ausser: String): ZutatEntity?

    /** Die Zutat mit diesem Strichcode (Packung scannen, Phase 6e3). */
    @Query("SELECT * FROM ingredient WHERE barcode = :code LIMIT 1") suspend fun mitStrichcode(code: String): ZutatEntity?

    @Query("SELECT COUNT(DISTINCT recipeId) FROM recipe_ingredient WHERE ingredientId = :id") suspend fun rezeptAnzahl(id: String): Int

    @Query("DELETE FROM ingredient WHERE id = :id") suspend fun loeschen(id: String)

    /** Leert die Tabelle (Sicherung: Import ersetzt alle Daten). */
    @Query("DELETE FROM ingredient") suspend fun alleLoeschen()
}

/** Rezepte (`recipe`). */
@Dao
interface RezeptDao {
    @Query("SELECT * FROM recipe ORDER BY id") suspend fun alle(): List<RezeptEntity>

    @Query("SELECT * FROM recipe WHERE id = :id") suspend fun nachId(id: String): RezeptEntity?

    /** Alle Rezepte (auch archivierte) als Flow. */
    @Query("SELECT * FROM recipe ORDER BY id") fun alleFlow(): Flow<List<RezeptEntity>>

    @Query("SELECT * FROM recipe WHERE id = :id") fun nachIdFlow(id: String): Flow<RezeptEntity?>

    /** Nicht archivierte Rezepte, nach Name. */
    @Query("SELECT * FROM recipe WHERE archivedAt IS NULL ORDER BY name COLLATE NOCASE, id") fun aktive(): Flow<List<RezeptEntity>>

    /** Rezepte mit der Quell-URL [url] (genauer Vergleich, wie beim Import gespeichert), nach ID sortiert. */
    @Query("SELECT * FROM recipe WHERE sourceUrl = :url ORDER BY id") suspend fun nachQuelle(url: String): List<RezeptEntity>

    /** Portionen-Nachtrag: nur Portionen und Notiz; wie jede lokale Änderung neuer Zeitstempel und Version + 1. */
    @Query("UPDATE recipe SET defaultServings = :portionen, notes = :notiz, updatedAt = :updatedAt, version = version + 1 WHERE id = :id")
    suspend fun portionenSetzen(id: String, portionen: Int, notiz: String?, updatedAt: Long)

    @Upsert suspend fun upsert(e: RezeptEntity)

    @Query("UPDATE recipe SET archivedAt = :archiviert, updatedAt = :jetzt, version = version + 1 WHERE id = :id")
    suspend fun archivSetzen(id: String, archiviert: Long?, jetzt: Long)

    @Query("UPDATE recipe SET favorite = :an, updatedAt = :jetzt, version = version + 1 WHERE id = :id")
    suspend fun favoritSetzen(id: String, an: Boolean, jetzt: Long)

    @Query("UPDATE recipe SET imageUri = :link, updatedAt = :jetzt, version = version + 1 WHERE id = :id")
    suspend fun bildSetzen(id: String, link: String?, jetzt: Long)

    @Query("SELECT COUNT(*) FROM recipe WHERE imageUri = :link") suspend fun anzahlMitBild(link: String): Int

    @Query("DELETE FROM recipe WHERE id = :id") suspend fun loeschen(id: String)

    /** Leert die Tabelle (Sicherung: Import ersetzt alle Daten). */
    @Query("DELETE FROM recipe") suspend fun alleLoeschen()
}

/** Zutaten der Rezepte (`recipe_ingredient`). */
@Dao
interface RezeptZutatDao {
    @Query("SELECT * FROM recipe_ingredient ORDER BY id") suspend fun alle(): List<RezeptZutatEntity>

    @Query("SELECT * FROM recipe_ingredient WHERE id = :id") suspend fun nachId(id: String): RezeptZutatEntity?

    /** Zeilen eines Rezepts in Anzeigereihenfolge. */
    @Query("SELECT * FROM recipe_ingredient WHERE recipeId = :recipeId ORDER BY sortOrder, id")
    suspend fun nachRezept(recipeId: String): List<RezeptZutatEntity>

    @Query("SELECT * FROM recipe_ingredient WHERE recipeId = :recipeId ORDER BY sortOrder, id")
    fun nachRezeptFlow(recipeId: String): Flow<List<RezeptZutatEntity>>

    @Query("DELETE FROM recipe_ingredient WHERE recipeId = :recipeId") suspend fun loeschenFuerRezept(recipeId: String)

    /** Alle Zeilen als Flow, in Anzeigereihenfolge (Nährwerte je Rezept). */
    @Query("SELECT * FROM recipe_ingredient ORDER BY recipeId, sortOrder, id") fun alleFlow(): Flow<List<RezeptZutatEntity>>

    @Upsert suspend fun upsert(e: RezeptZutatEntity)

    @Query("DELETE FROM recipe_ingredient WHERE id = :id") suspend fun loeschen(id: String)

    /** Leert die Tabelle (Sicherung: Import ersetzt alle Daten). */
    @Query("DELETE FROM recipe_ingredient") suspend fun alleLoeschen()
}

/** Arbeitsschritte (`instruction_step`). */
@Dao
interface ArbeitsschrittDao {
    @Query("SELECT * FROM instruction_step ORDER BY id") suspend fun alle(): List<ArbeitsschrittEntity>

    @Query("SELECT * FROM instruction_step WHERE id = :id") suspend fun nachId(id: String): ArbeitsschrittEntity?

    @Query("SELECT * FROM instruction_step WHERE recipeId = :recipeId ORDER BY position, id")
    fun nachRezeptFlow(recipeId: String): Flow<List<ArbeitsschrittEntity>>

    @Query("DELETE FROM instruction_step WHERE recipeId = :recipeId") suspend fun loeschenFuerRezept(recipeId: String)

    /** Schritte eines Rezepts in Anzeigereihenfolge. */
    @Query("SELECT * FROM instruction_step WHERE recipeId = :recipeId ORDER BY position, id")
    suspend fun nachRezept(recipeId: String): List<ArbeitsschrittEntity>

    @Upsert suspend fun upsert(e: ArbeitsschrittEntity)

    @Query("DELETE FROM instruction_step WHERE id = :id") suspend fun loeschen(id: String)

    /** Leert die Tabelle (Sicherung: Import ersetzt alle Daten). */
    @Query("DELETE FROM instruction_step") suspend fun alleLoeschen()
}

/** Plan-Einträge (`meal_slot`). */
@Dao
interface PlanEintragDao {
    @Query("SELECT * FROM meal_slot ORDER BY id") suspend fun alle(): List<PlanEintragEntity>

    @Query("SELECT * FROM meal_slot WHERE id = :id") suspend fun nachId(id: String): PlanEintragEntity?

    /** Wie oft jedes Rezept gekocht wurde (Plan-Einträge mit `cookedAt`). */
    @Query("SELECT recipeId, COUNT(*) AS anzahl FROM meal_slot WHERE cookedAt IS NOT NULL GROUP BY recipeId")
    fun gekochtJeRezept(): Flow<List<GekochtZahl>>

    /** Plan-Einträge von [von] bis [bis] (beide eingeschlossen). */
    @Query("SELECT * FROM meal_slot WHERE date BETWEEN :von AND :bis ORDER BY date, id")
    fun zwischen(von: LocalDate, bis: LocalDate): Flow<List<PlanEintragEntity>>

    /** Noch nicht gekochte Einträge von [rezeptId] am [datum], in fester Reihenfolge (Mahlzeit, dann ID). */
    @Query("SELECT * FROM meal_slot WHERE recipeId = :rezeptId AND date = :datum AND cookedAt IS NULL ORDER BY slotType, id")
    suspend fun offeneAm(rezeptId: String, datum: LocalDate): List<PlanEintragEntity>

    @Query("UPDATE meal_slot SET cookedAt = :zeit, updatedAt = :zeit WHERE id = :id")
    suspend fun gekochtSetzen(id: String, zeit: Long)

    @Upsert suspend fun upsert(e: PlanEintragEntity)

    @Query("DELETE FROM meal_slot WHERE id = :id") suspend fun loeschen(id: String)

    /** Leert die Tabelle (Sicherung: Import ersetzt alle Daten). */
    @Query("DELETE FROM meal_slot") suspend fun alleLoeschen()
}

/** Einkaufslisten (`shopping_list`). */
@Dao
interface EinkaufslisteDao {
    @Query("SELECT * FROM shopping_list ORDER BY id") suspend fun alle(): List<EinkaufslisteEntity>

    @Query("SELECT * FROM shopping_list WHERE id = :id") suspend fun nachId(id: String): EinkaufslisteEntity?

    /** Alle Listen, die zuletzt angelegte zuerst (sie ist die aktuelle). */
    @Query("SELECT * FROM shopping_list ORDER BY createdAt DESC, id DESC")
    fun alleFlow(): Flow<List<EinkaufslisteEntity>>

    /** Die aktuelle Liste (zuletzt angelegt), wie bei [alleFlow]. */
    @Query("SELECT * FROM shopping_list ORDER BY createdAt DESC, id DESC LIMIT 1")
    suspend fun juengste(): EinkaufslisteEntity?

    @Query("SELECT * FROM shopping_list WHERE id = :id") fun nachIdFlow(id: String): Flow<EinkaufslisteEntity?>

    @Upsert suspend fun upsert(e: EinkaufslisteEntity)

    @Query("DELETE FROM shopping_list WHERE id = :id") suspend fun loeschen(id: String)

    /** Leert die Tabelle (Sicherung: Import ersetzt alle Daten). */
    @Query("DELETE FROM shopping_list") suspend fun alleLoeschen()
}

/** Einkaufsartikel (`shopping_item`). */
@Dao
interface EinkaufsartikelDao {
    @Query("SELECT * FROM shopping_item ORDER BY id") suspend fun alle(): List<EinkaufsartikelEntity>

    @Query("SELECT * FROM shopping_item WHERE id = :id") suspend fun nachId(id: String): EinkaufsartikelEntity?

    /** Offene Artikel der zuletzt angelegten Liste, in Listenreihenfolge. */
    @Query(
        "SELECT * FROM shopping_item WHERE checked = 0 AND listId = " +
            "(SELECT id FROM shopping_list ORDER BY createdAt DESC, id DESC LIMIT 1) ORDER BY sortOrder, id",
    )
    fun offeneDerJuengstenListe(): Flow<List<EinkaufsartikelEntity>>

    @Query("SELECT * FROM shopping_item ORDER BY id") fun alleFlow(): Flow<List<EinkaufsartikelEntity>>

    @Query("SELECT * FROM shopping_item WHERE listId = :listeId ORDER BY sortOrder, id")
    fun nachListeFlow(listeId: String): Flow<List<EinkaufsartikelEntity>>

    @Query("SELECT * FROM shopping_item WHERE listId = :listeId ORDER BY sortOrder, id")
    suspend fun nachListe(listeId: String): List<EinkaufsartikelEntity>

    /** Gekaufte Artikel aller Listen, die zuletzt abgehakten zuerst („Zuletzt verwendet“). */
    @Query("SELECT * FROM shopping_item WHERE checked = 1 ORDER BY checkedChangedAt DESC, id")
    fun gekauftFlow(): Flow<List<EinkaufsartikelEntity>>

    @Upsert suspend fun upsert(e: EinkaufsartikelEntity)

    @Query("DELETE FROM shopping_item WHERE id = :id") suspend fun loeschen(id: String)

    /**
     * Löst den Verweis auf eine gelöschte Zutat; Name und Menge bleiben. `ingredientId` hat keinen Fremdschlüssel, und der
     * Server lehnt Artikel mit Verweis auf eine fehlende Zutat ab (`missing_reference`).
     */
    @Query("UPDATE shopping_item SET ingredientId = NULL WHERE ingredientId = :zutatId") suspend fun zutatLoesen(zutatId: String)

    /** Leert die Tabelle (Sicherung: Import ersetzt alle Daten). */
    @Query("DELETE FROM shopping_item") suspend fun alleLoeschen()
}

/** Herkunft der Einkaufsartikel (`shopping_item_source`). */
@Dao
interface EinkaufsartikelQuelleDao {
    @Query("SELECT * FROM shopping_item_source ORDER BY id") suspend fun alle(): List<EinkaufsartikelQuelleEntity>

    @Query("SELECT * FROM shopping_item_source WHERE id = :id") suspend fun nachId(id: String): EinkaufsartikelQuelleEntity?

    /** Herkunftszeilen eines Einkaufsartikels. */
    @Query("SELECT * FROM shopping_item_source WHERE shoppingItemId = :shoppingItemId ORDER BY id")
    suspend fun nachArtikel(shoppingItemId: String): List<EinkaufsartikelQuelleEntity>

    /** Herkunftszeilen aller Artikel einer Liste. */
    @Query(
        "SELECT s.* FROM shopping_item_source s JOIN shopping_item i ON i.id = s.shoppingItemId " +
            "WHERE i.listId = :listeId ORDER BY s.date, s.id",
    )
    fun nachListeFlow(listeId: String): Flow<List<EinkaufsartikelQuelleEntity>>

    @Query("DELETE FROM shopping_item_source WHERE shoppingItemId = :shoppingItemId")
    suspend fun loeschenNachArtikel(shoppingItemId: String)

    @Upsert suspend fun upsert(e: EinkaufsartikelQuelleEntity)

    @Query("DELETE FROM shopping_item_source WHERE id = :id") suspend fun loeschen(id: String)

    /** Leert die Tabelle (Sicherung: Import ersetzt alle Daten). */
    @Query("DELETE FROM shopping_item_source") suspend fun alleLoeschen()
}

/** Tagebuch-Einträge (`tagebuch_eintrag`). */
@Dao
interface TagebuchDao {
    @Query("SELECT * FROM tagebuch_eintrag ORDER BY id") suspend fun alle(): List<TagebuchEintragEntity>

    @Query("SELECT * FROM tagebuch_eintrag WHERE id = :id") suspend fun nachId(id: String): TagebuchEintragEntity?

    /** Einträge eines Tages in Eintragsreihenfolge. */
    @Query("SELECT * FROM tagebuch_eintrag WHERE datum = :datum ORDER BY createdAt, id")
    fun amTag(datum: LocalDate): Flow<List<TagebuchEintragEntity>>

    /** Einträge eines Tages in Eintragsreihenfolge, einmal gelesen. */
    @Query("SELECT * FROM tagebuch_eintrag WHERE datum = :datum ORDER BY createdAt, id")
    suspend fun amTagEinmal(datum: LocalDate): List<TagebuchEintragEntity>

    /** Einträge von [von] bis einschließlich [bis], für den Wochenüberblick (Regel 55). */
    @Query("SELECT * FROM tagebuch_eintrag WHERE datum >= :von AND datum <= :bis ORDER BY datum, createdAt, id")
    fun zwischen(von: LocalDate, bis: LocalDate): Flow<List<TagebuchEintragEntity>>

    /** Erster und letzter Tag mit Einträgen, für den Zeitraum der Tabelle (Regel 59). */
    @Query("SELECT MIN(datum) AS erster, MAX(datum) AS letzter FROM tagebuch_eintrag")
    fun zeitspanne(): Flow<TagebuchZeitspanne>

    /** Zahl der Einträge von [von] bis einschließlich [bis]. */
    @Query("SELECT COUNT(*) FROM tagebuch_eintrag WHERE datum >= :von AND datum <= :bis")
    fun anzahlZwischen(von: LocalDate, bis: LocalDate): Flow<Int>

    /** Tage mit Einträgen je Mahlzeit von [ab] bis vor [bis], für „Wie gestern“ (Regel 51). */
    @Query("SELECT DISTINCT datum, mahlzeit FROM tagebuch_eintrag WHERE datum >= :ab AND datum < :bis")
    fun tageMitMahlzeit(ab: LocalDate, bis: LocalDate): Flow<List<TagMitMahlzeit>>

    /** Die [anzahl] jüngsten Einträge, zuletzt angelegte zuerst (für „Zuletzt“ beim Eintragen). */
    @Query("SELECT * FROM tagebuch_eintrag ORDER BY createdAt DESC, id DESC LIMIT :anzahl")
    fun juengste(anzahl: Int): Flow<List<TagebuchEintragEntity>>

    /** Wie oft jede Zutat eingetragen wurde, für „oft gegessen“ in der Suche (Regel 44). */
    @Query("SELECT zutatId, COUNT(*) AS anzahl FROM tagebuch_eintrag WHERE zutatId IS NOT NULL GROUP BY zutatId")
    fun anzahlJeZutat(): Flow<List<ZutatAnzahl>>

    /** Je Zutat Menge und Einheit ihres jüngsten Eintrags (Regel 47, Menge vorbelegt). */
    @Query(
        "SELECT zutatId AS schluessel, menge, einheit, MAX(createdAt) AS angelegt FROM tagebuch_eintrag " +
            "WHERE art = 'ZUTAT' AND zutatId IS NOT NULL AND menge IS NOT NULL AND einheit IS NOT NULL GROUP BY zutatId",
    )
    fun letzteMengeJeZutat(): Flow<List<LetzteMenge>>

    /** Je Strichcode Menge und Einheit des jüngsten Eintrags aus einer Packung (Regel 47). */
    @Query(
        "SELECT herkunftCode AS schluessel, menge, einheit, MAX(createdAt) AS angelegt FROM tagebuch_eintrag " +
            "WHERE art = 'FREI' AND herkunftCode IS NOT NULL AND menge IS NOT NULL AND einheit IS NOT NULL GROUP BY herkunftCode",
    )
    fun letzteMengeJeStrichcode(): Flow<List<LetzteMenge>>

    /** Gibt es schon einen Eintrag aus diesem Plan-Eintrag? */
    @Query("SELECT EXISTS(SELECT 1 FROM tagebuch_eintrag WHERE planEintragId = :planEintragId)")
    suspend fun gibtEsFuerPlan(planEintragId: String): Boolean

    @Upsert suspend fun upsert(e: TagebuchEintragEntity)

    @Query("DELETE FROM tagebuch_eintrag WHERE id = :id") suspend fun loeschen(id: String)

    /** Leert die Tabelle (Sicherung: Import ersetzt alle Daten). */
    @Query("DELETE FROM tagebuch_eintrag") suspend fun alleLoeschen()
}

/** Ergebnis von [TagebuchDao.zeitspanne]; ohne Einträge beide `null`. */
data class TagebuchZeitspanne(val erster: LocalDate?, val letzter: LocalDate?)

/** Ergebnis von [TagebuchDao.tageMitMahlzeit]; [mahlzeit] ist der gespeicherte Text. */
data class TagMitMahlzeit(val datum: LocalDate, val mahlzeit: String)

/** Ergebnis von [PlanEintragDao.gekochtJeRezept]. */
data class GekochtZahl(val recipeId: String, val anzahl: Int)

/** Gemerkte Produkte aus Open Food Facts (`off_produkt`, seit Version 12). */
@Dao
interface OffProduktDao {
    @Query("SELECT * FROM off_produkt ORDER BY id") suspend fun alle(): List<OffProduktEntity>

    /** Alle gemerkten Produkte für die Suche, laufend aktuell. */
    @Query("SELECT * FROM off_produkt ORDER BY name") fun beobachten(): Flow<List<OffProduktEntity>>

    @Query("SELECT * FROM off_produkt WHERE id = :id") suspend fun nachId(id: String): OffProduktEntity?

    @Upsert suspend fun upsert(e: OffProduktEntity)

    @Query("DELETE FROM off_produkt WHERE id = :id") suspend fun loeschen(id: String)

    @Query("DELETE FROM off_produkt") suspend fun alleLoeschen()
}

/** Erfolglose Suchen beim Eintragen (V10), nur auf dem Gerät. */
@Dao
interface SucheOhneTrefferDao {
    /** Häufigste zuerst, bei gleicher Anzahl die jüngste. */
    @Query("SELECT * FROM suche_ohne_treffer ORDER BY anzahl DESC, zuletzt DESC, begriff")
    fun alle(): Flow<List<SucheOhneTrefferEntity>>

    @Query("SELECT * FROM suche_ohne_treffer WHERE begriff = :begriff") suspend fun nachBegriff(begriff: String): SucheOhneTrefferEntity?

    @Upsert suspend fun upsert(e: SucheOhneTrefferEntity)

    @Query("DELETE FROM suche_ohne_treffer") suspend fun alleLoeschen()
}

/** Mahlzeit-Vorlagen (`mahlzeit_vorlage`, seit Version 13). */
@Dao
interface MahlzeitVorlageDao {
    @Query("SELECT * FROM mahlzeit_vorlage ORDER BY id") suspend fun alle(): List<MahlzeitVorlageEntity>

    /** Alle Vorlagen, laufend aktuell; die Reihenfolge nach Mahlzeit legt das Repository fest. */
    @Query("SELECT * FROM mahlzeit_vorlage ORDER BY name, id") fun beobachten(): Flow<List<MahlzeitVorlageEntity>>

    @Query("SELECT * FROM mahlzeit_vorlage WHERE id = :id") suspend fun nachId(id: String): MahlzeitVorlageEntity?

    @Upsert suspend fun upsert(e: MahlzeitVorlageEntity)

    @Query("DELETE FROM mahlzeit_vorlage WHERE id = :id") suspend fun loeschen(id: String)

    @Query("DELETE FROM mahlzeit_vorlage") suspend fun alleLoeschen()
}

/** Anzahl der Tagebucheinträge einer Zutat. */
data class ZutatAnzahl(val zutatId: String, val anzahl: Int)

/** Menge und Einheit des jüngsten Eintrags zu [schluessel] (Zutat-ID bzw. Strichcode), angelegt um [angelegt]. */
data class LetzteMenge(val schluessel: String, val menge: BigDecimal, val einheit: MeasureUnit, val angelegt: Long)

/** Offene Tage für Health Connect (`hc_offen`, seit Version 14); geschrieben wird die Tabelle sonst nur von Triggern. */
@Dao
interface HcOffenDao {
    /** Alle offenen Tage, älteste zuerst. */
    @Query("SELECT datum FROM hc_offen ORDER BY datum") suspend fun alle(): List<LocalDate>

    /** Der Tag ist geschrieben. */
    @Query("DELETE FROM hc_offen WHERE datum = :datum") suspend fun erledigen(datum: LocalDate)

    /** Merkt alle Tage ab [ab] vor, an denen es Einträge gibt (Einschalten: rückwirkend schreiben). */
    @Query(
        "INSERT INTO hc_offen (datum) SELECT DISTINCT datum FROM tagebuch_eintrag " +
            "WHERE datum >= :ab AND datum NOT IN (SELECT datum FROM hc_offen)",
    )
    suspend fun rueckwirkendVormerken(ab: LocalDate)

    /**
     * Vergisst die offenen Tage vor [ab]: beim Einschalten (ältere Änderungen aus der Zeit, als der Schalter aus war) und
     * in jedem Lauf (ältere Tage schreibt Foody nicht nach).
     */
    @Query("DELETE FROM hc_offen WHERE datum < :ab") suspend fun vorVergessen(ab: LocalDate)
}

/** Profil für die Referenzwerte (`profil`, seit Version 15): höchstens eine Zeile mit der ID `profil`. */
@Dao
interface ProfilDao {
    @Query("SELECT * FROM profil ORDER BY id") suspend fun alle(): List<ProfilEntity>

    @Query("SELECT * FROM profil WHERE id = :id") suspend fun nachId(id: String): ProfilEntity?

    /** Die eine Zeile, laufend aktuell; `null`, solange nie etwas gewählt wurde. */
    @Query("SELECT * FROM profil WHERE id = :id") fun beobachten(id: String): Flow<ProfilEntity?>

    @Upsert suspend fun upsert(e: ProfilEntity)

    @Query("DELETE FROM profil WHERE id = :id") suspend fun loeschen(id: String)

    @Query("DELETE FROM profil") suspend fun alleLoeschen()
}
