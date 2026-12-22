package de.foody.core.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Stand der Outbox: [anzahl] Einträge, [neuester] das größte `queuedAt` (`null` bei leerer Outbox). */
data class OutboxStand(val anzahl: Int, val neuester: Long?)

/**
 * Zugriff auf die Sync-Tabellen. Grundoperationen je Tabelle (alle, einzeln, upsert, löschen) und die Abfragen, die
 * der `SyncSpeicher` für Pakete, Anwenden und Voll-Abgleich braucht.
 */
@Dao
interface SyncDao {
    // sync_outbox
    @Query("SELECT * FROM sync_outbox ORDER BY queuedAt, type, recordId") suspend fun outbox(): List<SyncOutboxEntity>

    @Query("SELECT * FROM sync_outbox WHERE type = :type AND recordId = :recordId")
    suspend fun outboxEintrag(type: String, recordId: String): SyncOutboxEntity?

    @Upsert suspend fun upsertOutbox(e: SyncOutboxEntity)

    @Query("DELETE FROM sync_outbox WHERE type = :type AND recordId = :recordId")
    suspend fun loeschenOutbox(type: String, recordId: String)

    /** Merkt jeden Wurzeldatensatz aller Typen als lebend vor; vorhandene Einträge werden ersetzt. */
    @Query(
        """INSERT OR REPLACE INTO sync_outbox (type, recordId, deleted, queuedAt)
           SELECT 'ingredient', id, 0, :jetzt FROM ingredient
           UNION ALL SELECT 'recipe', id, 0, :jetzt FROM recipe
           UNION ALL SELECT 'meal_slot', id, 0, :jetzt FROM meal_slot
           UNION ALL SELECT 'shopping_list', id, 0, :jetzt FROM shopping_list
           UNION ALL SELECT 'shopping_item', id, 0, :jetzt FROM shopping_item
           UNION ALL SELECT 'tagebuch_eintrag', id, 0, :jetzt FROM tagebuch_eintrag
           UNION ALL SELECT 'off_produkt', id, 0, :jetzt FROM off_produkt
           UNION ALL SELECT 'mahlzeit_vorlage', id, 0, :jetzt FROM mahlzeit_vorlage
           UNION ALL SELECT 'profil', id, 0, :jetzt FROM profil""",
    )
    suspend fun allesVormerken(jetzt: Long)

    @Query("DELETE FROM sync_outbox") suspend fun outboxLeeren()

    /**
     * Zahl der Outbox-Einträge und jüngstes `queuedAt`, bei jeder Änderung neu (für die Sync-Auslöser). Das jüngste
     * `queuedAt` wächst auch, wenn ein schon vorgemerkter Datensatz erneut geändert wird (die Trigger setzen es auf
     * `MAX(jetzt, alt + 1)`).
     */
    @Query("SELECT COUNT(*) AS anzahl, MAX(queuedAt) AS neuester FROM sync_outbox") fun outboxStand(): Flow<OutboxStand>

    // sync_record_rev
    @Query("SELECT * FROM sync_record_rev ORDER BY type, recordId") suspend fun revisionen(): List<SyncRevisionEntity>

    @Query("SELECT * FROM sync_record_rev WHERE type = :type AND recordId = :recordId")
    suspend fun revision(type: String, recordId: String): SyncRevisionEntity?

    @Upsert suspend fun upsertRevision(e: SyncRevisionEntity)

    @Query("DELETE FROM sync_record_rev") suspend fun revisionenLeeren()

    // sync_state (genau eine Zeile, id = 1)
    @Query("SELECT * FROM sync_state WHERE id = 1") suspend fun zustand(): SyncZustandEntity?

    /** Wie [zustand], als Flow für die Anzeige. */
    @Query("SELECT * FROM sync_state WHERE id = 1") fun zustandFlow(): Flow<SyncZustandEntity?>

    @Upsert suspend fun upsertZustand(e: SyncZustandEntity)

    /** Schaltet die Trigger-Ruhe um (nur innerhalb der Transaktion des Anwendens). */
    @Query("UPDATE sync_state SET applyingRemote = :wert WHERE id = 1") suspend fun applyingRemoteSetzen(wert: Boolean)

    // sync_problem
    @Query("SELECT * FROM sync_problem ORDER BY type, recordId") suspend fun probleme(): List<SyncProblemEntity>

    @Query("SELECT * FROM sync_problem WHERE type = :type AND recordId = :recordId")
    suspend fun problem(type: String, recordId: String): SyncProblemEntity?

