package de.foody.feature.einstellungen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import de.foody.core.data.Darstellung
import de.foody.core.data.TAGESZIEL_MAX
import de.foody.core.data.TAGESZIEL_MIN
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.GlasFlaeche
import de.foody.core.designsystem.komponenten.Augenbraue
import de.foody.core.designsystem.komponenten.FoodyChip
import de.foody.core.designsystem.komponenten.FoodyFrage
import de.foody.core.designsystem.komponenten.FoodyKnopf
import de.foody.core.designsystem.komponenten.FoodyTextfeld
import de.foody.core.designsystem.komponenten.KnopfArt
import de.foody.core.designsystem.komponenten.OPEN_FOOD_FACTS_LIZENZ
import de.foody.core.designsystem.komponenten.ganzzahlDeutsch
import de.foody.core.designsystem.komponenten.zuckerHinweis
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilAkzent
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.designsystem.stil.stilText
import de.foody.core.designsystem.token.Farbwelt
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.core.designsystem.token.FoodyMasse
import de.foody.core.designsystem.token.GlasStufe
import de.foody.domain.zuckerRichtwert
import java.time.format.DateTimeFormatter

/**
 * Innenabstand der Glasfläche eines [Abschnitt]s, der größte aller Stile: Die Karten von Anime und Bayrisch
 * (`StilRahmen`) haben 14 dp, Edo, Grauen und Kreuzer legen Darstellung ohne Karte auf die Seite.
 */
private val GLAS_INNEN = FoodyAbstaende.s4

/**
 * Ein Abschnitt der Seite: Glasfläche mit Augenbraue. In den Stilen R–V (Immersiv, ADR 0025) der Rahmen des Stils
 * ([EinstellungenStil.Rahmen]) mit dem Wort des Stils als Überschrift; [ohneKopfImStil] lässt sie dort weg wie im Entwurf, [sync] = Karte des Abgleichs.
 */
@Composable
internal fun Abschnitt(
    titel: String,
    sage: String? = null,
    anime: String? = null,
    edo: String? = null,
    bayrisch: String? = null,
    grauen: String? = null,
    kreuzer: String? = null,
    ohneKopfImStil: Boolean = false,
    sync: Boolean = false,
    inhalt: @Composable ColumnScope.() -> Unit,
) {
    val wort = stilText(titel, sage = sage, anime = anime, edo = edo, bayrisch = bayrisch, grauen = grauen, kreuzer = kreuzer)
    einstellungenStil()?.let { stil ->
        // TalkBack liest das normale Wort, auch wenn der Stil Versalien zeigt
        stil.Rahmen(wort.takeUnless { ohneKopfImStil }, titel, sync, inhalt)
        return
    }
    GlasFlaeche(GlasStufe.DICHT, Modifier.fillMaxWidth(), form = FoodyTheme.formen.gross) {
        Column(Modifier.fillMaxWidth().padding(GLAS_INNEN), verticalArrangement = Arrangement.spacedBy(FoodyAbstaende.s3)) {
            Augenbraue(wort, if (wort != titel) Modifier.semantics { contentDescription = titel } else Modifier)
            inhalt()
        }
    }
}

@Composable
internal fun Klein(text: String) = Text(
    text,
    style = einstellungenStil()?.zeilenSchrift()?.second?.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize) ?: MaterialTheme.typography.bodyMedium,
    color = FoodyTheme.farben.nebentext,
)

/** Text in normaler Größe: im Stil in der Schrift seiner Zeilen. */
@Composable
internal fun Satz(text: String, farbe: Color = FoodyTheme.farben.text) =
    Text(text, style = einstellungenStil()?.zeilenSchrift()?.first ?: MaterialTheme.typography.bodyLarge, color = farbe)

/** Schalter-Zeile: im Stil dessen Zeile ([EinstellungenStil.Schalter]), sonst Text mit Material-Schalter. */
@Composable
internal fun Schalter(titel: String, info: String, an: Boolean, onWechsel: (Boolean) -> Unit) {
    einstellungenStil()?.let { stil ->
        stil.Schalter(titel, info, an, onWechsel)
        return
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = FoodyMasse.tippflaeche).toggleable(an, role = Role.Switch, onValueChange = onWechsel),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s3),
    ) {
        Column(Modifier.weight(1f)) {
            Text(titel, style = MaterialTheme.typography.bodyLarge, color = FoodyTheme.farben.text)
            Klein(info)
        }
        Switch(an, onCheckedChange = null)
    }
}

