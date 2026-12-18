"""
Synthesised sound effects (mono 44.1 kHz, Ogg Vorbis) for the Spear of Ares.
Every sound is built from noise, oscillators, filters and a small convolution reverb.
"""
import os
import subprocess
import tempfile
import wave
import numpy as np
from scipy import signal

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "ares_spear", "sounds")
rng = np.random.default_rng(2024)


def t_axis(sec):
    return np.arange(int(sec * SR)) / SR


def noise(sec):
    return rng.standard_normal(int(sec * SR))


def bp(x, lo, hi, order=2):
    b, a = signal.butter(order, [lo / (SR / 2), hi / (SR / 2)], btype="band")
    return signal.lfilter(b, a, x)


def lp(x, f, order=2):
    b, a = signal.butter(order, f / (SR / 2), btype="low")
    return signal.lfilter(b, a, x)


def hp(x, f, order=2):
    b, a = signal.butter(order, f / (SR / 2), btype="high")
    return signal.lfilter(b, a, x)


def sweep_bp(x, f0, f1, q=3.0, steps=64):
    """Band-pass with a moving centre frequency (block-wise)."""
    out = np.zeros_like(x)
    n = len(x)
    blk = max(1, n // steps)
    zi = None
    for i in range(0, n, blk):
        k = i / max(1, n - 1)
        fc = f0 * (f1 / f0) ** k
        lo, hi = max(30, fc / (1 + 1 / q)), min(SR / 2 - 100, fc * (1 + 1 / q))
        b, a = signal.butter(2, [lo / (SR / 2), hi / (SR / 2)], btype="band")
        if zi is None or len(zi) != max(len(a), len(b)) - 1:
            zi = signal.lfilter_zi(b, a) * 0
        seg, zi = signal.lfilter(b, a, x[i:i + blk], zi=zi)
        out[i:i + blk] = seg
    return out


def env(sec, attack, decay, curve=3.0):
    t = t_axis(sec)
    e = np.minimum(1, t / max(attack, 1e-4))
    e *= np.exp(-np.maximum(0, t - attack) * curve / max(decay, 1e-4))
    return e


def reverb(x, sec=1.2, mix=0.3, damp=3000):
    ir = noise(sec) * np.exp(-t_axis(sec) * 5.0 / sec)
    ir = lp(ir, damp)
    ir /= np.abs(ir).sum() ** 0.5 * 4
    wet = signal.fftconvolve(x, ir)[: len(x) + int(sec * SR * 0.6)]
    dry = np.concatenate([x, np.zeros(len(wet) - len(x))])
    return dry * (1 - mix) + wet * mix * 6


def sat(x, drive=2.0):
    return np.tanh(x * drive) / np.tanh(drive)


def pad(x, sec):
    n = int(sec * SR)
    return np.concatenate([x, np.zeros(max(0, n - len(x)))])[:n] if len(x) < n else x[:n]


def mixdown(*parts):
    n = max(len(p) for p in parts)
    out = np.zeros(n)
    for p in parts:
        out[: len(p)] += p
    return out


def osc_saw(freq, sec):
    t = t_axis(sec)
    ph = np.cumsum(np.broadcast_to(freq, t.shape) / SR)
    return 2 * (ph % 1) - 1


def osc_sin(freq, sec):
    t = t_axis(sec)
    ph = np.cumsum(np.broadcast_to(freq, t.shape) / SR)
    return np.sin(2 * np.pi * ph)


def metal(sec, partials, decay, amp=1.0):
    t = t_axis(sec)
    out = np.zeros_like(t)
    for i, f in enumerate(partials):
        out += np.sin(2 * np.pi * f * t + rng.uniform(0, 6)) * np.exp(-t * decay * (1 + i * 0.35)) / (1 + i * 0.4)
    return out * amp


# ------------------------------------------------------------------ sounds
def spear_thrust():
    sec = 0.55
    whoosh = sweep_bp(noise(sec), 5200, 700, q=2.2) * env(sec, 0.03, 0.18, 4)
    ping = metal(sec, [2380, 3710, 5120, 6890], 22, 0.35) * env(sec, 0.002, 0.3, 3)
    thump = osc_sin(np.linspace(140, 55, int(sec * SR)), sec) * env(sec, 0.004, 0.08, 6) * 0.6
    cut = hp(noise(sec), 3000) * env(sec, 0.001, 0.02, 8) * 0.5
    return reverb(mixdown(whoosh * 1.6, ping, thump, cut), 0.5, 0.18)


def bloodlust_ascension():
    sec = 2.4
    t = t_axis(sec)
    f = 55 * (1 + 1.0 * (t / sec) ** 2)
    drone = sat(lp(osc_saw(f, sec) + osc_saw(f * 1.01, sec), 900), 2.5) * env(sec, 0.6, 1.6, 2) * 0.5
    choir = sum(osc_sin(220 * r * (1 + 0.004 * np.sin(2 * np.pi * 5.3 * t + k)), sec) for k, r in enumerate([1, 1.189, 1.498, 2.0]))
    choir = lp(choir, 2400) * np.clip((t - 0.3) / 1.2, 0, 1) * np.exp(-np.maximum(0, t - 1.8) * 4) * 0.22
    beats = np.zeros_like(t)
    for bt in (0.0, 0.45, 0.85, 1.2):
        idx = int(bt * SR)
        bsec = 0.25
        b = osc_sin(np.linspace(90, 40, int(bsec * SR)), bsec) * env(bsec, 0.005, 0.12, 5)
        beats[idx: idx + len(b)] += b[: len(beats) - idx] * 0.8
    boom_at = int(1.55 * SR)
    bsec = 0.85
    boom = (osc_sin(np.linspace(70, 28, int(bsec * SR)), bsec) * 1.2 + lp(noise(bsec), 400) * 0.8) * env(bsec, 0.003, 0.5, 4)
    booms = np.zeros_like(t)
    booms[boom_at: boom_at + len(boom)] += boom[: len(t) - boom_at]
    return reverb(mixdown(drone, choir, beats, booms), 1.6, 0.35)


def wars_roar():
    sec = 2.1
    t = t_axis(sec)
    f0 = 78 + 10 * np.sin(2 * np.pi * 3 * t) * np.exp(-t)
    voice = osc_saw(f0, sec) + 0.6 * osc_saw(f0 * 1.5, sec)
    jitter = 1 + 0.35 * lp(noise(sec), 30)
    v = voice * jitter + noise(sec) * 0.5
    formants = sweep_bp(v, 450, 750, q=1.6) * 1.4 + bp(v, 1100, 1700) * 0.5 + bp(v, 2400, 3200) * 0.25
    e = np.clip(t / 0.12, 0, 1) * np.exp(-np.maximum(0, t - 1.1) * 3.0)
    growl = sat(formants * e, 3.0)
    sub = osc_sin(48, sec) * e * 0.5
    return reverb(mixdown(growl * 0.9, sub), 1.8, 0.4, 2400)


def meteor_slam():
    sec = 1.8
    t = t_axis(sec)
    sub = osc_sin(85 * np.exp(-t * 2.4) + 26, sec) * env(sec, 0.002, 0.9, 3) * 1.3
    crack = hp(noise(sec), 1800) * env(sec, 0.0005, 0.05, 6) * 0.9
    body = lp(noise(sec), 600) * env(sec, 0.003, 0.35, 3) * 1.2
    debris = bp(noise(sec), 1500, 6000) * (lp(np.abs(noise(sec)), 12) * 3) * np.exp(-t * 2.5) * 0.25
    return reverb(sat(mixdown(sub, crack, body, debris), 1.6), 1.4, 0.3, 1800)


def execution_burst():
    sec = 0.9
    t = t_axis(sec)
    slash = sweep_bp(noise(sec), 6000, 900, q=3) * env(sec, 0.01, 0.12, 5) * 1.6
    wet = bp(noise(sec), 300, 1200) * (lp(np.abs(noise(sec)), 40) * 4) * env(sec, 0.02, 0.35, 4) * 0.7
    impact = (osc_sin(np.linspace(120, 40, len(t)), sec) + lp(noise(sec), 300) * 0.8) * env(sec, 0.004, 0.25, 4)
    ring = metal(sec, [880, 1320, 1975], 8, 0.15)
    return reverb(sat(mixdown(slash, wet, impact, ring), 1.8), 0.9, 0.3)


def ritual_lightning():
    sec = 3.6
    t = t_axis(sec)
    crack = hp(noise(sec), 1200) * env(sec, 0.0005, 0.12, 5) * 1.4
    rumble_mod = 0.6 + 0.4 * lp(np.abs(noise(sec)), 6) * 4
    rumble = lp(noise(sec), 220, 3) * rumble_mod * np.clip(t / 0.08, 0, 1) * np.exp(-t * 0.9) * 2.2
    sub = osc_sin(40 * np.exp(-t * 0.5) + 22, sec) * env(sec, 0.01, 1.8, 2) * 0.9
    sizzle = bp(noise(sec), 3000, 9000) * np.exp(-t * 3) * 0.25
    crimson = metal(sec, [415, 622, 931, 1245], 1.6, 0.12) * np.clip((t - 0.05) / 0.3, 0, 1)
    return reverb(sat(mixdown(crack, rumble, sub, sizzle, crimson), 1.4), 2.0, 0.35, 1500)


def ritual_claim():
    sec = 3.0
    t = t_axis(sec)
    scrape = sweep_bp(noise(sec), 400, 2600, q=8) * np.clip(t / 0.6, 0, 1) * (t < 0.75) * 0.9
    scrape += metal(sec, [1800, 2650], 9, 0.1) * (t < 0.8)
    pull_at = int(0.75 * SR)
    bsec = 1.2
    boom = (osc_sin(np.linspace(95, 30, int(bsec * SR)), bsec) * 1.3 + lp(noise(bsec), 500)) * env(bsec, 0.002, 0.6, 3)
    booms = np.zeros_like(t)
    booms[pull_at: pull_at + len(boom)] += boom[: len(t) - pull_at]
    chord = sum(osc_sin(f, sec) * np.exp(-t * 0.9) for f in (293.7, 349.2, 440.0, 587.3, 880.0))
    chord *= np.clip((t - 0.75) / 0.05, 0, 1) * 0.12
    shimmer = metal(sec, [2349, 2794, 3520], 1.2, 0.06) * np.clip((t - 0.8) / 0.2, 0, 1)
    return reverb(mixdown(scrape, booms, chord, shimmer), 2.2, 0.4, 3500)


def ritual_omen():
    sec = 3.2
    t = t_axis(sec)
    drone = sum(osc_saw(f * (1 + 0.003 * np.sin(2 * np.pi * 0.7 * t + k)), sec) for k, f in enumerate([41.2, 43.65, 61.7]))
    drone = lp(drone, 500) * np.clip(t / 1.4, 0, 1) * np.exp(-np.maximum(0, t - 2.6) * 4) * 0.35
    swell = hp(noise(sec), 2500) * (t / sec) ** 3 * np.exp(-np.maximum(0, t - 2.9) * 30) * 0.5
    whisper = np.zeros_like(t)
    for st in (0.4, 1.1, 1.7, 2.3):
        i = int(st * SR)
        wsec = 0.45
        w = bp(noise(wsec), 1500, 4200) * env(wsec, 0.12, 0.25, 3) * (0.5 + 0.5 * np.sin(2 * np.pi * 9 * t_axis(wsec)))
        whisper[i: i + len(w)] += w * 0.25
    return reverb(mixdown(drone, swell, whisper), 2.0, 0.45, 2000)


def guard_break():
    sec = 0.7
    clang = metal(sec, [620, 1130, 1710, 2410, 3330], 9, 0.6)
    crack = bp(noise(sec), 800, 5000) * env(sec, 0.001, 0.08, 6) * 1.2
    thud = osc_sin(np.linspace(160, 60, int(sec * SR)), sec) * env(sec, 0.002, 0.1, 6) * 0.6
    return reverb(sat(mixdown(clang, crack, thud), 1.5), 0.6, 0.25)


SOUNDS = {
    "spear_thrust": spear_thrust,
    "bloodlust_ascension": bloodlust_ascension,
    "wars_roar": wars_roar,
    "meteor_slam": meteor_slam,
    "execution_burst": execution_burst,
    "ritual_lightning": ritual_lightning,
    "ritual_claim": ritual_claim,
    "ritual_omen": ritual_omen,
    "guard_break": guard_break,
}


def write_ogg(name, x):
    x = x / (np.max(np.abs(x)) + 1e-9) * 0.89
    fade = int(0.02 * SR)
    x[-fade:] *= np.linspace(1, 0, fade)
    pcm = (x * 32767).astype(np.int16)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as f:
        tmp = f.name
    with wave.open(tmp, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    out = os.path.join(OUT, name + ".ogg")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", tmp, "-c:a", "libvorbis", "-q:a", "5", "-ac", "1", out], check=True)
    os.unlink(tmp)


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, fn in SOUNDS.items():
        write_ogg(name, fn())
        print("sound", name)


if __name__ == "__main__":
    main()
