"""알토 색소폰 효과음 (가산 합성: 원뿔관의 모든 배음 + 세기에 따라 밝아지는 음색 + 숨소리 + 스쿱·폴·비브라토·그롤 + 방 울림).

밝고 경쾌한 팝·펑크 알토 톤: 세게 불수록 고음 배음이 살아나 "쨍" 하고, 음 머리는 반음 아래에서 끌어올리고(스쿱),
긴 음 끝에는 늦게 걸리는 비브라토, 악센트에는 목을 긁는 그롤(30Hz 떨림 + 거친 숨).
- alto_sax_staccato_1~4: A4 → C5 → D5 → E5 (A 단조 펜타토닉), 4번째는 위로 튀어 오르는 둣(doit)
- alto_sax_blast: 포르티시모 A5 + 그롤, 끝을 아래로 떨어뜨림 (폴)
- alto_sax_charge: 누르는 동안 (약 3초): 낮은 E4 에서 트릴하며 기어오르는 크레셴도, 그롤이 점점 거칠어진다
- alto_sax_wave: 해방: 알티시모 E6 비명 + 그롤 + 끝을 길게 떨어뜨림
- alto_sax_solo: 7.5초 펑키 솔로 (150bpm, 16분음표 = 0.1초 = 2틱)
  0~1.6초 엇박 리프, 1.6~3.2초 블루스 벤드 프레이즈, 3.2~4.8초 16분음표 런 (반 마디 첫 박 악센트), 4.8~6.0초 트릴 크레셴도,
  6.2초 알티시모 A6 → 길게 비브라토 → 폴
- alto_sax_inspect: 키를 눌러 보는 패드 소리 (0.3·0.5·0.7·0.9·1.1초) → 리드 확인 "툿" (2.0초) → 테스트 톤 A4 (2.5초) → 옥타브 A5 (3.1초) + 짧은 릭
사용법: python3 tools/gen_sax_sounds.py [이름...]
"""
import sys

import numpy as np

from gen_sounds import SR, filt, finish, write
from gen_drum_sounds import big_room, glue, place, t_of, trim

RNG = np.random.default_rng(6262)
BODY = (("high", 140, 0.7), ("peak", 620, 1.2, 5.0), ("peak", 1450, 1.4, 3.0), ("peak", 2800, 1.6, 5.5),
        ("peak", 4200, 2.0, -3.0), ("low", 9500, 0.7))


def hz(note):
    return 440.0 * 2 ** ((note - 69) / 12)


def sax(note, seconds, dyn=0.8, attack=0.03, release=0.07, scoop=0.6, scoop_time=0.05, fall=0.0, fall_time=0.25,
        vib=0.0, vib_delay=0.25, growl=0.0, doit=0.0, glide_to=None):
    """한 음: dyn 0~1 (세게 불수록 밝다), scoop 반음 아래에서 끌어올림, fall 끝에서 떨어뜨리는 반음 수"""
    t = t_of(seconds)
    semi = np.zeros(len(t))
    semi -= scoop * np.clip(1 - t / max(scoop_time, 1e-3), 0, 1) ** 2
    if glide_to is not None:
        semi += (glide_to - note) * np.clip(t / seconds, 0, 1) ** 1.5
    if fall:
        k = np.clip((t - (seconds - fall_time)) / fall_time, 0, 1)
        semi -= fall * k ** 2
    if doit:
        k = np.clip((t - (seconds - 0.12)) / 0.12, 0, 1)
        semi += doit * k ** 1.5
    depth = vib * np.clip((t - vib_delay) / 0.2, 0, 1)
    semi += depth * np.sin(2 * np.pi * 5.6 * t)
    f = hz(note) * 2 ** (semi / 12)
    phase = 2 * np.pi * np.cumsum(f) / SR
    env = np.clip(t / attack, 0, 1) ** 1.3 * np.clip((seconds - t) / release, 0, 1)
    if doit or fall:
        env *= 1 - 0.6 * np.clip((t - (seconds - 0.12)) / 0.12, 0, 1)
    bright = np.clip(0.35 + 0.65 * dyn * env, 0, 1)
    nmax = int(min(48, 10000 / hz(note)))
    soft = np.zeros(len(t))
    hard = np.zeros(len(t))
    for n in range(1, nmax + 1):
        p = n * phase + RNG.uniform(0, 6.28)
        s = np.sin(p)
        soft += s / n ** 1.9
        hard += s / n ** 0.95 * (1.0 if n > 1 else 0.8)
    x = soft * (1 - bright) + hard * bright * 0.55
    if growl:
        g = 1 + growl * (0.55 * np.sin(2 * np.pi * 34 * t) + 0.35 * RNG.uniform(-1, 1, len(t)))
        x = x * g
    x = np.tanh(x * (1.2 + 1.3 * dyn)) / np.tanh(1.2 + 1.3 * dyn)
    breath = filt(RNG.uniform(-1, 1, len(t)), ("high", 1800, 0.7), ("peak", 4000, 1.0, 6.0), ("low", 8000, 0.7))
    air = breath * (0.05 + 0.10 * (1 - dyn) + 0.25 * np.exp(-t * 40) + 0.12 * growl)
    return filt(x * env * 0.5 + air * env, *BODY)


