package de.foody.feature.heute.stil

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import de.foody.core.data.heute.OffenerEinkauf
import de.foody.core.data.wochentagKurz
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.animationenErlaubt
import de.foody.core.designsystem.komponenten.LeererZustandFlaeche
import de.foody.core.designsystem.komponenten.SyncStatus
import de.foody.core.designsystem.komponenten.ZuckerInfo
import de.foody.core.designsystem.komponenten.Zuckerstand
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.core.designsystem.komponenten.ganzzahlDeutsch
import de.foody.core.designsystem.komponenten.kcalRest
import de.foody.core.designsystem.komponenten.kcalStand
import de.foody.core.designsystem.komponenten.kcalText
import de.foody.core.designsystem.komponenten.kcalZahl
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.anime.Anime
import de.foody.core.designsystem.stil.anime.AnimeKnopf
import de.foody.core.designsystem.stil.anime.AnimePille
import de.foody.core.designsystem.stil.anime.AnimeText
import de.foody.core.designsystem.stil.anime.AnimeTitel
import de.foody.core.designsystem.stil.anime.animeSchatten
import de.foody.core.designsystem.stil.anime.animeSzenenTitel
import de.foody.core.designsystem.stil.svgPfad
import de.foody.core.designsystem.stil.szenenWort
import de.foody.core.designsystem.stil.titelGroesse
import de.foody.core.designsystem.token.FoodyBreiten
import de.foody.domain.Mahlzeit
import de.foody.feature.heute.DatenbankLeerHinweis
import de.foody.feature.heute.HEUTE_INHALT
import de.foody.feature.heute.HeuteAktionen
import de.foody.feature.heute.HeuteRahmen
import de.foody.feature.heute.HeuteTag
import de.foody.feature.heute.HeuteTagListe
import de.foody.feature.heute.HeuteZustand
import de.foody.feature.heute.HeuteZweiSpalten
import de.foody.feature.heute.MahlzeitAbschnitt
import de.foody.feature.heute.TagebuchHeute
import de.foody.feature.heute.gegessenSprache
import de.foody.feature.heute.gegessenText
import de.foody.feature.heute.gericht
import de.foody.feature.heute.kcal
import de.foody.feature.heute.kcalVollstaendig
import de.foody.feature.heute.kcalZahl
import de.foody.feature.heute.rezeptLink
import java.time.LocalDate
import java.util.Locale
import kotlin.math.min

/**
 * „Heute“ des Anime-Stils in Immersiv (Entwurf `R-Heute`): schräges „HEUTE!“ mit Schatten im Akzent, Foody das
 * Reisbällchen mit Sprechblase (was heute ansteht und wie viel noch frei ist), die nächste Mahlzeit als Karte mit
 * Speedlines und hartem Schatten („LOS GEHT'S! ▶“), Energie als schräge Segmente und die gegessenen Mahlzeiten als
 * schief geklebte Zettel neben „+ Eintragen“. TalkBack hört die normalen Begriffe.
 */
@Composable
internal fun HeuteAnime(zustand: HeuteZustand?, aktionen: HeuteAktionen, modifier: Modifier = Modifier, tag: HeuteTag? = null) {
    val innen = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp)
    val abstand = Arrangement.spacedBy(14.dp)
    if (tag != null) {
        // Tablet: links die Szene bis zur Energie, rechts der Tag mit Eintragen und Quest
        return HeuteZweiSpalten(
            modifier,
            innen = innen,
            links = { m -> Column(m, verticalArrangement = abstand) { AnimeSzene(zustand, aktionen) } },
            rechts = { m ->
                Column(m, verticalArrangement = abstand) {
                    TagSpaltenTitel(FoodyStil.ANIME, szenenWort("TAGEBUCH!", "Tagebuch"))
                    HeuteTagListe(tag, zustand?.tagebuch, aktionen)
                    if (zustand == null) return@Column
                    EintragenKachel({ aktionen.onEintragen(null) }, Modifier.fillMaxWidth())
                    zustand.einkauf?.let { QuestPille(it, aktionen) }
                }
            },
        )
    }
    HeuteRahmen(modifier, innen = innen) { rahmen ->
        Column(rahmen, verticalArrangement = abstand) {
            AnimeSzene(zustand, aktionen)
            if (zustand == null) return@Column
            Zettel(zustand.tagebuch, aktionen)
            zustand.einkauf?.let { QuestPille(it, aktionen) }
        }
    }
}

