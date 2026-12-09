"""효과음을 수식으로 합성해 ogg 로 만든다 (외부 녹음 없음).

python3 tools/gen_sounds.py   (ffmpeg 필요)
"""
import os
import subprocess
import tempfile
import wave

import numpy as np

RATE = 44100
OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "chainsawman", "sounds")
rng = np.random.default_rng(7)


def t_axis(seconds):
    return np.arange(int(RATE * seconds)) / RATE


def env(t, attack, decay):
    return np.minimum(1.0, t / max(attack, 1e-4)) * np.exp(-np.maximum(0.0, t - attack) / decay)


def lowpass(x, cutoff):
    a = np.exp(-2 * np.pi * cutoff / RATE)
    y = np.empty_like(x)
    acc = 0.0
    for i, v in enumerate(x):
        acc = (1 - a) * v + a * acc
        y[i] = acc
    return y


def highpass(x, cutoff):
    return x - lowpass(x, cutoff)


def saw(phase):
    return 2.0 * (phase % 1.0) - 1.0


def norm(x, peak=0.9):
    m = np.max(np.abs(x))
    return x * (peak / m) if m > 0 else x


def fade(x, ms_in=5, ms_out=30):
    n_in, n_out = int(RATE * ms_in / 1000), int(RATE * ms_out / 1000)
    x = x.copy()
    if n_in:
        x[:n_in] *= np.linspace(0, 1, n_in)
    if n_out:
        x[-n_out:] *= np.linspace(1, 0, n_out)
    return x


def save(name, x):
    os.makedirs(OUT, exist_ok=True)
    data = (np.clip(x, -1, 1) * 32767).astype(np.int16)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
        path = tmp.name
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(data.tobytes())
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", path, "-ac", "1", "-c:a", "libvorbis", "-q:a", "5",
                    os.path.join(OUT, name + ".ogg")], check=True)
    os.remove(path)


def heartbeat():
    """쿵-쿵: 낮은 두 번의 울림"""
    t = t_axis(0.75)
    x = np.zeros_like(t)
    for start, f, amp in ((0.0, 58, 1.0), (0.24, 46, 0.7)):
        tt = np.maximum(0.0, t - start)
        bend = f * (1 + 0.6 * np.exp(-tt / 0.02))
        phase = np.cumsum(bend) / RATE
        x += amp * np.sin(2 * np.pi * phase) * env(tt, 0.006, 0.07) * (t >= start)
    thump = lowpass(rng.standard_normal(len(t)), 180) * env(t, 0.002, 0.03) * 0.8
    return fade(norm(lowpass(x + thump, 400)), 1, 60)


def engine(t, freq, rough=0.35):
    """2행정 엔진: 톱니파 배음 + 폭발 간격의 거친 떨림 + 체인 소리"""
    phase = np.cumsum(freq) / RATE
    # 부드럽게: 사인파 위주 + 약한 톱니파, 체인 쉿 소리는 아주 작게, 높은 소리는 깎는다
    tone = 0.55 * np.sin(2 * np.pi * phase) + 0.25 * saw(phase) + 0.18 * np.sin(2 * np.pi * phase * 2.0 + 0.3)
    pulse = 0.7 + 0.3 * np.maximum(0.0, np.sin(2 * np.pi * phase)) ** 2
    jitter = 1.0 + rough * 0.5 * lowpass(rng.standard_normal(len(t)), 40)
    chain = lowpass(highpass(rng.standard_normal(len(t)), 1800), 4000) * (0.02 + 0.06 * np.clip((freq - 60) / 120, 0, 1))
    body = lowpass(tone * pulse * jitter, 1600)
    return body + chain


def chainsaw_rev():
    """시동: 털털거리다 '부르르르릉' 하고 높이 치솟는다"""
    t = t_axis(1.8)
    freq = np.interp(t, [0, 0.2, 0.4, 0.8, 1.3, 1.8], [24, 32, 60, 120, 115, 90])
    x = engine(t, freq, rough=0.35)
    x *= np.interp(t, [0, 0.08, 0.4, 0.9, 1.4, 1.8], [0.2, 0.6, 0.85, 1.0, 0.7, 0.0])
    return fade(norm(x, 0.7), 5, 200)


