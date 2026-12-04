package de.foody.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Migration 10 → 11: Zucker im Tagebuch. Bestehende Einträge bekommen `zucker = NULL` (unbekannt) und
 * `zuckerVollstaendig = 0`; nachgerechnet wird später einmal je Gerät, nicht hier. `ALTER TABLE … ADD COLUMN` löst
 * keine Trigger aus, die Migration merkt also nichts für den Sync vor.
 */
val MIGRATION_10_11: Migration = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `tagebuch_eintrag` ADD COLUMN `zucker` TEXT")
        db.execSQL("ALTER TABLE `tagebuch_eintrag` ADD COLUMN `zuckerVollstaendig` INTEGER NOT NULL DEFAULT 0")
    }
}
