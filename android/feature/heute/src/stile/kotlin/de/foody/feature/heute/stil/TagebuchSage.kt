package de.foody.feature.heute.stil

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.core.designsystem.komponenten.ganzzahlDeutsch
import de.foody.core.designsystem.komponenten.kcalStand
import de.foody.core.designsystem.komponenten.kcalText
import de.foody.core.designsystem.komponenten.kcalZahl
import de.foody.core.designsystem.komponenten.makroSatz
import de.foody.core.designsystem.stil.sage.Sage
import de.foody.core.designsystem.stil.sage.SageNebenknopf
import de.foody.core.designsystem.stil.sage.SageText
import de.foody.core.designsystem.stil.sage.SageTitel
import de.foody.core.designsystem.stil.sage.sageHell
import de.foody.core.designsystem.stil.sage.sageLinieUnten
import de.foody.core.designsystem.stil.szenenWort
import de.foody.core.designsystem.token.FoodyBreiten
import de.foody.domain.Mahlzeit
import de.foody.domain.Quantity
import de.foody.domain.QuantityFormatter
import de.foody.domain.TagebuchArt
import de.foody.domain.zielAnteil
import de.foody.feature.heute.TAGEBUCH_INHALT
import de.foody.feature.heute.tagebuch.TagAbschnitt
import de.foody.feature.heute.tagebuch.TagZustand
import de.foody.feature.heute.tagebuch.mahlzeitZucker
import de.foody.feature.heute.tagebuch.werte
import de.foody.feature.heute.uhrzeit
import de.foody.feature.heute.uhrzeitText
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val TAG_KOPF = DateTimeFormatter.ofPattern("EEEE, d. MMM", Locale.GERMAN)
private val TAG_LANG = DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Locale.GERMAN)

/**
 * Tagebuch der Düsteren Sage in Immersiv (Entwurf `Q-Tagebuch`): „Chronik“ mit Tageswahl, Ring und Makros, je Mahlzeit
 * eine Gruppe („Des Morgens“ …). Antippen eines Eintrags öffnet „Eintrag berichtigen“ mit Ändern und Tilgen; die
 * Raute unten rechts trägt ein, „‹“ im Kopf führt zurück ([onZurueck]). Dieselben Aktionen wie die normale Ansicht, TalkBack liest die normalen Begriffe.
 */
@Composable
internal fun TagebuchSage(
    datum: LocalDate,
    heute: LocalDate,
    zustand: TagZustand?,
    onDatum: (LocalDate) -> Unit,
    onWahl: () -> Unit,
    onAendern: (TagebuchEintragEntity) -> Unit,
    onLoeschen: (TagebuchEintragEntity) -> Unit,
    onEintragen: (Mahlzeit?) -> Unit,
    onZurueck: (() -> Unit)? = null,
) {
    val offen = rememberSaveable(datum) { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = FoodyBreiten.inhalt).fillMaxWidth().safeDrawingPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 80.dp).testTag(TAGEBUCH_INHALT),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Wie im Entwurf: „‹“ links zurück zu Heute, „Chronik“ mittig
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (onZurueck != null) Pfeil("‹", "Zurück", onZurueck) else Box(Modifier.size(52.dp, 48.dp))
                    Text(
                        szenenWort("CHRONIK", "TAGEBUCH"), Modifier.weight(1f).semantics { heading(); contentDescription = "Tagebuch" },
                        style = Sage.titel(SageTitel.KOPF, 0.12f), color = FoodyTheme.farben.primaer, textAlign = TextAlign.Center,
                    )
                    Box(Modifier.size(52.dp, 48.dp))
                }
                Tageswahl(datum, heute, onDatum, onWahl)
                val z = zustand?.takeIf { it.datum == datum } ?: return@Column
                Bilanz(z)
                ZuckerSage(z.zucker)
                TagebuchSageGruppen(z, onAendern, onLoeschen, onEintragen = { onEintragen(it) }, offen = offen)
            }
        }
        Eintragsraute(
            { onEintragen(null) },
            Modifier.align(Alignment.BottomEnd).safeDrawingPadding().padding(end = 28.dp, bottom = 16.dp),
        )
    }
}

/** „der heutige Tag“, „gestern“, „vor zwei Tagen“ … wie im Entwurf; für ferne Tage und die Zukunft leer. */
internal fun tagZusatz(datum: LocalDate, heute: LocalDate, ruhig: Boolean = false): String? =
    when (val tage = ChronoUnit.DAYS.between(datum, heute)) {
        0L -> if (ruhig) "heute" else "der heutige Tag"
        1L -> "gestern"
        -1L -> "morgen"
        in 2L..6L -> if (ruhig) "vor $tage Tagen" else "vor ${listOf("", "", "zwei", "drei", "vier", "fünf", "sechs")[tage.toInt()]} Tagen"
        else -> null
    }