/** Knöpfe der Karte „Konto“, wenn die App verbunden ist (wie im Entwurf). */
object Konto {
    const val JETZT = "Jetzt abgleichen"
    const val TRENNEN = "Trennen"
}

/** Höchstens so viele nicht übertragene Einträge zeigt „Konto“ einzeln. */
private const val MAX_PROBLEME = 5

/**
 * Konto: Status, Tipp öffnet „Server verbinden“; verbunden darunter „Jetzt abgleichen“ und „Trennen“ (mit derselben
 * Rückfrage wie in „Server verbinden“), danach, was nicht vollständig übertragen wurde.
 */
@Composable
internal fun KontoAbschnitt(
    konto: VerbindungsZustand?,
    jetzt: Long,
    onServer: () -> Unit,
    onJetzt: () -> Unit,
    onTrennen: () -> Unit,
) = Abschnitt(
    "Konto", sage = "Botendienst", anime = "Sync", edo = "Abgleich mit dem Server", bayrisch = "Mit’m Server abgleicha",
    grauen = "Verbindung zum fernen Archiv", kreuzer = "Verbindung zur Basis", sync = true,
) {
    val verbunden = konto?.takeIf { it.verbunden }
    val stil = einstellungenStil()
    if (stil != null) {
        val kreuzer = FoodyTheme.stil.stil == FoodyStil.KREUZER
        val titel = when {
            verbunden == null -> "Nicht verbunden"
            kreuzer -> "VERBUNDEN · ${verbunden.adresse.orEmpty().uppercase()}"
            else -> "Verbunden mit ${verbunden.adresse.orEmpty()}"
        }
        stil.Verweis(
            titel,
            if (verbunden != null) "Zuletzt synchronisiert: ${zuletztText(verbunden.letzterSync, jetzt)}" else "Server verbinden",
            onServer,
            anfang = if (verbunden != null) ({ stil.VerbundenMarke() }) else null,
        )
    } else Row(
        Modifier.fillMaxWidth().heightIn(min = FoodyMasse.tippflaeche).clickable(role = Role.Button, onClick = onServer),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (verbunden != null) "Verbunden mit ${verbunden.adresse.orEmpty()}" else "Nicht verbunden",
                style = MaterialTheme.typography.bodyLarge, color = FoodyTheme.farben.text,
            )
            Klein(if (verbunden != null) "Zuletzt synchronisiert: ${zuletztText(verbunden.letzterSync, jetzt)}" else "Server verbinden")
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = FoodyTheme.farben.text)
    }
    if (verbunden != null) KontoKnoepfe(onJetzt, onTrennen)
    val probleme = verbunden?.nichtUebertragen.orEmpty()
    if (probleme.isNotEmpty()) {
        Satz(nichtUebertragenTitel(probleme.size), MaterialTheme.colorScheme.error)
        probleme.take(MAX_PROBLEME).forEach { Klein(problemText(it.typ, it.name, it.code)) }
        if (probleme.size > MAX_PROBLEME) Klein("… und ${probleme.size - MAX_PROBLEME} weitere")
    }
}

/** „Jetzt abgleichen“ und „Trennen“ nebeneinander; „Trennen“ fragt erst nach. */
@Composable
private fun KontoKnoepfe(onJetzt: () -> Unit, onTrennen: () -> Unit) {
    var fragen by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
        val stil = einstellungenStil()
        if (stil != null) {
            stil.Aktion(Konto.JETZT, onJetzt, Modifier.weight(1f).heightIn(min = FoodyMasse.tippflaeche), voll = true)
            stil.Aktion(Konto.TRENNEN, { fragen = true }, Modifier.weight(1f).heightIn(min = FoodyMasse.tippflaeche), voll = false)
        } else {
            FoodyKnopf(Konto.JETZT, onJetzt, Modifier.weight(1f))
            FoodyKnopf(Konto.TRENNEN, { fragen = true }, Modifier.weight(1f), art = KnopfArt.UMRISS)
        }
    }
    if (fragen) {
        FoodyFrage(
            "Sync trennen?", "Dieses Gerät wird beim Server abgemeldet. Die Daten auf dem Gerät bleiben erhalten.",
            Verbinden.TRENNEN_BESTAETIGEN, onJa = { fragen = false; onTrennen() }, onNein = { fragen = false },
        )
    }
}

