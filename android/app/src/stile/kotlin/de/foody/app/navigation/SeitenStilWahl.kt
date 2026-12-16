package de.foody.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.glas.FoodyHintergrund
import de.foody.core.designsystem.komponenten.seiteLiegt
import de.foody.core.designsystem.stil.FoodyStil
import de.foody.core.designsystem.stil.anime.AnimeWechsel
import de.foody.core.designsystem.stil.anime.animeBuehne
import de.foody.core.designsystem.stil.anime.animeWechsel
import de.foody.core.designsystem.stil.anime.rememberAnimeWechsel
import de.foody.core.designsystem.stil.bayrisch.fensterlaeden
import de.foody.core.designsystem.stil.edo.EdoWechsel
import de.foody.core.designsystem.stil.edo.LocalSeitenklang
import de.foody.core.designsystem.stil.edo.Seitenklang
import de.foody.core.designsystem.stil.edo.edoBuehne
import de.foody.core.designsystem.stil.edo.edoWechsel
import de.foody.core.designsystem.stil.edo.rememberEdoWechsel
import de.foody.core.designsystem.stil.edo.rememberShamisen
import de.foody.core.designsystem.stil.grauen.grauenBund
import de.foody.core.designsystem.stil.grauen.nebel
import de.foody.core.designsystem.stil.grauen.umblaettern
import de.foody.core.designsystem.stil.kreuzer.KreuzerWechsel
import de.foody.core.designsystem.stil.kreuzer.kreuzerBuehne
import de.foody.core.designsystem.stil.kreuzer.kreuzerWechsel
import de.foody.core.designsystem.stil.kreuzer.rememberKreuzerWechsel
import de.foody.core.designsystem.stil.sage.wandteppich
import de.foody.core.designsystem.stil.sage.wandteppichWand

/** Das Blättern im gewählten Stil; `null` in Milchglas (dort der normale [seitenUebergang]). */
@Composable
internal fun seitenStil(pager: PagerState): SeitenStil? {
    val s = FoodyTheme.stil
    return when {
        s.grauenBuch -> GrauenBuchSeiten
        s.stil == FoodyStil.GRAUEN -> OminoeseSeiten
        s.stil == FoodyStil.SAGE -> SageSeiten
        s.stil == FoodyStil.ANIME -> rememberAnimeWechsel(pager).let { remember(it) { AnimeSeiten(it) } }
        s.stil == FoodyStil.EDO -> {
            val art = rememberEdoWechsel(pager)
            val klang = LocalSeitenklang.current
            remember(art, klang) { EdoSeiten(art, klang) }
        }
        s.stil == FoodyStil.BAYRISCH -> BayrischSeiten
        s.stil == FoodyStil.KREUZER -> rememberKreuzerWechsel(pager).let { remember(it) { KreuzerSeiten(it) } }
        else -> null
    }
}

/** Shamisen beim Blättern im Edo: erst geladen, wenn [an]. */
@Composable
internal fun StilKlang(an: Boolean, inhalt: @Composable () -> Unit) {
    val klang = if (an) rememberShamisen() else null
    CompositionLocalProvider(LocalSeitenklang provides klang, content = inhalt)
}

/** Das Necronomicon: Seiten blättern um, mit Bund in der Mitte. */
private object GrauenBuchSeiten : SeitenStil {
    @Composable
    override fun buehne(pager: PagerState): Modifier = Modifier

    @Composable
    override fun Seite(pager: PagerState, seite: Int, inhalt: @Composable () -> Unit) =
        FoodyHintergrund(Modifier.umblaettern(pager, seite).grauenBund()) { inhalt() }
}

/** Ominös: die Seite löst sich in Nebel. */
private object OminoeseSeiten : SeitenStil {
    @Composable
    override fun buehne(pager: PagerState): Modifier = Modifier

    @Composable
    override fun Seite(pager: PagerState, seite: Int, inhalt: @Composable () -> Unit) =
        Box(Modifier.fillMaxSize().nebel(pager, seite)) { inhalt() }
}

/** Sage: Wandteppiche vor einer Wand; der Teppich braucht einen deckenden Grund, sonst schiene die Wand durch. */
private object SageSeiten : SeitenStil {
    @Composable
    override fun buehne(pager: PagerState): Modifier = Modifier.wandteppichWand(pager)

    @Composable
    override fun Seite(pager: PagerState, seite: Int, inhalt: @Composable () -> Unit) =
        FoodyHintergrund(Modifier.wandteppich(pager, seite)) { inhalt() }
}

private class AnimeSeiten(private val art: State<AnimeWechsel>) : SeitenStil {
    @Composable
    override fun buehne(pager: PagerState): Modifier = Modifier.animeBuehne(pager, art)

    @Composable
    override fun Seite(pager: PagerState, seite: Int, inhalt: @Composable () -> Unit) =
        FoodyHintergrund(Modifier.animeWechsel(pager, seite, art)) { inhalt() }
}

private class EdoSeiten(private val art: State<EdoWechsel>, private val klang: Seitenklang?) : SeitenStil {
    @Composable
    override fun buehne(pager: PagerState): Modifier = Modifier.edoBuehne(pager, art)

    @Composable
    override fun Seite(pager: PagerState, seite: Int, inhalt: @Composable () -> Unit) =
        Box(Modifier.fillMaxSize().edoWechsel(pager, seite, art)) { inhalt() }

    override fun geblaettert(seite: Int) {
        klang?.zupfen(seite)
    }
}

/** Bayrisch: Fensterläden hinter der Seite, die Seite selbst liegt still. */
private object BayrischSeiten : SeitenStil {
    @Composable
    override fun buehne(pager: PagerState): Modifier = Modifier.fensterlaeden(pager)

    @Composable
    override fun Seite(pager: PagerState, seite: Int, inhalt: @Composable () -> Unit) =
        Box(Modifier.fillMaxSize().seiteLiegt(pager, seite)) { inhalt() }
}

/** Kreuzer: Die stürzende Seite braucht ihren eigenen Sternengrund. */
private class KreuzerSeiten(private val art: State<KreuzerWechsel>) : SeitenStil {
    @Composable
    override fun buehne(pager: PagerState): Modifier = Modifier.kreuzerBuehne(pager, art)

    @Composable
    override fun Seite(pager: PagerState, seite: Int, inhalt: @Composable () -> Unit) =
        FoodyHintergrund(Modifier.kreuzerWechsel(pager, seite, art)) { inhalt() }
}
