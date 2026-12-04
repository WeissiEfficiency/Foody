package de.foody.feature.heute.stil

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.animationenErlaubt
import de.foody.core.designsystem.komponenten.FoodyFrage
import de.foody.core.designsystem.komponenten.LeererZustandFlaeche
import de.foody.core.designsystem.komponenten.SyncAnzeige
import de.foody.core.designsystem.komponenten.SyncStatus
import de.foody.core.designsystem.komponenten.ZuckerBalken
import de.foody.core.designsystem.komponenten.ZuckerInfo
import de.foody.core.designsystem.komponenten.Zuckerstand
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.core.designsystem.komponenten.balkenanteile
import de.foody.core.designsystem.komponenten.ganzzahlDeutsch
import de.foody.core.designsystem.komponenten.kcalStand
import de.foody.core.designsystem.komponenten.kcalZahl
import de.foody.core.designsystem.komponenten.makroSatz
import de.foody.core.designsystem.stil.sage.Sage
import de.foody.core.designsystem.stil.sage.SageHauptknopf
import de.foody.core.designsystem.stil.sage.SageText
import de.foody.core.designsystem.stil.sage.SageTitel
import de.foody.core.designsystem.stil.sage.sageHell
import de.foody.core.designsystem.stil.svgPfad
import de.foody.core.designsystem.stil.szenenWort
import de.foody.core.designsystem.token.FoodyBreiten
import de.foody.domain.zielAnteil
import de.foody.feature.heute.DatenbankLeerHinweis
import de.foody.feature.heute.GegessenFrage
import de.foody.feature.heute.HEUTE_INHALT
import de.foody.feature.heute.HeuteAktionen
import de.foody.feature.heute.HeuteRahmen
import de.foody.feature.heute.HeuteTag
import de.foody.feature.heute.HeuteTagListe
import de.foody.feature.heute.HeuteZustand
import de.foody.feature.heute.HeuteZweiSpalten
import de.foody.feature.heute.TagebuchHeute
import de.foody.feature.heute.tagebuch.SofortStart
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.sin

private val DATUM = DateTimeFormatter.ofPattern("EEEE · d. MMMM", Locale.GERMAN)

/**
 * „Heute“ der Düsteren Sage in Immersiv (Entwurf `Q-Heute`): oben die Szene „Rast am Feuer“ mit Datum und Titel,
 * darunter die Vitalität (kcal gegen das Ziel, Nährwerte) und das Menü „Was tun?“ mit einem Hauptknopf. Zustand und
 * Aktionen sind dieselben wie in der normalen Ansicht; Flamme und Glut ruhen, wenn Animationen aus sind.
 */
@Composable
internal fun HeuteSage(zustand: HeuteZustand?, aktionen: HeuteAktionen, modifier: Modifier = Modifier, tag: HeuteTag? = null) {
    if (tag != null) return HeuteSageBreit(zustand, aktionen, tag, modifier)
    HeuteRahmen(modifier, statusLeiste = false) { rahmen ->
        Column(rahmen) {
            // Ruhig: die Szene schlicht, ohne Lagerfeuer (Entwurf `Q-Heute`, Ruhig)
            if (FoodyTheme.stil.inszeniert) {
                RastAmFeuer(zustand?.datum, zustand?.sync)
            } else {
                SchlichterKopf(zustand?.datum, zustand?.sync)
            }
            if (zustand == null) return@Column
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (zustand.datenbankLeer) DatenbankLeerHinweis(aktionen.onEinstellungen)
                Vitalitaet(zustand.tagebuch, aktionen.onAlleEintraege, aktionen.onEinstellungen)
                WasTun(sageMenue(zustand), zustand.fotoMoeglich, aktionen)
            }
        }
    }
}

/**
 * Sage auf dem Tablet: links das Feuer (bzw. der schlichte Kopf), die Vitalität und aus „Was tun?“ das Kochen; rechts
 * die Chronik des Tages wie in „Alle Einträge“ (geplante mit „Verzehrt?“), darunter Eintragen und Händler.
 */
