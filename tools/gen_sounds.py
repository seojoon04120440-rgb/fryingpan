"""건틀릿 소리를 만든다. 쇳소리의 원본은 CC0 녹음(tools/foley, 출처는 SOUNDS.md)이고, 바람 가르는 소리와 증기만 잡음으로 합성한다.

    python3 tools/gen_sounds.py
"""
import functools, pathlib, subprocess, tempfile
import numpy as np
from scipy.io import wavfile
from scipy.ndimage import maximum_filter1d, uniform_filter1d
from scipy.signal import butter, sosfiltfilt

SR = 44100
ROOT = pathlib.Path(__file__).resolve().parent
FOLEY = ROOT / 'foley'
OUT = ROOT.parent / 'src/main/resources/assets/forearm_saw_gauntlet/sounds'
PACK = dict(B='cc0_bang', W='warfork', K='kenney_scifi', M='smol_mechanisms', P='kenney_impact')
rng = np.random.default_rng(77)

# ------------------------------------------------------------------ 도구

@functools.lru_cache(None)
def load(name):
    pack, file = name.split(':')
    own = FOLEY / PACK[pack]; path = next(own.glob(file + '.*'), None)
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', str(path), '-ac', '1', '-ar', str(SR), '-f', 'f32le', '-'], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).astype(float)

def filt(x, kind, f): return sosfiltfilt(butter(2, f, kind, fs=SR, output='sos'), x, padlen=min(len(x) - 1, 200))

def quiet(x, floor=-34):
    """녹음실 잡음을 눌러 준다: 기준보다 작은 부분만 더 작게"""
    e = np.sqrt(np.maximum(0, uniform_filter1d(maximum_filter1d(x * x, 260), 500))); t = e.max() * 10 ** (floor / 20)
    return x * np.minimum(1, e / (t + 1e-12)) ** 1.6

def clip(name, at=0., d=.2, rate=1., hp=70, lp=None, tail=.45, soft=0., gate=True):
    """녹음 한 토막. at/d 는 원본 시각(초), rate 는 재생 속도(음높이), tail 은 끝에서 사라지는 비율, soft 는 앞을 부드럽게 여는 시간"""
    x = load(name); a = max(0, int((at - .002) * SR)); x = x[a:a + int(d * SR)].copy()
    if gate: x = quiet(x)
    if hp: x = filt(x, 'high', hp)
    if lp: x = filt(x, 'low', min(lp, SR * .45))
    n = max(8, int(len(x) / rate)); x = np.interp(np.linspace(0, len(x) - 1, n), np.arange(len(x)), x)
    k = max(2, int(max(.0008, soft) * SR)); x[:k] *= np.linspace(0, 1, k) ** (1 if soft else .5)
    k = max(2, int(n * tail)); x[-k:] *= np.cos(np.linspace(0, np.pi / 2, k)) ** 2
    return x / (np.abs(x).max() + 1e-9)

def mix(*parts):
    n = max(int(at * SR) + len(x) for at, g, x in parts); out = np.zeros(n)
    for at, g, x in parts: i = int(at * SR); out[i:i + len(x)] += g * x
    return out

def room(x, sec=.12, wet=.10):
    """작은 방의 반사. 소리가 마른 스튜디오가 아니라 옆에서 나는 것처럼 들린다"""
    n = int(SR * sec); ir = rng.normal(0, 1, n) * np.exp(-np.arange(n) / (n * .19)); ir = filt(filt(ir, 'high', 300), 'low', 6000); ir[:int(SR * .004)] = 0
    ir /= np.sqrt((ir ** 2).sum()); y = np.concatenate([x, np.zeros(n)]); m = len(x) + n - 1
    size = 1 << (m - 1).bit_length(); y[:m] += wet * np.fft.irfft(np.fft.rfft(x, size) * np.fft.rfft(ir, size), size)[:m]; return y

def loudness(x): w = min(len(x), int(SR * .035)); return np.sqrt(uniform_filter1d(x * x, w).max())

def save(name, x, loud=-13., peak=.93, loop=False):
    """loud: 가장 큰 35ms 구간의 크기(dB). 넘치는 봉우리는 부드럽게 눌러 찢어지지 않게 한다"""
    x = np.asarray(x, float)
    if not loop: x = filt(np.concatenate([x, np.zeros(200)]), 'high', 38)
    g = 10 ** (loud / 20) / loudness(x); g = min(g, 2.4 * peak / np.abs(x).max()); x = x * g
    over = np.abs(x) > peak * .7; x[over] = np.sign(x[over]) * peak * (.7 + .3 * np.tanh((np.abs(x[over]) / peak - .7) / .3))
    if not loop:
        live = np.nonzero(np.abs(x) > .0012)[0]; x = x[:live[-1] + 1]; k = min(len(x), 500); x[-k:] *= np.linspace(1, 0, k)
    out = OUT / f'{name}.ogg'; out.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(suffix='.wav') as w:
        wavfile.write(w.name, SR, (np.clip(x, -1, 1) * 32767).astype(np.int16))
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', w.name, '-ac', '1', '-c:a', 'libvorbis', '-q:a', '6', str(out)], check=True)

