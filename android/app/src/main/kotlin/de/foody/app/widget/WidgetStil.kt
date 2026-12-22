package de.foody.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import de.foody.app.R
import de.foody.core.data.DarstellungSpeicher
import de.foody.core.data.StilWahl
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.designsystem.token.Farbwelt
import de.foody.core.designsystem.R as DesignR

/**
 * Fläche eines Widgets: [farbe], Rand ([rand] `null` = keiner) mit [randBreite], Rundung [radius] und der
 * Versatzschatten (Anime, Immersiv). Maße in dp. [bild] liegt statt der Farbe auf der Fläche (Pergament im
 * Necronomicon); [farbe] bleibt die Farbe, gegen die Schrift lesbar sein muss.
 */
data class Flaeche(
    @ColorInt val farbe: Int,
    @ColorInt val rand: Int?,
    val randBreite: Float,
    val radius: Float,
    val schatten: Boolean,
    @DrawableRes val bild: Int? = null,
)

/**
 * Setzt [f] auf ein Widget-Layout mit den Flächen `widget_schatten`, `widget_rand` und `widget_knopf` übereinander:
 * eingefärbt über die Tönung, gerundet über den Umriss. `RemoteViews` kennen keine Szenen, nur diese Flächen.
 */
internal fun RemoteViews.flaecheAnwenden(f: Flaeche) {
    val dp = TypedValue.COMPLEX_UNIT_DIP
    val versatz = if (f.schatten) SCHATTEN_VERSATZ else 0f
    fun flaeche(id: Int, farbe: Int, radius: Float) {
        setViewVisibility(id, View.VISIBLE)
        setInt(id, "setBackgroundResource", R.drawable.widget_form)
        setColorStateList(id, "setBackgroundTintList", ColorStateList.valueOf(farbe))
        setViewOutlinePreferredRadius(id, radius, dp)
    }
    fun abstand(id: Int, links: Float, oben: Float, rechts: Float, unten: Float) {
        setViewLayoutMargin(id, RemoteViews.MARGIN_LEFT, links, dp)
        setViewLayoutMargin(id, RemoteViews.MARGIN_TOP, oben, dp)
        setViewLayoutMargin(id, RemoteViews.MARGIN_RIGHT, rechts, dp)
        setViewLayoutMargin(id, RemoteViews.MARGIN_BOTTOM, unten, dp)
    }
    if (f.schatten) {
        flaeche(R.id.widget_schatten, f.rand ?: f.farbe, f.radius)
        abstand(R.id.widget_schatten, versatz, versatz, 0f, 0f)
    }
    if (f.rand != null) {
        flaeche(R.id.widget_rand, f.rand, f.radius)
        abstand(R.id.widget_rand, 0f, 0f, versatz, versatz)
    }
    val rand = if (f.rand != null) f.randBreite else 0f
    flaeche(R.id.widget_knopf, f.farbe, (f.radius - rand).coerceAtLeast(0f))
    // Das Bild ersetzt die getönte Fläche; die Hülle setzt den Inhalt jedes Mal neu, es bleibt nichts stehen
    f.bild?.let { setInt(R.id.widget_knopf, "setBackgroundResource", it) }
    abstand(R.id.widget_knopf, rand, rand, rand + versatz, rand + versatz)
}

/** Linie unter den Zeilen einer Liste: keine, gepunktet, gestrichelt, durchgezogen oder jede Zeile als Pille (Anime). */
enum class Linie { KEINE, PUNKTE, STRICHE, VOLL, PILLE }

/**
 * Aussehen einer Daten-Karte (Einkauf, Woche, Heute) wie in den Widget-Entwürfen: [flaeche], Schrift [text], [neben]
 * für Nebentext, [akzent], Linienfarbe [linie] und -art, Schriftfamilien für Titel und Nebentext (Systemschriften:
 * `serif`, `sans-serif`, `monospace`). [immersiv]: die Wörter der Stile gelten.
 */
data class KartenAussehen(
    val stil: FoodyStil,
    val immersiv: Boolean,
    val flaeche: Flaeche,
    @ColorInt val text: Int,
    @ColorInt val neben: Int,
    @ColorInt val akzent: Int,
    @ColorInt val linie: Int,
    val linienArt: Linie,
    val titelSchrift: String?,
    val nebenSchrift: String?,
    /** Grauen im Necronomicon: Pergament, Tinte und Blut statt der grünen Tafel. */
    val buch: Boolean = false,
)

