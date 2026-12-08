"""스테이지 신디사이저의 playerAnimator 3인칭 모션 (player_animations/synth_*.json).

몸 좌표 (픽셀): +X 플레이어 왼쪽, +Y 아래, -Z 앞, 목 = (0,0,0), 서 있으면 바닥 y = 24.
- 들고 다닐 때: 왼손이 미니 건반을 가슴 앞에 받쳐 들고, 오른손 손끝이 건반·패드를 누른다.
  미니 건반이 손에 붙는 모양은 "leftProp" 부분(회전 pitch/yaw/roll + 위치 x/y/z)에 담아 Java(SynthProps)가 그대로 그린다.
- 펼쳤을 때: X 스탠드 위 61건반 앞에 서서(다리 곧게) 두 손 손끝으로 건반을 친다.
팔은 굽지 않으므로 손끝(팔 끝)이 어깨에서 약 10픽셀인 곳에만 닿는다: 건반은 그 높이·거리에 놓았다 (gen_synth.py).
"""
import math
import sys

import numpy as np
from scipy.optimize import minimize
from scipy.spatial.transform import Rotation

import gen_drum_anims as gda
import gen_synth as gs
import layout
from gen_drum_anims import Anim

R_PIVOT, L_PIVOT = layout.R_PIVOT, layout.L_PIVOT
R_HAND, L_HAND = layout.R_HAND, layout.L_HAND
R_TIP = np.array([-1.0, 10.1, -0.6])     # 오른손 검지 끝
L_TIP = np.array([1.0, 10.1, -0.6])
FLOOR_Y = 24.0
MISSES = {}


def body_of(m):
    return np.array([8.0 - m[0], FLOOR_Y - m[1], m[2] - gs.STAND_Z])


def solve(pivot, offset, target, roll, ref=None, name=None):
    target = np.asarray(target, float)

    def err(v):
        h = layout.hand(pivot, offset, (v[0], v[1], roll))
        e = float(np.sum((h - target) ** 2))
        if ref is not None:
            e += 0.0006 * ((v[0] - ref[0]) ** 2 + (v[1] - ref[1]) ** 2)
        return e
    best = None
    starts = [(-50, 0), (-70, 25), (-70, -25), (-40, 40), (-40, -40), (-90, 0)]
    if ref is not None:
        starts.insert(0, (ref[0], ref[1]))
    for s in starts:
        r = minimize(err, s, method="Nelder-Mead", options={"xatol": 1e-3, "fatol": 1e-7, "maxiter": 3000})
        if best is None or r.fun < best.fun:
            best = r
    pose = (round(float(best.x[0]), 1), round(float(best.x[1]), 1), roll)
    MISSES[name or str(np.round(target, 1))] = float(np.linalg.norm(layout.hand(pivot, offset, pose) - target))
    return pose


def right(target, ref=None, name=None, roll=4.0):
    return solve(R_PIVOT, R_TIP, target, roll, ref, name)


def left(target, ref=None, name=None, roll=-4.0):
    return solve(L_PIVOT, L_TIP, target, roll, ref, name)


# ---------------------------------------------------------------- 펼친 건반 (몸 좌표)

WHITE_W = (gs.KEY_X1 - gs.KEY_X0) / 36
KEY_Y = FLOOR_Y - gs.KEY_TOP          # 건반 윗면 (몸 y)
PLAY_Z = gs.KEY_FRONT - 1.3 - gs.STAND_Z


def key_x(midi):
    """61건반(C2=36 부터)에서 그 음 흰 건반 가운데의 몸 x (검은 건반이면 옆 흰 건반 사이)"""
    octave, pc = divmod(midi - 36, 12)
    whites = [0, 2, 4, 5, 7, 9, 11]
    if pc in whites:
        w = octave * 7 + whites.index(pc) + 0.5
    else:
        w = octave * 7 + whites.index(pc - 1) + 1.0
    return 8.0 - (gs.KEY_X0 + w * WHITE_W)


REACH = float(np.linalg.norm(R_TIP))


