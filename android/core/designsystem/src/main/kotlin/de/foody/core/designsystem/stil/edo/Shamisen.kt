package de.foody.core.designsystem.stil.edo

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import de.foody.core.designsystem.R

/** Ein Klang beim Blättern: [zupfen], wenn die Hauptseite [kapitel] (0 Heute … 3 Einkauf) zur Ruhe gekommen ist. */
fun interface Seitenklang {
    fun zupfen(kapitel: Int)
}

/** Der Klang beim Blättern, falls eingeschaltet (Edo: [rememberShamisen]); `null` = still. */
val LocalSeitenklang = staticCompositionLocalOf<Seitenklang?> { null }

/** Töne der Kapitel (Hz), wie in der Skizze vom 2026-12-03: E, A, H, D. */
private val TOENE = floatArrayOf(329.6f, 440f, 493.9f, 587.3f)

/** Wie schnell der Ton (gestimmt auf den ersten) für [kapitel] abgespielt wird, damit er dessen Ton trifft. */
internal fun shamisenRate(kapitel: Int): Float = TOENE[kapitel.coerceIn(TOENE.indices)] / TOENE[0]

/**
 * Der Shamisen-Ton im Edo (Schritt 6b von ADR 0023): ein gezupfter Ton, selbst berechnet
 * (`werkzeuge/shamisen_erzeugen.py`), einmal geladen und mit [SoundPool] je Kapitel in eigener Höhe gespielt. Er
 * läuft als Bedienton (`USAGE_ASSISTANCE_SONIFICATION`): Lautlos und Vibrieren schalten ihn mit stumm.
 */
@Composable
fun rememberShamisen(): Seitenklang {
    val kontext = LocalContext.current.applicationContext
    val klang = remember { ShamisenKlang(kontext) }
    DisposableEffect(klang) { onDispose { klang.freigeben() } }
    return klang
}

private class ShamisenKlang(kontext: Context) : Seitenklang {
    private val pool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val ton = pool.load(kontext, R.raw.edo_shamisen, 1)

    // Noch nicht geladen: play() gibt 0 zurück und bleibt still
    override fun zupfen(kapitel: Int) {
        pool.play(ton, 0.8f, 0.8f, 1, 0, shamisenRate(kapitel))
    }

    fun freigeben() = pool.release()
}
