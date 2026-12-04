package de.foody.feature.heute.stil

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import de.foody.core.data.heute.GeplanteMahlzeit
import de.foody.core.data.heute.OffenerEinkauf
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.FoodyFrage
import de.foody.core.designsystem.komponenten.LeererZustandFlaeche
import de.foody.core.designsystem.komponenten.SyncStatus
import de.foody.core.designsystem.komponenten.ZuckerInfo
import de.foody.core.designsystem.komponenten.Zuckerstand
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.core.designsystem.komponenten.balkenanteile
import de.foody.core.designsystem.komponenten.ganzzahlDeutsch
import de.foody.core.designsystem.komponenten.kcalStand
import de.foody.core.designsystem.komponenten.kcalText
import de.foody.core.designsystem.komponenten.kcalZahl
import de.foody.core.designsystem.komponenten.kurzname
import de.foody.core.designsystem.komponenten.makroSatz
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.edo.Edo
import de.foody.core.designsystem.stil.edo.EdoKnopf
import de.foody.core.designsystem.stil.edo.EdoText
import de.foody.core.designsystem.stil.edo.EdoTitel
import de.foody.core.designsystem.stil.edo.edoShu
import de.foody.core.designsystem.stil.svgPfad
import de.foody.core.designsystem.stil.titelGroesse
import de.foody.core.designsystem.token.FoodyBreiten
import de.foody.domain.Mahlzeit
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
import de.foody.feature.heute.gegessenSprache
import de.foody.feature.heute.gegessenText
import de.foody.feature.heute.gericht
import de.foody.feature.heute.kcal
import de.foody.feature.heute.kcalVollstaendig
import de.foody.feature.heute.kcalZahl
import de.foody.feature.heute.meta
import de.foody.feature.heute.rezeptLink
import de.foody.feature.heute.tagebuch.SofortStart
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TAG_MONAT = DateTimeFormatter.ofPattern("d. MMMM", Locale.GERMAN)

/**
 * „Heute“ des Edo-Stils in Immersiv (Entwurf `S-Heute`): ein Rollbild mit Tuschelandschaft (Sonne im Zinnober, Berge,
 * Nebel, Vögel, der Wochentag senkrecht und ein Siegel), darunter auf dem Papier die nächste Mahlzeit mit „KOCHEN“.
 * Unten die „Speisefolge“ des Tages: je Mahlzeit eine Zeile mit Stempel – gegessen 済 im Zinnober, offen gestrichelt;
 * den Stempel einer geplanten Mahlzeit antippen fragt „Gegessen?“. TalkBack hört die normalen Begriffe.
 */
@Composable
internal fun HeuteEdo(zustand: HeuteZustand?, aktionen: HeuteAktionen, modifier: Modifier = Modifier, tag: HeuteTag? = null) {
    if (tag != null) return HeuteEdoBreit(zustand, aktionen, tag, modifier)
    HeuteRahmen(modifier, innen = PaddingValues(top = 14.dp)) { rahmen ->
        Column(rahmen, horizontalAlignment = Alignment.CenterHorizontally) {
            EdoKopf(zustand, aktionen)
            if (zustand == null) return@Column
            EdoPapier {
                zustand.sync?.let { SyncStatus(it) }
                if (zustand.datenbankLeer) DatenbankLeerHinweis(aktionen.onEinstellungen)
                Speisefolge(zustand.tagebuch, aktionen)
                zustand.einkauf?.let { EinkaufZeile(it, aktionen) }
                Knoepfe(aktionen, zustand.fotoMoeglich)
            }
        }
    }
}

/**
 * Edo auf dem Tablet: links Rollbild bzw. Kopf, Sync und die Bilanz (Kopf der Speisefolge mit kcal und Balken),
 * rechts die „Speisefolge“ wie in „Alle Einträge“, darunter Einkaufszettel und Eintragen.
 */
