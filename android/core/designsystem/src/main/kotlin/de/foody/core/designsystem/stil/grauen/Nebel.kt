package de.foody.core.designsystem.stil.grauen

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.versatz
import kotlin.math.abs
import kotlin.math.floor

/**
 * Schwarzer Nebel über einer Seite (AGSL, Skizze 2026-12-02). [weg] 0..1 zwischen zwei Seiten: Bis zur Mitte quillt
 * der Nebel von rechts über die linke Seite, ab der Mitte gibt er die rechte frei und zieht nach links ab (zurück
 * gewischt läuft dasselbe rückwärts, der Nebel kommt dann von links). Die Kante franst über Wolkenrauschen aus, das mit
 * [zeit] wabert, und glimmt in [glimmen]; [huelle] blendet ihn am Anfang und Ende weich ein und aus.
 */
private const val NEBEL = """
uniform shader inhalt;
uniform float2 groesse;
uniform float weg;
uniform float zeit;
uniform float huelle;
layout(color) uniform half4 nacht;
layout(color) uniform half4 glimmen;

float zufall(float2 p) {
    return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453);
}

float rauschen(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(zufall(i), zufall(i + float2(1.0, 0.0)), u.x),
               mix(zufall(i + float2(0.0, 1.0)), zufall(i + float2(1.0, 1.0)), u.x), u.y);
}

float wolke(float2 p) {
    return rauschen(p) * 0.55 + rauschen(p * 2.1) * 0.28 + rauschen(p * 4.3) * 0.17;
}

half4 main(float2 p) {
    // Nur auf der Seite: Der Effekt darf nicht über die Ränder malen
    if (p.x < 0.0 || p.y < 0.0 || p.x > groesse.x || p.y > groesse.y) return half4(0.0);
    half4 c = inhalt.eval(p);
    float2 uv = p / groesse.x;
    float front = weg <= 0.5 ? 1.0 - weg * 2.9 : 1.45 - (weg - 0.5) * 2.9;
    float s = weg <= 0.5 ? uv.x - front : front - uv.x;
    float e = s + (wolke(uv * 5.0 + float2(zeit * 0.25, -zeit * 0.12)) - 0.5) * 0.55;
    float dicht = clamp(e * 3.2 + 0.5, 0.0, 1.0) * (0.9 + 0.1 * wolke(uv * 8.0 + float2(zeit * 0.4, 0.0))) * huelle;
    float glut = exp(-(e * 10.0) * (e * 10.0)) * (0.55 + 0.45 * wolke(uv * 11.0 + float2(-zeit * 0.6, zeit * 0.3))) * huelle;
    half4 r = half4(nacht.rgb, 1.0) * half(dicht) + c * half(1.0 - dicht);
    half g = half(clamp(glut * 0.4, 0.0, 1.0));
    return half4(r.rgb + glimmen.rgb * g, r.a + g * (1.0 - r.a));
}
"""

/** Weg zwischen den beiden Seiten um [versatz] (0 = linke Seite ganz, 1 = rechte ganz), gleich für beide. */
internal fun nebelWeg(versatz: Float): Float = versatz - floor(versatz)

/** Ob die Seite bei [versatz] unter dem Nebel zu sehen ist: die linke bis zur Mitte, die rechte ab der Mitte. */
internal fun nebelSichtbar(versatz: Float): Boolean = if (versatz >= 0f) versatz < 0.5f else versatz >= -0.5f

/** Stärke des Nebels auf dem Weg [weg]: in Ruhe keiner, ab einem Sechstel des Wegs voll, am Ende wieder keiner. */
internal fun nebelHuelle(weg: Float): Float = (minOf(weg, 1f - weg) * 6f).coerceIn(0f, 1f)

/**
 * Seite [seite] des [pager]s wechselt im Ominösen hinter schwarzem Nebel (Schritt 3 von ADR 0023): Beide Seiten bleiben
 * liegen, der Nebel quillt von der Wischseite über die alte, an seiner Kante glimmt es in der Zier des Stils, und er
 * lichtet sich auf der neuen. Losgelassen zieht der Pager ihn zu Ende oder zurück; solange gewischt wird, wabert er.
 */
fun Modifier.nebel(pager: PagerState, seite: Int): Modifier = composed {
    val nacht = FoodyTheme.farben.grund.toArgb()
    val glimmen = FoodyTheme.stil.zier.toArgb()
    val shader = remember { RuntimeShader(NEBEL) }
    val zeit = remember { mutableFloatStateOf(0f) }
    // Die Uhr läuft nur, solange die Seite unterwegs ist; gelesen wird sie erst beim Zeichnen. Bei „Animationen
    // entfernen“ steht sie (der Nebel folgt dann nur dem Finger), sonst als endlose Animation, auf die Tests nicht warten
    val unterwegs by remember(pager, seite) { derivedStateOf { abs(pager.versatz(seite)).let { it > 0f && it < 1f } } }
    LaunchedEffect(unterwegs) {
        if (!unterwegs || coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        while (true) withInfiniteAnimationFrameNanos { zeit.floatValue = (it / 1_000_000L % 100_000L) / 1000f }
    }
    graphicsLayer {
        val versatz = pager.versatz(seite)
        if (versatz == 0f) return@graphicsLayer
        // Die Seite bleibt am Ort, statt mit dem Pager zu gleiten
        translationX = versatz * size.width
        if (abs(versatz) >= 1f || !nebelSichtbar(versatz)) {
            alpha = 0f
            return@graphicsLayer
        }
        val weg = nebelWeg(versatz)
        shader.setFloatUniform("groesse", size.width, size.height)
        shader.setFloatUniform("weg", weg)
        shader.setFloatUniform("zeit", zeit.floatValue)
        shader.setFloatUniform("huelle", nebelHuelle(weg))
        shader.setColorUniform("nacht", nacht)
        shader.setColorUniform("glimmen", glimmen)
        renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "inhalt").asComposeRenderEffect()
    }
}
