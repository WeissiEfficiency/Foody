package de.foody.feature.einstellungen

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import de.foody.core.designsystem.komponenten.zeilenImStil
import de.foody.core.designsystem.stil.StilAktion
import de.foody.core.designsystem.stil.StilAkzent

/** Die Einstellungen im Stil, wenn er seine Zeilen zeigt (Stile R–V in Immersiv); sonst `null`. */
@Composable
internal fun einstellungenStil(): EinstellungenStil? = StilEinstellungen.takeIf { zeilenImStil() }

private object StilEinstellungen : EinstellungenStil {
    @Composable
    override fun Rahmen(titel: String?, beschreibung: String?, sync: Boolean, inhalt: @Composable ColumnScope.() -> Unit) =
        StilRahmen(titel, beschreibung, sync, inhalt)

    @Composable
    override fun zeilenSchrift(): Pair<TextStyle, TextStyle> = de.foody.feature.einstellungen.zeilenSchrift()

    @Composable
    override fun Schalter(titel: String, info: String?, an: Boolean, onWechsel: (Boolean) -> Unit) = SchalterZeile(titel, info, an, onWechsel)

    @Composable
    override fun Verweis(titel: String, info: String?, onKlick: () -> Unit, anfang: (@Composable () -> Unit)?) =
        VerweisZeile(titel, info, onKlick, anfang = anfang)

    @Composable
    override fun VerbundenMarke() = de.foody.feature.einstellungen.VerbundenMarke()

    @Composable
    override fun Unterkopf(text: String) = de.foody.feature.einstellungen.Unterkopf(text)

    @Composable
    override fun <T> Segmente(optionen: List<Pair<T, String>>, gewaehlt: T, onWahl: (T) -> Unit) =
        de.foody.feature.einstellungen.Segmente(optionen, gewaehlt, onWahl)

    @Composable
    override fun Akzente(akzente: List<StilAkzent>, gewaehlt: StilAkzent, onWahl: (StilAkzent) -> Unit) = AkzentReihe(akzente, gewaehlt, onWahl)

    @Composable
    override fun Ziel(text: String, fehler: Boolean, onText: (String) -> Unit, onFertig: () -> Unit) = ZielStil(text, fehler, onText, onFertig)

    @Composable
    override fun Aktion(text: String, onKlick: () -> Unit, modifier: Modifier, voll: Boolean) = StilAktion(text, onKlick, modifier, voll = voll)
}
