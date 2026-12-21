package de.foody.core.gesundheit

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import de.foody.core.data.gesundheit.OffeneTage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Wann geschrieben wird: als eindeutiger, einmaliger WorkManager-Auftrag [AUFTRAG] ([GesundheitAuftrag]), etwa eine
 * Minute ([VERZOEGERUNG_SEKUNDEN]) nach einer Änderung im Tagebuch, auch im Hintergrund. Beobachtet wird die Zahl der
 * offenen Tage: Wächst sie (der erste Wert nach dem App-Start zählt als Wachstum), wird eingeplant; ein wartender Auftrag
 * wird dabei ersetzt, ein laufender nicht (er läse die neuen Tage selbst noch). Ausgeschaltet plant nichts.
 */
@Singleton
class GesundheitPlaner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val einstellung: GesundheitEinstellung,
    private val offen: OffeneTage,
    @GesundheitBereich private val bereich: CoroutineScope,
) {
    private val workManager get() = WorkManager.getInstance(context)
    private var beobachtung: Job? = null

    /** Beim App-Start: die offenen Tage beobachten; ein zweiter Aufruf tut nichts. */
    @Synchronized
    fun beimStart() {
        if (beobachtung?.isActive == true) return
        beobachtung = bereich.launch {
            var vorher = 0
            offen.anzahl().distinctUntilChanged().collect { anzahl ->
                if (anzahl > vorher) anstossen(VERZOEGERUNG_SEKUNDEN)
                vorher = anzahl
            }
        }
    }

    /** Plant einen Lauf in [verzoegerungSekunden], wenn eingeschaltet. */
    suspend fun anstossen(verzoegerungSekunden: Long) {
        if (!einstellung.an.value) return
        val laeuft = workManager.getWorkInfosForUniqueWorkFlow(AUFTRAG).first().any { it.state == WorkInfo.State.RUNNING }
        einreihen(if (laeuft) ExistingWorkPolicy.KEEP else ExistingWorkPolicy.REPLACE, verzoegerungSekunden)
    }

    /** Ein Lauf endet mit offenen Tagen: einen weiteren hinter ihm einplanen. */
    fun nachLauf() {
        if (einstellung.an.value) einreihen(ExistingWorkPolicy.APPEND_OR_REPLACE, VERZOEGERUNG_SEKUNDEN)
    }

    /** Ausgeschaltet: wartende und laufende Aufträge abbrechen. */
    fun abbrechen() {
        workManager.cancelUniqueWork(AUFTRAG)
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
        const val VERZOEGERUNG_SEKUNDEN = 60L
        private const val BACKOFF_SEKUNDEN = 60L
    }
}
