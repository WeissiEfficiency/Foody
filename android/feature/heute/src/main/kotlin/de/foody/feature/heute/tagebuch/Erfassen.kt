package de.foody.feature.heute.tagebuch

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.foody.core.data.tagebuch.naehrwerte
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.FoodyKnopf
import de.foody.core.designsystem.komponenten.KnopfArt
import de.foody.core.designsystem.komponenten.TrefferLinie
import de.foody.core.designsystem.komponenten.TrefferNebenzeile
import de.foody.core.designsystem.komponenten.TrefferZeile
import de.foody.core.designsystem.komponenten.WahlZeile
import de.foody.core.designsystem.komponenten.kcalText
import de.foody.core.designsystem.komponenten.meldung
import de.foody.core.designsystem.komponenten.slotName
import de.foody.core.designsystem.komponenten.ueberschrift
import de.foody.core.designsystem.komponenten.zeilenImStil
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.erkennung.ErkennungTexte
import de.foody.core.scan.ScanTexte
import de.foody.feature.heute.stil.erfassenStil

/** Test-Tag des großen Knopfs „Foto“ in Erfassen. */
const val ERFASSEN_FOTO = "erfassen-foto"

/** Test-Tag des großen Knopfs „Scannen“ in Erfassen. */
const val ERFASSEN_SCANNEN = "erfassen-scannen"

/**
 * Schritt Erfassen: vier große Knöpfe mit Symbol, oben „Foto“ und „Scannen“ (sie starten sofort, ohne Menü; ohne
 * Erkennungsmodell steht „Frei eintragen“ an der Stelle von „Foto“), darunter „Aus der Galerie“ und „Nährwerttabelle“, ein Hinweis,
 * die Suche (mit Fokus) über Rezepte, Zutaten, BLS und Open Food Facts, bei einem Satz wie „200 Gramm Skyr“ die erkannte
 * Menge (Regel 60), gleich darunter „Nicht dabei? Frei eintragen“, dann
 * das noch offene Geplante des Tags und „Zuletzt & oft“ (Regel 38, filtert beim Tippen mit). Feld und Zeilen sehen aus wie
 * im Zutatenkatalog. Antippen führt zu Bestätigen.
 * Ein ruhender Stil (Sage Immersiv) zeigt dieselben Wege als Inventarfelder und die Treffer als Liste im Stil ([ErfassenStil]).
 *
 * Bis die Einstellung gelesen ist, ob es ein Modell gibt, steht neben „Scannen“ ein leerer Platz gleicher Größe; die
 * Nebenwege und „Nicht dabei?“ kommen erst danach. So springt beim Öffnen kein Knopf von „Frei eintragen“ zu „Foto“.
 */
