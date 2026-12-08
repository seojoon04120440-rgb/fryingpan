"""풀 드럼 세트 효과음을 직접 합성해 .ogg 로 저장한다 (gen_sounds.py 의 필터·잔향 도구를 함께 쓴다).

- 킥: 피치가 떨어지는 사인(120→50Hz) + 비터 '탁' + 낮은 쿵
- 스네어: 두 톤(185·330Hz) + 스네어 와이어(밴드 노이즈) + 림 클릭
- 하이햇: 비조화 사각파 금속음 + 고역 노이즈, 짧게 닫힘
- 탐: 사인 피치 드롭 + 2배음 (게임이 높낮이를 바꿔 하이·미드·플로어 탐으로 쓴다)
- 크래시: 수십 개의 비조화 부분음 + 밝은 노이즈, 길게 퍼진다
솔로(drum_solo, 썬더 비트)는 150bpm, 4분음표 = 0.4초 = 서버 8틱. Java DrumConfig 의 박자와 같다:
  0~1.6초(0~32틱) 스틱 카운트인, 1.6~4.8초(32~96틱) 4비트 그루브(크래시 32·64틱),
  4.8~6.0초(96~120틱) 스네어 롤 크레셴도, 6.2초(124틱) 드롭, 7.5초 끝.
사용법: python3 tools/gen_drum_sounds.py [이름...]
"""
import sys

import numpy as np

from gen_sounds import SR, filt, finish, room, write

RNG = np.random.default_rng(2026)


def t_of(seconds):
    return np.arange(int(seconds * SR)) / SR


def place(mix, start, x, gain=1.0):
    a = max(0, int(start * SR))
    if a >= len(mix):
        return
    mix[a:a + len(x)] += x[: len(mix) - a] * gain


def noise(n):
    return RNG.uniform(-1, 1, n)


# ---------------------------------------------------------------- 낱소리
# 1.5.2: 사인파 몇 개로 만든 소리가 장난감 같아서, 실제 북처럼 원형 막의 진동 모드(비조화 배음) + 스틱이 때리는 소리 +
# 셸 울림 + 방 울림(콘볼루션)으로 다시 만들었다. 같은 북도 칠 때마다 세기·높이·소리결이 조금씩 다르다.

MEMBRANE = (1.0, 1.594, 2.136, 2.296, 2.653, 2.918, 3.156, 3.501)   # 원형 막의 진동 모드 비율
MODE_GAIN = (1.0, 0.55, 0.38, 0.30, 0.22, 0.17, 0.12, 0.09)


def human(gain=1.0):
    """칠 때마다 조금씩 다른 세기"""
    return gain * RNG.uniform(0.88, 1.06)


def membrane(f0, seconds, decay, drop=0.25, drop_rate=22.0, modes=6, mode_decay=1.8):
    """원형 막: 맞는 순간 조금 높았다가 내려오는 기본음 + 빨리 사라지는 윗 모드들"""
    t = t_of(seconds)
    f0 = f0 * RNG.uniform(0.985, 1.015)
    bend = 1 + drop * np.exp(-t * drop_rate)
    x = np.zeros(len(t))
    for k in range(modes):
        ph = 2 * np.pi * np.cumsum(f0 * MEMBRANE[k] * bend) / SR + RNG.uniform(0, 6.28)
        x += np.sin(ph) * MODE_GAIN[k] * np.exp(-t * decay * (1 + mode_decay * k))
    return x


def hit_noise(n, lo, hi, rate, gain):
    t = np.arange(n) / SR
    return filt(noise(n), ("high", lo, 0.7), ("low", hi, 0.7)) * np.exp(-t * rate) * gain


def kick(seconds=0.6, punch=1.0):
    t = t_of(seconds)
    f = 46 + 70 * np.exp(-t * 28)
    body = np.sin(2 * np.pi * np.cumsum(f) / SR) * (np.exp(-t * 5.0) * 0.85 + np.exp(-t * 18) * 0.15)
    shell = membrane(78, seconds, 9.0, 0.1, 30, modes=4) * 0.25        # 앞뒤 헤드·셸 울림
    beater = filt(noise(len(t)), ("peak", 3000, 1.2, 6.0), ("high", 900, 0.7)) * np.exp(-t * 300) * 0.3 * punch
    thump = filt(noise(len(t)), ("low", 160, 0.7), ("low", 160, 0.7)) * np.exp(-t * 32) * 1.8
    x = body * 1.15 + shell + beater + thump
    x = np.tanh(x * 1.5) * 0.9
    return filt(x, ("peak", 58, 0.8, 4.0), ("peak", 380, 1.2, -4.0), ("peak", 3800, 1.0, 3.0))


