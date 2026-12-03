"""4현 헤비 베이스 효과음을 직접 합성해 .ogg 로 저장한다 (gen_sounds.py 의 현·잔향 도구를 함께 쓴다).

베이스 톤: 카플러스-스트롱 현(굵고 어두운 줄) + 같은 음의 사인 서브 → 튜브 프리앰프(부드러운 비대칭 포화)
→ 베이스 캐비닛(8x10: 60Hz 두툼, 800Hz 펀치, 3.5kHz 위로 둥글게) → 살짝 압축 → 짧은 룸.
작은 스피커에서도 저음이 들리도록 배음을 조금 더해 둔다. 모노 44.1kHz.

슬랩 솔로(bass_slap_solo)는 150bpm, 16분음표 = 0.1초 = 서버 2틱. Java BassConfig 의 박자와 같다:
  - 0~5.6초(0~112틱): 마디(32틱)마다 심장 박동 "쿵-쿵" (0·6틱, 16·22틱) 엄지 슬랩 + 사이사이 팝·고스트
  - 4.8~5.6초: 양손 태핑 상승 런
  - 5.8초(116틱): 초저음 피날레 (E1 슬랩 + 서브 드롭)
사용법: python3 tools/gen_bass_sounds.py [이름...]
"""
import sys

import numpy as np

import gen_sounds as gs
from gen_sounds import SR, filt, finish, freq, pluck, room, write

RNG = np.random.default_rng(4040)


# ---------------------------------------------------------------- 톤

def bass_string(f, seconds, damp=0.9985, bright=0.25, pick=0.18, sub=0.55, decay=1.2):
    """굵은 베이스 줄: 어두운 현 + 기음 사인 (서브 저음)"""
    x = pluck(f, seconds, damp, bright, pick)
    t = np.arange(len(x)) / SR
    x = x / (np.max(np.abs(x)) + 1e-9)
    s = np.sin(2 * np.pi * f * t) * np.exp(-t * decay) * np.clip(t / 0.004, 0, 1)
    return x + s * sub


def slap_click(seconds=0.05, level=1.0, tone=2500):
    """엄지가 마지막 프렛에 부딪히는 '딱' 소리 / 팝의 금속성 스냅"""
    n = int(seconds * SR)
    t = np.arange(n) / SR
    noise = RNG.uniform(-1, 1, n) * np.exp(-t * 90)
    return filt(noise, ("high", tone * 0.4, 0.7), ("peak", tone, 1.2, 8.0)) * level


def bass_amp(x, drive=2.2, level=0.9):
    """튜브 프리앰프 + 8x10 캐비닛 + 가벼운 압축"""
    x = filt(x, ("high", 28, 0.7), ("peak", 62, 0.9, 4.0))
    x = np.tanh(x * drive + 0.05) - np.tanh(0.05)
    x = filt(x, ("peak", 800, 1.0, 3.0), ("peak", 300, 1.2, -2.5), ("low", 3600, 0.7), ("low", 6500, 0.7))
    env = np.abs(x)
    env = filt(env, ("low", 12, 0.7))
    gain = 1.0 / np.maximum(0.35, env * 1.6) ** 0.35
    return x * gain * level


def slap_amp(x, level=0.9):
    """슬랩 톤: 중역을 파낸 스마일 EQ, 밝은 고음"""
    x = filt(x, ("high", 30, 0.7), ("peak", 70, 0.9, 5.0), ("peak", 500, 0.9, -6.0), ("peak", 3200, 1.0, 6.0))
    x = np.tanh(x * 1.6)
    return filt(x, ("low", 8500, 0.7)) * level


def place(mix, start, x, gain=1.0):
    a = int(start * SR)
    if a >= len(mix):
        return
    mix[a:a + len(x)] += x[: len(mix) - a] * gain


def mute_at(x, seconds, rel=0.04):
    """손으로 줄을 덮어 소리를 끊는다."""
    t = np.arange(len(x)) / SR
    return x * np.clip((seconds - t) / rel + 1.0, 0, 1)


def thumb(f, seconds, accent=1.0):
    """엄지 슬랩: 밝게 터지는 저음 + 프렛 부딪힘"""
    x = bass_string(f, seconds, damp=0.9978, bright=0.55, pick=0.04, sub=0.7, decay=2.2)
    place(x, 0.0, slap_click(0.04, 0.9, 1800))
    return x * accent


def pop(f, seconds):
    """검지로 줄을 들어 올렸다 놓는 팝: 높고 날카로운 '빡'"""
    x = bass_string(f, seconds, damp=0.997, bright=0.85, pick=0.02, sub=0.25, decay=4.0)
    place(x, 0.0, slap_click(0.03, 1.3, 3800))
    return x