@Composable
internal fun Erfassen(z: EintragenZustand, vm: EintragenViewModel, aufnahme: Aufnahme) {
    // null: noch nicht gelesen
    val fotoKnopf = vm.fotoKnopf.collectAsStateWithLifecycle().value
    val foto by vm.fotoLauf.zustand.collectAsStateWithLifecycle()
    val scan = vm.scanLauf.zustand
    val verfuegbar = vm.scanLauf.verfuegbar
    val scannenMoeglich = verfuegbar && !scan.laeuft
    val stil = erfassenStil()
    // Ein neuer Versuch gehört zu keinem früheren Strichcode
    val tabelle = {
        scan.menueVersuch()
        aufnahme.tabelle()
    }
    if (stil != null) {
        val frei = Werkzeug("Frei eintragen", "Frei", Icons.Outlined.Edit, vm::freiEintragen)
        stil.Werkzeuge(
            listOf(
                when (fotoKnopf) {
                    true -> Werkzeug("Foto", "Foto", Icons.Outlined.PhotoCamera, aufnahme.foto, tag = ERFASSEN_FOTO)
                    false -> frei
                    null -> null
                },
                Werkzeug("Scannen", "Scannen", Icons.Outlined.DocumentScanner, aufnahme.scannen, scannenMoeglich, scan.laeuft, ERFASSEN_SCANNEN),
                Werkzeug(ErkennungTexte.GALERIE, "Galerie", Icons.Outlined.PhotoLibrary, aufnahme.galerie).takeIf { fotoKnopf == true },
                Werkzeug("Nährwerttabelle", "Tabelle", Icons.Outlined.TableChart, tabelle, scannenMoeglich).takeIf { fotoKnopf != null },
            ),
        )
    } else {
        // Gleich hohe Knöpfe je Reihe, auch wenn ein Text umbricht
        Reihe { knopf ->
            when (fotoKnopf) {
                true -> GrosserKnopf("Foto", Icons.Outlined.PhotoCamera, aufnahme.foto, knopf.testTag(ERFASSEN_FOTO))
                false -> GrosserKnopf("Frei eintragen", Icons.Outlined.Edit, vm::freiEintragen, knopf)
                null -> Box(knopf)
            }
            GrosserKnopf(
                "Scannen", Icons.Outlined.DocumentScanner, aufnahme.scannen, knopf.testTag(ERFASSEN_SCANNEN),
                aktiv = scannenMoeglich, laeuft = scan.laeuft,
            )
        }
        if (fotoKnopf != null) {
            Reihe { knopf ->
                if (fotoKnopf) GrosserKnopf(ErkennungTexte.GALERIE, Icons.Outlined.PhotoLibrary, aufnahme.galerie, knopf)
                GrosserKnopf("Nährwerttabelle", Icons.Outlined.TableChart, tabelle, knopf, aktiv = scannenMoeglich)
                if (!fotoKnopf) Box(knopf)
            }
        }
    }
    val hinweis = scan.meldung ?: ScanTexte.NICHT_VERFUEGBAR.takeIf { !verfuegbar } ?: foto.meldung
    hinweis?.let { Text(it, Modifier.meldung(), style = MaterialTheme.typography.bodySmall, color = FoodyTheme.farben.nebentext) }

    // V6: Die Suche hat gleich den Fokus (Tastatur offen), einmal je Öffnen, außer Kamera oder Scanner starten sofort
    val sucheFokus = remember { FocusRequester() }
    Suche(z.eingaben.suche, vm::suche, sucheFokus)
    // Regel 60: „200 Gramm Skyr“ sucht „Skyr“; die Menge steht hier und geht an den gewählten Treffer
    remember(z.eingaben.suche) { z.eingaben.gesagt }?.takeUnless { z.genauGefunden }?.let { g ->
        Text(
            "Menge: ${mengeText(g)}", Modifier.meldung().semantics { contentDescription = "Menge: ${mengeText(g, gesprochen = true)}" },
            style = MaterialTheme.typography.titleMedium, color = FoodyTheme.farben.primaer,
        )
    }
    if (fotoKnopf == true) FoodyKnopf("Nicht dabei? Frei eintragen", vm::freiEintragen, art = KnopfArt.TEXT)
    LaunchedEffect(Unit) {
        if (z.eingaben.sofort == null && vm.sucheFokusNehmen()) {
            withFrameNanos { }
            runCatching { sucheFokus.requestFocus() }
        }
    }
    val abschnitt: @Composable (String) -> Unit = if (stil != null) { t -> stil.Abschnitt(t) } else { t -> Abschnitt(t) }
    val treffer: @Composable (String, String?, Int?, () -> Unit) -> Unit = { titel, info, kcal, wahl ->
        val wert = kcal?.let { kcalText(it) }
        when {
            stil != null -> stil.Treffer(titel, listOfNotNull(info, wert).joinToString(" · ").ifEmpty { null }, wahl)
            zeilenImStil() -> WahlZeile(titel, gewaehlt = false, wahl, info = info, wert = wert, knopf = true)
            else -> {
                TrefferZeile(titel, wert, wahl, neben = info?.let { { TrefferNebenzeile(it) } })
                TrefferLinie()
            }
        }
    }
    if (z.plan.isNotEmpty()) {
        abschnitt("Geplant")
        Column { z.plan.forEach { p -> treffer(p.titel, geplantInfo(p.slot, p.kcalJePortion), p.kcalJePortion) { vm.planWaehlen(p.planEintragId) } } }
    }
    val vorlagen by vm.vorlagen.collectAsStateWithLifecycle()
    if (vorlagen.isNotEmpty()) {
        abschnitt("Vorlagen")
        Column { vorlagen.forEach { v -> treffer(v.name, "Vorlage, ein Tipp trägt alles ein", null) { vm.vorlageEintragen(v) } } }
    }
    // Hat eine Vorlage nichts eingetragen, bleibt die Seite offen und sagt warum (auch wenn es die Vorlage nicht mehr gibt)
    val vorlageMeldung by vm.vorlageMeldung.collectAsStateWithLifecycle()
    vorlageMeldung?.let { Text(it, Modifier.meldung(), style = MaterialTheme.typography.bodySmall, color = FoodyTheme.farben.nebentext) }
    if (z.zuletzt.isNotEmpty()) {
        abschnitt("Zuletzt & oft")
        Column { z.zuletzt.forEach { e -> treffer(e.name, mengeText(e), e.naehrwerte().kcal) { vm.zuletztWaehlen(e.id) } } }
    }
    if (z.rezepte.isNotEmpty()) {
        abschnitt("Rezepte")
        Column {
            z.rezepte.forEach { r ->
                treffer(r.titel, if (r.kcalJePortion == null) "ohne Nährwerte" else "je Portion", r.kcalJePortion) { vm.rezeptWaehlen(r.id) }
            }
        }
    }
    if (z.lebensmittel.isNotEmpty()) {
        abschnitt(z.ersatzFuer?.let { "Nichts zu allen Wörtern – Treffer zu „$it“" } ?: "Lebensmittel")
        Column {
            z.lebensmittel.forEach { t ->
                treffer(t.name, t.info, t.kcal) {
                    when {
                        t.zutatId != null -> vm.zutatWaehlen(t.zutatId)
                        t.bls != null -> vm.blsWaehlen(t.bls)
                        t.off != null -> vm.offWaehlen(t.off)
                    }
                }
            }
        }
    }
    z.offHinweis?.let { Text(it, Modifier.meldung(), style = MaterialTheme.typography.bodySmall, color = FoodyTheme.farben.nebentext) }
}

