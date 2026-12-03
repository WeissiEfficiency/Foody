package de.foody.katalog

import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.FoodyHintergrund
import de.foody.core.designsystem.komponenten.BlattTitel
import de.foody.core.designsystem.komponenten.FoodyChip
import de.foody.core.designsystem.komponenten.FoodyKnopf
import de.foody.core.designsystem.komponenten.Kapitel
import de.foody.core.designsystem.komponenten.Kapitelmarke
import de.foody.core.designsystem.komponenten.KnopfArt
import de.foody.core.designsystem.komponenten.Seitenkopf
import de.foody.core.designsystem.komponenten.seiteLiegt
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.designsystem.stil.anime.AnimeWechsel
import de.foody.core.designsystem.stil.anime.animeBuehne
import de.foody.core.designsystem.stil.anime.animeWechsel
import de.foody.core.designsystem.stil.bayrisch.fensterlaeden
import de.foody.core.designsystem.stil.edo.EdoWechsel
import de.foody.core.designsystem.stil.edo.edoBuehne
import de.foody.core.designsystem.stil.edo.edoWechsel
import de.foody.core.designsystem.stil.grauen.grauenBund
import de.foody.core.designsystem.stil.grauen.nebel
import de.foody.core.designsystem.stil.grauen.umblaettern
import de.foody.core.designsystem.stil.kreuzer.KreuzerWechsel
import de.foody.core.designsystem.stil.kreuzer.kreuzerBuehne
import de.foody.core.designsystem.stil.kreuzer.kreuzerWechsel
import de.foody.core.designsystem.stil.sage.wandteppich
import de.foody.core.designsystem.stil.sage.wandteppichWand
import de.foody.core.testing.FoodyBildvergleich
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Die gemeinsamen Bausteine in den Stilen R–V (Immersiv): Seitenkopf mit und ohne Zurück, Blatt-Titel und die vier
 * Knöpfe (Primär, Umriss, Text, inaktiv), Chips gewählt und offen. Ein Bild je Stil, damit Schrift, Form und Farben sichtbar geprüft werden.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
