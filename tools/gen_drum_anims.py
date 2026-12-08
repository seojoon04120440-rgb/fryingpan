"""풀 드럼 세트의 playerAnimator 3인칭 모션 (player_animations/drum_*.json).

몸 좌표 (픽셀): +X 플레이어 왼쪽, +Y 아래, -Z 앞, 목 = (0,0,0). 앉으면 엉덩이(다리 기준점)가 바닥 위 7픽셀 (바닥 y = 19).
드럼 모델 좌표(gen_drums.py) → 몸 좌표: (8 - x, 19 - y, z - 8.5).

팔은 굽지 않으므로 손목(스틱 각도)을 함께 푼다: 스틱 각도는 "rightStick"/"leftStick" 부분에 넣어 두고
Java(DrumSticks)가 playerAnimator 에서 그대로 읽어 3인칭·1인칭 모두 같은 스틱을 그린다.
스틱 회전 = Rz(roll)·Ry(yaw)·Rx(pitch), 회전 전 스틱은 손(주먹 가운데)에서 앞(-Z)으로 뻗는다. pitch + 는 팔 방향(아래)으로 꺾는다.
"""
import math
import sys

import numpy as np
from scipy.optimize import minimize

import gen_anims as ga
import gen_drums as gd
import layout
import preview
from gen_anims import Anim as _Anim


class Anim(_Anim):
    """같은 틱·같은 부분·같은 축에 키가 둘이면 나중 것만 남긴다 (playerAnimator 가 겹친 키를 이상하게 잇지 않게)."""

    def write(self):
        if self.name.startswith("drum_") and self.name not in ("drum_carry", "drum_clash", "drum_inspect"):
            fix_paths(self)
        last = {}
        for i, m in enumerate(self.moves):
            part = next(k for k in m if k not in ("tick", "easing"))
            axis = next(iter(m[part]))
            last[(m["tick"], part, axis)] = i
        self.moves = [self.moves[i] for i in sorted(last.values())]
        return super().write()

R_PIVOT, L_PIVOT = layout.R_PIVOT, layout.L_PIVOT
R_HAND, L_HAND = layout.R_HAND, layout.L_HAND
TIP = 5.3            # 주먹 가운데 → 스틱 끝
R_IN = -18.0         # 스틱을 안쪽(몸 가운데)으로 돌린 각도
L_IN = 18.0
R_ROLL = 6.0
L_ROLL = -6.0
RL_PIVOT = np.array([-1.9, 12.0, 0.0])
LL_PIVOT = np.array([1.9, 12.0, 0.0])
FOOT = np.array([0.0, 12.0, 0.0])


FLOOR_Y = 12.0 + gd.HIP          # 몸 좌표에서 바닥 높이


def final_to_body(f):
    return np.array([8.0 - f[0], FLOOR_Y - f[1], f[2] - gd.SEAT_Z])


def body_of(m):
    """배치 좌표(gen_drums 의 상수, 키우기 전) → 몸 좌표"""
    return final_to_body(gd.place(m))


def rot(p, y, r):
    return layout.arm_matrix(p, y, r)


def tip_of(pivot, hand, arm, stick):
    ra = rot(*arm)
    return pivot + ra @ (hand + rot(*stick) @ np.array([0.0, 0.0, -TIP]))


def fist_of(pivot, hand, arm):
    return pivot + rot(*arm) @ hand


# ---------------------------------------------------------------- 때리는 곳 (스틱 끝, 몸 좌표)

SNARE_C = body_of((gd.SNARE[0], gd.SNARE[1], gd.SNARE[2]))
SNARE_R = SNARE_C + np.array([-1.0, -0.25, 0.8])     # 오른손 스네어 (롤)
SNARE_L = SNARE_C + np.array([1.0, -0.25, 0.2])
HAT = body_of(gd.HIHAT) + np.array([-1.6, -0.5, 2.2])           # 위 하이햇 심벌의 드러머 쪽 가장자리
def tom_top(c, depth, toward=1.0):
    """기운 탐의 윗면 가운데에서 드러머 쪽으로 toward 만큼"""
    t = math.radians(gd.TILT)
    h = depth / 2 + 0.1
    return body_of((c[0], c[1] + h * math.cos(t) - toward * math.sin(t), c[2] + h * math.sin(t) + toward * math.cos(t)))


