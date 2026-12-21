package de.foody.core.gesundheit

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.health.connect.HealthConnectManager
import androidx.activity.result.contract.ActivityResultContract
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController

/** Die Erlaubnisse, die Foody anfragt: nur [ERLAUBNIS_ERNAEHRUNG]. */
val ERLAUBNISSE: Set<String> = setOf(ERLAUBNIS_ERNAEHRUNG)

/** Vertrag der Erlaubnis-Anfrage von Health Connect; Ergebnis: die erteilten Erlaubnisse. */
fun erlaubnisVertrag(): ActivityResultContract<Set<String>, Set<String>> = PermissionController.createRequestPermissionResultContract()

/**
 * Öffnet die Rechteverwaltung von Health Connect für Foody (`ACTION_MANAGE_HEALTH_PERMISSIONS` mit dem Paketnamen, ab
 * Android 14). Nach zwei Ablehnungen zeigt Android den Dialog nicht mehr, dort lässt sich die Erlaubnis noch erteilen.
 * Gibt es die Seite nicht, die Einstellungen von Health Connect. Kein `resolveActivity`: Das bräuchte `<queries>`.
 * Eine `SecurityException` (die Seite verlangt eine Berechtigung, die Foody nicht hat) gilt wie eine fehlende Seite.
 * `false`, wenn sich keins öffnen ließ.
 */
fun erlaubnisseOeffnen(context: Context): Boolean {
    val intents = listOf(
        Intent(HealthConnectManager.ACTION_MANAGE_HEALTH_PERMISSIONS).putExtra(Intent.EXTRA_PACKAGE_NAME, context.packageName),
        Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS),
    )
    for (intent in intents) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return true
        } catch (_: ActivityNotFoundException) {
            // nächste Seite versuchen
        } catch (_: SecurityException) {
            // nächste Seite versuchen
        }
    }
    return false
}