def snare(seconds=0.5, bright=1.0):
    t = t_of(seconds)
    head = membrane(182, seconds, 16.0, 0.08, 45, modes=7, mode_decay=0.9) * 0.9
    # 스네어 와이어: 넓은 대역의 '쏴아' 소리가 헤드보다 길게 남는다
    wires = filt(noise(len(t)), ("high", 900, 0.7), ("low", 11000, 0.7), ("peak", 4200, 0.8, 3.0))
    wires *= (np.exp(-t * 11) * 0.9 + np.exp(-t * 32) * 0.6) * bright
    crack = hit_noise(len(t), 1500, 9000, 160, 0.9)                     # 스틱이 헤드를 때리는 '딱'
    rim = filt(noise(len(t)), ("peak", 1900, 3.0, 12.0)) * np.exp(-t * 220) * 0.18
    x = head + wires * 1.15 + crack + rim
    return filt(np.tanh(x * 1.25), ("peak", 220, 1.0, 2.5), ("peak", 5000, 0.9, 2.0))


def hihat(seconds=0.18, open_=False):
    """닫힌 하이햇: 금속 사각파 묶음(링 모듈레이션) + 고역 노이즈, 두 심벌이 맞물려 짧게 끊긴다"""
    t = t_of(seconds)
    sq = np.zeros(len(t))
    for f in (205.3, 304.4, 369.6, 522.7, 540.0, 800.0):
        sq += np.sign(np.sin(2 * np.pi * f * RNG.uniform(0.99, 1.01) * t + RNG.uniform(0, 6)))
    metal = filt(sq / 6, ("high", 7000, 0.7), ("peak", 10000, 1.2, 5.0))
    hiss = filt(noise(len(t)), ("high", 6000, 0.7), ("peak", 8500, 0.8, 3.0)) * 0.8
    env = np.exp(-t * (7 if open_ else 38)) * (1 + 0.6 * np.exp(-t * 200))
    tick = hit_noise(len(t), 2500, 9000, 400, 0.4)
    return (metal * 0.7 + hiss + tick) * env


def tom(f0=110.0, seconds=1.0):
    """탐: 막 모드 + 스틱 어택 + 셸 울림. 낮을수록 길게 울린다."""
    t = t_of(seconds)
    decay = 2.6 + f0 / 60.0
    head = membrane(f0, seconds, decay, 0.22, 16, modes=6, mode_decay=1.4)
    attack = hit_noise(len(t), 700, 6000, 90, 0.55)
    shell = filt(noise(len(t)), ("peak", f0 * 2.7, 6.0, 14.0), ("low", 3000, 0.7)) * np.exp(-t * 22) * 0.12
    x = head + attack + shell
    return filt(np.tanh(x * 1.3), ("peak", f0, 1.0, 3.0), ("peak", 2500, 1.0, 2.0))


def crash(seconds=2.8, choke_at=None, ride=False):
    """심벌: 노이즈를 금속 공진(여러 좁은 대역)에 통과시키고, FM 금속음을 섞어 '쏴아-' 하고 길게 퍼진다"""
    t = t_of(seconds)
    n = len(t)
    x = np.zeros(n)
    for f in RNG.uniform(400, 12000, 26):
        band = filt(noise(n), ("peak", f, RNG.uniform(6, 20), 18.0), ("high", 300, 0.7))
        x += band * np.exp(-t * RNG.uniform(0.7, 2.4)) * RNG.uniform(0.3, 1.0)
    x = x / 10
    fm = np.zeros(n)
    for f in RNG.uniform(300, 3000, 8):
        fm += np.sin(2 * np.pi * f * t + 3.0 * np.exp(-t * 2.0) * np.sin(2 * np.pi * f * 1.41 * t)) * np.exp(-t * 1.6)
    x += filt(fm, ("high", 1200, 0.7)) * 0.12
    wash = filt(noise(n), ("high", 2500, 0.7), ("low", 14000, 0.7))
    x += wash * (np.exp(-t * (2.2 if not ride else 4.0)) * 0.5 + np.exp(-t * 18) * 1.0)
    x += hit_noise(n, 1500, 9000, 200, 0.6)                             # 스틱이 가장자리를 때리는 순간
    x = filt(x, ("high", 320, 0.7), ("low", 15000, 0.7))
    x *= 1 - np.exp(-t / 0.0015)
    if choke_at is not None:  # 손으로 심벌을 움켜쥐어 끊는다
        x *= np.clip((choke_at - t) / 0.035 + 1, 0, 1)
    return x * 0.9