/** Akzent des gewählten Stils als ARGB; Milchglas hat keinen, dort gilt die Farbwelt. */
internal fun akzentVon(wahl: StilWahl): Int? = FoodyStil.ausName(wahl.stil).akzent(wahl.akzent)?.farbe?.toArgb()

/**
 * [farbe] als Text auf [flaeche]: unverändert, solange sie 4,5:1 hält, sonst in kleinen Schritten zu Schwarz bzw. Weiß
 * hin, wie `angleichen` in der App. Die Widgets haben eigene Flächen (Grauen bleibt auch in Ruhig dunkel), deshalb hier
 * gegen die Fläche des Widgets.
 */
@ColorInt
internal fun lesbarAuf(@ColorInt farbe: Int, @ColorInt flaeche: Int): Int {
    val richtung = if (ColorUtils.calculateLuminance(flaeche) > 0.5) Color.BLACK else Color.WHITE
    for (schritt in 0..50) {
        val c = ColorUtils.blendARGB(farbe, richtung, schritt / 50f)
        if (ColorUtils.calculateContrast(c, flaeche) >= TEXT_KONTRAST) return c
    }
    return richtung
}

private const val TEXT_KONTRAST = 4.55

/**
 * Karte im Stil [wahl]. Milchglas nimmt die Farbwelt aus den Einstellungen, hell oder dunkel wie das System, auf der
 * Glasfläche der App und mit der Rundung des Systems. [zettel]: Grauen zeigt den Einkauf auf vergilbtem Papier statt auf der
 * dunklen Tafel.
 */
fun kartenAussehen(context: Context, wahl: StilWahl, zettel: Boolean = false): KartenAussehen {
    val stil = FoodyStil.ausName(wahl.stil)
    val immersiv = StilVariante.ausName(wahl.variante).inszeniertFuer(stil)
    val akzent = akzentVon(wahl)
    if (stil == FoodyStil.MILCHGLAS || akzent == null) {
        val welt = Farbwelt.ausName(DarstellungSpeicher(context).farbweltAktuell()).werte(context.resources.configuration.isNightModeActive)
        val flaeche = welt.glas.toArgb()
        val radius = context.resources.getDimension(android.R.dimen.system_app_widget_background_radius) / context.resources.displayMetrics.density
        return KartenAussehen(
            FoodyStil.MILCHGLAS, false, Flaeche(flaeche, null, 0f, radius, false), lesbarAuf(welt.farben.text.toArgb(), flaeche),
            lesbarAuf(welt.farben.nebentext.toArgb(), flaeche), lesbarAuf(welt.farben.primaer.toArgb(), flaeche),
            ColorUtils.setAlphaComponent(welt.farben.text.toArgb(), 0x40), Linie.KEINE, null, null,
        )
    }
    val e = Entwurf(stil)
    val k = when (stil) {
        FoodyStil.SAGE -> KartenAussehen(
            stil, immersiv, Flaeche(e.oben, e.kante, 1f, 2f, false), e.text, e.neben, akzent, e.kante, Linie.KEINE, "serif", null,
        )
        FoodyStil.ANIME -> KartenAussehen(
            stil, immersiv, Flaeche(e.glas, e.kante, 3f, 22f, immersiv),
            e.text, ColorUtils.setAlphaComponent(e.text, 0xC0), akzent, e.kante, if (immersiv) Linie.PILLE else Linie.KEINE, "sans-serif-black", null,
        )
        FoodyStil.EDO -> KartenAussehen(
            stil, immersiv, Flaeche(e.glas, e.kante, 1f, 18f, false), e.text, e.neben, akzent, e.kante, Linie.PUNKTE, "serif", null,
        )
        FoodyStil.BAYRISCH -> KartenAussehen(
            stil, immersiv, Flaeche(e.glas, e.text, 2f, 22f, false), e.text, e.neben, akzent, e.linie, Linie.STRICHE, "serif", null,
        )
        // Necronomicon (ADR 0022): das ganze Widget ist Pergament, auch der Einkaufszettel
        FoodyStil.GRAUEN if wahl.variante == StilVariante.IMMERSIV.name -> {
            val b = Entwuerfe.buch
            KartenAussehen(
                stil, immersiv, Flaeche(b.grund, b.kante, 1.5f, 22f, false, DesignR.drawable.grauen_pergament),
                b.text, b.neben, BLUT, ColorUtils.setAlphaComponent(b.text, 0x4D), if (zettel) Linie.PUNKTE else Linie.VOLL, "serif", "monospace",
                buch = true,
            )
        }
        FoodyStil.GRAUEN -> if (zettel) {
            // Schrift des Pergaments, der Akzent als Tinte auf dem Zettel
            val p = Entwuerfe.pergament
            KartenAussehen(
                stil, immersiv, Flaeche(ZETTEL, ZETTEL_RAND, 1f, 22f, false),
                p.text, p.neben, lesbarAuf(akzent, ZETTEL), ColorUtils.setAlphaComponent(p.text, 0x4D), Linie.PUNKTE, "serif", "monospace",
            )
        } else {
            KartenAussehen(
                stil, immersiv, Flaeche(e.glas, akzent, 1f, 22f, false), e.text, e.neben, akzent, e.linie, Linie.VOLL, "serif", "monospace",
            )
        }
        else -> KartenAussehen(
            stil, immersiv, Flaeche(e.glas, e.kante, 1f, 22f, false), e.text, e.neben, akzent, e.linie, Linie.VOLL, "sans-serif-condensed", "monospace",
        )
    }
    // Schrift und Nebentext halten 4,5:1 auf der Fläche des Widgets, wie die App auf ihren Flächen
    return k.copy(text = lesbarAuf(k.text, k.flaeche.farbe), neben = lesbarAuf(k.neben, k.flaeche.farbe))
}