@Composable
private fun HeuteSageBreit(zustand: HeuteZustand?, aktionen: HeuteAktionen, tag: HeuteTag, modifier: Modifier) {
    val menue = zustand?.let(::sageMenue).orEmpty()
    HeuteZweiSpalten(
        modifier,
        statusLeiste = false,
        links = { m ->
            Column(m) {
                if (FoodyTheme.stil.inszeniert) {
                    RastAmFeuer(zustand?.datum, zustand?.sync)
                } else {
                    SchlichterKopf(zustand?.datum, zustand?.sync)
                }
                if (zustand == null) return@Column
                Column(Modifier.padding(horizontal = 20.dp).padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (zustand.datenbankLeer) DatenbankLeerHinweis(aktionen.onEinstellungen)
                    Vitalitaet(zustand.tagebuch, aktionen.onAlleEintraege, aktionen.onEinstellungen)
                    val kochen = menue.filter { it.ziel == SageZiel.KOCHEN || it.ziel == SageZiel.REZEPT }
                    if (kochen.isNotEmpty()) WasTun(kochen, zustand.fotoMoeglich, aktionen, sofort = false)
                }
            }
        },
        rechts = { m ->
            Column(m.statusBarsPadding().padding(horizontal = 20.dp).padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    szenenWort("CHRONIK DES TAGES", "TAGEBUCH"), Modifier.semantics { heading(); contentDescription = "Tagebuch" },
                    style = Sage.titel(SageTitel.KOPF, 0.12f), color = FoodyTheme.farben.primaer,
                )
                HeuteTagListe(tag, zustand?.tagebuch, aktionen)
                if (zustand == null) return@Column
                WasTun(menue.filter { it.ziel == SageZiel.EINTRAGEN || it.ziel == SageZiel.EINKAUF }, zustand.fotoMoeglich, aktionen)
            }
        },
    )
}

/**
 * Ruhig: statt der Szene der Kopf „HEUTE“ mit dem Datum und einer Linie darunter. Passt das Datum nicht mehr neben den
 * Titel (große Schrift, schmales Handy), rückt es darunter; das Zahnrad bleibt oben rechts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SchlichterKopf(datum: LocalDate?, sync: SyncAnzeige?) {
    val f = FoodyTheme.farben
    val linie = f.balkenSpur
    Column(
        Modifier.fillMaxWidth().statusBarsPadding()
            .drawBehind { drawLine(linie, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
            .padding(start = 20.dp, end = 4.dp, top = 18.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "HEUTE",
                    Modifier.align(Alignment.CenterVertically).semantics {
                        heading()
                        contentDescription = "Heute"
                    },
                    style = Sage.titel(SageTitel.SCHAU, 0.1f),
                    color = FoodyTheme.stil.zier,
                )
                datum?.let { Text(
                    SCHLICHT_DATUM.format(it),
                    Modifier.align(Alignment.CenterVertically),
                    style = Sage.text(SageText.ZEILE),
                    color = f.nebentext,
                ) }
            }
        }
        sync?.let { SyncStatus(it) }
    }
}

private val SCHLICHT_DATUM = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)

@Composable
private fun RastAmFeuer(datum: LocalDate?, sync: SyncAnzeige?) {
    val glut = FoodyTheme.stil.zier
    Box(Modifier.fillMaxWidth().heightIn(min = 300.dp)) {
        Lagerfeuer(glut, Modifier.matchParentSize())
        Column(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 52.dp).padding(top = 22.dp, bottom = 120.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            datum?.let {
                Text(
                    DATUM.format(it).uppercase(Locale.GERMAN), style = Sage.titel(SageTitel.ETIKETT, 0.3f, FontWeight.Medium),
                    color = FoodyTheme.farben.nebentext, textAlign = TextAlign.Center,
                )
            }
            Text(
                "RAST AM FEUER",
                Modifier.semantics {
                    heading()
                    contentDescription = "Heute"
                },
                style = Sage.titel(SageTitel.SCHAU, 0.14f).copy(shadow = Shadow(Color.Black.copy(alpha = 0.9f), blurRadius = 18f)),
                color = sageHell(),
                textAlign = TextAlign.Center,
            )
            sync?.let { SyncStatus(it, Modifier.padding(top = 6.dp)) }
        }
    }
}

/**
 * Die Szene des Entwurfs als Zeichnung: Nachthimmel, Mond, Hügel, Ruinen mit Torbogen, Lichtschein, Holzscheite,
 * Flamme und aufsteigende Glut; die Flamme pumpt und züngelt, alle drei Sekunden fliegen ein, zwei Funken. Gezeichnet im Maß des Entwurfs (390 × 318) und auf die Höhe skaliert, mittig; links
 * und rechts laufen Himmel und Boden weiter.
 */