HIGH_TOM = tom_top(*gd.TOMS[0][0:1], gd.TOMS[0][2])
MID_TOM = tom_top(*gd.TOMS[1][0:1], gd.TOMS[1][2])
FLOOR_TOM = body_of((gd.FLOOR_TOM[0], gd.FLOOR_TOM[1], gd.FLOOR_TOM[2])) + np.array([1.4, -0.3, 1.2])
CRASH = body_of(gd.CRASH) + np.array([-1.2, 1.6, 3.6])
RIDE = body_of(gd.RIDE) + np.array([1.8, 1.3, 2.8])
# 다리는 굽지 않아(12픽셀) 발이 닿는 곳에 페달을 놓았다 (gen_drums: 킥 발판, 하이햇 발판)
R_FOOT = np.array([-2.0, FLOOR_Y - 1.2, -8.7])
L_FOOT = np.array([6.5, FLOOR_Y - 1.2, -7.5])
UP = np.array([0.0, -3.2, 1.4])                                  # 치기 전 들어 올린 스틱 끝


def solve_stick(pivot, hand, target, roll, inward, ref=None, w0=10.0, down=True):
    """스틱 끝이 target 에 닿는 (팔 pitch, yaw, 스틱 pitch). down: 내려칠 때 스틱이 위에서 내려온다."""
    target = np.asarray(target, float)

    def err(v):
        arm = (v[0], v[1], roll)
        stick = (v[2], inward, 0.0)
        tip = tip_of(pivot, hand, arm, stick)
        e = float(np.sum((tip - target) ** 2))
        e += 0.0002 * (v[2] - w0) ** 2
        d = tip - fist_of(pivot, hand, arm)
        if down:
            e += 4.0 * max(0.0, 0.0 - d[1]) ** 2 + 6.0 * max(0.0, tip[1] - target[1]) ** 2
        e += 4.0 * max(0.0, d[2] + 1.5) ** 2           # 스틱은 언제나 앞으로 뻗는다 (뒤로 접히지 않게)
        e += 0.05 * max(0.0, abs(v[2] - 20.0) - 90.0) ** 2   # 손목은 -70~110도 안에서
        if ref is not None:
            e += 0.0008 * ((v[0] - ref[0]) ** 2 + (v[1] - ref[1]) ** 2)
        return e
    best = None
    starts = [(-40, 0, w0), (-70, 20, w0), (-70, -20, w0), (-100, 0, w0), (-20, 30, 0), (-20, -30, 0)]
    if ref is not None:
        starts.insert(0, (ref[0], ref[1], ref[3]))
    for g in starts:
        r = minimize(err, g, method="Nelder-Mead", options={"xatol": 1e-3, "fatol": 1e-7, "maxiter": 4000})
        if best is None or r.fun < best.fun:
            best = r
    p, y, w = (round(float(v), 1) for v in best.x)
    miss = float(np.linalg.norm(tip_of(pivot, hand, (p, y, roll), (w, inward, 0.0)) - target))
    return (p, y, roll, w, inward), miss


MISSES = {}


def right(target, ref=None, down=True, name=None):
    pose, miss = solve_stick(R_PIVOT, R_HAND, target, R_ROLL, R_IN, ref, down=down)
    MISSES[name or str(np.round(target, 1))] = miss
    return pose


def left(target, ref=None, down=True, name=None):
    pose, miss = solve_stick(L_PIVOT, L_HAND, target, L_ROLL, L_IN, ref, down=down)
    MISSES[name or str(np.round(target, 1))] = miss
    return pose


def leg(pivot, target):
    a, miss = layout.solve(pivot, FOOT, np.asarray(target, float), 0.0, guess=(-60, 0))
    return a


# ---------------------------------------------------------------- 자세

