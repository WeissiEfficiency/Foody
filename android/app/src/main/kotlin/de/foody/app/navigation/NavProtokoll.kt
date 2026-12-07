package de.foody.app.navigation

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import kotlinx.coroutines.flow.combine

/**
 * Diagnose der Navigation im Systemlog (Tag [TAG], `adb logcat -s FoodyNav`): Stapel und sichtbare Seiten bei jeder
 * Änderung, Lebenszyklus jeder Seite und jeder ignorierte Tipp mit Grund. Gesucht wird damit, warum nach dem Start über
 * das Eintragen-Widget manchmal „Heute“ zu sehen ist, die Navigation aber Eintragen noch für offen hält. Nur Ziele und
 * deren Kennung, keine Inhalte. Fliegt wieder raus, sobald der Fehler behoben ist (`ToDoS/aufraeumliste.md`).
 */
internal object NavProtokoll {
    const val TAG = "FoodyNav"

    fun schreiben(text: String) {
        Log.i(TAG, text)
    }

    /** „Ignoriert“ mit [was] und dem Grund ([grund]), dazu die oberste Seite. */
    fun ignoriert(was: String, grund: String, oben: NavBackStackEntry?) = schreiben("ignoriert $was: $grund; oben ${oben?.let(::kurz)}")
}

/** Kurzname einer Seite: Ziel ohne Paket und Argumente, Lebenszyklus und die ersten Zeichen der Kennung. */
internal fun kurz(eintrag: NavBackStackEntry): String = kurz(eintrag.destination.route, eintrag.lifecycle.currentState, eintrag.id)

internal fun kurz(route: String?, zustand: Lifecycle.State, id: String): String {
    val ziel = route?.substringBefore('/')?.substringBefore('?')?.substringAfterLast('.') ?: "Wurzel"
    return "$ziel[${id.take(4)}]=$zustand"
}

/** Schreibt Stapel, sichtbare Seiten und Lebenszyklen von [nav] ins Systemlog ([NavProtokoll]). */
@Composable
internal fun NavProtokollieren(nav: NavHostController) {
    LaunchedEffect(nav) {
        @Suppress("RestrictedApi")
        combine(nav.currentBackStack, nav.visibleEntries) { stapel, sichtbar -> stapel to sichtbar }.collect { (stapel, sichtbar) ->
            NavProtokoll.schreiben("Stapel ${stapel.joinToString(transform = ::kurz)} | sichtbar ${sichtbar.joinToString(transform = ::kurz)}")
        }
    }
    DisposableEffect(nav) {
        val beobachtet = mutableMapOf<NavBackStackEntry, LifecycleEventObserver>()
        val listener = androidx.navigation.NavController.OnDestinationChangedListener { controller, _, _ ->
            @Suppress("RestrictedApi")
            controller.currentBackStack.value.filter { it !in beobachtet }.forEach { eintrag ->
                val beobachter = LifecycleEventObserver { _, ereignis -> NavProtokoll.schreiben("${kurz(eintrag)} nach $ereignis") }
                beobachtet[eintrag] = beobachter
                eintrag.lifecycle.addObserver(beobachter)
            }
        }
        nav.addOnDestinationChangedListener(listener)
        onDispose {
            nav.removeOnDestinationChangedListener(listener)
            beobachtet.forEach { (eintrag, beobachter) -> eintrag.lifecycle.removeObserver(beobachter) }
        }
    }
}