@Composable
private fun Lagerfeuer(glut: Color, modifier: Modifier) {
    val bewegt = animationenErlaubt()
    val zeit = rememberInfiniteTransition(label = "Feuer")
    val flamme by if (bewegt) {
        zeit.animateFloat(0f, 1f, infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Reverse), label = "Flamme")
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val funken by if (bewegt) {
        zeit.animateFloat(0f, 1f, infiniteRepeatable(tween(2700, easing = LinearEasing)), label = "Glut")
    } else {
        remember { mutableFloatStateOf(0.35f) }
    }
    // Zweites, schnelleres Flackern gegen den Takt der Flamme: sie wabert unregelmäßig statt nur zu pumpen
    val wabern by if (bewegt) {
        zeit.animateFloat(0f, 1f, infiniteRepeatable(tween(530, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "Wabern")
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    // Funkenflug: alle drei Sekunden springen ein, zwei kleine Splitter aus dem Feuer
    val flug by if (bewegt) {
        zeit.animateFloat(0f, 1f, infiniteRepeatable(tween(FUNKEN_TAKT, easing = LinearEasing)), label = "Funkenflug")
    } else {
        remember { mutableFloatStateOf(0.9f) }
    }
    val pfade = remember { SzenePfade() }
    // Die ruhende Szene entsteht einmal je Größe (Verläufe inklusive); Flamme und Glut liegen in einer eigenen Ebene,
    // damit ein Bild der Animation nur sie neu aufnimmt und nicht Himmel, Hügel und Ruinen.
    Box(
        modifier.clearAndSetSemantics { }.drawWithCache {
            val s = size.height / ENTWURF_HOEHE
            val x0 = (size.width - ENTWURF_BREITE * s) / 2f
            val himmel = Brush.verticalGradient(0f to Color(0xFF07070A), 0.7f to Color(0xFF1A1712), 1f to Color(0xFF0D0C0A))
            val schein = Brush.radialGradient(
                0f to glut.copy(alpha = 0.45f), 0.5f to glut.copy(alpha = 0.1f), 1f to Color.Transparent,
                center = Offset(size.width / 2f, size.height * 0.86f), radius = size.height * 0.62f,
            )
            onDrawBehind {
                drawRect(himmel)
                // Hügel und Boden über die ganze Breite
                drawRect(Color(0xFF121010), Offset(0f, 214f * s), Size(size.width, size.height - 214f * s))
                translate(x0, 0f) {
                    scale(s, Offset.Zero) {
                        drawCircle(Color(0xFFC9C2AE).copy(alpha = 0.12f), 20f, Offset(300f, 62f))
                        drawPath(pfade.huegel, Color(0xFF121010))
                        pfade.ruinen.forEach { drawPath(it, Color(0xFF191612)) }
                    }
                }
                // Lichtschein des Feuers
                drawRect(schein)
                drawRect(Color(0xFF0D0C0A), Offset(0f, 268f * s), Size(size.width, size.height - 268f * s))
                translate(x0, 0f) {
                    scale(s, Offset.Zero) {
                        drawLine(Color(0xFF3A2A18), Offset(160f, 270f), Offset(230f, 264f), 6f, StrokeCap.Round)
                        drawLine(Color(0xFF3A2A18), Offset(168f, 266f), Offset(226f, 274f), 6f, StrokeCap.Round)
                    }
                }
            }
        },
    ) {
        Spacer(
            Modifier.matchParentSize().graphicsLayer { }.drawWithCache {
                val s = size.height / ENTWURF_HOEHE
                val x0 = (size.width - ENTWURF_BREITE * s) / 2f
                onDrawBehind {
                    translate(x0, 0f) {
                        scale(s, Offset.Zero) {
                            feuer(pfade, flamme, wabern, glut)
                            glutFunken(glut, funken)
                            funkenflug(glut, flug)
                        }
                    }
                }
            },
        )
    }
}

private val FLAMMENFARBE = Brush.verticalGradient(0f to Color(0xFFFDE68A), 0.5f to Sage.feuer, 1f to Color(0xFFC2410C), startY = 196f, endY = 268f)

/**
 * Flamme und Kern: [flamme] pumpt sie hoch, [wabern] (schneller, gegen den Takt) lässt sie seitlich züngeln und den
 * Schein um das Feuer flackern. Ruhend (beide 0) wie im Entwurf.
 */
private fun DrawScope.feuer(pfade: SzenePfade, flamme: Float, wabern: Float, glut: Color) {
    val boden = Offset(195f, 268f)
    drawCircle(
        Brush.radialGradient(listOf(glut.copy(alpha = 0.10f + 0.12f * wabern * (0.5f + flamme)), Color.Transparent), Offset(195f, 244f), 70f),
        70f, Offset(195f, 244f),
    )
    withTransform({
        scale(1f - 0.05f * wabern, 1f + 0.06f * flamme + 0.05f * wabern, boden)
        rotate(4f * (wabern - flamme * wabern), boden)
        translate(0f, -2f * flamme)
    }) {
        drawPath(pfade.flamme, FLAMMENFARBE)
    }
    withTransform({
        scale(1f + 0.06f * wabern, 1f + 0.1f * flamme * wabern, boden)
        rotate(-3f * wabern, boden)
        translate(0f, -2f * flamme)
    }) {
        drawPath(pfade.kern, Color(0xFFFFF7D6))
    }
}

/** Ein Splitter des Funkenflugs: Start im Takt (0–1), Drift zur Seite, Steighöhe, Größe und Drehungen. */
private class Funke(val start: Float, val dx: Float, val hoehe: Float, val groesse: Float, val dreh: Float)

/** Zwei Schübe je Takt mit je zwei Splittern, versetzt; jeder lebt [FLUG_DAUER] des Takts (knapp zwei Sekunden). */
private val FUNKEN = listOf(
    Funke(0f, 26f, 112f, 1.7f, 1.5f),
    Funke(0.05f, -16f, 88f, 1.2f, -2f),
    Funke(0.5f, -30f, 124f, 1.5f, 1f),
    Funke(0.56f, 12f, 76f, 1.1f, -1.5f),
)
private const val FUNKEN_TAKT = 6000
private const val FLUG_DAUER = 0.3f

/**
 * Funkenflug: kleine Splitter springen aus der Flamme, steigen gebremst, taumeln zur Seite, drehen sich und verglühen
 * von hellem Gelb zur Glutfarbe. Bei [t] außerhalb ihrer Lebenszeit unsichtbar (so auch ruhend).
 */
private fun DrawScope.funkenflug(glut: Color, t: Float) {
    FUNKEN.forEach { f ->
        val p = ((t - f.start + 1f) % 1f) / FLUG_DAUER
        if (p !in 0f..1f) return@forEach
        val steigen = 1f - (1f - p) * (1f - p)
        val x = 195f + f.dx * p + 3f * sin(p * 14f)
        val y = 222f - f.hoehe * steigen
        val farbe = lerp(Color(0xFFFFF3C4), glut, p).copy(alpha = (1f - p) * (1f - p * 0.3f))
        val g = f.groesse * (1f - 0.4f * p)
        rotate(360f * f.dreh * p, Offset(x, y)) {
            drawRect(farbe, Offset(x - g, y - g * 0.5f), Size(2f * g, g))
        }
    }
}

private fun DrawScope.glutFunken(glut: Color, t: Float) {
    listOf(Triple(186f, 236f, 0f), Triple(204f, 230f, 0.3f), Triple(196f, 240f, 0.55f)).forEachIndexed { i, (x, y, versatz) ->
        val p = (t + versatz) % 1f
        drawCircle(glut.copy(alpha = 0.9f * (1f - p)), 1.2f + 0.2f * i, Offset(x, y - 70f * p))
    }
}

/** Pfade aus dem SVG des Entwurfs (Maß 390 × 318). */
private class SzenePfade {
    val huegel = svgPfad("M0 236L60 214 96 222 150 196 210 208 260 186 330 210 390 200V318H0z")
    val ruinen = listOf(
        svgPfad("M70 250V128l8-10h22l6 12v120z"),
        svgPfad("M62 128h52v10H62z"),
        svgPfad("M276 250V150l6-8 10 4 4-14 12 6v112z"),
        svgPfad("M106 150q84-90 170 0v14q-86-76-170 0z"),
        svgPfad("M150 250v-60h12v60zM228 250v-48h12v48z"),
    )
    val flamme = svgPfad("M195 268c-22 0-30-16-24-32 4-10 12-14 12-26 8 6 10 14 10 20 4-8 10-14 8-26 14 10 22 26 20 40-2 16-12 24-26 24z")
    val kern = svgPfad("M195 268c-9 0-13-7-10-14 2-5 6-7 6-12 4 3 5 7 5 9 2-4 5-6 4-12 6 5 9 12 8 18-1 7-6 11-13 11z")
}

/**
 * kcal gegen das Ziel als Balken, darunter Eiweiß, Kohlenhydrate und Fett; TalkBack liest einen Satz. In Immersiv eine
 * Lebensleiste wie die eines Helden: gefüllt in den Farben von Eiweiß, KH und Fett, die Gramm in ihrer Farbe, Antippen
 * öffnet das Energietagebuch ([onTagebuch]); ohne Ziel steht darunter „Tagesziel festlegen ▸“ ([onZiel]). Ruhig bleibt
 * schlicht in Gold.
 */
@Composable
private fun Vitalitaet(t: TagebuchHeute, onTagebuch: () -> Unit, onZiel: () -> Unit) {
    val f = FoodyTheme.farben
    val glut = FoodyTheme.stil.zier
    val inszeniert = FoodyTheme.stil.inszeniert
    val s = t.summe
    val ziel = t.ziel?.takeIf { it > 0 }
    val ueber = ziel != null && s.kcal > ziel
    val satz = kcalStand(s.kcal, ziel, s.vollstaendig) +
        (if (ueber) ", über Ziel" else "") + ": " + makroSatz(s.eiweiss, s.kohlenhydrate, s.fett)
    val tippen = if (inszeniert) {
        Modifier.clearAndSetSemantics {
            contentDescription = satz
            role = Role.Button
            onClick("Energietagebuch öffnen") {
                onTagebuch()
                true
            }
        }.clickable(onClick = onTagebuch)
    } else {
        Modifier.clearAndSetSemantics { contentDescription = satz }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(tippen, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(if (inszeniert) "VITALITÄT ›" else "VITALITÄT", Modifier.weight(1f), style = Sage.titel(SageTitel.ETIKETT, 0.2f), color = f.nebentext)
                Text(kcalZahl(s.kcal, s.vollstaendig), style = Sage.titel(SageTitel.KOPF, 0.02f), color = sageHell())
                Text(
                    (if (ziel != null) " / ${ganzzahlDeutsch(ziel)} kcal" else " kcal") + if (ueber) " · über Ziel" else "",
                    style = Sage.text(SageText.TEXT), color = f.nebentext,
                )
            }
            if (ziel != null) {
                val anteil = zielAnteil(s.kcal, ziel) ?: 0f
                val grenzen = if (inszeniert) makroGrenzen(s.eiweiss, s.kohlenhydrate, s.fett) else null
                Lebensleiste(anteil, grenzen, glut, if (inszeniert) 12.dp else 10.dp)
            }
            val a = balkenanteile(s.kcal, null, s.eiweiss, s.kohlenhydrate, s.fett)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Makro("Eiweiß", s.eiweiss, a.eiweiss, f.makro.eiweiss, Modifier.weight(1f))
                Makro("KH", s.kohlenhydrate, a.kh, f.makro.kohlenhydrate, Modifier.weight(1f))
                Makro("Fett", s.fett, a.fett, f.makro.fett, Modifier.weight(1f))
            }
        }
        ZuckerSage(t.zucker)
        if (ziel == null && inszeniert) NebenWeg("TAGESZIEL FESTLEGEN ▸", "Tagesziel festlegen", Modifier.fillMaxWidth(), onZiel)
    }
}

/**
 * Die Leiste: [anteil] gefüllt, mit [grenzen] (Eiweiß→KH, KH→Fett) in den drei Nährwertfarben mit Glanz oben,
 * sonst in Gold ([glut]). Rahmen in gedämpftem Gold mit kleinen Endkappen.
 */
@Composable
private fun Lebensleiste(anteil: Float, grenzen: Pair<Float, Float>?, glut: Color, hoehe: Dp) {
    val f = FoodyTheme.farben
    val makro = f.makro
    Box(
        Modifier.fillMaxWidth().height(hoehe).background(FoodyTheme.werte.glas)
            .border(1.dp, if (grenzen != null) glut.copy(alpha = 0.55f) else f.lichtkante)
            .drawBehind {
                val rand = 1.dp.toPx()
                val breite = (size.width - 2 * rand) * anteil.coerceIn(0f, 1f)
                val h = size.height - 2 * rand
                if (grenzen == null) {
                    drawRect(Brush.horizontalGradient(listOf(lerp(glut, Color.Black, 0.45f), glut)), Offset(rand, rand), Size(breite, h))
                    return@drawBehind
                }
                listOf(
                    Triple(0f, grenzen.first, makro.eiweiss),
                    Triple(grenzen.first, grenzen.second, makro.kohlenhydrate),
                    Triple(grenzen.second, 1f, makro.fett),
                ).forEach { (von, bis, farbe) ->
                    val x = rand + breite * von
                    val w = breite * (bis - von)
                    if (w > 0f) {
                        val glanz = Brush.verticalGradient(listOf(lerp(farbe, Color.White, 0.25f), farbe, lerp(farbe, Color.Black, 0.35f)), rand, rand + h)
                        drawRect(glanz, Offset(x, rand), Size(w, h))
                    }
                }
                // Endkappen wie an einer Leiste im Spiel
                val kappe = 3.dp.toPx()
                drawRect(glut.copy(alpha = 0.8f), Offset(-kappe, -rand), Size(kappe, size.height + 2 * rand))
                drawRect(glut.copy(alpha = 0.8f), Offset(size.width, -rand), Size(kappe, size.height + 2 * rand))
            },
    )
}

/**
 * Zucker als eigene, ganze Zeile unter den Makros: „Zucker · Richtwert 50 g“ und die Gramm (Immersiv in Honig wie
 * KH), darüber „64 g · darüber“ in Glutrot; darunter der gestreifte Balken bis zum Richtwert.
 */
@Composable
internal fun ZuckerSage(z: Zuckerstand) {
    val f = FoodyTheme.farben
    ZuckerInfo(z, Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Zucker · Richtwert ${z.richtwert} g", Modifier.weight(1f), style = Sage.text(SageText.KLEIN), color = f.nebentext)
            Text(
                if (z.ueber) "${z.zahl} g · darüber" else "${z.zahl} g",
                style = Sage.text(SageText.KLEIN),
                color = when {
                    z.ueber -> FoodyTheme.stil.warnung
                    FoodyTheme.stil.inszeniert -> f.makro.kohlenhydrate
                    else -> f.text
                },
            )
        }
        ZuckerBalken(z, FoodyTheme.werte.glas, hoehe = 4.dp)
    }
}

