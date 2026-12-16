package de.foody.app.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.NavHostController
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.FoodyHintergrund
import de.foody.core.designsystem.komponenten.Kapitel
import de.foody.core.designsystem.komponenten.Kapitelmarke
import de.foody.core.designsystem.komponenten.SEITENWECHSEL_MS
import de.foody.core.designsystem.komponenten.seiteLiegt
import de.foody.core.designsystem.komponenten.seitenUebergang
import de.foody.core.designsystem.stil.stilText
import de.foody.feature.heute.tagebuch.EintragenStart
import kotlinx.coroutines.flow.drop
import java.time.LocalDate
import kotlin.math.abs

/** Schlüssel der gezeigten Hauptseite im `SavedStateHandle` von [Heute] (0 Heute, 1 Rezepte, 2 Woche, 3 Einkauf). */
internal const val SEITE = "seite"

/** Die Hauptseiten der Reihe nach. */
internal enum class Hauptseite { HEUTE, REZEPTE, WOCHE, EINKAUF }

/**
 * Die vier Hauptseiten nebeneinander zum Wischen, oben die [Kapitelmarke] (ADR 0023). Die gezeigte Seite liegt im
 * `SavedStateHandle` des Eintrags [Heute] ([SEITE]): Sie übersteht Drehen und Prozessende, und [seiteZeigen] kann sie
 * von außen setzen (Einkauf aus dem Rezept, Link `foody://woche`). Zurück auf einer anderen Seite blättert zu Heute.
 * Im Necronomicon ist jede Seite ein Blatt mit eigenem Pergament und Bund, das sich beim Wischen einrollt
 * ([umblaettern]); im Ominösen wechseln sie hinter schwarzem Nebel ([nebel]); im Alten Geschmack hängen sie unterwegs
 * als Wandteppiche vor einer Wand mit Kerzen ([wandteppich], [wandteppichWand]); im Anime wechseln sie wie im Manga,
 * zufällig mit Panelschnitt oder fliegenden Panels ([animeWechsel], [animeBuehne]); im Edo bleiben sie liegen, und
 * zufällig deckt ein Tuschestrich oder ein Fächer die alte zu und gibt die neue frei ([edoWechsel], [edoBuehne]); im
 * Bayrischen bleiben sie ebenso liegen, und Fensterläden klappen über ihnen zu und wieder auf ([seiteLiegt],
 * [fensterlaeden]); im Sternenkreuzer stürzt die alte meist im Warpsprung in die Mitte und die neue kommt heran,
 * zufällig auch hinter einem Schott oder unter einer Scanlinie ([kreuzerWechsel], [kreuzerBuehne]);
 * sonst gleiten sie ([seitenUebergang]). Jeder Wechsel dauert gut eine Sekunde ([SEITENWECHSEL_MS]).
 */
