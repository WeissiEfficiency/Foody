package de.foody.core.data.startdaten

import android.content.Context
import androidx.core.content.edit
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import de.foody.core.data.Einstellungsschluessel
import de.foody.core.data.Einstellungsschluessel.SEED_VERSION
import de.foody.core.data.bls.BLS_QUELLE
import de.foody.core.data.bls.BlsNachschlag
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.ZusatzNaehrwerte
import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.zutaten.ergaenztUm
import de.foody.domain.BlsLebensmittel
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import java.math.BigDecimal
import java.time.Clock
import javax.inject.Inject

/**
 * Legt fehlende Startzutaten an, aktualisiert unveränderte Starteinträge und ergänzt gleichnamige eigene Zutaten ohne
 * Nährwerte – je [Startdaten.VERSION] einmal, wie die v1 (`seedVersion` in den Prefs `foody`). Unverändert heißt: noch
 * mit einer Startquelle ([Startdaten.startquellen]); ein früheres Stückgewicht wird auch sonst korrigiert.
 * Dazu bekommen aus dem BLS übernommene, nicht geänderte Zutaten alle Werte ihres BLS-Eintrags ([blsNachziehen]).
 * Die v1 glich vorher noch alte Schreibweisen ab; das braucht die V3 nicht: Umsteiger haben Version 8 schon.
 */