def key(midi, down=0.0, z=0.0, hand=None):
    """그 건반 위 손끝 자리 (down: 누른 깊이, 0 이면 0.6 위에 띄움).
    팔이 굽지 않아 손끝은 어깨에서 REACH 거리에만 닿으므로, 건반 위에서 그 거리가 되는 앞뒤 자리를 고른다 (1.6.2:
    예전에는 늘 건반 앞쪽을 눌러 가운데 건반에서 손이 건반 속으로 파고들었다)."""
    x = key_x(midi)
    y = KEY_Y - 0.6 + down
    if hand is None:
        hand = "r" if x < 0.5 else "l"
    sx = -5.0 if hand == "r" else 5.0
    flat = REACH ** 2 - (x - sx) ** 2 - (y - 2.0) ** 2
    zz = -math.sqrt(flat) if flat > 0 else PLAY_Z
    zz = min(-4.8, max(gs.KEY_FRONT - gs.KEY_LEN - gs.STAND_Z + 0.5, zz))
    return np.array([x, y, zz + z])


def rkey(midi, down=0.0, z=0.0):
    return key(midi, down, z, "r")


def lkey(midi, down=0.0, z=0.0):
    return key(midi, down, z, "l")


def press_r(midi, ref=None, z=0.0):
    up = right(rkey(midi, 0.0, z) + np.array([0, -1.6, 0.4]), ref, "r_up_%d" % midi)
    down = right(rkey(midi, 0.75, z), up, "r_%d" % midi)
    return up, down


def press_l(midi, ref=None, z=0.0):
    up = left(lkey(midi, 0.0, z) + np.array([0, -1.6, 0.4]), ref, "l_up_%d" % midi)
    down = left(lkey(midi, 0.75, z), up, "l_%d" % midi)
    return up, down


R_REST = right(rkey(67) + np.array([0, -1.0, 0.2]), name="r_rest")         # G4 위
L_REST = left(lkey(52) + np.array([0, -1.0, 0.2]), name="l_rest")          # E3 위
LEGS = (0.0, 0.0, 0.0)
R_LEG = (0.0, 0.0, 2.0)
L_LEG = (0.0, 0.0, -2.0)


def stand_legs(a, t):
    a.key(t, "rightLeg", R_LEG).key(t, "leftLeg", L_LEG)


# ---------------------------------------------------------------- 미니 건반 (들고 다닐 때)

MINI_TILT = -22.0         # 뒤쪽이 들리도록 (윗면이 연주자를 본다)
MINI_G = np.array([3.4, 7.2, -8.9])        # 왼손이 받치는 곳 (미니 왼쪽 가장자리 가운데 아래)


def mini_frame(tilt=MINI_TILT):
    """미니 설계 좌표 축 → 몸 좌표 축: 오른쪽(+x) → 몸 -x, 위(+y) → 몸 -y, 앞(+z) → 몸 +z, 그리고 x 축으로 기울임"""
    return layout.preview.rot_matrix("x", tilt) @ np.diag([-1.0, -1.0, 1.0])


def mini_point(p, g=MINI_G, tilt=MINI_TILT):
    return g + mini_frame(tilt) @ ((np.asarray(p, float) - np.array(gs.MINI_GRIP)) * gs.MINI_SCALE)


def prop(arm, g=MINI_G, tilt=MINI_TILT):
    """왼팔 자세 arm 일 때 미니 건반을 g 에 놓는 leftProp (회전 pitch/yaw/roll 도, 위치 x/y/z 픽셀)"""
    ra = layout.arm_matrix(*arm)
    fist = L_PIVOT + ra @ L_HAND
    local = ra.T @ mini_frame(tilt)
    z, y, x = Rotation.from_matrix(local).as_euler("ZYX", degrees=True)
    pos = ra.T @ (g - fist)
    return (round(float(x), 2), round(float(y), 2), round(float(z), 2)), tuple(round(float(v), 3) for v in pos)


def hold(g=MINI_G):
    """왼손 주먹이 g 에 가장 가깝게"""
    return solve(L_PIVOT, L_HAND, g, -8.0, None, "l_hold")