def hiss(d, lo, hi, attack=.01, decay=.12):
    """증기"""
    t = np.arange(int(d * SR)) / SR; x = filt(filt(rng.normal(0, 1, len(t)), 'high', lo), 'low', hi)
    x *= np.minimum(1, t / attack) * np.exp(-np.maximum(0, t - attack) / decay); return x / np.abs(x).max()

def whoosh(d, lo, hi, peak=.45):
    """날이 바람을 가르는 소리: 지나갈 때 가장 밝고 크다"""
    n = int(d * SR); t = np.arange(n) / n; x = rng.normal(0, 1, n); out = np.zeros(n)
    for k in range(8):
        f = lo * (hi / lo) ** (k / 7); band = filt(filt(x, 'high', f * .8), 'low', f * 1.35)
        c = np.exp(-((t - peak) / (.30 - .022 * k)) ** 2); out += band / band.std() * c / (1 + k * .22)
    return out * np.sin(np.pi * t) ** .6 / np.abs(out).max()

def saw_rattle(d, rate, name='M:Ratchet Muted 3', gap=.05):
    """래칫 이빨 소리를 빠르게 이어 톱날 띠가 도는 소리로"""
    teeth = [clip(name, .05 * k, .045, rate * (1 + .05 * (k % 3)), hp=400, tail=.6) for k in range(1, 9)]
    return mix(*[(i * gap, .7 + .3 * np.sin(np.pi * i * gap / d), teeth[i % 8]) for i in range(int(d / gap))])

# 우클릭: 피스톤이 밀고 나가며 증기가 샌다
save('piston_extend', room(mix((0, .9, clip('P:impactPlate_heavy_002', 0, .28, .8, lp=5000)), (.0, .55, clip('K:doorClose_001', 0, .35, 1.25)), (.03, .5, hiss(.5, 1500, 9000, .012, .13)), (.11, .75, clip('P:impactMetal_heavy_000', 0, .3, .9)))), -13)
# 날이 차례로 서는 래칫: 드르륵 → 칼날 셋 → 걸쇠
save('ratchet_deploy', room(mix((0, .8, clip('M:Ratchet Muted 3', 0, .52, 1.55, tail=.1)), (.09, .8, clip('M:Spring Loaded Blade 1', 0, .22, 1.0)), (.17, .85, clip('M:Spring Loaded Blade 2', 0, .22, 1.06)), (.25, .95, clip('M:Spring Loaded Blade 5', 0, .3, .95)), (.36, .8, clip('P:impactMetal_medium_002', 0, .25, 1.2)))), -14)
save('retract', room(mix((0, .7, clip('M:Ratchet Muted 3', .3, .5, 1.3, tail=.2)), (.10, .6, clip('M:Spring Loaded Blade 3', 0, .2, .82)), (.2, .6, clip('M:Spring Loaded Blade 1', 0, .2, .76)), (.3, .9, clip('M:Click Button 3', 0, .2, .75)), (.31, .45, hiss(.5, 1800, 8000, .02, .14)))), -16)
for i, (rate, blade) in enumerate([(2.1, 'W:blade_strike1'), (2.3, 'W:blade_strike1'), (1.95, 'W:blade_strike1')], 1):
    d = .34 + .02 * i
    save(f'saw_swing_{i}', mix((0, .9, whoosh(d, 420 + 40 * i, 5200)), (.05, .42, saw_rattle(.26, rate, gap=.026)), (.10, .22, clip(blade, .09, .25, 1.2 + .1 * i, hp=900))), -16)
for i, m in enumerate(['P:impactMetal_medium_000', 'P:impactMetal_medium_001', 'P:impactMetal_medium_003'], 1):
    save(f'saw_hit_{i}', room(mix((0, .8, clip(m, 0, .22, 1.05)), (0, .6, clip('W:blade_strike1', .09, .22, .95 + .06 * i, hp=300)), (.0, .75, saw_rattle(.2, 1.7 + .1 * i, gap=.02)), (0, .45, clip(f'P:impactMining_00{i}', 0, .2, .8)))), -13)
save('dash_impact', room(mix((0, 1., clip('P:impactPlate_heavy_004', 0, .4, .72)), (0, .7, clip('K:lowFrequency_explosion_000', 0, .5, 1.25, lp=900)), (.0, .6, clip('W:blade_strike1', .09, .3, .85)), (.02, .6, saw_rattle(.34, 1.5, gap=.024))), .2, .16), -11)
# 과부하: 톱날이 점점 빨라지며 압력이 찬다 (0.45초에 터진다)
gaps = np.cumsum(np.linspace(.055, .014, 15)); gaps = gaps[gaps < .43]
save('overload_charge', mix(*[(g, .4 + g * 1.3, clip('M:Ratchet Muted 3', .05 * (k % 8 + 1), .045, 1.3 + g * 2.4, hp=300, tail=.6)) for k, g in enumerate(gaps)], (0, .5, whoosh(.45, 260, 2600, .95))), -15)
save('overload_blast', room(mix((0, 1., clip('B:cannon_01', 0, .8, .9, lp=6000)), (0, .7, clip('K:lowFrequency_explosion_001', 0, .9, 1.0, lp=700)), (0, .7, clip('P:impactPlate_heavy_003', 0, .4, .7)), (.03, .5, clip('W:ric1', 0, .5, .8)), (.05, .55, hiss(.9, 1200, 9000, .02, .22)), (.02, .5, saw_rattle(.5, 1.4, gap=.03))), .35, .2), -9)
