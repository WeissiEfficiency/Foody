package de.foody.app.widget

import android.content.Context
import android.graphics.Color
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import de.foody.app.R
import de.foody.core.data.StilWahl
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.StilVariante
import de.foody.core.designsystem.R as DesignR

/** Welcher Knopf: „Scannen“ oder „KI-Foto“. */
enum class KnopfArt { SCAN, FOTO }

/**
 * Aussehen eines Knopf-Widgets im gewählten Stil, wie in den Widget-Entwürfen: Fläche, Schrift- und Symbolfarbe, Rand
 * ([rand] `null` = keiner) mit [randBreite], Rundung [radius] und der Versatzschatten (Anime, Immersiv). [text] ersetzt
 * das Wort des Knopfs (Sage „SIEGEL“, Anime „SCAN!“), `null` = „Scannen“ bzw. „Foto“. Farben als ARGB, Maße in dp.
 */
data class KnopfAussehen(
    val flaeche: Int,
    val inhalt: Int,
    val symbol: Int,
    val rand: Int?,
    val randBreite: Float,
    val radius: Float,
    val schatten: Boolean,
    val text: String?,
    /** Bild statt der Fläche (Pergament im Necronomicon). */
    val bild: Int? = null,
)

/** Versatz des Schattens (Anime) in dp. */
internal const val SCHATTEN_VERSATZ = 4f

/**
 * Aussehen für [wahl]; Milchglas wie die Daten-Karten ([kartenAussehen]), das Symbol in der Farbe der Farbwelt. Die
 * Wörter der Stile gelten nur in Immersiv; Ruhig behält Farben und Form, aber ohne Schatten.
 */
fun knopfAussehen(context: Context, wahl: StilWahl, art: KnopfArt): KnopfAussehen {
    val stil = FoodyStil.ausName(wahl.stil)
    val immersiv = StilVariante.ausName(wahl.variante).inszeniertFuer(stil)
    val akzent = stil.akzent(wahl.akzent)?.farbe?.toArgb()
    if (stil == FoodyStil.MILCHGLAS || akzent == null) {
        return kartenAussehen(context, wahl).let { KnopfAussehen(it.flaeche.farbe, it.text, it.akzent, null, 0f, it.flaeche.radius, false, null) }
    }
    val scan = art == KnopfArt.SCAN
    return when (stil) {
        // Q: dunkle Fläche mit feinem Goldrand, Cinzel-Wörter des Entwurfs
        FoodyStil.SAGE -> KnopfAussehen(
            Entwuerfe.sage.oben, Entwuerfe.sage.text, akzent, Entwuerfe.sage.kante, 1f, 4f, false,
            if (immersiv) (if (scan) "SIEGEL" else "DEUTEN") else null,
        )
        // R: Türkis und Gelb mit Tintenrand und Versatzschatten
        FoodyStil.ANIME -> KnopfAussehen(
            if (scan) ANIME_TUERKIS else ANIME_GELB, TINTE, TINTE, TINTE, 2.5f, 18f, immersiv,
            if (immersiv) (if (scan) "SCAN!" else "FOTO!") else null,
        )
        // S: Tusche-Fläche mit Papierschrift, Symbol im Zinnober
        FoodyStil.EDO -> KnopfAussehen(Entwuerfe.edo.text, Entwuerfe.edo.glas, akzent, null, 0f, 18f, false, null)
        // T: Himmelblau mit dunklem Rand, weiße Schrift
        FoodyStil.BAYRISCH -> KnopfAussehen(akzent, Color.WHITE, Color.WHITE, Entwuerfe.bayrisch.text, 2f, 22f, false, null)
        // U im Necronomicon: Pergament mit brauner Kante, Tinte und ein Symbol in Blut
        FoodyStil.GRAUEN if wahl.variante == StilVariante.IMMERSIV.name -> KnopfAussehen(
            Entwuerfe.buch.grund, Entwuerfe.buch.text, BLUT, Entwuerfe.buch.kante, 1.5f, 22f, false, null, DesignR.drawable.grauen_pergament,
        )
        // U in Ominös: dunkle Karte mit Glutrand
        FoodyStil.GRAUEN -> KnopfAussehen(Entwuerfe.grauen.glas, Entwuerfe.grauen.text, akzent, akzent, 1f, 22f, false, null)
        // V: Amberfläche mit dunkler Schrift
        FoodyStil.KREUZER -> KnopfAussehen(akzent, AUF_AMBER, AUF_AMBER, null, 0f, 22f, false, null)
    }
}

/** Setzt [a] auf die Ansicht eines Knopf-Widgets (Layout mit Schatten, Rand und Knopf übereinander). */
internal fun RemoteViews.stilAnwenden(a: KnopfAussehen) {
    flaecheAnwenden(Flaeche(a.flaeche, a.rand, a.randBreite, a.radius, a.schatten, a.bild))
    setTextColor(R.id.widget_text, a.inhalt)
    setInt(R.id.widget_symbol, "setColorFilter", a.symbol)
    a.text?.let { setTextViewText(R.id.widget_text, it) }
}