@Composable
internal fun Hauptseiten(handle: SavedStateHandle, nav: NavHostController, bildschirme: Bildschirme) {
    val gewuenscht by handle.getStateFlow(SEITE, 0).collectAsState()
    val pager = rememberPagerState(initialPage = gewuenscht) { Hauptseite.entries.size }
    // Von außen gesetzt: ein angetipptes Kapitel blättert dorthin; kommen die Seiten erst zurück (etwa nach „Ansehen“
    // im Rezept zum Einkauf), stehen sie gleich dort, statt durch die Seiten dazwischen zu blättern
    var frisch by remember { mutableStateOf(true) }
    LaunchedEffect(gewuenscht) {
        if (pager.targetPage != gewuenscht) {
            if (frisch) pager.scrollToPage(gewuenscht) else pager.animateScrollToPage(gewuenscht, animationSpec = seitenwechsel)
        }
        frisch = false
    }
    // Gewischt: festhalten, wo die Seite zur Ruhe kommt; nicht den alten Stand beim Zurückkommen (überschriebe [SEITE])
    // Ein ruhender Stil (ADR 0025; ohne `-Pfoody.stile` nie) blättert auf seine Art; im Edo zupft danach die Shamisen
    val stil = seitenStil(pager)
    val geblaettert by rememberUpdatedState(stil)
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.drop(1).collect {
            handle[SEITE] = it
            geblaettert?.geblaettert(it)
        }
    }
    BackHandler(enabled = pager.currentPage != 0) { handle[SEITE] = 0 }
    // Wörter je Stil (Bayrisch „Heid · Rezepte · Wochn · Eikaufn“, Sternenkreuzer „Brücke · Archiv · Kurs · Fracht“)
    val namen = listOf("Heute", "Rezepte", "Woche", "Einkauf")
    val woerter = listOf(
        stilText("Heute", bayrisch = "Heid", kreuzer = "Brücke"),
        stilText("Rezepte", kreuzer = "Archiv"),
        stilText("Woche", bayrisch = "Wochn", kreuzer = "Kurs"),
        stilText("Einkauf", bayrisch = "Eikaufn", kreuzer = "Fracht"),
    )
    val kapitel = namen.zip(woerter) { name, wort -> Kapitel(wort, name.takeIf { it != wort }) }
    // Nach dem Loslassen gleitet die Seite wie nach einem Kapitel-Tipp in [SEITENWECHSEL_MS] ans Ziel
    val schnappen = PagerDefaults.flingBehavior(pager, snapAnimationSpec = seitenwechsel)
    val liegtFast by rememberLiegtFast(pager)
    Column(Modifier.fillMaxSize()) {
        Kapitelmarke(
            kapitel, pager.currentPage,
            onKapitel = { handle[SEITE] = it },
            onEintragen = { nav.eintragenOeffnen(EintragenStart(LocalDate.now())) },
            onEinstellungen = { nav.oeffnen(Einstellungen) },
        )
        HorizontalPager(
            pager,
            Modifier
                .weight(1f)
                .consumeWindowInsets(WindowInsets.statusBars)
                .then(stil?.buehne(pager) ?: Modifier)
                .testTag(Hauptgeruest.SEITEN),
            key = { it },
            flingBehavior = schnappen,
            userScrollEnabled = !liegtFast,
        ) { seite ->
            val inhalt = @Composable {
                when (Hauptseite.entries[seite]) {
                    Hauptseite.HEUTE -> bildschirme.heute(nav)
                    Hauptseite.REZEPTE -> bildschirme.rezepte(nav)
                    Hauptseite.WOCHE -> bildschirme.woche(nav)
                    Hauptseite.EINKAUF -> bildschirme.einkauf(null, nav)
                }
            }
            if (stil != null) {
                stil.Seite(pager, seite, inhalt)
            } else {
                Box(Modifier.fillMaxSize().seitenUebergang(pager, seite)) { inhalt() }
            }
        }
    }
}

/**
 * Die Seite gleitet nach dem Loslassen (oder einem Kapitel-Tipp) noch, liegt aber schon fast: weniger als
 * [FAST_LIEGEND] der Breite vom Ziel. Solange der Pager scrollt, nähme er jeden Tipp als „Anhalten“, und der Knopf
 * darunter bekäme nichts; im langen Auslauf von [SEITENWECHSEL_MS] sähe das aus wie eine hängende Seite. Darum ist
 * Wischen dann aus, und Tipps gehen an die Seite; der Auslauf läuft weiter.
 */
@Composable
private fun rememberLiegtFast(pager: PagerState): State<Boolean> {
    val gezogen by pager.interactionSource.collectIsDraggedAsState()
    return remember(pager) {
        derivedStateOf {
            pager.isScrollInProgress && !gezogen && pager.currentPage == pager.targetPage &&
                abs(pager.currentPageOffsetFraction) < FAST_LIEGEND
        }
    }
}

/** Anteil der Seitenbreite, ab dem eine gleitende Seite als fast liegend gilt ([rememberLiegtFast]). */
private const val FAST_LIEGEND = 0.1f

/** Gemächlicher Seitenwechsel, gut eine Sekunde ([SEITENWECHSEL_MS]). */
private val seitenwechsel = tween<Float>(SEITENWECHSEL_MS, easing = FastOutSlowInEasing)

/**
 * Zur Hauptseite [seite]: alles über [Heute] schließen (Details, Eintragen) und dorthin blättern. Heute bleibt die
 * Wurzel, Zurück führt von dort zu Heute.
 */
fun NavHostController.seiteZeigen(seite: Int) {
    if (runCatching { getBackStackEntry<Heute>() }.isSuccess) {
        popBackStack<Heute>(inclusive = false)
    } else {
        // Link beim Kaltstart: Der Stapel kann ohne die Wurzel beginnen
        navigate(Heute) { popUpTo(graph.id) { inclusive = true } }
    }
    getBackStackEntry<Heute>().savedStateHandle[SEITE] = seite
}