R_HAT = right(HAT, name="r_hat")
R_HAT_UP = right(HAT + UP, R_HAT, down=False, name="r_hat_up")
R_SNARE = right(SNARE_R, R_HAT, name="r_snare")
R_SNARE_UP = right(SNARE_R + UP, R_SNARE, down=False, name="r_snare_up")
R_MID = right(MID_TOM, R_HAT, name="r_mid")
R_MID_UP = right(MID_TOM + UP, R_MID, down=False, name="r_mid_up")
R_FLOOR = right(FLOOR_TOM, R_SNARE, name="r_floor")
R_FLOOR_UP = right(FLOOR_TOM + UP, R_FLOOR, down=False, name="r_floor_up")
R_RIDE = right(RIDE, R_MID, name="r_ride")
R_RIDE_UP = right(RIDE + UP + np.array([0, -1.0, 0]), R_RIDE, name="r_ride_up")
L_SNARE = left(SNARE_L, name="l_snare")
L_SNARE_UP = left(SNARE_L + UP, L_SNARE, down=False, name="l_snare_up")
L_HIGH = left(HIGH_TOM, L_SNARE, name="l_high")
L_HIGH_UP = left(HIGH_TOM + UP, L_HIGH, down=False, name="l_high_up")
L_CRASH = left(CRASH, L_HIGH, name="l_crash")
L_CRASH_UP = left(CRASH + UP + np.array([0, -1.5, 0]), L_CRASH, name="l_crash_up")
L_CHOKE = (L_CRASH[0] + 6.0, L_CRASH[1], L_CRASH[2], L_CRASH[3] - 30.0, L_CRASH[4])   # 심벌 가장자리를 쥔 손
RL_REST = leg(RL_PIVOT, R_FOOT)
RL_KICK = leg(RL_PIVOT, R_FOOT + np.array([0, -1.6, 0.6]))
LL_REST = leg(LL_PIVOT, L_FOOT)
LL_PUMP = leg(LL_PIVOT, L_FOOT + np.array([0, -1.2, 0.5]))
R_SKY = (-168.0, -10.0, -15.0, 40.0, R_IN)
L_SKY = (-168.0, 10.0, 15.0, 40.0, L_IN)

# 서서 들고 다니는 자세: 허리 앞에 두 스틱을 모아 쥔다.
# 1.6.2: 예전에는 팔을 바깥으로 벌려 어색했다 → 두 주먹을 배 앞에 모으고 스틱은 앞으로 비스듬히
R_CARRY = (-39.1, -34.1, 4.0, 35.0, R_IN)
L_CARRY = (-39.1, 34.1, -4.0, 35.0, L_IN)


def arms(a, t, r=None, l=None, easing="easeInOutSine"):
    """r, l: (팔 pitch, yaw, roll, 스틱 pitch, 스틱 yaw[, 스틱 roll])"""
    if r is not None:
        a.key(t, "rightArm", r[:3], easing)
        a.key(t, "rightStick", (r[3], r[4], r[5] if len(r) > 5 else 0.0), easing)
    if l is not None:
        a.key(t, "leftArm", l[:3], easing)
        a.key(t, "leftStick", (l[3], l[4], l[5] if len(l) > 5 else 0.0), easing)
    return a


def legs(a, t, r=None, l=None, easing="easeInOutSine"):
    if r is not None:
        a.key(t, "rightLeg", r, easing)
    if l is not None:
        a.key(t, "leftLeg", l, easing)
    return a


def twirl(pose, deg):
    p = list(pose) + [0.0] * (6 - len(pose))
    p[3] += deg
    return tuple(p)


# ---------------------------------------------------------------- 서 있을 때

def carry():
    a = Anim("drum_carry", 40, loop=True)
    for t, bob in ((0, 0.0), (10, 1.5), (20, 0.0), (30, 1.5), (40, 0.0)):
        arms(a, t, (R_CARRY[0] - bob, R_CARRY[1], R_CARRY[2], R_CARRY[3] + bob * 2, R_IN),
             (L_CARRY[0] - bob, L_CARRY[1], L_CARRY[2], L_CARRY[3] + bob * 2, L_IN))
    return a.write()


def clash():
    """좌클릭(서서): 가슴 앞에서 두 스틱을 X 자로 맞부딪친다."""
    a = Anim("drum_clash", 10)
    r_hit = right(np.array([0.6, 0.5, -12.5]), (-80, 10, R_ROLL, 20), down=False, name="r_clash")
    l_hit = left(np.array([-0.6, -0.3, -12.5]), (-80, -10, L_ROLL, 20), down=False, name="l_clash")
    r_up = (r_hit[0] - 14, r_hit[1] - 14, r_hit[2], r_hit[3] - 25, R_IN)
    l_up = (l_hit[0] - 14, l_hit[1] + 14, l_hit[2], l_hit[3] - 25, L_IN)
    arms(a, 0, R_CARRY, L_CARRY)
    arms(a, 2, r_up, l_up, "easeOutQuad")
    arms(a, 4, r_hit, l_hit, "easeInQuad")
    arms(a, 6, r_up, l_up, "easeOutQuad")
    arms(a, 10, R_CARRY, L_CARRY)
    a.key(0, "body", (0, 0, 0)).key(4, "body", (4, 0, 0)).key(10, "body", (0, 0, 0))
    return a.write()


