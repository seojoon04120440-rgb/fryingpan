"""스테이지 신디사이저 효과음 (아날로그 신스처럼: 디튠한 톱니파·사각파 + 레조넌스 필터 엔벨로프 + 코러스 + 딜레이).

- synth_mini_1~3: 미니 건반 단음 (가볍고 톡톡 튀는 사각파 플럭, C5·E5·G5)
- synth_lead_1~4: 스타카토 리프 (A4→C5→E5→A5 로 올라가며 4번째에 리프가 완성되는 톱니 리드)
- synth_chord_stab: 웅장한 슈퍼소 화음 타격 (Am9)
- synth_glissando: 저음에서 고음으로 훑어 올리는 아르페지오 (약 1초)
- synth_drop: 글리산도를 떼는 순간: 큰 화음 + 아래로 떨어지는 서브
- synth_check: 자세히 보기 (노브를 돌리는 필터 스윕 → 8패드를 두드리는 리듬)
- synth_solo: 7.5초 궁극기 (150bpm, 4분음표 = 0.4초 = 8틱, 16분음표 = 0.1초 = 2틱)
  0~1.6초 솟아오르는 아르페지오, 1.6~4.8초 16분음표 아르페지오 리드 + 화음(Am F C G, 마디 첫 박 32·64틱 스탭),
  4.8~6.0초 상승 라이저, 6.2초 드롭 (큰 화음 + 서브), 7.5초 끝.
사용법: python3 tools/gen_synth_sounds.py [이름...]
"""
import sys

import numpy as np

from gen_sounds import SR, filt, finish, write
from gen_drum_sounds import big_room, glue, place, t_of, trim

RNG = np.random.default_rng(4040)


def hz(note):
    """A4 = 69"""
    return 440.0 * 2 ** ((note - 69) / 12)


def saw(f, t, detune=0.0, voices=1):
    out = np.zeros(len(t))
    for v in range(voices):
        d = 0.0 if voices == 1 else (v / (voices - 1) - 0.5) * 2 * detune
        ff = f * 2 ** (d / 12)
        ph = (ff * t + RNG.uniform(0, 1)) % 1.0
        out += 2 * ph - 1
    return out / voices


def square(f, t, pw=0.5):
    ph = (f * t + RNG.uniform(0, 1)) % 1.0
    return np.where(ph < pw, 1.0, -1.0)


def svf(x, cutoff, q=0.7):
    """시간에 따라 바뀌는 차단 주파수의 저역 필터 (state variable, 레조넌스 있음)"""
    lp = bp = 0.0
    out = np.empty(len(x))
    damp = 1.0 / max(q, 0.5)
    c = np.asarray(cutoff, float) * np.ones(len(x))
    for i in range(len(x)):
        f = 2 * np.sin(np.pi * min(c[i], SR * 0.22) / SR)
        lp += f * bp
        hp = x[i] - lp - damp * bp
        bp += f * hp
        out[i] = lp
    return out


def env(t, a=0.003, d=0.2, s=0.0, r_at=None, r=0.08):
    e = np.where(t < a, t / a, s + (1 - s) * np.exp(-(t - a) / max(d, 1e-4)))
    if r_at is not None:
        e = e * np.clip(1 - (t - r_at) / r, 0, 1)
    return e


def chorus(x, depth=0.003, rate=0.8):
    n = np.arange(len(x))
    out = x.copy()
    for k, ph in ((1, 0.0), (1, 2.1)):
        delay = (0.012 + depth * np.sin(2 * np.pi * rate * n / SR + ph)) * SR
        idx = np.clip(n - delay, 0, len(x) - 1)
        out += np.interp(idx, n, x) * 0.5
    return out / 2


def delay(x, time=0.3, fb=0.35, mix=0.3, tail=1.2):
    n = int(time * SR)
    out = np.concatenate([x, np.zeros(int(tail * SR))])
    wet = np.zeros(len(out))
    for k in range(1, 6):
        g = fb ** (k - 1) * mix
        if k * n >= len(out):
            break
        wet[k * n:] += out[: len(out) - k * n] * g
    return out + filt(wet, ("low", 5000, 0.7))


# ---------------------------------------------------------------- 낱소리

