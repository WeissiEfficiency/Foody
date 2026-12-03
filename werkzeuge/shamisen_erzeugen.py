"""Erzeugt den Shamisen-Ton des Edo-Stils als WAV (selbst berechnet, keine Aufnahme, keine Lizenz).

Plan „Seiten wischen“, Schritt 6b: ein gezupfter Ton nach Karplus-Strong, wie in der Skizze vom 2026-12-03. Eine
Saite aus Rauschen, die sich durch Mitteln über eine Periode beruhigt; das Schnarren der Shamisen („Sawari“) als weiche
Begrenzung am Anfang, der Anschlag des Plektrums („Bachi“) als kurzer Rauschstoß. Danach ein Hochpass (180 Hz) und
eine Anhebung um 2,6 kHz für den hellen, trockenen Klang. Der Ton steht etwa auf E4 (die Periode ist ganzzahlig,
also knapp darüber); die App spielt ihn für die anderen Kapitel schneller ab (`SoundPool`-Rate bis 1,8).

Aufruf (aus dem Wurzelordner): python werkzeuge/shamisen_erzeugen.py
Ergebnis: android/core/designsystem/src/main/res/raw/edo_shamisen.wav (Mono, 22 050 Hz, 16 Bit)
"""

import math
import wave
from pathlib import Path

import numpy as np

RATE = 22050
GRUNDTON = 329.6  # E4
DAUER = 1.0  # Sekunden; nach einer halben Sekunde ist der Ton fast verklungen
ZIEL = Path(__file__).resolve().parent.parent / "android/core/designsystem/src/main/res/raw/edo_shamisen.wav"

zufall = np.random.default_rng(1603)  # Beginn der Edo-Zeit


def saite(frequenz: float) -> np.ndarray:
    """Karplus-Strong: Rauschen in einem Ring von einer Periode, bei jedem Umlauf gemittelt und leicht gedämpft."""
    laenge = int(RATE * DAUER)
    periode = int(RATE / frequenz)
    ring = zufall.uniform(-1, 1, periode)
    ring[int(periode * 0.35):] *= 0.4  # nahe am Steg gezupft: mehr Obertöne
    aus = np.empty(laenge)
    k = 0
    for i in range(laenge):
        v = ring[k]
        ring[k] = (v * 0.62 + ring[(k + 1) % periode] * 0.38) * 0.996
        k = (k + 1) % periode
        # Sawari: Die Saite schnarrt am Anfang an der Kante des Halses
        aus[i] = v + math.copysign(min(abs(v), 0.18), v) * 0.35 * math.exp(-i / (RATE * 0.25))
    return aus


def bachi(laenge: int) -> np.ndarray:
    """Der Anschlag des Plektrums: 12 ms Rauschen, das abklingt."""
    n = int(RATE * 0.012)
    stoss = np.zeros(laenge)
    stoss[:n] = zufall.uniform(-1, 1, n) * 0.7 * (1 - np.arange(n) / n)
    return stoss


def biquad(x: np.ndarray, b: tuple, a: tuple) -> np.ndarray:
    """Ein Filter zweiter Ordnung (Direktform I), a[0] = 1."""
    y = np.zeros_like(x)
    x1 = x2 = y1 = y2 = 0.0
    for i, xi in enumerate(x):
        yi = b[0] * xi + b[1] * x1 + b[2] * x2 - a[1] * y1 - a[2] * y2
        x2, x1, y2, y1 = x1, xi, y1, yi
        y[i] = yi
    return y


def hochpass(f: float, q: float = 0.707):
    w = 2 * math.pi * f / RATE
    al = math.sin(w) / (2 * q)
    c = math.cos(w)
    a0 = 1 + al
    return ((1 + c) / 2 / a0, -(1 + c) / a0, (1 + c) / 2 / a0), (1, -2 * c / a0, (1 - al) / a0)


def glocke(f: float, db: float, q: float = 1.0):
    w = 2 * math.pi * f / RATE
    al = math.sin(w) / (2 * q)
    c = math.cos(w)
    g = 10 ** (db / 40)
    a0 = 1 + al / g
    return ((1 + al * g) / a0, -2 * c / a0, (1 - al * g) / a0), (1, -2 * c / a0, (1 - al / g) / a0)


def main() -> None:
    ton = saite(GRUNDTON)
    t = np.arange(len(ton))
    ton = (ton * 0.8 + bachi(len(ton))) * np.exp(-t / (RATE * 0.55))
    ton = biquad(ton, *hochpass(180))
    ton = biquad(ton, *glocke(2600, 6))
    # Ausklingen ohne Knacken, dann auf −3 dBFS
    aus = int(RATE * 0.15)
    ton[-aus:] *= np.linspace(1, 0, aus)
    ton *= 0.708 / np.max(np.abs(ton))
    ZIEL.parent.mkdir(parents=True, exist_ok=True)
    with wave.open(str(ZIEL), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes((ton * 32767).astype("<i2").tobytes())
    print(f"{ZIEL} ({ZIEL.stat().st_size // 1024} KB)")


if __name__ == "__main__":
    main()
