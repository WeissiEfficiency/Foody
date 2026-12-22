package de.foody.core.data.profil

import androidx.room.Room
import de.foody.api.protocol.PayloadValidator
import de.foody.api.protocol.ProfilPayload
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.ProfilEntity
import de.foody.core.data.db.SyncZustandEntity
import de.foody.core.data.sync.Abbildung
import de.foody.domain.Altersgruppe
import de.foody.domain.Geschlecht
import de.foody.domain.Profil
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Profil für die Referenzwerte (Regel 54, ADR 0029): eine Zeile, Upsert, Sync-Vormerkung. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class ProfilRepositoryTest {
    private lateinit var db: FoodyDatenbank
    private lateinit var repo: ProfilRepository
    private var jetzt = 5_000L

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FoodyDatenbank::class.java)
            .addCallback(FoodyDatenbank.CALLBACK).allowMainThreadQueries().build()
        repo = ProfilRepository(db) { jetzt }
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun ohneZeileLeeresProfil() = runTest {
        assertEquals(Profil(), repo.profil().first())
        assertNull(db.profilDao().nachId(ProfilPayload.ID))
    }

    @Test
    fun setzenLegtAnUndAendertDieEineZeile() = runTest {
        repo.setzen(Geschlecht.FRAU, Altersgruppe.AB_25)
        assertEquals(Profil(Geschlecht.FRAU, Altersgruppe.AB_25), repo.profil().first())
        assertEquals(
            ProfilEntity(id = ProfilPayload.ID, geschlecht = "FRAU", altersgruppe = "AB_25", createdAt = 5_000, updatedAt = 5_000),
            db.profilDao().nachId(ProfilPayload.ID),
        )

        jetzt = 7_000
        repo.setzen(null, Altersgruppe.AB_51)
        assertEquals(Profil(altersgruppe = Altersgruppe.AB_51), repo.profil().first())
        assertEquals(
            ProfilEntity(id = ProfilPayload.ID, geschlecht = null, altersgruppe = "AB_51", createdAt = 5_000, updatedAt = 7_000),
            db.profilDao().nachId(ProfilPayload.ID),
        )
    }

    /** Dieselbe Wahl noch einmal ändert nichts: kein neuer Zeitstempel, nichts für den Sync. */
    @Test
    fun unveraendertSchreibtNichts() = runTest {
        repo.setzen(null, null)
        assertNull(db.profilDao().nachId(ProfilPayload.ID))
        repo.setzen(Geschlecht.MANN, Altersgruppe.AB_65)
        db.syncDao().upsertZustand(SyncZustandEntity(active = true))
        jetzt = 9_000
        repo.setzen(Geschlecht.MANN, Altersgruppe.AB_65)
        assertEquals(5_000, db.profilDao().nachId(ProfilPayload.ID)?.updatedAt)
        assertEquals(emptyList(), db.syncDao().outbox())
    }

    @Test
    fun aendernMerktFuerDenSyncVor() = runTest {
        db.syncDao().upsertZustand(SyncZustandEntity(active = true))
        repo.setzen(Geschlecht.FRAU, null)
        assertEquals(listOf("profil" to ProfilPayload.ID), db.syncDao().outbox().map { it.type to it.recordId })
        // Was die Abbildung daraus sendet, nimmt der Server an
        assertNull(PayloadValidator.validate(Abbildung.profilAlsSyncRecord(db.profilDao().nachId(ProfilPayload.ID)!!)))
    }

    /** Ein unbekannter Name (etwa von einer neueren App) gilt als „Keine Angabe“. */
    @Test
    fun unbekannterNameGiltAlsKeineAngabe() = runTest {
        db.profilDao().upsert(ProfilEntity(geschlecht = "DIVERS", altersgruppe = "AB_19", createdAt = 1, updatedAt = 1))
        assertEquals(Profil(altersgruppe = Altersgruppe.AB_19), repo.profil().first())
    }
}