@Composable
private fun HeuteEdoBreit(zustand: HeuteZustand?, aktionen: HeuteAktionen, tag: HeuteTag, modifier: Modifier) {
    HeuteZweiSpalten(
        modifier,
        innen = PaddingValues(top = 14.dp),
        links = { m ->
            Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
                EdoKopf(zustand, aktionen)
                if (zustand == null) return@Column
                EdoPapier {
                    zustand.sync?.let { SyncStatus(it) }
                    if (zustand.datenbankLeer) DatenbankLeerHinweis(aktionen.onEinstellungen)
                    Speisefolge(zustand.tagebuch, aktionen, titel = "Bilanz ›", mitZeilen = false)
                }
            }
        },
        rechts = { m ->
            Column(m.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TagSpaltenTitel(FoodyStil.EDO, "Speisefolge")
                HeuteTagListe(tag, zustand?.tagebuch, aktionen)
                if (zustand == null) return@Column
                zustand.einkauf?.let { EinkaufZeile(it, aktionen) }
                Knoepfe(aktionen, zustand.fotoMoeglich)
            }
        },
    )
}

/** Oben: in Immersiv das Rollbild, in Ruhig der schlichte Kopf. */
@Composable
private fun EdoKopf(zustand: HeuteZustand?, aktionen: HeuteAktionen) {
    if (FoodyTheme.stil.inszeniert) {
        Rollbild(zustand, aktionen)
    } else {
        SchlichterKopf(zustand, aktionen)
    }
}

/** Die Spalte unter Rollbild bzw. Kopf, mit dem Rand des Entwurfs. */
@Composable
private fun EdoPapier(inhalt: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = if (FoodyTheme.stil.inszeniert) 34.dp else 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = inhalt,
    )
}

/** „Einkaufszettel · 9 offen ›“ öffnet die Liste. */
@Composable
private fun EinkaufZeile(e: OffenerEinkauf, aktionen: HeuteAktionen) {
    Text(
        "Einkaufszettel · ${e.anzahl} offen ›",
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { aktionen.onEinkauf(e.listeId) }
            .semantics { contentDescription = "Einkauf, ${e.anzahl} offen" }.padding(vertical = 12.dp),
        style = Edo.titel(EdoTitel.ZEILE), color = FoodyTheme.farben.text,
    )
}

/** Kopfzeile auf dem Papier: „HEUTE ABEND · 24. OKTOBER“, morgen „MORGEN FRÜH · …“. */
internal fun edoKopf(slot: String, morgen: Boolean, datum: LocalDate): String {
    val tag = if (morgen) "MORGEN" else "HEUTE"
    val wann = when (Mahlzeit.ausText(slot)) {
        Mahlzeit.FRUEHSTUECK -> "$tag FRÜH"
        Mahlzeit.MITTAGESSEN -> "$tag MITTAG"
        Mahlzeit.ABENDESSEN -> "$tag ABEND"
        Mahlzeit.SNACK -> "$tag ZWISCHENDURCH"
        null -> "$tag · ${slot.uppercase(Locale.GERMAN)}"
    }
    return "$wann · ${TAG_MONAT.format(datum).uppercase(Locale.GERMAN)}"
}