/** Gruppenname der Sage: „DES MORGENS“, „ZU MITTAG“, „DES ABENDS“, „ZWISCHENMAHL“; in Ruhig „FRÜHSTÜCK“ … „SNACK“. */
internal fun Mahlzeit.chronikName(ruhig: Boolean = false): String = when (this) {
    Mahlzeit.FRUEHSTUECK -> if (ruhig) "FRÜHSTÜCK" else "DES MORGENS"
    Mahlzeit.MITTAGESSEN -> if (ruhig) "MITTAG" else "ZU MITTAG"
    Mahlzeit.ABENDESSEN -> if (ruhig) "ABEND" else "DES ABENDS"
    Mahlzeit.SNACK -> if (ruhig) "SNACK" else "ZWISCHENMAHL"
}

/** Menge eines Eintrags für die Zeile: „1 Port.“, „½ Port.“ bei Rezepten, sonst „350 g“; `null` ohne Menge. */
internal fun eintragMenge(e: TagebuchEintragEntity): String? = when {
    e.art == TagebuchArt.REZEPT -> e.portionen?.let { "${portionenText(it)} Port." }
    e.menge != null && e.einheit != null && e.menge!!.signum() > 0 -> QuantityFormatter.format(Quantity.of(e.menge!!, e.einheit!!), e.einheit!!)
    else -> null
}

private fun portionenText(p: BigDecimal): String {
    val ganz = p.toBigInteger().toInt()
    val rest = p.subtract(BigDecimal(ganz)).toDouble()
    val bruch = when {
        rest in 0.2..0.3 -> "¼"
        rest in 0.45..0.55 -> "½"
        rest in 0.7..0.8 -> "¾"
        else -> null
    }
    return when {
        bruch == null -> p.stripTrailingZeros().toPlainString().replace('.', ',')
        ganz == 0 -> bruch
        else -> "$ganz$bruch"
    }
}

@Composable
private fun Tageswahl(datum: LocalDate, heute: LocalDate, onDatum: (LocalDate) -> Unit, onWahl: () -> Unit) {
    val f = FoodyTheme.farben
    Row(
        Modifier.fillMaxWidth().drawBehind {
            drawLine(f.lichtkante, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx())
            drawLine(f.lichtkante, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Pfeil("‹", "Vorheriger Tag") { onDatum(datum.minusDays(1)) }
        Column(
            Modifier.weight(1f).heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Datum wählen", onClick = onWahl)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite; contentDescription = TAG_LANG.format(datum) },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(TAG_KOPF.format(datum).uppercase(Locale.GERMAN), style = Sage.titel(SageTitel.KAPITEL, 0.1f), color = sageHell(), textAlign = TextAlign.Center)
            tagZusatz(datum, heute, !FoodyTheme.stil.inszeniert)?.let { Text(it, style = Sage.text(SageText.KLEIN), color = f.nebentext) }
        }
        Pfeil("›", "Nächster Tag") { onDatum(datum.plusDays(1)) }
    }
}

@Composable
private fun Pfeil(zeichen: String, beschreibung: String, onKlick: () -> Unit) {
    Box(
        Modifier.sizeIn(minWidth = 52.dp, minHeight = 48.dp).clickable(role = Role.Button, onClick = onKlick).semantics { contentDescription = beschreibung },
        contentAlignment = Alignment.Center,
    ) { Text(zeichen, style = Sage.titel(SageTitel.KOPF, 0f), color = FoodyTheme.stil.zier) }
}

/** Ring mit den kcal gegen das Ziel, daneben Eiweiß, Kohlenhydrate und Fett als Anteil an der Energie. */
@Composable
private fun Bilanz(z: TagZustand) {
    val f = FoodyTheme.farben
    val glut = FoodyTheme.stil.zier
    val s = z.summe
    val ziel = z.ziel?.takeIf { it > 0 }
    val anteil = zielAnteil(s.kcal, ziel) ?: if (s.kcal > 0) 1f else 0f
    val satz = kcalStand(s.kcal, ziel, s.vollstaendig) +
        ": " + makroSatz(s.eiweiss, s.kohlenhydrate, s.fett)
    val energie = (s.eiweiss * 4 + s.kohlenhydrate * 4 + s.fett * 9).coerceAtLeast(1)
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = satz },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(110.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.matchParentSize()) {
                val strich = 8.dp.toPx()
                val r = size.minDimension / 2 - strich / 2 - 1.dp.toPx()
                val tl = Offset(center.x - r, center.y - r)
                drawArc(f.balkenSpur, -90f, 360f, false, tl, Size(2 * r, 2 * r), style = Stroke(strich))
                if (anteil > 0f) drawArc(glut, -90f, 360f * anteil, false, tl, Size(2 * r, 2 * r), style = Stroke(strich))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(kcalZahl(s.kcal, s.vollstaendig), style = Sage.titel(SageTitel.KOPF, 0f), color = sageHell())
                Text(if (ziel != null) "von ${ganzzahlDeutsch(ziel)}" else "kcal", style = Sage.text(SageText.KLEIN), color = f.nebentext)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Makro("Eiweiß", s.eiweiss, s.eiweiss * 4f / energie, f.makro.eiweiss)
            Makro("Kohlenhydrate", s.kohlenhydrate, s.kohlenhydrate * 4f / energie, f.makro.kohlenhydrate)
            Makro("Fett", s.fett, s.fett * 9f / energie, f.makro.fett)
        }
    }
}

