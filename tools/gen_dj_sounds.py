"""DJ 컨트롤러 & 런치패드 효과음 (일렉트로닉: 펀치 있는 킥·클랩, 슈퍼소 찹·코드, 턴테이블 스크래치, 필터 라이저, 서브 드롭).

150bpm (4분음표 = 0.4초 = 8틱, 16분음표 = 0.1초 = 2틱) 으로 다른 악기 솔로와 박자를 맞춘다.
- dj_pad_1~4: 4연타가 차례로 쌓인다: 1 킥 → 2 킥 + 클랩 → 3 신스 찹 (+ 하이햇) → 4 코드 샷 (킥 + 클랩 + 슈퍼소 화음)
- dj_scratch: 턴테이블 스크래치 (베이비 스크래치 둘 + 처프, 크로스페이더로 끊음)
- dj_buildup: 누르는 동안 (약 3초): 노이즈·슈퍼소 필터 스윕 + 점점 빨라지는 스네어 롤 + 올라가는 음
- dj_drop: 떼는 순간: 묵직한 킥 + 808 서브 + 화음 + 충격 노이즈
- dj_solo: 7.5초 헤드라이너 라이브 셋: 0~1.6초 포 온 더 플로어 비트 + 엇박 화음, 1.6~3.2초 스크래치,
  3.2~4.8초 신스 리드 아르페지오, 4.8~6.0초 빌드업 (스네어 롤 + 라이저), 6.0~6.2초 숨 고르기, 6.2초 드롭 (서브 + 워블)
- dj_inspect: 핑거 드러밍 패드 체크 (0.3초부터 16타)
사용법: python3 tools/gen_dj_sounds.py [이름...]
"""
import sys

import numpy as np

import gen_synth_sounds as ss
from gen_sounds import SR, filt, finish, write
from gen_drum_sounds import big_room, glue, place, t_of, trim, noise

RNG = np.random.default_rng(7777)
BEAT = 0.4
S16 = 0.1


def edm_kick(seconds=0.45, punch=1.0):
    t = t_of(seconds)
    f = 48 + 160 * np.exp(-t * 38)
    body = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 6.5)
    click = filt(noise(len(t)), ("high", 2500, 0.7)) * np.exp(-t * 400) * 0.5 * punch
    return np.tanh((body * 1.3 + click) * 1.8) * 0.9


def clap(seconds=0.35):
    t = t_of(seconds)
    burst = np.zeros(len(t))
    for k, d in enumerate((0.0, 0.009, 0.018, 0.027)):
        burst += (t >= d) * np.exp(-np.clip(t - d, 0, None) * (160 if k < 3 else 18))
    x = filt(noise(len(t)), ("peak", 1200, 0.9, 8.0), ("high", 600, 0.7), ("low", 9000, 0.7))
    return x * burst * 0.8


def hat(seconds=0.08, open_=False):
    t = t_of(seconds)
    x = filt(noise(len(t)), ("high", 7500, 0.7), ("peak", 10000, 1.0, 4.0))
    return x * np.exp(-t * (12 if open_ else 70)) * 0.45


def chop(note=81, seconds=0.16):
    """신스 찹: 짧게 끊은 슈퍼소 + 모음 필터"""
    t = t_of(seconds)
    x = ss.saw(ss.hz(note), t, 0.25, 5) + ss.saw(ss.hz(note + 7), t, 0.2, 3) * 0.6
    x = filt(x, ("peak", 900, 2.0, 8.0), ("peak", 2400, 2.0, 6.0), ("low", 7000, 0.7))
    return x * ss.env(t, 0.002, 0.08, 0.3, seconds - 0.03, 0.03) * 0.5


def chord_shot(notes=(69, 72, 76, 81), seconds=0.9):
    return ss.supersaw(notes, seconds, decay=0.25, sustain=0.2, cut0=8000, cut1=1400, cut_rate=6.0)


def master(x, room=0.14, drive=1.35, fade=0.12):
    return ss.master(x, room, drive, fade)


def dj_pad(i):
    mix = np.zeros(int(1.0 * SR))
    place(mix, 0.0, edm_kick(), 1.0)
    if i >= 1:
        place(mix, 0.0, clap(), 0.8)
    if i >= 2:
        place(mix, 0.0, chop(81 if i == 2 else 84), 0.8)
        place(mix, 0.0, hat(), 0.6)
    if i >= 3:
        place(mix, 0.0, chord_shot(), 0.9)
    return master(mix, 0.12 + 0.04 * i, 1.4)


