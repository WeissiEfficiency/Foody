package de.foody.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Migration 14 → 15: Profil für die Referenzwerte (ADR 0029). Neue Tabelle `profil` (höchstens eine Zeile) mit ihren
 * Sync-Triggern. Die Migration legt keine Zeile an und merkt nichts für den Sync vor: Ein Profil gibt es erst, wenn
 * jemand Geschlecht oder Altersgruppe wählt.
 *
 * Spalten und Trigger sind auf den Stand von Version 15 eingefroren: Spätere Änderungen bringt ihre eigene Migration.
 */
val MIGRATION_14_15: Migration = object : Migration(14, 15) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Spalten wie createSql in schemas/…/15.json
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `profil` (`id` TEXT NOT NULL, `geschlecht` TEXT, `altersgruppe` TEXT, " +
                "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        // Legt die Trigger von profil an; die übrigen bestehen schon (IF NOT EXISTS).
        SyncTrigger.anlegenFassung15(db)
    }
}
