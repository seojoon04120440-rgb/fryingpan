"""콘서트 바이올린의 playerAnimator 3인칭 모션 (player_animations/violin_*.json).

몸 좌표 (픽셀): +X 플레이어 왼쪽, +Y 아래, -Z 앞, 목 = 원점.
- 바이올린은 몸에 붙어 있다: 꼬리(엔드핀)가 턱 아래 왼쪽 가슴 위, 스크롤이 왼쪽 앞(약 27도)으로 거의 수평이고
  E 현 쪽이 아래로 30도쯤 굴러 윗판이 활 쪽을 본다 (violin_fit 로 찾은 자리: 머리·몸통·팔을 뚫지 않는다).
  Java(ViolinProps) 가 PLACE 값을 그대로 쓴다.
- 왼손 손끝은 넥(목 뿌리 쪽 높은 자리)을 잡는다.
- 오른손은 활을 쥐고, 활 털이 브리지와 지판 끝 사이에서 현에 닿은 채 활 방향으로만 오간다 (휘두르지 않는다).
  활이 손에 붙는 모양은 "rightProp" 부분(회전 + 위치)에 담는다: 팔이 굽지 않아 손이 1픽셀쯤 어긋나도
  활은 늘 현 위에 있다.
- 자세히 보기: 왼손이 넥을 놓고 송진("leftProp")을 들면 활을 그 위로 문지른 뒤, 개방현 G-D-A-E 를 튕기고 A 를 긋는다.
"""
import math
import sys

import numpy as np
from scipy.optimize import minimize
from scipy.spatial.transform import Rotation

import gen_violin as gv
import layout
import violin_fit as vf
from gen_drum_anims import Anim

R_PIVOT, L_PIVOT = layout.R_PIVOT, layout.L_PIVOT
R_HAND, L_HAND = layout.R_HAND, layout.L_HAND
R_TIP, L_TIP = vf.R_TIP, vf.L_TIP
S = vf.S
MISSES = {}

# violin_fit 탐색 결과 (반올림)
PLACE_T = (0.4, 1.6, -2.5)
PLACE_YAW, PLACE_PITCH, PLACE_ROLL = 26.5, -5.0, 31.0
PLACE = vf.Place(PLACE_T, PLACE_YAW, PLACE_PITCH, PLACE_ROLL)
HEAD = (2.0, -2.0, -9.0)          # 턱을 턱받침에 얹고 왼쪽 아래 바이올린을 본다
L_SIDE, L_Z = 2.0, -6.1            # 왼손 손끝: 넥 G 현 쪽 옆 (설계 x = 8 - L_SIDE, z = L_Z)

STRING_X = gv.STRING_X
STRING_PHI = (22.0, 7.0, -7.0, -22.0)     # 그 현만 긋도록 활을 기울이는 각 (+: 프로그 쪽이 위로)
LANE_Z = 5.2                              # 활이 닿는 곳 (브리지와 지판 끝 사이)
BOW_GRIP = np.array(gv.GRIP)
HAIR = gv.HAIR_Y
FROG, MID, TIP = 20.0, 12.0, 5.0          # 활의 어디가 현에 닿는지 (설계 z: 프로그 쪽 20 ~ 팁 쪽 5)


def solve(pivot, offset, target, roll, ref=None, name=None):
    target = np.asarray(target, float)

    def err(v):
        h = layout.hand(pivot, offset, (v[0], v[1], roll))
        e = float(np.sum((h - target) ** 2))
        if ref is not None:
            e += 0.0006 * ((v[0] - ref[0]) ** 2 + (v[1] - ref[1]) ** 2)
        return e
    best = None
    starts = [(-90, 0), (-80, 25), (-100, -25), (-70, -20), (-110, 20)]
    if ref is not None:
        starts.insert(0, (ref[0], ref[1]))
    for s in starts:
        r = minimize(err, s, method="Nelder-Mead", options={"xatol": 1e-3, "fatol": 1e-7, "maxiter": 3000})
        if best is None or r.fun < best.fun:
            best = r
    pose = (round(float(best.x[0]), 1), round(float(best.x[1]), 1), roll)
    MISSES[name or str(np.round(target, 1))] = float(np.linalg.norm(layout.hand(pivot, offset, pose) - target))
    return pose


def right(target, ref=None, name=None, roll=5.0):
    return solve(R_PIVOT, R_TIP, target, roll, ref, name)