/**
 * Darstellung: zuerst der Stil. Bei Milchglas folgen Farbwelt und Modus wie bisher; bei einem anderen Stil die
 * Variante und dessen vier Akzente. Den Modus gibt es dort nicht, weil jeder Stil einen festen Grund hat. Im Edo
 * zuletzt der Schalter für den Shamisen-Ton beim Blättern.
 *
 * Die Kacheln von Stil und Farbe teilen sich die Breite der schmalsten Karte aller Stile (Seitenbreite ohne
 * [GLAS_INNEN]), nicht die der Karte des Stils: So stehen bei gleicher Fensterbreite und Schrift in jedem Stil gleich
 * viele in einer Reihe, auch ab 840 dp, wo die Seite schmaler als das Fenster ist.
 */
@Composable
internal fun DarstellungAbschnitt(
    z: EinstellungenZustand,
    onWahl: (Darstellung) -> Unit,
    onFarbwelt: (Farbwelt) -> Unit,
    onStil: (FoodyStil) -> Unit,
    onVariante: (StilVariante) -> Unit,
    onAkzent: (StilAkzent) -> Unit,
    onShamisen: (Boolean) -> Unit,
) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    DarstellungInhalt(z, maxWidth - GLAS_INNEN * 2, onWahl, onFarbwelt, onStil, onVariante, onAkzent, onShamisen)
}

/** Schalter für den Shamisen-Ton im Edo (Schritt 6b von ADR 0023). */
@Composable
private fun ShamisenSchalter(an: Boolean, onWechsel: (Boolean) -> Unit) =
    Schalter("Shamisen beim Blättern", "Ein gezupfter Ton, wenn die neue Seite liegt", an, onWechsel)

