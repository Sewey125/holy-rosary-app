"""Synthesises the reminder's church bell: three strokes of a bronze bell, like the Angelus.

A bell's partials are not harmonic: hum (0.5), prime (1), minor-third tierce (1.2), quint (1.5),
nominal (2) and upper partials, each dying away at its own rate. Writes a WAV file.
Usage: python3 tools/bell.py out.wav
"""
import sys, wave
import numpy as np

RATE = 44100
FUND = 233.0  # B-flat, a deep church bell
PARTIALS = [  # (ratio, amplitude, decay per second)
    (0.50, 0.55, 0.35), (1.00, 0.80, 0.55), (1.19, 0.55, 0.80), (1.51, 0.25, 1.1),
    (2.00, 0.70, 0.95), (2.51, 0.25, 1.6), (2.66, 0.30, 1.8), (3.01, 0.22, 2.2),
    (4.03, 0.14, 3.0), (5.40, 0.08, 4.2),
]

def stroke(seconds, strength=1.0, seed=0):
    t = np.arange(int(RATE * seconds)) / RATE
    out = np.zeros_like(t)
    rng = np.random.default_rng(seed)
    for ratio, amp, decay in PARTIALS:
        f = FUND * ratio
        # each partial is a slightly split pair, which gives the slow shimmer of a real bell
        beat = rng.uniform(0.4, 1.6)
        phase = rng.uniform(0, 2 * np.pi)
        tone = np.sin(2 * np.pi * f * t + phase) + 0.6 * np.sin(2 * np.pi * (f + beat) * t)
        out += amp * tone * np.exp(-decay * t)
    # the clapper's strike: a very short, bright click
    strike = rng.normal(0, 1, len(t)) * np.exp(-t * 90) * 0.25
    out += np.convolve(strike, np.ones(6) / 6, mode="same")
    attack = np.clip(t / 0.004, 0, 1)
    return out * attack * strength

def main(path):
    total = 7.5
    song = np.zeros(int(RATE * total))
    for i, (start, strength) in enumerate([(0.0, 1.0), (1.6, 0.9), (3.2, 1.0)]):
        s = stroke(total - start, strength, seed=i)
        a = int(start * RATE)
        song[a:a + len(s)] += s
    fade = np.ones_like(song)
    n = int(RATE * 1.2)
    fade[-n:] = np.linspace(1, 0, n) ** 2
    song *= fade
    song = song / np.max(np.abs(song)) * 0.85
    data = (song * 32767).astype(np.int16)
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(data.tobytes())

if __name__ == "__main__":
    main(sys.argv[1])
