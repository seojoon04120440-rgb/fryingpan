"""DJ 컨트롤러 & 런치패드의 playerAnimator 3인칭 모션 (player_animations/dj_*.json).

몸 좌표 (픽셀): +X 플레이어 왼쪽, +Y 아래, -Z 앞, 목 = (0,0,0), 서 있으면 바닥 y = 24.
- 들고 다닐 때: 왼손이 8x8 런치패드를 가슴 앞에 받쳐 들고 ("leftProp" 회전 + 위치), 오른손 손끝이 패드를 두드린다.
- 펼쳤을 때: 스탠드 위 듀얼 조그 DJ 컨트롤러 앞에 서서, 두 손으로 조그 휠 스크래치·크로스페이더·패드·필터 노브.
팔은 굽지 않으므로 손끝(팔 끝)이 어깨에서 약 10픽셀인 곳에만 닿는다 (gen_synth_anims 의 solve 를 같이 쓴다).
"""
import math
import sys

import numpy as np
from scipy.spatial.transform import Rotation

import gen_dj as gd
import gen_synth_anims as gsa
import layout
from gen_drum_anims import Anim

L_PIVOT = layout.L_PIVOT
L_HAND = layout.L_HAND
right, left, solve, MISSES = gsa.right, gsa.left, gsa.solve, gsa.MISSES
stand_legs = gsa.stand_legs
MISSES.clear()     # gen_synth_anims 를 읽으며 쌓인 신스 값은 버린다


def body_of(m):
    return np.array([8.0 - m[0], 24.0 - m[1], m[2] - gd.STAND_Z])


# ---------------------------------------------------------------- 덱 위의 점 (몸 좌표)

TOP = gd.DECK_TOP


def jog(side, angle=0.0, lift=0.0, r=0.78):
    """조그 휠 side (0 = 왼쪽 덱 = 몸 +X 쪽, 1 = 오른쪽 덱) 위: angle 도 (0 = 연주자 쪽 가장자리)"""
    cx, cz = gd.JOGS[side]
    a = math.radians(angle)
    R = gd.PLATTER_R * r
    return body_of((cx + R * math.sin(a), TOP + 0.95 + lift, cz + R * math.cos(a)))


def deck_pad(side, i, lift=0.0):
    """덱 side 의 퍼포먼스 패드 i (0~7: 앞줄 4 + 뒷줄 4)"""
    cx, cz = gd.JOGS[side]
    col, row = i % 4, i // 4
    return body_of((cx - 2.5 + col * 1.3 + 0.55, TOP + 0.4 + lift, gd.DECK_Z1 - 2.0 + (1 - row) * 0.9 + 0.38))


def xfader(pos=0.0, lift=0.0):
    return body_of((8.0 + pos, TOP + 0.75 + lift, 7.85))


def filter_knob(side, lift=0.0):
    """필터 스윕은 채널 페이더 머리를 쥐고 쓸어 올리며 비튼다 (노브는 팔이 닿기에 조금 멀다)"""
    return body_of((gd.CH_X[side], TOP + 0.75 + lift, 6.0))


# 모델의 덱 0 은 x 가 작은 쪽 = 몸 +X... body x = 8 - model x: 모델 x 1.4 → 몸 6.6 (플레이어 왼쪽)
L_DECK, R_DECK = 0, 1
L_REST = left(jog(L_DECK, 0.0, 0.4), None, "l_rest")
R_REST = right(jog(R_DECK, 0.0, 0.4), None, "r_rest")
R_SKY = (-168.0, -10.0, -15.0)
L_SKY = (-168.0, 10.0, 15.0)


def nod(a, t, k=0.0, easing="easeInOutSine"):
    a.key(t, "head", (14.0 + 6.0 * k, 0.0, 0.0), easing)
    a.key(t, "body", (3.0 + 2.0 * k, 0.0, 0.0), easing)


# ---------------------------------------------------------------- 런치패드 (들고 다닐 때)

MINI_TILT = -22.0
MINI_G = np.array([3.4, 7.2, -8.9])


def mini_frame(tilt=MINI_TILT):
    return layout.preview.rot_matrix("x", tilt) @ np.diag([-1.0, -1.0, 1.0])


def mini_point(p, g=MINI_G, tilt=MINI_TILT):
    return g + mini_frame(tilt) @ ((np.asarray(p, float) - np.array(gd.PAD_GRIP)) * gd.PAD_SCALE)


def prop(arm, g=MINI_G, tilt=MINI_TILT):
    ra = layout.arm_matrix(*arm)
    fist = L_PIVOT + ra @ L_HAND
    z, y, x = Rotation.from_matrix(ra.T @ mini_frame(tilt)).as_euler("ZYX", degrees=True)
    pos = ra.T @ (g - fist)
    return (round(float(x), 2), round(float(y), 2), round(float(z), 2)), tuple(round(float(v), 3) for v in pos)


