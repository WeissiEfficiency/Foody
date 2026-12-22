package de.foody.core.designsystem

import android.content.ContentResolver
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.designsystem.stil.StilWerte
import de.foody.core.designsystem.stil.milchglasWerte
import de.foody.core.designsystem.stil.stilWerte
import de.foody.core.designsystem.token.Farbwelt
import de.foody.core.designsystem.token.FarbweltWerte
import de.foody.core.designsystem.token.Flaechenart
import de.foody.core.designsystem.token.FoodyFarben
import de.foody.core.designsystem.token.FoodyFormen

private val LocalStil = staticCompositionLocalOf { milchglasWerte(Farbwelt.Standard, dunkel = false) }
private val LocalFarbwelt = staticCompositionLocalOf { Farbwelt.Standard }
private val LocalUnschaerfe = staticCompositionLocalOf { true }

/** Systemweite Animationen an? Einmal je [FoodyTheme] gelesen; `null` außerhalb, dann liest [animationenErlaubt] selbst. */
private val LocalAnimationen = staticCompositionLocalOf<Boolean?> { null }

/**
 * Theme der V3. Standard ist [FoodyStil.MILCHGLAS]: wählbare [Farbwelt] (Standard Mango) mit Milchglas, Fraunces/Figtree,
 * runde Ecken, hell oder [dunkel]; bewusst ohne Dynamic Color. Ein anderer [stil] bringt eigenen festen Grund, Schrift,
 * Formen und deckende Karten mit, in der [variante] und mit dem Akzent [akzent] (Name, unbekannt = Standard des Stils);
 * [dunkel] und [farbwelt] gelten dann nicht. [unschaerfe] = false zeigt Glas nur getönt – automatisch, wenn Animationen
 * systemweit aus sind; Stile haben nie Unschärfe.
 */
@Composable
fun FoodyTheme(
    dunkel: Boolean = isSystemInDarkTheme(),
    farbwelt: Farbwelt = Farbwelt.Standard,
    stil: FoodyStil = FoodyStil.Standard,
    variante: StilVariante = StilVariante.Standard,
    akzent: String? = null,
    unschaerfe: Boolean = unschaerfeErlaubt(),
    inhalt: @Composable () -> Unit,
) {
    val werte = remember(stil, variante, akzent, dunkel, farbwelt) { stilWerte(stil, variante, akzent, dunkel, farbwelt) }
    val farben = werte.farben
    // Gegenstück für inversePrimary: bei Milchglas der andere Modus, Stile haben nur einen Grund
    val gegenstueck = if (stil == FoodyStil.MILCHGLAS) farbwelt.werte(!dunkel).farben else farben
    val formen = werte.formen
    val schema = remember(werte, gegenstueck) { farbschema(werte, gegenstueck) }
    // extraSmall: Material zeichnet damit die Eingabefelder; rund wie im Entwurf statt fast eckig
    val shapes = remember(formen) { Shapes(extraSmall = formen.klein, small = formen.klein, medium = formen.mittel, large = formen.gross) }
    // Einmal hier statt bei jeder Recomposition jeder Szene (S7). Neu gelesen bei jedem Wechsel des Lebenszyklus, also
    // auch, wenn man aus den Systemeinstellungen zurückkommt.
    val resolver = LocalContext.current.contentResolver
    val zustand by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val animationen = remember(resolver, zustand) { animatorAn(resolver) }
    CompositionLocalProvider(
        LocalAnimationen provides animationen,
        LocalStil provides werte,
        LocalFarbwelt provides farbwelt,
        LocalUnschaerfe provides (unschaerfe && werte.flaeche == Flaechenart.GLAS),
    ) {
        MaterialTheme(
            colorScheme = schema,
            typography = werte.typografie,
            shapes = shapes,
            content = inhalt,
        )
    }
}

/** Zugriff auf die eigenen Werte des Themes. */
object FoodyTheme {
    val farben: FoodyFarben
        @Composable @ReadOnlyComposable
        get() = LocalStil.current.farben

    /** Dunkler Grund: bei Milchglas der Modus, bei Stilen deren fester Grund. */
    val dunkel: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalStil.current.dunkel

    /** Gewählte Farbwelt; wirkt nur bei Milchglas. */
    val farbwelt: Farbwelt
        @Composable @ReadOnlyComposable
        get() = LocalFarbwelt.current

    /** Verlauf, Glastönung und Platzhalter des aktuellen Stils (bei Milchglas: der Farbwelt im aktuellen Modus). */
    val werte: FarbweltWerte
        @Composable @ReadOnlyComposable
        get() = LocalStil.current.werte

    /** Alles, was der gewählte Stil festlegt (Formen, Schrift, Flächen, Muster). */
    val stil: StilWerte
        @Composable @ReadOnlyComposable
        get() = LocalStil.current

    val formen: FoodyFormen
        @Composable @ReadOnlyComposable
        get() = LocalStil.current.formen

    /** Augenbraue über Überschriften in der Schrift des Stils. */
    val augenbraue: TextStyle
        @Composable @ReadOnlyComposable
        get() = LocalStil.current.augenbraue

    val unschaerfe: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalUnschaerfe.current
}

/** `false`, wenn Animationen systemweit abgeschaltet sind (Animator-Dauer 0). */
@Composable
fun animationenErlaubt(): Boolean = LocalAnimationen.current ?: animatorAn(LocalContext.current.contentResolver)

private fun animatorAn(resolver: ContentResolver): Boolean = try {
    Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
} catch (_: Exception) {
    true
}

/** Unschärfe gehört zu den Effekten, die mit den Animationen entfallen. */
@Composable
fun unschaerfeErlaubt(): Boolean = animationenErlaubt()

/**
 * Material-Rollen aus den Foody-Farben. Die Behälterflächen (Menü, Dialog, Sheet) staffeln sich vom Grund zur
 * Balkenspur, damit nirgends die lila Baseline von Material 3 durchscheint. `errorContainer` bleibt das von Material,
 * nichts in der App nutzt es.
 */
internal fun farbschema(werte: StilWerte, gegenstueck: FoodyFarben = werte.farben): ColorScheme {
    val f = werte.farben
    val dunkel = werte.dunkel
    val material = if (dunkel) darkColorScheme() else lightColorScheme()
    return material.copy(
        primary = f.primaer, onPrimary = f.aufPrimaer,
        primaryContainer = f.primaerBehaelter, onPrimaryContainer = f.aufPrimaerBehaelter,
        inversePrimary = gegenstueck.primaer,
        secondary = f.oliv, tertiary = f.safran,
        background = f.grund, onBackground = f.text,
        surface = f.grund, onSurface = f.text,
        surfaceVariant = f.balkenSpur, onSurfaceVariant = f.nebentext,
        surfaceTint = f.primaer,
        inverseSurface = f.text, inverseOnSurface = f.grund,
        error = werte.fehler ?: material.error,
        outline = f.nebentext, outlineVariant = f.balkenSpur,
        surfaceBright = if (dunkel) f.balkenSpur else f.grund,
        surfaceDim = if (dunkel) f.grund else f.balkenSpur,
        surfaceContainerLowest = lerp(f.grund, if (dunkel) Color.Black else Color.White, 0.4f),
        surfaceContainerLow = f.behaelterFlaeche(0.15f),
        surfaceContainer = f.behaelterFlaeche(0.3f),
        surfaceContainerHigh = f.behaelterFlaeche(0.45f),
        surfaceContainerHighest = f.behaelterFlaeche(0.6f),
    )
}