def left(target, ref=None, name=None, roll=-10.0):
    return solve(L_PIVOT, L_TIP, target, roll, ref, name)


# ---------------------------------------------------------------- 바이올린 위의 점들

def vpoint(p):
    return PLACE.body(p)[0]


def string_point(s, z=LANE_Z, lift=0.0):
    """현 s (0=G ... 3=E) 위, 설계 z 자리 (활 털 두께만큼 위)"""
    k = (z - gv.NUT_Z) / (gv.BRIDGE_Z - gv.NUT_Z)
    x = 8 + STRING_X[s] * (0.62 + 0.38 * k)
    y = 4.7 + (gv.BRIDGE_TOP[s] - 4.7) * k + 0.15 + lift
    return np.array([x, y, z])


def lane(s):
    """현 s 를 그을 때 활 털이 닿는 설계 점: A·D 는 두 현 사이 가운데 쪽으로"""
    return string_point(s)


def bow_frame(phi):
    r, n = PLACE.f[:, 0], PLACE.f[:, 1]
    c, s = math.cos(math.radians(phi)), math.sin(math.radians(phi))
    zb = c * r + s * n
    yb = -s * r + c * n
    return np.column_stack([np.cross(yb, zb), yb, zb])


class Bow:
    """현 s 위에서 활의 zc 자리가 닿을 때 활의 몸 좌표 놓임 (회전 frame, 쥐는 곳 grip)"""

    def __init__(self, s, zc, phi=None, lift=0.0):
        self.frame = bow_frame(STRING_PHI[s] if phi is None else phi)
        c = vpoint(string_point(s, lift=lift))
        self.grip = c + S * (self.frame @ (BOW_GRIP - np.array([8.0, HAIR, zc])))

    @staticmethod
    def free(frame, grip):
        b = Bow.__new__(Bow)
        b.frame, b.grip = frame, np.asarray(grip, float)
        return b


def prop(arm, bow):
    """오른팔 자세 arm 일 때 활을 bow 자리에 놓는 rightProp (회전 x/y/z 도, 위치 x/y/z 픽셀)"""
    ra = layout.arm_matrix(*arm)
    fist = R_PIVOT + ra @ R_HAND
    z, y, x = Rotation.from_matrix(ra.T @ bow.frame).as_euler("ZYX", degrees=True)
    pos = ra.T @ (bow.grip - fist)
    return (round(float(x), 2), round(float(y), 2), round(float(z), 2)), tuple(round(float(v), 3) for v in pos)


def bow_key(a, t, bow, ref=None, name="r_bow", easing="easeInOutSine", arm=None):
    """활을 bow 자리에 두는 오른팔 + rightProp 키"""
    if arm is None:
        arm = right(bow.grip, ref, name)
    rot, pos = prop(arm, bow)
    a.key(t, "rightArm", arm, easing)
    a.key(t, "rightProp", rot, easing)
    for axis, v in zip(("x", "y", "z"), pos):
        a.moves.append({"tick": int(t), "easing": easing, "rightProp": {axis: v}})
    return arm


def tip_frame(tip_dir):
    """팁이 tip_dir 쪽을 향하고 스틱(+y)이 되도록 위·앞을 보는 활 놓임"""
    zb = -np.asarray(tip_dir, float)
    zb /= np.linalg.norm(zb)
    up = np.array([0.0, -1.0, 0.0]) if abs(zb[1]) < 0.9 else np.array([0.0, 0.0, -1.0])
    xb = np.cross(up, zb)
    xb /= np.linalg.norm(xb)
    return np.column_stack([xb, np.cross(zb, xb), zb])


DANGLE = tip_frame((0.1, -0.95, -0.3))      # 피치카토할 때: 활 끝을 위로 세워 쥔다
RAISED = tip_frame((-0.35, -0.9, 0.25))     # 해방 끝: 활 끝이 하늘(오른쪽 위)을 찌른다


def held_key(a, t, arm, easing="easeInOutSine", frame=None):
    """활을 손에 쥔 채 팔만 움직일 때: 쥐는 곳은 손가락 끝, 활은 frame 방향 (기본 늘어뜨림)"""
    ra = layout.arm_matrix(*arm)
    grip = R_PIVOT + ra @ np.array([-1.0, 9.9, -0.3])
    rot, pos = prop(arm, Bow.free(DANGLE if frame is None else frame, grip))
    a.key(t, "rightArm", arm, easing)
    a.key(t, "rightProp", rot, easing)
    for axis, v in zip(("x", "y", "z"), pos):
        a.moves.append({"tick": int(t), "easing": easing, "rightProp": {axis: v}})


