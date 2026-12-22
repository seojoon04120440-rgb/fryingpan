"""효과음 합성. 사용: python3 tools/gen_sounds.py (numpy, scipy, ffmpeg 필요)"""
import os, subprocess, tempfile
import numpy as np
from scipy.io import wavfile
from scipy.signal import butter, sosfilt
SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/kinetic_ripper/sounds')
rng = np.random.default_rng(11)
T = lambda d: np.arange(int(SR * d)) / SR
noise = lambda n: rng.normal(0, 1, n)

def band(x, lo, hi):
    return sosfilt(butter(2, [lo, hi], 'band', fs=SR, output='sos'), x)

def env(t, a, d):
    return np.minimum(1, t / a) * np.exp(-np.maximum(0, t - a) / d)

def ring(n, at, freqs, amp):
    """금속 울림. freqs = (주파수, 감쇠 시간)."""
    o = np.zeros(n); s = int(at * SR); t = np.arange(n - s) / SR
    for f, d in freqs:
        o[s:] += np.sin(2 * np.pi * f * t + rng.random() * 6) * np.exp(-t / d)
    return o * amp

def saw(freq, bright=9):
    """주파수 곡선을 따라가는 톱날 소리: 배음 + 이빨이 스치는 잡음."""
    ph = 2 * np.pi * np.cumsum(freq) / SR
    o = sum(np.sin(ph * k + k * k) / k ** .9 for k in range(1, bright))
    n = len(freq); teeth = (.5 + .5 * np.sin(ph * 2)) ** 3
    return o * .35 + band(noise(n), 1800, 7500) * teeth * .8

def save(name, x, fade=.01):
    k = int(SR * fade)
    if k:
        x = x.copy(); x[-k:] *= np.linspace(1, 0, k); x[:60] *= np.linspace(0, 1, 60)
    x = np.tanh(x / np.max(np.abs(x)) * 1.35) * .8
    with tempfile.NamedTemporaryFile(suffix='.wav') as f:
        wavfile.write(f.name, SR, (x * 32767).astype(np.int16))
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', f.name, '-ac', '1', '-c:a', 'libvorbis', '-q:a', '5', f'{OUT}/{name}.ogg'], check=True)

os.makedirs(OUT, exist_ok=True)
# 훅 사출: 공압 "퉁" + 줄 풀리는 소리
t = T(.55); n = len(t)
x = np.sin(2 * np.pi * np.cumsum(60 + 170 * np.exp(-t / .03)) / SR) * env(t, .002, .07) * 1.3
x += band(noise(n), 500, 5000) * env(t, .001, .045) * 1.1
x += band(noise(n), 2500, 8000) * (.5 + .5 * np.sign(np.sin(2 * np.pi * np.cumsum(90 - 60 * t) / SR))) * env(t, .05, .16) * .5
save('hook_shoot', x + ring(n, .004, [(1850, .05), (3120, .035)], .35), .05)
# 훅 고정: 금속이 박히는 소리
t = T(.6); n = len(t)
x = band(noise(n), 300, 6500) * env(t, .001, .02) * 1.4 + np.sin(2 * np.pi * 95 * t) * env(t, .001, .06)
x += ring(n, .002, [(1240, .11), (2130, .08), (3480, .06), (5210, .03)], .5) + ring(n, .055, [(1680, .05), (2950, .04)], .3)
save('hook_latch', x, .05)
# 회전음: 이음매 없이 반복되도록 정수 주기로 만든다
d = 1.0; t = T(d); n = len(t)
f0 = 110; ph = 2 * np.pi * f0 * t
x = sum(np.sin(ph * k + k * k) / k ** 1.0 for k in range(1, 10)) * .35
q = noise(n); x += band(np.concatenate([q, q]), 1500, 6500)[n:] * (.5 + .5 * np.sin(ph * 2)) ** 3 * .7
x *= 1 + .12 * np.sin(2 * np.pi * 8 * t)
save('saw_rev', x, 0)
# 절단음: 살짝 떨리는 고음과 쇳가루
t = T(.42); n = len(t)
x = saw(260 - 90 * t / t[-1] + 14 * np.sin(2 * np.pi * 31 * t), 12) * env(t, .006, .13)
x += band(noise(n), 2600, 9500) * env(t, .002, .09) * (.6 + .4 * np.sign(np.sin(2 * np.pi * 55 * t))) * 1.1
save('saw_grind', x + ring(n, .003, [(2480, .07), (4150, .05)], .25), .04)
# 피니셔: 치솟는 회전 + 묵직한 타격 + 금속 여운
t = T(1.05); n = len(t)
f = np.where(t < .16, 130 + 330 * (t / .16) ** 1.5, 460 * np.exp(-(t - .16) / .55))
x = saw(f, 12) * env(t, .12, .28)
b = np.maximum(0, t - .13); hit = t >= .13
x += hit * (np.sin(2 * np.pi * np.cumsum(48 + 110 * np.exp(-b / .04)) / SR) * np.exp(-b / .16) * 1.6 + band(noise(n), 250, 5000) * np.exp(-b / .05) * 1.2)
save('saw_finisher', x + ring(n, .13, [(1420, .22), (2390, .16), (3870, .1)], .32), .1)
# 증기 방출
t = T(1.1); n = len(t)
x = band(noise(n), 1400, 9000) * env(t, .012, .3) + band(noise(n), 200, 900) * env(t, .004, .09) * 1.3
x *= 1 + .18 * np.sin(2 * np.pi * 23 * t) * np.exp(-t / .3)
save('steam_vent', x + ring(n, .0, [(980, .05), (1730, .04)], .35), .2)
# 오버드라이브: 1.5초 동안 최고 회전, 끝에서 떨어진다
t = T(1.75); n = len(t)
f = np.where(t < .25, 120 + 400 * (t / .25) ** 1.3, 520 + 16 * np.sin(2 * np.pi * 13 * t)) * np.where(t > 1.45, np.exp(-(t - 1.45) / .22), 1)
x = saw(f, 11) * np.minimum(1, t / .08) * np.where(t > 1.45, np.exp(-(t - 1.45) / .12), 1)
x += band(noise(n), 90, 420) * .5 * np.minimum(1, t / .2) * (t < 1.5)
save('saw_overdrive', x, .08)