L_HOLD = hold()
MINI_KEY = lambda i: mini_point((9.2 + (i + 0.5) * (20.4 / 15), 3.0, 13.0))   # noqa: E731  미니 흰 건반 i (0~14)
MINI_PAD = lambda i: mini_point((17.0 + (i % 4) * 3.6, 2.8, 2.6 + (i // 4) * 3.8))   # noqa: E731
MINI_KNOB = lambda i: mini_point((1.9 + i * 2.2, 3.2, 2.6))   # noqa: E731
LIFT = np.array([0.0, -1.2, 0.3])


def key_prop(a, t, arm, g=MINI_G, tilt=MINI_TILT, easing="easeInOutSine"):
    rot, pos = prop(arm, g, tilt)
    a.key(t, "leftArm", arm, easing)
    a.key(t, "leftProp", rot, easing)
    for axis, v in zip(("x", "y", "z"), pos):
        a.moves.append({"tick": int(t), "easing": easing, "leftProp": {axis: v}})


R_MINI_REST = right(MINI_KEY(7) + LIFT * 1.5, name="r_mini_rest")


def carry():
    a = Anim("synth_carry", 40, loop=True)
    for t, bob in ((0, 0.0), (10, 0.6), (20, 0.0), (30, 0.6), (40, 0.0)):
        g = MINI_G + np.array([0, bob, 0])
        arm = hold(g)
        key_prop(a, t, arm, g)
        a.key(t, "rightArm", right(MINI_KEY(7) + LIFT * 1.5 + np.array([0, bob, 0]), R_MINI_REST, "r_mini_bob"))
    return a.write()


def press():
    """미니 건반 한 음: 검지로 '톡'"""
    a = Anim("synth_press", 6)
    key_prop(a, 0, L_HOLD)
    key_prop(a, 6, L_HOLD)
    up = right(MINI_KEY(8) + LIFT, R_MINI_REST, "r_mini_up")
    down = right(MINI_KEY(8) + np.array([0, 0.3, 0]), up, "r_mini_down")
    a.key(0, "rightArm", R_MINI_REST).key(1, "rightArm", up, "easeOutQuad").key(2, "rightArm", down, "easeInQuad")
    a.key(4, "rightArm", up, "easeOutQuad").key(6, "rightArm", R_MINI_REST)
    return a.write()


def inspect():
    """[I] 미니 건반을 눈앞으로 들어 올려 → 노브 넷을 차례로 돌리고 → 8패드를 리듬에 맞춰 두드린다 (synth_check 는 8틱에 시작)."""
    a = Anim("synth_inspect", 80)
    g_up = MINI_G + np.array([-0.6, -2.2, 0.8])
    tilt_up = -42.0
    arm_up = hold(g_up)
    key_prop(a, 0, L_HOLD)
    key_prop(a, 7, arm_up, g_up, tilt_up)
    key_prop(a, 60, arm_up, g_up, tilt_up)
    key_prop(a, 72, L_HOLD)
    key_prop(a, 80, L_HOLD)
    knob = lambda i: mini_point((1.9 + i * 2.2, 3.4, 2.6), g_up, tilt_up)   # noqa: E731
    pad = lambda i: mini_point((17.0 + (i % 4) * 3.6, 2.9, 2.6 + (i // 4) * 3.8), g_up, tilt_up)   # noqa: E731
    a.key(0, "rightArm", R_MINI_REST)
    ref = R_MINI_REST
    # 8~28틱: 노브 넷 (돌리는 손목: roll 을 흔든다)
    for i in range(4):
        t = 9 + i * 5
        p = right(knob(i), ref, "r_knob")
        ref = p
        a.key(t, "rightArm", (p[0], p[1], p[2] - 12.0))
        a.key(t + 3, "rightArm", (p[0], p[1], p[2] + 14.0))
    # 29~46틱: 8패드 '톡톡톡톡 톡톡톡 톡' (synth_check: 8 + 21 + i*2 틱)
    order = (0, 1, 2, 3, 7, 6, 5, 4)
    for i, pi in enumerate(order):
        t = 29 + i * 2 + (1 if i == 7 else 0)
        down = right(pad(pi) + np.array([0, 0.3, 0]), ref, "r_pad")
        up = (down[0] - 6.0, down[1], down[2])
        ref = down
        a.key(t - 1, "rightArm", up, "easeOutQuad")
        a.key(t, "rightArm", down, "easeInQuad")
    a.key(50, "rightArm", up)
    a.key(72, "rightArm", R_MINI_REST)
    a.key(80, "rightArm", R_MINI_REST)
    for t, h in ((0, (0, 0, 0)), (7, (24, 0, 0)), (60, (24, 0, 0)), (72, (0, 0, 0)), (80, (0, 0, 0))):
        a.key(t, "head", h)
    return a.write()


# ---------------------------------------------------------------- 펼친 건반

def stand():
    a = Anim("synth_stand", 40, loop=True)
    for t, bob in ((0, 0.0), (10, 1.0), (20, 0.0), (30, 1.0), (40, 0.0)):
        a.key(t, "rightArm", (R_REST[0] - bob, R_REST[1], R_REST[2]))
        a.key(t, "leftArm", (L_REST[0] - bob, L_REST[1], L_REST[2]))
        a.key(t, "body", (3.0 + bob, 0.0, 0.0))
        a.key(t, "head", (14.0 + bob * 4, 0.0, 0.0))
        stand_legs(a, t)
    return a.write()


LEAD_NOTES = (69, 72, 76, 81)


def lead(i):
    """스타카토 리프 i번째: 오른손이 A4→C5→E5→A5, 4번째는 왼손도 한 옥타브 아래 A3 을 함께"""
    a = Anim("synth_lead_%d" % (i + 1), 8)
    up, down = press_r(LEAD_NOTES[i], R_REST)
    a.key(0, "rightArm", R_REST).key(1, "rightArm", up, "easeOutQuad").key(2, "rightArm", down, "easeInQuad")
    a.key(5, "rightArm", up, "easeOutQuad").key(8, "rightArm", R_REST)
    if i == 3:
        lu, ld = press_l(57, L_REST)
        a.key(0, "leftArm", L_REST).key(1, "leftArm", lu, "easeOutQuad").key(2, "leftArm", ld, "easeInQuad")
        a.key(5, "leftArm", lu, "easeOutQuad").key(8, "leftArm", L_REST)
        a.key(0, "body", (3, 0, 0)).key(2, "body", (7, 0, 0)).key(8, "body", (3, 0, 0))
    else:
        a.key(0, "leftArm", L_REST).key(8, "leftArm", L_REST)
    stand_legs(a, 0)
    stand_legs(a, 8)
    return a.write()


CHORD_L = 52   # 왼손 화음 자리 (E3 근처)
CHORD_R = 67   # 오른손 화음 자리 (G4 근처)


def stab():
    """우클릭 탭 코드 스탭: 두 손을 들었다가 화음을 한꺼번에 내리친다."""
    a = Anim("synth_stab", 12)
    rl_up = right(rkey(CHORD_R) + np.array([0, -3.0, 0.8]), R_REST, "r_stab_up")
    ll_up = left(lkey(CHORD_L) + np.array([0, -3.0, 0.8]), L_REST, "l_stab_up")
    rd = right(rkey(CHORD_R, 0.8), rl_up, "r_stab")
    ld = left(lkey(CHORD_L, 0.8), ll_up, "l_stab")
    a.key(0, "rightArm", R_REST).key(3, "rightArm", rl_up, "easeOutQuad").key(5, "rightArm", rd, "easeInQuad")
    a.key(9, "rightArm", rl_up, "easeOutQuad").key(12, "rightArm", R_REST)
    a.key(0, "leftArm", L_REST).key(3, "leftArm", ll_up, "easeOutQuad").key(5, "leftArm", ld, "easeInQuad")
    a.key(9, "leftArm", ll_up, "easeOutQuad").key(12, "leftArm", L_REST)
    a.key(0, "body", (3, 0, 0)).key(3, "body", (-2, 0, 0)).key(5, "body", (9, 0, 0)).key(12, "body", (3, 0, 0))
    stand_legs(a, 0)
    stand_legs(a, 12)
    return a.write()


def gliss():
    """우클릭 홀드: 오른손 손끝으로 건반을 왼쪽에서 오른쪽으로 훑어 올린다 (0.5초마다)"""
    a = Anim("synth_gliss", 10, loop=True)
    xs = (60, 65, 71, 76, 81, 86)
    ref = R_REST
    first = None
    for k, n in enumerate(xs):
        p = right(rkey(n, 0.2), ref, "r_gliss")
        ref = p
        first = first or p
        a.key(round(k * 7 / 5), "rightArm", (p[0], p[1], p[2] + 12.0), "linear")
    a.key(10, "rightArm", (first[0], first[1], first[2] + 12.0), "easeInOutSine")   # 3틱 동안 돌아온다
    a.key(0, "leftArm", left(lkey(45, 0.8), L_REST, "l_gliss")).key(10, "leftArm", left(lkey(45, 0.8), L_REST, "l_gliss"))
    a.key(0, "body", (5, -6, 0)).key(5, "body", (5, 6, 0)).key(10, "body", (5, -6, 0))
    stand_legs(a, 0)
    stand_legs(a, 10)
    return a.write()


R_SKY = (-168.0, -10.0, -15.0)
L_SKY = (-168.0, 10.0, 15.0)


def drop():
    """우클릭 떼기: 두 손을 머리 위로 → 건반 양 끝을 크게 내리친다."""
    a = Anim("synth_drop", 16)
    rd = right(rkey(77, 0.8), R_REST, "r_drop")
    ld = left(lkey(43, 0.8), L_REST, "l_drop")
    a.key(0, "rightArm", R_REST).key(4, "rightArm", R_SKY, "easeOutQuad").key(7, "rightArm", rd, "easeInQuad")
    a.key(12, "rightArm", rd).key(16, "rightArm", R_REST)
    a.key(0, "leftArm", L_REST).key(4, "leftArm", L_SKY, "easeOutQuad").key(7, "leftArm", ld, "easeInQuad")
    a.key(12, "leftArm", ld).key(16, "leftArm", L_REST)
    a.key(0, "body", (3, 0, 0)).key(4, "body", (-6, 0, 0)).key(7, "body", (12, 0, 0)).key(16, "body", (3, 0, 0))
    a.key(0, "head", (14, 0, 0)).key(4, "head", (-20, 0, 0)).key(7, "head", (24, 0, 0)).key(16, "head", (14, 0, 0))
    stand_legs(a, 0)
    stand_legs(a, 16)
    return a.write()


def vis(n):
    """오른손 아르페지오가 건반 끝에서 끝으로 휙휙 튀지 않게, 보이는 손 자리는 한 옥타브 반 안으로 접는다"""
    return 64 + (n - 64) % 14


def solo():
    """오버드라이브 신스 피날레 150틱 (synth_solo.ogg: 150bpm, 16분음표 = 2틱)."""
    a = Anim("synth_solo", 150)
    stand_legs(a, 0)
    a.key(0, "rightArm", R_REST).key(0, "leftArm", L_REST)
    # 0~31: 솟아오르는 아르페지오 (오른손이 낮은 음에서 높은 음으로), 왼손은 Am 을 누른 채
    arp = [57, 60, 64, 69, 72, 76, 81, 84]
    ref = R_REST
    for i in range(16):
        n = arp[i % 8] + (12 if i >= 8 else 0) - (12 if i < 4 else 0)
        p = right(rkey(vis(n), 0.7), ref, "r_arp")
        ref = p
        a.key(i * 2, "rightArm", p, "easeInQuad")
        a.key(i * 2 + 1, "rightArm", (p[0] - 6.0, p[1], p[2]), "easeOutQuad")
    la = left(lkey(45, 0.8), L_REST, "l_am")
    a.key(1, "leftArm", la)
    # 32~95: 반 마디마다 왼손 화음 스탭 + 오른손 16분음표 아르페지오
    chords = [(57, 60, 64), (53, 57, 60), (48, 55, 60), (55, 59, 62)]
    for ci, ch in enumerate(chords):
        start = 32 + ci * 16
        lu = left(lkey(ch[0] - 12) + np.array([0, -2.5, 0.6]), la, "l_ch_up")
        ld = left(lkey(ch[0] - 12, 0.8), lu, "l_ch")
        a.key(start - 2, "leftArm", lu, "easeOutQuad").key(start, "leftArm", ld, "easeInQuad")
        notes = [ch[0] + 12, ch[1] + 12, ch[2] + 12, ch[0] + 24]
        for k in range(8):
            n = notes[[0, 1, 2, 3, 2, 1, 2, 3][k]]
            p = right(rkey(vis(n), 0.7), ref, "r_arp2")
            ref = p
            t = start + k * 2
            a.key(t, "rightArm", p, "easeInQuad")
            a.key(t + 1, "rightArm", (p[0] - 6.0, p[1], p[2]), "easeOutQuad")
        a.key(start, "body", (7, 0, 0), "easeInQuad").key(start + 4, "body", (3, 0, 0))
    # 96~119: 라이저: 오른손 글리산도를 점점 빠르게, 왼손은 낮은 A 를 누른 채
    lo = left(lkey(45, 0.8), la, "l_low")
    a.key(96, "leftArm", lo)
    t = 96
    sweep = (60, 67, 74, 81, 88)
    step = 3
    while t < 119:
        for n in sweep:
            if t >= 119:
                break
            p = right(rkey(n, 0.2), ref, "r_rise")
            ref = p
            a.key(t, "rightArm", (p[0], p[1], p[2] + 12.0), "linear")
            t += step
        step = 2 if t > 106 else step
    # 121 들어 올림 → 124 드롭 (양 끝을 내리친다) → 오른손을 하늘로
    a.key(121, "rightArm", R_SKY, "easeOutQuad").key(121, "leftArm", L_SKY, "easeOutQuad")
    rd = right(rkey(77, 0.8), R_REST, "r_drop")
    ld = left(lkey(43, 0.8), L_REST, "l_drop")
    a.key(124, "rightArm", rd, "easeInQuad").key(124, "leftArm", ld, "easeInQuad")
    a.key(132, "rightArm", rd).key(138, "rightArm", R_SKY, "easeOutQuad").key(144, "rightArm", R_SKY)
    a.key(144, "leftArm", ld)
    a.key(150, "rightArm", R_REST).key(150, "leftArm", L_REST)
    for tt, b in ((0, 3), (96, 5), (119, 0), (121, -6), (124, 12), (134, 4), (150, 3)):
        a.key(tt, "body", (b, 0, 0))
    for tt, h in ((0, 14), (96, 10), (118, -6), (121, -22), (124, 24), (138, -20), (150, 14)):
        a.key(tt, "head", (h, 0, 0))
    stand_legs(a, 150)
    return a.write()


# ---------------------------------------------------------------- 미리보기

def render(path):
    from PIL import Image
    import preview
    tex = Image.open(gs.os.path.join(gs.ROOT, "textures", "item", "synth.png")).convert("RGBA")
    stage = preview.element_quads(gs.build_stage(), tex, lambda c: np.array([8.0 - c[:, 0], FLOOR_Y - c[:, 1],
                                                                              c[:, 2] - gs.STAND_Z]).T)

    def mini_quads(arm, g=MINI_G, tilt=MINI_TILT):
        return preview.element_quads(gs.build_mini(), tex, lambda c: np.array([mini_point(p, g, tilt) for p in c]))

    def player(r, l, standing=True):
        q = []
        skin, shirt, pants = (198, 150, 120), (40, 120, 150), (52, 52, 120)
        q += preview.box_quads([-4, -8, -4], [4, 0, 4], skin)
        q += preview.box_quads([-4, 0, -2], [4, 12, 2], shirt)
        q += preview.box_quads([-4, 12, -2], [0, 24, 2], pants)
        q += preview.box_quads([0, 12, -2], [4, 24, 2], pants)
        for pivot, x0, x1, ang in ((R_PIVOT, -3, 1, r), (L_PIVOT, -1, 3, l)):
            m = layout.arm_matrix(*ang)
            q += preview.box_quads([x0, -2, -2], [x1, 7, 2], shirt, lambda c, m=m, p=pivot: (m @ c.T).T + p)
            q += preview.box_quads([x0, 7, -2], [x1, 10, 2], skin, lambda c, m=m, p=pivot: (m @ c.T).T + p)
        return q
    flip = np.diag([1.0, -1.0, -1.0])
    va = preview.rot_matrix("x", 30) @ preview.rot_matrix("y", 210) @ flip
    vb = preview.rot_matrix("x", 15) @ preview.rot_matrix("y", 70) @ flip
    up, down = press_r(72, R_REST)
    scenes = [stage + player(R_REST, L_REST), stage + player(down, press_l(57, L_REST)[1]),
              mini_quads(L_HOLD) + player(right(MINI_KEY(8) + np.array([0, 0.3, 0]), R_MINI_REST), L_HOLD)]
    tiles = []
    for sc in scenes:
        for v in (va, vb):
            tiles.append(preview.render(sc, v, size=(340, 340), scale=8, center=(0, 8, -6)))
    out = Image.new("RGB", (340 * 3, 340 * 2))
    for i, t in enumerate(tiles):
        out.paste(t, ((i // 2) * 340, (i % 2) * 340))
    out.save(path)


def main():
    for fn in (carry, press, inspect, stand, lambda: lead(0), lambda: lead(1), lambda: lead(2), lambda: lead(3),
               stab, gliss, drop, solo):
        d = fn()
        print(d["name"], len(d["emote"]["moves"]))
    worst = sorted(MISSES.items(), key=lambda kv: -kv[1])[:10]
    print("worst misses (px):", [(k, round(v, 2)) for k, v in worst])
    print("L_HOLD", L_HOLD, "prop", prop(L_HOLD), "R_REST", R_REST, "L_REST", L_REST)
    if len(sys.argv) > 1:
        render(sys.argv[1])


if __name__ == "__main__":
    main()