/**
 * Ruhig wie im Entwurf: statt des Rollbilds „Heute“ mit dem Datum über einer Tuschelinie, darunter die nächste
 * Mahlzeit schlicht mit „KOCHEN“. Passt das Datum nicht mehr neben den Titel (große Schrift, schmales Handy), rückt es
 * darunter; das Zahnrad bleibt oben rechts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SchlichterKopf(zustand: HeuteZustand?, aktionen: HeuteAktionen) {
    val f = FoodyTheme.farben
    val tinte = f.text
    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().drawBehind { drawLine(tinte, Offset(0f, size.height), Offset(size.width, size.height), 2.dp.toPx()) }
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
                // Der Titel wächst mit der Systemschrift nur bis 130 %
                Text("Heute", Modifier.align(Alignment.Bottom).semantics { heading() }, style = Edo.titel(titelGroesse(34f)), color = f.text)
                zustand?.datum?.let {
                    Text(
                        SCHLICHT_DATUM.format(it),
                        Modifier.align(Alignment.Bottom).padding(bottom = 4.dp),
                        style = Edo.text(EdoText.ZEILE),
                        color = f.nebentext,
                    )
                }
            }
        }
        zustand?.let { SchlichteMahlzeit(it, aktionen) }
    }
}

private val SCHLICHT_DATUM = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)

/** Die nächste Mahlzeit in Ruhig: Mahlzeit im Zinnober, Gericht, Angaben und „KOCHEN“ (ohne Plan „ANSEHEN“). */
@Composable
private fun SchlichteMahlzeit(zustand: HeuteZustand, aktionen: HeuteAktionen) {
    val f = FoodyTheme.farben
    val n = zustand.naechste
    val kopf = when {
        n != null -> (Mahlzeit.ausText(n.mahlzeit.slot)?.anzeigename() ?: n.mahlzeit.slot).uppercase(Locale.GERMAN) + if (n.morgen) " · MORGEN" else ""
        zustand.inspiration != null -> "EMPFEHLUNG"
        else -> null
    }
    kopf?.let { Text(it, Modifier.padding(top = 6.dp), style = Edo.kopf(), color = edoShu()) }
    val g = zustand.gericht()
    if (g == null) {
        Text("Für heute ist nichts vorgesehen.", style = Edo.text(EdoText.ZEILE), color = f.nebentext)
        return
    }
    val (titel, rezeptId) = g
    Text("$titel ›", Modifier.rezeptLink(titel) { aktionen.onRezept(rezeptId) }.padding(vertical = 2.dp), style = Edo.titel(EdoTitel.KOPF), color = f.text)
    val zeile = g.zeile
    if (zeile.isNotEmpty()) Text(zeile, style = Edo.text(EdoText.ZEILE), color = f.nebentext)
    if (n != null) {
        EdoKnopf("KOCHEN", { aktionen.onKochen(n.mahlzeit.rezeptId, n.mahlzeit.portionen) }, Modifier.padding(top = 4.dp), beschreibung = "Kochen")
    } else {
        EdoKnopf("ANSEHEN", { aktionen.onRezept(rezeptId) }, Modifier.padding(top = 4.dp), beschreibung = "Rezept ansehen")
    }
}

/** Das Rollbild: Stab, Montierung in Indigo, Papier mit Landschaft und der nächsten Mahlzeit, Stab, zwei Quasten. */
@Composable
private fun Rollbild(zustand: HeuteZustand?, aktionen: HeuteAktionen) {
    val shu = edoShu()
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val breite = (maxWidth - 40.dp).coerceAtMost(316.dp)
        Column(Modifier.width(breite + 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.width(breite + 24.dp).height(10.dp).background(Edo.holz, RoundedCornerShape(5.dp)))
            Column(
                Modifier.width(breite).background(Edo.indigo).drawBehind {
                    // Feines Punktraster der Seide
                    val schritt = 8.dp.toPx()
                    var y = schritt / 2
                    while (y < size.height) {
                        var x = schritt / 2
                        while (x < size.width) {
                            drawCircle(Edo.papier.copy(alpha = 0.18f), 1.dp.toPx(), Offset(x, y))
                            x += schritt
                        }
                        y += schritt
                    }
                }.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
            ) {
                Column(Modifier.fillMaxWidth().background(Edo.papier).border(1.dp, Edo.papierRand)) {
                    Landschaft(zustand?.datum, shu)
                    zustand?.let { Papier(it, aktionen) }
                }
            }
            Box(Modifier.width(breite + 32.dp).height(12.dp).background(Edo.holz, RoundedCornerShape(6.dp)))
            Box(Modifier.width(breite).height(22.dp)) {
                Box(Modifier.offset(x = 40.dp).width(4.dp).height(22.dp).background(shu))
                Box(Modifier.align(Alignment.TopEnd).offset(x = (-40).dp).width(4.dp).height(22.dp).background(shu))
            }
        }
    }
}

