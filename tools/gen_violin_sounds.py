"""콘서트 바이올린 효과음 (가산 합성: 활로 긋는 현의 톱니형 배음 + 비브라토 + 활 털 잡음 + 바이올린 몸통 공명 + 방 울림).

- violin_spiccato_1~4: 짧고 날카롭게 튀기는 활 (D5 → F#5 → A5 → D6 로 올라가는 4음)
- violin_pizzicato: 손가락으로 현을 튕기는 발현 (A4 + D5 겹음, Karplus-Strong)
- violin_legato_charge: 길게 그으며 올라가는 긴장된 선율 (약 3초, 반복 재생)
- violin_legato_release: 고음 폭발 (E6 강한 악센트 + 화음)
- violin_tune: 활에 송진을 4번 문지르고, 개방현 G3-D4-A4-E5 를 차례로 튕긴 뒤 A4 를 한 번 긋는다 (자세히 보기 84틱)
- violin_solo: 7.5초 파가니니풍 카덴차 (150bpm, 16분음표 = 0.1초 = 2틱)
  0~1.6초 솟구치는 음계 런(32분음표), 1.6~4.8초 16분음표 아르페지오 (D-A-Bm-G, 마디 첫 박 32·48·64·80틱 겹음),
  4.8~6.0초 트릴 크레셴도, 6.2초 최고음 E6 + 화음 피날레.
사용법: python3 tools/gen_violin_sounds.py [이름...]
"""
import sys

import numpy as np

from gen_sounds import SR, filt, finish, write
from gen_drum_sounds import big_room, glue, place, t_of, trim

RNG = np.random.default_rng(5150)
BODY = (("peak", 280, 2.0, 6.0), ("peak", 460, 2.5, 4.0), ("peak", 1100, 1.5, 2.0), ("peak", 2900, 1.2, 5.0),
        ("peak", 4800, 1.5, -4.0), ("low", 9000, 0.7))


def hz(note):
    return 440.0 * 2 ** ((note - 69) / 12)


def bowed(note, seconds, attack=0.04, release=0.08, vib=0.25, vib_delay=0.15, bright=1.0, accent=0.0, glide=None):
    """활로 긋는 소리: 배음 1/n (짝수 배음 약간 약하게) + 지연 비브라토 + 활 잡음"""
    t = t_of(seconds)
    f0 = hz(note)
    if glide is not None:
        f0 = f0 * 2 ** ((glide - note) / 12 * np.clip(t / seconds, 0, 1))
    vrate = RNG.uniform(5.2, 6.0)
    depth = vib * np.clip((t - vib_delay) / 0.25, 0, 1)
    f = f0 * 2 ** (depth * np.sin(2 * np.pi * vrate * t) / 12)
    phase = 2 * np.pi * np.cumsum(f) / SR
    x = np.zeros(len(t))
    nmax = int(min(40, 9000 / max(f0, 1)))
    for n in range(1, nmax + 1):
        amp = (1.0 / n) * (0.75 if n % 2 == 0 else 1.0) * (bright ** (n / 10))
        x += amp * np.sin(n * phase + RNG.uniform(0, 6.28))
    noise = filt(RNG.uniform(-1, 1, len(t)), ("high", 1800, 0.7), ("low", 7000, 0.7)) * 0.06
    env = np.clip(t / attack, 0, 1) ** 1.5 * np.clip((seconds - t) / release, 0, 1)
    if accent:
        env = env * (1 + accent * np.exp(-t * 18))
    scratch = filt(RNG.uniform(-1, 1, len(t)), ("peak", 3000, 1.0, 6.0)) * np.exp(-t * 60) * 0.12 * (1 + accent)
    return filt((x * 0.35 + noise) * env + scratch, *BODY)


def spiccato(note, accent=1.0):
    """짧게 튀기는 활: 강한 어택 + 짧은 몸통 울림"""
    return bowed(note, 0.22, attack=0.006, release=0.12, vib=0.0, bright=1.15, accent=accent)


def pluck(note, seconds=1.0, bright=0.6):
    """Karplus-Strong 발현 + 몸통 공명"""
    n = int(seconds * SR)
    period = int(round(SR / hz(note)))
    buf = RNG.uniform(-1, 1, period) * 0.8
    buf = np.convolve(buf, np.ones(3) / 3, mode="same")
    out = np.zeros(n)
    damp = 0.996 - 0.004 * (1 - bright)
    for i in range(n):
        v = buf[i % period]
        out[i] = v
        buf[i % period] = damp * 0.5 * (v + buf[(i + 1) % period])
    out *= np.exp(-np.arange(n) / SR * 2.2)
    return filt(out, *BODY)


def master(x, room=0.2, fade=0.15, drive=1.2):
    y = big_room(x, room, 1.1)
    y = y / (np.max(np.abs(y)) + 1e-9)
    return trim(finish(glue(y, drive), fade=fade))


SPICCATO = (74, 78, 81, 86)     # D5 F#5 A5 D6


def violin_spiccato(i):
    return master(spiccato(SPICCATO[i], 1.0 + 0.4 * (i == 3)), 0.18)


def violin_pizzicato():
    mix = np.zeros(int(1.2 * SR))
    place(mix, 0.0, pluck(69, 1.0), 0.8)
    place(mix, 0.012, pluck(74, 1.0, 0.7), 0.7)
    return master(mix, 0.2)


