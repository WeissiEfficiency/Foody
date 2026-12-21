package de.foody.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Migration 13 → 14: Ernährung nach Health Connect (ADR 0028). Neue Tabelle `hc_offen` mit den Triggern auf
 * `tagebuch_eintrag`, die jeden geänderten Tag dort vormerken. Bestehende Einträge merkt die Migration nicht vor: Was
 * rückwirkend geschrieben wird, entscheidet erst das Einschalten. Nichts für den Sync.
 *
 * Spalten und Trigger sind auf den Stand von Version 14 eingefroren: Spätere Änderungen bringt ihre eigene Migration.
 */
val MIGRATION_13_14: Migration = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Spalten wie createSql in schemas/…/14.json
        db.execSQL("CREATE TABLE IF NOT EXISTS `hc_offen` (`datum` INTEGER NOT NULL, PRIMARY KEY(`datum`))")
        // Legt die Trigger für Health Connect an; die übrigen bestehen schon (IF NOT EXISTS).
        SyncTrigger.anlegenFassung14(db)
    }
}
