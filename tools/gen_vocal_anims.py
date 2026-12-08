"""보컬 (스테이지 마이크) 의 playerAnimator 3인칭 모션 (player_animations/vocal_*.json).

몸 좌표 (픽셀): +X 플레이어 왼쪽, +Y 아래, -Z 앞, 목 = 원점, 바닥 y = 24.
- 들고 다닐 때: 오른손에 쥔 마이크 머리가 입 바로 앞 ("rightProp" 회전 + 위치: 팔이 조금 어긋나도 마이크는 입 앞),
  왼손은 노래에 맞춰 앞으로 뻗거나 가슴에 댄다.
- 스탠드: 왼손이 스탠드 꼭대기 클립을 쥐고 (마이크는 스탠드에 꽂혀 입 앞), 오른손으로 제스처.
"""
import math

import numpy as np
from scipy.spatial.transform import Rotation

import gen_mic as gm
import gen_synth_anims as gsa
import layout
from gen_drum_anims import Anim

R_PIVOT, L_PIVOT = layout.R_PIVOT, layout.L_PIVOT
R_HAND, L_HAND = layout.R_HAND, layout.L_HAND
right, left, solve, MISSES = gsa.right, gsa.left, gsa.solve, gsa.MISSES
MISSES.clear()
stand_legs = gsa.stand_legs
MOUTH = np.array([0.0, -1.7, -4.0])


def body_of(m):
    return np.array([8.0 - m[0], 24.0 - m[1], m[2] - gm.STAND_Z])


# ---------------------------------------------------------------- 손에 든 마이크

def mic_frame(u):
    """마이크 설계 +Y (손잡이 → 머리) 가 몸 방향 u 를 향하게"""
    y = np.asarray(u, float) / np.linalg.norm(u)
    x = np.cross(y, np.array([0.0, 0.0, -1.0]))
    x = x / np.linalg.norm(x) if np.linalg.norm(x) > 1e-3 else np.array([1.0, 0.0, 0.0])
    return np.column_stack([x, y, np.cross(x, y)])


def held(head_at, u):
    """마이크 머리가 head_at 에 오고 방향이 u 일 때 (frame, 쥐는 곳)"""
    f = mic_frame(u)
    grip = np.asarray(head_at, float) - gm.HAND_SCALE * f @ (np.array(gm.HEAD) - np.array(gm.GRIP))
    return f, grip


def prop(arm, f, grip):
    ra = layout.arm_matrix(*arm)
    fist = R_PIVOT + ra @ R_HAND
    z, y, x = Rotation.from_matrix(ra.T @ f).as_euler("ZYX", degrees=True)
    pos = ra.T @ (grip - fist)
    return (round(float(x), 2), round(float(y), 2), round(float(z), 2)), tuple(round(float(v), 3) for v in pos)


SING_U = np.array([0.15, -0.6, 0.78])


def sing_place(head=(0.0, 0.0, 0.0), away=1.6, u=SING_U):
    hm = layout.arm_matrix(*head)
    mouth = hm @ MOUTH
    return held(mouth + np.array([0.0, 0.3, -away]), hm @ u)


def mic_key(a, t, head=(0.0, 0.0, 0.0), away=1.6, ref=None, easing="easeInOutSine", place=None):
    f, grip = place if place is not None else sing_place(head, away)
    arm = solve(R_PIVOT, R_HAND, grip, 10.0, ref, "r_mic")
    rot, pos = prop(arm, f, grip)
    a.key(t, "rightArm", arm, easing)
    a.key(t, "rightProp", rot, easing)
    for axis, v in zip(("x", "y", "z"), pos):
        a.moves.append({"tick": int(t), "easing": easing, "rightProp": {axis: v}})
    a.key(t, "head", head, easing)
    return arm


L_DOWN = (-12.0, 0.0, -10.0)
L_CHEST = (-38.0, -30.0, -10.0)          # 왼손을 가슴 앞에
L_REACH = (-78.0, -28.0, -12.0)
L_HIGH = (-150.0, -20.0, -20.0)


def carry():
    a = Anim("vocal_carry", 40, loop=True)
    for t, k in ((0, 0.0), (10, 1.0), (20, 0.0), (30, 1.0), (40, 0.0)):
        mic_key(a, t, (2.0 * k, 0.0, 2.0 * k))
        a.key(t, "leftArm", (L_DOWN[0] - 6 * k, L_DOWN[1], L_DOWN[2] - 3 * k))
    return a.write()