def master(x, room=0.22, fade=0.15, drive=1.25):
    y = big_room(x, room, 1.0)
    y = y / (np.max(np.abs(y)) + 1e-9)
    return trim(finish(glue(y, drive), fade=fade))


STACCATO = (69, 72, 74, 76)       # A4 C5 D5 E5


def staccato(i):
    last = i == 3
    x = sax(STACCATO[i], 0.24 if last else 0.17, dyn=0.85 + 0.15 * last, attack=0.012, release=0.05, scoop=0.7,
            scoop_time=0.04, doit=4.0 if last else 0.0, growl=0.25 if last else 0.0)
    return master(x, 0.18)


def blast():
    mix = np.zeros(int(1.0 * SR))
    place(mix, 0.0, sax(81, 0.62, dyn=1.0, attack=0.006, release=0.08, scoop=1.2, scoop_time=0.06, fall=7.0,
                        fall_time=0.28, growl=0.8), 1.0)
    return master(mix, 0.2, drive=1.5)


def charge():
    """3초: E4 에서 트릴하며 반음씩 올라가는 크레셴도"""
    mix = np.zeros(int(3.1 * SR))
    base = [64, 65, 67, 69, 71, 72]
    for i, n in enumerate(base):
        k = i / (len(base) - 1)
        t0 = i * 0.5
        for j in range(5):            # 트릴: 0.1초마다 위아래
            m = n + (2 if j % 2 else 0)
            place(mix, t0 + j * 0.1, sax(m, 0.12, dyn=0.45 + 0.5 * k, attack=0.01, release=0.02, scoop=0.0,
                                         growl=0.15 + 0.6 * k), 0.45 + 0.4 * k)
    return master(mix, 0.2, fade=0.15, drive=1.35)


def wave():
    mix = np.zeros(int(1.8 * SR))
    place(mix, 0.0, sax(88, 1.25, dyn=1.0, attack=0.005, release=0.1, scoop=2.5, scoop_time=0.09, vib=0.35,
                        vib_delay=0.3, growl=0.7, fall=9.0, fall_time=0.45), 1.0)
    place(mix, 0.0, sax(76, 0.35, dyn=1.0, attack=0.004, release=0.1, scoop=1.0, growl=0.5), 0.45)
    return master(mix, 0.25, fade=0.25, drive=1.5)