def pluck(note, seconds=0.35, bright=1.0):
    """미니 건반: 사각파 플럭 (필터가 빨리 닫힌다)"""
    t = t_of(seconds)
    f = hz(note)
    x = square(f, t, 0.35) * 0.6 + saw(f * 2, t) * 0.25
    cut = 600 + 7000 * bright * np.exp(-t * 18)
    return svf(x, cut, 2.2) * env(t, 0.002, 0.12, 0.15, seconds - 0.05, 0.05)


def lead(note, seconds=0.32, accent=1.0):
    """스타카토 리드: 디튠 톱니 3개 + 레조넌스 필터 엔벨로프"""
    t = t_of(seconds)
    f = hz(note)
    x = saw(f, t, 0.12, 3) + saw(f * 2, t) * 0.15
    cut = 900 + 6500 * accent * np.exp(-t * 14)
    return svf(x, cut, 3.0) * env(t, 0.002, 0.18, 0.25, seconds - 0.06, 0.06)


def supersaw(notes, seconds=1.2, attack=0.004, decay=0.6, sustain=0.35, release_at=None, cut0=5000, cut1=900,
             cut_rate=5.0):
    t = t_of(seconds)
    x = np.zeros(len(t))
    for n in notes:
        x += saw(hz(n), t, 0.22, 7)
    x /= len(notes) ** 0.6
    cut = cut1 + (cut0 - cut1) * np.exp(-t * cut_rate)
    y = svf(x, cut, 1.2)
    return chorus(y) * env(t, attack, decay, sustain, release_at if release_at else seconds - 0.12, 0.12)


def sub(note, seconds=1.0, drop=0.0):
    t = t_of(seconds)
    f = hz(note) * 2 ** (-drop * t / seconds)
    return np.sin(2 * np.pi * np.cumsum(f) / SR) * env(t, 0.005, seconds * 0.6, 0.0)


def noise_riser(seconds):
    t = t_of(seconds)
    x = RNG.uniform(-1, 1, len(t))
    cut = 300 + 9000 * (t / seconds) ** 2
    return svf(x, cut, 1.5) * (t / seconds) ** 1.5


def master(x, room=0.18, drive=1.3, fade=0.15):
    y = big_room(x, room, 1.0)
    y = y / (np.max(np.abs(y)) + 1e-9)
    return trim(finish(glue(y, drive), fade=fade))


# ---------------------------------------------------------------- 소리 파일

MINI = (72, 76, 79)          # C5 E5 G5
LEAD = (69, 72, 76, 81)      # A4 C5 E5 A5


def synth_mini(i):
    return master(delay(pluck(MINI[i]), 0.2, 0.3, 0.22, 0.6), 0.12, fade=0.1)


def synth_lead(i):
    x = lead(LEAD[i], 0.3 if i < 3 else 0.5, 1.0 + 0.3 * (i == 3))
    if i == 3:  # 리프 완성: 한 옥타브 아래를 겹쳐 두껍게
        x = x + lead(LEAD[i] - 12, 0.5, 1.2) * 0.6
    return master(delay(x, 0.2, 0.35, 0.28, 0.7), 0.14, fade=0.12)


def synth_chord_stab():
    x = supersaw((57, 64, 67, 71, 72, 76), 0.9, 0.003, 0.25, 0.15, 0.6, 9000, 700, 9.0)
    x[: len(sub(45, 0.9))] += sub(45, 0.9) * 0.6
    return master(delay(x, 0.3, 0.3, 0.2, 0.8), 0.22, 1.4, 0.2)


def synth_glissando():
    """두 옥타브 반을 16분음표보다 빠르게 훑어 올린다 (Am 화음 음들)"""
    mix = np.zeros(int(1.3 * SR))
    notes = [45, 48, 52, 57, 60, 64, 69, 72, 76, 81, 84, 88]
    for i, n in enumerate(notes):
        place(mix, i * 0.075, lead(n, 0.22, 0.6 + 0.05 * i), 0.55 + 0.04 * i)
    return master(delay(mix, 0.15, 0.3, 0.2, 0.5), 0.16, fade=0.15)


def synth_drop():
    mix = np.zeros(int(1.9 * SR))
    place(mix, 0.0, supersaw((45, 57, 64, 69, 72, 76), 1.6, 0.003, 0.5, 0.3, 1.3, 11000, 600, 3.0), 1.0)
    place(mix, 0.0, sub(33, 1.5, 1.0), 1.0)
    place(mix, 0.0, noise_riser(0.25)[::-1], 0.3)
    return master(mix, 0.22, 1.5, 0.3)


