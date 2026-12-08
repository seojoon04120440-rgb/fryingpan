"""바이올린을 몸 어디에 어떤 각도로 둘지 찾는 계산 (gen_violin_anims 가 쓴다).

몸 좌표 (픽셀): +X 플레이어 왼쪽, +Y 아래, -Z 앞, 목 = 원점.
바이올린 설계 좌표 p (gen_violin, 옮기기 전) → 몸: T + S * F @ (p - ENDPIN)
F 의 세 열 = 설계 +x(E 현 쪽), +y(윗판 바깥), +z(꼬리 쪽) 이 몸에서 향하는 방향.
"""
import math

import numpy as np

import gen_violin as gv
import layout

S = 0.46
ENDPIN = np.array([8.0, 1.3, gv.TAIL_Z])
R_PIVOT, L_PIVOT = layout.R_PIVOT, layout.L_PIVOT
R_TIP = np.array([-1.0, 10.1, -0.6])
L_TIP = np.array([1.0, 10.1, -0.6])
HEAD = (np.array([-4.0, -8.0, -4.0]), np.array([4.0, 0.0, 4.0]))
TORSO = (np.array([-4.0, 0.0, -2.0]), np.array([4.0, 12.0, 2.0]))
R_ARM_BOX = (np.array([-3.0, -2.0, -2.0]), np.array([1.0, 10.0, 2.0]))
L_ARM_BOX = (np.array([-1.0, -2.0, -2.0]), np.array([3.0, 10.0, 2.0]))


def frame(yaw, pitch, roll):
    """yaw: 앞에서 왼쪽으로 돌린 각, pitch: 스크롤을 들어 올린 각, roll: E 현 쪽을 아래로 굴린 각 (도)"""
    a, e = math.radians(yaw), math.radians(pitch)
    d = np.array([math.sin(a) * math.cos(e), -math.sin(e), -math.cos(a) * math.cos(e)])
    up = np.array([0.0, -1.0, 0.0])
    r = np.cross(d, up)
    r /= np.linalg.norm(r)
    n = np.cross(-d, r)
    c, s = math.cos(math.radians(roll)), math.sin(math.radians(roll))
    r2 = c * r - s * n          # E 현 쪽이 아래(+Y)로
    n2 = s * r + c * n
    return np.column_stack([r2, n2, -d])


class Place:
    def __init__(self, t, yaw, pitch, roll, scale=S):
        self.t = np.asarray(t, float)
        self.f = frame(yaw, pitch, roll)
        self.s = scale
        self.angles = (yaw, pitch, roll)

    def body(self, p):
        p = np.atleast_2d(np.asarray(p, float))
        return self.t + self.s * (self.f @ (p - ENDPIN).T).T


_PTS = None


def violin_points():
    """모델 상자마다 모서리 8개 + 가운데 (현·F홀 같은 얇은 것은 빼고)"""
    global _PTS
    if _PTS is None:
        pts = []
        for e in gv.build_violin():
            f, t = np.array(e["from"]), np.array(e["to"])
            if "rotation" in e or min(t - f) < 0.2:
                continue
            for i in range(8):
                pts.append([f[0] if i & 1 else t[0], f[1] if i & 2 else t[1], f[2] if i & 4 else t[2]])
            pts.append((f + t) / 2)
        _PTS = np.array(pts)
    return _PTS


def depth_inside(points, box, m=None, pivot=None, shrink=0.15):
    """상자 안으로 들어간 깊이 (밖이면 0). m, pivot: 상자를 돌린 회전과 중심"""
    p = points if m is None else (m.T @ (points - pivot).T).T
    lo, hi = box[0] + shrink, box[1] - shrink
    d = np.minimum(p - lo, hi - p)
    inside = np.all(d > 0, axis=1)
    return np.where(inside, d.min(axis=1), 0.0)


def arm_hits(points, pivot, box, ang):
    return depth_inside(points, box, layout.arm_matrix(*ang), pivot)


def head_matrix(yaw, roll, pitch=0.0):
    return layout.arm_matrix(pitch, yaw, roll)