def violin_legato_charge():
    """3초: D5 에서 반음씩 기어오르는 긴 활 (크레셴도)"""
    mix = np.zeros(int(3.0 * SR))
    notes = [74, 75, 76, 77, 78, 79, 80, 81]
    for i, n in enumerate(notes):
        seg = bowed(n, 0.42, attack=0.05, release=0.06, vib=0.3, vib_delay=0.05, bright=0.9 + 0.04 * i)
        place(mix, i * 0.37, seg, 0.4 + 0.08 * i)
    return master(mix, 0.22, fade=0.2)


def violin_legato_release():
    mix = np.zeros(int(1.6 * SR))
    place(mix, 0.0, bowed(88, 1.2, attack=0.004, release=0.5, vib=0.35, vib_delay=0.08, bright=1.3, accent=1.5), 1.0)
    place(mix, 0.0, bowed(81, 1.0, attack=0.004, release=0.5, vib=0.3, bright=1.1, accent=1.0), 0.55)
    place(mix, 0.0, bowed(76, 0.9, attack=0.004, release=0.5, vib=0.3, bright=1.0, accent=1.0), 0.4)
    return master(mix, 0.25, fade=0.25, drive=1.4)


def rosin_rub(seconds=0.28):
    """송진 위를 활 털이 '스윽' 문지르는 소리: 거친 고음 잡음, 가운데가 가장 크다"""
    t = t_of(seconds)
    grit = RNG.uniform(-1, 1, len(t)) * (1 + 0.6 * (RNG.random(len(t)) < 0.02))
    x = filt(grit, ("peak", 3600, 0.8, 9.0), ("high", 900, 0.7), ("low", 8000, 0.7))
    return x * np.sin(np.pi * np.clip(t / seconds, 0, 1)) ** 1.2


def violin_tune():
    """자세히 보기와 같은 박자: 0.2·0.5·0.8·1.1초 송진 문지르기 → 1.8·2.1·2.4·2.7초 개방현 G·D·A·E → 3.0초 A 긋기"""
    mix = np.zeros(int(4.2 * SR))
    for i in range(4):
        place(mix, 0.2 + i * 0.3, rosin_rub(), 0.35)
    for i, n in enumerate((55, 62, 69, 76)):
        place(mix, 1.8 + i * 0.3, pluck(n, 0.9, 0.5), 0.75)
    place(mix, 3.0, bowed(69, 0.8, attack=0.08, release=0.25, vib=0.15), 0.6)
    return master(mix, 0.18, fade=0.2)


def violin_solo():
    total = 7.5
    mix = np.zeros(int(total * SR))
    # 0~1.6초: D 장조 음계를 32분음표로 두 옥타브 솟구친다 (32음)
    scale = [62, 64, 66, 67, 69, 71, 73, 74]
    run = [scale[i % 8] + 12 * (i // 8) for i in range(24)] + [86, 88, 90, 91, 93, 91, 90, 88]
    for i, n in enumerate(run):
        place(mix, i * 0.05, bowed(n, 0.07, attack=0.004, release=0.02, vib=0.0, bright=1.1, accent=0.3), 0.55)
    # 1.6~4.8초: 16분음표 아르페지오 (현을 건너뛰는 브리지 아르페지오), 반 마디마다 첫 박 겹음
    chords = [(62, 69, 78, 86), (57, 64, 73, 81), (59, 66, 74, 83), (55, 62, 71, 79)]
    for ci, ch in enumerate(chords):
        start = 1.6 + ci * 0.8
        for k in range(8):
            n = ch[[0, 1, 2, 3, 2, 1, 2, 3][k]]
            place(mix, start + k * 0.1, spiccato(n, 0.6), 0.5)
        place(mix, start, bowed(ch[1], 0.35, attack=0.004, release=0.1, vib=0.2, accent=1.2), 0.5)
        place(mix, start, bowed(ch[2], 0.35, attack=0.004, release=0.1, vib=0.2, accent=1.2), 0.45)
    # 4.8~6.0초: A5-B5 트릴, 점점 크게 + 한 옥타브씩 오르는 끝
    for i in range(24):
        k = i / 24
        n = 81 + (2 if i % 2 else 0) + (12 if i >= 18 else 0)
        place(mix, 4.8 + i * 0.05, bowed(n, 0.06, attack=0.003, release=0.02, vib=0.0, bright=1.0 + k * 0.3), 0.3 + 0.5 * k)
    # 6.2초: 최고음 E6 + D 장조 화음 (길게)
    place(mix, 6.2, bowed(88, 1.25, attack=0.004, release=0.5, vib=0.4, vib_delay=0.1, bright=1.3, accent=1.5), 1.0)
    place(mix, 6.2, bowed(78, 1.15, attack=0.004, release=0.5, vib=0.35, bright=1.1, accent=1.0), 0.55)
    place(mix, 6.2, bowed(62, 1.15, attack=0.004, release=0.5, vib=0.3, bright=0.9, accent=1.0), 0.5)
    x = big_room(mix, 0.28, 1.2)[: len(mix)]
    return finish(glue(x / (np.max(np.abs(x)) + 1e-9), 1.3), fade=0.3)


JOBS = {"violin_spiccato_%d" % (i + 1): (lambda i=i: violin_spiccato(i)) for i in range(4)}
JOBS.update({"violin_pizzicato": violin_pizzicato, "violin_legato_charge": violin_legato_charge,
             "violin_legato_release": violin_legato_release, "violin_tune": violin_tune, "violin_solo": violin_solo})


def main():
    only = sys.argv[1:]
    for name, fn in JOBS.items():
        if not only or name in only:
            write(name, fn())


if __name__ == "__main__":
    main()