/** Kopf, Reisbällchen (nur Immersiv), die nächste Mahlzeit und die Energie. */
@Composable
private fun AnimeSzene(zustand: HeuteZustand?, aktionen: HeuteAktionen) {
    Kopf(zustand)
    if (zustand == null) return
    if (zustand.datenbankLeer) DatenbankLeerHinweis(aktionen.onEinstellungen)
    // Ruhig wie im Entwurf ohne Foody das Reisbällchen
    if (FoodyTheme.stil.inszeniert) Reisbaellchen(sprechblase(zustand))
    Mahlzeitkarte(zustand, aktionen)
    Energie(zustand.tagebuch, aktionen.onAlleEintraege, aktionen.onEinstellungen)
}

/** „QUEST · 9 offen ▸“ öffnet die Einkaufsliste. */
@Composable
private fun QuestPille(e: OffenerEinkauf, aktionen: HeuteAktionen) {
    Box(
        Modifier.heightIn(min = 48.dp).clip(Anime.pille).clickable(role = Role.Button) { aktionen.onEinkauf(e.listeId) }
            .semantics { contentDescription = "Einkauf, ${e.anzahl} offen" },
        contentAlignment = Alignment.CenterStart,
    ) {
        AnimePille("QUEST · ${e.anzahl} offen ▸", grund = Anime.gelb)
    }
}

/**
 * „HEUTE!“, das Datum und das Zahnrad oben rechts. Der große Titel wächst mit der Systemschrift nur bis 130 %, wie
 * große Schrift unter Android 14. Wird es eng, schrumpft er bis auf 24 dp (bei jeder Systemschrift gleich); passt er
 * auch dann nicht neben Datum und Zahnrad, rückt das Datum unter den Titel. Abgeschnitten wird er nie.
 */
@Composable
private fun Kopf(zustand: HeuteZustand?) {
    val f = FoodyTheme.farben
    val titel = szenenWort("HEUTE!", "Heute")
    val stil = animeSzenenTitel(titelGroesse(44f))
    val kleinste = (24f / LocalDensity.current.fontScale).sp
    val messer = rememberTextMeasurer()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Layout(
            contents = listOf(
                {
                    Text(
                        titel,
                        Modifier.semantics {
                            heading()
                            contentDescription = "Heute"
                        },
                        style = stil, color = f.text, maxLines = 1, softWrap = false,
                        autoSize = TextAutoSize.StepBased(minFontSize = kleinste, maxFontSize = stil.fontSize),
                    )
                },
                { zustand?.datum?.let { AnimePille(animeDatum(it), Modifier.rotate(4f), grund = Anime.gelb) } },
            ),
            Modifier.fillMaxWidth(),
        ) { (titelTeil, pillenTeil), c ->
            val abstand = 8.dp.roundToPx()
            val frei = Constraints(maxWidth = c.maxWidth, maxHeight = c.maxHeight)
            val pille = pillenTeil.firstOrNull()?.measure(frei)
            val nebenKnopf = c.maxWidth
            val nebenPille = nebenKnopf - (pille?.let { it.width + abstand } ?: 0)
            val mindestens = messer.measure(
                titel, stil.copy(fontSize = kleinste), softWrap = false, maxLines = 1, layoutDirection = layoutDirection, density = this,
            ).size.width
            val darunter = pille != null && mindestens > nebenPille
            val t = titelTeil.first().measure(Constraints.fixedWidth((if (darunter) nebenKnopf else nebenPille).coerceAtLeast(0)))
            val zeile = maxOf(t.height, if (darunter) 0 else pille?.height ?: 0)
            val luecke = 6.dp.roundToPx()
            val mitte = Alignment.CenterVertically
            layout(c.maxWidth, zeile + if (darunter) luecke + pille.height else 0) {
                t.placeRelative(0, mitte.align(t.height, zeile))
                pille?.let { p ->
                    if (darunter) p.placeRelative(0, zeile + luecke) else p.placeRelative(nebenPille + abstand, mitte.align(p.height, zeile))
                }
            }
        }
        zustand?.sync?.let { SyncStatus(it) }
    }
}