class StilBausteineScreenshotTest {
    @Before
    fun animationenAus() {
        val resolver = ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    @Test
    @Config(qualifiers = "w411dp-h560dp")
    fun bausteine() {
        for (stil in listOf(FoodyStil.ANIME, FoodyStil.EDO, FoodyStil.BAYRISCH, FoodyStil.GRAUEN, FoodyStil.KREUZER)) {
            captureRoboImage("src/test/screenshots/stil_bausteine_${stil.name.lowercase()}.png", roborazziOptions = FoodyBildvergleich) {
                FoodyTheme(stil = stil, variante = StilVariante.IMMERSIV, unschaerfe = false) {
                    FoodyHintergrund(Modifier.fillMaxSize()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Seitenkopf("Einkauf", ueberzeile = "Seitenkopf")
                            Seitenkopf("Zutatenkatalog", onZurueck = {})
                            BlattTitel("Frühere Listen")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FoodyKnopf("Speichern", {}, Modifier.weight(1f))
                                FoodyKnopf("Abbrechen", {}, Modifier.weight(1f), art = KnopfArt.UMRISS)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FoodyKnopf("+ Eintragen", {}, Modifier.weight(1f), art = KnopfArt.TEXT)
                                FoodyKnopf("Übernehmen (0)", {}, Modifier.weight(1f), aktiv = false)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FoodyChip("Vegetarisch", ausgewaehlt = true, onKlick = {})
                                FoodyChip("Schnell", ausgewaehlt = false, onKlick = {})
                            }
                        }
                    }
                }
            }
        }
    }

    /** Beide Gesichter des Grauens: Kapitelmarke, Siegel und Wahlwörter (Ominös und Necronomicon). */
    @Test
    @Config(qualifiers = "w411dp-h560dp")
    fun grauenGesichterMitKapitelmarke() {
        for ((variante, name) in listOf(StilVariante.RUHIG to "ominoes", StilVariante.IMMERSIV to "necronomicon")) {
            captureRoboImage("src/test/screenshots/stil_grauen_marke_$name.png", roborazziOptions = FoodyBildvergleich) {
                FoodyTheme(stil = FoodyStil.GRAUEN, variante = variante, unschaerfe = false) {
                    FoodyHintergrund(Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Kapitelmarke(listOf("Heute", "Rezepte", "Woche", "Einkauf").map { Kapitel(it) }, 1, {}, {}, {})
                            Seitenkopf("Expeditionsliste", ueberzeile = "Vor dem Aufbruch")
                            FoodyKnopf("Das Ritual beginnen", {})
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FoodyChip("Mittagessen", ausgewaehlt = true, onKlick = {})
                                FoodyChip("Abendessen", ausgewaehlt = false, onKlick = {})
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Necronomicon mitten im Umblättern (Schritt 2): das Blatt rollt sich ein, mit Rückseite und Schatten auf der
     * nächsten Seite; links der Bund, oben die Markierung des Kapitels. Bei 40 % und 75 % des Wegs.
     */
    @Test
    @Config(qualifiers = "w411dp-h560dp")
    fun necronomiconUmblaettern() {
        for (weg in listOf(40, 75)) {
            captureRoboImage("src/test/screenshots/stil_grauen_umblaettern_$weg.png", roborazziOptions = FoodyBildvergleich) {
                FoodyTheme(stil = FoodyStil.GRAUEN, variante = StilVariante.IMMERSIV, unschaerfe = false) {
                    FoodyHintergrund(Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize()) {
                            Kapitelmarke(listOf("Heute", "Rezepte", "Woche", "Einkauf").map { Kapitel(it) }, 0, {}, {}, {})
                            // Der Pager hält den Bruchteil unter einer halben Seite: 75 % sind Seite 1 mit −25 %
                            val pager = if (weg <= 50) {
                                rememberPagerState(initialPage = 0, initialPageOffsetFraction = weg / 100f) { 2 }
                            } else {
                                rememberPagerState(initialPage = 1, initialPageOffsetFraction = weg / 100f - 1f) { 2 }
                            }
                            HorizontalPager(pager, Modifier.weight(1f)) { seite ->
                                FoodyHintergrund(Modifier.umblaettern(pager, seite).grauenBund()) {
                                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Seitenkopf(if (seite == 0) "Der Tag" else "Das Grimoire", ueberzeile = "Kapitel ${seite + 1}")
                                        FoodyKnopf(if (seite == 0) "Das Ritual beginnen" else "Rezept öffnen", {})
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /** Ominös mitten im Wechsel (Schritt 3): Nebel quillt über Heute (30 %), deckt alles (50 %), gibt Rezepte frei (80 %). */
    @Test
    @Config(qualifiers = "w411dp-h560dp")
    fun ominoesNebel() {
        for (weg in listOf(30, 50, 80)) {
            captureRoboImage("src/test/screenshots/stil_grauen_nebel_$weg.png", roborazziOptions = FoodyBildvergleich) {
                FoodyTheme(stil = FoodyStil.GRAUEN, variante = StilVariante.RUHIG, unschaerfe = false) {
                    FoodyHintergrund(Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize()) {
                            Kapitelmarke(listOf("Heute", "Rezepte", "Woche", "Einkauf").map { Kapitel(it) }, 0, {}, {}, {})
                            // Der Pager hält den Bruchteil höchstens eine halbe Seite: 80 % sind Seite 1 mit −20 %
                            val pager = if (weg <= 50) {
                                rememberPagerState(initialPage = 0, initialPageOffsetFraction = weg / 100f) { 2 }
                            } else {
                                rememberPagerState(initialPage = 1, initialPageOffsetFraction = weg / 100f - 1f) { 2 }
                            }
                            HorizontalPager(pager, Modifier.weight(1f)) { seite ->
                                Column(Modifier.fillMaxSize().nebel(pager, seite).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Seitenkopf(if (seite == 0) "Was heute geschah" else "Das Archiv", ueberzeile = "Kapitel ${seite + 1}")
                                    FoodyKnopf(if (seite == 0) "Das Ritual beginnen" else "Rezept öffnen", {})
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Alter Geschmack mitten im Wechsel (Schritt 4): Heute und Rezepte hängen als Wandteppiche an Stangen vor der Wand
     * mit Kerzen (30, 50, 80 %); oben die Kapitelmarke mit der goldenen Markierung.
     */
    @Test
    @Config(qualifiers = "w411dp-h560dp")
    fun alterGeschmackWandteppich() {
        for (weg in listOf(30, 50, 80)) {
            captureRoboImage("src/test/screenshots/stil_sage_teppich_$weg.png", roborazziOptions = FoodyBildvergleich) {
                FoodyTheme(stil = FoodyStil.SAGE, variante = StilVariante.IMMERSIV, unschaerfe = false) {
                    FoodyHintergrund(Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize()) {
                            Kapitelmarke(listOf("Heute", "Rezepte", "Woche", "Einkauf").map { Kapitel(it) }, 0, {}, {}, {})
                            // Der Pager hält den Bruchteil höchstens eine halbe Seite: 80 % sind Seite 1 mit −20 %
                            val pager = if (weg <= 50) {
                                rememberPagerState(initialPage = 0, initialPageOffsetFraction = weg / 100f) { 2 }
                            } else {
                                rememberPagerState(initialPage = 1, initialPageOffsetFraction = weg / 100f - 1f) { 2 }
                            }
                            HorizontalPager(pager, Modifier.weight(1f).wandteppichWand(pager)) { seite ->
                                FoodyHintergrund(Modifier.wandteppich(pager, seite)) {
                                    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Seitenkopf(if (seite == 0) "Der heutige Tag" else "Die Rezeptsammlung", ueberzeile = "Kapitel ${seite + 1}")
                                        FoodyKnopf(if (seite == 0) "Eintragen" else "Rezept öffnen", {})
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Anime mitten im Wechsel (Schritt 5), beide Arten: Panelschnitt und fliegende Panels bei 30, 50 und 80 %; oben die
     * Kapitelmarke mit dem rosa Etikett.
     */
    @Test
    @Config(qualifiers = "w411dp-h560dp")
    fun animePanelwechsel() {
        for (art in AnimeWechsel.entries) {
            for (weg in listOf(30, 50, 80)) {
                val name = art.name.lowercase()
                captureRoboImage("src/test/screenshots/stil_anime_${name}_$weg.png", roborazziOptions = FoodyBildvergleich) {
                    FoodyTheme(stil = FoodyStil.ANIME, variante = StilVariante.IMMERSIV, unschaerfe = false) {
                        FoodyHintergrund(Modifier.fillMaxSize()) {
                            Column(Modifier.fillMaxSize()) {
                                Kapitelmarke(listOf("Heute", "Rezepte", "Woche", "Einkauf").map { Kapitel(it) }, 0, {}, {}, {})
                                // Der Pager hält den Bruchteil höchstens eine halbe Seite: 80 % sind Seite 1 mit −20 %
                                val pager = if (weg <= 50) {
                                    rememberPagerState(initialPage = 0, initialPageOffsetFraction = weg / 100f) { 2 }
                                } else {
                                    rememberPagerState(initialPage = 1, initialPageOffsetFraction = weg / 100f - 1f) { 2 }
                                }
                                val gewaehlt = remember { mutableStateOf(art) }
                                HorizontalPager(pager, Modifier.weight(1f).animeBuehne(pager, gewaehlt)) { seite ->
                                    FoodyHintergrund(Modifier.animeWechsel(pager, seite, gewaehlt)) {
                                        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Seitenkopf(if (seite == 0) "Heute!" else "Rezepte", ueberzeile = "Kapitel ${seite + 1}")
                                            FoodyKnopf(if (seite == 0) "Eintragen" else "Rezept öffnen", {})
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Edo mitten im Wechsel (Schritt 6), beide Arten: Tuschestrich und Fächer bei 30, 50 und 80 %; oben die
     * Kapitelmarke mit dem Pinselstrich.
     */
    @Test
    @Config(qualifiers = "w411dp-h560dp")
    fun edoWechsel() {
        for (art in EdoWechsel.entries) {
            for (weg in listOf(30, 50, 80)) {
                val name = art.name.lowercase()
                captureRoboImage("src/test/screenshots/stil_edo_${name}_$weg.png", roborazziOptions = FoodyBildvergleich) {
                    FoodyTheme(stil = FoodyStil.EDO, variante = StilVariante.IMMERSIV, unschaerfe = false) {
                        FoodyHintergrund(Modifier.fillMaxSize()) {
                            Column(Modifier.fillMaxSize()) {
                                Kapitelmarke(listOf("Heute", "Rezepte", "Woche", "Einkauf").map { Kapitel(it) }, 0, {}, {}, {})
                                // Der Pager hält den Bruchteil höchstens eine halbe Seite: 80 % sind Seite 1 mit −20 %
                                val pager = if (weg <= 50) {
                                    rememberPagerState(initialPage = 0, initialPageOffsetFraction = weg / 100f) { 2 }
                                } else {
                                    rememberPagerState(initialPage = 1, initialPageOffsetFraction = weg / 100f - 1f) { 2 }
                                }
                                val gewaehlt = remember { mutableStateOf(art) }
                                HorizontalPager(pager, Modifier.weight(1f).edoBuehne(pager, gewaehlt)) { seite ->
                                    Box(Modifier.fillMaxSize().edoWechsel(pager, seite, gewaehlt)) {
                                        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Seitenkopf(if (seite == 0) "今日 · Heute" else "Rezepte", ueberzeile = "Kapitel ${seite + 1}")
                                            FoodyKnopf(if (seite == 0) "Eintragen" else "Rezept öffnen", {})
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Bayrisch mitten im Wechsel (Schritt 7): die Fensterläden bei 30, 50 und 80 %; oben die Kapitelmarke mit dem
     * Rautenband.
     */
    @Test
    @Config(qualifiers = "w411dp-h560dp")
    fun bayrischFensterlaeden() {
        for (weg in listOf(30, 50, 80)) {
            captureRoboImage("src/test/screenshots/stil_bayrisch_fensterlaeden_$weg.png", roborazziOptions = FoodyBildvergleich) {
                FoodyTheme(stil = FoodyStil.BAYRISCH, variante = StilVariante.IMMERSIV, unschaerfe = false) {
                    FoodyHintergrund(Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize()) {
                            Kapitelmarke(listOf("Heid", "Rezepte", "Wochn", "Eikaufn").map { Kapitel(it) }, 0, {}, {}, {})
                            // Der Pager hält den Bruchteil höchstens eine halbe Seite: 80 % sind Seite 1 mit −20 %
                            val pager = if (weg <= 50) {
                                rememberPagerState(initialPage = 0, initialPageOffsetFraction = weg / 100f) { 2 }
                            } else {
                                rememberPagerState(initialPage = 1, initialPageOffsetFraction = weg / 100f - 1f) { 2 }
                            }
                            HorizontalPager(pager, Modifier.weight(1f).fensterlaeden(pager)) { seite ->
                                Box(Modifier.fillMaxSize().seiteLiegt(pager, seite)) {
                                    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Seitenkopf(if (seite == 0) "Heid" else "Rezepte", ueberzeile = "Kapitel ${seite + 1}")
                                        FoodyKnopf(if (seite == 0) "Eitrogn" else "Rezept aufmacha", {})
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Sternenkreuzer mitten im Wechsel (Schritt 8), alle drei Arten: Warpsprung, Schott und Holo-Scan bei 30, 50 und
     * 80 %; oben die Kapitelmarke mit den HUD-Klammern.
     */
    @Test
    @Config(qualifiers = "w411dp-h560dp")
    fun kreuzerWechsel() {
        for (art in KreuzerWechsel.entries) {
            for (weg in listOf(30, 50, 80)) {
                val name = art.name.lowercase()
                captureRoboImage("src/test/screenshots/stil_kreuzer_${name}_$weg.png", roborazziOptions = FoodyBildvergleich) {
                    FoodyTheme(stil = FoodyStil.KREUZER, variante = StilVariante.IMMERSIV, unschaerfe = false) {
                        FoodyHintergrund(Modifier.fillMaxSize()) {
                            Column(Modifier.fillMaxSize()) {
                                Kapitelmarke(listOf("Brücke", "Archiv", "Kurs", "Fracht").map { Kapitel(it) }, 0, {}, {}, {})
                                // Der Pager hält den Bruchteil höchstens eine halbe Seite: 80 % sind Seite 1 mit −20 %
                                val pager = if (weg <= 50) {
                                    rememberPagerState(initialPage = 0, initialPageOffsetFraction = weg / 100f) { 2 }
                                } else {
                                    rememberPagerState(initialPage = 1, initialPageOffsetFraction = weg / 100f - 1f) { 2 }
                                }
                                val gewaehlt = remember { mutableStateOf(art) }
                                HorizontalPager(pager, Modifier.weight(1f).kreuzerBuehne(pager, gewaehlt)) { seite ->
                                    FoodyHintergrund(Modifier.kreuzerWechsel(pager, seite, gewaehlt)) {
                                        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Seitenkopf(if (seite == 0) "Tagessystem" else "Archiv", ueberzeile = "Kapitel 0${seite + 1}")
                                            FoodyKnopf(if (seite == 0) "Mission starten" else "Rezept öffnen", {})
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