# ---------------------------------------------------------------- 앉아서

def seat():
    """앉은 대기: 오른손은 하이햇 위, 왼손은 스네어 위에 띄우고 박자에 맞춰 고개를 까딱인다."""
    a = Anim("drum_seat", 40, loop=True)
    for t, bob in ((0, 0.0), (10, 1.0), (20, 0.0), (30, 1.0), (40, 0.0)):
        arms(a, t, (R_HAT_UP[0] - bob, *R_HAT_UP[1:]), (L_SNARE_UP[0] - bob, *L_SNARE_UP[1:]))
        legs(a, t, RL_REST, LL_REST)
        a.key(t, "head", (bob * 6.0, 0.0, 0.0))
        a.key(t, "body", (2.0 + bob, 0.0, 0.0))
    return a.write()


def hit(a, t, part, up, down, back=3, end=None):
    """t 에 내려친다: t-2 들어 올림 → t 내려침 → t+back 다시 들어 올림"""
    f = arms
    if part == "r":
        f(a, max(0, t - 2), up)
        f(a, t, down, None, "easeInQuad")
        f(a, t + back, up, None, "easeOutQuad")
    else:
        f(a, max(0, t - 2), None, up)
        f(a, t, None, down, "easeInQuad")
        f(a, t + back, None, up, "easeOutQuad")


def kick_leg(a, t, back=3):
    legs(a, max(0, t - 2), RL_KICK, None, "easeOutQuad")
    legs(a, t, RL_REST, None, "easeInQuad")
    legs(a, t + back, RL_REST)


def beat_anim(name, kind):
    a = Anim(name, 6)
    arms(a, 0, R_HAT_UP, L_SNARE_UP)
    legs(a, 0, RL_REST, LL_REST)
    arms(a, 1, R_HAT, None, "easeInQuad")
    arms(a, 4, R_HAT_UP, None, "easeOutQuad")
    if kind == "snare":
        arms(a, 1, None, L_SNARE, "easeInQuad")
        arms(a, 4, None, L_SNARE_UP, "easeOutQuad")
        a.key(0, "body", (2, 0, 0)).key(1, "body", (5, 0, 0)).key(6, "body", (2, 0, 0))
    else:
        arms(a, 4, None, L_SNARE_UP)
    if kind == "kick":
        legs(a, 1, RL_KICK, None, "easeInQuad")   # 발끝을 들었다가
        legs(a, 2, RL_REST, None, "easeInQuad")   # 페달을 밟는다
        a.key(0, "body", (2, 0, 0)).key(2, "body", (3.5, 0, 0)).key(6, "body", (2, 0, 0))
    else:
        legs(a, 2, RL_REST)
    if kind == "hat":
        legs(a, 1, None, LL_PUMP, "easeOutQuad")
        legs(a, 3, None, LL_REST, "easeInQuad")
    legs(a, 6, RL_REST, LL_REST)
    arms(a, 6, R_HAT_UP, L_SNARE_UP)
    return a.write()


def crash():
    """우클릭 탭: 왼손 크래시 + 오른손 라이드 + 킥을 한꺼번에"""
    a = Anim("drum_crash", 14)
    arms(a, 0, R_HAT_UP, L_SNARE_UP)
    legs(a, 0, RL_REST, LL_REST)
    arms(a, 3, R_RIDE_UP, L_CRASH_UP, "easeOutQuad")
    legs(a, 3, RL_KICK, None, "easeOutQuad")
    arms(a, 5, R_RIDE, L_CRASH, "easeInQuad")
    legs(a, 5, RL_REST, None, "easeInQuad")
    arms(a, 9, R_RIDE_UP, L_CRASH_UP, "easeOutQuad")
    arms(a, 14, R_HAT_UP, L_SNARE_UP)
    legs(a, 14, RL_REST, LL_REST)
    a.key(0, "body", (2, 0, 0)).key(3, "body", (-3, 0, 0)).key(5, "body", (7, 0, 0)).key(14, "body", (2, 0, 0))
    a.key(0, "head", (0, 0, 0)).key(5, "head", (12, 0, 0)).key(14, "head", (0, 0, 0))
    return a.write()


