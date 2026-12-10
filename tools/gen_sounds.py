#!/usr/bin/env python3
"""
효과음 합성 -> src/main/resources/assets/relicblade/sounds/*.ogg (+ sounds.json)
모두 직접 합성한 소리 (저작권 걱정 없음). 마음에 안 들면 같은 이름의 ogg 로 바꿔 넣으면 된다.
"""
import json
import os
import subprocess
import tempfile
import wave

import numpy as np

ROOT = os.path.join(os.path.dirname(__file__), "..")
OUT = os.path.join(ROOT, "src/main/resources/assets/relicblade/sounds")
SR = 44100
RNG = np.random.default_rng(7)


def t_axis(sec):
    return np.arange(int(SR * sec)) / SR


def env(n, attack=0.005, release=0.1, sec=None):
    e = np.ones(n)
    a = max(1, int(attack * SR))
    r = max(1, int(release * SR))
    e[:a] = np.linspace(0, 1, a)
    e[-r:] *= np.linspace(1, 0, r)
    return e


def noise(n):
    return RNG.normal(0, 1, n)


def bandnoise(n, lo, hi):
    spec = np.fft.rfft(noise(n))
    f = np.fft.rfftfreq(n, 1 / SR)
    spec[(f < lo) | (f > hi)] = 0
    y = np.fft.irfft(spec, n)
    return y / (np.abs(y).max() + 1e-9)


def sweep(t, f0, f1, curve=1.0):
    k = (t / t[-1]) ** curve
    freq = f0 + (f1 - f0) * k
    return np.sin(2 * np.pi * np.cumsum(freq) / SR)


def normalize(x, peak=0.85):
    return x / (np.abs(x).max() + 1e-9) * peak


def boot_wait():
    t = t_axis(1.6)
    hum = 0.5 * np.sin(2 * np.pi * 55 * t) + 0.25 * np.sin(2 * np.pi * 110.5 * t) + 0.1 * np.sin(2 * np.pi * 165 * t)
    hum *= 0.6 + 0.4 * np.sin(2 * np.pi * 1.3 * t) ** 2
    beep = np.zeros_like(t)
    for start in (0.55, 0.72):
        m = (t >= start) & (t < start + 0.07)
        beep[m] = np.sin(2 * np.pi * 1320 * t[m]) * np.hanning(m.sum())
    crackle = bandnoise(len(t), 2000, 7000) * (RNG.random(len(t)) > 0.997) * 0.6
    return normalize((hum * 0.5 + beep * 0.35 + crackle) * env(len(t), 0.2, 0.5), 0.6)


def boot_up():
    t = t_axis(2.2)
    whine = sweep(t, 90, 1400, 2.2) * 0.5 + sweep(t, 180, 2800, 2.2) * 0.2
    clunks = np.zeros_like(t)
    for start in (0.0, 0.35, 0.62):
        m = (t >= start) & (t < start + 0.18)
        k = np.exp(-(t[m] - start) * 30)
        clunks[m] += (np.sin(2 * np.pi * 70 * t[m]) + 0.6 * bandnoise(m.sum(), 100, 900)) * k
    stutter = (np.sin(2 * np.pi * 18 * t) > -0.2).astype(float) * 0.5 + 0.5
    stutter[t > 1.2] = 1
    out = whine * env(len(t), 0.3, 0.4) * stutter + clunks * 0.9
    tail = (t > 1.5) * np.sin(2 * np.pi * 880 * t) * np.exp(-(t - 1.5).clip(0) * 6) * 0.3
    return normalize(out + tail)


def stone_crack():
    t = t_axis(0.6)
    out = bandnoise(len(t), 150, 3500) * np.exp(-t * 9)
    for i in range(6):
        s = RNG.uniform(0, 0.25)
        m = (t >= s) & (t < s + 0.03)
        out[m] += bandnoise(m.sum(), 1500, 8000) * 1.4
    out += np.sin(2 * np.pi * 60 * t) * np.exp(-t * 12) * 0.8
    return normalize(out)


def draw_rip():
    t = t_axis(1.0)
    scrape = bandnoise(len(t), 1800, 9000) * (0.5 + 0.5 * np.sin(2 * np.pi * 37 * t)) * np.exp(-t * 4)
    ring = (np.sin(2 * np.pi * 1240 * t) + 0.5 * np.sin(2 * np.pi * 2210 * t)) * np.exp(-t * 3.5) * 0.5
    boom = (np.sin(2 * np.pi * 48 * t) + bandnoise(len(t), 40, 400)) * np.exp(-t * 7)
    return normalize(scrape * 0.7 + ring + boom * 0.9)


def voice_blip():
    t = t_axis(0.06)
    tone = np.sign(np.sin(2 * np.pi * 620 * t)) * 0.4 + np.sin(2 * np.pi * 1240 * t) * 0.3
    return normalize(tone * env(len(t), 0.003, 0.03), 0.5)


def crude_thunk():
    t = t_axis(0.35)
    body = np.sin(2 * np.pi * sweep_freq(t, 180, 90)) * np.exp(-t * 16)
    knock = bandnoise(len(t), 300, 2500) * np.exp(-t * 35)
    return normalize(body + knock * 0.8)


def sweep_freq(t, f0, f1):
    freq = f0 + (f1 - f0) * (t / t[-1])
    return np.cumsum(freq) / SR


def whiff():
    t = t_axis(0.32)
    shape = np.sin(np.pi * np.clip(t / 0.3, 0, 1)) ** 2
    x = bandnoise(len(t), 400, 2600) * shape
    return normalize(x, 0.55)


