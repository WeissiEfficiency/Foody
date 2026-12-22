package de.foody.app.navigation

import android.content.Intent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navDeepLink
import androidx.navigation.navOptions
import androidx.navigation.toRoute
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.feature.einkauf.EinkaufRoute
import de.foody.feature.einstellungen.EinstellungenRoute
import de.foody.feature.einstellungen.HealthConnectDatenschutzRoute
import de.foody.feature.einstellungen.VerbindenRoute
import de.foody.feature.heute.HeuteRoute
import de.foody.feature.heute.tagebuch.EintragenRoute
import de.foody.feature.heute.tagebuch.EintragenStart
import de.foody.feature.heute.tagebuch.TagebuchTagRoute
import de.foody.feature.heute.tagebuch.WochenueberblickRoute
import de.foody.feature.kochen.KochenRoute
import de.foody.feature.rezepte.RezepteBereich
import de.foody.feature.rezepte.detail.RezeptDetailRoute
import de.foody.feature.rezepte.editor.EditorRoute
import de.foody.feature.rezepte.importieren.ImportBlatt
import de.foody.feature.woche.WocheRoute
import de.foody.feature.zutaten.ZutatEditorRoute
import de.foody.feature.zutaten.ZutatenListeRoute
import java.time.LocalDate

/** Die Bildschirme mit ViewModel (Hilt); Navigationstests setzen eigene Platzhalter ein (`Platzhalter.kt` in den Tests). */
class Bildschirme(
    val heute: @Composable (NavHostController) -> Unit,
    val tagebuch: @Composable (LocalDate, NavHostController) -> Unit,
    /** Wochenüberblick mit dem Montag der Woche. */
    val tagebuchWoche: @Composable (LocalDate, NavHostController) -> Unit,
    /** Eintragen mit seinem Ziel (Datum, Mahlzeit, Sofort-Start, Auftrag); `onFertig` schließt die Seite (einmal). */
    val eintragen: @Composable (Eintragen, onFertig: () -> Unit) -> Unit,
    val einstellungen: @Composable (NavHostController) -> Unit,
    val serverVerbinden: @Composable (NavHostController) -> Unit,
    val zutaten: @Composable (NavHostController) -> Unit,
    /** Zutateneditor mit der Zutat-ID. */
    val zutat: @Composable (String, NavHostController) -> Unit,
    val rezepte: @Composable (NavHostController) -> Unit,
    val rezeptDetail: @Composable (String, NavHostController) -> Unit,
    /** Editor; ID `null` = neues Rezept; dazu die Portionen, mit denen gekocht wurde. */
    val editor: @Composable (String?, Int?, NavHostController) -> Unit,
    /** Kochmodus: Rezept-ID, Portionen (`null` = die des Rezepts). */
    val kochen: @Composable (String, Int?, NavHostController) -> Unit,
    val woche: @Composable (NavHostController) -> Unit,
    /** Planen mit einem Rezept („In die Woche“); der letzte Wert führt zum Rezept zurück, höchstens einmal. */
    val wochePlanen: @Composable (String, NavHostController, () -> Unit) -> Unit,
    /** Einkauf; Liste `null` = die aktuelle. */
    val einkauf: @Composable (String?, NavHostController) -> Unit,
) {
    companion object {
        // Tipps öffnen über [oeffnen] (Doppeltipp-Schutz); was nach Speichern oder Blättern ersetzt, bleibt `navigate`
        val echt = Bildschirme(
            heute = { nav ->
                HeuteRoute(
                    onKochen = { id, portionen -> nav.oeffnen(Kochen(id, portionen)) },
                    onRezept = { nav.oeffnen(RezeptDetail(it)) },
                    onEinkauf = { nav.oeffnen(EinkaufListe(it)) },
                    onAlleEintraege = { nav.oeffnen(TagebuchTag(LocalDate.now().toString())) },
                    onEinstellungen = { nav.oeffnen(Einstellungen) },
                    onEintragen = nav::eintragenOeffnen,
                )
            },
            tagebuch = { datum, nav ->
                // Blättern ersetzt den Tag, statt ihn auf den Stapel zu legen: „Zurück“ führt zu „Heute“ bzw. zum Wochenüberblick
                TagebuchTagRoute(
                    datum,
                    onDatum = { neu -> nav.navigate(TagebuchTag(neu.toString())) { popUpTo<TagebuchTag> { inclusive = true } } },
                    onZurueck = { nav.popBackStack() },
                    onEintragen = nav::eintragenOeffnen,
                    onWochenueberblick = nav::zumWochenueberblick,
                )
            },
            tagebuchWoche = { montag, nav ->
                WochenueberblickRoute(
                    montag,
                    onTag = nav::zumTagebuchTag,
                    onEinstellungen = { nav.oeffnen(Einstellungen) },
                    onZurueck = { nav.popBackStack() },
                )
            },
            // Speichern und Zurück aus Erfassen führen dorthin, woher man kam
            eintragen = { ziel, onFertig -> EintragenRoute(ziel.alsStart(LocalDate.now()), ziel.auftrag, onFertig = onFertig) },
            einstellungen = { nav ->
                // Der Markdown-Import gehört zu „Rezepte“; die Einstellungen öffnen sein Blatt (Features kennen sich nicht)
                var importOffen by rememberSaveable { mutableStateOf(false) }
                EinstellungenRoute(
                    onServer = { nav.oeffnen(ServerVerbinden) }, onZutaten = { nav.oeffnen(Zutaten) }, onZurueck = { nav.popBackStack() },
                    onRezepteImport = { importOffen = true },
                )
                if (importOffen) ImportBlatt(onSchliessen = { importOffen = false })
            },
            serverVerbinden = { nav -> VerbindenRoute(onZurueck = { nav.popBackStack() }) },
            zutaten = { nav -> ZutatenListeRoute(onZutat = { nav.oeffnen(Zutat(it)) }, onZurueck = { nav.popBackStack() }) },
            zutat = { id, nav -> ZutatEditorRoute(id, onFertig = { nav.popBackStack() }) },
            rezepte = { nav ->
                RezepteBereich(
                    onOeffnen = { nav.oeffnen(RezeptDetail(it)) },
                    onNeu = { nav.oeffnen(RezeptNeu) },
                    onKochen = { id, portionen -> nav.oeffnen(Kochen(id, portionen)) },
                    onEinkauf = { nav.zumEinkauf() },
                    onWoche = { nav.oeffnen(WochePlanen(it)) },
                )
            },
            rezeptDetail = { id, nav ->
                RezeptDetailRoute(
                    id,
                    onKochen = { r, portionen -> nav.oeffnen(Kochen(r, portionen)) },
                    onBearbeiten = { nav.oeffnen(RezeptBearbeiten(it)) },
                    // Die Kopie ersetzt das Original im Stapel: „Zurück“ führt dorthin, woher man kam
                    onDupliziert = { kopie -> nav.navigate(RezeptDetail(kopie)) { popUpTo<RezeptDetail> { inclusive = true } } },
                    onZurueck = { nav.popBackStack() },
                    onEinkauf = { nav.zumEinkauf() },
                    onWoche = { nav.oeffnen(WochePlanen(it)) },
                )
            },
            editor = { id, gekochtMit, nav ->
                EditorRoute(
                    id,
                    onFertig = { gespeichert ->
                        // Neu: das Rezept ersetzt den Editor; Bearbeiten: zurück zum Detail, das sich selbst aktualisiert
                        if (id == null) nav.navigate(RezeptDetail(gespeichert)) { popUpTo<RezeptNeu> { inclusive = true } } else nav.popBackStack()
                    },
                    onZurueck = { nav.popBackStack() },
                    gekochtMit = gekochtMit,
                )
            },
            kochen = { id, portionen, nav ->
                KochenRoute(
                    id, portionen,
                    onRezeptAnpassen = { r, p -> nav.zuRezeptAnpassen(r, p) },
                    onSchliessen = { nav.popBackStack() },
                )
            },
            woche = { nav ->
                WocheRoute(
                    onKochen = { r, p -> nav.oeffnen(Kochen(r, p)) },
                    onRezept = { nav.oeffnen(RezeptDetail(it)) },
                )
            },
            // „In die Woche“: Planen mit dem Rezept; Einplanen und Zurück führen zum Rezept zurück
            wochePlanen = { rezeptId, nav, fertig ->
                WocheRoute(
                    onKochen = { r, p -> nav.oeffnen(Kochen(r, p)) },
                    onRezept = { nav.oeffnen(RezeptDetail(it)) },
                    planenMit = rezeptId,
                    onPlanenFertig = fertig,
                )
            },
            einkauf = { listeId, nav ->
                EinkaufRoute(listeId, onListe = { nav.oeffnen(EinkaufListe(it)) }, onAktuelle = { nav.zumEinkauf() })
            },
        )
    }
}

