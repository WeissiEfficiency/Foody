package de.foody.core.designsystem.stil.grauen

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.versatz

/**
 * Das Blatt rollt sich um eine gedachte Walze vom rechten Rand her ein (AGSL). Für jeden Bildpunkt wird rückwärts
 * gesucht, welche Stelle des Blatts dort liegt, von oben nach unten: die umgeschlagene Rückseite (flach links der Walze
 * oder auf ihr), die Vorderseite auf der Walze, das flache Blatt; wo nichts liegt, fällt der Schatten der Rolle auf die
 * Seite darunter. Am Scheitel der Walze (von der Seite gesehen) ist das Blatt am dunkelsten, flach liegend ohne
 * Schatten, damit an den Übergängen keine Kante entsteht. [fortschritt] 0 = liegt flach, 1 = ganz umgeschlagen; die Walze wandert dabei vom rechten Rand bis
 * hinter den linken. Die Vorderseite wird auf [papier] gelegt, damit auch Seiten ohne eigenen Grund deckend sind.
 */
private const val BLATT_ROLLEN = """
uniform shader inhalt;
uniform float2 groesse;
uniform float fortschritt;
uniform float radius;
layout(color) uniform half4 papier;
layout(color) uniform half4 rueckseite;

const float PI = 3.14159265;

half4 vorn(float2 p, float dunkel) {
    half4 c = inhalt.eval(p);
    half3 farbe = c.rgb + papier.rgb * (1.0 - c.a);
    return half4(farbe * (1.0 - dunkel), 1.0);
}

half4 hinten(float2 p, float dunkel) {
    float rand = abs(p.y / groesse.y - 0.5) * 2.0;
    return half4(rueckseite.rgb * (1.0 - dunkel - 0.12 * rand * rand), 1.0);
}

half4 main(float2 p) {
    float w = groesse.x;
    float r = radius;
    // Nur auf dem Blatt: Der Effekt darf nicht über die Ränder malen (sonst Papier über der Kapitelmarke)
    if (p.x < 0.0 || p.y < 0.0 || p.x > w || p.y > groesse.y) return half4(0.0);
    float walze = w - fortschritt * (w + 2.2 * r);
    if (p.x < walze) {
        if (2.0 * walze - p.x + PI * r <= w) return hinten(p, 0.0);
        return vorn(p, 0.0);
    }
    if (p.x <= walze + r) {
        float a = asin(clamp((p.x - walze) / r, 0.0, 1.0));
        float b = PI - a;
        if (walze + b * r <= w) return hinten(p, 0.25 * (1.0 + cos(b)));
        if (walze + a * r <= w) return vorn(float2(walze + a * r, p.y), 0.35 * (1.0 - cos(a)));
    }
    float auf = clamp(fortschritt * 4.0, 0.0, 1.0) * clamp((1.0 - fortschritt) * 4.0, 0.0, 1.0);
    float schatten = 0.45 * auf * clamp(1.0 - (p.x - walze - r) / (0.25 * w), 0.0, 1.0);
    return half4(half3(0.118, 0.059, 0.02) * schatten, schatten);
}
"""

/** Halbmesser der Walze, gemessen an der Blattbreite (Skizze 2026-12-01: deutlich eingerollt). */
private const val WALZE = 0.16f

/** Rückseite im Necronomicon: etwas dunkler als das Pergament; im Ominösen fast schwarzes Grün wie das Blatt. */
private val RUECKSEITE_BUCH = Color(0xFFCBB892)
private val RUECKSEITE = Color(0xFF0D1411)

/**
 * Seite [seite] des [pager]s wird beim Blättern umgeschlagen wie ein Blatt im Buch (Schritt 2 von ADR 0023): Sie
 * bleibt liegen, statt mit dem Pager zu gleiten, und rollt sich vom rechten Rand her ein ([BLATT_ROLLEN]); die nächste
 * Seite liegt still darunter. Zurück rollt sich das vorige Blatt wieder auf. Das Blatt folgt dem Finger, losgelassen
 * schlägt der Pager es um oder legt es zurück.
 */
fun Modifier.umblaettern(pager: PagerState, seite: Int): Modifier = composed {
    val papier = FoodyTheme.farben.grund.toArgb()
    val rueckseite = (if (FoodyTheme.stil.grauenBuch) RUECKSEITE_BUCH else RUECKSEITE).toArgb()
    val shader = remember { RuntimeShader(BLATT_ROLLEN) }
    // Das gehende Blatt liegt oben; nur der Wechsel der Lage setzt neu zusammen, nicht jedes Bild beim Wischen
    val oben by remember(pager, seite) { derivedStateOf { pager.versatz(seite) >= 0f } }
    zIndex(if (oben) 1f else 0f).graphicsLayer {
        val versatz = pager.versatz(seite)
        if (versatz == 0f) return@graphicsLayer
        // Das Blatt bleibt am Ort, statt mit dem Pager zu gleiten
        translationX = versatz * size.width
        alpha = blattDeckkraft(versatz)
        if (versatz > 0f && versatz < 1f) {
            shader.setFloatUniform("groesse", size.width, size.height)
            shader.setFloatUniform("fortschritt", versatz)
            shader.setFloatUniform("radius", size.width * WALZE)
            shader.setColorUniform("papier", papier)
            shader.setColorUniform("rueckseite", rueckseite)
            renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "inhalt").asComposeRenderEffect()
        }
    }
}

/**
 * Deckkraft eines Blatts bei [versatz] (Seiten vom aktuellen Blatt entfernt, mit Bruchteil beim Wischen): Das gehende
 * Blatt bleibt deckend, bis es ganz umgeschlagen ist (es rollt sich aus dem Bild), das kommende liegt voll darunter.
 * Ein Blatt, das eine ganze Seite oder mehr entfernt liegt, ist unsichtbar; sonst schiene die vorbereitete Nachbarseite
 * unter einem kürzeren Blatt durch.
 */
internal fun blattDeckkraft(versatz: Float): Float = if (versatz > -1f && versatz < 1f) 1f else 0f

/**
 * Der Bund am linken Rand einer Buchseite ohne [GrauenSeite] (die Hauptseiten im Necronomicon): ein Schatten zur
 * Buchmitte und die feinen Kanten der gebundenen Seiten, über dem Inhalt (der hält dort ohnehin Rand).
 */
fun Modifier.grauenBund(): Modifier = drawWithContent {
    drawContent()
    val bund = 24.dp.toPx()
    drawRect(
        Brush.horizontalGradient(listOf(Color(0x5A28140A), Color(0x1E28140A), Color.Transparent), 0f, bund),
        size = Size(bund, size.height),
    )
    val kante = Color(0x5A5A3A1A)
    for (i in 1..5) {
        val x = i * 1.6.dp.toPx()
        drawLine(kante, Offset(x, 0f), Offset(x, size.height), 0.6.dp.toPx())
    }
}
