package de.foody.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * Lokale Datenbank (`foody.db`), Version 15: Profil für die Referenzwerte ([MIGRATION_14_15], ADR 0029). Version 14:
 * offene Tage für Health Connect ([MIGRATION_13_14], ADR 0028). Version 13:
 * Mahlzeit-Vorlagen ([MIGRATION_12_13], ADR 0027). Version 12: Nährwerte
 * von V4, Herkunft, Produkte, Open Food Facts und erfolglose Suchen ([MIGRATION_11_12], ADR 0026). Version 11: Zucker
 * im Tagebuch ([MIGRATION_10_11]). Davor Version 10 = Schema 9 der v1 ohne `pantry_item` und mit `sync_state.kontoId`
 * statt `householdId`; sie entstand auf dem Handy per Migration 9 → 10 aus der v1-Datenbank.
 * Schemata liegen unter `schemas/`; nie destruktive Migrationen.
 */
@Database(
    entities = [
        ZutatEntity::class,
        RezeptEntity::class,
        RezeptZutatEntity::class,
        ArbeitsschrittEntity::class,
        PlanEintragEntity::class,
        EinkaufslisteEntity::class,
        EinkaufsartikelEntity::class,
        EinkaufsartikelQuelleEntity::class,
        TagebuchEintragEntity::class,
        SyncOutboxEntity::class,
        SyncRevisionEntity::class,
        SyncZustandEntity::class,
        SyncProblemEntity::class,
        SyncFotoLokalEntity::class,
        SyncFotoGewuenschtEntity::class,
        OffProduktEntity::class,
        SucheOhneTrefferEntity::class,
        MahlzeitVorlageEntity::class,
        HcOffenEntity::class,
        ProfilEntity::class,
    ],
    version = 15,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class FoodyDatenbank : RoomDatabase() {
    abstract fun zutatDao(): ZutatDao

    abstract fun rezeptDao(): RezeptDao

    abstract fun rezeptZutatDao(): RezeptZutatDao

    abstract fun arbeitsschrittDao(): ArbeitsschrittDao

    abstract fun planEintragDao(): PlanEintragDao

    abstract fun einkaufslisteDao(): EinkaufslisteDao

    abstract fun einkaufsartikelDao(): EinkaufsartikelDao

    abstract fun einkaufsartikelQuelleDao(): EinkaufsartikelQuelleDao

    abstract fun tagebuchDao(): TagebuchDao

    abstract fun syncDao(): SyncDao

    abstract fun offProduktDao(): OffProduktDao

    abstract fun sucheOhneTrefferDao(): SucheOhneTrefferDao

    abstract fun mahlzeitVorlageDao(): MahlzeitVorlageDao

    abstract fun hcOffenDao(): HcOffenDao

    abstract fun profilDao(): ProfilDao

    companion object {
        const val NAME = "foody.db"

        /** Pflicht beim Bauen: legt bei einer neuen Datenbank `sync_state` und die [SyncTrigger] an. */
        val CALLBACK: RoomDatabase.Callback = SyncTrigger.Callback
    }
}
