"""디스토션 일렉기타 효과음을 직접 합성해 .ogg 로 저장한다.

카플러스-스트롱 현 진동 → 튜브스크리머식 중역 부스트 → 비대칭 오버드라이브 클리핑
→ 4x12 앰프 캐비닛 필터(저역 컷, 400Hz 감쇠, 프레즌스, 5kHz 로우패스) → 짧은 룸 잔향.
마인크래프트의 위치 소리는 모노여야 하므로 모두 모노 44.1kHz 로 만든다.

사용법: python3 tools/gen_sounds.py  (numpy, scipy, soundfile 필요)
"""
import os
import sys

import numpy as np
import soundfile as sf
from scipy import signal

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "soundwave", "sounds")
RNG = np.random.default_rng(20261203)

NOTE = {"C": -9, "C#": -8, "D": -7, "D#": -6, "E": -5, "F": -4, "F#": -3, "G": -2, "G#": -1, "A": 0, "A#": 1, "B": 2}


def freq(name):
    """'E2' → 82.41Hz"""
    pitch, octave = name[:-1], int(name[-1])
    return 440.0 * 2 ** ((NOTE[pitch] + (octave - 4) * 12) / 12)


# ---------------------------------------------------------------- 현

def pluck(f, seconds, damp=0.996, bright=0.6, pick=0.12):
    """카플러스-스트롱 현. damp 가 작을수록 빨리 죽고(팜 뮤트), bright 가 클수록 고음이 오래 남는다."""
    n = int(seconds * SR)
    period = SR / f
    delay = int(period)
    frac = period - delay
    buf = RNG.uniform(-1, 1, delay)
    # 피크로 튕긴 모양: 픽 위치 빗살 필터 + 살짝 부드럽게
    comb = int(max(1, delay * pick))
    buf = buf - np.roll(buf, comb) * 0.6
    buf = np.convolve(buf, [0.25, 0.5, 0.25], mode="same")
    out = np.zeros(n)
    line = np.concatenate([buf, np.zeros(1)])
    idx = 0
    prev = 0.0
    length = delay
    # 분수 지연은 1차 올패스로 맞춘다.
    c = (1 - frac) / (1 + frac)
    ap_x = 0.0
    ap_y = 0.0
    for i in range(n):
        x = line[idx]
        out[i] = x
        nxt = line[(idx + 1) % length]
        avg = damp * (bright * x + (1 - bright) * 0.5 * (x + nxt))
        y = c * avg + ap_x - c * ap_y
        ap_x, ap_y = avg, y
        line[idx] = y
        idx = (idx + 1) % length
    return out


def fast_pluck(f, seconds, damp=0.996, bright=0.6, pick=0.12):
    """긴 음은 벡터화한 블록 방식으로 빠르게 만든다 (블록마다 한 주기)."""
    return pluck(f, seconds, damp, bright, pick)


def bend_tone(f0, f1, seconds, bend_at, bend_len, vibrato=0.0, vib_rate=6.0, choke=None):
    """음높이가 바뀌는 톱니파 + 배음 감쇠 (벤딩·하모닉스·다이브 봄용)."""
    n = int(seconds * SR)
    t = np.arange(n) / SR
    k = np.clip((t - bend_at) / max(bend_len, 1e-4), 0, 1)
    k = k * k * (3 - 2 * k)
    f = f0 * (f1 / f0) ** k
    vib = 1 + vibrato * np.sin(2 * np.pi * vib_rate * t) * np.clip((t - bend_at - bend_len) / 0.15, 0, 1)
    phase = 2 * np.pi * np.cumsum(f * vib) / SR
    wave = np.zeros(n)
    for h in range(1, 14):
        wave += np.sin(h * phase) / h * (0.92 ** h)
    env = np.exp(-t * 1.1)
    env *= np.clip(t / 0.004, 0, 1)
    if choke is not None:
        env *= np.clip((choke - t) / 0.03, 0, 1)
    return wave * env


# ---------------------------------------------------------------- 앰프

def biquad(kind, f, q=0.707, gain_db=0.0):
    a = 10 ** (gain_db / 40)
    w = 2 * np.pi * f / SR
    alpha = np.sin(w) / (2 * q)
    cw = np.cos(w)
    if kind == "peak":
        b = [1 + alpha * a, -2 * cw, 1 - alpha * a]
        den = [1 + alpha / a, -2 * cw, 1 - alpha / a]
    elif kind == "low":
        b = [(1 - cw) / 2, 1 - cw, (1 - cw) / 2]
        den = [1 + alpha, -2 * cw, 1 - alpha]
    elif kind == "high":
        b = [(1 + cw) / 2, -(1 + cw), (1 + cw) / 2]
        den = [1 + alpha, -2 * cw, 1 - alpha]
    else:
        raise ValueError(kind)
    return np.array(b) / den[0], np.array(den) / den[0]


