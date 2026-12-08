"""보컬 (스테이지 마이크) 효과음: 포먼트 합성 목소리 (성대 톱니 + 모음 공명 + 숨소리 + 비브라토) + 코러스 + 비트박스.

150bpm (4분음표 = 0.4초 = 8틱, 16분음표 = 0.1초 = 2틱).
- vocal_note_1~4: "아-" A4 → C5 → D5 → E5, 4번째는 화음 코러스가 겹친다
- vocal_shout: "헤이!" 힘 있게 내지르는 샤우트 (숨 터짐 + 거친 '에' + 끝을 떨어뜨림)
- vocal_high_charge: 누르는 동안 (약 3초): "아-" 가 반음씩 올라가며 커지고 코러스가 쌓인다
- vocal_high_release: 떼는 순간: 높은 E5 벨팅 + A 장조 코러스 화음
- vocal_solo: 7.5초 심포닉 보컬 피날레: 0~1.6초 코러스 + 비트박스, 1.6~4.8초 리드 선율, 4.8~6.0초 멜리스마 런,
  6.2초 최고음 A5 + 웅장한 코러스
- vocal_inspect: 마이크 톡톡 (0.2·0.45초) → "음-" → 발성 스케일 도레미파솔파미레도 (1.0초~) → "아-"
사용법: python3 tools/gen_vocal_sounds.py [이름...]
"""
import sys

import numpy as np

import gen_synth_sounds as ss
from gen_sounds import SR, filt, finish, write
from gen_drum_sounds import big_room, glue, place, t_of, noise

RNG = np.random.default_rng(8888)
VOWELS = {"a": (800, 1200, 2800), "o": (480, 850, 2800), "e": (500, 1900, 2600), "i": (320, 2300, 3000),
          "m": (280, 1100, 2400)}


def voice(note, seconds, vowel="a", effort=0.6, attack=0.05, release=0.12, vib=0.3, vib_delay=0.25, scoop=0.4,
          breath=0.08, glide_to=None, fall=0.0):
    t = t_of(seconds)
    semi = -scoop * np.clip(1 - t / 0.08, 0, 1) ** 2
    if glide_to is not None:
        semi += (glide_to - note) * np.clip(t / seconds, 0, 1) ** 1.3
    if fall:
        semi -= fall * np.clip((t - (seconds - 0.25)) / 0.25, 0, 1) ** 2
    semi += vib * np.clip((t - vib_delay) / 0.25, 0, 1) * np.sin(2 * np.pi * 5.5 * t)
    f = ss.hz(note) * 2 ** ((semi + RNG.normal(0, 0.02, len(t)).cumsum() * 0.0) / 12)
    phase = np.cumsum(f) / SR
    src = 2 * (phase % 1.0) - 1                                 # 성대: 톱니
    src = filt(src, ("low", 2500 + 3500 * effort, 0.7))         # 세게 낼수록 밝다
    f1, f2, f3 = VOWELS[vowel]
    x = filt(src, ("peak", f1, f1 / 90, 16.0), ("peak", f2, f2 / 110, 13.0), ("peak", f3, f3 / 160, 10.0),
             ("peak", 3100, 2.0, 4.0 + 4 * effort), ("high", 110, 0.7))
    air = filt(noise(len(t)), ("peak", f2, 3.0, 10.0), ("high", 1500, 0.7)) * breath
    env = np.clip(t / attack, 0, 1) * np.clip((seconds - t) / release, 0, 1)
    y = (x / (np.max(np.abs(x)) + 1e-9) + air) * env
    if effort > 0.85:
        y = np.tanh(y * (1 + 2 * (effort - 0.85) * 6)) * 0.8
    return y


def choir(notes, seconds, vowel="a", **kw):
    mix = np.zeros(int(seconds * SR))
    for n in notes:
        for d in (-0.07, 0.0, 0.08):                            # 사람마다 조금씩 다른 음
            v = voice(n + d, seconds, vowel, vib=0.25 + RNG.uniform(0, 0.15), **kw)
            place(mix, RNG.uniform(0, 0.02), v, 0.3)
    return mix


def master(x, room=0.28, drive=1.25, fade=0.15):
    return ss.master(x, room, drive, fade)


def vocal_note(i):
    notes = (69, 72, 74, 76)
    mix = np.zeros(int(0.9 * SR))
    place(mix, 0.0, voice(notes[i], 0.32, "a", 0.7, attack=0.02, release=0.1, vib=0.15, scoop=0.5), 1.0)
    if i == 3:
        place(mix, 0.0, choir((69, 73, 76), 0.45, "a", effort=0.6, attack=0.02), 0.7)
    return master(mix, 0.25)


def vocal_shout():
    mix = np.zeros(int(1.1 * SR))
    t = t_of(0.1)
    place(mix, 0.0, filt(noise(len(t)), ("high", 900, 0.7)) * np.exp(-t * 30) * 0.6, 1.0)   # 'ㅎ' 숨 터짐
    place(mix, 0.03, voice(74, 0.55, "e", 1.0, attack=0.01, release=0.15, vib=0.0, scoop=2.0, breath=0.2, fall=4.0),
          1.0)
    place(mix, 0.03, voice(62, 0.5, "e", 0.95, attack=0.01, release=0.15, vib=0.0, scoop=1.5, breath=0.1, fall=3.0),
          0.5)
    return master(mix, 0.3, 1.5)