def ghost(seconds=0.06):
    """왼손으로 덮은 줄을 치는 고스트 노트 '츳'"""
    x = bass_string(freq("A1"), seconds, damp=0.95, bright=0.2, sub=0.1, decay=40)
    x += slap_click(seconds, 0.6, 1400)
    t = np.arange(len(x)) / SR
    return x * np.exp(-t * 45)


# ---------------------------------------------------------------- 소리들

GROOVE = ["E1", "G1", "A1", "C2", "D2", "B1"]


def groove(root):
    """좌클릭 그루브 한 마디 조각 (약 0.95초): 손가락으로 뜯는 '둥-둥' (근음 → 고스트 → 근음 → 옥타브 꾸밈)"""
    f = freq(root)
    total = 0.95
    mix = np.zeros(int(total * SR))
    place(mix, 0.0, mute_at(bass_string(f, 0.5, pick=0.16), 0.3) * 1.0)
    place(mix, 0.2, ghost() * 0.5)
    place(mix, 0.25, mute_at(bass_string(f, 0.7, pick=0.2), 0.62) * 0.85)
    place(mix, 0.5, mute_at(bass_string(f * 2, 0.3, bright=0.4, sub=0.2), 0.18) * 0.45)
    x = bass_amp(mix, 2.4)
    return finish(room(x, 0.08), fade=0.12)


def slap_pop():
    """우클릭 탭: 엄지 슬랩(E1) → 팝(E2 옥타브) → 고스트 → 큰 팝, 약 0.9초"""
    total = 0.9
    mix = np.zeros(int(total * SR))
    place(mix, 0.0, mute_at(thumb(freq("E1"), 0.5, 1.2), 0.24))
    place(mix, 0.12, mute_at(pop(freq("E2"), 0.3), 0.11))
    place(mix, 0.24, ghost() * 0.7)
    place(mix, 0.3, pop(freq("G2"), 0.6) * 1.1)
    x = slap_amp(mix)
    return finish(room(x, 0.1), fade=0.15)


def slap_hit():
    """우클릭 홀드 중 반복되는 짧은 슬랩 '빡' (약 0.25초): 마인크래프트가 매 박자 다시 재생한다"""
    total = 0.25
    mix = np.zeros(int(total * SR))
    place(mix, 0.0, mute_at(thumb(freq("E1"), 0.25, 1.0), 0.16))
    place(mix, 0.09, ghost() * 0.5)
    return finish(slap_amp(mix), fade=0.04)


def sub_drop_tone(seconds, f0=120.0, f1=27.0, glide=1.3, punch=True):
    """주파수가 깊게 떨어지는 초저음 + 들리게 하는 배음 + 충격음"""
    n = int(seconds * SR)
    t = np.arange(n) / SR
    k = np.clip(t / glide, 0, 1)
    f = f1 + (f0 - f1) * (1 - k) ** 2.2
    phase = 2 * np.pi * np.cumsum(f) / SR
    body = np.sin(phase) + 0.35 * np.sin(2 * phase) + 0.15 * np.sin(3 * phase)
    env = np.clip(t / 0.006, 0, 1) * np.exp(-t * 1.1)
    x = np.tanh(body * 1.8) * env
    if punch:
        boom = RNG.uniform(-1, 1, n) * np.exp(-t * 18)
        x += filt(boom, ("low", 260, 0.8), ("low", 260, 0.8)) * 1.6
    return x


def sub_drop():
    """우클릭을 떼는 순간: 엄지 슬랩 + 주파수가 깊게 떨어지며 땅을 울리는 서브 드롭, 약 2.2초"""
    total = 2.2
    mix = np.zeros(int(total * SR))
    place(mix, 0.0, thumb(freq("E1"), 1.2, 1.3) * 0.7)
    place(mix, 0.0, sub_drop_tone(total, 130.0, 26.0, 1.5) * 1.1)
    x = bass_amp(mix, 2.0)
    x = filt(x, ("peak", 45, 0.8, 3.0))
    return finish(room(x, 0.14), fade=0.4)