/** „Sa · 24.10.“ für das gelbe Abzeichen. */
internal fun animeDatum(d: LocalDate): String =
    wochentagKurz(d) + " · ${d.dayOfMonth}.${d.monthValue}."

/** Kurzname eines Gerichts für die Sprechblase: „Ofengemüse mit Feta …“ → „Ofengemüse“. */
internal fun kurzname(titel: String): String = titel.substringBefore(" mit ").substringBefore(" und ").substringBefore(",").trim()

/** Was Foody in der Sprechblase sagt: was ansteht und wie viel noch frei ist. */
internal fun sprechblase(z: HeuteZustand): String {
    val s = z.tagebuch.summe.kcal
    val voll = z.tagebuch.summe.vollstaendig
    val ziel = z.tagebuch.ziel?.takeIf { it > 0 }
    val n = z.naechste
    val gericht = n?.let {
        val wann = when (Mahlzeit.ausText(it.mahlzeit.slot)) {
            Mahlzeit.FRUEHSTUECK -> if (it.morgen) "Morgen früh" else "Zum Frühstück"
            Mahlzeit.MITTAGESSEN -> if (it.morgen) "Morgen Mittag" else "Heute Mittag"
            Mahlzeit.ABENDESSEN -> if (it.morgen) "Morgen Abend" else "Heute Abend"
            Mahlzeit.SNACK, null -> if (it.morgen) "Morgen" else "Gleich"
        }
        "$wann gibt's ${kurzname(it.mahlzeit.titel)}!"
    } ?: z.inspiration?.let { "Noch nichts geplant – wie wär's mit ${kurzname(it.titel)}?" } ?: "Noch nichts geplant – trag ein, was du isst!"
    val bilanz = when {
        ziel == null -> "Schon ${kcalZahl(s, voll)} kcal heute!"
        s > ziel -> "Heute war's schon reichlich – morgen geht's weiter!"
        else -> {
            val frei = ziel - s
            val passt = n?.takeIf { !it.morgen }?.mahlzeit?.kcalJePortion?.let { it <= frei } == true
            "Noch ${kcalRest(frei, voll)} kcal frei" + if (passt) " – das passt perfekt." else "."
        }
    }
    return "$gericht $bilanz"
}

/**
 * Foody das Reisbällchen und die Sprechblase daneben. Es blinzelt in jedem [REISBAELLCHEN_TAKT] einmal einfach und
 * einmal doppelt; ohne Animationen (Systemeinstellung) hat es die Augen offen.
 */
