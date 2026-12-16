package de.foody.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Migration 11 → 12: Nährwerte, Herkunft, Produkte und Open Food Facts (ADR 0026).
 *
 * 1. `ingredient` und `tagebuch_eintrag` bekommen die neuen Spalten ([ZusatzNaehrwerte], im Tagebuch auch
 *    Ballaststoffe und Salz); alle neuen Werte sind unbekannt. Nachgetragen wird später einmal je Gerät, nicht hier.
 * 2. Neue Tabellen `off_produkt` (mit Sync-Triggern) und `suche_ohne_treffer` (ohne).
 * 3. Katalog: alles mit Strichcode wird Produkt; die Herkunft kommt aus dem Freitext `nutrientSource` nach den Mustern
 *    von `NaehrwertHerkunft.ausQuelle`. Beide Geräte rechnen dasselbe, deshalb merkt die Migration dafür nichts für
 *    den Sync vor: Der Änderungs-Trigger von `ingredient` ist dabei kurz entfernt.
 *
 * Spalten, Quelltexte und Trigger sind auf den Stand von Version 12 eingefroren: Spätere Nährstoffe oder Sync-Tabellen
 * bringt ihre eigene Migration, sonst scheiterte die nächste an doppelten Spalten.
 */
val MIGRATION_11_12: Migration = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 1.
        val zusatz = SPALTEN_V12
        for (spalte in zusatz) db.execSQL("ALTER TABLE `ingredient` ADD COLUMN `$spalte` TEXT")
        db.execSQL("ALTER TABLE `ingredient` ADD COLUMN `art` TEXT NOT NULL DEFAULT 'ZUTAT'")
        db.execSQL("ALTER TABLE `ingredient` ADD COLUMN `marke` TEXT")
        db.execSQL("ALTER TABLE `ingredient` ADD COLUMN `naehrwertHerkunft` TEXT")
        db.execSQL("ALTER TABLE `ingredient` ADD COLUMN `herkunftCode` TEXT")
        for (spalte in listOf("ballaststoffe", "salz") + zusatz) db.execSQL("ALTER TABLE `tagebuch_eintrag` ADD COLUMN `$spalte` TEXT")
        db.execSQL("ALTER TABLE `tagebuch_eintrag` ADD COLUMN `herkunft` TEXT")
        db.execSQL("ALTER TABLE `tagebuch_eintrag` ADD COLUMN `herkunftCode` TEXT")
        db.execSQL("ALTER TABLE `tagebuch_eintrag` ADD COLUMN `geschaetzt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `tagebuch_eintrag` ADD COLUMN `unvollstaendig` TEXT")

        // 2. Spalten wie createSql in schemas/…/12.json
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `off_produkt` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `marke` TEXT, " +
                "`packungsgroesse` TEXT, `nutrientBasis` TEXT, `energyKj` TEXT, `protein` TEXT, `carbs` TEXT, `fat` TEXT, " +
                "`fiber` TEXT, `sugar` TEXT, `salt` TEXT, `abgerufenAm` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL, " + zusatz.joinToString("") { "`$it` TEXT, " } + "PRIMARY KEY(`id`))",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_off_produkt_name` ON `off_produkt` (`name`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `suche_ohne_treffer` (`begriff` TEXT NOT NULL, `anzahl` INTEGER NOT NULL, " +
                "`zuletzt` INTEGER NOT NULL, PRIMARY KEY(`begriff`))",
        )

        // 3.
        db.execSQL("DROP TRIGGER IF EXISTS `sync_ingredient_au`")
        // Wie Kotlins trim()/isBlank(): Leerzeichen, Tabulator und Zeilenumbrüche
        fun getrimmt(spalte: String) = "TRIM(`$spalte`, ' ' || char(9) || char(10) || char(11) || char(12) || char(13))"
        db.execSQL("UPDATE `ingredient` SET `art` = 'PRODUKT' WHERE `barcode` IS NOT NULL AND ${getrimmt("barcode")} <> ''")
        val q = getrimmt("nutrientSource")
        fun beginnt(praefix: String) = "substr($q, 1, ${praefix.length}) = '$praefix'"
        db.execSQL(
            "UPDATE `ingredient` SET `naehrwertHerkunft` = CASE " +
                "WHEN ${beginnt("BLS 4.0 (MRI): ")} THEN 'BLS' " +
                "WHEN $q = 'Näherungswert (Startdaten)' OR ${beginnt("USDA FoodData Central ")} " +
                "OR ${beginnt("berechnet aus BLS 4.0 (MRI): ")} THEN 'STARTDATEN' " +
                "WHEN ${beginnt("Open Food Facts")} THEN 'OPEN_FOOD_FACTS' " +
                "WHEN $q = 'Packung (Foto)' THEN 'NAEHRWERTTABELLE' " +
                "ELSE 'EIGENE_ANGABE' END " +
                "WHERE `nutrientSource` IS NOT NULL AND $q <> ''",
        )
        // Legt den entfernten und die neuen Trigger von off_produkt an; die übrigen bestehen schon (IF NOT EXISTS).
        SyncTrigger.anlegenFassung12(db)
    }
}

/** Die 21 Spalten von [ZusatzNaehrwerte] in Version 12 (eingefroren). */
internal val SPALTEN_V12 = listOf(
    "gesaettigteFettsaeuren", "alkohol", "natrium", "vitaminA", "vitaminD", "vitaminE", "vitaminK", "vitaminB1",
    "vitaminB2", "niacin", "vitaminB6", "folat", "vitaminB12", "vitaminC", "kalium", "calcium", "magnesium", "phosphor",
    "eisen", "zink", "jod",
)