def slap_solo():
    """약 7초 궁극기 솔로: 심장 박동 슬랩 그루브 → 태핑 런 → 초저음 피날레"""
    sixteenth = 0.1
    total = 7.0
    mix = np.zeros(int(total * SR))
    # 마디(16칸)마다 근음 두 개: 앞 8칸, 뒤 8칸
    bars = [("E1", "E1"), ("G1", "A1"), ("C2", "D2")]
    # 한 반 마디(8칸): 0 엄지(쿵) 3 엄지(쿵) 5 고스트 6 팝 7 고스트
    for b, (r1, r2) in enumerate(bars):
        for half, root in enumerate((r1, r2)):
            base = (b * 16 + half * 8) * sixteenth
            f = freq(root)
            place(mix, base, mute_at(thumb(f, 0.4, 1.25), 0.28))           # 쿵 (심장 박동 첫 박)
            place(mix, base + 3 * sixteenth, mute_at(thumb(f, 0.3, 1.0), 0.18))  # 쿵 (두 번째)
            place(mix, base + 5 * sixteenth, ghost() * 0.6)
            place(mix, base + 6 * sixteenth, mute_at(pop(f * 2, 0.2), 0.09))
            place(mix, base + 7 * sixteenth, mute_at(pop(f * 3, 0.15), 0.07) * 0.8)
    # 마지막 반 마디(4.8~5.6초): 양손 태핑 32분음표 상승 런 (E 마이너 펜타토닉)
    run = ["E2", "G2", "A2", "B2", "D3", "E3", "G3", "A3", "B3", "D4", "E4", "G4", "A4", "B4", "D5", "E5"]
    for i, note in enumerate(run):
        s = bass_string(freq(note), 0.2, damp=0.998, bright=0.7, pick=0.5, sub=0.1, decay=5.0)
        place(mix, 4.8 + i * 0.05, mute_at(s, 0.07) * (0.55 + i * 0.02))
    # 피날레 5.8초: 엄지 슬랩 E1 + 서브 드롭
    place(mix, 5.8, thumb(freq("E1"), 1.2, 1.5) * 0.8)
    place(mix, 5.8, sub_drop_tone(1.2, 140.0, 28.0, 0.9) * 1.2)
    # 바탕에 깔리는 낮은 심장 박동 드럼 (킥 느낌)
    for beat in range(14):
        at = beat * 0.4
        if at >= 5.6:
            break
        place(mix, at, sub_drop_tone(0.25, 90.0, 45.0, 0.1, punch=False) * 0.6)
        place(mix, at + 0.3, sub_drop_tone(0.2, 80.0, 45.0, 0.1, punch=False) * 0.4)
    x = slap_amp(mix, 0.95)
    return finish(room(x, 0.12)[: len(mix)], fade=0.3)


def bass_tune():
    """약 1.75초 (기타 튜닝과 같은 박자): 4번 줄(E1)을 세 번 뜯으며 줄감개로 끌어올리고, 맞는 순간 하모닉스"""
    e1 = freq("E1")
    total = 1.75
    n = int(total * SR)
    mix = np.zeros(n)
    for start, c0, c1 in ((0.0, -50, -30), (0.55, -28, -10), (1.02, -9, 0)):
        def f_of_t(t, c0=c0, c1=c1):
            k = np.clip(t / 0.42, 0, 1)
            k = k * k * (3 - 2 * k)
            return e1 * 2 ** ((c0 + (c1 - c0) * k) / 1200)
        x = gs.glide_pluck(f_of_t, total - start, 1.1)
        place(mix, start, x * (0.9 if start else 1.0))
    t = np.arange(n) / SR
    ping = np.zeros(n)
    k = t >= 1.36
    tt = t[k] - 1.36
    for h, level in ((4, 1.0), (8, 0.3)):    # 5프렛 하모닉스 (두 옥타브 위)
        ping[k] += np.sin(2 * np.pi * e1 * h * tt) * level * np.exp(-tt * 2.6)
    ping[k] *= np.clip(tt / 0.002, 0, 1)
    x = bass_amp(mix, 1.6) + filt(ping, ("high", 100, 0.7)) * 0.5
    return finish(room(x, 0.16), fade=0.12)


def bass_check_slap():
    """약 1.4초: 튜닝을 마치고 엄지 슬랩 + 옥타브 팝 한 방"""
    total = 1.4
    mix = np.zeros(int(total * SR))
    place(mix, 0.0, thumb(freq("E1"), 1.4, 1.3))
    place(mix, 0.16, pop(freq("E2"), 1.2) * 0.9)
    x = slap_amp(mix)
    t = np.arange(len(x)) / SR
    x *= np.clip((total - t) / 0.4, 0, 1)
    return finish(room(x, 0.14), fade=0.2)


def main():
    only = sys.argv[1:]
    for i, root in enumerate(GROOVE, 1):
        if not only or "groove" in only:
            write(f"bass_groove_{i}", groove(root))
    jobs = {"bass_slap_pop": slap_pop, "bass_slap_hit": slap_hit, "bass_sub_drop": sub_drop,
            "bass_slap_solo": slap_solo, "bass_tune": bass_tune, "bass_check_slap": bass_check_slap}
    for name, fn in jobs.items():
        if not only or name in only:
            write(name, fn())


if __name__ == "__main__":
    main()
