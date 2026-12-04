package de.foody.feature.heute.stil

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.foody.core.data.heute.GeplanteMahlzeit
import de.foody.core.data.heute.OffenerEinkauf
import de.foody.core.data.wochentagKurz
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.animationenErlaubt
import de.foody.core.designsystem.komponenten.FoodyFrage
import de.foody.core.designsystem.komponenten.LeererZustandFlaeche
import de.foody.core.designsystem.komponenten.SyncStatus
import de.foody.core.designsystem.komponenten.ZuckerInfo
import de.foody.core.designsystem.komponenten.Zuckerstand
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.core.designsystem.komponenten.ganzzahlDeutsch
import de.foody.core.designsystem.komponenten.kcalStand
import de.foody.core.designsystem.komponenten.kcalText
import de.foody.core.designsystem.komponenten.kcalZahl
import de.foody.core.designsystem.komponenten.makroSatz
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.grauen.Grauen
import de.foody.core.designsystem.stil.grauen.GrauenKnopf
import de.foody.core.designsystem.stil.grauen.GrauenMaschine
import de.foody.core.designsystem.stil.grauen.GrauenNotizknopf
import de.foody.core.designsystem.stil.grauen.GrauenText
import de.foody.core.designsystem.stil.grauen.GrauenTitel
import de.foody.core.designsystem.stil.grauen.TRENNER_HOEHE
import de.foody.core.designsystem.stil.grauen.grauenFraktur
import de.foody.core.designsystem.stil.grauen.grauenFrakturTitel
import de.foody.core.designsystem.stil.grauen.trennerMitAuge
import de.foody.core.designsystem.stil.svgPfad
import de.foody.core.designsystem.stil.szenenWort
import de.foody.core.designsystem.token.FoodyBreiten
import de.foody.domain.Mahlzeit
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
import de.foody.feature.heute.MahlzeitAbschnitt
import de.foody.feature.heute.TagebuchHeute
import de.foody.feature.heute.meta
import de.foody.feature.heute.rezeptLink
import de.foody.feature.heute.uhrzeitText
import java.time.LocalDate
import java.util.Locale
import java.time.format.TextStyle as Wochentagform

/**
 * „Heute“ des Kosmischen Grauens in Immersiv (Entwurf `U-Heute`): „Das Auge“ blickt auf den Tag – der Ring um die
 * Iris füllt sich mit den kcal gegen das Ziel, darunter ein Satz dazu. Dann das Ritual (die nächste Mahlzeit) und
 * das Protokoll „Was bisher dargebracht wurde“ mit den Einträgen je Mahlzeit. Zustand und Aktionen wie in der
 * normalen Ansicht; Schweben und Blinzeln ruhen, wenn Animationen aus sind. TalkBack hört die normalen Begriffe.
 * So in beiden Gesichtern (ADR 0022); das Necronomicon zeichnet das Auge mit der Feder und hat keine Fangarme.
 */