def vocal_high_charge():
    mix = np.zeros(int(3.1 * SR))
    for i, n in enumerate((69, 70, 71, 72, 73, 74)):
        k = i / 5
        place(mix, i * 0.5, voice(n, 0.55, "a", 0.5 + 0.45 * k, attack=0.06, release=0.06, vib=0.2 + 0.2 * k), 0.5 + 0.4 * k)
        place(mix, i * 0.5, choir((n - 12, n - 5), 0.55, "o", effort=0.4, attack=0.1, release=0.08), 0.25 + 0.4 * k)
    return master(mix, 0.3, 1.3, fade=0.12)


def vocal_high_release():
    mix = np.zeros(int(2.0 * SR))
    place(mix, 0.0, voice(76, 1.4, "a", 1.0, attack=0.01, release=0.4, vib=0.45, vib_delay=0.2, scoop=1.5), 1.0)
    place(mix, 0.0, choir((57, 64, 69, 73), 1.4, "a", effort=0.8, attack=0.02, release=0.4), 0.8)
    return master(mix, 0.35, 1.4, fade=0.3)


def beatbox(seconds, start=0.0, mix=None):
    """B(입술 킥) · ts(하이햇) · K(스네어)"""
    t1 = t_of(0.18)
    kick = np.sin(2 * np.pi * np.cumsum(60 + 90 * np.exp(-t1 * 40)) / SR) * np.exp(-t1 * 18)
    t2 = t_of(0.07)
    hat = filt(noise(len(t2)), ("high", 6000, 0.7)) * np.exp(-t2 * 60) * 0.5
    t3 = t_of(0.14)
    snare = filt(noise(len(t3)), ("peak", 2200, 1.5, 8.0), ("high", 700, 0.7)) * np.exp(-t3 * 28) * 0.8
    b = 0.0
    while b < seconds - 0.01:
        beat = int(round(b / 0.4))
        place(mix, start + b, kick if beat % 2 == 0 else snare, 0.8)
        place(mix, start + b + 0.2, hat, 0.6)
        b += 0.4


def vocal_solo():
    total = 7.5
    mix = np.zeros(int(total * SR))
    # 0~1.6초: 코러스 화음 (A → F#m) + 비트박스
    place(mix, 0.0, choir((57, 64, 69, 73), 0.8, "o", effort=0.6, attack=0.08), 0.8)
    place(mix, 0.8, choir((54, 61, 66, 69), 0.8, "o", effort=0.6, attack=0.08), 0.8)
    beatbox(4.8, 0.0, mix)
    # 1.6~4.8초: 리드 선율
    melody = [(1.6, 69, 0.4), (2.0, 71, 0.2), (2.2, 73, 0.4), (2.6, 76, 0.6), (3.2, 74, 0.2), (3.4, 73, 0.2),
              (3.6, 71, 0.4), (4.0, 73, 0.3), (4.3, 76, 0.5)]
    for at, n, d in melody:
        place(mix, at, voice(n, d, "a" if n < 75 else "o", 0.75, attack=0.02, release=0.06, vib=0.3, vib_delay=0.15), 0.9)
    place(mix, 1.6, choir((50, 57, 62), 3.2, "m", effort=0.3, attack=0.3, release=0.4), 0.45)
    # 4.8~6.0초: 멜리스마 런 (16분음표로 오르내림)
    run = [76, 78, 80, 81, 80, 78, 76, 78, 80, 81, 83, 85]
    for i, n in enumerate(run):
        place(mix, 4.8 + i * 0.1, voice(n, 0.12, "a", 0.8, attack=0.01, release=0.03, vib=0.0, scoop=0.3), 0.75)
    # 6.2초: 최고음 A5 + 웅장한 코러스
    place(mix, 6.2, voice(81, 1.25, "a", 1.0, attack=0.01, release=0.4, vib=0.45, vib_delay=0.2, scoop=1.5), 1.0)
    place(mix, 6.2, choir((57, 64, 69, 73, 76), 1.25, "a", effort=0.85, attack=0.02, release=0.4), 0.9)
    x = big_room(mix, 0.3, 1.2)[: len(mix)]
    return finish(glue(x / (np.max(np.abs(x)) + 1e-9), 1.3), fade=0.3)


def vocal_inspect():
    mix = np.zeros(int(3.6 * SR))
    t = t_of(0.12)
    tap = filt(noise(len(t)), ("low", 400, 0.7)) * np.exp(-t * 45) * 1.5
    place(mix, 0.2, tap, 1.0)
    place(mix, 0.45, tap, 1.0)
    place(mix, 0.75, voice(60, 0.3, "m", 0.3, attack=0.05, vib=0.0), 0.6)
    for i, n in enumerate((60, 62, 64, 65, 67, 65, 64, 62, 60)):
        place(mix, 1.0 + i * 0.2, voice(n, 0.2, "a", 0.5, attack=0.02, release=0.04, vib=0.0, scoop=0.2), 0.7)
    place(mix, 2.9, voice(67, 0.6, "a", 0.7, attack=0.03, release=0.2, vib=0.35, vib_delay=0.15), 0.8)
    return master(mix, 0.25)


JOBS = {"vocal_note_%d" % (i + 1): (lambda i=i: vocal_note(i)) for i in range(4)}
JOBS.update({"vocal_shout": vocal_shout, "vocal_high_charge": vocal_high_charge,
             "vocal_high_release": vocal_high_release, "vocal_solo": vocal_solo, "vocal_inspect": vocal_inspect})


def main():
    only = sys.argv[1:]
    for name, fn in JOBS.items():
        if not only or name in only:
            write(name, fn())


if __name__ == "__main__":
    main()