def hold(g=MINI_G):
    return solve(L_PIVOT, L_HAND, g, -8.0, None, "l_hold")


def lp_pad(row, col, g=MINI_G, tilt=MINI_TILT, lift=0.0):
    k = gd.PAD_K
    return mini_point(((3.6 + col * 3.1 + 1.35) * k, 2.75 * k + lift, (3.6 + row * 3.1 + 1.35) * k), g, tilt)


def key_prop(a, t, arm, g=MINI_G, tilt=MINI_TILT, easing="easeInOutSine"):
    rot, pos = prop(arm, g, tilt)
    a.key(t, "leftArm", arm, easing)
    a.key(t, "leftProp", rot, easing)
    for axis, v in zip(("x", "y", "z"), pos):
        a.moves.append({"tick": int(t), "easing": easing, "leftProp": {axis: v}})


L_HOLD = hold()
LIFT = np.array([0.0, -1.2, 0.3])
R_MINI_REST = right(lp_pad(4, 4) + LIFT * 1.5, None, "r_lp_rest")


def carry():
    a = Anim("dj_carry", 40, loop=True)
    for t, bob in ((0, 0.0), (10, 0.6), (20, 0.0), (30, 0.6), (40, 0.0)):
        g = MINI_G + np.array([0, bob, 0])
        key_prop(a, t, hold(g), g)
        a.key(t, "rightArm", right(lp_pad(4, 4) + LIFT * 1.5 + np.array([0, bob, 0]), R_MINI_REST, "r_lp_bob"))
    return a.write()


def tap():
    """런치패드 한 번 '톡' (오른손 검지)"""
    a = Anim("dj_tap", 6)
    key_prop(a, 0, L_HOLD)
    key_prop(a, 6, L_HOLD)
    up = right(lp_pad(3, 5) + LIFT, R_MINI_REST, "r_lp_up")
    down = right(lp_pad(3, 5) + np.array([0, 0.3, 0]), up, "r_lp_down")
    a.key(0, "rightArm", R_MINI_REST).key(1, "rightArm", up, "easeOutQuad").key(2, "rightArm", down, "easeInQuad")
    a.key(4, "rightArm", up, "easeOutQuad").key(6, "rightArm", R_MINI_REST)
    return a.write()


def inspect():
    """[I] 런치패드를 눈앞으로 들어 8x8 을 핑거 드러밍 (dj_inspect: 6틱부터 2틱마다 16타, 40틱 코드)"""
    a = Anim("dj_inspect", 80)
    g_up = MINI_G + np.array([-0.6, -2.2, 0.8])
    tilt_up = -42.0
    arm_up = hold(g_up)
    key_prop(a, 0, L_HOLD)
    key_prop(a, 5, arm_up, g_up, tilt_up)
    key_prop(a, 60, arm_up, g_up, tilt_up)
    key_prop(a, 72, L_HOLD)
    key_prop(a, 80, L_HOLD)
    a.key(0, "rightArm", R_MINI_REST)
    ref = R_MINI_REST
    cells = [(6, 1), (5, 2), (6, 3), (5, 2), (6, 1), (6, 1), (4, 4), (2, 6), (6, 1), (5, 2), (4, 4), (5, 2),
             (6, 1), (2, 6), (4, 4), (1, 7)]
    for i, (r, c) in enumerate(cells):
        t = 6 + i * 2
        down = right(lp_pad(r, c, g_up, tilt_up, 0.3), ref, "r_lp_drum")
        ref = down
        a.key(t - 1, "rightArm", (down[0] - 6.0, down[1], down[2]), "easeOutQuad")
        a.key(t, "rightArm", down, "easeInQuad")
    chord = right(lp_pad(3, 3, g_up, tilt_up, 0.3), ref, "r_lp_chord")
    a.key(38, "rightArm", (chord[0] - 10.0, chord[1], chord[2]), "easeOutQuad")
    a.key(40, "rightArm", chord, "easeInQuad")
    a.key(46, "rightArm", (chord[0] - 8.0, chord[1], chord[2]))
    a.key(72, "rightArm", R_MINI_REST)
    a.key(80, "rightArm", R_MINI_REST)
    for t, h in ((0, (0, 0, 0)), (5, (24, 0, 0)), (60, (24, 0, 0)), (72, (0, 0, 0)), (80, (0, 0, 0))):
        a.key(t, "head", h)
    return a.write()


# ---------------------------------------------------------------- 펼친 덱