@Composable
internal fun HeuteGrauen(zustand: HeuteZustand?, aktionen: HeuteAktionen, modifier: Modifier = Modifier, tag: HeuteTag? = null) {
    val uebergang = rememberAugenUebergang()
    // Lage der Seite im Fenster, für die Ebene des Übergangs (gelesen erst beim Zeichnen)
    val wurzel = remember { mutableStateOf(Offset.Zero) }
    Box(modifier.fillMaxSize().onGloballyPositioned { wurzel.value = it.positionInRoot() }) {
        // Die Fangarme aus der Tiefe nur in Ominös; das Necronomicon hat seine Ranke im Wasserzeichen
        if (!FoodyTheme.stil.grauenBuch) Tiefe(Modifier.matchParentSize())
        val innen = PaddingValues(start = 22.dp, end = 10.dp, top = 14.dp)
        val szene: @Composable ColumnScope.(HeuteZustand) -> Unit = { z ->
            if (z.datenbankLeer) DatenbankLeerHinweis(aktionen.onEinstellungen)
            DasAuge(z.tagebuch, uebergang, { uebergang.oeffnen(aktionen.onAlleEintraege) }, aktionen.onEinstellungen)
            Ritual(z, aktionen)
        }
        if (tag != null) {
            // Tablet: links Kopf, Auge und Ritual, rechts was bisher dargebracht wurde und die Expeditionsliste
            HeuteZweiSpalten(
                innen = innen,
                links = { m ->
                    Column(m, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Kopf(zustand)
                        if (zustand == null) return@Column
                        Column(Modifier.padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { szene(zustand) }
                    }
                },
                rechts = { m ->
                    Column(m.padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        TagSpaltenTitel(FoodyStil.GRAUEN, "Was bisher dargebracht wurde")
                        HeuteTagListe(tag, zustand?.tagebuch, aktionen)
                        zustand?.einkauf?.let { Expeditionsliste(it, aktionen) }
                    }
                },
            )
        } else {
            HeuteRahmen(innen = innen) { rahmen ->
                Column(rahmen, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Kopf(zustand)
                    if (zustand == null) return@Column
                    Column(Modifier.padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        szene(zustand)
                        Protokoll(zustand.tagebuch, aktionen)
                        zustand.einkauf?.let { Expeditionsliste(it, aktionen) }
                    }
                }
            }
        }
        if (zustand != null) {
            val t = zustand.tagebuch
            AugenBlickEbene(
                uebergang, zielAnteil(t.summe.kcal, t.ziel?.takeIf { it > 0 }), FoodyTheme.stil.zier, { wurzel.value }, Modifier.matchParentSize(),
                feder = FoodyTheme.stil.grauenBuch,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Kopf(zustand: HeuteZustand?) {
    val f = FoodyTheme.farben
    // Necronomicon wie im Entwurf: „Heute“ in Fraktur, darüber das Buch, aus dem die Seite stammt
    val buch = FoodyTheme.stil.grauenBuch
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (buch) Text("Liber I · Vom Tage", style = Grauen.titel(GrauenTitel.ETIKETT, 0.08f), color = f.nebentext)
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Titel und Datum in einer Zeile wie im Entwurf; bei großer Schrift rückt das Datum unter den Titel
            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    if (buch) "Heute" else "Das Auge",
                    Modifier.align(Alignment.CenterVertically).semantics {
                        heading()
                        contentDescription = "Heute"
                    },
                    style = if (buch) grauenFrakturTitel(38f) else Grauen.titel(GrauenTitel.ZIFFER, 0.02f), color = f.text, maxLines = 1,
                )
                zustand?.datum?.let {
                    Text(
                        grauenDatum(it),
                        Modifier.align(Alignment.CenterVertically).padding(start = 8.dp),
                        style = Grauen.maschine(GrauenMaschine.KLEIN),
                        color = f.nebentext,
                    )
                }
            }
        }
        zustand?.sync?.let { SyncStatus(it) }
    }
}

/** „Sa · 24. Oktober“ wie im Entwurf: Wochentag kurz ohne Punkt, Tag und Monat. */
internal fun grauenDatum(d: LocalDate): String =
    wochentagKurz(d) + " · ${d.dayOfMonth}. " +
        d.month.getDisplayName(Wochentagform.FULL, Locale.GERMAN)

/** Satz unter dem Auge: was es gesehen hat, gegen das Ziel. Ohne Ziel nur die Summe. */
internal fun augenSatz(kcal: Int, ziel: Int?, vollstaendig: Boolean = true): String = when {
    ziel == null -> "Es hat ${kcalText(kcal, vollstaendig)} gesehen."
    kcal > ziel -> "Es hat ${kcalStand(kcal, ziel, vollstaendig)} gesehen. Mehr, als es wollte."
    else -> "Es hat ${kcalStand(kcal, ziel, vollstaendig)} gesehen."
}

/** Zucker als Satz unter dem Auge: „Vom Süßen 32 von 50 g.“, darüber „– mehr, als gut ist.“ */
internal fun grauenZucker(z: Zuckerstand): String =
    "Vom Süßen ${if (z.vollstaendig) "" else "mindestens "}${ganzzahlDeutsch(z.gramm)} von ${ganzzahlDeutsch(z.richtwert)} g" +
        if (z.ueber) " – mehr, als gut ist." else "."

/**
 * Das Auge mit dem Ring (Anteil am Ziel) und der Satz darunter, die Nährwerte in ihren Farben; TalkBack hört einen
 * nüchternen Satz. Antippen öffnet das Energietagebuch ([onTagebuch], mit dem Blick aus [uebergang]); ohne Ziel steht
 * darunter „Tagesziel festlegen ▸“ ([onZiel]). Während des Blicks zeichnet die Ebene das Auge, hier ruht es unsichtbar.
 */
@Composable
private fun DasAuge(t: TagebuchHeute, uebergang: AugenUebergang, onTagebuch: () -> Unit, onZiel: () -> Unit) {
    val f = FoodyTheme.farben
    val glut = FoodyTheme.stil.zier
    val s = t.summe
    val ziel = t.ziel?.takeIf { it > 0 }
    val anteil = zielAnteil(s.kcal, ziel)
    val vorlesen = kcalStand(s.kcal, ziel, s.vollstaendig) +
        (if (ziel != null && s.kcal > ziel) ", über Ziel" else "") +
        ": " + makroSatz(s.eiweiss, s.kohlenhydrate, s.fett)
    Column(
        Modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = vorlesen
            role = Role.Button
            onClick("Energietagebuch öffnen") {
                onTagebuch()
                true
            }
        }.clickable(onClick = onTagebuch),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Auge(
            anteil, glut, FoodyTheme.stil.grauenBuch,
            Modifier.widthIn(max = 300.dp).fillMaxWidth().aspectRatio(AUGE_BREITE / AUGE_HOEHE)
                .onGloballyPositioned(uebergang::merken)
                .graphicsLayer { alpha = if (uebergang.blick.value > 0f) 0f else 1f },
        )
        val satz = augenSatz(s.kcal, ziel, s.vollstaendig)
        val zahl = kcalZahl(s.kcal, s.vollstaendig)
        Text(
            buildAnnotatedString {
                val i = satz.indexOf(zahl)
                append(satz.substring(0, i))
                withStyle(SpanStyle(fontStyle = FontStyle.Normal, fontSize = 22.sp, color = glut)) { append(zahl) }
                append(satz.substring(i + zahl.length))
            },
            style = Grauen.text(GrauenText.GROSS, kursiv = true), color = f.text, textAlign = TextAlign.Center,
        )
        Text(
            buildAnnotatedString {
                listOf(
                    Triple("Eiweiß", s.eiweiss, f.makro.eiweiss),
                    Triple("Kohlenhydrate", s.kohlenhydrate, f.makro.kohlenhydrate),
                    Triple("Fett", s.fett, f.makro.fett),
                ).forEachIndexed { i, (name, gramm, farbe) ->
                    if (i > 0) append(" · ")
                    append("$name ")
                    withStyle(SpanStyle(color = farbe)) { append("$gramm g") }
                }
            },
            style = Grauen.text(GrauenText.ZEILE), color = f.nebentext, textAlign = TextAlign.Center,
        )
    }
    ZuckerGrauen(t.zucker)
    if (ziel == null) Verweis("Tagesziel festlegen ›", "Tagesziel festlegen", onKlick = onZiel)
}