def stick(accent=1.0):
    """나무 스틱끼리: 짧고 단단한 '딱' (히코리 공명 두 개)"""
    t = t_of(0.16)
    x = filt(noise(len(t)), ("peak", 2300, 3.0, 14.0), ("peak", 4100, 3.0, 10.0), ("high", 700, 0.7)) * np.exp(-t * 120)
    x += (np.sin(2 * np.pi * 1180 * t) + 0.5 * np.sin(2 * np.pi * 2650 * t)) * np.exp(-t * 70) * 0.45
    return np.tanh(x * 1.6) * accent * 0.85


def big_room(x, wet=0.22, seconds=0.9):
    """콘볼루션 방 울림: 초기 반사 몇 개 + 점점 어두워지는 잔향 꼬리"""
    from scipy.signal import fftconvolve
    n = int(seconds * SR)
    t = np.arange(n) / SR
    ir = noise(n) * np.exp(-t * 6.5)
    ir = filt(ir, ("low", 6000, 0.7)) * 0.6 + filt(ir, ("low", 1800, 0.7)) * 0.6 * (t > 0.08)
    for d, g in ((0.011, 0.6), (0.017, 0.45), (0.023, 0.4), (0.031, 0.3)):
        ir[int(d * SR)] += g * 8
    ir[:int(0.006 * SR)] = 0
    ir /= np.sqrt(np.sum(ir ** 2)) + 1e-9
    wet_x = fftconvolve(x, ir)
    out = np.zeros(len(x) + n)
    out[: len(x)] += x
    m = min(len(out), len(wet_x))
    out[:m] += wet_x[:m] * wet * 3.0
    return out


def glue(x, drive=1.4):
    """버스 압축 느낌: 살짝 눌러 한 덩어리로"""
    return np.tanh(x * drive) / np.tanh(drive)


def trim(x, floor=0.003, keep=0.05):
    """들리지 않는 꼬리(-50dB 아래)를 잘라 파일과 겹쳐 울리는 소리를 줄인다."""
    loud = np.nonzero(np.abs(x) > floor)[0]
    if len(loud) == 0:
        return x
    end = min(len(x), loud[-1] + int(keep * SR))
    y = x[:end].copy()
    n = min(len(y), int(keep * SR))
    y[-n:] *= np.linspace(1, 0, n)
    return y


def mixdown(mix, amount=0.12, fade=0.2):
    x = big_room(mix, amount * 1.6)
    return trim(finish(glue(x / (np.max(np.abs(x)) + 1e-9)), fade=fade))


# ---------------------------------------------------------------- 소리 파일

def drum_kick():
    return mixdown(kick(), 0.08)


def drum_snare():
    return mixdown(snare(), 0.14)


def drum_hihat():
    return mixdown(hihat() * 0.8, 0.06, 0.05)


def drum_tom():
    return mixdown(tom(118.0), 0.14)


def drum_crash():
    mix = np.zeros(int(2.8 * SR))
    place(mix, 0.0, crash())
    place(mix, 0.0, kick(0.5), 0.7)
    return mixdown(mix, 0.12, 0.4)


def drum_roll():
    """약 1초: 스네어를 점점 세게 32분음표로 굴리다가 마지막에 하이·미드 탐으로 '두두두'"""
    mix = np.zeros(int(1.15 * SR))
    hits = int(0.78 / 0.035)
    for i in range(hits):
        k = i / hits
        place(mix, i * 0.035, snare(0.12, 0.8) * np.exp(-t_of(0.12) * 10), 0.35 + 0.55 * k)
    for i, f in enumerate((150, 150, 118, 118, 86)):
        place(mix, 0.8 + i * 0.05, tom(f, 0.5), 0.8)
    return mixdown(mix, 0.12, 0.12)


def drum_choke():
    """우클릭을 떼는 순간: 더블 킥 '쿵쿵' + 크래시를 쳤다가 움켜쥐어 끊는 '챙-칫'"""
    mix = np.zeros(int(1.3 * SR))
    place(mix, 0.0, kick(0.6, 1.3))
    place(mix, 0.09, kick(0.6, 1.2))
    place(mix, 0.09, crash(1.0, choke_at=0.42), 1.1)
    place(mix, 0.09, tom(72, 0.9), 0.6)
    return mixdown(mix, 0.1, 0.25)