/** Inhalt von [DarstellungAbschnitt]; [rasterBreite] ist die Breite für die Kacheln von Stil und Farbe. */
@Composable
private fun DarstellungInhalt(
    z: EinstellungenZustand,
    rasterBreite: Dp,
    onWahl: (Darstellung) -> Unit,
    onFarbwelt: (Farbwelt) -> Unit,
    onStil: (FoodyStil) -> Unit,
    onVariante: (StilVariante) -> Unit,
    onAkzent: (StilAkzent) -> Unit,
    onShamisen: (Boolean) -> Unit,
) = Abschnitt(
    "Darstellung", sage = "Gestalt", edo = "Aussehen", bayrisch = "Wia’s ausschaut", grauen = "Der Schein", kreuzer = "Anzeige",
) {
    val stil = einstellungenStil()
    if (stil != null) {
        if (FoodyStil.Waehlbar.size > 1) {
            stil.Unterkopf("Stil")
            StilWahl(z.stil, z.variante, rasterBreite, onStil)
        }
        stil.Unterkopf("Variante")
        stil.Segmente(StilVariante.entries.map { it to z.stil.variantenName(it) }, z.variante, onVariante)
        Klein(variantenHinweis(z.stil, z.variante))
        // Beim Grauen gibt es keine Farbe zur Wahl (ADR 0022)
        z.stil.akzent(z.akzent)?.takeIf { z.stil.akzente.size > 1 }?.let { akzent ->
            stil.Unterkopf("Farbe")
            stil.Akzente(z.stil.akzente, akzent, onAkzent)
        }
        if (z.stil == FoodyStil.EDO) ShamisenSchalter(z.shamisen, onShamisen)
        return@Abschnitt
    }
    // Nur ein Stil zur Wahl (die übrigen ruhen, ADR 0024): keine Stilwahl, Farbe steht oben
    val stilwahl = FoodyStil.Waehlbar.size > 1
    if (stilwahl) {
        Text("Stil", style = MaterialTheme.typography.titleSmall, color = FoodyTheme.farben.text)
        StilWahl(z.stil, z.variante, rasterBreite, onStil)
    }
    val akzent = z.stil.akzent(z.akzent)
    if (akzent == null) {
        val oben = if (stilwahl) Modifier.padding(top = FoodyAbstaende.s1) else Modifier
        Text("Farbe", style = MaterialTheme.typography.titleSmall, color = FoodyTheme.farben.text, modifier = oben)
        FarbweltWahl(z.farbwelt, onFarbwelt)
        Klein("Gilt für Hauptfarbe, Verlauf und Glas.")
        Text("Modus", style = MaterialTheme.typography.titleSmall, color = FoodyTheme.farben.text, modifier = Modifier.padding(top = FoodyAbstaende.s1))
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
            listOf(Darstellung.SYSTEM to "System", Darstellung.HELL to "Hell", Darstellung.DUNKEL to "Dunkel").forEach { (d, text) ->
                FoodyChip(text, ausgewaehlt = d == z.darstellung, onKlick = { onWahl(d) }, rolle = Role.RadioButton)
            }
        }
    } else {
        Text("Variante", style = MaterialTheme.typography.titleSmall, color = FoodyTheme.farben.text, modifier = Modifier.padding(top = FoodyAbstaende.s1))
        Row(horizontalArrangement = Arrangement.spacedBy(FoodyAbstaende.s2)) {
            StilVariante.entries.forEach { v -> FoodyChip(z.stil.variantenName(v), ausgewaehlt = v == z.variante, onKlick = { onVariante(v) }) }
        }
        Klein(variantenHinweis(z.stil, z.variante))
        if (z.stil.akzente.size > 1) {
            Text("Farbe", style = MaterialTheme.typography.titleSmall, color = FoodyTheme.farben.text, modifier = Modifier.padding(top = FoodyAbstaende.s1))
            AkzentWahl(z.stil, akzent, rasterBreite, onAkzent)
        }
        if (z.stil == FoodyStil.EDO) ShamisenSchalter(z.shamisen, onShamisen)
    }
}

/** Satz unter der Variantenwahl; beim Grauen beschreibt er die zwei Gesichter (ADR 0022). */
internal fun variantenHinweis(stil: FoodyStil, variante: StilVariante): String = when {
    stil == FoodyStil.GRAUEN && variante == StilVariante.IMMERSIV -> "Die App als verwittertes Buch: Pergament, Tinte und Blut."
    stil == FoodyStil.GRAUEN -> "Das grüne Grauen: Sternenhimmel, Glut und Mondbogen."
    variante == StilVariante.IMMERSIV -> "Mit Muster, Verlauf und kräftigen Kanten."
    else -> "Farben und Schrift des Stils, schlicht."
}

/** Hinweis bei ungültigem Tagesziel: „500 bis 10.000 kcal“, aus den Grenzen des Speichers. */
internal val ZIEL_HINWEIS = "${ganzzahlDeutsch(TAGESZIEL_MIN)} bis ${ganzzahlDeutsch(TAGESZIEL_MAX)} kcal"

/**
 * Tagesziel als Zahlenfeld ([text] = das eigene; [fehler] zeigt [ZIEL_HINWEIS] am Feld), darunter der Schalter
 * „Tagesziel aus Sanitas“ mit seinem Stand. Gilt heute wirklich ein Ziel aus Sanitas, zeigt das Feld dessen Zahl und ist
 * gesperrt; das eigene bleibt gespeichert. Liefert Sanitas nichts, bleibt das eigene Feld bedienbar.
 */
@Composable
internal fun TageszielAbschnitt(
    text: String,
    fehler: Boolean,
    sanitas: SanitasAnzeige,
    onSanitas: (Boolean) -> Unit,
    onFertig: () -> Unit,
    onText: (String) -> Unit,
) = Abschnitt(
    "Tagesziel",
    sage = "Vitalität · Tagesziel",
    ohneKopfImStil = FoodyTheme.stil.stil != FoodyStil.ANIME,
) {
    einstellungenStil()?.let { stil ->
        stil.Ziel(text, fehler, onText, onFertig)
        return@Abschnitt
    }
    if (sanitas.kcal != null) SanitasZielFeld(sanitas.kcal) else EigenesZielFeld(text, fehler, onFertig, onText)
    Schalter(SanitasTexte.SCHALTER, SanitasTexte.INFO, sanitas.an, onSanitas)
    sanitas.text?.let { Klein(it) }
}

