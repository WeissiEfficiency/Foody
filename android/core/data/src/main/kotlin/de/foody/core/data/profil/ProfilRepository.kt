package de.foody.core.data.profil

import androidx.room.withTransaction
import de.foody.api.protocol.ProfilPayload
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.ProfilEntity
import de.foody.domain.Altersgruppe
import de.foody.domain.Geschlecht
import de.foody.domain.Profil
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Das Profil für die Referenzwerte (Regel 54, ADR 0029): genau eine Zeile in `profil`, synchronisiert über die
 * Sync-Trigger wie jede Wurzeltabelle. Solange nie etwas gewählt wurde, gibt es keine Zeile und das Profil ist leer.
 */
class ProfilRepository(private val db: FoodyDatenbank, private val uhr: () -> Long) {
    private val dao get() = db.profilDao()

    /** Das Profil, laufend aktuell; ein unbekannter Name (etwa von einer neueren App) gilt als „Keine Angabe“. */
    fun profil(): Flow<Profil> = dao.beobachten(ProfilPayload.ID).map { it.alsProfil() }.distinctUntilChanged()

    /**
     * Setzt Geschlecht und Altersgruppe (`null` = „Keine Angabe“) per Upsert mit neuem `updatedAt`. Dieselbe Wahl noch
     * einmal schreibt nichts, damit kein Abgleich ohne Änderung entsteht.
     */
    suspend fun setzen(geschlecht: Geschlecht?, altersgruppe: Altersgruppe?) {
        db.withTransaction {
            val alt = dao.nachId(ProfilPayload.ID)
            // Ohne Zeile und ohne Angabe ist ebenfalls nichts zu tun
            if (alt?.geschlecht == geschlecht?.name && alt?.altersgruppe == altersgruppe?.name) return@withTransaction
            val jetzt = uhr()
            dao.upsert(
                ProfilEntity(
                    geschlecht = geschlecht?.name, altersgruppe = altersgruppe?.name, createdAt = alt?.createdAt ?: jetzt, updatedAt = jetzt,
                ),
            )
        }
    }

    private companion object {
        fun ProfilEntity?.alsProfil() = Profil(
            geschlecht = Geschlecht.entries.firstOrNull { it.name == this?.geschlecht },
            altersgruppe = Altersgruppe.entries.firstOrNull { it.name == this?.altersgruppe },
        )
    }
}