/** Tuschelandschaft im Maß des Entwurfs (286 × 168); trägt für TalkBack die Überschrift „Heute“. */
@Composable
private fun Landschaft(datum: LocalDate?, shu: Color) {
    val tinte = FoodyTheme.farben.text
    val messer = rememberTextMeasurer()
    val pfade = remember {
        val p = ::svgPfad
        listOf(
            p("M0 132L52 70 74 88 118 34 160 92 182 76 236 124 286 104V168H0z"),
            p("M0 150L40 116 84 132 132 96 176 128 220 108 286 140V168H0z"),
            p("M38 50q8-6 16 0M50 42q6-5 12 0M232 76q7-5 14 0"),
            p("M112 34l6-8 6 8-3-1-3 3-3-3z"),
        )
    }
    val wochentag = datum?.dayOfWeek?.getDisplayName(java.time.format.TextStyle.FULL, Locale.GERMAN)?.uppercase(Locale.GERMAN).orEmpty()
    Canvas(
        Modifier.fillMaxWidth().aspectRatio(286f / 168f).semantics {
            heading()
            contentDescription = "Heute"
        },
    ) {
        val s = size.width / 286f
        scale(s, Offset.Zero) {
            drawCircle(shu, 18f, Offset(206f, 46f))
            drawPath(pfade[0], Color(0xFF8C8A84).copy(alpha = 0.55f))
            drawPath(pfade[1], Color(0xFF4A4844).copy(alpha = 0.7f))
            drawRect(Brush.verticalGradient(listOf(Edo.papier.copy(alpha = 0f), Edo.papier), startY = 120f, endY = 168f), Offset(0f, 120f), Size(286f, 48f))
            drawPath(pfade[2], tinte, style = Stroke(1.4f, cap = StrokeCap.Round))
            drawPath(pfade[3], Edo.papier)
        }
        // Wochentag senkrecht, Buchstabe unter Buchstabe; darunter das Siegel
        var y = 10f * s
        val stil = Edo.titel(EdoTitel.ETIKETT).copy(fontSize = (13f * s).toSp(), lineHeight = TextUnit.Unspecified, color = tinte)
        wochentag.forEach { c ->
            val m = messer.measure(c.toString(), stil)
            drawText(m, topLeft = Offset(270f * s - m.size.width / 2f, y))
            y += 13.6f * s
        }
        val siegel = (y + 4f * s).coerceAtMost(150f * s)
        drawRect(shu, Offset(263f * s, siegel), Size(14f * s, 14f * s))
    }
}