def synth_check():
    """노브 돌리기(필터가 열렸다 닫히는 '우와앙') → 8패드 '톡톡톡톡 톡톡톡 톡'"""
    mix = np.zeros(int(2.4 * SR))
    t = t_of(1.0)
    pad = saw(hz(45), t, 0.2, 5)
    cut = 300 + 3500 * np.sin(np.pi * t / 1.0) ** 2
    place(mix, 0.0, svf(pad, cut, 4.0) * env(t, 0.05, 1.0, 0.8, 0.85, 0.15) * 0.6)
    pads = (60, 64, 67, 72, 67, 64, 71, 72)
    for i, n in enumerate(pads):
        place(mix, 1.05 + i * 0.1 + (0.05 if i == 7 else 0.0), pluck(n + 12, 0.18, 0.8), 0.8)
    return master(mix, 0.14, fade=0.2)


def synth_solo():
    total = 7.5
    mix = np.zeros(int(total * SR))
    six = 0.1
    # 화음 진행 Am - F - C - G (마디 = 1.6초)
    chords = [(57, 60, 64), (53, 57, 60), (48, 55, 60), (55, 59, 62)]
    roots = [45, 41, 48, 43]
    # 0~1.6초: 솟아오르는 아르페지오 + 깔리는 패드
    place(mix, 0.0, supersaw((57, 60, 64, 69), 1.6, 0.3, 1.0, 0.8, 1.45, 3000, 500, 1.0), 0.45)
    arp = [57, 60, 64, 69, 72, 76, 81, 84]
    for i in range(16):
        place(mix, i * six, lead(arp[i % 8] + (12 if i >= 8 else 0) - (12 if i < 4 else 0), 0.2, 0.7 + 0.02 * i),
              0.35 + 0.03 * i)
    # 1.6~4.8초: 두 마디 16분음표 아르페지오 + 화음 스탭 (Am→F, C→G 반 마디씩)
    for bar in range(2):
        for half in range(2):
            ci = bar * 2 + half
            start = 1.6 + bar * 1.6 + half * 0.8
            place(mix, start, supersaw(chords[ci], 0.8, 0.003, 0.3, 0.35, 0.7, 7000, 800, 6.0), 0.7)
            place(mix, start, sub(roots[ci], 0.8), 0.7)
            notes = [chords[ci][0] + 12, chords[ci][1] + 12, chords[ci][2] + 12, chords[ci][0] + 24]
            for k in range(8):
                n = notes[[0, 1, 2, 3, 2, 1, 2, 3][k]]
                place(mix, start + k * six, lead(n, 0.16, 0.9), 0.45 + 0.1 * (k == 0))
    # 4.8~6.0초: 상승 라이저 (노이즈 + 점점 빨라지는 아르페지오)
    place(mix, 4.8, noise_riser(1.35), 0.5)
    for i in range(24):
        k = i / 24
        n = [57, 60, 64, 69][i % 4] + 12 * int(k * 3)
        place(mix, 4.8 + i * 0.05, lead(n, 0.08, 0.6 + k), 0.3 + 0.4 * k)
    # 6.2초 드롭
    place(mix, 6.2, supersaw((45, 57, 64, 69, 72, 76, 81), 1.3, 0.003, 0.6, 0.35, 1.15, 12000, 700, 2.5), 1.2)
    place(mix, 6.2, sub(33, 1.3, 1.0), 1.1)
    x = master(mix, 0.25, 1.5, 0.3)
    return x[: len(mix)]


JOBS = {"synth_mini_%d" % (i + 1): (lambda i=i: synth_mini(i)) for i in range(3)}
JOBS.update({"synth_lead_%d" % (i + 1): (lambda i=i: synth_lead(i)) for i in range(4)})
JOBS.update({name: fn for name, fn in dict(globals()).items()
             if name.startswith("synth_") and callable(fn) and name not in ("synth_mini", "synth_lead")})


def main():
    only = sys.argv[1:]
    for name, fn in JOBS.items():
        if not only or name in only:
            write(name, fn())


if __name__ == "__main__":
    main()