def filt(x, *specs):
    for spec in specs:
        b, a = biquad(*spec)
        x = signal.lfilter(b, a, x)
    return x


def amp(x, gain=26.0, tight=110.0, level=0.9):
    """튜브스크리머(중역 부스트, 저역 조임) → 비대칭 클리핑 2단 → 캐비닛"""
    x = filt(x, ("high", tight, 0.7), ("peak", 720, 0.8, 7.0))
    x = np.tanh(x * gain * 0.35 + 0.08) - np.tanh(0.08)        # 1단: 비대칭 (짝수 배음)
    x = filt(x, ("high", 60, 0.7), ("low", 7000, 0.7))
    x = np.tanh(x * gain * 0.22)                               # 2단: 하드한 새추레이션
    x = filt(x,                                                 # 4x12 캐비닛
             ("high", 75, 0.8), ("peak", 115, 1.0, 3.5), ("peak", 420, 1.1, -5.0),
             ("peak", 2400, 1.3, 4.0), ("low", 5200, 0.7), ("low", 5200, 0.7), ("low", 9000, 0.7))
    return x * level


def room(x, wet=0.16):
    """짧은 방 울림: 콤 4개 + 올패스 2개"""
    out = np.zeros(len(x) + int(0.35 * SR))
    src = np.concatenate([x, np.zeros(len(out) - len(x))])
    for d, g in ((0.0297, 0.74), (0.0371, 0.72), (0.0411, 0.70), (0.0437, 0.68)):
        n = int(d * SR)
        b = np.zeros(n + 1)
        b[0] = 1
        a = np.zeros(n + 1)
        a[0] = 1
        a[n] = -g
        out += signal.lfilter(b, a, src) * 0.25
    for d, g in ((0.005, 0.7), (0.0017, 0.7)):
        n = int(d * SR)
        b = np.zeros(n + 1)
        b[0] = -g
        b[n] = 1
        a = np.zeros(n + 1)
        a[0] = 1
        a[n] = -g
        out = signal.lfilter(b, a, out)
    out = filt(out, ("low", 4000, 0.7))
    return src * (1 - wet) + out * wet


def finish(x, peak=0.89, fade=0.04):
    x = x - np.mean(x)
    n = int(fade * SR)
    if n > 0:
        x[-n:] *= np.linspace(1, 0, n)
    x[: int(0.002 * SR)] *= np.linspace(0, 1, int(0.002 * SR))
    return x / (np.max(np.abs(x)) + 1e-9) * peak


def write(name, x):
    os.makedirs(OUT, exist_ok=True)
    path = os.path.join(OUT, name + ".ogg")
    sf.write(path, x.astype(np.float32), SR, format="OGG", subtype="VORBIS")
    print(f"{name}.ogg  {len(x) / SR:.2f}s")


# ---------------------------------------------------------------- 소리들

def strum(notes, seconds, damp=0.9965, bright=0.55, spread=0.011, down=True):
    """여러 현을 위(또는 아래)에서 차례로 긁는다."""
    n = int(seconds * SR)
    mix = np.zeros(n)
    order = notes if down else notes[::-1]
    for i, name in enumerate(order):
        start = int((i * spread + RNG.uniform(0, 0.002)) * SR)
        f = freq(name) * (1 + RNG.uniform(-0.0012, 0.0012))
        s = pluck(f, seconds - start / SR, damp, bright)
        mix[start:start + len(s)] += s * (1.0 if i == 0 else 0.85)
    return mix


def power_chord(root, fifth, octave, seconds=1.5):
    x = strum([root, fifth, octave], seconds)
    x = amp(x, gain=30.0)
    t = np.arange(len(x)) / SR
    x *= np.exp(-t * 0.9)                    # 서서히 줄어드는 서스테인
    x *= np.clip((seconds - t) / 0.45, 0, 1) ** 1.5   # 손바닥으로 줄을 눌러 자연스럽게 끊는다
    return finish(room(x, 0.14), fade=0.25)