/** Die nächste Mahlzeit auf dem Papier unter dem Bild; ohne Plan eine Empfehlung oder ein stiller Satz. */
@Composable
private fun Papier(zustand: HeuteZustand, aktionen: HeuteAktionen) {
    val f = FoodyTheme.farben
    val shu = edoShu()
    val n = zustand.naechste
    val r = zustand.inspiration
    Column(
        Modifier.fillMaxWidth().drawBehind { drawLine(Edo.papierLinie, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val kopf = when {
            n != null -> edoKopf(n.mahlzeit.slot, n.morgen, n.mahlzeit.datum)
            r != null -> "EMPFEHLUNG · ${TAG_MONAT.format(zustand.datum).uppercase(Locale.GERMAN)}"
            else -> "HEUTE · ${TAG_MONAT.format(zustand.datum).uppercase(Locale.GERMAN)}"
        }
        Text(kopf, style = Edo.kopf(), color = shu)
        val g = zustand.gericht()
        if (g == null) {
            Text("Für heute ist nichts vorgesehen.", style = Edo.text(EdoText.ZEILE), color = f.nebentext)
            return@Column
        }
        val (titel, rezeptId) = g
        Text(
            "$titel ›",
            Modifier.rezeptLink(titel) { aktionen.onRezept(rezeptId) }.padding(vertical = 4.dp),
            style = Edo.titel(EdoTitel.TITEL), color = f.text,
        )
        val zeile = g.zeile
        if (zeile.isNotEmpty()) Text(zeile, style = Edo.text(EdoText.TEXT), color = f.nebentext)
        val breit = Modifier.fillMaxWidth().padding(top = 6.dp)
        if (n != null) {
            EdoKnopf("KOCHEN", { aktionen.onKochen(n.mahlzeit.rezeptId, n.mahlzeit.portionen) }, breit, beschreibung = "Kochen")
        } else {
            EdoKnopf("ANSEHEN", { aktionen.onRezept(rezeptId) }, breit, beschreibung = "Rezept ansehen")
        }
    }
}

/** Was in der Zeile steht: die Einträge, „Ofengemüse, geplant“ oder „＋ Eintragen“. */
internal fun folgeText(a: MahlzeitAbschnitt): String {
    val v = a.vorschlaege.firstOrNull()
    return when {
        a.eintraege.isNotEmpty() -> a.gegessenText()
        v != null -> "${kurzname(v.titel)}, geplant"
        else -> "＋ Eintragen"
    }
}

/** „Speisefolge ›“ mit kcal gegen das Ziel, Nährwertbalken und je Mahlzeit eine Zeile mit Stempel. */
@Composable
private fun Speisefolge(t: TagebuchHeute, aktionen: HeuteAktionen, titel: String = "Speisefolge ›", mitZeilen: Boolean = true) {
    val f = FoodyTheme.farben
    val s = t.summe
    val ziel = t.ziel?.takeIf { it > 0 }
    // Geplante Mahlzeit, zu der gerade „Gegessen?“ gefragt wird; übersteht Drehen
    var frage by rememberSaveable { mutableStateOf<String?>(null) }
    Column {
        Row(
            Modifier.fillMaxWidth().drawBehind { drawLine(f.text, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                titel,
                Modifier.weight(1f).heightIn(min = 48.dp).clickable(role = Role.Button, onClick = aktionen.onAlleEintraege)
                    .semantics { contentDescription = "Tagebuch, alle Einträge" }.padding(vertical = 12.dp),
                style = Edo.titel(EdoTitel.KAPITEL), color = f.text,
            )
            Row(
                Modifier.clearAndSetSemantics {
                    contentDescription = kcalStand(s.kcal, ziel, s.vollstaendig)
                },
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(kcalZahl(s.kcal, s.vollstaendig), style = Edo.titel(EdoTitel.TITEL), color = f.text)
                Text(
                    ziel?.let { " / ${ganzzahlDeutsch(it)} kcal" } ?: " kcal",
                    Modifier.padding(bottom = 3.dp),
                    style = Edo.text(EdoText.TEXT),
                    color = f.nebentext,
                )
            }
        }
        val a = balkenanteile(s.kcal, ziel, s.eiweiss, s.kohlenhydrate, s.fett)
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp).height(6.dp).background(Edo.papierLinie)
                .clearAndSetSemantics { contentDescription = makroSatz(s.eiweiss, s.kohlenhydrate, s.fett) },
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            listOf(a.eiweiss to f.makro.eiweiss, a.kh to f.makro.kohlenhydrate, a.fett to f.makro.fett).forEach { (anteil, farbe) ->
                if (anteil > 0f) Box(Modifier.weight(anteil).height(6.dp).background(farbe))
            }
            val rest = 1f - a.eiweiss - a.kh - a.fett
            if (rest > 0.001f) Spacer(Modifier.weight(rest))
        }
        ZuckerEdo(t.zucker)
        if (mitZeilen) t.mahlzeiten.forEach { abschnitt -> Folgezeile(abschnitt, aktionen) { frage = it } }
    }
    val offen = t.mahlzeiten.flatMap { m -> m.vorschlaege.map { m.mahlzeit to it } }.firstOrNull { it.second.planEintragId == frage }
    offen?.let { (mahlzeit, v) -> GegessenFrage(mahlzeit, v, aktionen) { frage = null } }
}

/**
 * Zucker als Pinsellinie: 甘 (süß), „Zucker“, die Linie in Tusche bis zum Richtwert und „32 / 50 g“. Darüber ist die
 * Linie zinnoberrot und das Siegel 過 (zu viel) steht dahinter.
 */
@Composable
internal fun ZuckerEdo(z: Zuckerstand) {
    val f = FoodyTheme.farben
    val warnung = FoodyTheme.stil.warnung
    ZuckerInfo(z, Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("甘", style = Edo.titel(EdoTitel.KAPITEL), color = f.text)
            Text("Zucker", style = Edo.text(EdoText.TEXT), color = f.nebentext)
            Box(
                Modifier.weight(1f).height(5.dp).background(Edo.papierLinie).drawBehind {
                    val breite = size.width * z.anteil
                    if (breite > 0f) {
                        // Pinselstrich: rechts rund auslaufend
                        drawRoundRect(if (z.ueber) warnung else f.text, size = Size(breite, size.height), cornerRadius = CornerRadius(size.height / 2))
                    }
                },
            )
            Text(z.stand, style = Edo.text(EdoText.TEXT), color = if (z.ueber) warnung else f.text)
            if (z.ueber) {
                Text("過", Modifier.background(warnung).padding(horizontal = 4.dp, vertical = 1.dp), style = Edo.text(EdoText.TEXT), color = Color.White)
            }
        }
    }
}

