"""풀 드럼 세트 효과음을 직접 합성해 .ogg 로 저장한다 (gen_sounds.py 의 필터·잔향 도구를 함께 쓴다).

- 킥: 피치가 떨어지는 사인(120→50Hz) + 비터 '탁' + 낮은 쿵
- 스네어: 두 톤(185·330Hz) + 스네어 와이어(밴드 노이즈) + 림 클릭
- 하이햇: 비조화 사각파 금속음 + 고역 노이즈, 짧게 닫힘
- 탐: 사인 피치 드롭 + 2배음 (게임이 높낮이를 바꿔 하이·미드·플로어 탐으로 쓴다)
- 크래시: 수십 개의 비조화 부분음 + 밝은 노이즈, 길게 퍼진다
솔로(drum_solo)는 150bpm, 16분음표 = 0.1초 = 서버 2틱. Java DrumConfig 의 박자와 같다:
  0~1.6초(0~32틱) 탐 필인, 1.6~4.8초(32~96틱) 더블 킥 폭풍(마디 첫 박 크래시 32·64틱),
  4.8~6.0초(96~120틱) 스네어 롤 크레셴도, 6.2초(124틱) 피날레, 7.5초 끝.
사용법: python3 tools/gen_drum_sounds.py [이름...]
"""
import sys

import numpy as np

from gen_sounds import SR, filt, finish, room, write

RNG = np.random.default_rng(2026)


def t_of(seconds):
    return np.arange(int(seconds * SR)) / SR


def place(mix, start, x, gain=1.0):
    a = int(start * SR)
    if a >= len(mix):
        return
    mix[a:a + len(x)] += x[: len(mix) - a] * gain


def noise(n):
    return RNG.uniform(-1, 1, n)


# ---------------------------------------------------------------- 낱소리

def kick(seconds=0.55, punch=1.0):
    t = t_of(seconds)
    f = 50 + 75 * np.exp(-t * 32)
    body = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 6.5)
    click = filt(noise(len(t)), ("high", 1500, 0.7)) * np.exp(-t * 380) * 0.55 * punch
    thump = filt(noise(len(t)), ("low", 220, 0.7), ("low", 220, 0.7)) * np.exp(-t * 45) * 1.4
    x = np.tanh((body * 1.1 + click + thump) * 1.6)
    return filt(x, ("peak", 60, 0.9, 3.0), ("peak", 3500, 1.0, 2.0))


def snare(seconds=0.45, bright=1.0):
    t = t_of(seconds)
    tone = (np.sin(2 * np.pi * 185 * t * (1 + 0.05 * np.exp(-t * 40))) * 0.8
            + np.sin(2 * np.pi * 330 * t) * 0.45) * np.exp(-t * 24)
    wires = filt(noise(len(t)), ("high", 1800, 0.7), ("low", 9500, 0.7)) * np.exp(-t * 13) * 1.35 * bright
    rim = filt(noise(len(t)), ("peak", 3200, 2.0, 10.0)) * np.exp(-t * 300) * 0.25
    return np.tanh((tone + wires + rim) * 1.3)


def hihat(seconds=0.16, open_=False):
    t = t_of(seconds)
    metal = np.zeros(len(t))
    for f in (317, 465, 589, 789, 1043, 1311, 1593, 2050):
        metal += np.sign(np.sin(2 * np.pi * f * 3.1 * t + RNG.uniform(0, 6)))
    metal = filt(metal / 8, ("high", 6500, 0.7), ("peak", 9500, 1.0, 4.0))
    hiss = filt(noise(len(t)), ("high", 7500, 0.7)) * 0.7
    env = np.exp(-t * (9 if open_ else 48))
    return (metal * 0.8 + hiss) * env


def tom(f0=110.0, seconds=0.85):
    t = t_of(seconds)
    f = f0 * (1 + 0.45 * np.exp(-t * 18))
    ph = 2 * np.pi * np.cumsum(f) / SR
    x = (np.sin(ph) + 0.25 * np.sin(1.52 * ph)) * np.exp(-t * 4.5)
    x += filt(noise(len(t)), ("low", 2500, 0.7)) * np.exp(-t * 60) * 0.5
    return np.tanh(x * 1.4)


