package de.foody.feature.kochen

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.stil.kreuzer.Kreuzer
import de.foody.core.designsystem.stil.kreuzer.KreuzerMono
import de.foody.core.designsystem.stil.kreuzer.KreuzerTitel
import de.foody.feature.kochen.timer.LaufenderTimer
import kotlin.math.max

/** Test-Kennung des Timer-Bogens im Kreuzer. */
internal const val TIMER_BOGEN = "timer-bogen"

/** Wie voll der Bogen ist: Restzeit durch Dauer, zwischen 0 und 1; ohne bekannte Dauer voll. */
internal fun bogenAnteil(t: LaufenderTimer, jetzt: Long): Float {
    val dauer = t.dauerMs?.takeIf { it > 0 } ?: return if (t.abgelaufen(jetzt)) 0f else 1f
    return ((t.endeUm - jetzt).toFloat() / dauer).coerceIn(0f, 1f)
}

/**
 * Laufende Timer im Kreuzer (Immersiv, Entwurf `V-Kochen`): je Timer ein Bogen in Holo-Blau, der sich mit der Zeit
 * leert, die Restzeit in der Mitte, darunter der Name; das Kreuz beendet ihn bzw. tippt einen abgelaufenen weg.
 * Viele Timer laufen nebeneinander und lassen sich seitlich schieben.
 */
@Composable
internal fun TimerBoegen(timer: List<LaufenderTimer>, rezeptId: String?, jetzt: Long, onEntfernen: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        timer.sortedBy { it.endeUm }.forEach { t ->
            val titel = if (t.rezeptId == rezeptId) t.label else "${t.rezeptName}: ${t.label}"
            TimerBogen(t, titel, jetzt) { onEntfernen(t.id) }
        }
    }
}

@Composable
private fun TimerBogen(t: LaufenderTimer, titel: String, jetzt: Long, onEntfernen: () -> Unit) {
    val f = FoodyTheme.farben
    val zier = FoodyTheme.stil.zier
    val abgelaufen = t.abgelaufen(jetzt)
    val anteil = bogenAnteil(t, jetzt)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // Bogen, Zeit und Name liest TalkBack zusammen wie in der Leiste
        Column(Modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.testTag(TIMER_BOGEN)
                    .drawBehind {
                        val strich = 5.dp.toPx()
                        val d = size.minDimension - strich
                        val ecke = Offset((size.width - d) / 2, (size.height - d) / 2)
                        drawArc(zier.copy(alpha = 0.2f), 0f, 360f, false, ecke, Size(d, d), style = Stroke(strich))
                        drawArc(zier, -90f, 360f * anteil, false, ecke, Size(d, d), style = Stroke(strich))
                    }
                    .quadratisch()
                    .sizeIn(minWidth = 96.dp, minHeight = 96.dp)
                    .padding(18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (abgelaufen) "0:00" else restzeit(t.endeUm - jetzt),
                    style = Kreuzer.titel(KreuzerTitel.TITEL),
                    color = if (abgelaufen) f.primaer else f.text,
                )
            }
            Text(
                if (abgelaufen) "$titel · abgelaufen" else titel,
                Modifier.widthIn(max = 140.dp).padding(top = 4.dp),
                style = Kreuzer.mono(KreuzerMono.KLEIN),
                color = if (abgelaufen) f.primaer else f.nebentext,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onEntfernen, Modifier.semantics { contentDescription = "Timer ${t.label} beenden" }) {
            Text("✕", Modifier.clearAndSetSemantics {}, style = Kreuzer.mono(KreuzerMono.ZEILE), color = f.text)
        }
    }
}

/** Macht das Element quadratisch mit der größeren Seite, der Inhalt mittig – Platz für den runden Bogen. */
private fun Modifier.quadratisch() = layout { messbar, grenzen ->
    val p = messbar.measure(grenzen)
    val seite = max(p.width, p.height)
    layout(seite, seite) { p.place((seite - p.width) / 2, (seite - p.height) / 2) }
}
