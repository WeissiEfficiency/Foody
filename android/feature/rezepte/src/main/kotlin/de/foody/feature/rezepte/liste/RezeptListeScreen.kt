package de.foody.feature.rezepte.liste

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.LeererZustandFlaeche
import de.foody.core.designsystem.komponenten.RezeptkarteRaster
import de.foody.core.designsystem.komponenten.rezeptBild
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.feature.rezepte.liste.stil.listeSzene

/** Leere Liste: Markdown-Dateien importiert man in den Einstellungen. */
internal const val LEER_TEXT = "Lege ein Rezept an oder importiere Markdown-Dateien in den Einstellungen."

/**
 * Rezeptliste: Kopf mit „+“ (neues Rezept), Suche mit Sortierknopf, Filterchips, Bildraster. [ausgewaehlt] hebt auf dem Tablet das rechts offene
 * Rezept hervor; [nebenDetail] heißt, rechts daneben steht das Detail (Tablet), ein Tipp in einer Szene öffnet dann. Die Alter Geschmack zeigt in Immersiv das Grimoire (`stil/RezepteSage.kt`),
 * die Stile R–V ihre Szenen (`stil/RezepteStile.kt`).
 */
@Composable
fun RezeptListeRoute(
    onOeffnen: (String) -> Unit,
    onNeu: () -> Unit,
    ausgewaehlt: String? = null,
    nebenDetail: Boolean = false,
    /** „In die Woche“ auf der Karte des gewählten Rezepts (Szenen). */
    onWoche: (String) -> Unit = {},
    vm: RezeptListeViewModel = hiltViewModel(),
) {
    val z by vm.zustand.collectAsStateWithLifecycle()
    // Ein ruhender Stil (ADR 0025; ohne `-Pfoody.stile` immer null): seine Szene mit derselben Liste und denselben Filtern
    listeSzene()?.let { szene ->
        szene.Zeigen(z, vm::filter, vm::zuruecksetzen, onOeffnen, onNeu, ausgewaehlt, nebenDetail, onWoche)
        return
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        ListeKopf(z.anzahl.takeIf { z.geladen && !z.keineRezepte }, onNeu)
        if (z.geladen && z.keineRezepte) {
            LeererZustandFlaeche(
                Icons.AutoMirrored.Outlined.MenuBook, "Noch keine Rezepte", LEER_TEXT, aktionText = "Anlegen", onAktion = onNeu,
                modifier = Modifier.padding(FoodyAbstaende.s4),
            )
            return@Column
        }
        Suche(z.filter, vm::filter, Modifier.padding(horizontal = FoodyAbstaende.s4, vertical = FoodyAbstaende.s2))
        FilterChips(z.filter, vm::filter)
        if (z.geladen && z.treffer.isEmpty()) {
            LeererZustandFlaeche(
                Icons.AutoMirrored.Outlined.MenuBook, "Nichts gefunden", "Kein Rezept passt zu Suche und Filtern.",
                aktionText = "Filter zurücksetzen", onAktion = vm::zuruecksetzen, modifier = Modifier.padding(FoodyAbstaende.s4),
            )
            return@Column
        }
        LazyVerticalGrid(
            // 140 dp: auch auf schmalen Handys (große Anzeigegröße) zwei Spalten wie im Entwurf
            columns = GridCells.Adaptive(minSize = 140.dp),
            contentPadding = PaddingValues(start = FoodyAbstaende.s4, end = FoodyAbstaende.s4, top = FoodyAbstaende.s2, bottom = FoodyAbstaende.s4),
            horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s3),
            verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s3),
        ) {
            items(z.treffer, key = { it.id }) { k ->
                val markiert = if (k.id == ausgewaehlt) Modifier.border(2.dp, FoodyTheme.farben.primaer, FoodyTheme.formen.mittel) else Modifier
                RezeptkarteRaster(
                    titel = k.name, onKlick = { onOeffnen(k.id) }, modifier = markiert, bild = rezeptBild(k.bild),
                    favorit = k.favorit, zeit = k.zeitMinuten?.let { "$it min" }, kcal = k.kcalJePortion?.let { "$it kcal" },
                )
            }
        }
    }
}