def scratch_source(seconds):
    """스크래치에 쓰는 원음: '아-' 모음처럼 울리는 톱니 버즈 + 숨소리"""
    t = t_of(seconds)
    f = 180 + 30 * np.sin(2 * np.pi * 0.7 * t)
    buzz = ss.saw(1.0, np.cumsum(f) / SR)
    x = filt(buzz, ("peak", 700, 3.0, 12.0), ("peak", 1150, 3.0, 9.0), ("peak", 2600, 3.0, 6.0))
    return x + filt(noise(len(t)), ("peak", 3000, 1.0, 6.0)) * 0.15


def scratch(moves, seconds):
    """moves: (시작 초, 길이 초, 앞뒤 거리 초, 크로스페이더 열림 여부). 레코드를 손으로 앞뒤로 민다."""
    t = t_of(seconds)
    src = scratch_source(2.0)
    pos = np.full(len(t), 0.5)
    gate = np.zeros(len(t))
    for start, dur, dist, open_ in moves:
        a = int(start * SR)
        b = min(len(t), int((start + dur) * SR))
        k = np.linspace(0, 1, b - a)
        pos[a:b] = pos[a - 1 if a > 0 else 0] + dist * 0.5 * (1 - np.cos(np.pi * k))
        gate[a:b] = 1.0 if open_ else 0.0
        pos[b:] = pos[b - 1]
    speed = np.abs(np.gradient(pos) * SR)
    idx = np.clip(pos * SR, 0, len(src) - 1)
    y = np.interp(idx, np.arange(len(src)), src)
    y *= np.clip(speed / 1.2, 0, 1.2) * filt(gate, ("low", 400, 0.7))
    return filt(y, ("high", 120, 0.7)) * 0.9


def dj_scratch():
    moves = [(0.0, 0.12, 0.10, True), (0.12, 0.12, -0.10, True), (0.26, 0.1, 0.08, True), (0.36, 0.1, -0.08, False),
             (0.48, 0.06, 0.05, True), (0.54, 0.06, -0.05, True), (0.62, 0.18, 0.16, True)]
    x = scratch(moves, 1.0)
    mix = np.zeros(int(1.0 * SR))
    place(mix, 0.0, x, 1.0)
    place(mix, 0.0, edm_kick(punch=0.6), 0.5)
    return master(mix, 0.1, 1.3)


def snare_roll(seconds, start_rate=2, end_rate=16):
    """점점 빨라지는 스네어 롤 (초당 start_rate → end_rate 번)"""
    out = np.zeros(int(seconds * SR))
    t = 0.0
    while t < seconds:
        k = t / seconds
        rate = start_rate * (end_rate / start_rate) ** k
        place(out, t, clap(0.12) * 0.6 + filt(noise(int(0.12 * SR)), ("high", 1500, 0.7)) * 0.0, 0.35 + 0.6 * k)
        t += 1.0 / rate
    return out


def dj_buildup():
    seconds = 3.0
    t = t_of(seconds)
    mix = np.zeros(len(t))
    riser = ss.noise_riser(seconds) * 0.5
    saws = ss.supersaw((57, 64, 69, 72), seconds, attack=0.3, decay=5.0, sustain=1.0, cut0=300, cut1=300)
    cut = 300 + 7000 * (t / seconds) ** 2
    saws = ss.svf(saws, cut, 2.5) * (0.3 + 0.7 * t / seconds)
    place(mix, 0.0, riser, 1.0)
    place(mix, 0.0, saws, 0.6)
    place(mix, 0.0, snare_roll(seconds), 0.8)
    pitch = np.sin(2 * np.pi * np.cumsum(300 * 2 ** (2 * t / seconds)) / SR) * 0.12 * (t / seconds)
    place(mix, 0.0, pitch, 1.0)
    mix = filt(mix, ("low", 11000, 0.7))
    return master(mix, 0.15, 1.3, fade=0.1) * 0.8     # 고음 노이즈가 많아 OGG 로 줄이면 튀므로 한 단계 낮춘다


def sub808(seconds=1.4, note=33):
    t = t_of(seconds)
    f = ss.hz(note) * (1 + 1.5 * np.exp(-t * 30))
    x = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 1.4)
    return np.tanh(x * 2.2) * 0.85


def dj_drop():
    mix = np.zeros(int(1.8 * SR))
    place(mix, 0.0, edm_kick(0.6, 1.3), 1.0)
    place(mix, 0.0, sub808(1.5), 0.9)
    place(mix, 0.0, chord_shot((57, 64, 69, 72, 76), 1.2), 0.7)
    place(mix, 0.0, filt(noise(int(1.2 * SR)), ("low", 3000, 0.7)) * np.exp(-t_of(1.2) * 3.5), 0.5)
    place(mix, 0.0, clap(), 0.8)
    return master(mix, 0.2, 1.5, fade=0.25)


