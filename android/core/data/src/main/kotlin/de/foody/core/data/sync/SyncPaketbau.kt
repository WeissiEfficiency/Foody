package de.foody.core.data.sync

import androidx.room.withTransaction
import de.foody.api.protocol.Protocol
import de.foody.api.protocol.RecipePayload
import de.foody.api.protocol.RecordType
import de.foody.api.protocol.SyncRecord
import de.foody.api.protocol.decode
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.SyncOutboxEntity
import de.foody.core.data.fotos.FotoAblage
import de.foody.core.data.fotos.FotoIndex
import de.foody.core.data.sync.SyncSpeicher.Companion.FOTO_NICHT_UEBERTRAGBAR
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.io.IOException

/**
 * Baut das nächste Push-Paket aus der Outbox (Teil von [SyncSpeicher.naechstesPaket]): prüft und hasht zuerst die
 * eigenen Fotos ohne Transaktion, baut dann in einer Lese-Transaktion die Datensätze samt Foto.
 */
internal class SyncPaketbau(
    private val db: FoodyDatenbank,
    private val ablage: FotoAblage,
    private val index: FotoIndex,
) {
    private val dao get() = db.syncDao()

    /** Siehe [SyncSpeicher.naechstesPaket]; ohne die Prüfung, ob der Sync aktiv ist. */
    suspend fun naechstes(maxDatensaetze: Int, maxBytes: Long, ausser: Set<Fassung>): List<Ausstehend> {
        // Fotos vor der Lese-Transaktion prüfen und hashen: Datei-I/O darf keine Transaktion halten.
        val fotos = fotosPruefen(ausser)
        return db.withTransaction { paketBauen(maxDatensaetze, maxBytes, ausser, fotos) }
    }

    private enum class FotoLage { VORHANDEN, FEHLT, NICHT_UEBERTRAGBAR, UNLESBAR }

    /** Foto eines vorgemerkten Rezepts zum Zeitpunkt der Prüfung. */
    private class GeprueftesFoto(val link: String, val lage: FotoLage, val hash: String? = null, val datei: File? = null)

    /** Prüft und hasht die eigenen Fotos der lebend vorgemerkten Rezepte (Schlüssel: Rezept-ID). Ohne Transaktion. */
    private suspend fun fotosPruefen(ausser: Set<Fassung>): Map<String, GeprueftesFoto> {
        val ergebnis = HashMap<String, GeprueftesFoto>()
        for (e in dao.outbox()) {
            if (e.type != RecordType.RECIPE.wire || e.deleted) continue
            if (Fassung(RecordType.RECIPE, e.recordId, e.queuedAt) in ausser) continue
            val link = db.rezeptDao().nachId(e.recordId)?.imageUri ?: continue
            val datei = ablage.datei(link) ?: continue // fremder Link: wird nie gesendet
            if (!datei.isFile) {
                ergebnis[e.recordId] = GeprueftesFoto(link, FotoLage.FEHLT)
                continue
            }
            // Was der Server dauerhaft ablehnt (zu groß, kein JPEG), erst verkleinern; hilft das nicht, geht das Rezept
            // ohne Foto hinaus (Problem photo_unsyncable), statt den Abgleich zu blockieren.
            var uebertragbar = withContext(Dispatchers.IO) { uebertragbar(datei) }
            if (uebertragbar == false && withContext(Dispatchers.IO) { ablage.verkleinern(datei) }) {
                uebertragbar = withContext(Dispatchers.IO) { uebertragbar(datei) }
            }
            ergebnis[e.recordId] = when (uebertragbar) {
                null -> GeprueftesFoto(link, FotoLage.UNLESBAR)
                false -> GeprueftesFoto(link, FotoLage.NICHT_UEBERTRAGBAR)
                true -> index.hash(link)?.let { GeprueftesFoto(link, FotoLage.VORHANDEN, it, datei) }
                    ?: GeprueftesFoto(link, FotoLage.UNLESBAR)
            }
        }
        return ergebnis
    }

    /**
     * Nimmt der Server die Datei an? Nicht leer, höchstens [Protocol.MAX_PHOTO_BYTES] und mit JPEG-Signatur `FF D8 FF`.
     * `null` = gerade nicht lesbar (kein Dauerzustand: zurückstellen).
     */
    private fun uebertragbar(datei: File): Boolean? = try {
        val groesse = datei.length()
        groesse in 1..Protocol.MAX_PHOTO_BYTES && datei.inputStream().use { ein ->
            val kopf = ByteArray(3)
            ein.read(kopf) == 3 && kopf[0] == 0xFF.toByte() && kopf[1] == 0xD8.toByte() && kopf[2] == 0xFF.toByte()
        }
    } catch (_: IOException) {
        null
    }

    private sealed interface Gebaut {
        data class Fertig(val ausstehend: Ausstehend) : Gebaut
        data object Weg : Gebaut
        data object Zurueckgestellt : Gebaut
    }

    private suspend fun paketBauen(
        maxDatensaetze: Int,
        maxBytes: Long,
        ausser: Set<Fassung>,
        fotos: Map<String, GeprueftesFoto>,
    ): List<Ausstehend> {
        // Innerhalb eines Typs bleibt die Outbox-Reihenfolge (queuedAt) erhalten.
        val eintraege = dao.outbox().mapNotNull { e ->
            val typ = RecordType.entries.firstOrNull { it.wire == e.type } ?: return@mapNotNull null
            (typ to e).takeIf { Fassung(typ, e.recordId, e.queuedAt) !in ausser }
        }
        val lebend = eintraege.filter { !it.second.deleted }.sortedBy { it.first.ordinal }
        val geloescht = eintraege.filter { it.second.deleted }

        val paket = ArrayList<Ausstehend>()
        var bytes = HUELLE_BYTES

        /** Nimmt [a] auf, wenn es noch passt; sonst ist das Paket voll. */
        fun aufnehmen(a: Ausstehend): Boolean {
            if (paket.size >= maxDatensaetze) return false
            val groesse = Protocol.json.encodeToString(SyncRecord.serializer(), a.record).toByteArray().size + 1L
            if (paket.isNotEmpty() && bytes + groesse > maxBytes) return false
            bytes += groesse
            paket += a
            return true
        }

        val verschwunden = ArrayList<Pair<RecordType, SyncOutboxEntity>>()
        for ((typ, e) in lebend) {
            if (paket.size >= maxDatensaetze) break
            when (val g = bauen(typ, e, fotos)) {
                is Gebaut.Fertig -> if (!aufnehmen(g.ausstehend)) return paket
                Gebaut.Weg -> verschwunden += typ to e
                Gebaut.Zurueckgestellt -> Unit // Foto gerade nicht bestimmbar: bleibt in der Outbox
            }
        }
        val loeschungen = (geloescht + verschwunden).sortedWith(
            compareByDescending<Pair<RecordType, SyncOutboxEntity>> { it.first.ordinal }.thenBy { it.second.queuedAt },
        )
        for ((typ, e) in loeschungen) {
            val record = Abbildung.zuSyncRecord(db, typ, e.recordId, geloescht = true) ?: continue
            if (!aufnehmen(Ausstehend(record, e.queuedAt, null, null, null))) break
        }
        return paket
    }

    /** Baut den lebenden Datensatz (ein Schnappschuss in der Transaktion des Paketbaus) samt Foto. */
    private suspend fun bauen(typ: RecordType, e: SyncOutboxEntity, fotos: Map<String, GeprueftesFoto>): Gebaut {
        val id = e.recordId
        val record = Abbildung.zuSyncRecord(db, typ, id, geloescht = false) ?: return Gebaut.Weg
        fun fertig(r: SyncRecord = record, problem: String? = null, hash: String? = null, datei: File? = null) =
            Gebaut.Fertig(Ausstehend(r, e.queuedAt, problem, hash, datei))
        if (typ != RecordType.RECIPE) return fertig()

        // Ein offener Fotowunsch geht vor: das Gerät hat das Foto noch nicht geladen und darf den Server-Stand nicht
        // mit „kein Foto“ überschreiben.
        dao.fotoGewuenscht(id)?.let { return fertig(mitFoto(record, it.sha256), hash = it.sha256) }
        val link = db.rezeptDao().nachId(id)?.imageUri
        if (link == null || !ablage.istEigeneDatei(link)) return fertig() // kein Foto oder fremder Link
        // Seit der Prüfung geändert oder nicht lesbar: zurückstellen – nie `photo = null` für ein eigenes Foto senden.
        val foto = fotos[id]?.takeIf { it.link == link } ?: return Gebaut.Zurueckgestellt
        return when (foto.lage) {
            FotoLage.FEHLT -> fertig() // das Gerät hat das Foto nicht (mehr)
            FotoLage.NICHT_UEBERTRAGBAR -> fertig(problem = FOTO_NICHT_UEBERTRAGBAR)
            FotoLage.UNLESBAR -> Gebaut.Zurueckgestellt
            FotoLage.VORHANDEN -> fertig(mitFoto(record, foto.hash!!), hash = foto.hash, datei = foto.datei)
        }
    }

    private fun mitFoto(record: SyncRecord, hash: String): SyncRecord {
        val payload = RecordType.RECIPE.decode(requireNotNull(record.payload)) as RecipePayload
        val neu = Protocol.json.encodeToJsonElement(RecipePayload.serializer(), payload.copy(photo = hash)) as JsonObject
        return record.copy(payload = neu)
    }

    private companion object {
        /** `{"records":[]}` – die Hülle des Push-Bodys. */
        const val HUELLE_BYTES = 14L
    }
}