/** Das Ziel aus Sanitas: gesperrt, aber in lesbaren Farben, denn die Zahl gilt. */
@Composable
private fun SanitasZielFeld(kcal: Int) {
    val f = FoodyTheme.farben
    OutlinedTextField(
        kcal.toString(), {}, Modifier.fillMaxWidth(),
        enabled = false,
        label = { Text("Tagesziel") },
        suffix = { Text("kcal") },
        singleLine = true,
        supportingText = {
            Column {
                Text(SanitasTexte.AM_FELD)
                Text(zuckerHinweis(zuckerRichtwert(kcal)))
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            disabledTextColor = f.text, disabledLabelColor = f.nebentext, disabledSuffixColor = f.nebentext,
            disabledSupportingTextColor = f.nebentext,
        ),
    )
}

@Composable
private fun EigenesZielFeld(text: String, fehler: Boolean, onFertig: () -> Unit, onText: (String) -> Unit) {
    OutlinedTextField(
        text, onText, Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) onFertig() },
        label = { Text("Tagesziel") },
        suffix = { Text("kcal") },
        singleLine = true,
        isError = fehler,
        supportingText = {
            val zucker = zuckerZumZiel(text)
            if (fehler || zucker == null) {
                Text(if (fehler) ZIEL_HINWEIS else "Leer lassen = kein Ziel")
            } else {
                Column {
                    Text("Leer lassen = kein Ziel")
                    Text(zucker)
                }
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onFertig() }),
    )
}

/**
 * Zutatenkatalog: ganze Zeile mit Anzahl und „›“; darunter der Schalter „Online-Produktsuche“ (ganze Zeile tippbar) und
 * der Hinweis zum Sprechen (ADR 0031: Es hört die Tastatur zu, nicht Foody).
 */
@Composable
internal fun ZutatenAbschnitt(anzahl: Int?, onlineSuche: Boolean, onZutaten: () -> Unit, onOnlineSuche: (Boolean) -> Unit) = Abschnitt(
    "Zutaten",
    sage = "Wissen",
    ohneKopfImStil = FoodyTheme.stil.stil.let { it != FoodyStil.ANIME && it != FoodyStil.EDO },
) {
    val stil = einstellungenStil()
    if (stil != null) {
        stil.Verweis(
            stilText("Zutatenkatalog", grauen = "Verzeichnis der Substanzen", kreuzer = "Ressourcen-Datenbank"),
            anzahl?.let { if (FoodyTheme.stil.stil == FoodyStil.KREUZER) "$it EINTRÄGE" else "$it Zutaten" },
            onZutaten,
            anfang = null,
        )
    } else Row(
        Modifier.fillMaxWidth().heightIn(min = FoodyMasse.tippflaeche).clickable(role = Role.Button, onClick = onZutaten),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Zutatenkatalog", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = FoodyTheme.farben.text)
        anzahl?.let { Klein(it.toString()) }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = FoodyTheme.farben.text)
    }
    Schalter("Online-Produktsuche", "Open Food Facts; gesendet werden Produktnummer und Suchtext", onlineSuche, onOnlineSuche)
    Klein(
        "Sprechen statt tippen: Beim Eintragen in der Suche das Mikrofon der Tastatur antippen und „200 Gramm Skyr“ sagen. " +
            "Damit nichts das Handy verlässt, in der Tastatur die Offline-Spracherkennung für Deutsch laden.",
    )
    // CC BY 4.0 verlangt die Nennung des Herausgebers (ADR 0018), die ODbL die Quelle der Produktdaten (ADR 0026)
    Klein("Nährwerte zum Nachschlagen: Max Rubner-Institut (2025), Bundeslebensmittelschlüssel (BLS) 4.0, Lizenz CC BY 4.0")
    Klein("Produkte: $OPEN_FOOD_FACTS_LIZENZ")
}