/**
 * Zucker als eigener Satz unter dem Auge ([grauenZucker]), die Zahl in der Farbe der Kohlenhydrate, darunter ein
 * dünner Faden bis zum Richtwert; darüber Satz und Faden in der Warnfarbe (Necronomicon Blut).
 */
@Composable
internal fun ZuckerGrauen(z: Zuckerstand) {
    val f = FoodyTheme.farben
    val warnung = FoodyTheme.stil.warnung
    val satz = grauenZucker(z)
    val zahl = ganzzahlDeutsch(z.gramm)
    ZuckerInfo(z, Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            buildAnnotatedString {
                val i = satz.indexOf(zahl)
                append(satz.substring(0, i))
                withStyle(SpanStyle(fontStyle = FontStyle.Normal, color = if (z.ueber) warnung else f.makro.kohlenhydrate)) { append(zahl) }
                append(satz.substring(i + zahl.length))
            },
            style = Grauen.text(GrauenText.BETONT, kursiv = true), color = if (z.ueber) warnung else f.text, textAlign = TextAlign.Center,
        )
        Box(
            Modifier.fillMaxWidth(0.7f).height(2.dp).background(f.text.copy(alpha = if (FoodyTheme.stil.grauenBuch) 0.22f else 0.15f)).drawBehind {
                drawRect(if (z.ueber) warnung else f.makro.kohlenhydrate, size = Size(size.width * z.anteil, size.height))
            },
        )
    }
}