def wobble(note, seconds, rate=4.0):
    t = t_of(seconds)
    x = ss.saw(ss.hz(note), t, 0.15, 3) + np.sin(2 * np.pi * ss.hz(note - 12) * t) * 0.8
    cut = 250 + 2200 * (0.5 + 0.5 * np.sin(2 * np.pi * rate * t - np.pi / 2))
    return ss.svf(x, cut, 3.0) * ss.env(t, 0.005, 5.0, 1.0, seconds - 0.05, 0.05) * 0.7


def dj_solo():
    total = 7.5
    mix = np.zeros(int(total * SR))
    # 0~4.8초: 포 온 더 플로어 킥, 2·4박 클랩, 8분음표 하이햇
    for b in range(12):
        place(mix, b * BEAT, edm_kick(), 0.9)
        if b % 2 == 1:
            place(mix, b * BEAT, clap(), 0.7)
        place(mix, b * BEAT + 0.2, hat(0.09), 0.5)
    # 0~1.6초: 엇박 화음 (Am)
    for b in range(4):
        place(mix, b * BEAT + 0.2, chord_shot((57, 64, 69, 72), 0.25), 0.45)
    # 1.6~3.2초: 스크래치
    moves = []
    t = 0.0
    while t < 1.6:
        d = 0.1 if int(t / 0.1) % 4 else 0.2
        moves.append((t, d * 0.9, 0.09 if len(moves) % 2 == 0 else -0.09, int(t / 0.1) % 3 != 2))
        t += d
    place(mix, 1.6, scratch(moves, 1.6), 0.9)
    # 3.2~4.8초: 신스 리드 아르페지오 16분음표
    arp = [69, 72, 76, 81, 76, 72, 69, 72, 65, 69, 72, 77, 72, 69, 65, 69]
    for i, n in enumerate(arp):
        place(mix, 3.2 + i * S16, ss.lead(n + 12, 0.09, 1.0), 0.4)
    # 4.8~6.0초: 빌드업
    place(mix, 4.8, snare_roll(1.2, 4, 20), 0.8)
    place(mix, 4.8, ss.noise_riser(1.2) * 0.6, 1.0)
    # 6.2초: 드롭 (킥 + 서브 + 화음 + 워블 베이스, 매 박 킥)
    place(mix, 6.2, chord_shot((57, 64, 69, 72, 76), 1.2), 0.6)
    place(mix, 6.2, sub808(1.3), 0.8)
    place(mix, 6.2, wobble(45, 1.25, 5.0), 0.6)
    for b in range(4):
        place(mix, 6.2 + b * BEAT, edm_kick(0.4, 1.2), 1.0)
        if b % 2 == 1:
            place(mix, 6.2 + b * BEAT, clap(), 0.7)
    x = big_room(mix, 0.12, 0.8)[: len(mix)]
    return finish(glue(x / (np.max(np.abs(x)) + 1e-9), 1.45), fade=0.25)


def dj_inspect():
    mix = np.zeros(int(3.0 * SR))
    pattern = [0, 2, 1, 2, 0, 0, 1, 3, 0, 2, 1, 2, 0, 3, 1, 3]     # 0 킥, 1 클랩, 2 하이햇, 3 찹
    for i, p in enumerate(pattern):
        at = 0.3 + i * S16
        if p == 0:
            place(mix, at, edm_kick(0.3), 0.8)
        elif p == 1:
            place(mix, at, clap(0.25), 0.7)
        elif p == 2:
            place(mix, at, hat(), 0.6)
        else:
            place(mix, at, chop(81 + (i % 3) * 3, 0.12), 0.6)
    place(mix, 2.0, chord_shot((69, 72, 76), 0.5), 0.6)
    return master(mix, 0.14, 1.3)


JOBS = {"dj_pad_%d" % (i + 1): (lambda i=i: dj_pad(i)) for i in range(4)}
JOBS.update({"dj_scratch": dj_scratch, "dj_buildup": dj_buildup, "dj_drop": dj_drop, "dj_solo": dj_solo,
             "dj_inspect": dj_inspect})


def main():
    only = sys.argv[1:]
    for name, fn in JOBS.items():
        if not only or name in only:
            write(name, fn())


if __name__ == "__main__":
    main()