@Composable
private fun Reisbaellchen(text: String) {
    val f = FoodyTheme.farben
    val akzent = FoodyTheme.stil.zier
    val bewegt = animationenErlaubt()
    val zeit = rememberInfiniteTransition(label = "Reisbällchen")
    val augen by if (bewegt) {
        zeit.animateFloat(
            1f, 1f,
            infiniteRepeatable(
                keyframes {
                    durationMillis = REISBAELLCHEN_TAKT
                    1f at 2400
                    0.1f at 2480
                    1f at 2600
                    1f at 5400
                    0.1f at 5480
                    1f at 5600
                    0.1f at 5700
                    1f at 5820
                },
            ),
            label = "Blinzeln",
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }
    val pfade = remember {
        val p = ::svgPfad
        Triple(
            p("M46 8C56 8 84 58 84 70c0 10-8 14-38 14S8 80 8 70C8 58 36 8 46 8z"),
            p("M41 57q5 5 10 0"),
            p("M80 14l2 6 6 2-6 2-2 6-2-6-6-2 6-2z"),
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Canvas(Modifier.size(92.dp).clearAndSetSemantics { }) {
            val s = size.width / 92f
            scale(s, Offset.Zero) {
                val (koerper, mund, stern) = pfade
                drawPath(koerper, Color.White)
                clipRect(24f, 64f, 68f, 84f) { drawPath(koerper, f.text) }
                drawPath(koerper, f.text, style = Stroke(3f, join = StrokeJoin.Round))
                listOf(35f, 57f).forEach { x ->
                    drawOval(f.text, Offset(x - 5f, 48f - 7f * augen), Size(10f, 14f * augen))
                    if (augen > 0.6f) drawCircle(Color.White, 2f, Offset(x + 1.5f, 45.5f))
                }
                listOf(25f, 67f).forEach { x -> drawOval(akzent.copy(alpha = 0.7f), Offset(x - 5f, 55f), Size(10f, 6f)) }
                drawPath(mund, f.text, style = Stroke(2.5f, cap = StrokeCap.Round))
                drawPath(stern, Anime.gelb)
                drawPath(stern, f.text, style = Stroke(1.5f))
            }
        }
        Box(
            Modifier.weight(1f)
                .drawBehind {
                    // Spitze der Blase nach links zum Reisbällchen
                    val y = 26.dp.toPx()
                    val spitze = Path().apply {
                        moveTo(1.dp.toPx(), y)
                        lineTo(-12.dp.toPx(), y + 9.dp.toPx())
                        lineTo(1.dp.toPx(), y + 18.dp.toPx())
                        close()
                    }
                    drawPath(spitze, f.text)
                }
                .background(Color.White, RoundedCornerShape(22.dp)).border(2.5.dp, f.text, RoundedCornerShape(22.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(text, style = Anime.text(AnimeText.BETONT), color = f.text)
        }
    }
}

/** Ein Durchgang des Reisbällchens in ms: einmal einfach und einmal doppelt blinzeln. */
private const val REISBAELLCHEN_TAKT = 10_000

/** Die nächste Mahlzeit als Karte im Akzent mit Speedlines und hartem Schatten; ohne Plan die Inspiration. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Mahlzeitkarte(zustand: HeuteZustand, aktionen: HeuteAktionen) {
    val f = FoodyTheme.farben
    val akzent = FoodyTheme.stil.zier
    val n = zustand.naechste
    val r = zustand.inspiration
    if (n == null && r == null) return
    val form = RoundedCornerShape(topStart = 6.dp, topEnd = 26.dp, bottomEnd = 6.dp, bottomStart = 26.dp)
    val g = requireNotNull(zustand.gericht())
    val (titel, rezeptId) = g
    val schild = n?.let { (if (it.morgen) "MORGEN · " else "") + Mahlzeit.ausText(it.mahlzeit.slot)?.anzeigename().orEmpty().ifEmpty { it.mahlzeit.slot } }
        ?: "INSPIRATION"
    Column(
        Modifier.fillMaxWidth().padding(end = 5.dp, bottom = 5.dp)
            .animeSchatten(form, f.text)
            .clip(form).background(akzent)
            .drawBehind { speedlines() }
            .border(3.dp, f.text, form)
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            schild.uppercase(Locale.GERMAN),
            Modifier.background(f.text, Anime.pille).padding(horizontal = 12.dp, vertical = 3.dp),
            style = Anime.text(AnimeText.KLEIN, FontWeight.ExtraBold).copy(letterSpacing = 0.06.em),
            color = Color.White,
        )
        Text(
            "$titel ›",
            Modifier.rezeptLink(titel) { aktionen.onRezept(rezeptId) }.padding(vertical = 2.dp),
            style = Anime.titel(AnimeTitel.GROSS, 0f), color = f.text,
        )
        val angaben = listOfNotNull(g.portionen?.let { "$it Port." }, g.kcalJePortion?.let { "$it kcal" }, g.zeitMinuten?.let { "$it Min." })
        if (angaben.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                angaben.forEach { AnimePille(it) }
            }
        }
        if (n != null) {
            val m = n.mahlzeit
            AnimeKnopf("LOS GEHT'S! ▶", { aktionen.onKochen(m.rezeptId, m.portionen) }, Modifier.fillMaxWidth().padding(top = 4.dp), beschreibung = "Kochen")
        } else {
            AnimeKnopf("ANSEHEN! ▶", { aktionen.onRezept(rezeptId) }, Modifier.fillMaxWidth().padding(top = 4.dp), beschreibung = "Rezept ansehen")
        }
    }
}

/** Speedlines oben rechts in Weiß (im Entwurf 340 × 220, rechts und oben über den Rand hinaus). */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.speedlines() {
    val s = density
    val ursprung = Offset(size.width + 60f * s - 340f * s, -40f * s)
    val mitte = ursprung + Offset(240f * s, 110f * s)
    listOf(
        Offset(340f, 40f), Offset(340f, 80f), Offset(340f, 120f), Offset(340f, 160f), Offset(320f, 210f),
        Offset(270f, 0f), Offset(310f, 0f), Offset(200f, 0f), Offset(160f, 30f), Offset(280f, 220f),
    ).forEach { z ->
        drawLine(Color.White.copy(alpha = 0.22f), mitte, ursprung + Offset(z.x * s, z.y * s), 3f * s, StrokeCap.Round)
    }
}

/** Anteil der kcal am Ziel in Zehnteln: 860 von 2.000 → 4,3 Segmente. */
internal fun segmente(kcal: Int, ziel: Int?): Float = ziel?.takeIf { it > 0 }?.let { (kcal * 10f / it).coerceIn(0f, 10f) } ?: 0f

/**
 * Energie des Tages: Verweis aufs Tagebuch, kcal gegen das Ziel, zehn schräge Segmente und die Nährwerte. Ohne Ziel
 * gibt es keinen Anteil; statt leerer Segmente steht dann „Tagesziel festlegen ▸“ ([onZiel], die Einstellungen).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Energie(t: TagebuchHeute, onTagebuch: () -> Unit, onZiel: () -> Unit) {
    val f = FoodyTheme.farben
    val akzent = FoodyTheme.stil.zier
    val s = t.summe
    val ziel = t.ziel?.takeIf { it > 0 }
    val form = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().background(Color.White, form).border(2.5.dp, f.text, form).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "ENERGIE · Tagebuch ▸",
                Modifier.align(Alignment.CenterVertically).heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onTagebuch)
                    .semantics { contentDescription = "Tagebuch öffnen" }.padding(vertical = 14.dp, horizontal = 0.dp),
                style = Anime.text(AnimeText.TEXT, FontWeight.ExtraBold), color = f.text,
            )
            Row(
                Modifier.align(Alignment.CenterVertically).clearAndSetSemantics {
                    contentDescription = kcalStand(s.kcal, ziel, s.vollstaendig)
                },
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(kcalZahl(s.kcal, s.vollstaendig), style = Anime.titel(AnimeTitel.GROSS, 0f), color = f.text)
                val rest = ziel?.let { " / ${ganzzahlDeutsch(it)} kcal" } ?: " kcal"
                Text(rest, Modifier.padding(bottom = 3.dp), style = Anime.text(AnimeText.TEXT), color = f.text)
            }
        }
        if (ziel == null) {
            Text(
                "Tagesziel festlegen ▸",
                Modifier.heightIn(min = 48.dp).clip(Anime.pille).clickable(role = Role.Button, onClick = onZiel)
                    .background(Anime.gelb, Anime.pille).border(2.dp, f.text, Anime.pille).padding(horizontal = 12.dp, vertical = 12.dp),
                style = Anime.text(AnimeText.TEXT, FontWeight.ExtraBold), color = f.text,
            )
        } else {
            Segmente(segmente(s.kcal, ziel), makroGrenzen(s.eiweiss, s.kohlenhydrate, s.fett), akzent)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
                Triple("Eiweiß ${s.eiweiss} g", "Eiweiß ${s.eiweiss} g", f.makro.eiweiss),
                Triple("KH ${s.kohlenhydrate} g", "Kohlenhydrate ${s.kohlenhydrate} g", f.makro.kohlenhydrate),
                Triple("Fett ${s.fett} g", "Fett ${s.fett} g", f.makro.fett),
            ).forEach { (text, vorlesen, farbe) ->
                Row(Modifier.clearAndSetSemantics { contentDescription = vorlesen }, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(farbe, CircleShape))
                    Text(text, Modifier.padding(start = 5.dp), style = Anime.text(AnimeText.TEXT), color = f.text)
                }
            }
        }
        ZuckerWuerfel(t.zucker)
    }
}

/** Zuckerwürfel: [WUERFEL] Würfel bis zum Richtwert, jeder ein Teil davon (bei 50 g je 10 g). */
private const val WUERFEL = 5

/** Füllung des Würfels [i] (0–1) bei [anteil] des Richtwerts. */
internal fun wuerfelFuellung(i: Int, anteil: Float): Float = segmentFuellung(i, WUERFEL, anteil)

/** Füllung des Stücks [i] von [anzahl] gleichen Stücken bis zum Richtwert (0–1) bei [anteil] des Richtwerts. */
internal fun segmentFuellung(i: Int, anzahl: Int, anteil: Float): Float = (anteil * anzahl - i).coerceIn(0f, 1f)

/**
 * „ZUCKER“, fünf Zuckerwürfel bis zum Richtwert in Gelb und „32 / 50 g“; über dem Richtwert kommt ein sechster Würfel
 * in der Warnfarbe dazu, die Zahl steht in ihr. Bei großer Schrift bricht die Zahl unter die Würfel.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ZuckerWuerfel(z: Zuckerstand) {
    val f = FoodyTheme.farben
    val warnung = FoodyTheme.stil.warnung
    ZuckerInfo(z, Modifier.fillMaxWidth()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("ZUCKER", Modifier.align(Alignment.CenterVertically), style = Anime.text(AnimeText.TEXT, FontWeight.ExtraBold), color = f.text)
            Row(Modifier.align(Alignment.CenterVertically), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val form = RoundedCornerShape(4.dp)
                repeat(WUERFEL) { i ->
                    Box(
                        Modifier.size(18.dp).clip(form).background(Color.White).drawBehind {
                            drawRect(Anime.gelb, size = Size(size.width * wuerfelFuellung(i, z.anteil), size.height))
                        }.border(2.dp, f.text, form),
                    )
                }
                if (z.ueber) Box(Modifier.size(18.dp).background(warnung.copy(alpha = 0.55f), form).border(2.dp, warnung, form))
            }
            Text(
                z.stand,
                Modifier.align(Alignment.CenterVertically),
                style = Anime.text(AnimeText.TEXT, FontWeight.ExtraBold),
                color = if (z.ueber) warnung else f.text,
            )
        }
    }
}

/**
 * Wo im gefüllten Teil der Leiste Eiweiß in Kohlenhydrate und diese in Fett übergehen, als Anteile 0–1 an deren
 * Energie (4 / 4 / 9 kcal je g): 46 g, 63 g, 28 g → 0,27 und 0,63. `null` ohne Nährwerte.
 */
internal fun makroGrenzen(eiweiss: Int, kohlenhydrate: Int, fett: Int): Pair<Float, Float>? {
    val e = eiweiss * 4f
    val k = kohlenhydrate * 4f
    val gesamt = e + k + fett * 9f
    return if (gesamt > 0f) e / gesamt to (e + k) / gesamt else null
}

/**
 * Zehn schräge Segmente, [voll] davon (auch angebrochen) gefüllt: von links Eiweiß, Kohlenhydrate und Fett in ihren
 * Farben wie die Punkte darunter ([grenzen]), ohne Nährwerte im [akzent]. Für TalkBack stumm (die Zahl sagt es).
 */
@Composable
private fun Segmente(voll: Float, grenzen: Pair<Float, Float>?, akzent: Color) {
    val f = FoodyTheme.farben
    // Abschnitte der Füllung in Segment-Einheiten (0–voll) mit ihrer Farbe
    val baender = if (grenzen == null) {
        listOf(Triple(0f, voll, akzent))
    } else {
        listOf(
            Triple(0f, voll * grenzen.first, f.makro.eiweiss),
            Triple(voll * grenzen.first, voll * grenzen.second, f.makro.kohlenhydrate),
            Triple(voll * grenzen.second, voll, f.makro.fett),
        )
    }
    Canvas(Modifier.fillMaxWidth().height(16.dp).clearAndSetSemantics { }) {
        val luecke = 3.dp.toPx()
        val b = (size.width - 9 * luecke - 6.dp.toPx()) / 10f
        val schraeg = size.height * 0.32f
        for (i in 0 until 10) {
            val x = 3.dp.toPx() + i * (b + luecke)
            val form4 = Path().apply {
                moveTo(x + schraeg, 0f)
                lineTo(x + b + schraeg, 0f)
                lineTo(x + b, size.height)
                lineTo(x, size.height)
                close()
            }

            // Senkrechter Schnitt bei Anteil t des Segments; 0 und 1 nehmen die schrägen Ecken mit
            fun schnitt(t: Float) = when {
                t <= 0f -> x
                t >= 1f -> x + b + 2 * schraeg
                else -> x + schraeg + b * t
            }
            for ((von, bis, farbe) in baender) {
                val links = (von - i).coerceIn(0f, 1f)
                val rechts = (bis - i).coerceIn(0f, 1f)
                if (rechts > links) clipRect(left = schnitt(links), right = schnitt(rechts)) { drawPath(form4, farbe) }
            }
            drawPath(form4, f.text, style = Stroke(2.dp.toPx(), join = StrokeJoin.Miter))
        }
    }
}

/** Gegessene Mahlzeiten als schief geklebte Zettel (je Reihe drei), am Ende die Kachel „+ Eintragen“. */
@Composable
private fun Zettel(t: TagebuchHeute, aktionen: HeuteAktionen) {
    val gegessen = t.mahlzeiten.filter { it.eintraege.isNotEmpty() }
    val kacheln: List<MahlzeitAbschnitt?> = gegessen + null
    val neigung = listOf(-1.5f, 1f, -1f)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        kacheln.chunked(3).forEachIndexed { reihe, teil ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                teil.forEachIndexed { i, a ->
                    val winkel = neigung[(reihe + i) % 3]
                    if (a != null) {
                        MahlzeitZettel(a, Modifier.weight(1f).rotate(winkel))
                    } else {
                        EintragenKachel({ aktionen.onEintragen(null) }, Modifier.weight(1f).rotate(winkel))
                    }
                }
                repeat(3 - teil.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun MahlzeitZettel(a: MahlzeitAbschnitt, modifier: Modifier) {
    val f = FoodyTheme.farben
    val name = a.mahlzeit.anzeigename()
    Column(
        modifier.background(Color.White, RoundedCornerShape(4.dp)).border(2.5.dp, f.text, RoundedCornerShape(4.dp))
            .clearAndSetSemantics { contentDescription = "$name: ${a.gegessenSprache()}, ${kcalText(a.kcal, a.kcalVollstaendig)}" }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text("${animeKurz(a.mahlzeit)} ✓", style = Anime.text(AnimeText.FEIN, FontWeight.ExtraBold), color = f.primaer)
        Text(a.gegessenText(), style = Anime.text(AnimeText.TEXT), color = f.text)
        Text(a.kcalZahl(), style = Anime.text(AnimeText.KLEIN), color = f.text)
    }
}

/** Kurzer Name auf dem Zettel: FRÜHSTÜCK, MITTAG, SNACK, ABEND. */
internal fun animeKurz(m: Mahlzeit): String = when (m) {
    Mahlzeit.FRUEHSTUECK -> "FRÜHSTÜCK"
    Mahlzeit.MITTAGESSEN -> "MITTAG"
    Mahlzeit.SNACK -> "SNACK"
    Mahlzeit.ABENDESSEN -> "ABEND"
}

@Composable
private fun EintragenKachel(onKlick: () -> Unit, modifier: Modifier) {
    val f = FoodyTheme.farben
    val form = RoundedCornerShape(4.dp)
    Column(
        modifier.heightIn(min = 72.dp).clip(form).background(Anime.tuerkis)
            .drawBehind {
                drawRoundRect(
                    f.text, cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
                    style = Stroke(2.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
                )
            }
            .clickable(role = Role.Button, onClick = onKlick)
            .semantics(mergeDescendants = true) { contentDescription = "Eintragen" }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("+", style = Anime.titel(AnimeTitel.KOPF, 0f), color = f.text)
        Text("Eintragen", style = Anime.text(AnimeText.KLEIN, FontWeight.ExtraBold), color = f.text)
    }
}