def palm_mute():
    seconds = 0.32
    x = strum(["E2", "B2"], seconds, damp=0.93, bright=0.15, spread=0.004)
    t = np.arange(len(x)) / SR
    x *= np.exp(-t * 15)
    x = amp(x, gain=34.0, tight=140.0)
    x *= np.exp(-t * 9)
    return finish(room(x, 0.08), fade=0.05)


def pinch_harmonic():
    seconds = 1.35
    # 픽이 엄지에 스치며 나는 높은 배음: 짧은 픽 소리 + 비명을 지르듯 떨리는 고음
    tone = bend_tone(freq("D6"), freq("E6"), seconds, 0.10, 0.12, vibrato=0.028, vib_rate=7.0)
    click = pluck(freq("G3"), seconds, 0.99, 0.9, 0.04) * np.exp(-np.arange(int(seconds * SR)) / SR * 30)
    x = tone * 0.8 + click * 0.5
    x = amp(x, gain=38.0, tight=300.0)
    x = filt(x, ("peak", 3200, 1.2, 5.0))
    t = np.arange(len(x)) / SR
    x *= np.exp(-t * 1.4)
    return finish(room(x, 0.2), fade=0.3)


def choke_bend():
    seconds = 0.72
    x = bend_tone(freq("A3"), freq("B3"), seconds, 0.05, 0.16, vibrato=0.012, vib_rate=8.0, choke=0.6)
    oct2 = bend_tone(freq("A4"), freq("B4"), seconds, 0.05, 0.16, vibrato=0.012, vib_rate=8.0, choke=0.6)
    x = amp(x + oct2 * 0.4, gain=32.0)
    return finish(room(x, 0.12), fade=0.08)


def overdrive_solo():
    """약 7초: 16분음표 속주(E 마이너, 150bpm) → 와미바 다이브 봄 → E5 풀 코드 피날레"""
    bpm = 150
    sixteenth = 60.0 / bpm / 4                      # 0.1초 (서버 2틱)
    phrase = [
        # 1마디: 올라가는 펜타토닉 시퀀스
        "E4", "G4", "A4", "B4", "D5", "E5", "D5", "B4", "A4", "B4", "D5", "E5", "G5", "E5", "D5", "B4",
        # 2마디: 내려오는 트레몰로 + 3연 패턴
        "E5", "D5", "B4", "D5", "B4", "A4", "B4", "A4", "G4", "A4", "G4", "E4", "G4", "A4", "B4", "D5",
        # 3마디: 고음 페달 속주
        "E5", "B4", "F#5", "B4", "G5", "B4", "F#5", "B4", "E5", "B4", "D5", "B4", "E5", "G5", "A5", "B5",
    ]
    total = 7.0
    n = int(total * SR)
    lead = np.zeros(n)
    t0 = 0.05
    for i, note in enumerate(phrase):
        start = t0 + i * sixteenth
        length = sixteenth * 1.6
        s = pluck(freq(note), length, 0.998, 0.75, 0.2)
        env = np.ones(len(s))
        rel = int(0.02 * SR)
        env[-rel:] = np.linspace(1, 0, rel)
        a = int(start * SR)
        lead[a:a + len(s)] += (s * env)[: n - a]
    # 마지막 B5 를 길게 끌며 비브라토 → 다이브 봄 (B5 → 한참 아래로)
    held_start = t0 + len(phrase) * sixteenth        # 약 4.85초
    dive_len = 1.0
    dive = bend_tone(freq("B5"), freq("B2"), dive_len, 0.25, 0.7, vibrato=0.0)
    hold_vib = bend_tone(freq("B5"), freq("B5"), 0.3, 0.0, 0.01, vibrato=0.03, vib_rate=7.5)
    a = int(held_start * SR)
    lead[a:a + len(hold_vib)] += hold_vib * 0.9
    a2 = int((held_start + 0.25) * SR)
    seg = dive[int(0.25 * SR):]
    lead[a2:a2 + len(seg)] += seg[: n - a2] * 0.9
    lead = amp(lead, gain=36.0, tight=180.0)

    # 반주: 8분음표 E 팜 뮤트 (속주 동안), 피날레는 E5 풀 코드
    rhythm = np.zeros(n)
    eighth = sixteenth * 2
    for i in range(int(held_start / eighth)):
        s = strum(["E2", "B2"], 0.25, damp=0.93, bright=0.15, spread=0.003)
        s *= np.exp(-np.arange(len(s)) / SR * 15)
        a = int((t0 + i * eighth) * SR)
        rhythm[a:a + len(s)] += s[: n - a]
    finale_at = 5.8
    chord = strum(["E2", "B2", "E3", "G#3", "B3", "E4"], total - finale_at, damp=0.9975, bright=0.6, spread=0.018)
    a = int(finale_at * SR)
    rhythm[a:a + len(chord)] += chord[: n - a] * 1.8
    rhythm = amp(rhythm, gain=30.0, tight=120.0)
    t = np.arange(n) / SR
    fin_env = np.where(t < finale_at, 1.0, np.exp(-(t - finale_at) * 0.7) * 1.25)
    mix = lead * 0.75 + rhythm * 0.6 * fin_env
    return finish(room(mix, 0.15)[:n], fade=0.35)


