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

    /** Das Profil, laufend aktuell; ein unbekannter Name gilt als „Keine Angabe“. */
    fun profil(): Flow<Profil> = dao.beobachten(ProfilPayload.ID).map { it.alsProfil() }.distinctUntilChanged()

    /** Setzt das Geschlecht (`null` = „Keine Angabe“); die Altersgruppe bleibt, wie sie in der Zeile steht. */
    suspend fun geschlechtSetzen(g: Geschlecht?) = aendern { it.copy(geschlecht = g?.name) }

    /** Setzt die Altersgruppe (`null` = „Keine Angabe“); das Geschlecht bleibt, wie es in der Zeile steht. */
    suspend fun altersgruppeSetzen(a: Altersgruppe?) = aendern { it.copy(altersgruppe = a?.name) }

    /**
     * Liest und schreibt in einer Transaktion, damit zwei Änderungen kurz nacheinander sich nicht überschreiben; Upsert
     * mit neuem `updatedAt`. Dieselbe Wahl noch einmal schreibt nichts, damit kein Abgleich ohne Änderung entsteht; ohne
     * Zeile gilt das auch für „Keine Angabe“.
     */
    private suspend fun aendern(aenderung: (ProfilEntity) -> ProfilEntity) {
        db.withTransaction {
            val jetzt = uhr()
            val alt = dao.nachId(ProfilPayload.ID) ?: ProfilEntity(createdAt = jetzt, updatedAt = jetzt)
            val neu = aenderung(alt)
            if (neu != alt) dao.upsert(neu.copy(updatedAt = jetzt))
        }
    }

    private companion object {
        fun ProfilEntity?.alsProfil() = Profil(
            geschlecht = Geschlecht.entries.firstOrNull { it.name == this?.geschlecht },
            altersgruppe = Altersgruppe.entries.firstOrNull { it.name == this?.altersgruppe },
        )
    }
}