/**
 * Fotoerkennung: Schalter „Foto erkennen“ (nur dieses Gerät), Stand des Modells, installieren bzw. ersetzen und
 * entfernen. Ohne Modell erscheint der Foto-Knopf im Tagebuch nicht.
 */
@Composable
internal fun FotoErkennungAbschnitt(
    z: EinstellungenZustand,
    onSchalter: (Boolean) -> Unit,
    onInstallieren: () -> Unit,
    onEntfernen: () -> Unit,
) = Abschnitt("Fotoerkennung", sage = "Die Seherin") {
    Schalter("Foto erkennen", "Läuft nur auf diesem Gerät; das Foto verlässt es nicht.", z.fotoErkennung, onSchalter)
    val bytes = z.modellBytes
    Satz(if (bytes != null) "Modell installiert · ${groesseText(bytes)}" else "Kein Modell installiert")
    if (bytes == null) Klein("Die beiden Modelldateien (Sprachteil und mmproj) einmal wählen, z. B. aus OpenCloud.")
    FoodyKnopf(
        when {
            z.laeuft == Aktion.MODELL_INSTALLIEREN -> "Läuft …"
            bytes != null -> "Modell ersetzen"
            else -> "Modell installieren"
        },
        onInstallieren, Modifier.fillMaxWidth(), art = if (bytes != null) KnopfArt.UMRISS else KnopfArt.PRIMAER, aktiv = z.laeuft == null,
    )
    if (bytes != null) {
        FoodyKnopf(
            if (z.laeuft == Aktion.MODELL_ENTFERNEN) "Läuft …" else "Modell entfernen", onEntfernen, Modifier.fillMaxWidth(),
            art = KnopfArt.UMRISS, aktiv = z.laeuft == null,
        )
    }
}

/** Rezepte als Markdown-Dateien übernehmen; das Blatt dazu kommt aus „Rezepte“ (über [onImport], `:app`). */
@Composable
internal fun RezepteAbschnitt(onImport: () -> Unit) = Abschnitt("Rezepte", sage = "Schriften") {
    Klein("Markdown-Dateien oder einen ganzen Ordner übernehmen, auch aus der OpenCloud-App.")
    FoodyKnopf("Markdown importieren", onImport, Modifier.fillMaxWidth(), art = KnopfArt.UMRISS)
}

@Composable
internal fun SicherungAbschnitt(z: EinstellungenZustand, onErstellen: () -> Unit, onWiederherstellen: () -> Unit) = Abschnitt(
    "Sicherung",
    sage = "Abschrift des Lagers",
) {
    Klein("Rezepte, Zutaten, Plan, Einkauf, Tagebuch, Fotos und die Angaben für die Referenzwerte als ZIP-Datei.")
    FoodyKnopf(
        if (z.laeuft == Aktion.ERSTELLEN) "Läuft …" else "Sicherung erstellen", onErstellen, Modifier.fillMaxWidth(),
        aktiv = z.laeuft == null,
    )
    FoodyKnopf(
        if (z.laeuft == Aktion.WIEDERHERSTELLEN) "Läuft …" else "Wiederherstellen", onWiederherstellen, Modifier.fillMaxWidth(),
        art = KnopfArt.UMRISS, aktiv = z.laeuft == null && !z.gesperrt,
    )
    if (z.gesperrt) Klein(ERST_TRENNEN)
}

/**
 * Daten: die Lücken-Liste (V10) mit Begriff, Anzahl und letztem Tag, höchstens [MAX_LUECKEN] Zeilen, und „Liste leeren“;
 * darunter „Alle Daten löschen“.
 */
