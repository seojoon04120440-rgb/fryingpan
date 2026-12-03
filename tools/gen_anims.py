"""playerAnimator 3인칭 연주 모션 (player_animations/*.json).

팔 각도는 layout.py 로 기타 위치에서 계산한다: 왼손은 넥을 짚고, 오른손은 줄 위에서 스트로크한다.
다리는 건드리지 않아 걷기 모션이 그대로 나온다.
"""
import json
import os

import numpy as np

import layout

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "soundwave", "player_animations")


def solve_r(local, roll=8.0):
    a, _ = layout.solve(layout.R_PIVOT, layout.R_HAND, layout.to_model(np.array(local))[0], roll)
    return tuple(float(v) for v in a)


def solve_l(local, roll=-10.0):
    a, _ = layout.solve(layout.L_PIVOT, layout.L_HAND, layout.to_model(np.array(local))[0], roll)
    return tuple(float(v) for v in a)


# 오른손 (pitch, yaw, roll)
R_REST = solve_r((8.8, -5.2, 10.9))       # 줄 바로 위에 띄운 손
R_UP = solve_r((6.6, -4.4, 11.4))         # 저음 현 위로 들어 올림
R_DOWN = solve_r((11.6, -6.4, 10.9))      # 고음 현 아래로 긁고 지나감
R_TREM_A = solve_r((8.2, -5.0, 10.8))     # 트레몰로 피킹 (작게)
R_TREM_B = solve_r((9.6, -5.6, 10.6))
R_MUTE = solve_r((8.6, -10.0, 10.2), 6.0)  # 브릿지 위 손날
R_MUTE_HIT = solve_r((9.6, -10.4, 10.0), 6.0)
R_HIGH = (-165.0, -28.0, 22.0)            # 윈드밀: 팔을 머리 위로 크게
R_SKY = (-172.0, -12.0, 14.0)             # 피날레: 하늘로 치켜든 팔
R_FLICK = (-72.0, -24.0, 30.0)            # 하모닉스 뒤 손을 털어 내는 동작
# 왼손
L_LOW = solve_l((10.0, 17.5, 8.4))        # 1~3프렛
L_MID = solve_l((10.0, 11.0, 8.4), -11.0)  # 7~9프렛
L_HIGH = solve_l((10.0, 5.0, 8.4), -12.0)  # 12프렛 위
L_TOP = solve_l((10.0, 0.5, 8.4), -12.0)   # 17프렛 위
L_BEND = (L_LOW[0] - 4.0, L_LOW[1] + 4.0, L_LOW[2] - 20.0)

PARTS = ("rightArm", "leftArm", "body", "head")
AXES = ("pitch", "yaw", "roll")


class Anim:
    def __init__(self, name, end, loop=False):
        self.name = name
        self.end = end
        self.loop = loop
        self.moves = []

    def key(self, tick, part, values, easing="easeInOutSine"):
        for axis, v in zip(AXES, values):
            if v is None:
                continue
            self.moves.append({"tick": int(tick), "easing": easing, part: {axis: round(float(v), 2)}})
        return self

    def write(self):
        self.moves.sort(key=lambda m: m["tick"])
        data = {"version": 3, "name": self.name, "emote": {
            "beginTick": 0, "endTick": self.end, "stopTick": self.end + (2 if not self.loop else 2),
            "isLoop": self.loop, "returnTick": 0, "degrees": True, "moves": self.moves}}
        os.makedirs(OUT, exist_ok=True)
        with open(os.path.join(OUT, self.name + ".json"), "w") as f:
            json.dump(data, f, indent=1)
        return data


def body(pitch=0.0, yaw=0.0, roll=0.0):
    return (pitch, yaw, roll)


def idle():
    a = Anim("guitar_idle", 40, loop=True)
    for t, bob in ((0, 0.0), (10, 1.5), (20, 0.0), (30, 1.5), (40, 0.0)):
        a.key(t, "rightArm", (R_REST[0] - bob, R_REST[1], R_REST[2]))
        a.key(t, "leftArm", (L_LOW[0] + bob * 0.5, L_LOW[1], L_LOW[2] - bob))
        a.key(t, "body", body(bob * 0.8, 0.0, 0.0))
    return a.write()


def chug():
    a = Anim("guitar_chug", 4, loop=True)
    a.key(0, "rightArm", R_MUTE).key(1, "rightArm", R_MUTE_HIT, "easeOutQuad").key(4, "rightArm", R_MUTE)
    a.key(0, "leftArm", L_LOW).key(4, "leftArm", L_LOW)
    a.key(0, "body", body(5.0)).key(1, "body", body(7.0)).key(4, "body", body(5.0))
    return a.write()


def strum():
    a = Anim("guitar_strum", 10)
    a.key(0, "rightArm", R_REST).key(2, "rightArm", R_UP, "easeOutQuad").key(4, "rightArm", R_DOWN, "easeInQuad")
    a.key(6, "rightArm", R_DOWN).key(10, "rightArm", R_REST)
    a.key(0, "leftArm", L_LOW).key(3, "leftArm", (L_LOW[0], L_LOW[1], L_LOW[2] - 4)).key(10, "leftArm", L_LOW)
    a.key(0, "body", body()).key(4, "body", body(4.0, 0, -1.5), "easeOutQuad").key(10, "body", body(0.8))
    return a.write()


