#!/usr/bin/env python3
"""Generates every WAV in res/raw. Deterministic, stdlib only, 44.1 kHz mono.

The game ships generated audio on purpose: no licensed samples, tiny APK and every
sound can be tuned from this one file.  Loops use integer numbers of cycles so the
seam is inaudible.
"""
import math
import os
import random
import struct
import wave

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "raw")


def write(name, samples, gain=0.9):
    peak = max(1e-6, max(abs(s) for s in samples))
    scale = gain / peak
    data = b"".join(struct.pack("<h", int(max(-1.0, min(1.0, s * scale)) * 32767)) for s in samples)
    path = os.path.join(OUT, name + ".wav")
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(data)
    print(f"{name:14s} {len(samples)/SR:5.2f}s {len(data)//1024:4d} KB")


def loop_table(duration, partials, noise=0.0, noise_cut=0.12, mod=None):
    """Sum of sinusoids with integer cycles -> seamless loop."""
    n = int(duration * SR)
    cycles = [(int(freq * duration), amp, phase) for freq, amp, phase in partials]
    rng = random.Random(7)
    noise_samples = [rng.uniform(-1, 1) for _ in range(n // 3 + 1)]
    out = []
    lp = 0.0
    for i in range(n):
        t = i / SR
        v = 0.0
        for cyc, amp, phase in cycles:
            v += amp * math.sin(2 * math.pi * cyc * (i / n) + phase)
        if noise:
            lp += noise_cut * (noise_samples[(i // 3) % len(noise_samples)] - lp)
            v += noise * lp
        if mod:
            v *= mod(t)
        out.append(v)
    return out


def env(t, attack=0.01, decay=0.2, sustain=0.0, release=0.3, length=1.0):
    if t < attack:
        return t / attack
    if t < attack + decay:
        return 1.0 - (1.0 - sustain) * (t - attack) / decay
    if t < length - release:
        return sustain
    return max(0.0, sustain * (length - t) / max(1e-4, release))


def tone(freq, dur, amp=1.0, wave_fn=math.sin, sweep=0.0):
    n = int(dur * SR)
    out = []
    phase = 0.0
    for i in range(n):
        t = i / SR
        f = freq + sweep * t
        phase += 2 * math.pi * f / SR
        out.append(amp * wave_fn(phase))
    return out


def mix(*tracks):
    n = max(len(t) for t in tracks)
    out = [0.0] * n
    for track in tracks:
        for i, v in enumerate(track):
            out[i] += v
    return out


def pad(track, seconds):
    return track + [0.0] * int(seconds * SR)


def noise_burst(dur, cut=0.25, amp=1.0):
    n = int(dur * SR)
    rng = random.Random(11)
    out = []
    lp = 0.0
    hp = 0.0
    for i in range(n):
        x = rng.uniform(-1, 1)
        lp += cut * (x - lp)
        out.append(amp * lp)
    return out


def pluck(freq, dur, amp=1.0, decay=6.0):
    n = int(dur * SR)
    return [amp * math.sin(2 * math.pi * freq * i / SR) * math.exp(-decay * i / n) for i in range(n)]


def build_engine_low():
    # Firing pulses and a warm sub.  Modulated at 30 Hz for the lumpy idle.
    base = loop_table(2.0, [
        (45, 0.55, 0.0), (90, 0.35, 0.4), (135, 0.18, 1.1),
        (180, 0.10, 2.2), (270, 0.05, 0.7)
    ], noise=0.20, noise_cut=0.05,
        mod=lambda t: 0.72 + 0.28 * math.sin(2 * math.pi * 30 * t + 0.8))
    return base


def build_engine_hi():
    return loop_table(2.0, [
        (180, 0.42, 0.2), (270, 0.26, 1.3), (360, 0.18, 2.4),
        (540, 0.10, 0.9), (720, 0.05, 1.8)
    ], noise=0.08, noise_cut=0.25,
        mod=lambda t: 0.65 + 0.35 * math.sin(2 * math.pi * 60 * t))


def build_wind():
    return loop_table(2.0, [
        (120, 0.08, 0.0), (240, 0.05, 1.2), (480, 0.03, 2.1)
    ], noise=0.85, noise_cut=0.09,
        mod=lambda t: 0.55 + 0.45 * math.sin(2 * math.pi * 0.5 * t))


def build_skid():
    return loop_table(1.5, [
        (420, 0.35, 0.0), (630, 0.22, 1.7), (840, 0.12, 0.4),
        (1260, 0.06, 2.2)
    ], noise=0.55, noise_cut=0.35,
        mod=lambda t: 0.55 + 0.45 * math.sin(2 * math.pi * 3 * t))


def build_coin():
    n = int(0.22 * SR)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        f = 980 if t < 0.06 else 1480
        a = math.exp(-14 * t) if t < 0.06 else 0.55 * math.exp(-16 * (t - 0.06))
        out[i] = a * (math.sin(2 * math.pi * f * t) + 0.35 * math.sin(4 * math.pi * f * t))
    return out


def build_crash():
    n = int(0.72 * SR)
    rng = random.Random(5)
    out = [0.0] * n
    lp = 0.0
    for i in range(n):
        t = i / SR
        x = rng.uniform(-1, 1)
        lp += 0.16 * (x - lp)
        thump = math.sin(2 * math.pi * (70 - 30 * t) * t) * math.exp(-7 * t)
        metal = math.sin(2 * math.pi * 1180 * t) * math.exp(-9 * t) * 0.25
        out[i] = lp * math.exp(-4.5 * t) * 1.1 + thump + metal
    return out


def build_land():
    n = int(0.26 * SR)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        out[i] = math.sin(2 * math.pi * 62 * t) * math.exp(-16 * t) + 0.25 * math.sin(2 * math.pi * 190 * t) * math.exp(-22 * t)
    return out


def build_whoosh():
    n = int(0.38 * SR)
    rng = random.Random(9)
    out = [0.0] * n
    lp = 0.0
    for i in range(n):
        t = i / SR
        cut = 0.04 + 0.35 * (t / 0.38)
        lp += cut * (rng.uniform(-1, 1) - lp)
        out[i] = lp * math.sin(math.pi * t / 0.38) ** 2
    return out


def build_click():
    n = int(0.045 * SR)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        out[i] = (math.sin(2 * math.pi * 1900 * t) * 0.6 + math.sin(2 * math.pi * 950 * t) * 0.4) * math.exp(-55 * t)
    return out


def build_tick():
    n = int(0.028 * SR)
    return [math.sin(2 * math.pi * 2400 * i / SR) * math.exp(-90 * i / n) for i in range(n)]


def build_unlock():
    notes = [523.25, 659.25, 783.99, 1046.5]
    out = []
    for j, freq in enumerate(notes):
        out += pad(pluck(freq, 0.28, 0.8, 5.0), 0.055 if j < 3 else 0.0)
    return out


def build_milestone():
    notes = [392.0, 523.25, 659.25, 783.99]
    out = []
    for j, freq in enumerate(notes):
        out += pad(pluck(freq, 0.32, 0.75, 4.2), 0.06 if j < 3 else 0.0)
    return out


def build_start():
    n = int(0.95 * SR)
    out = [0.0] * n
    rng = random.Random(3)
    for i in range(n):
        t = i / SR
        # Starter motor: fast whine with an uneven crank.
        whine = math.sin(2 * math.pi * (220 + 50 * t) * t) * 0.25 * math.exp(-2.6 * t)
        crank = math.sin(2 * math.pi * 42 * t) * 0.5 * (0.6 + 0.4 * math.sin(2 * math.pi * 11 * t))
        if t < 0.55:
            out[i] = whine + crank * 0.6
        else:
            k = math.exp(-3.5 * (t - 0.55))
            out[i] = (math.sin(2 * math.pi * 95 * t) * 0.45 + math.sin(2 * math.pi * 190 * t) * 0.2) * k
        out[i] += rng.uniform(-1, 1) * 0.025 * math.exp(-1.5 * t)
    return out


def build_achieve():
    notes = [659.25, 783.99, 987.77, 1318.5]
    out = []
    for j, freq in enumerate(notes):
        out += pad(pluck(freq, 0.34, 0.8, 4.5), 0.075 if j < 3 else 0.0)
    return out


def build_purchase():
    out = pad(pluck(880, 0.18, 0.7, 8), 0.04)
    out += pad(pluck(1320, 0.24, 0.8, 7), 0.05)
    out += pluck(1760, 0.3, 0.6, 6)
    return out


def build_daily():
    out = []
    for j, freq in enumerate([523.25, 659.25, 880.0, 1174.66]):
        out += pad(pluck(freq, 0.4, 0.55, 3.2), 0.05 if j < 3 else 0.0)
    shimmer = tone(2637, 0.55, 0.12)
    return mix(out, pad(shimmer, max(0.0, len(out) / SR - 0.55)))


def main():
    os.makedirs(OUT, exist_ok=True)
    write("engine_loop", build_engine_low(), 0.85)
    write("engine_hi", build_engine_hi(), 0.55)
    write("wind_loop", build_wind(), 0.7)
    write("skid_loop", build_skid(), 0.75)
    write("coin", build_coin(), 0.9)
    write("crash", build_crash(), 0.95)
    write("land", build_land(), 0.9)
    write("whoosh", build_whoosh(), 0.85)
    write("click", build_click(), 0.8)
    write("tick", build_tick(), 0.6)
    write("unlock", build_unlock(), 0.9)
    write("milestone", build_milestone(), 0.9)
    write("start", build_start(), 0.9)
    write("achieve", build_achieve(), 0.9)
    write("purchase", build_purchase(), 0.9)
    write("daily", build_daily(), 0.9)


if __name__ == "__main__":
    main()
