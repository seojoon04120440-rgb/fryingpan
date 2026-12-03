"""4현 헤비 베이스의 playerAnimator 3인칭 모션 (player_animations/bass_*.json).

베이스는 기타와 같은 기준점·각도·크기로 메므로 layout.py 의 계산을 그대로 쓴다 (손 위치만 베이스 연주법에 맞춘다).
- 핑거링: 오른손 검지·중지로 넥 픽업 위 줄을 뜯는다 (기타보다 손이 낮고 줄에 가깝다)
- 슬랩: 엄지를 넥 끝(마지막 프렛 위) 굵은 줄에 내려치고, 팝은 가는 줄을 들어 올려 튕긴다
- 왼손: 긴 넥의 낮은 프렛, 솔로의 태핑은 두 손 모두 지판 위
"""
import numpy as np

import gen_anims as ga
import layout
from gen_anims import Anim, body, solve_l, solve_r

# 오른손 (베이스 모델 좌표; 줄 높이 z ≈ 10.0)
R_REST = solve_r((8.6, -6.4, 11.3))            # 넥 픽업 위에 띄운 손 (엄지는 픽업에 얹음)
R_PLUCK_A = solve_r((8.0, -6.8, 10.8))         # 검지가 줄에 닿음
R_PLUCK_B = solve_r((9.4, -7.0, 10.7))         # 줄을 당겨 지나감
R_THUMB_UP = solve_r((7.0, -2.5, 12.6), 14.0)  # 엄지를 들어 올림 (지판 끝 바로 아래)
R_THUMB_HIT = solve_r((7.4, -1.5, 10.6), 14.0)  # 엄지로 굵은 줄을 내려침
R_POP = solve_r((9.4, -2.0, 11.4), 10.0)       # 가는 줄을 들어 올려 튕김
R_TAP = solve_r((8.4, 0.5, 11.0), 6.0)         # 지판 끝 태핑
R_TAP_UP = solve_r((8.4, 0.5, 12.0), 6.0)
R_HIGH = ga.R_HIGH
R_SKY = ga.R_SKY
# 왼손
L_LOW = solve_l((10.0, 17.5, 8.4))
L_MID = solve_l((10.0, 12.0, 8.4), -11.0)
L_TAP = solve_l((9.2, 10.0, 10.8), -14.0)
L_TAP_UP = solve_l((9.2, 10.0, 12.0), -14.0)


def idle():
    """대기: 그루브를 타며 몸을 크게 까딱인다."""
    a = Anim("bass_idle", 40, loop=True)
    for t, bob in ((0, 0.0), (10, 2.0), (20, 0.0), (30, 2.0), (40, 0.0)):
        a.key(t, "rightArm", (R_REST[0] - bob * 0.8, R_REST[1], R_REST[2]))
        a.key(t, "leftArm", (L_LOW[0] + bob * 0.5, L_LOW[1], L_LOW[2] - bob))
        a.key(t, "body", body(bob * 1.4, 0.0, 0.0))
    return a.write()


def pulse():
    """우클릭 홀드: 0.2초마다 엄지 슬랩"""
    a = Anim("bass_pulse", 4, loop=True)
    a.key(0, "rightArm", R_THUMB_UP).key(1, "rightArm", R_THUMB_HIT, "easeOutQuad").key(4, "rightArm", R_THUMB_UP)
    a.key(0, "leftArm", L_LOW).key(4, "leftArm", L_LOW)
    a.key(0, "body", body(4.0)).key(1, "body", body(7.0)).key(4, "body", body(4.0))
    return a.write()


def groove():
    """좌클릭: 검지·중지로 두 번 '둥-둥'"""
    a = Anim("bass_groove", 10)
    a.key(0, "rightArm", R_REST).key(2, "rightArm", R_PLUCK_A, "easeOutQuad").key(3, "rightArm", R_PLUCK_B, "easeInQuad")
    a.key(5, "rightArm", R_PLUCK_A, "easeOutQuad").key(6, "rightArm", R_PLUCK_B, "easeInQuad").key(10, "rightArm", R_REST)
    a.key(0, "leftArm", L_LOW).key(3, "leftArm", (L_LOW[0], L_LOW[1], L_LOW[2] - 4)).key(10, "leftArm", L_LOW)
    a.key(0, "body", body()).key(3, "body", body(5.0)).key(6, "body", body(6.0)).key(10, "body", body(1.0))
    return a.write()