def strum_big():
    a = Anim("guitar_strum_big", 16)
    a.key(0, "rightArm", R_REST).key(4, "rightArm", R_HIGH, "easeOutQuad").key(7, "rightArm", R_DOWN, "easeInQuad")
    a.key(11, "rightArm", R_DOWN).key(16, "rightArm", R_REST)
    a.key(0, "leftArm", L_LOW).key(7, "leftArm", (L_LOW[0] - 3, L_LOW[1], L_LOW[2] - 6)).key(16, "leftArm", L_LOW)
    a.key(0, "body", body()).key(4, "body", body(-5.0, 0, 2.0)).key(7, "body", body(7.0, 0, -2.0), "easeInQuad")
    a.key(11, "body", body(6.0)).key(16, "body", body(0.8))
    return a.write()


def pinch():
    a = Anim("guitar_pinch", 12)
    a.key(0, "rightArm", R_REST).key(2, "rightArm", R_TREM_B, "easeInQuad").key(5, "rightArm", R_FLICK, "easeOutQuad")
    a.key(9, "rightArm", R_FLICK).key(12, "rightArm", R_REST)
    for t in range(0, 13, 2):  # 왼손 비브라토
        a.key(t, "leftArm", (L_MID[0], L_MID[1], L_MID[2] + (5 if (t // 2) % 2 else -5)))
    a.key(0, "body", body()).key(5, "body", body(-3.0, 0, 3.0)).key(12, "body", body(0.8))
    return a.write()


def bend():
    a = Anim("guitar_bend", 16)
    a.key(0, "leftArm", L_LOW).key(3, "leftArm", L_BEND, "easeOutQuad")
    for t in range(5, 13, 2):
        a.key(t, "leftArm", (L_BEND[0], L_BEND[1], L_BEND[2] + (3 if (t // 2) % 2 else -3)))
    a.key(16, "leftArm", L_LOW)
    a.key(0, "rightArm", R_REST).key(4, "rightArm", R_FLICK, "easeOutQuad").key(12, "rightArm", R_FLICK)
    a.key(16, "rightArm", R_REST)
    a.key(0, "body", body()).key(4, "body", body(-7.0, 0, 3.0)).key(12, "body", body(-5.0, 0, 2.0))
    a.key(16, "body", body(0.8))
    return a.write()


def solo():
    """약 7초. 8분음표 = 4틱 (150bpm). 0~96 속주, 97~115 다이브 봄, 116 피날레 풀 코드."""
    a = Anim("guitar_solo", 140)
    # 오른손: 매 틱 번갈아 치는 트레몰로 피킹
    for t in range(0, 97):
        a.key(t, "rightArm", R_TREM_A if t % 2 == 0 else R_TREM_B, "linear")
    # 왼손: 프렛을 오르내린다 (8틱마다)
    path = [L_LOW, L_MID, L_HIGH, L_MID, L_HIGH, L_TOP, L_HIGH, L_MID, L_HIGH, L_TOP, L_TOP, L_HIGH, L_TOP]
    for i, pose in enumerate(path):
        t = i * 8
        a.key(t, "leftArm", pose)
        a.key(t + 4, "leftArm", (pose[0], pose[1], pose[2] - 5))
    # 몸: 박자마다 고개 까딱 (몸통 앞뒤)
    for t in range(0, 97, 8):
        a.key(t, "body", body(1.0, 0, 0)).key(t + 4, "body", body(5.0, 0, 0), "easeOutQuad")
    # 다이브 봄: 오른손을 브릿지 쪽(와미바)으로, 몸을 뒤로 젖힌다.
    a.key(100, "rightArm", R_MUTE, "easeOutQuad").key(110, "rightArm", R_MUTE_HIT)
    a.key(100, "leftArm", L_LOW).key(108, "leftArm", (L_LOW[0], L_LOW[1], L_LOW[2] - 8))
    a.key(100, "body", body(-4.0, 0, 2.0)).key(110, "body", body(-9.0, 0, 3.0))
    # 피날레: 팔을 크게 올렸다가 내리친 뒤 하늘로
    a.key(113, "rightArm", R_HIGH, "easeOutQuad").key(116, "rightArm", R_DOWN, "easeInQuad")
    a.key(121, "rightArm", R_SKY, "easeOutQuad").key(134, "rightArm", R_SKY).key(140, "rightArm", R_REST)
    a.key(116, "leftArm", L_LOW).key(140, "leftArm", L_LOW)
    a.key(113, "body", body(-6.0)).key(116, "body", body(8.0), "easeInQuad").key(121, "body", body(-6.0, 0, 2.0))
    a.key(134, "body", body(-5.0, 0, 2.0)).key(140, "body", body(0.8))
    return a.write()


def main():
    for fn in (idle, chug, strum, strum_big, pinch, bend, solo):
        d = fn()
        print(d["name"], len(d["emote"]["moves"]), "moves")
    print("R_REST", R_REST, "L_LOW", L_LOW)


if __name__ == "__main__":
    main()