@Composable
private fun Makro(name: String, gramm: Int, anteil: Float, farbe: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row {
            Text(name, Modifier.weight(1f), style = Sage.text(SageText.TEXT), color = FoodyTheme.farben.nebentext)
            Text("$gramm g", style = Sage.text(SageText.TEXT), color = FoodyTheme.farben.text)
        }
        Box(
            Modifier.fillMaxWidth().height(4.dp).background(FoodyTheme.werte.glas).drawBehind {
                drawRect(farbe, size = Size(size.width * anteil.coerceIn(0f, 1f), size.height))
            },
        )
    }
}

/**
 * Die Chronik eines Tages, gemeinsam für „Alle Einträge“ und die rechte Spalte von Heute auf dem Tablet: je Mahlzeit
 * eine Gruppe, [unter] darunter (auf Heute die geplanten mit „Gegessen?“); ein angetippter Eintrag ([offen], übersteht
 * Drehen) öffnet darunter „Eintrag berichtigen“ mit Ändern und Tilgen.
 */
@Composable
internal fun TagebuchSageGruppen(
    z: TagZustand,
    onAendern: (TagebuchEintragEntity) -> Unit,
    onLoeschen: (TagebuchEintragEntity) -> Unit,
    onEintragen: (Mahlzeit) -> Unit,
    unter: @Composable (Mahlzeit) -> Unit = {},
    offen: MutableState<String?> = rememberSaveable(z.datum) { mutableStateOf(null) },
) {
    var offenId by offen
    Column {
        z.abschnitte.forEach { a ->
            Gruppe(a, offenId, onWahl = { e -> offenId = if (offenId == e.id) null else e.id }, onEintragen = { onEintragen(a.mahlzeit) })
            unter(a.mahlzeit)
        }
    }
    val e = offenId?.let { id -> z.abschnitte.firstNotNullOfOrNull { a -> a.eintraege.firstOrNull { it.id == id } } } ?: return
    Berichtigen(
        e, onAendern = { offenId = null; onAendern(e) }, onTilgen = { offenId = null; onLoeschen(e) },
        onSchliessen = { offenId = null },
    )
}

@Composable
private fun Gruppe(a: TagAbschnitt, offenId: String?, onWahl: (TagebuchEintragEntity) -> Unit, onEintragen: () -> Unit) {
    val f = FoodyTheme.farben
    val summe = a.eintraege.sumOf { it.werte().kcal ?: 0 }
    val vollstaendig = a.eintraege.all { it.vollstaendig && it.werte().kcal != null }
    Column(Modifier.fillMaxWidth().drawBehind { drawLine(f.lichtkante, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }.padding(vertical = 6.dp)) {
        Row(Modifier.semantics(mergeDescendants = true) { heading(); contentDescription = a.mahlzeit.anzeigename() }) {
            Text(a.mahlzeit.chronikName(!FoodyTheme.stil.inszeniert), Modifier.weight(1f), style = Sage.titel(SageTitel.ETIKETT, 0.18f), color = f.nebentext)
            Column(horizontalAlignment = Alignment.End) {
                Text(if (a.eintraege.isEmpty()) "–" else kcalText(summe, vollstaendig), style = Sage.text(SageText.KLEIN), color = f.nebentext)
                mahlzeitZucker(a.eintraege)?.let { Text(it, style = Sage.text(SageText.KLEIN), color = f.nebentext) }
            }
        }
        a.eintraege.forEach { e -> Eintrag(e, an = e.id == offenId) { onWahl(e) } }
        if (a.eintraege.isEmpty()) {
            Box(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onEintragen)
                    .semantics { contentDescription = "Noch nichts eingetragen. ${a.mahlzeit.anzeigename()} eintragen" }.padding(horizontal = 6.dp),
                contentAlignment = Alignment.CenterStart,
            ) { Text(
                szenenWort("nichts verzeichnet", "kein Eintrag"),
                style = Sage.text(SageText.BETONT).copy(fontStyle = FontStyle.Italic),
                color = f.nebentext,
            ) }
        }
    }
}