def crash(seconds=2.6, choke_at=None):
    t = t_of(seconds)
    x = np.zeros(len(t))
    for _ in range(70):
        f = RNG.uniform(320, 11000)
        d = RNG.uniform(0.9, 3.2)
        x += np.sin(2 * np.pi * f * t + RNG.uniform(0, 6)) * np.exp(-t * d) * RNG.uniform(0.3, 1.0)
    x = x / 25
    x += filt(noise(len(t)), ("high", 3000, 0.7)) * (np.exp(-t * 1.6) * 0.5 + np.exp(-t * 14) * 0.9)
    x = filt(x, ("high", 280, 0.7), ("low", 13000, 0.7))
    x *= np.clip(t / 0.002, 0, 1)
    if choke_at is not None:  # 손으로 심벌을 움켜쥐어 끊는다
        x *= np.clip((choke_at - t) / 0.035 + 1, 0, 1)
    return x


def stick(accent=1.0):
    t = t_of(0.14)
    x = filt(noise(len(t)), ("peak", 2600, 2.0, 12.0), ("high", 800, 0.7)) * np.exp(-t * 130)
    x += (np.sin(2 * np.pi * 1150 * t) + 0.6 * np.sin(2 * np.pi * 2380 * t)) * np.exp(-t * 55) * 0.5
    return np.tanh(x * 1.8) * accent * 0.85


def mixdown(mix, amount=0.12, fade=0.2):
    return finish(room(mix, amount), fade=fade)


# ---------------------------------------------------------------- 소리 파일

def drum_kick():
    return mixdown(kick(), 0.08)


def drum_snare():
    return mixdown(snare(), 0.14)


def drum_hihat():
    return mixdown(hihat() * 0.8, 0.06, 0.05)


def drum_tom():
    return mixdown(tom(120.0), 0.12)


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
    for i, f in enumerate((180, 180, 140, 140, 110)):
        place(mix, 0.8 + i * 0.05, tom(f, 0.35), 0.8)
    return mixdown(mix, 0.12, 0.12)


def drum_choke():
    """우클릭을 떼는 순간: 더블 킥 '쿵쿵' + 크래시를 쳤다가 움켜쥐어 끊는 '챙-칫'"""
    mix = np.zeros(int(1.3 * SR))
    place(mix, 0.0, kick(0.6, 1.3))
    place(mix, 0.09, kick(0.6, 1.2))
    place(mix, 0.09, crash(1.0, choke_at=0.42), 1.1)
    place(mix, 0.09, tom(85, 0.7), 0.6)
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
    six = 0.1
    total = 7.5
    mix = np.zeros(int(total * SR))
    # 0~1.6초: 크래시와 함께 시작, 탐 필인 (하이→미드→플로어), 4분음표마다 킥
    place(mix, 0.0, crash(2.0))
    place(mix, 0.0, kick())
    toms = [200, 200, 165, 165, 130, 130, 100, 100]
    for i in range(16):
        place(mix, i * six, tom(toms[(i // 2) % 8], 0.4), 0.85)
        if i % 4 == 0:
            place(mix, i * six, kick(0.4), 0.9)
    # 1.6~4.8초: 더블 킥 폭풍 + 2·4박 스네어 + 마디 첫 박 크래시 + 마디 끝 탐 필
    for i in range(32):
        at = 1.6 + i * six
        place(mix, at, kick(0.35, 0.9), 0.8)
        if i % 4 == 2:
            place(mix, at, snare(0.35), 1.0)
        if i % 2 == 1:
            place(mix, at, hihat(0.12), 0.5)
        if i % 16 == 0:
            place(mix, at, crash(1.8), 0.9)
        if i % 16 >= 12:
            place(mix, at + 0.05, tom(toms[(i % 4) * 2], 0.3), 0.7)
    # 4.8~6.0초: 스네어 롤 크레셴도 (32분음표)
    for i in range(24):
        k = i / 24
        place(mix, 4.8 + i * 0.05, snare(0.1, 0.9) * np.exp(-t_of(0.1) * 12), 0.4 + 0.6 * k)
        if i % 4 == 0:
            place(mix, 4.8 + i * 0.05, kick(0.3), 0.6 + 0.3 * k)
    for i, f in enumerate((200, 165, 130, 100)):
        place(mix, 6.0 + i * 0.05, tom(f, 0.3), 0.9)
    # 6.2초 피날레: 크래시 + 킥 + 플로어 탐 한꺼번에, 길게 울린다
    place(mix, 6.2, crash(1.3), 1.2)
    place(mix, 6.2, kick(0.8, 1.4), 1.3)
    place(mix, 6.2, tom(85, 1.2), 0.9)
    return finish(room(mix, 0.12)[: len(mix)], fade=0.3)


JOBS = {name: fn for name, fn in globals().items() if name.startswith("drum_") and callable(fn)}


def main():
    only = sys.argv[1:]
    for name, fn in JOBS.items():
        if not only or name in only:
            write(name, fn())


if __name__ == "__main__":
    main()