def drum_stick():
    return mixdown(stick(), 0.08, 0.03)


def drum_stick_count():
    """약 1.6초: 스틱끼리 '딱! 딱! 딱! 딱!' (150bpm 4분음표 = 0.4초 간격)"""
    mix = np.zeros(int(1.65 * SR))
    for i in range(4):
        place(mix, i * 0.4, stick(1.0 if i == 0 else 0.8))
    return mixdown(mix, 0.1, 0.1)


def drum_solo():
    """썬더 비트 7.5초. 박자는 서버 틱과 맞춘다 (150bpm, 4분음표 = 0.4초 = 8틱, 16분음표 = 0.1초 = 2틱).
    0~1.6초 머리 위 스틱 카운트 1-2-3-4 (킥과 플로어 탐이 점점 세게) → 1.6~4.8초 4비트 그루브 (킥 매 박, 스네어 2·4박,
    하이햇 8분음표, 1.6·3.2초 크래시, 4.4~4.8초 탐 필) → 4.8~6.0초 스네어 롤 크레셴도 → 6.2초 드롭."""
    q = 0.4
    total = 7.5
    mix = np.zeros(int(total * SR))

    def at(sec):
        return sec + RNG.uniform(-0.003, 0.003)

    hi, mid, flo, low = 150.0, 118.0, 86.0, 72.0
    # 카운트인: 스틱 "딱 딱 딱 딱" + 박마다 킥·플로어 탐이 커진다
    for i in range(4):
        place(mix, at(i * q), stick(1.0), 0.9 + 0.1 * (i == 0))
        place(mix, at(i * q), kick(0.5), 0.45 + 0.15 * i)
        place(mix, at(i * q), tom(low, 0.6), 0.25 + 0.15 * i)
    place(mix, 1.4, snare(0.3), 0.45)                     # 들어가기 직전 "탁"
    place(mix, 1.5, snare(0.3), 0.6)
    # 그루브 두 바퀴 (8박 × 2마디 = 16박)
    for b in range(8):
        t0 = 1.6 + b * q
        place(mix, at(t0), kick(0.6, 1.2), human(1.05))
        if b % 2 == 1 and b != 7:
            place(mix, at(t0), snare(0.5), human(1.05))
        if b % 4 == 0:
            place(mix, at(t0), crash(2.0), human(0.85))
        for e in range(2):
            if not (b % 4 == 0 and e == 0):
                place(mix, at(t0 + e * q / 2), hihat(0.12, open_=(b % 4 == 3 and e == 1)), human(0.45 + 0.15 * (e == 0)))
        if b % 4 == 3:                                     # 마디 끝: 킥 두 번 (8분음표 뒤)
            place(mix, at(t0 + q * 0.75), kick(0.4), human(0.7))
    for i, f in enumerate((hi, mid, flo, low)):            # 4.4~4.8초 탐 필
        place(mix, at(4.4 + i * 0.1), tom(f, 0.6), human(0.95))
    # 스네어 롤 크레셴도 (32분음표) + 4분음표 킥
    for i in range(24):
        k = i / 24
        place(mix, at(4.8 + i * 0.05), snare(0.18, 0.95) * np.exp(-t_of(0.18) * 9), human(0.3 + 0.7 * k))
        if i % 8 == 0:
            place(mix, at(4.8 + i * 0.05), kick(0.4), 0.55 + 0.4 * k)
    place(mix, 6.0, tom(flo, 0.3), 0.8)
    place(mix, 6.05, tom(low, 0.3), 0.9)
    # 6.2초 드롭: 크래시 두 장 + 킥 + 플로어 탐 한꺼번에, 길게 울린다
    place(mix, 6.2, crash(1.3), 1.1)
    place(mix, 6.21, crash(1.3), 0.7)
    place(mix, 6.2, kick(1.0, 1.5), 1.4)
    place(mix, 6.2, tom(low, 1.3), 1.0)
    x = big_room(mix, 0.3, 1.2)[: len(mix)]
    return finish(glue(x / (np.max(np.abs(x)) + 1e-9), 1.6), fade=0.3)


JOBS = {name: fn for name, fn in globals().items() if name.startswith("drum_") and callable(fn)}


def main():
    only = sys.argv[1:]
    for name, fn in JOBS.items():
        if not only or name in only:
            write(name, fn())


if __name__ == "__main__":
    main()
