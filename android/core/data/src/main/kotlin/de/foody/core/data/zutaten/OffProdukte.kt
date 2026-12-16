package de.foody.core.data.zutaten

import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.OffProduktEntity
import de.foody.domain.Nutrient
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal

/**
 * Gemerkte Produkte aus Open Food Facts (`off_produkt`, ADR 0026, Regel 46): Was per Strichcode gefunden oder aus der
 * Markensuche gewählt wurde, steht danach offline in der Suche und geht per Sync aufs andere Gerät.
 */
class OffProdukte(private val db: FoodyDatenbank, private val uhr: () -> Long) {
    private val dao = db.offProduktDao()

    fun alle(): Flow<List<OffProduktEntity>> = dao.beobachten()

    /**
     * Merkt [p], wenn es aus Open Food Facts stammt, einen gültigen Strichcode ([STRICHCODE], sonst scheiterten Sync und
     * Sicherung daran) und einen Namen hat; Texte höchstens [MAX_TEXT] Zeichen. Ein schon gemerktes Produkt bekommt die
     * neuen Werte und behält seinen Anlagezeitpunkt und seine Schreibweise der Marke. Unverändert (auch „2252.0“ statt
     * „2252“) wird nichts geschrieben: kein unnötiger Sync.
     */
    suspend fun merken(p: Packungswerte) {
        if (p.quelle != Packungswerte.QUELLE_OFF) return
        val code = p.strichcode?.trim()?.takeIf(STRICHCODE::matches) ?: return
        val name = p.name?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_TEXT) ?: return
        val alt = dao.nachId(code)
        val jetzt = uhr()
        val marke = p.marke?.take(MAX_TEXT)?.let { m -> alt?.marke?.takeIf { it.equals(m, ignoreCase = true) } ?: m }
        val neu = (alt ?: OffProduktEntity(id = code, name = name, abgerufenAm = jetzt, createdAt = jetzt, updatedAt = jetzt))
            .copy(name = name, marke = marke, packungsgroesse = p.packungsgroesse?.take(MAX_TEXT))
            .mitNaehrwerten(p.basis, p.werte.mapValues { (_, w) -> einheitlich(w) })
        if (alt != null && neu == alt) return
        dao.upsert(neu.copy(abgerufenAm = jetzt, updatedAt = jetzt))
    }

    companion object {
        /** Strichcode, wie ihn Sync-Server und Sicherung annehmen. */
        val STRICHCODE = Regex("^[0-9]{1,14}$")

        /** Längste Texte (Name, Marke, Packungsgröße), die der Sync-Server annimmt. */
        const val MAX_TEXT = 200

        /** Ohne überflüssige Nullen, damit gleiche Werte gleich bleiben (`2252.0` = `2252`). */
        private fun einheitlich(w: BigDecimal): BigDecimal = w.stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }
    }
}

/** Als Packung, wie sie ein Strichcode-Treffer liefert (zum Eintragen und Übernehmen). */
fun OffProduktEntity.packung(): Packungswerte = Packungswerte(
    name = name, basis = nutrientBasis,
    werte = naehrwerte().mapNotNull { (n, w) -> w?.let { n to it } }.toMap<Nutrient, BigDecimal>(),
    strichcode = id, quelle = Packungswerte.QUELLE_OFF, marke = marke, packungsgroesse = packungsgroesse,
)