/** Dauer, in der das Tagebuch aus dem Auge bzw. das Rezept aus dem aufgeschlagenen Band auftaucht (Grauen). */
private const val AUFTAUCHEN_MS = 380

/** Schema der Deep Links (die v1 hatte keine). */
const val SCHEMA = "foody://"

/** Tipp aufs Widget „Scannen“: Eintragen über „Heute“, gleich mit dem Strichcode-Scan ([WidgetStart.SCANNEN]). */
const val SCAN_LINK = "${SCHEMA}scannen"

/** Tipp aufs Widget „KI-Foto“: Eintragen über „Heute“, gleich mit der Kamera für die Fotoerkennung ([WidgetStart.FOTO]). */
const val FOTO_LINK = "${SCHEMA}foto"

/** Tipp aufs Widget „Schnell eintragen“ (oder dessen Knopf im Heute-Widget): Eintragen über „Heute“, mit Erfassen. */
const val EINTRAGEN_LINK = "${SCHEMA}eintragen"

/**
 * Alle Ziele der V3. Deep Links: `foody://rezept/{id}`, `foody://einkauf/{listeId}`,
 * `foody://kochen/{rezeptId}?portionen={n}`, `foody://tagebuch/{datum}` (ungültiges Datum → heute), `foody://woche`; dazu
 * die Links der Widgets ([WidgetStart]), die [widgetStartOeffnen] behandelt (bei laufender App über [deepLinkOeffnen]),
 * und die Datenschutz-Seite zu Health Connect über die Aktion [DATENSCHUTZ_AKTION] (ohne Uri).
 *
 * Das Tagebuch taucht im Grauen (Immersiv) aus dem Dunkel des Auges auf, wenn es von „Heute“ kommt; das Rezept aus der
 * ersten Seite des aufgeschlagenen Bands, wenn es aus der Bibliothek kommt.
 * Eintragen mit Sofort-Start kommt ohne Übergang, damit „Heute“ nicht aufblitzt, bevor Kamera bzw. Scanner aufgehen;
 * geschlossen wird es wie jede Seite (Abbrechen wie Speichern).
 */
