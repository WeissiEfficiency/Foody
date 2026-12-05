package de.foody.feature.einstellungen

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * Erlaubnis fürs Heimnetz (`docs/security.md`): Seit Android 17 blockiert das System Verbindungen einer App mit targetSdk 37 ins
 * lokale Netz (192.168.…, der Server unter `*.lan`), bis sie `ACCESS_LOCAL_NETWORK` hat (Gruppe „Geräte in der Nähe“).
 * Ohne sie laufen Anmelden und Sync ins Leere und melden nur „Keine Verbindung“.
 */
object Heimnetz {
    const val BERECHTIGUNG = "android.permission.ACCESS_LOCAL_NETWORK"
    const val HINWEIS = "Seit Android 17 braucht Foody die Erlaubnis „Geräte in der Nähe“, um den Server im Heimnetz zu erreichen."
    const val ERLAUBEN = "Heimnetz erlauben"
    const val EINSTELLUNGEN = "App-Einstellungen öffnen"

    /** Erst ab Android 17 (API 37); davor gibt es die Berechtigung nicht und das Heimnetz ist offen. */
    fun noetig(sdk: Int = Build.VERSION.SDK_INT): Boolean = sdk >= 37

    fun erlaubt(kontext: Context): Boolean =
        !noetig() || ContextCompat.checkSelfPermission(kontext, BERECHTIGUNG) == PackageManager.PERMISSION_GRANTED
}

/**
 * Stand der Heimnetz-Erlaubnis für „Server verbinden“. [anfragen] fragt, falls nötig, und macht danach in jedem Fall
 * mit `weiter` weiter (ein Server im Internet braucht die Erlaubnis nicht). [abgelehnt]: in dieser Sitzung abgelehnt;
 * dann hilft nur noch [einstellungenOeffnen], denn nach zweimal Nein zeigt Android den Dialog nicht mehr.
 */
class HeimnetzZugang(
    val erlaubt: Boolean,
    val abgelehnt: Boolean,
    val anfragen: (weiter: () -> Unit) -> Unit,
    val einstellungenOeffnen: () -> Unit,
)

@Composable
fun rememberHeimnetzZugang(): HeimnetzZugang {
    val kontext = LocalContext.current
    var erlaubt by remember { mutableStateOf(Heimnetz.erlaubt(kontext)) }
    var abgelehnt by rememberSaveable { mutableStateOf(false) }
    // Zurück aus den App-Einstellungen: neu lesen
    LifecycleResumeEffect(Unit) {
        erlaubt = Heimnetz.erlaubt(kontext)
        onPauseOrDispose {}
    }
    var danach by remember { mutableStateOf<(() -> Unit)?>(null) }
    val dialog = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ja ->
        erlaubt = ja
        abgelehnt = !ja
        danach?.invoke()
        danach = null
    }
    return HeimnetzZugang(
        erlaubt = erlaubt,
        abgelehnt = abgelehnt,
        anfragen = { weiter ->
            if (erlaubt) {
                weiter()
            } else {
                danach = weiter
                dialog.launch(Heimnetz.BERECHTIGUNG)
            }
        },
        einstellungenOeffnen = {
            kontext.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", kontext.packageName, null)))
        },
    )
}