@Composable
private fun Eintrag(e: TagebuchEintragEntity, an: Boolean, onKlick: () -> Unit) {
    val f = FoodyTheme.farben
    val glut = FoodyTheme.stil.zier
    val kcal = e.werte().kcal?.let { if (e.vollstaendig) ganzzahlDeutsch(it) else "≥ ${ganzzahlDeutsch(it)}" }
    val wert = listOfNotNull(eintragMenge(e), kcal).joinToString(" · ")
    val zucker = mahlzeitZucker(listOf(e))
    val zeit = e.uhrzeit()?.let(::uhrzeitText)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).background(if (an) glut.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClickLabel = "Eintrag berichtigen", onClick = onKlick)
            .semantics(mergeDescendants = true) {
                contentDescription = listOfNotNull(e.name, zeit?.let { "um $it" }, eintragMenge(e), kcalText(e.werte().kcal, e.vollstaendig), zucker)
                    .joinToString(", ")
                stateDescription = if (an) "geöffnet" else ""
                onClick("ändern oder löschen") { onKlick(); true }
            }
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        zeit?.let { Text(it, style = Sage.text(SageText.KLEIN), color = f.nebentext) }
        Text(e.name, Modifier.weight(1f), style = Sage.text(SageText.BETONT), color = f.text)
        Column(horizontalAlignment = Alignment.End) {
            if (wert.isNotEmpty()) Text(wert, style = Sage.text(SageText.KLEIN), color = f.nebentext, textAlign = TextAlign.End)
            zucker?.let { Text(it, style = Sage.text(SageText.KLEIN), color = f.nebentext, textAlign = TextAlign.End) }
        }
    }
}

/** „Eintrag berichtigen“: Name und Menge, „Ändern“ (Menge, Mahlzeit, Tag im Dialog) und „Tilgen“. */
@Composable
private fun Berichtigen(e: TagebuchEintragEntity, onAendern: () -> Unit, onTilgen: () -> Unit, onSchliessen: () -> Unit) {
    val f = FoodyTheme.farben
    val glut = FoodyTheme.stil.zier
    Column(
        Modifier.fillMaxWidth().border(1.dp, glut).background(FoodyTheme.werte.glas).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "EINTRAG BERICHTIGEN", Modifier.weight(1f).semantics { heading(); contentDescription = "Eintrag bearbeiten" },
                style = Sage.titel(SageTitel.MARKE, 0.2f), color = f.primaer,
            )
            Box(
                Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clickable(role = Role.Button, onClick = onSchliessen)
                    .semantics { contentDescription = "Schließen" },
                contentAlignment = Alignment.Center,
            ) { Text("✕", style = Sage.text(SageText.BETONT), color = f.nebentext) }
        }
        Text(listOfNotNull(e.name, eintragMenge(e)).joinToString(" · "), style = Sage.text(SageText.BETONT), color = f.text)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SageNebenknopf("ÄNDERN", "${e.name} ändern", onAendern, Modifier.weight(1f))
            SageNebenknopf(szenenWort("TILGEN", "LÖSCHEN"), "${e.name} löschen", onTilgen, Modifier.weight(1f), farbe = TILGEN)
        }
    }
}

/** Die Raute unten rechts: „Eintragen“. */
@Composable
private fun Eintragsraute(onKlick: () -> Unit, modifier: Modifier) {
    val glut = FoodyTheme.stil.zier
    Box(
        modifier.size(64.dp).clickable(role = Role.Button, onClick = onKlick).semantics { contentDescription = "Eintragen" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(46.dp).rotate(45f).shadow(12.dp, RectangleShape, ambientColor = glut, spotColor = glut)
                .background(FoodyTheme.farben.grund).border(1.5.dp, glut),
        )
        Text("+", style = Sage.titel(SageTitel.GROSS, 0f), color = glut)
    }
}

/** Rotbraun für „Tilgen“ wie im Entwurf (#E89A84, AA auf dunklem Grund). */
private val TILGEN = Color(0xFFE89A84)