def deck():
    a = Anim("dj_deck", 40, loop=True)
    for t in range(0, 41, 4):
        k = 1.0 if t % 8 == 4 else 0.0
        a.key(t, "rightArm", (R_REST[0] - k, R_REST[1], R_REST[2]))
        a.key(t, "leftArm", (L_REST[0] - k, L_REST[1], L_REST[2]))
        nod(a, t, k)
    stand_legs(a, 0)
    stand_legs(a, 40)
    return a.write()


def tap_pad(a, t, side, i, ref, arm="r", name="pad"):
    """패드 '탁': t-1 에 위로, t 에 누름"""
    fn = right if arm == "r" else left
    down = fn(deck_pad(side, i, 0.1), ref, name)
    a.key(t - 1, "rightArm" if arm == "r" else "leftArm", (down[0] - 7.0, down[1], down[2]), "easeOutQuad")
    a.key(t, "rightArm" if arm == "r" else "leftArm", down, "easeInQuad")
    return down


def pad(i):
    """덱 좌클릭 한 번: 1~3 은 오른손이 오른쪽 덱 패드, 4번째(루프 완성)는 두 손으로 양쪽 패드를 동시에"""
    a = Anim("dj_pad_%d" % (i + 1), 6)
    a.key(0, "rightArm", R_REST).key(0, "leftArm", L_REST)
    r = tap_pad(a, 2, R_DECK, (1, 2, 5, 1)[i], R_REST, "r", "r_pad")
    if i == 3:
        tap_pad(a, 2, L_DECK, 2, L_REST, "l", "l_pad")
        a.key(6, "leftArm", L_REST)
    a.key(4, "rightArm", (r[0] - 5.0, r[1], r[2]), "easeOutQuad").key(6, "rightArm", R_REST)
    nod(a, 0)
    nod(a, 2, 1.0 if i == 3 else 0.5, "easeOutQuad")
    nod(a, 6)
    stand_legs(a, 0)
    return a.write()


