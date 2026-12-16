package de.foody.feature.einstellungen

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import de.foody.core.designsystem.stil.StilAkzent

/**
 * Die Einstellungen in einem ruhenden Stil (ADR 0025): Rahmen der Abschnitte, Zeilen, Schalter, Wahl-Leisten und
 * Tagesziel in der Form des Stils. Die Umsetzung liegt in `src/stile/` und wird nur mit `-Pfoody.stile` gebaut; sonst
 * liefert `einstellungenStil()` immer `null`, und die Seite zeigt Milchglas.
 */
internal interface EinstellungenStil {
    /** Ein Abschnitt: [titel] als Überschrift (`null` = ohne), TalkBack liest [beschreibung]; [sync] = Karte des Abgleichs. */
    @Composable
    fun Rahmen(titel: String?, beschreibung: String?, sync: Boolean, inhalt: @Composable ColumnScope.() -> Unit)

    /** Schriften einer Zeile: Titel und Info darunter. */
    @Composable
    fun zeilenSchrift(): Pair<TextStyle, TextStyle>

    /** Zeile mit Schalter; die ganze Zeile schaltet. */
    @Composable
    fun Schalter(titel: String, info: String?, an: Boolean, onWechsel: (Boolean) -> Unit)

    /** Zeile, die eine Seite öffnet; [anfang] steht links. */
    @Composable
    fun Verweis(titel: String, info: String?, onKlick: () -> Unit, anfang: (@Composable () -> Unit)?)

    /** Marke „verbunden“ vor der Zeile des Abgleichs. */
    @Composable
    fun VerbundenMarke()

    /** Kleine Überschrift über einer Wahl. */
    @Composable
    fun Unterkopf(text: String)

    /** Leiste mit Feldern zur Wahl (TalkBack: Optionsfelder). */
    @Composable
    fun <T> Segmente(optionen: List<Pair<T, String>>, gewaehlt: T, onWahl: (T) -> Unit)

    /** Die Akzente als Farbmuster in der Form des Stils. */
    @Composable
    fun Akzente(akzente: List<StilAkzent>, gewaehlt: StilAkzent, onWahl: (StilAkzent) -> Unit)

    /** Tagesziel mit − und +; leeres Feld = kein Ziel. */
    @Composable
    fun Ziel(text: String, fehler: Boolean, onText: (String) -> Unit, onFertig: () -> Unit)

    /** Knopf des Stils; [voll] = gefüllt. */
    @Composable
    fun Aktion(text: String, onKlick: () -> Unit, modifier: Modifier, voll: Boolean)
}