/**
 * Zeigt [ansicht] auf den Widgets [ids], in der Hülle `widget_huelle`: Der Inhalt wird jedes Mal entfernt und neu
 * eingesetzt. Bei gleichem Layout wendet der Launcher sonst nur die neuen Aufrufe auf die alten Views an, und was die
 * neue Ansicht nicht setzt (Stempel, Band, Zeilen, Farben), bliebe aus dem vorigen Stil oder den vorigen Daten stehen.
 */
internal fun AppWidgetManager.frischZeigen(context: Context, ids: IntArray, ansicht: (Context) -> RemoteViews) =
    updateAppWidget(ids, frischeHuelle(context, ansicht))

/**
 * [ansicht] in der Hülle, einmal hell und einmal dunkel gezeichnet. Das Layout der Hülle hat bei Nacht einen anderen
 * Platz (`layout-night`), der Launcher setzt nur das passende Bild ein: So folgt das Widget dem System, auch wenn die
 * App nicht läuft.
 */
internal fun frischeHuelle(context: Context, ansicht: (Context) -> RemoteViews): RemoteViews =
    RemoteViews(context.packageName, R.layout.widget_huelle).apply {
        for ((platz, dunkel) in listOf(R.id.widget_huelle_hell to false, R.id.widget_huelle_dunkel to true)) {
            removeAllViews(platz)
            addView(platz, ansicht(context.mitNacht(dunkel)))
        }
    }

/** Derselbe Kontext mit hellen bzw. dunklen Ressourcen, unabhängig vom System. */
private fun Context.mitNacht(dunkel: Boolean): Context {
    val nacht = if (dunkel) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
    val c = Configuration(resources.configuration)
    c.uiMode = (c.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or nacht
    return createConfigurationContext(c)
}

/** [text] in der Schriftfamilie [familie] (`null` = Standard), wahlweise fett – `RemoteViews` nehmen Spans mit. */
internal fun schrift(text: String, familie: String?, fett: Boolean = false): CharSequence {
    if (familie == null && !fett) return text
    return SpannableString(text).apply {
        familie?.let { setSpan(TypefaceSpan(it), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        if (fett) setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
}

/** Hintergrund einer Listenzeile für [art], eingefärbt mit [farbe]; der Abstand innen steckt im Bild. */
internal fun RemoteViews.zeilenLinie(id: Int, art: Linie, @ColorInt farbe: Int) {
    val bild = when (art) {
        Linie.KEINE -> return
        Linie.PUNKTE -> R.drawable.widget_linie_punkte
        Linie.STRICHE -> R.drawable.widget_linie_striche
        Linie.VOLL -> R.drawable.widget_linie_voll
        Linie.PILLE -> R.drawable.widget_pille
    }
    setInt(id, "setBackgroundResource", bild)
    setColorStateList(id, "setBackgroundTintList", ColorStateList.valueOf(farbe))
}
