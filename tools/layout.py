"""스트랩으로 멘 기타의 위치와, 왼손이 넥을 짚고 오른손이 줄 위에 오도록 하는 팔 각도를 계산한다.

플레이어 모델 공간 (픽셀): +X 는 플레이어의 왼쪽, +Y 는 아래, -Z 가 앞. 몸통 기준점(목) = (0,0,0).
기타 모델 좌표(gen_guitar.py) → 모델 공간: p = T + K * R @ (local - (8,8,8))
R: 기타 +Y(헤드) → (cosθ, -sinθ, 0)  (플레이어 왼쪽 위로), 기타 +Z(앞면) → (0,0,-1)

출력: 팔 각도 (playerAnimator 각도, 도) 와 Java 에 넣을 상수, 미리보기 그림.
"""
import math
import sys

import numpy as np
from scipy.optimize import minimize

import gen_guitar
import preview

THETA = 27.0          # 넥이 수평에서 올라간 각도
K = 0.5               # 기타 크기 (모델 1칸 → 0.5 픽셀, 전체 길이 약 24픽셀 = 1.5블록)
ANCHOR = np.array([8.0, -7.0, 7.0])   # 기타 뒷면, 픽업 사이
T = np.array([-1.2, 11.6, -2.35])     # 앞의 점이 오는 곳: 배꼽 오른쪽 아래, 몸 앞면(-2) 바로 앞

R_PIVOT = np.array([-5.0, 2.0, 0.0])
L_PIVOT = np.array([5.0, 2.0, 0.0])
R_HAND = np.array([-1.0, 9.5, 0.0])   # 팔 안에서 손바닥 가운데
L_HAND = np.array([1.0, 9.5, 0.0])


def guitar_r(theta=THETA):
    c, s = math.cos(math.radians(theta)), math.sin(math.radians(theta))
    return np.array([[s, c, 0.0], [c, -s, 0.0], [0.0, 0.0, -1.0]])


def to_model(local, theta=THETA, t=T, k=K):
    local = np.atleast_2d(local)
    return t + k * (guitar_r(theta) @ (local - ANCHOR).T).T


def to_model_pose(local, lift=0.0, tilt=0.0, spin=0.0):
    """자세히 보기용으로 움직인 기타: 몸 기준점에서 lift 픽셀 들어 올리고, 넥 축으로 tilt 도 굴려
    앞면을 위(내 눈)로 향하게 하고, 세로축으로 spin 도 돌려 헤드를 앞으로 가져온다.
    Java GuitarPose.inspected 와 같은 계산."""
    local = np.atleast_2d(local)
    a = math.radians(-tilt)
    tilt_m = np.array([[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]])
    b = math.radians(spin)
    spin_m = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]])
    d = K * (guitar_r() @ tilt_m @ (local - ANCHOR).T).T
    return T + np.array([0.0, -lift, 0.0]) + (spin_m @ d.T).T


def arm_matrix(pitch, yaw, roll):
    return preview.rot_matrix("z", roll) @ preview.rot_matrix("y", yaw) @ preview.rot_matrix("x", pitch)


def hand(pivot, offset, angles):
    return pivot + arm_matrix(*angles) @ offset


def seg_dist(p, a, b):
    ab = b - a
    t = np.clip(np.dot(p - a, ab) / np.dot(ab, ab), 0, 1)
    return np.linalg.norm(p - (a + t * ab))


def solve(pivot, offset, target, roll=0.0, guess=(-50, 0)):
    """target 이 (a, b) 두 점이면 그 선분 위 아무 곳에나 손이 닿게 한다."""
    def err(v):
        h = hand(pivot, offset, (v[0], v[1], roll))
        if isinstance(target, tuple):
            return float(seg_dist(h, *target) ** 2) + 0.0005 * (v[0] ** 2 + v[1] ** 2) * 0.01
        return float(np.sum((h - target) ** 2))
    best = None
    for g in ((guess[0], guess[1]), (-30, -30), (-60, 20), (-80, -40), (-20, 10)):
        r = minimize(err, g, method="Nelder-Mead", options={"xatol": 1e-3, "fatol": 1e-6, "maxiter": 2000})
        if best is None or r.fun < best.fun:
            best = r
    return (round(best.x[0], 1), round(best.x[1], 1), roll), math.sqrt(best.fun)