def sing():
    """들고 다니며 한 소절: 고개를 살짝 젖히며 왼손을 앞으로 뻗는다"""
    a = Anim("vocal_sing", 8)
    mic_key(a, 0)
    mic_key(a, 2, (-6.0, 0.0, 0.0), easing="easeOutQuad")
    mic_key(a, 8)
    a.key(0, "leftArm", L_DOWN).key(2, "leftArm", L_REACH, "easeOutQuad").key(8, "leftArm", L_DOWN)
    return a.write()


def inspect():
    """[I] 마이크를 가슴 앞에 들고 왼손 검지로 톡톡 (4·9틱) → 입에 대고 '음-' → 발성 스케일 (20~56틱, 음마다 고개) → '아-'"""
    a = Anim("vocal_inspect", 80)
    low = held(np.array([-0.5, 4.0, -7.0]), np.array([0.1, -0.9, 0.3]))
    mic_key(a, 0)
    mic_key(a, 3, place=low)
    mic_key(a, 12, place=low)
    head_top = low[1] + gm.HAND_SCALE * mic_frame(np.array([0.1, -0.9, 0.3])) @ (np.array(gm.HEAD) - np.array(gm.GRIP))
    tap = left(head_top + np.array([0.0, -0.8, 0.0]), None, "l_tap")
    up = (tap[0] - 12.0, tap[1], tap[2])
    a.key(0, "leftArm", L_DOWN).key(3, "leftArm", up).key(4, "leftArm", tap, "easeInQuad").key(6, "leftArm", up)
    a.key(9, "leftArm", tap, "easeInQuad").key(11, "leftArm", up).key(15, "leftArm", L_CHEST)
    mic_key(a, 15)
    for i in range(9):                         # 도레미파솔파미레도: 음 높이를 따라 고개
        h = (-2.0 * min(i, 8 - i), 0.0, 0.0)
        mic_key(a, 20 + i * 4, h)
    mic_key(a, 58, (-8.0, 0.0, 0.0))
    a.key(58, "leftArm", L_REACH)
    mic_key(a, 72, (-6.0, 0.0, 0.0))
    a.key(72, "leftArm", L_REACH)
    mic_key(a, 80)
    a.key(80, "leftArm", L_DOWN)
    return a.write()


# ---------------------------------------------------------------- 스탠드

CLIP_BODY = body_of(gm.CLIP)
L_CLIP = solve(L_PIVOT, L_HAND, CLIP_BODY + np.array([0.0, 0.6, 0.0]), -6.0, None, "l_clip")
R_SIDE = (-14.0, 0.0, 10.0)
R_OPEN = (-75.0, 30.0, 14.0)
R_SKY = (-150.0, 12.0, 16.0)


def stand():
    a = Anim("vocal_stand", 40, loop=True)
    for t, k in ((0, 0.0), (10, 1.0), (20, 0.0), (30, 1.0), (40, 0.0)):
        a.key(t, "leftArm", L_CLIP)
        a.key(t, "rightArm", (R_SIDE[0] - 6 * k, R_SIDE[1], R_SIDE[2] + 3 * k))
        a.key(t, "head", (2.0 * k, 0.0, 0.0))
    stand_legs(a, 0)
    stand_legs(a, 40)
    return a.write()


def note(i):
    """스탠드에서 한 음: 오른손을 바깥 앞으로 펼치고, 4번째는 하늘로"""
    a = Anim("vocal_note_%d" % (i + 1), 8)
    a.key(0, "leftArm", L_CLIP).key(8, "leftArm", L_CLIP)
    reach = R_SKY if i == 3 else (R_OPEN[0] + 8 * i, R_OPEN[1] - 8 * i, R_OPEN[2])
    a.key(0, "rightArm", R_SIDE).key(2, "rightArm", reach, "easeOutQuad").key(8, "rightArm", R_SIDE)
    a.key(0, "head", (0, 0, 0)).key(2, "head", (-4.0 - 2 * i, 0, 0), "easeOutQuad").key(8, "head", (0, 0, 0))
    stand_legs(a, 0)
    return a.write()


def shout():
    """샤우트: 두 손으로 스탠드를 움켜쥐고 마이크로 몸을 숙여 내지른다"""
    a = Anim("vocal_shout", 14)
    r_grab = solve(R_PIVOT, R_HAND, CLIP_BODY + np.array([0.0, 2.2, 0.0]), 6.0, None, "r_grab")
    a.key(0, "leftArm", L_CLIP).key(0, "rightArm", R_SIDE)
    a.key(2, "rightArm", r_grab, "easeOutQuad").key(10, "rightArm", r_grab).key(14, "rightArm", R_SIDE)
    a.key(14, "leftArm", L_CLIP)
    for t, h, b in ((0, 0, 0), (2, 10, 6), (4, 14, 10), (10, 12, 8), (14, 0, 0)):
        a.key(t, "head", (h, 0, 0)).key(t, "body", (b, 0, 0))
    stand_legs(a, 0)
    return a.write()