def groove_big():
    """서브 옥타브: 팔을 크게 들었다가 엄지로 내려치며 몸을 깊게 숙인다."""
    a = Anim("bass_groove_big", 16)
    a.key(0, "rightArm", R_REST).key(4, "rightArm", R_HIGH, "easeOutQuad").key(7, "rightArm", R_THUMB_HIT, "easeInQuad")
    a.key(11, "rightArm", R_THUMB_HIT).key(16, "rightArm", R_REST)
    a.key(0, "leftArm", L_LOW).key(7, "leftArm", (L_LOW[0] - 3, L_LOW[1], L_LOW[2] - 6)).key(16, "leftArm", L_LOW)
    a.key(0, "body", body()).key(4, "body", body(-6.0, 0, 2.0)).key(7, "body", body(10.0, 0, -2.0), "easeInQuad")
    a.key(11, "body", body(8.0)).key(16, "body", body(1.0))
    return a.write()


def slap():
    """우클릭 탭: 엄지 슬랩 → 팝"""
    a = Anim("bass_slap", 12)
    a.key(0, "rightArm", R_REST).key(2, "rightArm", R_THUMB_UP, "easeOutQuad").key(3, "rightArm", R_THUMB_HIT, "easeInQuad")
    a.key(5, "rightArm", R_POP, "easeOutQuad").key(9, "rightArm", R_POP).key(12, "rightArm", R_REST)
    a.key(0, "leftArm", L_LOW).key(3, "leftArm", (L_LOW[0], L_LOW[1], L_LOW[2] - 5)).key(12, "leftArm", L_LOW)
    a.key(0, "body", body()).key(3, "body", body(6.0, 0, -1.5)).key(6, "body", body(-3.0, 0, 2.0))
    a.key(12, "body", body(1.0))
    return a.write()


def drop():
    """서브 드롭: 팔을 머리 위로 들고 버티다가 내려치며 깊게 숙인다."""
    a = Anim("bass_drop", 18)
    a.key(0, "rightArm", R_THUMB_UP).key(4, "rightArm", R_HIGH, "easeOutQuad").key(7, "rightArm", R_THUMB_HIT, "easeInQuad")
    a.key(13, "rightArm", R_THUMB_HIT).key(18, "rightArm", R_REST)
    a.key(0, "leftArm", L_LOW).key(4, "leftArm", (L_LOW[0] - 6, L_LOW[1], L_LOW[2] - 4))
    a.key(7, "leftArm", L_LOW, "easeInQuad").key(18, "leftArm", L_LOW)
    a.key(0, "body", body(4.0)).key(4, "body", body(-8.0, 0, 2.0)).key(7, "body", body(12.0), "easeInQuad")
    a.key(13, "body", body(10.0)).key(18, "body", body(1.0))
    a.key(0, "head", (0.0, 0.0, 0.0)).key(7, "head", (-12.0, 0.0, 0.0)).key(18, "head", (0.0, 0.0, 0.0))
    return a.write()