/**
 * Das Auge als Zeichnung im Maß des Entwurfs (300 × 170): Schein, Lid mit Adern, Iris, Ring mit dem Anteil in der
 * Glut, Pupille als Schlitz, Glanzpunkt. Es schwebt langsam und blinzelt selten.
 */
@Composable
private fun Auge(anteil: Float?, glut: Color, feder: Boolean, modifier: Modifier) {
    val bewegt = animationenErlaubt()
    val zeit = rememberInfiniteTransition(label = "Auge")
    val schweben by if (bewegt) {
        zeit.animateFloat(0f, 1f, infiniteRepeatable(tween(3000), RepeatMode.Reverse), label = "Schweben")
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val lid by if (bewegt) {
        zeit.animateFloat(
            1f, 1f,
            infiniteRepeatable(
                keyframes {
                    durationMillis = 7000
                    1f at 6440
                    0.08f at 6650
                    1f at 6860
                },
            ),
            label = "Blinzeln",
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }
    val pfade = remember { AugenPfade() }
    // Das Schweben verschiebt nur die Ebene, ohne neu zu zeichnen. Neu gezeichnet wird nur, solange das Lid sich bewegt
    // (Blinzeln, gut 0,4 s alle 7 s).
    Spacer(
        modifier.graphicsLayer { translationY = -4.dp.toPx() * schweben }.drawBehind {
            scale(size.width / AUGE_BREITE, Offset.Zero) { augeMalen(pfade, anteil, glut, lid, feder = feder) }
        },
    )
}

/** Pfade aus dem SVG des Entwurfs (Maß 300 × 170 für das Auge, 390 breit für die Tiefe). */
internal class AugenPfade {
    val lid: Path = svgPfad("M10 85C60 15 240 15 290 85 240 155 60 155 10 85z")
    val adern: Path = svgPfad("M40 70c30 4 50 10 70 14M260 70c-30 4-50 10-70 14M60 110c24-6 40-10 56-12M240 110c-24-6-40-10-56-12")
}

/** Fangarme aus der Tiefe an beiden Rändern unten und ein paar glimmende Punkte; reine Zierde. */
@Composable
private fun Tiefe(modifier: Modifier) {
    val glut = FoodyTheme.stil.zier
    val arme = remember {
        listOf(
            svgPfad(
                "M0 600c40 6 66 40 60 82-4 30-28 46-48 38-14-6-12-24 2-24 10 0 12 12 4 14 12-4 14-20 0-24" +
                    "-20-6-36 18-22 40 18 26 64 10 70-34 8-50-26-90-66-92z",
            ),
            svgPfad(
                "M390 560c-44 4-74 44-66 90 6 34 34 52 56 40 16-8 12-28-4-26-10 2-10 14-2 16-12-2-12-20 4-24" +
                    " 22-4 36 24 18 46-22 26-68 4-70-46-2-56 38-92 64-96z",
            ),
        )
    }
    Canvas(modifier.clearAndSetSemantics { }) {
        val s = size.width / 390f
        // Die Arme sitzen im Entwurf zwischen 560 und 720 von 844; hier am unteren Rand
        translate(0f, size.height - 760f * s) {
            scale(s, Offset.Zero) {
                arme.forEach { drawPath(it, Color(0xFF0F1A16)) }
                drawCircle(glut.copy(alpha = 0.35f), 2f, Offset(40f, 660f))
                drawCircle(glut.copy(alpha = 0.35f), 2.5f, Offset(352f, 628f))
                drawCircle(glut.copy(alpha = 0.35f), 1.6f, Offset(368f, 700f))
            }
        }
    }
}

/** Überschrift über dem Ritual je nach Mahlzeit; „· morgen“, wenn es erst morgen ansteht. */
internal fun ritualName(slot: String, morgen: Boolean): String {
    val name = when (Mahlzeit.ausText(slot)) {
        Mahlzeit.FRUEHSTUECK -> "Das Ritual des Morgens"
        Mahlzeit.MITTAGESSEN -> "Das Ritual des Mittags"
        Mahlzeit.SNACK -> "Das kleine Ritual"
        Mahlzeit.ABENDESSEN -> "Das Ritual des Abends"
        null -> slot
    }
    return if (morgen) "$name · morgen" else name
}

/** Die nächste geplante Mahlzeit als Tafel mit doppeltem Rahmen; ohne Plan die Eingebung des Tages. */
@Composable
private fun Ritual(zustand: HeuteZustand, aktionen: HeuteAktionen) {
    val n = zustand.naechste
    val r = zustand.inspiration
    when {
        n != null -> {
            val m = n.mahlzeit
            Tafel(
                ueber = ritualName(m.slot, n.morgen),
                titel = m.titel,
                zeile = meta(m.portionen, m.kcalJePortion, m.zeitMinuten),
                onTitel = { aktionen.onRezept(m.rezeptId) },
                knopf = "Das Ritual beginnen",
                knopfBeschreibung = "Kochen",
                onKnopf = { aktionen.onKochen(m.rezeptId, m.portionen) },
            )
        }
        r != null -> Tafel(
            ueber = "Eine Eingebung",
            titel = r.titel,
            zeile = meta(null, r.kcalJePortion, r.zeitMinuten),
            onTitel = { aktionen.onRezept(r.id) },
            knopf = "Das Buch aufschlagen",
            knopfBeschreibung = "Rezept ansehen",
            onKnopf = { aktionen.onRezept(r.id) },
        )
    }
}

@Composable
private fun Tafel(ueber: String, titel: String, zeile: String, onTitel: () -> Unit, knopf: String, knopfBeschreibung: String, onKnopf: () -> Unit) {
    val f = FoodyTheme.farben
    val glut = FoodyTheme.stil.zier
    // Ohne Kasten: oben und unten ein Trenner mit Auge (Plan „Zwei Gesichter“, Schritt 3)
    val linie = glut.copy(alpha = 0.55f)
    val rahmen = Modifier.drawBehind {
        trennerMitAuge(linie, TRENNER_HOEHE.toPx() / 2f)
        trennerMitAuge(linie, size.height - TRENNER_HOEHE.toPx() / 2f)
    }.padding(vertical = TRENNER_HOEHE)
    Box(Modifier.fillMaxWidth().then(rahmen)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(ueber, style = Grauen.titel(GrauenTitel.ZEILE, 0.06f), color = glut)
            Text(
                grauenFraktur("$titel ›", glut, 25f),
                Modifier.rezeptLink(titel, onTitel).padding(vertical = 4.dp),
                style = Grauen.name(GrauenTitel.GROSS), color = f.text,
            )
            if (zeile.isNotEmpty()) Text(zeile, style = Grauen.maschine(GrauenMaschine.TEXT), color = f.nebentext)
            GrauenKnopf(knopf, onKnopf, Modifier.fillMaxWidth().padding(top = 6.dp), beschreibung = knopfBeschreibung)
        }
    }
}

/** Kurzname in der Spalte links im Protokoll (wo der Entwurf die Uhrzeit tippt). */
internal fun Mahlzeit.protokollKurz(): String = when (this) {
    Mahlzeit.FRUEHSTUECK -> "Früh"
    Mahlzeit.MITTAGESSEN -> "Mittag"
    Mahlzeit.SNACK -> "Zw."
    Mahlzeit.ABENDESSEN -> "Abend"
}

/** „Die Zwischenmahlzeit fehlt noch …“ für eine Mahlzeit ohne Eintrag. */
internal fun Mahlzeit.fehltNoch(): String = when (this) {
    Mahlzeit.FRUEHSTUECK -> "Das Frühstück fehlt noch …"
    Mahlzeit.MITTAGESSEN -> "Das Mittagessen fehlt noch …"
    Mahlzeit.SNACK -> "Die Zwischenmahlzeit fehlt noch …"
    Mahlzeit.ABENDESSEN -> "Das Abendessen fehlt noch …"
}

/** „Was bisher dargebracht wurde“: Einträge je Mahlzeit in Schreibmaschine, Geplantes mit „Gegessen?“, Leeres mit „+ notieren“. */
@Composable
private fun Protokoll(t: TagebuchHeute, aktionen: HeuteAktionen) {
    // Geplante Mahlzeit, zu der gerade „Gegessen?“ gefragt wird; übersteht Drehen
    var frage by rememberSaveable { mutableStateOf<String?>(null) }
    Column {
        Verweis("Was bisher dargebracht wurde" + " ›", "Tagebuch, alle Einträge", groesse = 19f, onKlick = aktionen.onAlleEintraege)
        t.mahlzeiten.forEach { a -> Abschnitt(a, aktionen) { frage = it } }
    }
    val offen = t.mahlzeiten.flatMap { a -> a.vorschlaege.map { a.mahlzeit to it } }.firstOrNull { it.second.planEintragId == frage }
    offen?.let { (mahlzeit, v) -> GegessenFrage(mahlzeit, v, aktionen) { frage = null } }
}

@Composable
private fun Abschnitt(a: MahlzeitAbschnitt, aktionen: HeuteAktionen, onFrage: (String) -> Unit) {
    val name = a.mahlzeit.anzeigename()
    a.eintraege.forEachIndexed { i, e ->
        val zeit = e.uhrzeit?.let(::uhrzeitText)
        val beschreibung = "$name: ${e.name}${zeit?.let { ", um $it" }.orEmpty()}, ${kcalText(e.kcal, e.vollstaendig)}"
        Zeile(if (i == 0) a.mahlzeit.protokollKurz() else "", beschreibung = beschreibung) {
            zeit?.let { Text(it, style = Grauen.maschine(GrauenMaschine.ZEILE), color = FoodyTheme.farben.nebentext) }
            Text(e.name, Modifier.weight(1f), style = Grauen.maschine(GrauenMaschine.ZEILE), color = FoodyTheme.farben.text)
            Text(kcalText(e.kcal, e.vollstaendig).removeSuffix(" kcal"), style = Grauen.maschine(GrauenMaschine.ZEILE), color = FoodyTheme.farben.text)
        }
    }
    a.vorschlaege.forEach { v -> Vorgesehen(a.mahlzeit, v, onFrage) }
    if (a.eintraege.isEmpty() && a.vorschlaege.isEmpty()) {
        Zeile(a.mahlzeit.protokollKurz(), beschreibung = null, linie = false) {
            Text(a.mahlzeit.fehltNoch(), Modifier.weight(1f), style = Grauen.text(GrauenText.BETONT, kursiv = true), color = FoodyTheme.farben.nebentext)
            GrauenNotizknopf("+ notieren", { aktionen.onEintragen(a.mahlzeit) }, beschreibung = "$name eintragen")
        }
    }
}

@Composable
private fun Vorgesehen(mahlzeit: Mahlzeit, v: GeplanteMahlzeit, onFrage: (String) -> Unit) {
    Zeile(mahlzeit.protokollKurz(), beschreibung = null, linie = false) {
        val satz = "„${v.titel}“ ist vorgesehen …"
        Text(satz, Modifier.weight(1f), style = Grauen.text(GrauenText.BETONT, kursiv = true), color = FoodyTheme.farben.nebentext)
        GrauenNotizknopf("Gegessen?", { onFrage(v.planEintragId) }, beschreibung = "${mahlzeit.anzeigename()} ${v.titel}: gegessen?")
    }
}

@Composable
private fun Zeile(kurz: String, beschreibung: String?, linie: Boolean = true, inhalt: @Composable RowScope.() -> Unit) {
    val f = FoodyTheme.farben
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp)
            .then(if (beschreibung != null) Modifier.clearAndSetSemantics { contentDescription = beschreibung } else Modifier)
            .then(
                if (linie) {
                    Modifier.drawBehind { drawLine(f.lichtkante, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
                } else {
                    Modifier
                },
            ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(kurz, Modifier.widthIn(min = 52.dp), style = Grauen.maschine(GrauenMaschine.ZEILE), color = f.nebentext)
        inhalt()
    }
}

/** „Expeditionsliste · 9 offen ›“ öffnet den Einkauf. */
@Composable
private fun Expeditionsliste(e: OffenerEinkauf, aktionen: HeuteAktionen) {
    Verweis("Expeditionsliste · ${e.anzahl} offen ›", "Einkauf, ${e.anzahl} offen") { aktionen.onEinkauf(e.listeId) }
}

/** Unterstrichener Verweis in Buchschrift (Protokoll, Expeditionsliste). */
@Composable
private fun Verweis(text: String, beschreibung: String, groesse: Float = 17f, onKlick: () -> Unit) {
    Text(
        text,
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onKlick)
            .semantics { contentDescription = beschreibung }.padding(vertical = 10.dp),
        style = Grauen.titel(groesse, 0.04f), color = FoodyTheme.farben.text,
    )
}

/** Verlauf der Tafel in Immersiv. */

internal const val AUGE_BREITE = 300f
private const val AUGE_HOEHE = 170f