@Composable
private fun Makro(name: String, gramm: Int, anteil: Float, farbe: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row {
            Text(name, Modifier.weight(1f), style = Sage.text(SageText.KLEIN), color = FoodyTheme.farben.nebentext)
            Text("$gramm g", style = Sage.text(SageText.KLEIN), color = if (FoodyTheme.stil.inszeniert) farbe else FoodyTheme.farben.text)
        }
        Box(
            Modifier.fillMaxWidth().height(4.dp).background(FoodyTheme.werte.glas).drawBehind {
                drawRect(farbe, size = Size(size.width * anteil.coerceIn(0f, 1f), size.height))
            },
        )
    }
}

/**
 * Menü „Was tun?“: ein Eintrag ist gewählt, der Hauptknopf darunter führt ihn aus. Darunter die Nebenwege: das Rezept
 * der nächsten Mahlzeit und, nur in Ruhig, „SCANNEN“ und (mit Modell, [foto]) „FOTO“, die gleich Scanner bzw.
 * Kamera starten. In Immersiv gehören Scannen und Foto zu „Mahl eintragen“ (Wunsch 2026-11-24). Ohne [sofort] (links
 * auf dem Tablet, wo Eintragen rechts steht) fehlen Scannen und Foto.
 */
@Composable
private fun WasTun(menue: List<SageEintrag>, foto: Boolean, aktionen: HeuteAktionen, sofort: Boolean = true) {
    val f = FoodyTheme.farben
    val glut = FoodyTheme.stil.zier
    var gewaehlt by rememberSaveable { mutableIntStateOf(0) }
    // Geplante Mahlzeit, zu der gerade „Gegessen?“ gefragt wird; übersteht Drehen
    var frage by rememberSaveable { mutableStateOf<String?>(null) }
    val aktiv = menue.getOrNull(gewaehlt) ?: menue.first()
    Column(Modifier.selectableGroup().drawBehind { drawLine(f.lichtkante, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }) {
        menue.forEachIndexed { i, e ->
            val an = e == aktiv
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp)
                    .then(if (an) Modifier.background(Brush.horizontalGradient(listOf(glut.copy(alpha = 0.18f), Color.Transparent))) else Modifier)
                    .selectable(an, role = Role.RadioButton) { gewaehlt = i }
                    .semantics(mergeDescendants = true) { contentDescription = "${e.beschreibung}. ${e.zeile}" }
                    .drawBehind { drawLine(f.balkenSpur, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(9.dp).rotate(45f).background(if (an) glut else Color.Transparent).border(1.5.dp, glut))
                }
                Spacer(Modifier.size(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(e.titel, style = Sage.titel(SageTitel.ZEILE, 0.06f), color = if (an) sageHell() else f.nebentext)
                    Text(e.zeile, style = Sage.text(SageText.ZEILE), color = f.nebentext)
                }
            }
        }
    }
    val ausfuehren = {
        when (aktiv.ziel) {
            SageZiel.KOCHEN -> aktionen.onKochen(requireNotNull(aktiv.rezeptId), aktiv.portionen)
            SageZiel.GEGESSEN -> frage = aktiv.vorschlag?.planEintragId
            SageZiel.REZEPT -> aktionen.onRezept(requireNotNull(aktiv.rezeptId))
            SageZiel.EINTRAGEN -> aktionen.onEintragen(aktiv.mahlzeit)
            SageZiel.CHRONIK -> aktionen.onAlleEintraege()
            SageZiel.EINKAUF -> aktionen.onEinkauf(requireNotNull(aktiv.listeId))
        }
    }
    SageHauptknopf(aktiv.aktion, aktiv.beschreibung, ausfuehren)
    val naechstes = menue.firstOrNull { it.ziel == SageZiel.KOCHEN }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        naechstes?.let { n -> NebenWeg("REZEPT ANSEHEN", "Rezept ansehen", Modifier.weight(1f)) { aktionen.onRezept(requireNotNull(n.rezeptId)) } }
        if (sofort && !FoodyTheme.stil.inszeniert) {
            NebenWeg("SCANNEN", "Scannen", Modifier.weight(1f)) { aktionen.onSofort(SofortStart.SCANNEN) }
            if (foto) NebenWeg("FOTO", "Foto", Modifier.weight(1f)) { aktionen.onSofort(SofortStart.FOTO) }
        }
    }
    frage?.let { id -> menue.firstOrNull { it.vorschlag?.planEintragId == id } }?.let { e ->
        GegessenFrage(requireNotNull(e.mahlzeit), requireNotNull(e.vorschlag), aktionen) { frage = null }
    }
}

@Composable
private fun NebenWeg(text: String, beschreibung: String, modifier: Modifier, onKlick: () -> Unit) {
    val f = FoodyTheme.farben
    Box(
        modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onKlick)
            .semantics(mergeDescendants = true) { contentDescription = beschreibung }
            .drawBehind { drawLine(f.lichtkante, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = Sage.titel(SageTitel.MARKE, 0.14f), color = f.nebentext, textAlign = TextAlign.Center)
    }
}

private const val ENTWURF_BREITE = 390f
private const val ENTWURF_HOEHE = 318f
