package de.foody.core.data.bls

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import de.foody.core.data.Rechnen
import de.foody.core.data.zutaten.Packungswerte
import de.foody.domain.BlsLebensmittel
import de.foody.domain.BlsSuche
import de.foody.domain.BlsTreffer
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.domain.Suchkandidat
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.CoroutineContext

/**
 * Nachschlagen im Bundeslebensmittelschlüssel: ein nur lesbarer Auszug als Asset (`bls/bls_4_0.tsv`, erzeugt mit
 * `werkzeuge/bls_auszug.py`), getrennt vom Zutatenkatalog und ohne Sync. Geladen wird beim ersten Suchen, danach bleibt
 * er im Speicher (gut 7.000 Zeilen). Tests geben die Zeilen über [oeffnen] direkt vor.
 */
@Singleton
class BlsNachschlag(
    private val oeffnen: () -> Sequence<String>,
    private val rechnen: CoroutineContext,
) {
    @Inject constructor(@ApplicationContext kontext: Context, @Rechnen rechnen: CoroutineContext) : this(
        { kontext.assets.open(ASSET).bufferedReader(Charsets.UTF_8).readLines().asSequence() },
        rechnen,
    )

    private val sperre = Mutex()
    private var geladen: List<BlsLebensmittel>? = null

    /** Treffer für [eingabe] ([BlsSuche.suchen]); leer bei weniger als zwei Zeichen. */
    suspend fun suchen(eingabe: String, max: Int = MAX): List<BlsTreffer> =
        if (eingabe.isBlank()) emptyList() else withContext(rechnen) { BlsSuche.suchen(alle(), eingabe, max) }

    /**
     * Treffer mit Rang ([BlsSuche.gerankt]), um sie mit dem Katalog gemeinsam zu ordnen (Regel 44). Bricht ab, sobald
     * der Aufrufer abbricht (neue Eingabe), statt erst zu Ende zu rechnen.
     */
    suspend fun gerankt(eingabe: String, max: Int = MAX): List<Suchkandidat<BlsTreffer>> = if (eingabe.isBlank()) {
        emptyList()
    } else {
        withContext(rechnen) {
            val job = coroutineContext.job
            BlsSuche.gerankt(alle(), eingabe, max) { job.ensureActive() }
        }
    }

    private suspend fun alle(): List<BlsLebensmittel> = sperre.withLock { geladen ?: blsAuszugLesen(oeffnen()).also { geladen = it } }

    /**
     * Lebensmittel mit genau diesen BLS-Namen. Liest den Auszug, ohne ihn zu behalten, wenn noch nicht gesucht wurde:
     * Das Nachtragen beim Start soll nicht für jeden Prozess 7.000 Zeilen im Speicher lassen.
     */
    suspend fun nachNamen(namen: Set<String>): Map<String, BlsLebensmittel> = if (namen.isEmpty()) {
        emptyMap()
    } else {
        withContext(rechnen) {
            (sperre.withLock { geladen } ?: blsAuszugLesen(oeffnen())).filter { it.name in namen }.associateBy { it.name }
        }
    }

    companion object {
        const val ASSET = "bls/bls_4_0.tsv"
        const val MAX = 15
    }
}

/** Anfang der Herkunft übernommener BLS-Zutaten; danach folgt der Name im BLS. */
const val BLS_QUELLE = NaehrwertHerkunft.BLS_PRAEFIX

/** Herkunft wie bei den Startdaten: „BLS 4.0 (MRI): <Name im BLS>“. */
fun BlsLebensmittel.quelle(): String = "$BLS_QUELLE$name"

/** Werte des Treffers als Packung (je 100 g), damit der Katalog sie wie einen Scan übernimmt. */
fun BlsTreffer.alsPackung(): Packungswerte =
    Packungswerte(name = vorschlagName, basis = NutrientBasis.PER_100_G, werte = lebensmittel.werte, strichcode = null, quelle = lebensmittel.quelle())

/**
 * Spalten nach Code und Name, wenn der Auszug keine Kopfzeile hat (Tests): die sieben alten in ihrer Reihenfolge,
 * dahinter die übrigen wie in `werkzeuge/bls_auszug.py`.
 */
private val OHNE_KOPF: List<Nutrient?> = listOf(
    Nutrient.ENERGY_KJ, Nutrient.PROTEIN_G, Nutrient.CARBS_G, Nutrient.SUGAR_G, Nutrient.FAT_G, Nutrient.FIBER_G, Nutrient.SALT_G,
).let { alt -> alt + (Nutrient.entries - alt.toSet()) }

private const val KOPF = "code\t"

/**
 * Liest den Auszug: Kommentarzeilen (`#`) fallen weg, die Kopfzeile ordnet die Spalten den Nährstoffen zu
 * (`Nutrient.schluessel`, unbekannte Spalten zählen nicht), leere Werte heißen „unbekannt“.
 */
internal fun blsAuszugLesen(zeilen: Sequence<String>): List<BlsLebensmittel> {
    var spalten = OHNE_KOPF
    return zeilen
        .filterNot { it.isBlank() || it.startsWith("#") }
        .filter { zeile ->
            if (zeile.startsWith(KOPF)) spalten = zeile.split('\t').drop(2).map(Nutrient::ausSchluessel)
            !zeile.startsWith(KOPF)
        }
        .map { zeile ->
            val felder = zeile.split('\t')
            val werte = buildMap {
                spalten.forEachIndexed { i, n ->
                    if (n != null) felder.getOrNull(i + 2)?.takeIf { it.isNotBlank() }?.let { put(n, BigDecimal(it)) }
                }
            }
            BlsLebensmittel(code = felder[0], name = felder[1], werte = werte)
        }
        .toList()
}
