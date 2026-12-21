package de.foody.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Migration 12 → 13: Mahlzeit-Vorlagen (ADR 0027). Neue Tabelle `mahlzeit_vorlage` mit ihren Sync-Triggern; die
 * Positionen stehen als JSON-Liste in einer Spalte. Bestehende Daten bleiben unberührt, die Migration merkt nichts für
 * den Sync vor.
 *
 * Spalten und Trigger sind auf den Stand von Version 13 eingefroren: Spätere Änderungen bringt ihre eigene Migration.
 */
val MIGRATION_12_13: Migration = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Spalten wie createSql in schemas/…/13.json
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `mahlzeit_vorlage` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `mahlzeit` TEXT NOT NULL, " +
                "`positionen` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        // Legt die Trigger von mahlzeit_vorlage an; die übrigen bestehen schon (IF NOT EXISTS).
        SyncTrigger.anlegenFassung13(db)
    }
}
