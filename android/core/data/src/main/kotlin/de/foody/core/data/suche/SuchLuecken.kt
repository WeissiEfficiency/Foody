package de.foody.core.data.suche

import androidx.room.withTransaction
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.SucheOhneTrefferEntity
import de.foody.domain.Suchrang
import kotlinx.coroutines.flow.Flow

/**
 * Lücken-Liste (V10, Regel 45): Suchen beim Eintragen, nach denen kein Treffer daraus eingetragen wurde, gezählt je
 * Begriff ([Suchrang.lueckenBegriff]). Nur auf dem Gerät: weder Sync noch Sicherung; „Alle Daten löschen“ leert sie.
 */
class SuchLuecken(private val db: FoodyDatenbank, private val uhr: () -> Long) {
    private val dao = db.sucheOhneTrefferDao()

    /** Häufigste zuerst. */
    fun alle(): Flow<List<SucheOhneTrefferEntity>> = dao.alle()

    /** Zählt [suche] einmal mehr; unter zwei Zeichen nichts. */
    suspend fun merken(suche: String) {
        val begriff = Suchrang.lueckenBegriff(suche) ?: return
        db.withTransaction {
            val anzahl = dao.nachBegriff(begriff)?.anzahl ?: 0
            dao.upsert(SucheOhneTrefferEntity(begriff, anzahl + 1, uhr()))
        }
    }

    suspend fun leeren() = dao.alleLoeschen()
}