    @Upsert suspend fun upsertProblem(e: SyncProblemEntity)

    @Query("DELETE FROM sync_problem WHERE type = :type AND recordId = :recordId")
    suspend fun loeschenProblem(type: String, recordId: String)

    @Query("DELETE FROM sync_problem") suspend fun problemeLeeren()

    /**
     * Probleme mit dem Namen des lokalen Datensatzes für die Anzeige, neueste zuerst; ein Plan-Eintrag heißt wie sein
     * Rezept, das Profil „Referenzwerte (DGE)“. `name` ist `null`, wenn es den Datensatz lokal nicht gibt (etwa eine
     * gescheiterte Abholung).
     */
    @Query(
        """
        SELECT p.type AS typ, p.recordId AS id, p.code AS code, p.at AS seit,
            COALESCE(z.canonicalName, r.name, pr.name, l.name, a.name, t.name, o.name, v.name,
                CASE WHEN pf.id IS NOT NULL THEN 'Referenzwerte (DGE)' END) AS name
        FROM sync_problem p
        LEFT JOIN ingredient z ON p.type = 'ingredient' AND z.id = p.recordId
        LEFT JOIN recipe r ON p.type = 'recipe' AND r.id = p.recordId
        LEFT JOIN meal_slot m ON p.type = 'meal_slot' AND m.id = p.recordId
        LEFT JOIN recipe pr ON pr.id = m.recipeId
        LEFT JOIN shopping_list l ON p.type = 'shopping_list' AND l.id = p.recordId
        LEFT JOIN shopping_item a ON p.type = 'shopping_item' AND a.id = p.recordId
        LEFT JOIN tagebuch_eintrag t ON p.type = 'tagebuch_eintrag' AND t.id = p.recordId
        LEFT JOIN off_produkt o ON p.type = 'off_produkt' AND o.id = p.recordId
        LEFT JOIN mahlzeit_vorlage v ON p.type = 'mahlzeit_vorlage' AND v.id = p.recordId
        LEFT JOIN profil pf ON p.type = 'profil' AND pf.id = p.recordId
        ORDER BY p.at DESC, p.type, p.recordId
        """,
    )
    fun problemeMitNamen(): Flow<List<SyncProblemMitName>>

    /** Zahl der Probleme mit einem der [codes], die vor [vor] (Epoch-ms) zuletzt vermerkt oder versucht wurden. */
    @Query("SELECT COUNT(*) FROM sync_problem WHERE code IN (:codes) AND at < :vor")
    suspend fun problemeAelterAls(codes: List<String>, vor: Long): Int

    /** Setzt bei allen Problemen mit einem der [codes] den Zeitpunkt auf [jetzt] (erneut versucht). */
    @Query("UPDATE sync_problem SET at = :jetzt WHERE code IN (:codes)")
    suspend fun problemeVersucht(codes: List<String>, jetzt: Long)

    // sync_photo_local
    @Query("SELECT * FROM sync_photo_local ORDER BY uri") suspend fun fotosLokal(): List<SyncFotoLokalEntity>

    @Query("SELECT * FROM sync_photo_local WHERE uri = :uri") suspend fun fotoLokal(uri: String): SyncFotoLokalEntity?

    @Upsert suspend fun upsertFotoLokal(e: SyncFotoLokalEntity)

    @Query("DELETE FROM sync_photo_local WHERE uri = :uri") suspend fun loeschenFotoLokal(uri: String)

    /** Gemerkte Dateien mit diesem Hash (ob die Datei noch passt, prüft der `FotoIndex`). */
    @Query("SELECT * FROM sync_photo_local WHERE sha256 = :sha256 ORDER BY uri")
    suspend fun fotosLokalNachHash(sha256: String): List<SyncFotoLokalEntity>

    // sync_photo_wanted
    @Query("SELECT * FROM sync_photo_wanted ORDER BY recipeId") suspend fun fotosGewuenscht(): List<SyncFotoGewuenschtEntity>

    @Query("SELECT * FROM sync_photo_wanted WHERE recipeId = :recipeId")
    suspend fun fotoGewuenscht(recipeId: String): SyncFotoGewuenschtEntity?

    @Upsert suspend fun upsertFotoGewuenscht(e: SyncFotoGewuenschtEntity)

    @Query("DELETE FROM sync_photo_wanted WHERE recipeId = :recipeId") suspend fun loeschenFotoGewuenscht(recipeId: String)