# 손이 갈 곳 (기타 모델 좌표)
FRET_HAND = (np.array([10.0, 10.0, 8.4]), np.array([10.0, 19.0, 8.4]))  # 넥 아래쪽을 감싸 쥔 손 (프렛 어디든)
STRUM_HAND = (np.array([7.0, -3.0, 10.4]), np.array([10.0, -7.5, 10.4]))  # 픽업 사이, 줄 바로 앞
STRUM_UP = np.array([7.0, -4.2, 11.0])     # 위로 들어 올린 손 (저음 현 위)
STRUM_DOWN = np.array([11.4, -6.2, 10.6])  # 아래로 긁고 지나간 손 (고음 현 아래)
MUTE_HAND = (np.array([7.0, -10.2, 10.0]), np.array([10.5, -10.2, 10.0]))  # 브릿지 위 손날 (팜 뮤트)
SOLO_HIGH = np.array([9.2, 4.0, 8.6])      # 솔로: 높은 프렛
SOLO_LOW = np.array([9.3, 19.5, 8.4])      # 솔로: 낮은 프렛


def player_quads(arms):
    q = []
    skin = (198, 150, 120)
    shirt = (40, 120, 150)
    pants = (52, 52, 120)
    q += preview.box_quads([-4, -8, -4], [4, 0, 4], skin)              # 머리
    q += preview.box_quads([-4, 0, -2], [4, 12, 2], shirt)             # 몸통
    q += preview.box_quads([-4, 12, -2], [0, 24, 2], pants)            # 오른다리
    q += preview.box_quads([0, 12, -2], [4, 24, 2], pants)             # 왼다리
    for pivot, x0, x1, angles in ((R_PIVOT, -3, 1, arms[0]), (L_PIVOT, -1, 3, arms[1])):
        m = arm_matrix(*angles)
        q += preview.box_quads([x0, -2, -2], [x1, 7, 2], shirt, lambda c, m=m, p=pivot: (m @ c.T).T + p)
        q += preview.box_quads([x0, 7, -2], [x1, 10, 2], skin, lambda c, m=m, p=pivot: (m @ c.T).T + p)
    return q


def guitar_quads(tex):
    els = gen_guitar.build_guitar(model=False)
    return preview.element_quads(els, tex, lambda c: to_model(c))


def views(quads, path):
    flip = np.diag([1.0, -1.0, -1.0])          # 앞에서 본 모습: 화면 오른쪽 = 플레이어 왼쪽
    vs = [flip,
          preview.rot_matrix("y", -90) @ flip,          # 플레이어 왼쪽에서
          preview.rot_matrix("x", -20) @ preview.rot_matrix("y", -35) @ flip,
          preview.rot_matrix("x", -60) @ flip]          # 위에서 비스듬히
    from PIL import Image
    tiles = [preview.render(quads, v, size=(360, 460), scale=11, center=(1, 9, 0)) for v in vs]
    out = Image.new("RGB", (360 * len(tiles), 460))
    for i, t in enumerate(tiles):
        out.paste(t, (360 * i, 0))
    out.save(path)


def main():
    targets = {
        "fret": (L_PIVOT, L_HAND, FRET_HAND, -10.0),
        "solo_high": (L_PIVOT, L_HAND, SOLO_HIGH, -12.0),
        "solo_low": (L_PIVOT, L_HAND, SOLO_LOW, -8.0),
        "strum": (R_PIVOT, R_HAND, STRUM_HAND, 8.0),
        "strum_up": (R_PIVOT, R_HAND, STRUM_UP, 8.0),
        "strum_down": (R_PIVOT, R_HAND, STRUM_DOWN, 8.0),
        "mute": (R_PIVOT, R_HAND, MUTE_HAND, 6.0),
    }
    result = {}
    for name, (pivot, off, local, roll) in targets.items():
        if isinstance(local, tuple):
            target = (to_model(local[0])[0], to_model(local[1])[0])
        else:
            target = to_model(local)[0]
        angles, miss = solve(pivot, off, target, roll)
        result[name] = angles
        h = hand(pivot, off, angles)
        print(f"{name:11s} angles={angles} miss={miss:.2f}px hand={np.round(h, 2)}")
    tex = gen_guitar.paint()
    path = sys.argv[1] if len(sys.argv) > 1 else "/tmp/layout.png"
    views(player_quads((result["strum"], result["fret"])) + guitar_quads(tex), path)
    print("Java: THETA", THETA, "K", K, "T", T, "ANCHOR", ANCHOR)
    return result


if __name__ == "__main__":
    main()