/** „Mittagessen · je Portion“; ohne Nährwerte nur die Mahlzeit. */
private fun geplantInfo(slot: String, kcal: Int?): String = slotName(slot) + if (kcal == null) "" else " · je Portion"

@Composable
private fun Abschnitt(text: String) {
    Text(text, Modifier.ueberschrift(), style = MaterialTheme.typography.labelLarge, color = FoodyTheme.farben.nebentext)
}

/** Zwei gleich breite, gleich hohe Knöpfe nebeneinander; [inhalt] bekommt den Modifier für jeden. */
@Composable
private fun Reihe(inhalt: @Composable RowScope.(Modifier) -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s3)) {
        inhalt(Modifier.weight(1f).fillMaxHeight())
    }
}

/**
 * Großer Knopf mit Symbol über dem Text, in Farben und Form des Stils; mindestens 72 dp hoch, der Text bricht bei großer
 * Schrift um. Während [laeuft] ein Fortschritt statt des Symbols (TalkBack: „läuft“).
 */
@Composable
private fun GrosserKnopf(
    text: String,
    symbol: ImageVector,
    onKlick: () -> Unit,
    modifier: Modifier,
    aktiv: Boolean = true,
    laeuft: Boolean = false,
) {
    val farben = FoodyTheme.farben
    OutlinedButton(
        onClick = onKlick,
        modifier = modifier.heightIn(min = 72.dp).semantics { if (laeuft) stateDescription = "läuft" },
        enabled = aktiv,
        shape = FoodyTheme.formen.knopf,
        border = BorderStroke(1.5.dp, if (aktiv) farben.primaer else farben.nebentext.copy(alpha = 0.38f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = farben.primaer),
        contentPadding = PaddingValues(horizontal = FoodyAbstaende.s2, vertical = FoodyAbstaende.s3),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s1)) {
            if (laeuft) {
                CircularProgressIndicator(Modifier.size(24.dp).clearAndSetSemantics {}, color = farben.primaer, strokeWidth = 2.dp)
            } else {
                Icon(symbol, contentDescription = null, modifier = Modifier.size(24.dp))
            }
            Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
    }
}
