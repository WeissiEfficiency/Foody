package de.foody.core.gesundheit

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import de.foody.core.data.gesundheit.OffeneTage
import de.foody.domain.Gesundheitsdaten
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Wann geschrieben wird: als eindeutiger, einmaliger WorkManager-Auftrag [AUFTRAG] ([GesundheitAuftrag]), etwa eine
 * Minute ([VERZOEGERUNG_SEKUNDEN]) nach einer Änderung im Tagebuch, auch im Hintergrund. Angestoßen wird bei jedem
 * Schreiben im Tagebuch ([OffeneTage.aenderungen], einmal auch beim App-Start), wenn es offene Tage gibt. Ein wartender
 * Auftrag wird dabei ersetzt; so bündelt die Verzögerung schnelle Änderungen. Läuft gerade einer, kommt ein neuer
 * hinter ihn (`APPEND_OR_REPLACE`): Der laufende hat die offenen Tage womöglich schon gelesen, ein Tag, der jetzt dazu
 * kommt oder sich ändert, bliebe sonst liegen. Wartet hinter dem laufenden schon einer, genügt der. Ausgeschaltet plant
 * nichts.
 */
@Singleton
class GesundheitPlaner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val einstellung: GesundheitEinstellung,
    private val offen: OffeneTage,
    private val uhr: Clock,
    @GesundheitBereich private val bereich: CoroutineScope,
) {
    private val workManager get() = WorkManager.getInstance(context)
    private var beobachtung: Job? = null

    /** Beim App-Start: das Tagebuch beobachten; ein zweiter Aufruf tut nichts. */
    @Synchronized
    fun beimStart() {
        if (beobachtung?.isActive == true) return
        beobachtung = bereich.launch {
            offen.aenderungen().collect {
                if (einstellung.an.value && offen.alle().isNotEmpty()) anstossen(VERZOEGERUNG_SEKUNDEN)
            }
        }
    }

    /** Plant einen Lauf in [verzoegerungSekunden], wenn eingeschaltet. */
    suspend fun anstossen(verzoegerungSekunden: Long) {
        if (!einstellung.an.value) return
        val auftraege = workManager.getWorkInfosForUniqueWorkFlow(AUFTRAG).first()
        val laeuft = auftraege.any { it.state == WorkInfo.State.RUNNING }
        val folgt = auftraege.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED }
        when {
            !laeuft -> einreihen(ExistingWorkPolicy.REPLACE, verzoegerungSekunden)
            !folgt -> einreihen(ExistingWorkPolicy.APPEND_OR_REPLACE, verzoegerungSekunden)
            // Hinter dem laufenden wartet schon einer: Er liest die neuen Tage
            else -> Unit
        }
    }

    /** Ein Lauf endet mit offenen Tagen: einen weiteren hinter ihm einplanen. */
    fun nachLauf() {
        if (einstellung.an.value) einreihen(ExistingWorkPolicy.APPEND_OR_REPLACE, VERZOEGERUNG_SEKUNDEN)
    }

    /**
     * Der letzte Versuch ist gescheitert: ein später Lauf in [SPAETER_SEKUNDEN] hinter dem laufenden, damit die offenen
     * Tage nicht liegen bleiben, bis sich wieder etwas ändert. Eine Änderung im Tagebuch ersetzt ihn durch einen
     * baldigen.
     */
    fun spaeter() {
        if (einstellung.an.value) einreihen(ExistingWorkPolicy.APPEND_OR_REPLACE, SPAETER_SEKUNDEN)
    }

    /**
     * Einträge warten auf ihre feste Uhrzeit (oder eine Änderung ist noch keine Minute alt): ein Lauf bei [bis] hinter
     * dem laufenden. Folgt schon einer, genügt der: Er
     * schreibt den Tag auch und plant selbst weiter. Eine Änderung im Tagebuch ersetzt den wartenden.
     */
    suspend fun warten(bis: Instant) {
        if (!einstellung.an.value) return
        val folgt = workManager.getWorkInfosForUniqueWorkFlow(AUFTRAG).first()
            .any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED }
        if (!folgt) einreihen(ExistingWorkPolicy.APPEND_OR_REPLACE, Duration.between(uhr.instant(), bis).seconds.coerceAtLeast(0) + 1)
    }

    private fun einreihen(regel: ExistingWorkPolicy, verzoegerungSekunden: Long) {
        val auftrag = OneTimeWorkRequestBuilder<GesundheitAuftrag>()
            .setInitialDelay(verzoegerungSekunden, TimeUnit.SECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SEKUNDEN, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniqueWork(AUFTRAG, regel, auftrag)
    }

    companion object {
        /** Eindeutiger Name des Auftrags. */
        const val AUFTRAG = "foody-health-connect"

        /** Abstand nach einer Änderung im Tagebuch. */
        const val VERZOEGERUNG_SEKUNDEN = Gesundheitsdaten.RUHE_SEKUNDEN

        /** Abstand des späten Laufs nach dem letzten gescheiterten Versuch: 6 Stunden. */
        const val SPAETER_SEKUNDEN = 6 * 60 * 60L
        private const val BACKOFF_SEKUNDEN = 60L
    }
}