/** Die kcal rechts in einer Zeile der Speisefolge: gegessen die Summe, sonst die geplante Portion, ohne Plan „–“. */
internal fun folgeKcal(a: MahlzeitAbschnitt): String = when {
    a.eintraege.isNotEmpty() -> a.kcalZahl()
    else -> a.vorschlaege.firstOrNull()?.kcalJePortion?.let { ganzzahlDeutsch(it) } ?: "–"
}

/** Eine Zeile der Speisefolge; der Stempel rechts ist bei einer geplanten Mahlzeit ein eigener Knopf. */
@Composable
private fun Folgezeile(a: MahlzeitAbschnitt, aktionen: HeuteAktionen, onFrage: (String) -> Unit) {
    val f = FoodyTheme.farben
    val gegessen = a.eintraege.isNotEmpty()
    val v = a.vorschlaege.firstOrNull()
    val name = a.mahlzeit.anzeigename()
    val kcal = folgeKcal(a)
    val (beschreibung, onKlick) = when {
        gegessen -> "$name: ${a.gegessenSprache()}, " +
            kcalText(a.kcal, a.kcalVollstaendig) + ", gegessen" to aktionen.onAlleEintraege
        v != null -> "$name: ${v.titel}, geplant, Rezept öffnen" to { aktionen.onRezept(v.rezeptId) }
        else -> "$name eintragen" to { aktionen.onEintragen(a.mahlzeit) }
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .drawBehind { drawLine(f.lichtkante, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onKlick)
                .clearAndSetSemantics { contentDescription = beschreibung },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(a.mahlzeit.kurzname(), Modifier.widthIn(min = 74.dp), style = Edo.text(EdoText.KLEIN), color = f.nebentext)
            Text(folgeText(a), Modifier.weight(1f), style = Edo.text(EdoText.BETONT), color = if (gegessen) f.text else f.nebentext)
            Text(kcal, style = Edo.text(EdoText.TEXT), color = f.text)
        }
        Stempel(gegessen, v?.let { { onFrage(it.planEintragId) } }, "$name: als gegessen abstempeln")
    }
}

/** Stempel: gegessen 済 im Zinnober, sonst gestrichelt; bei [onKlick] ein Knopf (48 dp). */
@Composable
private fun Stempel(gegessen: Boolean, onKlick: (() -> Unit)?, beschreibung: String) {
    val shu = edoShu()
    Box(
        Modifier.size(48.dp)
            .then(
                if (onKlick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onKlick).semantics { contentDescription = beschreibung }
                } else {
                    Modifier.clearAndSetSemantics { }
                },
            ),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Box(
            Modifier.padding(end = 4.dp).size(26.dp).rotate(-6f).clip(RoundedCornerShape(3.dp))
                .then(
                    if (gegessen) {
                        Modifier.background(shu)
                    } else {
                        Modifier.drawBehind {
                            drawRoundRect(
                                Edo.stempelLeer, cornerRadius = CornerRadius(3.dp.toPx()),
                                style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f))),
                            )
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            // Das Zeichen gehört zum Stempel und bleibt so groß wie er (TalkBack liest „gegessen“ an der Zeile)
            if (gegessen) Text("済", style = Edo.titel(EdoTitel.ETIKETT / LocalDensity.current.fontScale), color = Color.White)
        }
    }
}

/**
 * „＋ Eintragen“ öffnet Erfassen; darunter „Scannen“ und (mit Modell) „Foto“, die gleich Scanner bzw. Kamera starten.
 * Die Einstellungen sitzen oben rechts.
 */
@Composable
private fun Knoepfe(aktionen: HeuteAktionen, foto: Boolean) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EdoKnopf("＋ Eintragen", { aktionen.onEintragen(null) }, Modifier.fillMaxWidth(), voll = false, beschreibung = "Eintragen")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EdoKnopf("Scannen", { aktionen.onSofort(SofortStart.SCANNEN) }, Modifier.weight(1f), voll = false)
            if (foto) EdoKnopf("Foto", { aktionen.onSofort(SofortStart.FOTO) }, Modifier.weight(1f), voll = false)
        }
    }
}