def glide_pluck(f_of_t, seconds, decay=1.6):
    """음높이가 시간에 따라 바뀌는 뜯은 현 (배음마다 다르게 줄어든다): 줄감개를 돌리는 동안의 소리"""
    n = int(seconds * SR)
    t = np.arange(n) / SR
    f = f_of_t(t)
    phase = 2 * np.pi * np.cumsum(f) / SR
    x = np.zeros(n)
    for h in range(1, 16):
        level = (1.0 / h) * (0.9 if h % 2 else 0.7)
        x += np.sin(h * phase + RNG.uniform(0, 6.28)) * level * np.exp(-t * decay * (1 + h * 0.35))
    x *= np.clip(t / 0.003, 0, 1)
    return x


def guitar_tune():
    """약 1.75초: 6번 줄(E2)을 세 번 뜯으며 줄감개를 돌려 낮은 음(-45센트)에서 맞는 음으로 끌어올리고,
    맞는 순간 12프렛 하모닉스가 '띵' 울린다. 살짝 드라이브가 걸린 크런치 톤."""
    e2 = freq("E2")
    total = 1.75
    n = int(total * SR)
    mix = np.zeros(n)
    plucks = [(0.0, -45, -28), (0.55, -26, -9), (1.02, -9, 0)]
    for start, c0, c1 in plucks:
        length = total - start
        def f_of_t(t, c0=c0, c1=c1):
            k = np.clip(t / 0.42, 0, 1)
            k = k * k * (3 - 2 * k)
            return e2 * 2 ** ((c0 + (c1 - c0) * k) / 1200)
        x = glide_pluck(f_of_t, length, 1.4)
        a = int(start * SR)
        mix[a:a + len(x)] += x[: n - a] * (0.9 if start else 1.0)
    # 맞춰지는 순간: 12프렛 하모닉스 (맑은 종소리)
    t = np.arange(n) / SR
    at = 1.36
    k = t >= at
    ping = np.zeros(n)
    tt = t[k] - at
    for h, level in ((2, 1.0), (4, 0.35), (6, 0.12)):
        ping[k] += np.sin(2 * np.pi * e2 * h * tt) * level * np.exp(-tt * 3.2)
    ping[k] *= np.clip(tt / 0.002, 0, 1)
    x = amp(mix, gain=9.0, tight=90.0) * 0.8 + filt(ping, ("high", 200, 0.7)) * 0.35
    return finish(room(x, 0.18), fade=0.12)


def check_strum():
    """약 1.6초: 튜닝을 마치고 E 메이저 열린 코드를 한 번 크게 긁어 확인한다."""
    seconds = 1.6
    x = strum(["E2", "B2", "E3", "G#3", "B3", "E4"], seconds, damp=0.9975, bright=0.6, spread=0.016)
    x = amp(x, gain=24.0)
    t = np.arange(len(x)) / SR
    x *= np.exp(-t * 1.1) * np.clip((seconds - t) / 0.4, 0, 1) ** 1.5
    return finish(room(x, 0.16), fade=0.25)


def main():
    chords = [("E2", "B2", "E3"), ("G2", "D3", "G3"), ("A2", "E3", "A3"),
              ("C3", "G3", "C4"), ("D3", "A3", "D4"), ("B2", "F#3", "B3")]
    only = sys.argv[1:]
    for i, c in enumerate(chords, 1):
        if not only or "chord" in only:
            write(f"power_chord_{i}", power_chord(*c))
    jobs = {"guitar_tune": guitar_tune, "guitar_check_strum": check_strum, "pinch_harmonic": pinch_harmonic, "palm_mute_chug": palm_mute,
            "choke_bend": choke_bend, "overdrive_solo": overdrive_solo}
    for name, fn in jobs.items():
        if not only or name in only:
            write(name, fn())


if __name__ == "__main__":
    main()