def scratch_keys(a, t0, ticks, ref_r, ref_l, step=2, swing=34.0):
    """t0 부터 ticks 동안 오른손이 오른쪽 조그 가장자리를 앞뒤로, 왼손이 크로스페이더를 끊는다"""
    r, l = ref_r, ref_l
    for k in range(ticks // step + 1):
        t = t0 + k * step
        r = right(jog(R_DECK, swing if k % 2 else -swing, 0.0), r, "r_scr")
        l = left(xfader(0.6 if k % 2 else -0.4, 0.0), l, "l_xf")
        a.key(t, "rightArm", r, "linear")
        a.key(t, "leftArm", l, "linear")
    return r, l


def scratch():
    """조그 스크래치 (우클릭 탭)"""
    a = Anim("dj_scratch", 13)
    a.key(0, "rightArm", R_REST).key(0, "leftArm", L_REST)
    scratch_keys(a, 2, 8, R_REST, L_REST)
    a.key(13, "rightArm", R_REST).key(13, "leftArm", L_REST)
    for t, k in ((0, 0.0), (3, 1.0), (7, 1.0), (13, 0.0)):
        nod(a, t, k)
    stand_legs(a, 0)
    return a.write()


R_PUMP_UP = (-165.0, -12.0, -12.0)
R_PUMP_DOWN = (-140.0, -14.0, -12.0)


def buildup():
    """빌드업 (우클릭 홀드 반복 40틱): 왼손은 필터 노브를 천천히 돌리고 오른손은 하늘로 주먹을 박자마다 펌핑"""
    a = Anim("dj_buildup", 40, loop=True)
    lk = left(filter_knob(L_DECK, 0.1), L_REST, "l_filter")
    for t in range(0, 41, 4):
        twist = 14.0 * math.sin(2 * math.pi * t / 40)
        a.key(t, "leftArm", (lk[0], lk[1], lk[2] + twist))
        a.key(t, "rightArm", R_PUMP_UP if t % 8 == 0 else R_PUMP_DOWN, "easeOutQuad" if t % 8 else "easeInQuad")
        nod(a, t, 1.0 if t % 8 == 4 else 0.0)
    stand_legs(a, 0)
    stand_legs(a, 40)
    return a.write()


def drop():
    """드롭 (우클릭을 떼는 순간): 두 손을 번쩍 → 양쪽 패드를 내리치고 → 다시 두 손을 하늘로"""
    a = Anim("dj_drop", 18)
    a.key(0, "rightArm", R_SKY, "easeOutQuad").key(0, "leftArm", L_SKY, "easeOutQuad")
    rd = right(deck_pad(R_DECK, 1, 0.1), R_REST, "r_drop")
    ld = left(deck_pad(L_DECK, 2, 0.1), L_REST, "l_drop")
    a.key(3, "rightArm", rd, "easeInQuad").key(3, "leftArm", ld, "easeInQuad")
    a.key(6, "rightArm", rd).key(6, "leftArm", ld)
    a.key(10, "rightArm", R_SKY, "easeOutQuad").key(10, "leftArm", L_SKY, "easeOutQuad")
    a.key(13, "rightArm", R_SKY).key(13, "leftArm", L_SKY)
    a.key(18, "rightArm", R_REST).key(18, "leftArm", L_REST)
    for t, h, b in ((0, -10, -4), (3, 26, 10), (6, 22, 8), (10, -14, -4), (18, 14, 3)):
        a.key(t, "head", (h, 0, 0)).key(t, "body", (b, 0, 0))
    stand_legs(a, 0)
    return a.write()


def solo():
    """헤드라이너 라이브 드롭 150틱 (dj_solo.ogg: 150bpm, 4분음표 = 8틱, 16분음표 = 2틱)."""
    a = Anim("dj_solo", 150)
    stand_legs(a, 0)
    a.key(0, "rightArm", R_REST).key(0, "leftArm", L_REST)
    # 0~31: 비트: 오른손이 박마다 패드 (엇박 화음), 왼손은 왼쪽 조그 위
    ref = R_REST
    for b in range(4):
        ref = tap_pad(a, b * 8 + 4, R_DECK, (1, 2, 1, 6)[b], ref, "r", "r_beat")
        a.key(b * 8 + 6, "rightArm", (ref[0] - 6.0, ref[1], ref[2]), "easeOutQuad")
    # 32~63: 스크래치
    r, l = scratch_keys(a, 32, 30, ref, L_REST)
    # 64~95: 신스 리드: 두 손이 번갈아 양쪽 패드를 16분음표로
    lref = l
    for k in range(16):
        t = 64 + k * 2
        if k % 2 == 0:
            r = tap_pad(a, t, R_DECK, (k // 2) % 4 + 4 * ((k // 8) % 2), r, "r", "r_arp")
        else:
            lref = tap_pad(a, t, L_DECK, (k // 2) % 4, lref, "l", "l_arp")
    # 96~119: 빌드업: 왼손 필터, 오른손 펌핑 (점점 빠르게)
    lk = left(filter_knob(L_DECK, 0.1), lref, "l_filter")
    a.key(97, "leftArm", lk)
    a.key(118, "leftArm", (lk[0], lk[1], lk[2] + 28.0), "linear")
    t = 96
    up = True
    while t < 120:
        a.key(t, "rightArm", R_PUMP_UP if up else R_PUMP_DOWN, "easeOutQuad")
        up = not up
        t += 4 if t < 108 else 2
    # 120 두 손 번쩍 → 124 드롭 (양쪽 패드 내리침) → 박마다 헤드뱅 + 오른손 펌핑 → 150 돌아옴
    a.key(121, "rightArm", R_SKY, "easeOutQuad").key(121, "leftArm", L_SKY, "easeOutQuad")
    rd = right(deck_pad(R_DECK, 1, 0.1), R_REST, "r_drop")
    ld = left(deck_pad(L_DECK, 2, 0.1), L_REST, "l_drop")
    a.key(124, "rightArm", rd, "easeInQuad").key(124, "leftArm", ld, "easeInQuad")
    a.key(128, "leftArm", L_REST)
    for k, t in enumerate(range(130, 146, 4)):
        a.key(t, "rightArm", R_PUMP_UP if k % 2 == 0 else R_PUMP_DOWN, "easeOutQuad")
    a.key(150, "rightArm", R_REST).key(150, "leftArm", L_REST)
    for t in range(0, 96, 8):
        nod(a, t, 0.0)
        nod(a, t + 4, 1.0)
    for t, h, b in ((96, 10, 3), (119, -8, -2), (121, -20, -5), (124, 28, 10), (128, 18, 6), (132, 28, 8),
                    (136, 16, 5), (140, 28, 8), (144, 16, 5), (150, 14, 3)):
        a.key(t, "head", (h, 0, 0)).key(t, "body", (b, 0, 0))
    stand_legs(a, 150)
    return a.write()


def main():
    for fn in (carry, tap, inspect, deck, lambda: pad(0), lambda: pad(1), lambda: pad(2), lambda: pad(3), scratch,
               buildup, drop, solo):
        d = fn()
        print(d["name"], len(d["emote"]["moves"]))
    worst = sorted(MISSES.items(), key=lambda kv: -kv[1])[:10]
    print("worst misses (px):", [(k, round(v, 2)) for k, v in worst])
    print("L_HOLD", L_HOLD, "prop", prop(L_HOLD), "R_REST", R_REST, "L_REST", L_REST)


if __name__ == "__main__":
    main()
