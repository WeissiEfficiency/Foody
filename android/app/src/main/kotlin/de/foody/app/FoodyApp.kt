package de.foody.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import de.foody.app.widget.WidgetBeobachter
import de.foody.core.data.DarstellungSpeicher
import de.foody.core.data.bls.BlsDichteNachtragen
import de.foody.core.data.rezepte.KuechenmasseNachtragen
import de.foody.core.data.sanitas.SanitasZiele
import de.foody.core.data.startdaten.StartdatenLader
import de.foody.core.data.tagebuch.NaehrwerteNachtragen
import de.foody.core.data.tagebuch.ZuckerNachtragen
import de.foody.core.designsystem.AppOffen
import de.foody.core.gesundheit.GesundheitPlaner
import de.foody.core.sync.SyncAusloeser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Anwendung der V3: WorkManager mit Hilt-Workern, alte v1-Aufträge beim Start abmelden, Startdaten laden, alte
 * Küchenmaße in Rezepten umstellen. Ob die App
 * offen ist, gibt sie an Bildschirmzustände ([AppOffen]) und Sync weiter: Beim Öffnen wird synchronisiert und das
 * Tagesziel aus Sanitas neu gelesen (wenn eingeschaltet), nach dem Schließen läuft nichts mehr (außer einem Kochtimer).
 */
@HiltAndroidApp
class FoodyApp : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var ausloeser: SyncAusloeser

    @Inject lateinit var startdaten: StartdatenLader

    @Inject lateinit var kuechenmasse: KuechenmasseNachtragen

    @Inject lateinit var blsDichte: BlsDichteNachtragen

    @Inject lateinit var zucker: ZuckerNachtragen

    @Inject lateinit var naehrwerte: NaehrwerteNachtragen

    @Inject lateinit var widgets: WidgetBeobachter

    @Inject lateinit var gesundheit: GesundheitPlaner

    @Inject lateinit var sanitas: SanitasZiele

    /** Lebt so lange wie der Prozess; Fehler eines Auftrags beenden die anderen nicht. */
    private val bereich = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        ruhendeStileAus(DarstellungSpeicher(this))
        ausloeser.beimStart()
        // Health Connect (ADR 0028): geänderte Tage etwa eine Minute später schreiben, wenn eingeschaltet
        gesundheit.beimStart()
        bereich.launch {
            startdaten.ladenWennNoetig()
            kuechenmasse.nachtragen()
            blsDichte.nachtragen()
            // Nach der Dichte: Zutaten in ml rechnen sich erst mit ihr.
            zucker.nachtragen()
            naehrwerte.nachtragen()
        }
        widgets.sicherstellen(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    AppOffen.setzen(true)
                    ausloeser.appImVordergrund()
                    sanitas.anstossen()
                }

                override fun onStop(owner: LifecycleOwner) {
                    AppOffen.setzen(false)
                    ausloeser.appImHintergrund()
                }
            },
        )
    }
}