@Composable
fun FoodyNavHost(nav: NavHostController, bildschirme: Bildschirme, modifier: Modifier = Modifier) {
    // Grauen Immersiv: Nach dem Blick ins Auge (das Dunkel der Pupille auf „Heute“) taucht das Tagebuch daraus auf,
    // nach dem Band aus dem Regal das Rezept aus seiner ersten Seite
    val grauen = FoodyTheme.stil.immersiv(FoodyStil.GRAUEN)
    NavHost(nav, startDestination = Heute, modifier = modifier) {
        // Die Wurzel trägt alle vier Hauptseiten zum Wischen (ADR 0023)
        composable<Heute>(exitTransition = { if (targetState.istSofortZiel()) ExitTransition.None else null }) {
            Hauptseiten(it.savedStateHandle, nav, bildschirme)
        }
        // Nur noch für den Link `foody://woche`: blättert die Hauptseiten zur Woche und schließt sich
        composable<Woche>(deepLinks = listOf(navDeepLink<Woche>(basePath = "${SCHEMA}woche"))) {
            LaunchedEffect(Unit) { nav.seiteZeigen(Hauptseite.WOCHE.ordinal) }
        }
        composable<WochePlanen> { eintrag ->
            // Nur solange die Seite vorne ist (wie dropUnlessResumed): ein zweites „fertig“ nähme sonst das Rezept mit
            bildschirme.wochePlanen(eintrag.toRoute<WochePlanen>().rezeptId, nav) {
                if (eintrag.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) nav.popBackStack()
            }
        }
        composable<Einstellungen> { bildschirme.einstellungen(nav) }
        composable<ServerVerbinden> { bildschirme.serverVerbinden(nav) }
        // Aus Health Connect (Datenschutz zu Foodys Erlaubnis): beim Kaltstart über den Start-Intent, sonst deepLinkOeffnen
        composable<HealthConnectDatenschutz>(deepLinks = listOf(navDeepLink { action = DATENSCHUTZ_AKTION })) {
            HealthConnectDatenschutzRoute(onZurueck = { nav.popBackStack() })
        }
        composable<Zutaten> { bildschirme.zutaten(nav) }
        composable<Zutat> { bildschirme.zutat(it.toRoute<Zutat>().id, nav) }
        composable<RezeptDetail>(
            deepLinks = listOf(navDeepLink<RezeptDetail>(basePath = "${SCHEMA}rezept")),
            enterTransition = { if (grauen && initialState.zeigtSeite(Hauptseite.REZEPTE)) fadeIn(tween(AUFTAUCHEN_MS)) else null },
        ) {
            bildschirme.rezeptDetail(it.toRoute<RezeptDetail>().id, nav)
        }
        composable<RezeptNeu> { bildschirme.editor(null, null, nav) }
        composable<RezeptBearbeiten> {
            val ziel = it.toRoute<RezeptBearbeiten>()
            bildschirme.editor(ziel.id, ziel.gekochtMit, nav)
        }
        composable<Kochen>(deepLinks = listOf(navDeepLink<Kochen>(basePath = "${SCHEMA}kochen"))) {
            val ziel = it.toRoute<Kochen>()
            bildschirme.kochen(ziel.rezeptId, ziel.portionen, nav)
        }
        composable<EinkaufListe>(deepLinks = listOf(navDeepLink<EinkaufListe>(basePath = "${SCHEMA}einkauf"))) {
            bildschirme.einkauf(it.toRoute<EinkaufListe>().listeId, nav)
        }
        composable<TagebuchTag>(
            deepLinks = listOf(navDeepLink<TagebuchTag>(basePath = "${SCHEMA}tagebuch")),
            enterTransition = {
                if (grauen && initialState.zeigtSeite(Hauptseite.HEUTE)) {
                    fadeIn(tween(AUFTAUCHEN_MS)) + scaleIn(tween(AUFTAUCHEN_MS), initialScale = 0.86f)
                } else {
                    null
                }
            },
        ) {
            bildschirme.tagebuch(tagebuchDatum(it.toRoute<TagebuchTag>().datum, LocalDate.now()), nav)
        }
        composable<TagebuchWoche> { bildschirme.tagebuchWoche(tagebuchDatum(it.toRoute<TagebuchWoche>().montag, LocalDate.now()), nav) }
        composable<Eintragen>(enterTransition = { if (targetState.istSofortZiel()) EnterTransition.None else null }) { eintrag ->
            // Nur solange diese Seite oben auf dem Stapel liegt (er ändert sich sofort): Ein zweites „fertig“ (etwa Speichern
            // und Zurück fast zugleich) räumt nicht auch noch „Heute“ ab. Nicht an RESUMED gebunden: Nach einem
            // abgebrochenen Sofort-Scan liegt die Scanner-Activity noch obenauf, in der Einblendung ist die Seite erst STARTED.
            bildschirme.eintragen(eintrag.toRoute<Eintragen>()) {
                if (nav.currentBackStackEntry?.id == eintrag.id) nav.popBackStack()
            }
        }
    }
}