def solo():
    """약 7초. 반 마디(16틱)마다 심장 박동 쿵(0)-쿵(6) 엄지, 12·14 팝. 96~112 양손 태핑, 116 초저음 피날레."""
    a = Anim("bass_solo", 140)
    for half in range(6):
        t0 = half * 16
        a.key(t0, "rightArm", R_THUMB_HIT, "easeInQuad").key(t0 + 3, "rightArm", R_THUMB_UP, "easeOutQuad")
        a.key(t0 + 6, "rightArm", R_THUMB_HIT, "easeInQuad").key(t0 + 9, "rightArm", R_THUMB_UP)
        a.key(t0 + 12, "rightArm", R_POP, "easeOutQuad").key(t0 + 13, "rightArm", R_THUMB_UP)
        a.key(t0 + 14, "rightArm", R_POP, "easeOutQuad").key(t0 + 15, "rightArm", R_THUMB_UP)
        left = L_LOW if half % 2 == 0 else L_MID
        a.key(t0, "leftArm", left).key(t0 + 8, "leftArm", (left[0], left[1], left[2] - 5))
        # 심장 박동에 맞춰 몸이 두 번 튄다.
        a.key(t0, "body", body(8.0)).key(t0 + 3, "body", body(2.0)).key(t0 + 6, "body", body(6.0))
        a.key(t0 + 10, "body", body(1.5))
    # 양손 태핑
    for t in range(96, 113, 2):
        up = (t // 2) % 2
        a.key(t, "rightArm", R_TAP_UP if up else R_TAP, "linear")
        a.key(t, "leftArm", L_TAP if up else L_TAP_UP, "linear")
    a.key(96, "body", body(4.0, 0, -2.0)).key(112, "body", body(-4.0, 0, 2.0))
    # 피날레
    a.key(113, "rightArm", R_HIGH, "easeOutQuad").key(116, "rightArm", R_THUMB_HIT, "easeInQuad")
    a.key(121, "rightArm", R_SKY, "easeOutQuad").key(134, "rightArm", R_SKY).key(140, "rightArm", R_REST)
    a.key(116, "leftArm", L_LOW).key(140, "leftArm", L_LOW)
    a.key(113, "body", body(-7.0)).key(116, "body", body(12.0), "easeInQuad").key(121, "body", body(-6.0, 0, 2.0))
    a.key(134, "body", body(-5.0, 0, 2.0)).key(140, "body", body(1.0))
    return a.write()


# 베이스 자세히 보기: {틱, 들기, 굴리기, 돌리기, 옆으로 밀기(px, -는 오른쪽)}. Java GuitarPose.BASS_INSPECT_KEYS 와 같다.
# 넥이 길어 왼손이 헤드에 닿지 않으므로, 튜닝하는 동안 베이스를 오른쪽으로 3.5px 밀고 덜 돌린다.
BASS_INSPECT_KEYS = [(0, 0.0, 0.0, 0.0, 0.0), (8, 2.0, 40.0, 0.0, -1.5), (16, 2.5, 32.0, 14.0, -3.0),
                     (24, 2.0, 25.0, 12.0, -3.5), (40, 2.2, 26.0, 13.0, -3.5), (56, 2.0, 25.0, 12.0, -3.5),
                     (62, 0.0, 0.0, 0.0, 0.0), (80, 0.0, 0.0, 0.0, 0.0)]


def bass_pose(tick):
    for a, b in zip(BASS_INSPECT_KEYS, BASS_INSPECT_KEYS[1:]):
        if tick <= b[0]:
            f = (tick - a[0]) / max(1e-6, b[0] - a[0])
            f = f * f * (3 - 2 * f)
            return tuple(a[i] + (b[i] - a[i]) * f for i in (1, 2, 3, 4))
    return BASS_INSPECT_KEYS[-1][1:]


def solve_bass(pivot, hand_off, local, roll, tick):
    lift, tilt, spin, shift = bass_pose(tick)
    target = layout.to_model_pose(np.array(local), lift, tilt, spin)[0] + np.array([shift, 0.0, 0.0])
    a, _ = layout.solve(pivot, hand_off, target, roll)
    return tuple(float(v) for v in a)


def inspect():
    """기타와 같은 흐름: 둘러보기(0~24) → 저음 줄감개 튜닝(24~56) → 슬랩 한 방(61~)"""
    a = Anim("bass_inspect", 80)
    L, R = layout.L_PIVOT, layout.R_PIVOT
    LH, RH = layout.L_HAND, layout.R_HAND
    peg = (4.2, 33.0, 8.4)        # 너트에 가장 가까운 E 줄감개
    hold = (13.5, -11.5, 9.2)
    pluck_up = (8.4, -6.6, 11.2)
    pluck_dn = (9.4, -7.0, 10.7)
    for t, local, roll in ((0, (10.0, 17.5, 8.4), -10.0), (8, (10.0, 15.5, 8.4), -10.0), (16, (10.0, 21.0, 8.4), -10.0),
                           (22, peg, -20.0)):
        a.key(t, "leftArm", solve_bass(L, LH, local, roll, t))
    for i, t in enumerate(range(24, 55, 4)):
        p = solve_bass(L, LH, peg, -20.0, t)
        a.key(t, "leftArm", (p[0], p[1], p[2] + (14.0 if i % 2 else -6.0)))
    a.key(58, "leftArm", solve_bass(L, LH, (10.0, 17.5, 8.4), -10.0, 58))
    a.key(62, "leftArm", L_LOW).key(80, "leftArm", L_LOW)
    a.key(0, "rightArm", R_REST)
    a.key(8, "rightArm", solve_bass(R, RH, hold, 8.0, 8)).key(18, "rightArm", solve_bass(R, RH, hold, 8.0, 18))
    a.key(24, "rightArm", solve_bass(R, RH, pluck_up, 8.0, 24))
    for t in (26, 36, 45):
        a.key(t, "rightArm", solve_bass(R, RH, pluck_dn, 8.0, t), "easeInQuad")
        a.key(t + 4, "rightArm", solve_bass(R, RH, pluck_up, 8.0, t + 4))
    a.key(56, "rightArm", solve_bass(R, RH, pluck_up, 8.0, 56))
    a.key(60, "rightArm", R_THUMB_UP, "easeOutQuad").key(61, "rightArm", R_THUMB_HIT, "easeInQuad")
    a.key(64, "rightArm", R_POP, "easeOutQuad").key(70, "rightArm", R_POP).key(80, "rightArm", R_REST)
    for t, pitch, yaw in ((0, 10.0, 0.0), (8, 38.0, 6.0), (16, 30.0, -20.0), (24, 22.0, -40.0), (40, 24.0, -42.0),
                          (54, 22.0, -40.0), (60, 20.0, -6.0), (66, 16.0, 0.0), (80, 0.0, 0.0)):
        a.key(t, "head", (pitch, yaw, 0.0))
    for t, b in ((0, body()), (8, body(4.0, 0, 0)), (24, body(3.0, -5.0, 0)), (54, body(3.0, -5.0, 0)),
                 (60, body(1.0)), (62, body(7.0, 0, -1.5)), (70, body(1.0)), (80, body(1.0))):
        a.key(t, "body", b)
    return a.write()


def misses():
    """손이 목표에 얼마나 못 미치는지 (픽셀)"""
    for name, local, pivot, off, roll in (("thumb_hit", (7.4, -1.5, 10.6), layout.R_PIVOT, layout.R_HAND, 14.0),
                                          ("pop", (9.4, -2.0, 11.4), layout.R_PIVOT, layout.R_HAND, 10.0),
                                          ("tap_r", (8.4, 0.5, 11.0), layout.R_PIVOT, layout.R_HAND, 6.0),
                                          ("tap_l", (9.2, 10.0, 10.8), layout.L_PIVOT, layout.L_HAND, -14.0)):
        _, miss = layout.solve(pivot, off, layout.to_model(np.array(local))[0], roll)
        print(f"{name:10s} miss {miss:.2f}px")
    lift, tilt, spin, shift = bass_pose(40)
    target = layout.to_model_pose(np.array((4.2, 33.0, 8.4)), lift, tilt, spin)[0] + np.array([shift, 0.0, 0.0])
    _, miss = layout.solve(layout.L_PIVOT, layout.L_HAND, target, -20.0)
    print(f"peg        miss {miss:.2f}px")


def main():
    for fn in (idle, pulse, groove, groove_big, slap, drop, solo, inspect):
        d = fn()
        print(d["name"], len(d["emote"]["moves"]), "moves")
    misses()


if __name__ == "__main__":
    main()