def roll():
    """우클릭 홀드: 스네어 위 양손 연타 (0.2초에 두 번)"""
    a = Anim("drum_roll", 4, loop=True)
    arms(a, 0, R_SNARE_UP, L_SNARE)
    arms(a, 2, R_SNARE, L_SNARE_UP)
    arms(a, 4, R_SNARE_UP, L_SNARE)
    legs(a, 0, RL_REST, LL_REST).key(0, "body", (5, 0, 0)).key(4, "body", (5, 0, 0))
    legs(a, 4, RL_REST, LL_REST)
    a.key(0, "head", (14, 0, 0)).key(4, "head", (14, 0, 0))
    return a.write()


def choke():
    """우클릭 떼기: 두 손 크게 들어 올림 → 더블 킥 + 크래시·라이드 동시 → 왼손으로 크래시를 움켜쥐어 끊는다."""
    a = Anim("drum_choke", 18)
    arms(a, 0, R_SNARE, L_SNARE)
    legs(a, 0, RL_REST, LL_REST)
    arms(a, 3, R_RIDE_UP, L_CRASH_UP, "easeOutQuad")
    legs(a, 2, RL_KICK, None, "easeOutQuad")
    legs(a, 4, RL_REST, None, "easeInQuad")
    legs(a, 5, RL_KICK, None, "easeOutQuad")
    legs(a, 7, RL_REST, None, "easeInQuad")
    arms(a, 5, R_RIDE, L_CRASH, "easeInQuad")
    arms(a, 8, R_RIDE_UP, L_CHOKE, "easeOutQuad")
    arms(a, 14, R_RIDE_UP, L_CHOKE)
    arms(a, 18, R_HAT_UP, L_SNARE_UP)
    legs(a, 18, RL_REST, LL_REST)
    a.key(0, "body", (5, 0, 0)).key(3, "body", (-5, 0, 0)).key(5, "body", (9, 0, 0)).key(18, "body", (2, 0, 0))
    a.key(0, "head", (10, 0, 0)).key(3, "head", (-10, 0, 0)).key(5, "head", (18, 0, 0)).key(18, "head", (0, 0, 0))
    return a.write()


def count_poses():
    """머리 위에서 두 스틱을 X 자로 맞부딪치는 자세 (자세히 보기의 카운트, 솔로의 카운트인)"""
    # 1.6.2: 머리 위가 아니라 이마 앞 위에서 맞부딪친다 (예전 자세는 팔이 머리를 뚫었다)
    r_count = right(np.array([0.8, -11.0, -8.0]), (-145, -33, R_ROLL, 0), down=False, name="r_count")
    l_count = left(np.array([-0.8, -10.6, -8.0]), (-145, 33, L_ROLL, 0), down=False, name="l_count")
    r_apart = (r_count[0] + 6, r_count[1] - 8, r_count[2], r_count[3] - 20, R_IN)
    l_apart = (l_count[0] + 6, l_count[1] + 8, l_count[2], l_count[3] - 20, L_IN)
    return r_count, l_count, r_apart, l_apart


