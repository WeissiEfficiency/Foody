package de.foody.core.data

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.MIGRATION_10_11
import de.foody.core.data.db.MIGRATION_11_12
import de.foody.core.data.db.MIGRATION_12_13
import de.foody.core.data.db.MIGRATION_13_14
import de.foody.core.data.db.MIGRATION_14_15
import de.foody.core.data.db.MIGRATION_9_10
import de.foody.core.data.einkauf.EinkaufRepository
import de.foody.core.data.einkauf.IgnorierteSchluessel
import de.foody.core.data.fotos.FotoAblage
import de.foody.core.data.fotos.FotoIndex
import de.foody.core.data.kochen.KochenRepository
import de.foody.core.data.profil.ProfilRepository
import de.foody.core.data.rezepte.RezeptImportDienst
import de.foody.core.data.rezepte.RezeptImporter
import de.foody.core.data.rezepte.RezeptRepository
import de.foody.core.data.rezeptimport.PortionenNachtrag
import de.foody.core.data.sicherung.Sicherung
import de.foody.core.data.startdaten.StartdatenLader
import de.foody.core.data.suche.SuchLuecken
import de.foody.core.data.sync.SyncSpeicher
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.vorlagen.VorlagenRepository
import de.foody.core.data.woche.WocheRepository
import de.foody.core.data.zutaten.OffProdukte
import de.foody.core.data.zutaten.ZutatenRepository
import kotlinx.coroutines.Dispatchers
import java.time.Clock
import javax.inject.Singleton
import kotlin.coroutines.CoroutineContext

/**
 * Baut die Datenbank `foody.db`: Migrationen 9 → 10 (v1 → V3), 10 → 11 (Zucker), 11 → 12 (Nährwerte von V4),
 * 12 → 13 (Mahlzeit-Vorlagen), 13 → 14 (Health Connect) und 14 → 15 (Profil für die Referenzwerte), Callback für neue
 * Datenbanken, **nie** ein destruktiver Fallback – ohne Migrationspfad (z. B. Version 8) scheitert das Öffnen, die Daten
 * bleiben unberührt.
 * [name] nur für Tests abweichend.
 */
fun baueDatenbank(context: Context, name: String = FoodyDatenbank.NAME): FoodyDatenbank =
    Room.databaseBuilder(context, FoodyDatenbank::class.java, name)
        .addMigrations(MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15)
        .addCallback(FoodyDatenbank.CALLBACK)
        .build()

/** Hilt-Modul der Datenschicht. */
@Module
@InstallIn(SingletonComponent::class)
object DatenModul {
    /** Siehe [Rechnen]. */
    @Provides
    @Rechnen
    fun rechnen(): CoroutineContext = Dispatchers.Default

    @Provides
    @Singleton
    fun datenbank(@ApplicationContext context: Context): FoodyDatenbank = baueDatenbank(context)

    @Provides
    @Singleton
    fun fotoAblage(@ApplicationContext context: Context): FotoAblage = FotoAblage(context)

    @Provides
    @Singleton
    fun fotoIndex(db: FoodyDatenbank, ablage: FotoAblage): FotoIndex = FotoIndex(db.syncDao(), ablage)

    /** Singleton: [SyncSpeicher.laufSperre] muss für Sync-Lauf, Trennen und das Ersetzen beim Aktivieren dieselbe sein. */
    @Provides
    @Singleton
    fun syncSpeicher(db: FoodyDatenbank, ablage: FotoAblage, index: FotoIndex): SyncSpeicher = SyncSpeicher(db, ablage, index)

    @Provides
    @Singleton
    fun sicherung(
        @ApplicationContext context: Context,
        db: FoodyDatenbank,
        ablage: FotoAblage,
        sync: SyncSpeicher,
        startdaten: StartdatenLader,
    ): Sicherung = Sicherung(context, db, ablage, sync, startdaten)

    /** Uhr für alle Bereiche, die „jetzt“ oder „heute“ brauchen (in Tests eine feste Uhr). */
    @Provides
    fun uhr(): Clock = Clock.systemDefaultZone()

    @Provides
    @Singleton
    fun portionenNachtrag(db: FoodyDatenbank): PortionenNachtrag = PortionenNachtrag(db)

    @Provides
    @Singleton
    fun tagebuchRepository(db: FoodyDatenbank): TagebuchRepository = TagebuchRepository(db, System::currentTimeMillis)

    @Provides
    @Singleton
    fun vorlagenRepository(db: FoodyDatenbank): VorlagenRepository = VorlagenRepository(db, System::currentTimeMillis)

    @Provides
    @Singleton
    fun profilRepository(db: FoodyDatenbank): ProfilRepository = ProfilRepository(db, System::currentTimeMillis)

    @Provides
    @Singleton
    fun suchLuecken(db: FoodyDatenbank): SuchLuecken = SuchLuecken(db, System::currentTimeMillis)

    @Provides
    @Singleton
    fun offProdukte(db: FoodyDatenbank): OffProdukte = OffProdukte(db, System::currentTimeMillis)

    @Provides
    @Singleton
    fun rezeptRepository(db: FoodyDatenbank, ablage: FotoAblage, @Rechnen rechnen: CoroutineContext): RezeptRepository =
        RezeptRepository(db, ablage, rechnen, System::currentTimeMillis)

    @Provides
    @Singleton
    fun kochenRepository(db: FoodyDatenbank): KochenRepository = KochenRepository(db, System::currentTimeMillis)

    @Provides
    @Singleton
    fun wocheRepository(db: FoodyDatenbank, rezepte: RezeptRepository, @Rechnen rechnen: CoroutineContext): WocheRepository =
        WocheRepository(db, rezepte, System::currentTimeMillis, rechnen)

    @Provides
    @Singleton
    fun ignorierteSchluessel(@ApplicationContext context: Context): IgnorierteSchluessel =
        IgnorierteSchluessel(context.getSharedPreferences("einkauf", Context.MODE_PRIVATE))

    @Provides
    @Singleton
    fun einkaufRepository(db: FoodyDatenbank, ignoriert: IgnorierteSchluessel, @Rechnen rechnen: CoroutineContext): EinkaufRepository =
        EinkaufRepository(db, System::currentTimeMillis, ignoriert, rechnen)

    @Provides
    @Singleton
    fun zutatenRepository(db: FoodyDatenbank): ZutatenRepository = ZutatenRepository(db, System::currentTimeMillis)

    @Provides
    fun rezeptImporter(dienst: RezeptImportDienst): RezeptImporter = dienst
}