class StartdatenLader @Inject constructor(
    private val db: FoodyDatenbank,
    @ApplicationContext private val kontext: Context,
    private val bls: BlsNachschlag,
    /** Zeitstempel der angelegten Zutaten (aus [de.foody.core.data.DatenModul.uhr]). */
    private val uhr: Clock = Clock.systemDefaultZone(),
) {
    /** Anzahl angelegter oder geänderter Zutaten; 0, wenn die Version schon geladen ist. */
    suspend fun ladenWennNoetig(): Int {
        val prefs = kontext.getSharedPreferences(Einstellungsschluessel.PREFS, Context.MODE_PRIVATE)
        val geladen = prefs.getInt(SEED_VERSION, 0)
        if (geladen >= Startdaten.VERSION) return 0
        val geaendert = abgleichen(anlegen = true)
        prefs.edit { putInt(SEED_VERSION, Startdaten.VERSION) }
        return geaendert
    }

    /**
     * Nach dem Wiederherstellen einer Sicherung: Deren Start- und BLS-Zutaten können einen älteren Stand haben, die
     * geladene Version gilt aber weiter. Zieht nur nach, was da ist und unverändert ist; legt nichts an (was in der
     * Sicherung fehlt, fehlt bewusst) und ergänzt keine eigenen Zutaten. Anzahl der geänderten.
     */
    suspend fun nachziehen(): Int = abgleichen(anlegen = false)

    private suspend fun abgleichen(anlegen: Boolean): Int {
        val dao = db.zutatDao()
        val startzutaten = Startdaten.zutaten(uhr.millis())
        val ausBls = blsKandidaten(startzutaten.mapTo(HashSet()) { it.id })
        var geaendert = 0
        db.withTransaction {
            for (start in startzutaten) {
                // Auch über die ID: Ein umbenannter Starteintrag (v1 oder Sync) darf nicht überschrieben werden
                val vorhanden = dao.nachNameOhneGross(start.canonicalName) ?: dao.nachId(start.id)
                if (vorhanden == null && !anlegen) continue
                val neu = when {
                    vorhanden == null -> start
                    // Starteintrag mit Startwerten (gleicher Name, Startquelle): Korrekturen der Nährwerte übernehmen;
                    // Kategorie, Dichte, Stückgewicht, Strichcode, Art und Marke können im Katalog bearbeitet sein und bleiben
                    vorhanden.id == start.id && vorhanden.canonicalName.equals(start.canonicalName, ignoreCase = true) &&
                        vorhanden.nutrientSource in Startdaten.startquellen(start.id) + start.nutrientSource ->
                        start.copy(
                            createdAt = vorhanden.createdAt, version = vorhanden.version,
                            category = vorhanden.category ?: start.category,
                            densityGPerMl = vorhanden.densityGPerMl ?: start.densityGPerMl,
                            pieceWeightG = vorhanden.pieceWeightG ?: start.pieceWeightG,
                            barcode = vorhanden.barcode ?: start.barcode,
                            art = vorhanden.art,
                            marke = vorhanden.marke,
                        )
                    anlegen -> vorhanden.ergaenztUm(start)
                    else -> vorhanden
                }.let { z ->
                    // Ein unverändertes früheres Stückgewicht (Ei mit Schale) wird korrigiert, auch bei eigenen Nährwerten
                    if (z.id == start.id && Startdaten.fruehesStueckgewicht(start.id, z.pieceWeightG)) z.copy(pieceWeightG = start.pieceWeightG) else z
                }
                if (neu != vorhanden) {
                    dao.upsert(neu)
                    geaendert++
                }
            }
            geaendert += blsNachziehen(ausBls)
        }
        return geaendert
    }

    /**
     * Eigene Zutaten mit BLS-Herkunft je 100 g (keine Startzutaten) und ihr BLS-Eintrag nach dem Namen in der Quelle.
     * Liest den Auszug nur, wenn es solche Zutaten gibt.
     */
    private suspend fun blsKandidaten(startIds: Set<String>): List<Pair<ZutatEntity, BlsLebensmittel>> {
        val zutaten = db.zutatDao().alle().filter {
            it.id !in startIds && it.nutrientBasis == NutrientBasis.PER_100_G && it.nutrientSource?.startsWith(BLS_QUELLE) == true
        }
        if (zutaten.isEmpty()) return emptyList()
        val lebensmittel = bls.nachNamen(zutaten.mapTo(HashSet()) { it.nutrientSource!!.removePrefix(BLS_QUELLE) })
        return zutaten.mapNotNull { z -> lebensmittel[z.nutrientSource!!.removePrefix(BLS_QUELLE)]?.let { z to it } }
    }

    /**
     * Aus dem BLS übernommene Zutaten, deren Energie und Makros noch genau die ihres BLS-Eintrags sind (nicht geändert:
     * Ändern macht die Quelle sonst zur eigenen Angabe), bekommen dessen übrige Nährstoffe und Code (ADR 0026, Punkt 8).
     * Frisch gelesen: Zwischen Suchen und Schreiben kann der Sync die Zeile geändert haben. Anzahl der geänderten.
     */
    private suspend fun blsNachziehen(kandidaten: List<Pair<ZutatEntity, BlsLebensmittel>>): Int {
        val dao = db.zutatDao()
        return kandidaten.count { (k, l) ->
            val z = dao.nachId(k.id)?.takeIf { it.nutrientSource == k.nutrientSource && it.wieImBls(l) } ?: return@count false
            val neu = z.copy(zusatz = ZusatzNaehrwerte.aus(l.werte), herkunftCode = l.code)
            if (neu == z) return@count false
            dao.upsert(neu.copy(updatedAt = maxOf(uhr.millis(), z.updatedAt + 1)))
            true
        }
    }

    /**
     * Vergisst die geladene Version (vor „Alle Daten löschen“): [ladenWennNoetig] spielt den Katalog dann neu ein.
     * Gibt die bisherige Version zurück, für [versionWiederherstellen].
     */
    fun versionZuruecksetzen(): Int {
        val prefs = kontext.getSharedPreferences(Einstellungsschluessel.PREFS, Context.MODE_PRIVATE)
        val vorher = prefs.getInt(SEED_VERSION, 0)
        prefs.edit(commit = true) { putInt(SEED_VERSION, 0) }
        return vorher
    }

    /** Setzt die Version zurück auf [vorher] (Löschen war gesperrt, es wurde nichts geleert). */
    fun versionWiederherstellen(vorher: Int) {
        kontext.getSharedPreferences(Einstellungsschluessel.PREFS, Context.MODE_PRIVATE).edit(commit = true) { putInt(SEED_VERSION, vorher) }
    }
}

/** Energie und Makros genau wie im BLS-Eintrag [l] (Zahlen nach Wert; fehlt einer dort, auch hier). */
internal fun ZutatEntity.wieImBls(l: BlsLebensmittel): Boolean {
    fun gleich(a: BigDecimal?, n: Nutrient) = l.werte[n].let { b -> if (a == null || b == null) a == b else a.compareTo(b) == 0 }
    return gleich(energyKj, Nutrient.ENERGY_KJ) && gleich(protein, Nutrient.PROTEIN_G) && gleich(carbs, Nutrient.CARBS_G) &&
        gleich(fat, Nutrient.FAT_G) && gleich(fiber, Nutrient.FIBER_G) && gleich(sugar, Nutrient.SUGAR_G) && gleich(salt, Nutrient.SALT_G)
}
