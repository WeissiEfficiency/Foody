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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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
        repo.geschlechtSetzen(Geschlecht.FRAU)
        repo.altersgruppeSetzen(Altersgruppe.AB_25)
        assertEquals(Profil(Geschlecht.FRAU, Altersgruppe.AB_25), repo.profil().first())
        assertEquals(
            ProfilEntity(id = ProfilPayload.ID, geschlecht = "FRAU", altersgruppe = "AB_25", createdAt = 5_000, updatedAt = 5_000),
            db.profilDao().nachId(ProfilPayload.ID),
        )

        jetzt = 7_000
        repo.geschlechtSetzen(null)
        assertEquals(Profil(altersgruppe = Altersgruppe.AB_25), repo.profil().first())
        assertEquals(
            ProfilEntity(id = ProfilPayload.ID, geschlecht = null, altersgruppe = "AB_25", createdAt = 5_000, updatedAt = 7_000),
            db.profilDao().nachId(ProfilPayload.ID),
        )

        repo.geschlechtSetzen(Geschlecht.MANN)
        repo.altersgruppeSetzen(null)
        assertEquals(Profil(geschlecht = Geschlecht.MANN), repo.profil().first())
    }

    /** Beide Angaben gleichzeitig gesetzt: Jeder Aufruf nimmt den anderen Wert aus der Zeile, keiner geht verloren. */
    @Test
    fun gleichzeitigGesetztGehtNichtsVerloren() = runTest {
        repeat(20) { runde ->
            db.profilDao().loeschen(ProfilPayload.ID)
            listOf(
                async(Dispatchers.IO) { repo.geschlechtSetzen(Geschlecht.FRAU) },
                async(Dispatchers.IO) { repo.altersgruppeSetzen(Altersgruppe.AB_25) },
            ).awaitAll()
            assertEquals(Profil(Geschlecht.FRAU, Altersgruppe.AB_25), repo.profil().first(), "Runde $runde")
        }
    }

    /** Dieselbe Wahl noch einmal ändert nichts: kein neuer Zeitstempel, nichts für den Sync. */
    @Test
    fun unveraendertSchreibtNichts() = runTest {
        repo.geschlechtSetzen(null)
        repo.altersgruppeSetzen(null)
        assertNull(db.profilDao().nachId(ProfilPayload.ID))
        repo.geschlechtSetzen(Geschlecht.MANN)
        repo.altersgruppeSetzen(Altersgruppe.AB_65)
        db.syncDao().upsertZustand(SyncZustandEntity(active = true))
        jetzt = 9_000
        repo.geschlechtSetzen(Geschlecht.MANN)
        repo.altersgruppeSetzen(Altersgruppe.AB_65)
        assertEquals(5_000, db.profilDao().nachId(ProfilPayload.ID)?.updatedAt)
        assertEquals(emptyList(), db.syncDao().outbox())
    }

    @Test
    fun aendernMerktFuerDenSyncVor() = runTest {
        db.syncDao().upsertZustand(SyncZustandEntity(active = true))
        repo.geschlechtSetzen(Geschlecht.FRAU)
        assertEquals(listOf("profil" to ProfilPayload.ID), db.syncDao().outbox().map { it.type to it.recordId })
        // Was die Abbildung daraus sendet, nimmt der Server an
        assertNull(PayloadValidator.validate(Abbildung.profilAlsSyncRecord(db.profilDao().nachId(ProfilPayload.ID)!!)))
    }

    /** Ein unbekannter Name gilt als „Keine Angabe“. */
    @Test
    fun unbekannterNameGiltAlsKeineAngabe() = runTest {
        db.profilDao().upsert(ProfilEntity(geschlecht = "DIVERS", altersgruppe = "AB_19", createdAt = 1, updatedAt = 1))
        assertEquals(Profil(altersgruppe = Altersgruppe.AB_19), repo.profil().first())
    }
}
