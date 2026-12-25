package de.foody.feature.heute.tagebuch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.GlasFlaeche
import de.foody.core.designsystem.komponenten.LeererZustandFlaeche
import de.foody.core.designsystem.komponenten.RunderKnopf
import de.foody.core.designsystem.komponenten.Seitenkopf
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.designsystem.token.FoodyBreiten
import de.foody.core.designsystem.token.GlasStufe
import de.foody.feature.heute.WOCHENUEBERBLICK_INHALT
import java.time.LocalDate

/** Deckkraft eines gesperrten Pfeils (wie gesperrte Elemente in Material 3). */
private const val GESPERRT = 0.38f

/** Was der Wochenüberblick auslösen kann. */
data class WochenueberblickAktionen(
    /** Öffnet einen Tag im Tagebuch. */
    val onTag: (LocalDate) -> Unit = {},
    /** Eine Woche zurück (-1) oder vor (1). */
    val onBlaettern: (Long) -> Unit = {},
    /** Zu den Einstellungen, um Geschlecht und Alter anzugeben. */
    val onEinstellungen: () -> Unit = {},
    val onZurueck: () -> Unit = {},
)

/**
 * Wochenüberblick aus dem Tagebuch (Regel 55), öffnet mit der Woche von [tag]. Blättern bleibt auf der Seite (die
 * gewählte Woche liegt im ViewModel); [onTag] öffnet einen Tag im Tagebuch, [onEinstellungen] die Einstellungen.
 */
@Composable
fun WochenueberblickRoute(
    tag: LocalDate,
    onTag: (LocalDate) -> Unit,
    onEinstellungen: () -> Unit,
    onZurueck: () -> Unit,
    vm: WochenueberblickViewModel = hiltViewModel(),
) {
    LaunchedEffect(tag) { vm.oeffnen(tag) }
    val zustand by vm.zustand.collectAsStateWithLifecycle()
    WochenueberblickInhalt(zustand, WochenueberblickAktionen(onTag, vm::blaettern, onEinstellungen, onZurueck))
}

/** Inhalt ohne eigenen Zustand; ab [FoodyBreiten.zweispaltig] stehen die Vitamine und Mineralstoffe rechts. */
@Composable
fun WochenueberblickInhalt(zustand: WochenueberblickZustand?, aktionen: WochenueberblickAktionen) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val breit = maxWidth >= FoodyBreiten.zweispaltig
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = if (breit) FoodyBreiten.zweiBereiche else FoodyBreiten.inhalt).fillMaxWidth().safeDrawingPadding()
                    .padding(horizontal = FoodyAbstaende.s4, vertical = FoodyAbstaende.s3).testTag(WOCHENUEBERBLICK_INHALT),
                verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s4),
            ) {
                Seitenkopf(WochenueberblickTexte.TITEL, onZurueck = aktionen.onZurueck)
                if (zustand == null) return@Column
                WochenWahl(zustand, aktionen.onBlaettern)
                Karten(zustand, aktionen, breit)
            }
        }
    }
}

/**
 * Zeitraum zwischen den Pfeilen, beim Blättern sagt ihn der Bildschirmleser an; „Nächste Woche“ ist in der laufenden Woche
 * gesperrt und blass.
 */
@Composable
private fun WochenWahl(z: WochenueberblickZustand, onBlaettern: (Long) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        RunderKnopf(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Vorige Woche", { onBlaettern(-1) })
        Text(
            wochenZeitraum(z.ueberblick.montag),
            Modifier.weight(1f, fill = false).widthIn(min = 240.dp).padding(horizontal = FoodyAbstaende.s2)
                .semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleMedium, color = FoodyTheme.farben.text, textAlign = TextAlign.Center,
        )
        RunderKnopf(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Nächste Woche", { onBlaettern(1) },
            Modifier.alpha(if (z.weiter) 1f else GESPERRT), aktiv = z.weiter,
        )
    }
}

@Composable
private fun Karten(z: WochenueberblickZustand, aktionen: WochenueberblickAktionen, breit: Boolean) {
    val w = z.ueberblick
    val leer = w.tageMitEintraegen == 0
    val links = @Composable {
        TageKarte(w, z.ziele, z.heute, aktionen.onTag)
        if (!leer) DurchschnittKarte(w, z.ziele, z.heute)
    }
    val rechts = @Composable {
        if (leer) {
            GlasFlaeche(GlasStufe.DICHT, Modifier.fillMaxWidth()) {
                LeererZustandFlaeche(Icons.Outlined.CalendarMonth, WochenueberblickTexte.LEER_TITEL, WochenueberblickTexte.LEER_TEXT, null, null)
            }
        } else {
            if (!w.verglichen) OhneProfilKarte(aktionen.onEinstellungen)
            MikroKarte(w)
        }
    }
    if (breit) {
        Row(horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s5)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s4)) {
                links()
                if (!leer) WeitereKarte(w)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s4)) { rechts() }
        }
    } else {
        links()
        rechts()
        if (!leer) WeitereKarte(w)
    }
    if (!leer) {
        Text(
            if (w.verglichen) WochenueberblickTexte.QUELLE else WochenueberblickTexte.QUELLE_OHNE_PROFIL,
            style = MaterialTheme.typography.bodySmall, color = FoodyTheme.farben.nebentext,
        )
    }
}