def solo():
    """썬더 비트 150틱 (drum_solo.ogg: 150bpm, 4분음표 = 8틱, 16분음표 = 2틱).
    0~31 머리 위 스틱 카운트 1-2-3-4 → 32~95 4비트 그루브(킥 매 박, 스네어 2·4박, 하이햇 8분, 32·64 크래시, 88~95 탐 필)
    → 96~119 스네어 롤 크레셴도 → 124 드롭(크래시·라이드·킥) → 스틱을 하늘로."""
    a = Anim("drum_solo", 150)
    r_count, l_count, r_apart, l_apart = count_poses()
    arms(a, 0, r_count, l_count)
    legs(a, 0, RL_REST, LL_REST)
    for t in (0, 8, 16, 24):
        arms(a, t, r_count, l_count, "easeInQuad")
        if t < 24:
            arms(a, t + 4, r_apart, l_apart, "easeOutQuad")
        legs(a, t, RL_REST, None, "easeInQuad")
        legs(a, t + 4, RL_KICK, None, "easeOutQuad")
    legs(a, 28, RL_KICK)
    for t in range(32, 88, 4):           # 하이햇 8분음표 (오른손), 마디 첫 박은 크래시
        if t in (32, 64):
            arms(a, t, R_RIDE, L_CRASH, "easeInQuad")
            arms(a, t + 3, R_HAT_UP, L_SNARE_UP, "easeOutQuad")
            continue
        arms(a, t, R_HAT, None, "easeInQuad")
        arms(a, t + 2, R_HAT_UP, None, "easeOutQuad")
    for t in (40, 56, 72):               # 스네어 2·4박 (왼손)
        arms(a, t - 2, None, L_SNARE_UP)
        arms(a, t, None, L_SNARE, "easeInQuad")
        arms(a, t + 3, None, L_SNARE_UP, "easeOutQuad")
    for t in range(32, 96, 8):           # 킥 매 박 (오른발), 하이햇 페달 2·4박 (왼발)
        legs(a, t - 2, RL_KICK, None, "easeOutQuad")
        legs(a, t, RL_REST, None, "easeInQuad")
        legs(a, t + 2, None, LL_PUMP if (t // 8) % 2 == 1 else LL_REST, "easeOutQuad")
    # 88~95: 탐 필 (하이 → 미드 → 플로어)
    fill = [(88, "l", L_HIGH_UP, L_HIGH), (90, "r", R_MID_UP, R_MID), (92, "r", R_FLOOR_UP, R_FLOOR),
            (94, "l", L_SNARE_UP, L_SNARE)]
    for t, part, up, down in fill:
        if part == "r":
            arms(a, t - 1, up)
            arms(a, t, down, None, "easeInQuad")
        else:
            arms(a, t - 1, None, up)
            arms(a, t, None, down, "easeInQuad")
    legs(a, 96, RL_REST, LL_REST)
    # 96~119: 스네어 롤 크레셴도 (점점 높이 들어 올린다)
    for t in range(96, 120, 2):
        k = (t - 96) / 24.0
        lift = np.array([0.0, -1.5 * k, 0.6 * k])
        ru = right(SNARE_R + UP * (0.6 + k) + lift, R_SNARE, down=False, name="r_roll_up")
        lu = left(SNARE_L + UP * (0.6 + k) + lift, L_SNARE, down=False, name="l_roll_up")
        if (t // 2) % 2 == 0:
            arms(a, t, R_SNARE, lu, "easeInQuad")
        else:
            arms(a, t, ru, L_SNARE, "easeInQuad")
    a.key(96, "head", (12, 0, 0)).key(118, "head", (-8, 0, 0))
    # 120~124: 크게 들어 올렸다가 124 드롭 (크래시 + 라이드 + 킥)
    arms(a, 121, R_SKY, L_SKY, "easeOutQuad")
    legs(a, 122, RL_KICK, None, "easeOutQuad")
    arms(a, 124, R_RIDE, L_CRASH, "easeInQuad")
    legs(a, 124, RL_REST, None, "easeInQuad")
    a.key(121, "head", (-20, 0, 0)).key(124, "head", (22, 0, 0)).key(134, "head", (-25, 0, 0))
    arms(a, 130, R_SKY, L_SKY, "easeOutQuad")
    arms(a, 144, (R_SKY[0], R_SKY[1], R_SKY[2], 220.0, R_IN), (L_SKY[0], L_SKY[1], L_SKY[2], 220.0, L_IN))
    arms(a, 150, R_HAT_UP, L_SNARE_UP)
    legs(a, 150, RL_REST, LL_REST)
    a.key(146, "head", (0, 0, 0)).key(150, "head", (0, 0, 0))
    for t, h in ((0, -18), (24, -18), (31, 6)):
        a.key(t, "head", (h, 0, 0))
    for t in range(32, 96, 8):           # 박자마다 고개를 까딱
        a.key(t, "head", (14, 0, 0), "easeOutQuad").key(t + 4, "head", (4, 0, 0))
    for t, p in ((0, -3), (28, -3), (32, 6), (64, 8), (96, 6), (121, -8), (124, 12), (134, -6), (150, 2)):
        a.key(t, "body", (p, 0, 0))
    return a.write()


def inspect():
    """[I] 스틱 돌리기 → 머리 위에서 스틱 카운트 1-2-3-4 (40·48·56·64틱) → 내려놓기. 팔·스틱·고개만 움직인다."""
    a = Anim("drum_inspect", 80)
    r_show = right(np.array([-2.5, 2.0, -11.5]), (-80, 10, R_ROLL, 0), down=False, name="r_show")
    l_show = left(np.array([2.5, 2.0, -11.5]), (-80, -10, L_ROLL, 0), down=False, name="l_show")
    # 머리 위로 X 자: 스틱 끝이 머리 위 앞에서 만난다.
    r_count, l_count, r_apart, l_apart = count_poses()
    arms(a, 0, R_CARRY, L_CARRY)
    arms(a, 6, r_show, l_show)
    # 8~24: 오른손 스틱 두 바퀴, 16~34: 왼손 스틱 두 바퀴 (손가락 사이로 돌린다)
    arms(a, 8, r_show)
    for i, t in enumerate(range(10, 25, 2)):
        arms(a, t, twirl(r_show, 90.0 * (i + 1)), None, "linear")
    arms(a, 26, r_show)
    arms(a, 16, None, l_show)
    for i, t in enumerate(range(18, 33, 2)):
        arms(a, t, None, twirl(l_show, 90.0 * (i + 1)), "linear")
    arms(a, 34, None, l_show)
    arms(a, 37, r_apart, l_apart, "easeOutQuad")
    for t in (40, 48, 56, 64):
        arms(a, t, r_count, l_count, "easeInQuad")
        if t < 64:
            arms(a, t + 4, r_apart, l_apart, "easeOutQuad")
    arms(a, 68, r_count, l_count)
    arms(a, 80, R_CARRY, L_CARRY)
    for t, h in ((0, (0, 0, 0)), (6, (22, 0, 0)), (16, (22, -6, 0)), (30, (22, 8, 0)), (37, (-28, 0, 0)),
                 (66, (-28, 0, 0)), (80, (0, 0, 0))):
        a.key(t, "head", h)
    return a.write()


# ---------------------------------------------------------------- 지나가는 길 고치기

def _tracks(moves):
    tr = {}
    for m in moves:
        part = next(k for k in m if k not in ("tick", "easing"))
        for axis, v in m[part].items():
            tr.setdefault((part, axis), {})[m["tick"]] = v
    return tr


def _pose_at(tr, part, t, axes=("pitch", "yaw", "roll")):
    out = []
    for axis in axes:
        keys = sorted(tr.get((part, axis), {}).items())
        if not keys:
            out.append(0.0)
            continue
        v = keys[-1][1]
        for (t0, v0), (t1, v1) in zip(keys, keys[1:]):
            if t0 <= t <= t1:
                v = v0 if t1 == t0 else v0 + (v1 - v0) * (t - t0) / (t1 - t0)
                break
        else:
            if t < keys[0][0]:
                v = keys[0][1]
        out.append(v)
    return tuple(out)


def fix_paths(anim, rounds=3):
    """팔·스틱이 키 사이를 지나가다 북·심벌을 뚫으면, 그 사이에 위로 비켜 가는 키를 하나 넣는다 (1.6.2)."""
    import audit_anims as au
    for _ in range(rounds):
        tr = _tracks(anim.moves)
        added = False
        for side, arm_part, stick_part, solver, pivot, hand, inward in (
                ("r", "rightArm", "rightStick", right, R_PIVOT, R_HAND, R_IN),
                ("l", "leftArm", "leftStick", left, L_PIVOT, L_HAND, L_IN)):
            ticks = sorted(set(tr.get((arm_part, "pitch"), {}).keys()))
            for t0, t1 in zip(ticks, ticks[1:]):
                if t1 - t0 < 2:
                    continue
                bad = False
                for t in np.arange(t0 + 0.25, t1, 0.25):
                    arm = _pose_at(tr, arm_part, t)
                    stick = _pose_at(tr, stick_part, t)
                    pts = au.arm_points(side, arm)[1:] + au.stick_points(side, arm, stick)
                    if any(au.drum_hits(q) for q in pts):
                        bad = True
                        break
                if not bad:
                    continue
                a0, s0 = _pose_at(tr, arm_part, t0), _pose_at(tr, stick_part, t0)
                a1, s1 = _pose_at(tr, arm_part, t1), _pose_at(tr, stick_part, t1)
                tip0 = tip_of(pivot, hand, a0, s0)
                tip1 = tip_of(pivot, hand, a1, s1)
                via = (tip0 + tip1) / 2 + np.array([0.0, -4.0, 2.0])
                via[0] = min(via[0], 1.5) if side == "l" else max(via[0], -1.5)
                pose = solver(via, (a0[0], a0[1], a0[2], s0[0]), down=False, name="via")
                mid = (t0 + t1) // 2
                arms(anim, mid, pose if side == "r" else None, pose if side == "l" else None)
                added = True
        if not added:
            break


# ---------------------------------------------------------------- 미리보기

def stick_quads(pivot, hand, pose, color=(222, 186, 132)):
    ra = rot(*pose[:3])
    rs = rot(pose[3], pose[4], pose[5] if len(pose) > 5 else 0.0)
    f = lambda c: (ra @ (hand[:, None] + rs @ c.T)).T + pivot   # noqa: E731
    return preview.box_quads([-0.3, -0.3, -TIP], [0.3, 0.3, 2.0], color, f)


def seated_quads(r, l, rl=None, ll=None):
    q = []
    skin = (198, 150, 120)
    shirt = (40, 120, 150)
    pants = (52, 52, 120)
    q += preview.box_quads([-4, -8, -4], [4, 0, 4], skin)
    q += preview.box_quads([-4, 0, -2], [4, 12, 2], shirt)
    for pivot, ang, x0, x1 in ((RL_PIVOT, rl or RL_REST, -2, 2), (LL_PIVOT, ll or LL_REST, -2, 2)):
        m = layout.arm_matrix(*ang)
        q += preview.box_quads([x0, 0, -2], [x1, 12, 2], pants, lambda c, m=m, p=pivot: (m @ c.T).T + p)
    for pivot, hand, x0, x1, pose in ((R_PIVOT, R_HAND, -3, 1, r), (L_PIVOT, L_HAND, -1, 3, l)):
        m = layout.arm_matrix(*pose[:3])
        q += preview.box_quads([x0, -2, -2], [x1, 7, 2], shirt, lambda c, m=m, p=pivot: (m @ c.T).T + p)
        q += preview.box_quads([x0, 7, -2], [x1, 10, 2], skin, lambda c, m=m, p=pivot: (m @ c.T).T + p)
        q += stick_quads(pivot, hand, pose)
    return q


def kit_quads():
    from PIL import Image
    tex = Image.open(gd.os.path.join(gd.ROOT, "textures", "item", "drum_kit.png")).convert("RGBA")
    els = gd.build_stand(True)
    return preview.element_quads(els, tex, lambda c: np.array([8.0 - c[:, 0], FLOOR_Y - c[:, 1], c[:, 2] - gd.SEAT_Z]).T)


def render_poses(path):
    from PIL import Image
    kit = kit_quads()
    poses = [("rest", R_HAT_UP, L_SNARE_UP), ("hat+snare", R_HAT, L_SNARE), ("toms", R_MID, L_HIGH),
             ("floor", R_FLOOR, L_SNARE_UP), ("crash/ride", R_RIDE, L_CRASH), ("sky", R_SKY, L_SKY)]
    flip = np.diag([1.0, -1.0, -1.0])
    view_a = preview.rot_matrix("x", 30) @ preview.rot_matrix("y", 200) @ flip     # 드러머 오른쪽 뒤 위에서
    view_b = preview.rot_matrix("x", 15) @ preview.rot_matrix("y", 60) @ flip      # 드러머 오른쪽 옆에서
    tiles = []
    for name, r, l in poses:
        q = kit + seated_quads(r, l)
        for v in (view_a, view_b):
            tiles.append(preview.render(q, v, size=(300, 300), scale=7.5, center=(0, 6, -6)))
    out = Image.new("RGB", (300 * 4, 300 * 3))
    for i, t in enumerate(tiles):
        out.paste(t, ((i % 4) * 300, (i // 4) * 300))
    out.save(path)


def main():
    for fn in (carry, clash, seat, lambda: beat_anim("drum_kick", "kick"), lambda: beat_anim("drum_hihat", "hat"),
               lambda: beat_anim("drum_snare", "snare"), crash, roll, choke, solo, inspect):
        d = fn()
        print(d["name"], len(d["emote"]["moves"]), "moves")
    worst = sorted(MISSES.items(), key=lambda kv: -kv[1])[:8]
    print("worst misses (px):", [(k, round(v, 2)) for k, v in worst])
    print("R_HAT", R_HAT, "L_SNARE", L_SNARE, "legs", RL_REST, LL_REST)
    if len(sys.argv) > 1:
        render_poses(sys.argv[1])


if __name__ == "__main__":
    main()