/** Liegt hier die Wurzel mit den Hauptseiten und zeigt sie gerade [seite]? */
private fun NavBackStackEntry.zeigtSeite(seite: Hauptseite): Boolean =
    destination.hasRoute<Heute>() && (savedStateHandle.get<Int>(SEITE) ?: 0) == seite.ordinal

/** Eintragen, das gleich mit Kamera oder Scanner beginnt ([Eintragen.sofort]). */
private fun NavBackStackEntry.istSofortZiel(): Boolean = destination.hasRoute<Eintragen>() && toRoute<Eintragen>().sofort != null

/**
 * Deep Link bei laufender App (`onNewIntent`): ins laufende Gerüst navigieren. [NavHostController.handleDeepLink] baut
 * bei `FLAG_ACTIVITY_NEW_TASK` (Tipp auf die Timer-Meldung) den Task neu auf und verwirft ungespeicherte Eingaben.
 * Derselbe Link zweimal legt das Ziel nicht doppelt an. Die Widget-Links führen zu [widgetStartOeffnen], die Aktion
 * [DATENSCHUTZ_AKTION] aus Health Connect zur Datenschutz-Seite.
 */
fun NavHostController.deepLinkOeffnen(intent: Intent): Boolean {
    intent.widgetStart()?.let {
        widgetStartOeffnen(it)
        return true
    }
    if (intent.action == DATENSCHUTZ_AKTION) {
        navigate(HealthConnectDatenschutz, navOptions { launchSingleTop = true })
        return true
    }
    val uri = intent.data ?: return false
    if (!graph.hasDeepLink(uri)) return false
    navigate(uri, navOptions { launchSingleTop = true })
    return true
}

