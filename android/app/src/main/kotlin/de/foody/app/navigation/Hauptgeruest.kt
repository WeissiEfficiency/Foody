package de.foody.app.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import de.foody.core.designsystem.komponenten.LocalMitLeiste

/**
 * Rahmen der App: der [FoodyNavHost] über die ganze Fläche. Die vier Hauptseiten liegen zum Wischen in [Hauptseiten]
 * an der Wurzel, oben die Kapitelmarke; eine Leiste unten gibt es nicht mehr (ADR 0023), auch nicht auf dem Tablet.
 */
@Composable
fun Hauptgeruest(
    navController: NavHostController = rememberNavController(),
    bildschirme: Bildschirme = Bildschirme.echt,
) {
    CompositionLocalProvider(LocalMitLeiste provides false) {
        FoodyNavHost(navController, bildschirme, Modifier.fillMaxSize())
    }
}

object Hauptgeruest {
    /** Der Pager mit den Hauptseiten. */
    const val SEITEN = "hauptseiten"
}
