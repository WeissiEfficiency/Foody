package de.foody.core.gesundheit

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Schreibt die offenen Tage nach Health Connect, im Hintergrund (eingeplant vom [GesundheitPlaner]). Ein Fehler wird
 * mit Backoff wiederholt, höchstens [VERSUCHE]-mal; nach dem letzten plant er einen späten Lauf in 6 Stunden
 * ([GesundheitPlaner.spaeter]), die Statuszeile („Foody versucht es wieder“) stimmt also weiter. Bekommen
 * Einträge ihre feste Uhrzeit erst noch, plant er dafür den nächsten ([GesundheitPlaner.warten]). Ausgeschaltet, nicht verfügbar oder ohne
 * Erlaubnis: `success`, ein Wiederholen änderte nichts.
 */
@HiltWorker
class GesundheitAuftrag @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val schreiber: GesundheitSchreiber,
    private val planer: GesundheitPlaner,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when (val lauf = schreiber.ausfuehren()) {
        Lauf.Fehler -> if (runAttemptCount + 1 < VERSUCHE) {
            Result.retry()
        } else {
            planer.spaeter()
            Result.success()
        }
        is Lauf.Fertig -> {
            val bis = lauf.wartetBis
            if (lauf.nochOffen) planer.nachLauf() else if (bis != null) planer.warten(bis)
            Result.success()
        }
        Lauf.Gesperrt -> Result.success()
    }

    internal companion object {
        const val VERSUCHE = 5
    }
}