def high():
    """하이노트 (우클릭 홀드 반복 40틱): 오른손이 천천히 하늘로 오르내리고 고개를 젖힌다"""
    a = Anim("vocal_high", 40, loop=True)
    for t, k in ((0, 0.0), (20, 1.0), (40, 0.0)):
        arm = tuple(R_OPEN[j] + (R_SKY[j] - R_OPEN[j]) * k for j in range(3))
        a.key(t, "rightArm", arm).key(t, "leftArm", L_CLIP).key(t, "head", (-4.0 - 6.0 * k, 0, 0))
    stand_legs(a, 0)
    stand_legs(a, 40)
    return a.write()


def release():
    """하이노트 방출: 오른손이 왼쪽에서 오른쪽으로 넓게 휩쓸고 고개를 젖힌다"""
    a = Anim("vocal_release", 18)
    a.key(0, "leftArm", L_CLIP).key(18, "leftArm", L_CLIP)
    a.key(0, "rightArm", (-90.0, -40.0, 10.0)).key(6, "rightArm", (-90.0, 55.0, 20.0), "easeOutQuad")
    a.key(12, "rightArm", (-95.0, 55.0, 20.0)).key(18, "rightArm", R_SIDE)
    for t, h in ((0, 4), (4, -12), (12, -10), (18, 0)):
        a.key(t, "head", (h, 0, 0))
    stand_legs(a, 0)
    return a.write()


def solo():
    """심포닉 보컬 피날레 150틱 (vocal_solo.ogg: 150bpm, 4분음표 = 8틱)."""
    a = Anim("vocal_solo", 150)
    stand_legs(a, 0)
    a.key(0, "leftArm", L_CLIP).key(0, "rightArm", R_SIDE)
    for t in range(0, 32, 8):                  # 코러스 + 비트박스: 박마다 끄덕, 오른손 박자
        a.key(t, "head", (4, 0, 0)).key(t + 4, "head", (0, 0, 0))
        a.key(t, "rightArm", (-40.0, 15.0, 12.0)).key(t + 4, "rightArm", (-25.0, 10.0, 12.0))
    for k, t in enumerate(range(32, 96, 8)):   # 리드 선율: 오른손이 물결처럼 바깥으로
        a.key(t, "rightArm", (R_OPEN[0] - 10 * (k % 2), R_OPEN[1] + 10 * (k % 3), R_OPEN[2]))
        a.key(t, "head", (-3.0 * (k % 3), 4.0 * ((k % 2) * 2 - 1), 0))
    for t in range(96, 120, 4):                # 멜리스마 런: 오른손이 점점 올라간다
        k = (t - 96) / 24
        arm = tuple(R_OPEN[j] + (R_SKY[j] - R_OPEN[j]) * k for j in range(3))
        a.key(t, "rightArm", arm).key(t, "head", (-4.0 - 8.0 * k, 0, 0))
    a.key(121, "leftArm", L_CLIP)
    a.key(124, "rightArm", R_SKY, "easeOutQuad").key(124, "leftArm", (-165.0, -12.0, -16.0), "easeOutQuad")
    a.key(124, "head", (-18.0, 0, 0), "easeOutQuad")
    a.key(140, "rightArm", R_SKY).key(140, "leftArm", (-165.0, -12.0, -16.0)).key(140, "head", (-16.0, 0, 0))
    a.key(150, "rightArm", R_SIDE).key(150, "leftArm", L_CLIP).key(150, "head", (0, 0, 0))
    stand_legs(a, 150)
    return a.write()


def main():
    for fn in (carry, sing, inspect, stand, lambda: note(0), lambda: note(1), lambda: note(2), lambda: note(3), shout,
               high, release, solo):
        d = fn()
        print(d["name"], len(d["emote"]["moves"]))
    print("worst misses (px):", [(k, round(v, 2)) for k, v in sorted(MISSES.items(), key=lambda kv: -kv[1])[:6]])
    f, grip = sing_place()
    arm = solve(R_PIVOT, R_HAND, grip, 10.0, None, "r_mic")
    print("R_MIC", arm, "REST_PROP", prop(arm, f, grip))


if __name__ == "__main__":
    main()
