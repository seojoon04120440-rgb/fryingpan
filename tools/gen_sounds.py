"""효과음을 만든다. 원본은 모두 CC0 실제 녹음(tools/foley, 출처는 SOUNDS.md)이고 자르기·음높이·겹치기만 한다."""
import subprocess
from pathlib import Path
import numpy as np
from scipy.signal import butter, sosfilt

ROOT = Path(__file__).resolve().parent.parent
FOLEY = ROOT / "tools/foley"
OUT = ROOT / "src/main/resources/assets/hwando_art/sounds"
SR = 44100


def load(name, start=0.0, end=None, pitch=1.0):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(FOLEY / name), "-ac", "1", "-ar", str(SR), "-f", "f32le", "-"],
                         capture_output=True, check=True).stdout
    x = np.frombuffer(raw, np.float32).astype(float)
    x = x[int(start * SR):None if end is None else int(end * SR)]
    if pitch != 1.0:
        x = np.interp(np.arange(0, len(x) - 1, pitch), np.arange(len(x)), x)
    x = x / (np.abs(x).max() + 1e-9)
    f = min(120, len(x) // 4)
    x[:f] *= np.linspace(0, 1, f)
    return x


def filt(x, kind, hz, order=2):
    return sosfilt(butter(order, hz, kind, fs=SR, output="sos"), x)


def fade(x, sec):
    n = min(len(x), int(sec * SR)); x = x.copy(); x[-n:] *= np.linspace(1, 0, n) ** 1.6
    return x


def mix(length, *layers):
    out = np.zeros(int(length * SR))
    for x, at, gain in layers:
        i = int(at * SR); n = min(len(x), len(out) - i)
        out[i:i + n] += x[:n] * gain
    return fade(out, .06)


def save(name, x, peak=.82):
    x = filt(x, "highpass", 45)
    x = np.tanh(x / np.abs(x).max() * 1.25); x = x / np.abs(x).max() * peak
    x = np.concatenate([x, np.zeros(400)])
    OUT.mkdir(parents=True, exist_ok=True)
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(SR), "-ac", "1", "-i", "-", "-map_metadata", "-1",
                    "-c:a", "libvorbis", "-q:a", "5", str(OUT / f"{name}.ogg")], input=x.astype(np.float32).tobytes(), check=True)


# 스릉: 칼집을 긁고 나와 짧게 울린다
ring = fade(filt(load("knife_tap_1.wav", 0, 1.6, .78), "highpass", 900), .9)
save("draw_1", mix(1.05, (load("knife_unsheath_1.wav", 1.02, 1.55, .92), 0, 1.0), (ring, .36, .30)))
save("draw_2", mix(1.05, (load("knife_unsheath_1.wav", .98, 1.55, 1.02), 0, .9), (load("knife_scrape.wav", .30, .74, .85), .02, .35), (ring, .34, .26)))
# 스르륵 찰칵: 0.40초(8틱)에 코등이가 칼집 입구에 닿는다. HwandoFirstPerson 의 납도 시간과 맞춘 값
s = load("knife_sheath.wav", .60, 1.15)
save("sheathe", mix(.85, (s, 0, .75), (load("metal_latch.ogg", .03, .2, .80), .395, 1.0),
                    (filt(load("wood_hit_07.ogg", 0, .16, .9), "lowpass", 1400), .398, .55)))
# 베기
for i, (sw, bl, p) in enumerate([("swish_1.wav", "blade_01.ogg", .72), ("swish_2.wav", "blade_02.ogg", .66), ("swish_3.wav", "blade_03.ogg", .62)], 1):
    save(f"slash_{i}", mix(.45, (load(sw, 0, None, p), 0, 1.0), (filt(load(bl, 0, None, .8), "highpass", 2500), .0, .16)), .7)
# 막기: 쇳소리 + 묵직한 몸통
for i, (tap, hit) in enumerate([("knife_tap_1.wav", "metal_hit_02.ogg"), ("knife_tap_2.wav", "metal_hit_04.ogg"), ("knife_tap_3.wav", "metal_hit_05.ogg")], 1):
    save(f"guard_{i}", mix(.75, (fade(load(tap, 0, .7, .74 + .04 * i), .4), 0, .8), (load(hit, .0, None, .72), 0, .75),
                           (filt(load("metal_slam_01.ogg", .04, .4, .9), "lowpass", 900), 0, .35)))
# 방어가 무너짐
save("guard_break", mix(1.1, (load("metal_slam_01.ogg", .04, None, .8), 0, .8), (fade(load("knife_tap_2.wav", 0, .9, .55), .6), 0, .8),
                        (load("metal_falling_02.ogg", .03, .7, .75), .10, .45)))
for f in sorted(OUT.glob("*.ogg")):
    print(f.name, f.stat().st_size)
