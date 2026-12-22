package de.foody.core.data.db

import android.database.sqlite.SQLiteDatabase
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.foody.core.data.baueDatenbank
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Migrationen gegen die exportierten Schemata. 9 → 10: Die v9-Datenbank bekommt Daten in allen Tabellen und
 * Sync-Trigger wie auf dem Handy – samt Vorrats-Triggern und einem veralteten. 10 → 11: Zucker im Tagebuch.
 * 11 → 12: Nährwerte, Herkunft, Produkte, Open Food Facts (ADR 0026). 12 → 13: Mahlzeit-Vorlagen (ADR 0027).
 * 13 → 14: offene Tage für Health Connect (ADR 0028). 14 → 15: Profil für die Referenzwerte (ADR 0029).
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), FoodyDatenbank::class.java)

    private val kontext get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun neunAufZehn() {
        legeV9An()
        helper.runMigrationsAndValidate(DB, 10, true, MIGRATION_9_10).use { db ->
            assertFalse(tabelleExistiert(db, "pantry_item"))
            assertEquals(zeilenV9OhneVorrat, zeilenzahlen(db))
            assertEquals(0, zahl(db, "SELECT count(*) FROM sync_outbox WHERE type = 'pantry_item'"))
            assertEquals(
                listOf(listOf("ingredient", "i2", 1L, 2000L), listOf("recipe", "r1", 0L, 1000L)),
                zeilen(db, "SELECT type, recordId, deleted, queuedAt FROM sync_outbox ORDER BY type"),
            )
            assertEquals(listOf(listOf("recipe", "r1", 7L)), zeilen(db, "SELECT type, recordId, rev FROM sync_record_rev"))
            assertEquals(listOf(listOf("ingredient", "i1")), zeilen(db, "SELECT type, recordId FROM sync_problem"))
            // active, serverUrl, kontoId, cursor
            assertEquals(listOf(1, "https://foody.homeserver.lan", null, 413L), syncState(db))
            assertEquals(
                // v1-Kennung `unauthorized` wird zur V3-Kennung (MigrationLetzterFehlerTest prüft alle Werte).
                listOf(listOf(1L, 0L, 1_700_000_000_000L, "anmeldung_abgelaufen")),
                zeilen(db, "SELECT id, applyingRemote, lastSyncAt, lastError FROM sync_state"),
            )
            assertEquals(SyncTrigger.namenFassung10.toSet(), triggerNamen(db))
            // Alle Trigger tragen die Fassung von Version 10, keiner mehr die alte (CREATE TRIGGER IF NOT EXISTS!).
            assertEquals(0, zahl(db, "SELECT count(*) FROM sqlite_master WHERE type = 'trigger' AND sql LIKE '%v9alt%'"))
            // Nutzdaten unverändert
            assertEquals(
                listOf(listOf("r1", "Pfannkuchen", 4L, 1L, "https://example.org/pfannkuchen")),
                zeilen(db, "SELECT id, name, defaultServings, favorite, sourceUrl FROM recipe"),
            )
        }
    }

    @Test
    fun triggerWirkenNachMigration() {
        legeV9An()
        helper.runMigrationsAndValidate(DB, 10, true, MIGRATION_9_10).use { db ->
            db.execSQL("DELETE FROM sync_outbox")
            db.execSQL("UPDATE ingredient SET category = 'Backen' WHERE id = 'i1'")
            db.execSQL("INSERT INTO instruction_step (id, recipeId, position, text) VALUES ('s3', 'r1', 3, 'Servieren')")
            db.execSQL("DELETE FROM tagebuch_eintrag WHERE id = 't1'")
            assertEquals(
                listOf(listOf("ingredient", "i1", 0L), listOf("recipe", "r1", 0L), listOf("tagebuch_eintrag", "t1", 1L)),
                zeilen(db, "SELECT type, recordId, deleted FROM sync_outbox ORDER BY type"),
            )
            // Beim Anwenden von Server-Daten merkt kein Trigger etwas vor.
            db.execSQL("DELETE FROM sync_outbox")
            db.execSQL("UPDATE sync_state SET applyingRemote = 1")
            db.execSQL("UPDATE ingredient SET category = 'Milch' WHERE id = 'i2'")
            assertEquals(0, zahl(db, "SELECT count(*) FROM sync_outbox"))
        }
    }

    @Test
    fun zehnAufElf() {
        legeV10An()
        helper.runMigrationsAndValidate(DB, 11, true, MIGRATION_10_11).use { db ->
            // Bestehende Einträge: Zucker unbekannt, alle anderen Werte unverändert.
            assertEquals(
                listOf(listOf("t1", "REZEPT", "Pfannkuchen", "2", "1464", "12.5", 1L, null, 0L, 1L, 5L)),
                zeilen(
                    db,
                    "SELECT id, art, name, portionen, energieKj, eiweiss, vollstaendig, zucker, zuckerVollstaendig, " +
                        "createdAt, updatedAt FROM tagebuch_eintrag",
                ),
            )
            // Die Migration selbst merkt nichts für den Sync vor; die Trigger wirken weiter.
            assertEquals(0, zahl(db, "SELECT count(*) FROM sync_outbox"))
            db.execSQL("UPDATE tagebuch_eintrag SET zucker = '3.5', zuckerVollstaendig = 1 WHERE id = 't1'")
            assertEquals(listOf(listOf("tagebuch_eintrag", "t1", 0L)), zeilen(db, "SELECT type, recordId, deleted FROM sync_outbox"))
            assertEquals(SyncTrigger.namenFassung10.toSet(), triggerNamen(db))
        }
    }

    @Test
    fun elfAufZwoelf() {
        legeV11An()
        helper.runMigrationsAndValidate(DB, 12, true, MIGRATION_11_12).use { db ->
            // Katalog: Strichcode → Produkt; Herkunft aus dem Freitext, ohne Text keine; neue Werte unbekannt
            assertEquals(
                listOf(
                    listOf("i1", "ZUTAT", "STARTDATEN", null, null, "1500"),
                    listOf("i2", "ZUTAT", "BLS", null, null, "885"),
                    listOf("i3", "PRODUKT", "OPEN_FOOD_FACTS", null, null, "1600"),
                    listOf("i4", "PRODUKT", "NAEHRWERTTABELLE", null, null, "2000"),
                    listOf("i5", "ZUTAT", "EIGENE_ANGABE", null, null, "400"),
                    listOf("i6", "ZUTAT", null, null, null, null),
                    listOf("i7", "ZUTAT", "STARTDATEN", null, null, "1100"),
                    listOf("i8", "ZUTAT", "STARTDATEN", null, null, "1900"),
                    listOf("i9", "ZUTAT", null, null, null, null),
                ),
                zeilen(db, "SELECT id, art, naehrwertHerkunft, marke, eisen, energyKj FROM ingredient ORDER BY id"),
            )
            // Tagebuch: alte Werte unverändert, neue unbekannt, Herkunft leer, nicht geschätzt
            assertEquals(
                listOf(listOf("t1", "1464", "3.5", 1L, null, null, null, null, 0L, null)),
                zeilen(
                    db,
                    "SELECT id, energieKj, zucker, zuckerVollstaendig, ballaststoffe, salz, natrium, herkunft, geschaetzt, " +
                        "unvollstaendig FROM tagebuch_eintrag",
                ),
            )
            assertTrue(tabelleExistiert(db, "off_produkt"))
            assertTrue(tabelleExistiert(db, "suche_ohne_treffer"))
            // Die Migration merkt nichts für den Sync vor; alle Trigger der Fassung 12 sind da und wirken.
            assertEquals(0, zahl(db, "SELECT count(*) FROM sync_outbox"))
            assertEquals(SyncTrigger.namenFassung12.toSet(), triggerNamen(db))
            db.execSQL("UPDATE ingredient SET marke = 'Kölln' WHERE id = 'i3'")
            db.execSQL(
                "INSERT INTO off_produkt (id, name, abgerufenAm, createdAt, updatedAt) VALUES ('4000540000108', 'Haferflocken', 1, 1, 1)",
            )
            db.execSQL("INSERT INTO suche_ohne_treffer (begriff, anzahl, zuletzt) VALUES ('müsli', 1, 1)")
            assertEquals(
                listOf(listOf("ingredient", "i3", 0L), listOf("off_produkt", "4000540000108", 0L)),
                zeilen(db, "SELECT type, recordId, deleted FROM sync_outbox ORDER BY type"),
            )
        }
    }

    @Test
    fun zwoelfAufDreizehn() {
        legeV12An()
        helper.runMigrationsAndValidate(DB, 13, true, MIGRATION_12_13).use { db ->
            assertTrue(tabelleExistiert(db, "mahlzeit_vorlage"))
            assertEquals(0, zahl(db, "SELECT count(*) FROM mahlzeit_vorlage"))
            // Bestehende Daten unverändert; die Migration merkt nichts für den Sync vor
            assertEquals(
                listOf(listOf("t1", "1464", "3.5", "4.2")),
                zeilen(db, "SELECT id, energieKj, zucker, eisen FROM tagebuch_eintrag"),
            )
            assertEquals(1, zahl(db, "SELECT count(*) FROM off_produkt"))
            assertEquals(0, zahl(db, "SELECT count(*) FROM sync_outbox"))
            // Alle Trigger der Fassung 13 sind da; die neuen wirken bei aktivem Sync
            assertEquals(SyncTrigger.namenFassung13.toSet(), triggerNamen(db))
            db.execSQL(
                "INSERT INTO mahlzeit_vorlage (id, name, mahlzeit, positionen, createdAt, updatedAt) " +
                    "VALUES ('v1', 'Mein Frühstück', 'FRUEHSTUECK', '[{\"art\":\"FREI\",\"name\":\"Tee\"}]', 1, 1)",
            )
            db.execSQL("UPDATE mahlzeit_vorlage SET name = 'Frühstück' WHERE id = 'v1'")
            assertEquals(listOf(listOf("mahlzeit_vorlage", "v1", 0L)), zeilen(db, "SELECT type, recordId, deleted FROM sync_outbox"))
            db.execSQL("DELETE FROM mahlzeit_vorlage WHERE id = 'v1'")
            assertEquals(listOf(listOf("mahlzeit_vorlage", "v1", 1L)), zeilen(db, "SELECT type, recordId, deleted FROM sync_outbox"))
        }
    }

    @Test
    fun dreizehnAufVierzehn() {
        legeV13An()
        helper.runMigrationsAndValidate(DB, 14, true, MIGRATION_13_14).use { db ->
            assertTrue(tabelleExistiert(db, "hc_offen"))
            // Bestehende Einträge merkt die Migration nicht vor, auch nichts für den Sync
            assertEquals(0, zahl(db, "SELECT count(*) FROM hc_offen"))
            assertEquals(0, zahl(db, "SELECT count(*) FROM sync_outbox"))
            assertEquals(listOf(listOf("t1", "1464", "4.2")), zeilen(db, "SELECT id, energieKj, eisen FROM tagebuch_eintrag"))
            assertEquals(SyncTrigger.namenFassung14.toSet(), triggerNamen(db))
            // Neu: Datum 20380; geändert von 20379 auf 20381: beide; gelöscht: das alte (schon offen, nichts doppelt)
            db.execSQL(
                "INSERT INTO tagebuch_eintrag (id, datum, mahlzeit, art, name, vollstaendig, createdAt, updatedAt) " +
                    "VALUES ('t2', 20380, 'SNACK', 'FREI', 'Apfel', 1, 2, 2)",
            )
            assertEquals(listOf(listOf(20380L)), zeilen(db, "SELECT datum FROM hc_offen ORDER BY datum"))
            db.execSQL("UPDATE tagebuch_eintrag SET datum = 20381 WHERE id = 't1'")
            assertEquals(listOf(listOf(20379L), listOf(20380L), listOf(20381L)), zeilen(db, "SELECT datum FROM hc_offen ORDER BY datum"))
            db.execSQL("DELETE FROM hc_offen")
            db.execSQL("DELETE FROM tagebuch_eintrag WHERE id = 't2'")
            assertEquals(listOf(listOf(20380L)), zeilen(db, "SELECT datum FROM hc_offen ORDER BY datum"))
            // Der Sync wirkt weiter wie bisher
            assertEquals(
                listOf(listOf("tagebuch_eintrag", "t1", 0L), listOf("tagebuch_eintrag", "t2", 1L)),
                zeilen(db, "SELECT type, recordId, deleted FROM sync_outbox ORDER BY recordId"),
            )
        }
    }

    @Test
    fun vierzehnAufFuenfzehn() {
        legeV14An()
        helper.runMigrationsAndValidate(DB, 15, true, MIGRATION_14_15).use { db ->
            assertTrue(tabelleExistiert(db, "profil"))
            // Kein Profil, solange niemand etwas wählt; bestehende Daten unverändert, nichts für den Sync vorgemerkt
            assertEquals(0, zahl(db, "SELECT count(*) FROM profil"))
            assertEquals(listOf(listOf("t1", "1464", "4.2")), zeilen(db, "SELECT id, energieKj, eisen FROM tagebuch_eintrag"))
            assertEquals(listOf(listOf(20379L)), zeilen(db, "SELECT datum FROM hc_offen"))
            assertEquals(0, zahl(db, "SELECT count(*) FROM sync_outbox"))
            // Alle Trigger der aktuellen Fassung sind da; die neuen wirken bei aktivem Sync
            assertEquals(SyncTrigger.namen.toSet(), triggerNamen(db))
            db.execSQL("INSERT INTO profil (id, geschlecht, altersgruppe, createdAt, updatedAt) VALUES ('profil', 'FRAU', NULL, 1, 1)")
            db.execSQL("UPDATE profil SET altersgruppe = 'AB_25', updatedAt = 2 WHERE id = 'profil'")
            assertEquals(listOf(listOf("profil", "profil", 0L)), zeilen(db, "SELECT type, recordId, deleted FROM sync_outbox"))
            assertEquals(listOf(listOf("FRAU", "AB_25")), zeilen(db, "SELECT geschlecht, altersgruppe FROM profil"))
            db.execSQL("DELETE FROM profil WHERE id = 'profil'")
            assertEquals(listOf(listOf("profil", "profil", 1L)), zeilen(db, "SELECT type, recordId, deleted FROM sync_outbox"))
        }
    }

    /** Die App selbst ([baueDatenbank]) öffnet eine Datenbank der Version 10 – die Migrationen sind eingetragen. */
    @Test
    fun appOeffnetVersionZehn() {
        legeV10An()
        val room = baueDatenbank(kontext, DB)
        try {
            val db = room.openHelper.writableDatabase
            assertEquals(15, db.version)
            assertEquals(listOf(listOf("t1", null, 0L, null)), zeilen(db, "SELECT id, zucker, zuckerVollstaendig, eisen FROM tagebuch_eintrag"))
            assertEquals(SyncTrigger.namen.toSet(), triggerNamen(db))
        } finally {
            room.close()
        }
    }

    @Test
    fun aeltereVersionScheitert() {
        // Wie auf dem Handy: Die v1 (Room, JournalMode.AUTOMATIC) hat foody.db im WAL-Modus angelegt. Sonst stellt
        // Room beim Öffnen den Dateikopf auf WAL um – eine Änderung, die mit den Daten nichts zu tun hat. Das Schema 8
        // ist nicht mehr eingecheckt; Room prüft vor allem anderen die Version, eine Tabelle mit Daten genügt.
        kontext.deleteDatabase(DB)
        val datei = kontext.getDatabasePath(DB)
        datei.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(datei, null).use { db ->
            db.rawQuery("PRAGMA journal_mode = WAL", null).use { c -> c.moveToFirst(); assertEquals("wal", c.getString(0)) }
            db.execSQL("CREATE TABLE recipe (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL)")
            db.execSQL("INSERT INTO recipe (id, name) VALUES ('r1', 'Suppe')")
            db.version = 8
        }
        val vorher = pruefsummen(datei)

        val room = baueDatenbank(kontext, DB)
        try {
            val fehler = assertFailsWith<IllegalStateException> { room.openHelper.writableDatabase }
            assertTrue(fehler.message.orEmpty().contains("8"), fehler.message)
        } finally {
            room.close()
        }
        assertEquals(vorher, pruefsummen(datei))
    }

    /** v10-Datenbank mit einem Tagebucheintrag und aktivem Sync (Trigger wie in Version 10). */
    private fun legeV10An() {
        helper.createDatabase(DB, 10).use { db ->
            SyncTrigger.anlegenFassung10(db)
            listOf(
                "INSERT INTO sync_state (id, active, applyingRemote, serverUrl, cursor) VALUES (1, 1, 0, 'https://foody.homeserver.lan', 9)",
                "INSERT INTO tagebuch_eintrag (id, datum, mahlzeit, art, name, portionen, energieKj, eiweiss, vollstaendig, createdAt, updatedAt) " +
                    "VALUES ('t1', 20379, 'ABENDESSEN', 'REZEPT', 'Pfannkuchen', '2', '1464', '12.5', 1, 1, 5)",
                "DELETE FROM sync_outbox",
            ).forEach(db::execSQL)
        }
    }

    /** v12-Datenbank mit einem Tagebucheintrag, einem gemerkten Produkt und aktivem Sync (Trigger wie in Version 12). */
    private fun legeV12An() {
        helper.createDatabase(DB, 12).use { db ->
            SyncTrigger.anlegenFassung12(db)
            listOf(
                "INSERT INTO sync_state (id, active, applyingRemote, serverUrl, cursor) VALUES (1, 1, 0, 'https://foody.homeserver.lan', 9)",
                "INSERT INTO tagebuch_eintrag (id, datum, mahlzeit, art, name, portionen, energieKj, zucker, zuckerVollstaendig, " +
                    "vollstaendig, eisen, geschaetzt, createdAt, updatedAt) " +
                    "VALUES ('t1', 20379, 'ABENDESSEN', 'REZEPT', 'Pfannkuchen', '2', '1464', '3.5', 1, 1, '4.2', 0, 1, 5)",
                "INSERT INTO off_produkt (id, name, abgerufenAm, createdAt, updatedAt) VALUES ('4000540000108', 'Haferflocken', 1, 1, 1)",
                "DELETE FROM sync_outbox",
            ).forEach(db::execSQL)
        }
    }

    /** v13-Datenbank mit einem Tagebucheintrag und aktivem Sync (Trigger wie in Version 13). */
    private fun legeV13An() {
        helper.createDatabase(DB, 13).use { db ->
            SyncTrigger.anlegenFassung13(db)
            listOf(
                "INSERT INTO sync_state (id, active, applyingRemote, serverUrl, cursor) VALUES (1, 1, 0, 'https://foody.homeserver.lan', 9)",
                "INSERT INTO tagebuch_eintrag (id, datum, mahlzeit, art, name, portionen, energieKj, zucker, zuckerVollstaendig, " +
                    "vollstaendig, eisen, geschaetzt, createdAt, updatedAt) " +
                    "VALUES ('t1', 20379, 'ABENDESSEN', 'REZEPT', 'Pfannkuchen', '2', '1464', '3.5', 1, 1, '4.2', 0, 1, 5)",
                "DELETE FROM sync_outbox",
            ).forEach(db::execSQL)
        }
    }

    /** v14-Datenbank mit einem Tagebucheintrag, seinem offenen Tag und aktivem Sync (Trigger wie in Version 14). */
    private fun legeV14An() {
        helper.createDatabase(DB, 14).use { db ->
            SyncTrigger.anlegenFassung14(db)
            listOf(
                "INSERT INTO sync_state (id, active, applyingRemote, serverUrl, cursor) VALUES (1, 1, 0, 'https://foody.homeserver.lan', 9)",
                "INSERT INTO tagebuch_eintrag (id, datum, mahlzeit, art, name, portionen, energieKj, zucker, zuckerVollstaendig, " +
                    "vollstaendig, eisen, geschaetzt, createdAt, updatedAt) " +
                    "VALUES ('t1', 20379, 'ABENDESSEN', 'REZEPT', 'Pfannkuchen', '2', '1464', '3.5', 1, 1, '4.2', 0, 1, 5)",
                "DELETE FROM sync_outbox",
            ).forEach(db::execSQL)
        }
    }

    /** v11-Datenbank mit Zutaten jeder Herkunft, einem Tagebucheintrag und aktivem Sync. */
    private fun legeV11An() {
        helper.createDatabase(DB, 11).use { db ->
            SyncTrigger.anlegenFassung10(db)
            listOf(
                "INSERT INTO sync_state (id, active, applyingRemote, serverUrl, cursor) VALUES (1, 1, 0, 'https://foody.homeserver.lan', 9)",
                "INSERT INTO ingredient (id, canonicalName, nutrientBasis, energyKj, nutrientSource, createdAt, updatedAt, version) " +
                    "VALUES ('i1', 'Haferflocken', 'PER_100_G', '1500', 'Näherungswert (Startdaten)', 1, 1, 1)",
                "INSERT INTO ingredient (id, canonicalName, nutrientBasis, energyKj, nutrientSource, createdAt, updatedAt, version) " +
                    "VALUES ('i2', 'Vollkornbrot', 'PER_100_G', '885', 'BLS 4.0 (MRI): Vollkornbrot', 1, 1, 1)",
                "INSERT INTO ingredient (id, canonicalName, nutrientBasis, energyKj, nutrientSource, barcode, createdAt, updatedAt, version) " +
                    "VALUES ('i3', 'Kölln Haferflocken', 'PER_100_G', '1600', 'Open Food Facts', '4000540000108', 1, 1, 1)",
                "INSERT INTO ingredient (id, canonicalName, nutrientBasis, energyKj, nutrientSource, barcode, createdAt, updatedAt, version) " +
                    "VALUES ('i4', 'Müsliriegel', 'PER_100_G', '2000', 'Packung (Foto)', '4001', 1, 1, 1)",
                "INSERT INTO ingredient (id, canonicalName, nutrientBasis, energyKj, nutrientSource, createdAt, updatedAt, version) " +
                    "VALUES ('i5', 'Omas Suppe', 'PER_100_G', '400', ' Eigene Angabe ', 1, 1, 1)",
                "INSERT INTO ingredient (id, canonicalName, createdAt, updatedAt, version) VALUES ('i6', 'Wasser', 1, 1, 1)",
                // Mitgelieferte Fremdquellen der Startdaten; Quelle nur aus Leerraum (wie Kotlins trim()) zählt nicht
                "INSERT INTO ingredient (id, canonicalName, nutrientBasis, energyKj, nutrientSource, createdAt, updatedAt, version) " +
                    "VALUES ('i7', 'Fischsauce', 'PER_100_G', '1100', 'USDA FoodData Central 174531: Fischsauce', 1, 1, 1)",
                "INSERT INTO ingredient (id, canonicalName, nutrientBasis, energyKj, nutrientSource, createdAt, updatedAt, version) " +
                    "VALUES ('i8', 'Mehlschwitze', 'PER_100_G', '1900', 'berechnet aus BLS 4.0 (MRI): Butter + Weizenmehl Type 405 (1:1)', 1, 1, 1)",
                "INSERT INTO ingredient (id, canonicalName, nutrientSource, barcode, createdAt, updatedAt, version) " +
                    "VALUES ('i9', 'Leer', char(9) || ' ' || char(10), char(9), 1, 1, 1)",
                "INSERT INTO tagebuch_eintrag (id, datum, mahlzeit, art, name, portionen, energieKj, zucker, zuckerVollstaendig, " +
                    "vollstaendig, createdAt, updatedAt) VALUES ('t1', 20379, 'ABENDESSEN', 'REZEPT', 'Pfannkuchen', '2', '1464', '3.5', 1, 1, 1, 5)",
                "DELETE FROM sync_outbox",
            ).forEach(db::execSQL)
        }
    }

    /** v9-Datenbank wie auf dem Handy: Daten in allen Tabellen, Sync aktiv, Trigger der v1 (hier markiert). */
    private fun legeV9An() {
        helper.createDatabase(DB, 9).use { db ->
            listOf(
                "INSERT INTO ingredient (id, canonicalName, createdAt, updatedAt, version) VALUES ('i1', 'Mehl', 1, 1, 1)",
                "INSERT INTO ingredient (id, canonicalName, createdAt, updatedAt, version, barcode) VALUES ('i2', 'Milch', 1, 1, 1, '4001')",
                "INSERT INTO recipe (id, name, defaultServings, tags, createdAt, updatedAt, version, favorite, sourceUrl) " +
                    "VALUES ('r1', 'Pfannkuchen', 4, '', 1, 1, 1, 1, 'https://example.org/pfannkuchen')",
                "INSERT INTO recipe_ingredient (id, recipeId, ingredientId, amount, unit, sortOrder, optional) VALUES ('ri1', 'r1', 'i1', '250', 'G', 0, 0)",
                "INSERT INTO instruction_step (id, recipeId, position, text) VALUES ('s1', 'r1', 1, 'Verrühren')",
                "INSERT INTO instruction_step (id, recipeId, position, text) VALUES ('s2', 'r1', 2, 'Backen')",
                "INSERT INTO meal_slot (id, date, slotType, recipeId, servings, createdAt, updatedAt) VALUES ('m1', 20379, 'ABENDESSEN', 'r1', 2, 1, 1)",
                "INSERT INTO pantry_item (id, ingredientId, amount, unit, bestBeforeDate, updatedAt) VALUES ('p1', 'i1', '1000', 'G', NULL, 1)",
                "INSERT INTO pantry_item (id, ingredientId, amount, unit, bestBeforeDate, updatedAt) VALUES ('p2', 'i2', '1', 'L', 20400, 1)",
                "INSERT INTO shopping_list (id, name, generationVersion, createdAt, updatedAt) VALUES ('l1', 'Woche', 1, 1, 1)",
                "INSERT INTO shopping_item (id, listId, ingredientId, name, checked, manual, sortOrder, updatedAt, checkedChangedAt) " +
                    "VALUES ('e1', 'l1', 'i1', 'Mehl', 0, 0, 0, 5, 0)",
                "INSERT INTO shopping_item (id, listId, name, checked, manual, sortOrder, updatedAt, checkedChangedAt) " +
                    "VALUES ('e2', 'l1', 'Kerzen', 1, 1, 1, 6, 6)",
                "INSERT INTO shopping_item_source (id, shoppingItemId, mealSlotId, recipeIngredientId, recipeName, date, contributedAmount, unit) " +
                    "VALUES ('q1', 'e1', 'm1', 'ri1', 'Pfannkuchen', 20379, '250', 'G')",
                "INSERT INTO tagebuch_eintrag (id, datum, mahlzeit, art, name, vollstaendig, createdAt, updatedAt) " +
                    "VALUES ('t1', 20379, 'ABENDESSEN', 'REZEPT', 'Pfannkuchen', 1, 1, 1)",
                "INSERT INTO sync_outbox (type, recordId, deleted, queuedAt) VALUES ('pantry_item', 'p1', 0, 500)",
                "INSERT INTO sync_outbox (type, recordId, deleted, queuedAt) VALUES ('recipe', 'r1', 0, 1000)",
                "INSERT INTO sync_outbox (type, recordId, deleted, queuedAt) VALUES ('ingredient', 'i2', 1, 2000)",
                "INSERT INTO sync_record_rev (type, recordId, rev) VALUES ('pantry_item', 'p1', 3)",
                "INSERT INTO sync_record_rev (type, recordId, rev) VALUES ('pantry_item', 'p2', 4)",
                "INSERT INTO sync_record_rev (type, recordId, rev) VALUES ('recipe', 'r1', 7)",
                "INSERT INTO sync_problem (type, recordId, code, at) VALUES ('pantry_item', 'p2', 'ungueltig', 9)",
                "INSERT INTO sync_problem (type, recordId, code, at) VALUES ('ingredient', 'i1', 'konflikt', 9)",
                "INSERT INTO sync_photo_local (uri, sha256, size, modifiedAt) VALUES ('file:///r1.jpg', 'abc', 3, 4)",
                "INSERT INTO sync_photo_wanted (recipeId, sha256) VALUES ('r1', 'def')",
                "INSERT INTO sync_state (id, active, applyingRemote, serverUrl, householdId, cursor, lastSyncAt, lastError) " +
                    "VALUES (1, 1, 0, 'https://foody.homeserver.lan', 'h1', 413, 1700000000000, 'unauthorized')",
            ).forEach(db::execSQL)
            v9Trigger().forEach(db::execSQL)
        }
    }

    /**
     * Trigger einer v9-Datenbank: dieselben Namen wie Version 10, dazu die Vorrats-Trigger und ein veralteter Name.
     * Jeder trägt die Markierung `v9alt`, damit der Test sieht, ob die Migration ihn wirklich ersetzt hat.
     */
    private fun v9Trigger(): List<String> {
        val markiert = SyncTrigger.anweisungenFassung10.map { it.replace(" BEGIN\n", " BEGIN\nSELECT 'v9alt';\n") }
        val vorrat = markiert.filter { Regex("""EXISTS sync_ingredient_a[iud] """).containsMatchIn(it) }
            .map { it.replace("ingredient", "pantry_item") }
        check(vorrat.size == 3)
        val veraltet = "CREATE TRIGGER sync_recipe_veraltet AFTER UPDATE ON recipe BEGIN\nSELECT 'v9alt';\nEND"
        return markiert + vorrat + veraltet
    }

    private val zeilenV9OhneVorrat = mapOf(
        "ingredient" to 2,
        "recipe" to 1,
        "recipe_ingredient" to 1,
        "instruction_step" to 2,
        "meal_slot" to 1,
        "shopping_list" to 1,
        "shopping_item" to 2,
        "shopping_item_source" to 1,
        "tagebuch_eintrag" to 1,
        "sync_outbox" to 2,
        "sync_record_rev" to 1,
        "sync_state" to 1,
        "sync_problem" to 1,
        "sync_photo_local" to 1,
        "sync_photo_wanted" to 1,
    )

    private fun tabelleExistiert(db: SupportSQLiteDatabase, name: String) =
        zahl(db, "SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name = '$name'") > 0

    /** Zeilenzahl je Nutzer- und Sync-Tabelle (ohne Verwaltungstabellen von Room/SQLite/Android). */
    private fun zeilenzahlen(db: SupportSQLiteDatabase): Map<String, Int> {
        val tabellen = zeilen(
            db,
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' " +
                "AND name NOT IN ('room_master_table', 'android_metadata')",
        ).map { it.single() as String }
        return tabellen.associateWith { zahl(db, "SELECT count(*) FROM `$it`") }
    }

    private fun zahl(db: SupportSQLiteDatabase, sql: String): Int =
        db.query(sql).use { c -> c.moveToFirst(); c.getInt(0) }

    private fun syncState(db: SupportSQLiteDatabase): List<Any?> =
        db.query("SELECT active, serverUrl, kontoId, cursor FROM sync_state WHERE id = 1").use { c ->
            c.moveToFirst()
            listOf(c.getInt(0), c.getString(1), if (c.isNull(2)) null else c.getString(2), c.getLong(3))
        }

    private fun triggerNamen(db: SupportSQLiteDatabase): Set<String> =
        zeilen(db, "SELECT name FROM sqlite_master WHERE type = 'trigger'").map { it.single() as String }.toSet()

    /** Alle Zeilen; Zahlen als Long, Text als String, NULL als null. */
    private fun zeilen(db: SupportSQLiteDatabase, sql: String): List<List<Any?>> =
        db.query(sql).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        (0 until c.columnCount).map { i ->
                            when (c.getType(i)) {
                                android.database.Cursor.FIELD_TYPE_NULL -> null
                                android.database.Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                                else -> c.getString(i)
                            }
                        },
                    )
                }
            }
        }

    /** SHA-256 der Datenbankdatei und ihres WAL (falls vorhanden); `-shm` ist nur ein flüchtiger Index. */
    private fun pruefsummen(datei: File): Map<String, String> =
        listOf("", "-wal").map { File(datei.path + it) }.filter { it.exists() }.associate { f ->
            f.name to MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
        }

    private companion object {
        const val DB = "migration-test"
    }
}