def solo():
    total = 7.5
    mix = np.zeros(int(total * SR))
    s16 = 0.1

    def n(t16, note, dur16, gain=0.75, **kw):
        place(mix, t16 * s16, sax(note, dur16 * s16 * 0.95, **kw), gain)

    # 0~1.6초 (16칸): 엇박 리프 A-C-D-E-G-A, 마지막 꾹
    riff = [(0, 69, 1), (1, 72, 1), (3, 74, 1), (4, 76, 2), (7, 79, 1), (8, 81, 2), (11, 79, 1), (12, 76, 1),
            (13, 74, 1), (14, 76, 2)]
    for t16, note, d in riff:
        n(t16, note, d, dyn=0.85, attack=0.01, release=0.03, scoop=0.6, scoop_time=0.04, growl=0.15)
    # 1.6~3.2초: 블루스 벤드 프레이즈 (C5 → C#5 → D5 끌어올림, 긴 E5 비브라토, G5 폴)
    n(16, 72, 2, dyn=0.8, glide_to=74, scoop=0.0)
    n(18, 76, 5, dyn=0.85, scoop=1.0, vib=0.35, vib_delay=0.15)
    n(24, 79, 2, dyn=0.9, scoop=0.5, growl=0.3)
    n(26, 81, 4, dyn=0.95, scoop=1.5, scoop_time=0.08, fall=5.0, fall_time=0.2, growl=0.4)
    n(30, 76, 2, dyn=0.7, scoop=0.4)
    # 3.2~4.8초: 16분음표 런 (반 마디마다 첫 박 악센트)
    run = [69, 72, 74, 75, 76, 79, 81, 79, 76, 75, 74, 72, 74, 76, 79, 84]
    for i, note in enumerate(run):
        acc = i % 8 == 0
        n(32 + i, note, 1, dyn=0.95 if acc else 0.75, attack=0.006, release=0.02, scoop=0.5 if acc else 0.2,
          scoop_time=0.03, growl=0.35 if acc else 0.05)
    # 4.8~6.0초: E5-F#5 트릴, 점점 크게 + 그롤
    for i in range(12):
        k = i / 11
        n(48 + i, 76 + (2 if i % 2 else 0) + (12 if i >= 10 else 0), 1, dyn=0.55 + 0.45 * k, attack=0.005,
          release=0.02, scoop=0.0, growl=0.1 + 0.7 * k)
    # 6.2초: 알티시모 A6 비명 → 비브라토 → 폴
    place(mix, 6.2, sax(93, 1.25, dyn=1.0, attack=0.005, release=0.1, scoop=3.0, scoop_time=0.1, vib=0.4,
                        vib_delay=0.25, growl=0.6, fall=10.0, fall_time=0.4), 1.0)
    place(mix, 6.2, sax(81, 0.3, dyn=1.0, attack=0.004, release=0.08, scoop=1.0, growl=0.5), 0.4)
    x = big_room(mix, 0.26, 1.1)[: len(mix)]
    return finish(glue(x / (np.max(np.abs(x)) + 1e-9), 1.35), fade=0.3)


def pad_click():
    """키를 눌렀다 놓을 때 패드가 톤홀을 막는 '탁'"""
    t = t_of(0.08)
    x = filt(RNG.uniform(-1, 1, len(t)), ("peak", 900, 2.0, 10.0), ("peak", 2400, 3.0, 6.0), ("low", 5000, 0.7))
    return x * np.exp(-t * 90)


def inspect():
    mix = np.zeros(int(4.0 * SR))
    for i, at in enumerate((0.3, 0.5, 0.7, 0.9, 1.1)):
        place(mix, at, pad_click(), 0.55 + 0.05 * i)
    place(mix, 2.0, sax(69, 0.12, dyn=0.3, attack=0.02, release=0.04, scoop=0.0), 0.35)        # 리드 확인 툿
    place(mix, 2.5, sax(69, 0.55, dyn=0.7, attack=0.04, release=0.12, scoop=0.3, vib=0.25, vib_delay=0.3), 0.7)
    place(mix, 3.1, sax(81, 0.3, dyn=0.85, attack=0.02, release=0.06, scoop=0.6), 0.7)
    for j, note in enumerate((79, 76, 74, 76)):
        place(mix, 3.42 + j * 0.1, sax(note, 0.1, dyn=0.8, attack=0.008, release=0.02, scoop=0.3), 0.6)
    return master(mix, 0.2, fade=0.2)


JOBS = {"alto_sax_staccato_%d" % (i + 1): (lambda i=i: staccato(i)) for i in range(4)}
JOBS.update({"alto_sax_blast": blast, "alto_sax_charge": charge, "alto_sax_wave": wave, "alto_sax_solo": solo,
             "alto_sax_inspect": inspect})


def main():
    only = sys.argv[1:]
    for name, fn in JOBS.items():
        if not only or name in only:
            write(name, fn())


if __name__ == "__main__":
    main()