def neck(z=L_Z, side=L_SIDE):
    return vpoint((8 - side, 2.6, z))


L_REST = left(neck(), None, "l_rest")
REST_BOW = Bow(2, MID)
R_REST = right(REST_BOW.grip, None, "r_rest")
REST_PROP = prop(R_REST, REST_BOW)


def stroke(a, t0, t1, s, z0, z1, ref, steps=None, easing="linear", phi=None):
    """t0~t1 동안 현 s 에서 활을 z0 → z1 로 긋는다 (중간 키를 넣어 활이 현에서 떨어지지 않게)"""
    if steps is None:
        steps = max(1, int(round((t1 - t0) / 3)))
    arm = ref
    for i in range(steps + 1):
        k = i / steps
        arm = bow_key(a, t0 + (t1 - t0) * k, Bow(s, z0 + (z1 - z0) * k, phi), arm, "r_stroke", easing)
    return arm


def head(a, t, h=HEAD, easing="easeInOutSine"):
    a.key(t, "head", h, easing)


# ---------------------------------------------------------------- 동작

def idle():
    """쉴 때: 활을 A 현 가운데에 얹고, 왼손은 살짝 비브라토"""
    a = Anim("violin_idle", 40, loop=True)
    for t, k in ((0, 0.0), (10, 1.0), (20, 0.0), (30, 1.0), (40, 0.0)):
        bow_key(a, t, Bow(2, MID + 1.2 * k), R_REST, "r_idle")
        a.key(t, "leftArm", left(neck(L_Z + 0.25 * k), L_REST, "l_idle"))
        head(a, t, (HEAD[0] + k, HEAD[1], HEAD[2]))
    return a.write()


SPICCATO_S = (1, 2, 2, 3)        # D5(D현) F#5(A) A5(A) D6(E) — 소리 violin_spiccato_1~4 와 같은 순서


def spiccato(i):
    """짧게 튀기는 활: 아래활(내림)/위활(올림)이 번갈아. 활 가운데에서 짧게 '탁'"""
    a = Anim("violin_spiccato_%d" % (i + 1), 6)
    s = SPICCATO_S[i]
    down = i % 2 == 0
    z0, z1 = (MID + 2.5, MID - 2.5) if down else (MID - 2.5, MID + 2.5)
    lifted = Bow(s, z0, lift=0.9)
    arm = bow_key(a, 0, Bow(2, MID), R_REST, "r_spic")
    arm = bow_key(a, 1, lifted, arm, "r_spic", "easeOutQuad")
    arm = bow_key(a, 2, Bow(s, (z0 + z1) / 2), arm, "r_spic", "easeInQuad")
    arm = bow_key(a, 3, Bow(s, z1, lift=0.6), arm, "r_spic", "easeOutQuad")
    bow_key(a, 6, Bow(2, MID), arm, "r_spic")
    a.key(0, "leftArm", L_REST).key(2, "leftArm", left(neck(L_Z + 0.3 * (i - 1.5)), L_REST, "l_spic")).key(6, "leftArm", L_REST)
    head(a, 0)
    head(a, 2, (HEAD[0] + 3, HEAD[1], HEAD[2]), "easeOutQuad")
    head(a, 6)
    return a.write()


def pizz():
    """오른손 검지로 지판 끝 위 A·E 현을 '튕' (활은 손에 쥔 채)"""
    a = Anim("violin_pizz", 8)
    near = right(vpoint(string_point(2, 3.0, 1.8)), R_REST, "r_pizz_near")
    flick = right(vpoint(string_point(3, 3.4, 2.4)) + np.array([-1.2, -1.0, -0.4]), near, "r_pizz_flick")
    bow_key(a, 0, REST_BOW, arm=R_REST)
    held_key(a, 2, near, "easeOutQuad")
    held_key(a, 3, flick, "easeOutQuad")
    bow_key(a, 8, REST_BOW, arm=R_REST)
    a.key(0, "leftArm", L_REST).key(8, "leftArm", L_REST)
    head(a, 0)
    head(a, 3, (HEAD[0] - 3, HEAD[1], HEAD[2]), "easeOutQuad")
    head(a, 8)
    return a.write()