def chainsaw_idle():
    """시동이 걸린 채 털털털"""
    t = t_axis(1.8)
    freq = 34 + 4 * np.sin(2 * np.pi * t * 0.7)
    x = engine(t, freq, rough=0.4) * 0.8
    return fade(norm(x, 0.4), 60, 300)


def chainsaw_hit():
    """살을 가르는 짧은 고음 + 갈리는 소리"""
    t = t_axis(0.3)
    freq = np.interp(t, [0, 0.06, 0.3], [110, 130, 110])
    x = engine(t, freq, rough=0.15)
    grind = lowpass(highpass(rng.standard_normal(len(t)), 600), 2500) * (0.5 + 0.5 * np.sin(2 * np.pi * 30 * t) ** 2)
    x = x + 0.25 * grind
    x *= env(t, 0.01, 0.12)
    return fade(norm(x, 0.6), 2, 60)


def cord_pull():
    """시동줄을 홱 당기는 소리"""
    t = t_axis(0.4)
    sweep = np.cumsum(np.interp(t, [0, 0.25, 0.4], [300, 1400, 500])) / RATE
    zip_ = np.sign(np.sin(2 * np.pi * sweep * 18)) * lowpass(highpass(rng.standard_normal(len(t)), 900), 3500) * 0.5
    x = zip_ * np.interp(t, [0, 0.03, 0.25, 0.4], [0, 1, 0.8, 0])
    click = np.zeros_like(t)
    click[:int(0.01 * RATE)] = rng.standard_normal(int(0.01 * RATE))
    return fade(norm(lowpass(x + click * 0.5, 4000), 0.6), 1, 40)


def lid_burst():
    """쓰레기통 뚜껑이 쾅 날아가는 금속음"""
    t = t_axis(1.6)
    x = np.zeros_like(t)
    for f, d, a in ((310, 0.5, 1.0), (847, 0.35, 0.6), (1460, 0.25, 0.5), (2210, 0.18, 0.35), (3120, 0.12, 0.25)):
        x += a * np.sin(2 * np.pi * f * t * (1 + 0.003 * np.sin(2 * np.pi * 5 * t))) * np.exp(-t / d)
    boom = lowpass(rng.standard_normal(len(t)), 220) * np.exp(-t / 0.12) * 3.0
    crack = lowpass(highpass(rng.standard_normal(len(t)), 1500), 5000) * np.exp(-t / 0.03) * 0.5
    return fade(norm(lowpass(x + boom + crack, 3500), 0.75), 1, 200)


def pochita_bark():
    """작은 강아지가 '왕!' 하고 짖는 소리 (두 번)"""
    t = t_axis(0.62)
    x = np.zeros_like(t)
    for start in (0.0, 0.3):
        tt = t - start
        m = (tt >= 0) & (tt < 0.2)
        pitch = np.interp(tt, [0, 0.04, 0.2], [700, 880, 560])
        phase = np.cumsum(np.where(m, pitch, 0)) / RATE
        voice = saw(phase) * 0.6 + np.sin(2 * np.pi * phase * 2) * 0.3
        # 입 모양(포먼트) 흉내: 두 대역을 강조
        shaped = lowpass(voice, 2400) - 0.6 * lowpass(voice, 500)
        x += shaped * np.where(m, env(np.maximum(tt, 0), 0.01, 0.07), 0)
    return fade(norm(x), 1, 30)


if __name__ == "__main__":
    for name, fn in (("heartbeat", heartbeat), ("chainsaw_rev", chainsaw_rev), ("chainsaw_idle", chainsaw_idle),
                     ("chainsaw_hit", chainsaw_hit), ("cord_pull", cord_pull), ("lid_burst", lid_burst),
                     ("pochita_bark", pochita_bark)):
        save(name, fn())
        print("wrote", name)