@Composable
internal fun DatenAbschnitt(z: EinstellungenZustand, onLoeschen: () -> Unit, onSuchenLeeren: () -> Unit) = Abschnitt("Daten") {
    Satz("Erfolglose Suchen")
    if (z.erfolgloseSuchen.isEmpty()) {
        Klein("Noch keine. Hier steht, wonach du beim Eintragen gesucht und nichts davon gewählt hast.")
    } else {
        z.erfolgloseSuchen.take(MAX_LUECKEN).forEach { s ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(s.begriff, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = FoodyTheme.farben.text)
                Klein("${s.anzahl}× · ${s.zuletzt.format(TAG_MONAT)}")
            }
        }
        val mehr = z.erfolgloseSuchen.size - MAX_LUECKEN
        if (mehr > 0) Klein("und $mehr weitere")
        Klein("Nur auf diesem Gerät, damit du siehst, was Foody noch fehlt.")
        FoodyKnopf("Liste leeren", onSuchenLeeren, Modifier.fillMaxWidth(), art = KnopfArt.UMRISS)
    }
    FoodyKnopf(
        if (z.laeuft == Aktion.LOESCHEN) "Läuft …" else "Alle Daten löschen", onLoeschen, Modifier.fillMaxWidth(),
        art = KnopfArt.UMRISS, aktiv = z.laeuft == null && !z.gesperrt,
    )
    if (z.gesperrt) Klein(ERST_TRENNEN)
}

/** So viele erfolglose Suchen zeigt [DatenAbschnitt] höchstens. */
private const val MAX_LUECKEN = 15

private val TAG_MONAT = DateTimeFormatter.ofPattern("d.M.")

/**
 * Mahlzeit-Vorlagen (Regel 52): je Vorlage Name, Mahlzeit und Zahl der Lebensmittel, Umbenennen und Löschen (mit
 * Rückfrage). Angelegt werden sie im Tagebuch über das Menü einer Mahlzeit.
 */
@Composable
internal fun VorlagenAbschnitt(vorlagen: List<VorlageZeile>, onUmbenennen: (String, String) -> Unit, onLoeschen: (String) -> Unit) =
    Abschnitt("Mahlzeit-Vorlagen") {
        var umbenennen by rememberSaveable { mutableStateOf<String?>(null) }
        var loeschen by rememberSaveable { mutableStateOf<String?>(null) }
        if (vorlagen.isEmpty()) Klein("Noch keine. Im Tagebuch speichert das Menü ⋮ einer Mahlzeit sie als Vorlage.")
        vorlagen.forEach { v ->
            Row(Modifier.fillMaxWidth().heightIn(min = FoodyMasse.tippflaeche), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(v.name, style = MaterialTheme.typography.bodyLarge, color = FoodyTheme.farben.text)
                    Klein("${v.mahlzeit} · ${v.anzahl} Lebensmittel")
                }
                IconButton(onClick = { umbenennen = v.id }) {
                    Icon(Icons.Outlined.Edit, contentDescription = "${v.name} umbenennen", tint = FoodyTheme.farben.nebentext)
                }
                IconButton(onClick = { loeschen = v.id }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "${v.name} löschen", tint = FoodyTheme.farben.nebentext)
                }
            }
        }
        vorlagen.firstOrNull { it.id == umbenennen }?.let { v ->
            var name by rememberSaveable(v.id) { mutableStateOf(v.name) }
            AlertDialog(
                onDismissRequest = { umbenennen = null },
                title = { Text("Vorlage umbenennen") },
                text = { FoodyTextfeld("Name der Vorlage", name, satzanfangGross = true) { name = it } },
                confirmButton = {
                    FoodyKnopf("Speichern", { umbenennen = null; onUmbenennen(v.id, name) }, art = KnopfArt.TEXT, aktiv = name.isNotBlank())
                },
                dismissButton = { FoodyKnopf("Abbrechen", { umbenennen = null }, art = KnopfArt.TEXT) },
            )
        }
        vorlagen.firstOrNull { it.id == loeschen }?.let { v ->
            FoodyFrage(
                "Vorlage löschen?", "„${v.name}“ wird gelöscht. Was schon im Tagebuch steht, bleibt.", "Löschen",
                onJa = { loeschen = null; onLoeschen(v.id) }, onNein = { loeschen = null },
            )
        }
    }

@Composable
internal fun HinweiseAbschnitt() = Abschnitt("Hinweise") {
    Klein("Nährwerte sind rechnerische Näherungswerte und ersetzen keine ernährungsmedizinische Beratung.")
    Klein("Ohne verbundenen Server bleiben alle Daten auf diesem Gerät. Mit einem eigenen Server werden sie nur dorthin übertragen.")
}