def legato():
    """길게 긋기(차지): 20틱 아래활 + 20틱 위활, 왼손 비브라토"""
    a = Anim("violin_legato", 40, loop=True)
    arm = stroke(a, 0, 20, 2, FROG - 2, TIP + 2, R_REST, steps=5, easing="easeInOutSine")
    stroke(a, 20, 40, 2, TIP + 2, FROG - 2, arm, steps=5, easing="easeInOutSine")
    for t in range(0, 41, 4):
        a.key(t, "leftArm", left(neck(L_Z + (0.35 if (t // 4) % 2 else -0.35)), L_REST, "l_vib"))
    for t, h in ((0, 0), (20, 4), (40, 0)):
        head(a, t, (HEAD[0] + h, HEAD[1], HEAD[2]))
    return a.write()


R_SKY = (-145.0, -10.0, 35.0)


def release():
    """해방: 프로그에서 팁까지 한 번에 내리긋고 활을 오른쪽 위로 들어 올린다"""
    a = Anim("violin_release", 16)
    arm = bow_key(a, 0, Bow(3, FROG), R_REST, "r_rel", "easeInQuad")
    arm = bow_key(a, 2, Bow(3, MID), arm, "r_rel", "linear")
    arm = bow_key(a, 4, Bow(3, TIP), arm, "r_rel", "easeOutQuad")
    held_key(a, 8, R_SKY, "easeOutQuad", RAISED)
    held_key(a, 11, R_SKY, frame=RAISED)
    bow_key(a, 16, REST_BOW, arm=R_REST)
    a.key(0, "leftArm", L_REST).key(16, "leftArm", L_REST)
    head(a, 0)
    head(a, 4, (HEAD[0] + 6, HEAD[1], HEAD[2]), "easeOutQuad")
    head(a, 9, (-6.0, -4.0, 0.0), "easeOutQuad")
    head(a, 16)
    return a.write()


def note_string(n):
    return 0 if n < 62 else 1 if n < 69 else 2 if n < 76 else 3


def solo():
    """파가니니 카덴차 150틱 (violin_solo.ogg: 150bpm, 32분음표 = 1틱, 16분음표 = 2틱)."""
    a = Anim("violin_solo", 150)
    arm = bow_key(a, 0, REST_BOW, arm=R_REST)
    a.key(0, "leftArm", L_REST)
    head(a, 0)
    # 0~31: 두 옥타브 솟구치는 32분음표 런: 한 틱마다 아래활/위활, 현을 건너며 왼손이 넥을 타고 오른다
    scale = [62, 64, 66, 67, 69, 71, 73, 74]
    run = [scale[i % 8] + 12 * (i // 8) for i in range(24)] + [86, 88, 90, 91, 93, 91, 90, 88]
    for i, n in enumerate(run):
        s = note_string(n)
        z = MID + (1.6 if i % 2 else -1.6)
        arm = bow_key(a, i + 1, Bow(s, z), arm, "r_run", "linear")
        if i % 4 == 0:
            a.key(i + 1, "leftArm", left(neck(L_Z - 0.6 + 1.2 * min(1.0, i / 24)), L_REST, "l_run"), "linear")
    # 32~95: 현을 건너뛰는 아르페지오 (G-D-A-E-A-D-A-E), 반 마디 첫 박마다 몸·머리 악센트
    for ci in range(4):
        start = 32 + ci * 16
        for k in range(8):
            s = (0, 1, 2, 3, 2, 1, 2, 3)[k]
            z = MID + (2.2 if k % 2 else -2.2) + (3.0 if k == 0 else 0.0)
            arm = bow_key(a, start + k * 2, Bow(s, z), arm, "r_arp", "easeInOutQuad")
        a.key(start, "leftArm", left(neck(L_Z + (0.5 if ci % 2 else -0.4)), L_REST, "l_arp"))
        head(a, start, (HEAD[0] + 5, HEAD[1], HEAD[2]), "easeOutQuad")
        head(a, start + 6)
    # 96~119: 트릴 (왼손이 한 틱마다 떤다) + 활을 프로그에서 팁까지 천천히 (크레셴도)
    arm = bow_key(a, 96, Bow(2, FROG - 1), arm, "r_trill")
    arm = stroke(a, 96, 119, 2, FROG - 1, TIP + 1, arm, steps=6)
    for t in range(96, 120):
        la = left(neck(L_Z + (0.35 if t % 2 else -0.15)), L_REST, "l_trill")
        a.key(t, "leftArm", (la[0], la[1], la[2] + (6.0 if t % 2 else -6.0)), "linear")
    # 120~123: 위활로 프로그까지 되돌아와 → 124 최고음 E6 화음을 힘껏 내리긋고 → 활을 하늘로
    arm = bow_key(a, 123, Bow(3, FROG), arm, "r_fin", "easeInQuad")
    arm = bow_key(a, 126, Bow(3, MID), arm, "r_fin", "linear")
    arm = bow_key(a, 129, Bow(3, TIP), arm, "r_fin", "easeOutQuad")
    held_key(a, 136, R_SKY, "easeOutQuad", RAISED)
    held_key(a, 144, R_SKY, frame=RAISED)
    bow_key(a, 150, REST_BOW, arm=R_REST)
    a.key(120, "leftArm", L_REST).key(150, "leftArm", L_REST)
    for t, h in ((96, HEAD), (118, (HEAD[0] - 4, HEAD[1], HEAD[2])), (124, (HEAD[0] + 8, HEAD[1], HEAD[2])),
                 (136, (-12.0, -6.0, 0.0)), (144, (-12.0, -6.0, 0.0)), (150, HEAD)):
        head(a, t, h)
    return a.write()


# ---------------------------------------------------------------- 자세히 보기

ROSIN_AT = np.array([2.0, 8.05, -7.0])     # 송진을 든 곳 (배 앞, 바이올린 아래)
ROSIN_TOP = np.array([0.0, -0.55, 0.0])    # 송진 윗면 (몸 좌표: 설계 높이 1 × 0.46 + 털 두께)


def rosin_frame():
    """송진 모델 축 → 몸: 송진 윗면(+y)이 위(-Y)를 본다"""
    return np.diag([-1.0, -1.0, 1.0]) @ layout.preview.rot_matrix("y", 0)


def rosin_prop(arm):
    ra = layout.arm_matrix(*arm)
    fist = L_PIVOT + ra @ L_HAND
    z, y, x = Rotation.from_matrix(ra.T @ rosin_frame()).as_euler("ZYX", degrees=True)
    pos = ra.T @ (ROSIN_AT - fist)
    return (round(float(x), 2), round(float(y), 2), round(float(z), 2)), tuple(round(float(v), 3) for v in pos)


def rosin_bow(zc):
    """활 털을 송진 윗면에 대고 zc 자리: 활은 오른쪽 앞을 향해 수평 (털이 아래)"""
    yaw = math.radians(-20.0)
    zb = np.array([-math.cos(yaw), 0.0, math.sin(yaw)])          # 프로그 쪽 = 오른쪽 앞
    yb = np.array([0.0, -1.0, 0.0])
    frame = np.column_stack([np.cross(yb, zb), yb, zb])
    contact = ROSIN_AT + ROSIN_TOP
    return Bow.free(frame, contact + S * (frame @ (BOW_GRIP - np.array([8.0, HAIR, zc]))))


def inspect():
    """[I] 84틱 (violin_tune: 0.2~1.4초 송진 문지르기 4번, 1.8·2.1·2.4·2.7초 개방현 G·D·A·E, 3.0초 A 긋기)"""
    a = Anim("violin_inspect", 84)
    hold = solve(L_PIVOT, L_HAND, ROSIN_AT + np.array([0.0, 0.9, 0.0]), -6.0, None, "l_rosin")
    a.key(0, "leftArm", L_REST)
    a.key(4, "leftArm", hold, "easeOutQuad")
    a.key(28, "leftArm", hold)
    a.key(33, "leftArm", L_REST, "easeInOutSine")
    a.key(84, "leftArm", L_REST)
    rot, pos = rosin_prop(hold)
    for t in (0, 84):
        a.key(t, "leftProp", rot)
        for axis, v in zip(("x", "y", "z"), pos):
            a.moves.append({"tick": t, "easing": "linear", "leftProp": {axis: v}})
    arm = bow_key(a, 0, REST_BOW, arm=R_REST)
    arm = bow_key(a, 4, rosin_bow(MID + 4), arm, "r_rosin", "easeOutQuad")
    for i in range(4):     # 0.2초부터 0.3초(6틱)마다 한 번씩 (4번)
        t0 = 4 + i * 6
        z0, z1 = (MID + 4, MID - 4) if i % 2 == 0 else (MID - 4, MID + 4)
        for k in (0.5, 1.0):
            arm = bow_key(a, t0 + 6 * k, rosin_bow(z0 + (z1 - z0) * k), arm, "r_rosin", "linear")
    # 개방현 튕기기 (36·42·48·54틱): 손끝이 지판 끝 위 현을 하나씩
    ref = R_REST
    for i in range(4):
        t = 36 + i * 6
        p = vpoint(string_point(i, 3.0, 1.8))
        near = right(p + np.array([0.0, -0.8, 0.0]), ref, "r_tune_up")
        hit = right(p, near, "r_tune")
        ref = hit
        held_key(a, t - 2, near, "easeOutQuad")
        held_key(a, t, hit, "easeInQuad")
    held_key(a, 56, ref)
    held_key(a, 31, R_REST)
    # 60~76틱: A 현을 프로그 쪽부터 길게 (귀를 기울이며)
    arm = bow_key(a, 59, Bow(2, FROG - 2), R_REST, "r_tune_bow")
    stroke(a, 60, 76, 2, FROG - 2, TIP + 3, arm, steps=4, easing="easeInOutSine")
    bow_key(a, 84, REST_BOW, arm=R_REST)
    for t, h in ((0, HEAD), (6, (6.0, 10.0, -6.0)), (28, (6.0, 10.0, -6.0)), (36, (HEAD[0], HEAD[1] - 6, HEAD[2] - 6)),
                 (60, (HEAD[0] + 2, HEAD[1] - 6, HEAD[2] - 8)), (78, HEAD), (84, HEAD)):
        head(a, t, h)
    return a.write()


# ---------------------------------------------------------------- 미리보기 + 점검

def bow_points_body(arm, rot, pos, pts):
    ra = layout.arm_matrix(*arm)
    fist = R_PIVOT + ra @ R_HAND
    rl = Rotation.from_euler("ZYX", [rot[2], rot[1], rot[0]], degrees=True).as_matrix()
    return fist + (ra @ (np.asarray(pos) + (rl @ (S * (pts - BOW_GRIP)).T).T).T).T


def check():
    """키 자세마다: 팔(손 빼고)이 바이올린을 뚫는지, 활이 머리·몸통·왼팔을 뚫는지, 활 털이 현에 닿는지"""
    import json
    import os
    w = PLACE.body(vf.violin_points())
    rb = (np.array([-3.0, -2.0, -2.0]), np.array([1.0, 7.0, 2.0]))
    lb = (np.array([-1.0, -2.0, -2.0]), np.array([3.0, 7.0, 2.0]))
    bp = []
    for e in gv.build_bow():
        f, t = np.array(e["from"]), np.array(e["to"])
        for i in range(8):
            bp.append([f[0] if i & 1 else t[0], f[1] if i & 2 else t[1], f[2] if i & 4 else t[2]])
    bp = np.array(bp)
    import audit_anims as aa
    out = []
    for name in sorted(os.listdir(aa.DIR)):
        if not name.startswith("violin_"):
            continue
        em, tr = aa.load(name)
        for t in range(em["endTick"] + 1):
            r = aa.pose(tr, "rightArm", t)
            l = aa.pose(tr, "leftArm", t)
            hd = aa.pose(tr, "head", t)
            hm = vf.head_matrix(hd[1], hd[2], hd[0])
            rot = aa.pose(tr, "rightProp", t)
            pos = tuple(aa.value(tr[("rightProp", k)], t) for k in ("x", "y", "z"))
            bw = bow_points_body(r, rot, pos, bp)
            worst = {
                "R팔-바이올린": vf.arm_hits(w, R_PIVOT, rb, r).max(),
                "L팔-바이올린": vf.arm_hits(w, L_PIVOT, lb, l).max(),
                "바이올린-머리": vf.depth_inside(w, vf.HEAD, hm, np.zeros(3)).max(),
                "활-머리": vf.depth_inside(bw, vf.HEAD, hm, np.zeros(3)).max(),
                "활-몸통": vf.depth_inside(bw, vf.TORSO).max(),
                "활-왼팔": vf.arm_hits(bw, L_PIVOT, lb, l).max(),
            }
            for k, v in worst.items():
                if v > 0.35:
                    out.append((name, t, k, round(float(v), 2)))
    return out


def render(path):
    from PIL import Image
    import os
    import preview
    tex = Image.open(os.path.join(gv.ROOT, "textures", "item", "violin.png")).convert("RGBA")
    vq = preview.element_quads(gv.build_violin(), tex, lambda c: PLACE.body(c))
    bow_els = gv.build_bow()

    def scene(r, l, bow=None, hd=HEAD, rosin=None):
        q = list(vq)
        skin, shirt, pants = (198, 150, 120), (40, 120, 150), (52, 52, 120)
        hm = vf.head_matrix(hd[1], hd[2], hd[0])
        q += preview.box_quads([-4, -8, -4], [4, 0, 4], skin, lambda c: (hm @ c.T).T)
        q += preview.box_quads([-4, 0, -2], [4, 12, 2], shirt)
        q += preview.box_quads([-4, 12, -2], [0, 24, 2], pants)
        q += preview.box_quads([0, 12, -2], [4, 24, 2], pants)
        for pivot, x0, x1, ang in ((R_PIVOT, -3, 1, r), (L_PIVOT, -1, 3, l)):
            m = layout.arm_matrix(*ang)
            q += preview.box_quads([x0, -2, -2], [x1, 7, 2], shirt, lambda c, m=m, p=pivot: (m @ c.T).T + p)
            q += preview.box_quads([x0, 7, -2], [x1, 10, 2], skin, lambda c, m=m, p=pivot: (m @ c.T).T + p)
        if bow is not None:
            rot, pos = prop(r, bow)
            q += preview.element_quads(bow_els, tex, lambda c: bow_points_body(r, rot, pos, c))
        if rosin is not None:
            q += preview.element_quads(gv.build_rosin(), tex,
                                       lambda c: ROSIN_AT + (rosin_frame() @ (S * (c - np.array([8.0, 7.5, 8.0]))).T).T)
        return q
    flip = np.diag([1.0, -1.0, -1.0])
    views = [preview.rot_matrix("x", 15) @ preview.rot_matrix("y", 25) @ flip,
             preview.rot_matrix("x", 10) @ preview.rot_matrix("y", -50) @ flip,
             preview.rot_matrix("x", 60) @ preview.rot_matrix("y", 0) @ flip]
    frog = Bow(2, FROG - 2)
    tip = Bow(2, TIP + 2)
    scenes = [scene(R_REST, L_REST, REST_BOW), scene(right(frog.grip, R_REST), L_REST, frog),
              scene(right(tip.grip, R_REST), L_REST, tip),
              scene(right(rosin_bow(MID).grip, R_REST), solve(L_PIVOT, L_HAND, ROSIN_AT + np.array([0, 0.9, 0]), -6.0),
                    rosin_bow(MID), (6.0, 10.0, -6.0), rosin=True)]
    size = 300
    out = Image.new("RGB", (size * len(scenes), size * len(views)))
    for i, sc in enumerate(scenes):
        for j, v in enumerate(views):
            out.paste(preview.render(sc, v, size=(size, size), scale=13, center=(1, 1, -5)), (i * size, j * size))
    out.save(path)


def main():
    fns = [idle, pizz, legato, release, solo, inspect] + [lambda i=i: spiccato(i) for i in range(4)]
    for fn in fns:
        d = fn()
        print(d["name"], len(d["emote"]["moves"]))
    worst = sorted(MISSES.items(), key=lambda kv: -kv[1])[:8]
    print("worst misses (px):", [(k, round(v, 2)) for k, v in worst])
    print("R_REST", R_REST, "L_REST", L_REST, "REST_PROP", REST_PROP)
    z, y, x = Rotation.from_matrix(PLACE.f).as_euler("ZYX", degrees=True)
    print("PLACE euler x,y,z", round(x, 3), round(y, 3), round(z, 3), "T", PLACE_T, "S", S,
          "anchor(shifted)", (8.0, 1.3, gv.TAIL_Z + gv.VIOLIN_DZ))
    print("ROSIN rest prop", rosin_prop(solve(L_PIVOT, L_HAND, ROSIN_AT + np.array([0, 0.9, 0]), -6.0)))
    hits = check()
    print("hits", len(hits), hits[:25])
    if len(sys.argv) > 1:
        render(sys.argv[1])


if __name__ == "__main__":
    main()