def parry_clang():
    t = t_axis(0.9)
    partials = [(880, 1.0), (1318, 0.6), (2093, 0.45), (2960, 0.3), (4186, 0.2)]
    out = sum(a * np.sin(2 * np.pi * f * t * (1 + 0.002 * i)) * np.exp(-t * (4 + i * 2))
              for i, (f, a) in enumerate(partials))
    hit = bandnoise(len(t), 2000, 10000) * np.exp(-t * 60)
    return normalize(out + hit)


def wave_slash():
    t = t_axis(0.7)
    whoosh = bandnoise(len(t), 600, 6000) * np.sin(np.pi * np.clip(t / 0.5, 0, 1)) ** 1.5
    zap = sweep(t, 1800, 300, 0.7) * np.exp(-t * 5) * 0.5
    sub = np.sin(2 * np.pi * 70 * t) * np.exp(-t * 6) * 0.6
    return normalize(whoosh + zap + sub)


def evolve_charge():
    t = t_axis(2.3)
    rise = sweep(t, 60, 900, 1.8) * 0.6 + sweep(t, 120, 1800, 1.8) * 0.3
    trem = 0.6 + 0.4 * np.sin(2 * np.pi * (4 + 20 * t / t[-1]) * t)
    crackle = bandnoise(len(t), 2500, 9000) * (RNG.random(len(t)) > 0.99) * (t / t[-1])
    return normalize((rise * trem + crackle) * env(len(t), 0.4, 0.05))


def evolve_burst():
    t = t_axis(2.0)
    boom = (np.sin(2 * np.pi * sweep_freq(t, 90, 35)) + bandnoise(len(t), 30, 900) * 0.8) * np.exp(-t * 2.5)
    shimmer = sum(np.sin(2 * np.pi * f * t) * np.exp(-t * 1.8) for f in (523, 659, 784, 1046)) * 0.18
    glass = bandnoise(len(t), 3000, 12000) * np.exp(-t * 8) * 0.5
    return normalize(boom + shimmer + glass)


def dash():
    t = t_axis(0.55)
    whoosh = bandnoise(len(t), 500, 7000) * np.sin(np.pi * np.clip(t / 0.45, 0, 1)) ** 1.2
    hum = sweep(t, 220, 880, 0.6) * np.exp(-t * 4) * 0.5
    zap = np.sin(2 * np.pi * 1760 * t) * np.exp(-t * 18) * 0.4
    return normalize(whoosh + hum + zap)


def pulse():
    t = t_axis(0.3)
    ring = (np.sin(2 * np.pi * sweep_freq(t, 1400, 500)) + 0.4 * np.sin(2 * np.pi * 2100 * t)) * np.exp(-t * 14)
    crack = bandnoise(len(t), 2500, 9000) * np.exp(-t * 40)
    return normalize(ring + crack * 0.6, 0.7)


def ult_fury():
    t = t_axis(1.6)
    roar = bandnoise(len(t), 60, 900) * (0.6 + 0.4 * np.sin(2 * np.pi * 7 * t)) * np.exp(-t * 1.6)
    blade = sweep(t, 300, 2400, 0.5) * np.exp(-t * 2.5) * 0.5
    sub = np.sin(2 * np.pi * 45 * t) * np.exp(-t * 2) * 0.8
    return normalize(roar + blade + sub)


def ult_tempo():
    t = t_axis(2.4)
    chime = sum(a * np.sin(2 * np.pi * f * t) * np.exp(-t * d) for f, a, d in
                ((1046, 1.0, 1.2), (1568, 0.6, 1.5), (2093, 0.45, 1.8), (523, 0.5, 0.9)))
    tick = np.zeros_like(t)
    for k in range(5):
        st = 0.3 + k * 0.4
        m = (t >= st) & (t < st + 0.02)
        tick[m] = bandnoise(m.sum(), 3000, 9000) * 0.8
    whoosh = sweep(t, 900, 80, 0.5) * np.exp(-t * 3) * 0.3
    return normalize(chime * 0.6 + tick + whoosh)


def ult_absorb():
    t = t_axis(2.6)
    void = sum(np.sin(2 * np.pi * f * t + 0.3 * np.sin(2 * np.pi * 0.7 * t)) for f in (38, 57, 76)) * 0.4
    suck = sweep(t, 1200, 60, 0.4) * 0.35 * env(len(t), 0.2, 0.6)
    grain = bandnoise(len(t), 200, 2500) * (0.3 + 0.7 * (t / t[-1])) * 0.3
    return normalize((void + suck + grain) * env(len(t), 0.3, 0.5))


SOUNDS = {
    "boot_wait": boot_wait, "boot_up": boot_up, "stone_crack": stone_crack, "draw_rip": draw_rip,
    "voice_blip": voice_blip, "crude_thunk": crude_thunk, "whiff": whiff, "parry_clang": parry_clang,
    "wave_slash": wave_slash, "evolve_charge": evolve_charge, "evolve_burst": evolve_burst,
    "dash": dash, "pulse": pulse, "ult_fury": ult_fury, "ult_tempo": ult_tempo, "ult_absorb": ult_absorb,
}


def write_ogg(name, x):
    pcm = (np.clip(x, -1, 1) * 32767).astype(np.int16)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as f:
        path = f.name
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", path, "-c:a", "libvorbis", "-q:a", "4",
                    os.path.join(OUT, name + ".ogg")], check=True)
    os.remove(path)


def main():
    os.makedirs(OUT, exist_ok=True)
    defs = {}
    for name, fn in SOUNDS.items():
        write_ogg(name, fn())
        defs[name] = {"sounds": ["relicblade:" + name], "subtitle": "subtitles.relicblade." + name}
    with open(os.path.join(OUT, "..", "sounds.json"), "w", encoding="utf-8") as f:
        json.dump(defs, f, indent=1)
    print("sounds:", ", ".join(SOUNDS))


if __name__ == "__main__":
    main()