/**
 * Eintragen aus Heute oder dem Tagebuch (Zeilen, Knöpfe, Sofort-Knöpfe der Szenen). Liegt Eintragen schon obenauf,
 * passiert nichts: Während der Überblendung ist die Seite darunter noch bedienbar, und ein zweiter schneller Tipp legte
 * sonst eine zweite Seite auf den Stapel (nach Speichern stünde man auf einer leeren statt auf Heute). Der Stapel ändert
 * sich beim Navigieren sofort, also greift die Prüfung schon beim zweiten Tipp. Widgets nehmen [widgetStartOeffnen]: Dort
 * ersetzt ein neuer Tipp die offene Seite.
 */
fun NavHostController.eintragenOeffnen(start: EintragenStart) {
    if (currentBackStackEntry?.destination?.hasRoute<Eintragen>() == true) return
    navigate(start.alsZiel())
}

/**
 * Öffnet [ziel] auf dem Stapel, aber nur von einer Seite, die ganz da ist (RESUMED). Während einer Überblendung ist die
 * alte Seite noch bedienbar; ein zweiter schneller Tipp legte sonst dieselbe Seite zweimal auf den Stapel. Nach dem
 * ersten Tipp ist die neue Seite obenauf und erst nach ihrer Einblendung RESUMED, also greift die Prüfung sofort.
 */
fun NavHostController.oeffnen(ziel: Any, optionen: NavOptionsBuilder.() -> Unit = {}) {
    if (currentBackStackEntry?.lifecycle?.currentState != Lifecycle.State.RESUMED) return
    navigate(ziel, optionen)
}

/** Ein Tag aus dem Wochenüberblick: Der Überblick bleibt darunter, „Zurück“ führt wieder zu ihm und seiner Woche. */
fun NavHostController.zumTagebuchTag(datum: LocalDate) = oeffnen(TagebuchTag(datum.toString()))

/**
 * Der Wochenüberblick mit der Woche ab [montag], aus dem Tagebuch. Liegt schon einer im Stapel (der Tag kam aus ihm),
 * ersetzt der neue ihn samt dem Tag darüber: So wächst der Stapel beim Hin und Her nicht über „Tag, Überblick, Tag“.
 */
fun NavHostController.zumWochenueberblick(montag: LocalDate) =
    oeffnen(TagebuchWoche(montag.toString())) { popUpTo<TagebuchWoche> { inclusive = true } }

/** „Rezept anpassen“ nach dem Kochen: der Editor ersetzt den Kochmodus, „Zurück“ führt dorthin, woher man kam. */
fun NavHostController.zuRezeptAnpassen(rezeptId: String, portionen: Int) =
    navigate(RezeptBearbeiten(rezeptId, gekochtMit = portionen)) { popUpTo<Kochen> { inclusive = true } }

/**
 * Zur aktuellen Einkaufsliste: alles über den Hauptseiten schließen (auch eine frühere Liste) und zur Seite Einkauf
 * blättern. Zurück führt von dort zu Heute.
 */
fun NavHostController.zumEinkauf() = seiteZeigen(Hauptseite.EINKAUF.ordinal)