    @Query("DELETE FROM sync_photo_wanted") suspend fun fotowuenscheLeeren()

    // Abläufe des Sync-Speichers auf den Fachtabellen

    /** Setzt das Foto eines Rezepts, ohne `updatedAt` zu ändern (nur mit `applyingRemote = 1` aufrufen). */
    @Query("UPDATE recipe SET imageUri = :link WHERE id = :rezeptId")
    suspend fun rezeptFotoSetzen(rezeptId: String, link: String?)

    /** Zutat mit genau diesem Namen (binär, passt zum eindeutigen Index auf `canonicalName`). */
    @Query("SELECT * FROM ingredient WHERE canonicalName = :name LIMIT 1")
    suspend fun zutatNachNameExakt(name: String): ZutatEntity?

    /** Zutat mit diesem Namen ohne Beachtung der Groß-/Kleinschreibung. */
    @Query("SELECT * FROM ingredient WHERE canonicalName = :name COLLATE NOCASE LIMIT 1")
    suspend fun zutatNachName(name: String): ZutatEntity?

    // Zusammenführen zweier Zutaten: alle Verweise von [von] auf [nach] umhängen (Trigger merken die Eltern vor).
    @Query("UPDATE recipe_ingredient SET ingredientId = :nach WHERE ingredientId = :von")
    suspend fun rezeptZeilenUmhaengen(von: String, nach: String)

    @Query("UPDATE shopping_item SET ingredientId = :nach WHERE ingredientId = :von")
    suspend fun einkaufsartikelUmhaengen(von: String, nach: String)

    @Query("UPDATE tagebuch_eintrag SET zutatId = :nach WHERE zutatId = :von")
    suspend fun tagebuchUmhaengen(von: String, nach: String)

    /** Wie oft verwenden Rezeptzeilen die Zutat (Fremdschlüssel RESTRICT)? */
    @Query("SELECT COUNT(*) FROM recipe_ingredient WHERE ingredientId = :zutatId")
    suspend fun zutatVerwendungen(zutatId: String): Int

    /** Gibt es einen Einkaufsartikel zur Zutat mit offener lokaler Änderung? (`ingredientId` hat keinen Fremdschlüssel) */
    @Query(
        "SELECT EXISTS(SELECT 1 FROM shopping_item i JOIN sync_outbox o ON o.type = 'shopping_item' AND o.recordId = i.id " +
            "WHERE i.ingredientId = :zutatId)",
    )
    suspend fun wartendeArtikelZurZutat(zutatId: String): Boolean

    /** Gibt es einen Plan-Eintrag zum Rezept mit offener lokaler Änderung? (Kaskade beim Löschen des Rezepts) */
    @Query(
        "SELECT EXISTS(SELECT 1 FROM meal_slot m JOIN sync_outbox o ON o.type = 'meal_slot' AND o.recordId = m.id " +
            "WHERE m.recipeId = :rezeptId)",
    )
    suspend fun wartendePlanEintraegeZumRezept(rezeptId: String): Boolean

    /** Gibt es einen Einkaufsartikel der Liste mit offener lokaler Änderung? (Kaskade beim Löschen der Liste) */
    @Query(
        "SELECT EXISTS(SELECT 1 FROM shopping_item i JOIN sync_outbox o ON o.type = 'shopping_item' AND o.recordId = i.id " +
            "WHERE i.listId = :listeId)",
    )
    suspend fun wartendeArtikelDerListe(listeId: String): Boolean

    /** IDs aller lokalen Wurzeldatensätze je Typ (für den Voll-Abgleich). */
    @Query("SELECT id FROM ingredient") suspend fun zutatIds(): List<String>

    @Query("SELECT id FROM recipe") suspend fun rezeptIds(): List<String>

    @Query("SELECT id FROM meal_slot") suspend fun planEintragIds(): List<String>

    @Query("SELECT id FROM shopping_list") suspend fun einkaufslisteIds(): List<String>

    @Query("SELECT id FROM shopping_item") suspend fun einkaufsartikelIds(): List<String>

    @Query("SELECT id FROM tagebuch_eintrag") suspend fun tagebuchIds(): List<String>

    @Query("SELECT id FROM off_produkt") suspend fun offProduktIds(): List<String>

    @Query("SELECT id FROM mahlzeit_vorlage") suspend fun mahlzeitVorlageIds(): List<String>

    @Query("SELECT id FROM profil") suspend fun profilIds(): List<String>
}
