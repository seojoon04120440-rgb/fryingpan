#!/usr/bin/env python3
"""
playerAnimator 전신 모션 생성기 -> src/main/resources/assets/relicblade/player_animations/*.json

형식: Emotecraft json v3 (degrees: true). 값은 '절대값'이다 (바닐라 자세에 더하는 것이 아님).
  rightArm/leftArm pitch: 0 = 팔을 내림, -90 = 앞으로 뻗음, -180 = 머리 위
  yaw: 팔을 몸 안쪽(-)/바깥쪽(+)으로, roll: 팔을 옆으로 벌림
  torso: 허리 위만 비틂, body: 몸 전체 (다리 포함 → 크게 기울이면 발이 뜬다: pitch ±8, 다리 pitch ±12 안에서)
발도·진화 모션 길이는 DrawScript.java / BladeConfig.java 의 숫자를 읽어서 맞춘다.

블록벤치(Player Animator 플러그인)나 Emotecraft 로 만든 json 을 같은 파일 이름 + 같은 "name" 으로 덮어써도 된다.
"""
import json
import math
import os
import re

ROOT = os.path.join(os.path.dirname(__file__), "..")
OUT = os.path.join(ROOT, "src/main/resources/assets/relicblade/player_animations")
JAVA = os.path.join(ROOT, "src/main/java/kr/relic")


def java_const(path, name):
    src = open(os.path.join(JAVA, path), encoding="utf-8").read()
    consts = {}
    for m in re.finditer(r"static final int (\w+) = ([^;]+);", src):
        consts[m.group(1)] = m.group(2)

    def ev(expr):
        expr = expr.strip()
        for k, v in consts.items():
            expr = re.sub(r"\b%s\b" % k, "(%s)" % v, expr)
        return int(eval(expr))

    return ev(consts[name])


EASE = "easeInOutSine"


class Anim:
    def __init__(self, name, length, loop=False, stop_extra=2):
        self.name = name
        self.length = length
        self.loop = loop
        self.stop_extra = stop_extra
        self.tracks = {}  # (part, channel) -> [(tick, value, ease)]

    def key(self, part, tick, ease=EASE, **channels):
        for ch, v in channels.items():
            self.tracks.setdefault((part, ch), []).append((tick, float(v), ease))
        return self

    def track(self, part, channel, frames, ease=EASE):
        for t, v in frames:
            self.tracks.setdefault((part, channel), []).append((t, float(v), ease))
        return self

    def check(self):
        for (part, ch), frames in self.tracks.items():
            ticks = [f[0] for f in frames]
            assert ticks == sorted(ticks), (self.name, part, ch, ticks)
            assert all(0 <= t <= self.length for t in ticks), (self.name, part, ch)
            for t, v, _ in frames:
                # 발이 뜨지 않게 (주방 무기 모드에서 배운 한계)
                if part == "body" and ch in ("pitch",):
                    assert abs(v) <= 10, (self.name, part, ch, v)
                if part == "body" and ch == "roll":
                    assert abs(v) <= 10, (self.name, part, ch, v)
                if part.endswith("Leg") and ch == "pitch":
                    assert abs(v) <= 12.5, (self.name, part, ch, v)

    def to_json(self):
        self.check()
        moves = []
        for (part, ch), frames in self.tracks.items():
            for t, v, ease in frames:
                moves.append({"tick": t, "easing": ease, part: {ch: round(v, 3)}})
        moves.sort(key=lambda m: m["tick"])
        return {
            "version": 3,
            "name": self.name,
            "author": "relicblade",
            "emote": {
                "beginTick": 0,
                "endTick": self.length,
                "stopTick": self.length + self.stop_extra,
                "isLoop": self.loop,
                "returnTick": 0,
                "degrees": True,
                "moves": moves,
            },
        }


def wobble(base, amp, t0, t1, step, phase=0.0, grow=False):
    """t0..t1 사이 step 틱마다 흔들리는 키 (버티기·떨림)"""
    out = []
    t = t0
    i = 0
    while t <= t1:
        k = (t - t0) / max(1, (t1 - t0)) if grow else 1.0
        out.append((t, base + amp * k * math.sin(i * 2.1 + phase)))
        t += step
        i += 1
    return out


def legs(a, frames):
    """frames: [(tick, rightLegPitch, leftLegPitch)]"""
    for t, r, l in frames:
        a.key("rightLeg", t, pitch=r)
        a.key("leftLeg", t, pitch=l)
    return a


ANIMS = []

# ───────────────────────── Lv.1 막 휘두르기 (투박하고 균형이 무너지는)

a = Anim("lv1_overhead", 11)
a.track("rightArm", "pitch", [(0, -30), (3, -172), (5, -186), (7, -14), (8, -8), (11, -30)])
a.track("rightArm", "yaw", [(0, -4), (3, -12), (5, -10), (7, -32), (8, -30), (11, -4)])
a.track("rightArm", "roll", [(0, 6), (3, 10), (7, 2), (11, 6)])
a.track("leftArm", "pitch", [(0, -10), (3, -160), (5, -170), (7, -28), (8, -22), (11, -8)])
a.track("leftArm", "yaw", [(0, 0), (3, 30), (5, 30), (7, 34), (11, 0)])
a.track("leftArm", "roll", [(0, -6), (3, -8), (7, -6), (11, -6)])
a.track("body", "pitch", [(0, 0), (3, -3.5), (5, -4.5), (7, 7.5), (8, 8), (11, 0)])
a.track("torso", "yaw", [(0, 0), (3, 8), (7, -4), (11, 0)])
legs(a, [(0, 0, 0), (5, -2, -4), (7, 9, -10), (8, 9, -10), (11, 0, 0)])
ANIMS.append(a)

a = Anim("lv1_flail", 10)
a.track("rightArm", "pitch", [(0, -30), (2, -88), (5, -72), (7, -50), (10, -30)])
a.track("rightArm", "yaw", [(0, -4), (2, 48), (5, -58), (7, -62), (10, -4)])
a.track("rightArm", "roll", [(0, 6), (2, -38), (5, 30), (7, 24), (10, 6)])
a.track("leftArm", "pitch", [(0, -8), (2, -26), (5, -58), (7, -44), (10, -8)])
a.track("leftArm", "yaw", [(0, 0), (2, 8), (5, -34), (10, 0)])
a.track("leftArm", "roll", [(0, -6), (2, -14), (5, -34), (7, -28), (10, -6)])
a.track("torso", "yaw", [(0, 0), (2, 34), (5, -42), (7, -44), (10, 0)])
a.track("body", "yaw", [(0, 0), (2, 6), (5, -9), (10, 0)])
a.track("body", "roll", [(0, 0), (5, -4), (10, 0)])
legs(a, [(0, 0, 0), (2, 3, -3), (5, -6, 8), (10, 0, 0)])
ANIMS.append(a)

a = Anim("lv1_backhand", 10)
a.track("rightArm", "pitch", [(0, -30), (2, -74), (5, -86), (7, -60), (10, -30)])
a.track("rightArm", "yaw", [(0, -4), (2, -62), (5, 52), (7, 56), (10, -4)])
a.track("rightArm", "roll", [(0, 6), (2, 32), (5, -42), (7, -36), (10, 6)])
a.track("leftArm", "pitch", [(0, -8), (2, -40), (5, -18), (10, -8)])
a.track("leftArm", "yaw", [(0, 0), (2, 24), (5, -10), (10, 0)])
a.track("leftArm", "roll", [(0, -6), (2, -10), (5, -30), (10, -6)])
a.track("torso", "yaw", [(0, 0), (2, -36), (5, 40), (7, 42), (10, 0)])
a.track("body", "yaw", [(0, 0), (2, -7), (5, 8), (10, 0)])
legs(a, [(0, 0, 0), (2, -3, 3), (5, 7, -6), (10, 0, 0)])
ANIMS.append(a)

a = Anim("lv1_stumble", 16)
a.track("rightArm", "pitch", [(0, -30), (2, -164), (4, -14), (6, 14), (9, -8), (12, -24), (16, -30)])
a.track("rightArm", "yaw", [(0, -4), (2, -8), (4, -28), (6, -20), (12, -6), (16, -4)])
a.track("rightArm", "roll", [(0, 6), (4, 4), (6, 18), (12, 8), (16, 6)])
a.track("leftArm", "pitch", [(0, -8), (2, -60), (4, -74), (6, -48), (9, -30), (16, -8)])
a.track("leftArm", "yaw", [(0, 0), (4, 36), (6, 40), (16, 0)])
a.track("leftArm", "roll", [(0, -6), (4, -46), (6, -52), (9, -30), (16, -6)])
a.track("body", "pitch", [(0, 0), (2, -3), (4, 8), (6, 9.5), (9, 6), (12, 2), (16, 0)])
a.track("body", "roll", [(0, 0), (6, 5), (9, -3), (16, 0)])
a.track("torso", "yaw", [(0, 0), (4, -12), (6, -16), (16, 0)])
legs(a, [(0, 0, 0), (4, -6, 6), (6, -12, 11), (9, -8, 6), (12, -3, 2), (16, 0, 0)])
ANIMS.append(a)

# 어깨에 걸치기 (가만히 서 있을 때 반복)
a = Anim("lv1_carry", 60, loop=True)
a.track("rightArm", "pitch", [(0, -148), (30, -152), (60, -148)])
a.track("rightArm", "yaw", [(0, 14), (30, 15), (60, 14)])
a.track("rightArm", "roll", [(0, 12), (30, 13), (60, 12)])
ANIMS.append(a)

# 툭 쳐 보기: 얼굴 앞으로 들어 왼손 손가락으로 두 번 톡톡
a = Anim("lv1_poke", 22)
a.track("rightArm", "pitch", [(0, -30), (5, -96), (17, -96), (22, -30)])
a.track("rightArm", "yaw", [(0, -4), (5, -28), (17, -28), (22, -4)])
a.track("rightArm", "roll", [(0, 6), (5, 0), (22, 6)])
a.track("leftArm", "pitch", [(0, -8), (6, -82), (8, -94), (10, -84), (12, -95), (14, -84), (18, -60), (22, -8)])
a.track("leftArm", "yaw", [(0, 0), (6, 36), (14, 36), (22, 0)])
a.track("leftArm", "roll", [(0, -6), (6, -4), (22, -6)])
a.track("torso", "yaw", [(0, 0), (6, -6), (17, -6), (22, 0)])
ANIMS.append(a)

# ───────────────────────── Lv.2 각성: 이어지는 3단 베기, 패링

a = Anim("lv2_slash_1", 9)
a.track("rightArm", "pitch", [(0, -30), (2, -158), (4, -58), (6, -48), (9, -30)])
a.track("rightArm", "yaw", [(0, -4), (2, 18), (4, -42), (6, -44), (9, -4)])
a.track("rightArm", "roll", [(0, 6), (2, -18), (4, 22), (9, 6)])
a.track("leftArm", "pitch", [(0, -8), (2, -30), (4, -40), (9, -8)])
a.track("leftArm", "yaw", [(0, 0), (2, 14), (4, 18), (9, 0)])
a.track("torso", "yaw", [(0, 0), (2, 24), (4, -30), (6, -32), (9, 0)])
a.track("body", "pitch", [(0, 0), (2, -2), (4, 4), (9, 0)])
legs(a, [(0, 0, 0), (4, -5, 6), (9, 0, 0)])
ANIMS.append(a)

a = Anim("lv2_slash_2", 9)
a.track("rightArm", "pitch", [(0, -40), (2, -36), (4, -150), (6, -142), (9, -30)])
a.track("rightArm", "yaw", [(0, -40), (2, -56), (4, 30), (6, 32), (9, -4)])
a.track("rightArm", "roll", [(0, 18), (2, 36), (4, -30), (6, -28), (9, 6)])
a.track("leftArm", "pitch", [(0, -40), (2, -24), (4, -50), (9, -8)])
a.track("leftArm", "yaw", [(0, 18), (2, 10), (4, -14), (9, 0)])
a.track("torso", "yaw", [(0, -24), (2, -32), (4, 30), (6, 32), (9, 0)])
a.track("body", "pitch", [(0, 3), (2, 4), (4, -3), (9, 0)])
legs(a, [(0, -4, 5), (4, 4, -4), (9, 0, 0)])
ANIMS.append(a)

a = Anim("lv2_slash_3", 13)
a.track("rightArm", "pitch", [(0, -140), (3, -124), (5, -96), (6, -90), (9, -82), (13, -30)])
a.track("rightArm", "yaw", [(0, 28), (3, 52), (5, -34), (6, -46), (9, -48), (13, -4)])
a.track("rightArm", "roll", [(0, -26), (3, -40), (5, 18), (6, 22), (13, 6)])
a.track("leftArm", "pitch", [(0, -50), (3, -112), (5, -92), (6, -88), (9, -70), (13, -8)])
a.track("leftArm", "yaw", [(0, -10), (3, 58), (5, -6), (6, -14), (13, 0)])
a.track("leftArm", "roll", [(0, -6), (3, -14), (5, -10), (13, -6)])
a.track("torso", "yaw", [(0, 30), (3, 42), (5, -34), (6, -38), (9, -32), (13, 0)])
a.track("body", "pitch", [(0, -2), (3, -4), (5, 6), (6, 7), (9, 5), (13, 0)])
a.track("body", "yaw", [(0, 4), (3, 8), (5, -8), (13, 0)])
legs(a, [(0, 2, -2), (3, 4, -5), (5, -11, 11), (9, -10, 10), (13, 0, 0)])
ANIMS.append(a)

# 패링 자세: 검을 세워 정면을 막는다 (누르는 동안 반복)
a = Anim("lv2_guard", 24, loop=True)
a.track("rightArm", "pitch", [(0, -78), (12, -81), (24, -78)])
a.track("rightArm", "yaw", [(0, -34), (12, -35), (24, -34)])
a.track("rightArm", "roll", [(0, 8), (24, 8)])
a.track("leftArm", "pitch", [(0, -74), (12, -77), (24, -74)])
a.track("leftArm", "yaw", [(0, 42), (12, 43), (24, 42)])
a.track("leftArm", "roll", [(0, -4), (24, -4)])
a.track("torso", "yaw", [(0, -12), (24, -12)])
a.track("body", "pitch", [(0, 3), (12, 3.5), (24, 3)])
legs(a, [(0, -6, 7), (24, -6, 7)])
ANIMS.append(a)

# 패링 성공: 바깥으로 쳐내며 반발
a = Anim("lv2_parry", 10)
a.track("rightArm", "pitch", [(0, -80), (2, -124), (4, -112), (10, -78)])
a.track("rightArm", "yaw", [(0, -34), (2, 22), (4, 16), (10, -34)])
a.track("rightArm", "roll", [(0, 8), (2, -24), (10, 8)])
a.track("leftArm", "pitch", [(0, -74), (2, -40), (10, -74)])
a.track("leftArm", "yaw", [(0, 42), (2, 20), (10, 42)])
a.track("torso", "yaw", [(0, -12), (2, 16), (4, 12), (10, -12)])
a.track("body", "pitch", [(0, 3), (2, -5), (5, -2), (10, 3)])
legs(a, [(0, -6, 7), (2, -2, 9), (10, -6, 7)])
ANIMS.append(a)

# ───────────────────────── 발도 컷신 (DrawScript 시간표)

GRIP = java_const("cutscene/DrawScript.java", "GRIP")
STRUGGLE = java_const("cutscene/DrawScript.java", "STRUGGLE")
YANK = java_const("cutscene/DrawScript.java", "YANK")
RAISE = java_const("cutscene/DrawScript.java", "RAISE")
LOWER = java_const("cutscene/DrawScript.java", "LOWER")
LENGTH = java_const("cutscene/DrawScript.java", "LENGTH")

a = Anim("draw", LENGTH, stop_extra=3)
# 다가가 두 손으로 손잡이를 잡는다
a.track("rightArm", "pitch", [(0, -20), (GRIP - 4, -74), (GRIP, -80)]
        + wobble(-76, 5, STRUGGLE, YANK - 2, 2, grow=True)
        + [(YANK, -104), (YANK + 3, -170), (RAISE, -178)]
        + wobble(-177, 2.0, RAISE + 2, LOWER - 2, 3)
        + [(LOWER, -176), (LENGTH - 4, -52), (LENGTH, -30)])
a.track("rightArm", "yaw", [(0, -6), (GRIP, -14), (YANK - 2, -14), (YANK + 3, -6), (LOWER, -6), (LENGTH, -4)])
a.track("rightArm", "roll", [(0, 6), (GRIP, 4), (YANK + 3, 4), (LENGTH, 6)])
a.track("leftArm", "pitch", [(0, -10), (GRIP - 2, -72), (GRIP + 1, -82)]
        + wobble(-78, 5, STRUGGLE, YANK - 2, 2, phase=1.3, grow=True)
        + [(YANK, -100), (YANK + 3, -166), (RAISE, -174)]
        + wobble(-173, 2.0, RAISE + 2, LOWER - 2, 3, phase=0.7)
        + [(LOWER, -172), (LENGTH - 4, -30), (LENGTH, -8)])
a.track("leftArm", "yaw", [(0, 0), (GRIP, 16), (YANK - 2, 16), (YANK + 3, 14), (LOWER, 12), (LENGTH, 0)])
a.track("leftArm", "roll", [(0, -6), (GRIP, -4), (LENGTH, -6)])
a.track("body", "pitch", [(0, 0), (GRIP, 7), (STRUGGLE, 6)]
        + wobble(-3, 2.0, STRUGGLE + 2, YANK - 2, 3)
        + [(YANK, -2), (YANK + 3, -8), (RAISE, -6), (LOWER, -5), (LENGTH, 0)])
legs(a, [(0, 0, 0), (GRIP, -4, 4), (STRUGGLE + 4, -11, 11), (YANK - 1, -12, 12), (YANK + 3, -4, 5), (RAISE, 0, 0),
         (LENGTH, 0, 0)])
ANIMS.append(a)

# ───────────────────────── 진화: 두 손으로 치켜들고 떨다가, 바뀌는 순간 움찔

EVOLVE_LENGTH = java_const("blade/BladeConfig.java", "EVOLVE_LENGTH")
EVOLVE_SWAP = java_const("blade/BladeConfig.java", "EVOLVE_SWAP")

a = Anim("evolve", EVOLVE_LENGTH, stop_extra=3)
a.track("rightArm", "pitch", [(0, -30), (8, -170), (12, -176)]
        + wobble(-176, 3.5, 14, EVOLVE_SWAP - 2, 2, grow=True)
        + [(EVOLVE_SWAP, -188), (EVOLVE_SWAP + 2, -150), (EVOLVE_SWAP + 8, -174), (EVOLVE_LENGTH - 8, -174),
           (EVOLVE_LENGTH, -30)])
a.track("rightArm", "yaw", [(0, -4), (8, -8), (EVOLVE_LENGTH - 8, -8), (EVOLVE_LENGTH, -4)])
a.track("leftArm", "pitch", [(0, -8), (8, -164), (12, -172)]
        + wobble(-172, 3.5, 14, EVOLVE_SWAP - 2, 2, phase=1.1, grow=True)
        + [(EVOLVE_SWAP, -184), (EVOLVE_SWAP + 2, -146), (EVOLVE_SWAP + 8, -170), (EVOLVE_LENGTH - 8, -170),
           (EVOLVE_LENGTH, -8)])
a.track("leftArm", "yaw", [(0, 0), (8, 14), (EVOLVE_LENGTH - 8, 14), (EVOLVE_LENGTH, 0)])
a.track("body", "pitch", [(0, 0), (8, -5), (EVOLVE_SWAP - 1, -6), (EVOLVE_SWAP + 2, 5), (EVOLVE_SWAP + 8, -4),
                          (EVOLVE_LENGTH - 8, -4), (EVOLVE_LENGTH, 0)])
legs(a, [(0, 0, 0), (8, -5, 5), (EVOLVE_SWAP + 2, -9, 9), (EVOLVE_LENGTH - 8, -4, 4), (EVOLVE_LENGTH, 0, 0)])
ANIMS.append(a)


# ───────────────────────── 0.2.0: Lv.3 대시 참격, Lv.4 궁극기

a = Anim("lv3_dash", 12)
# 몸을 낮추고 검을 뒤로 끌며 돌진 → 끝에서 앞으로 크게 벤다
a.track("rightArm", "pitch", [(0, -30), (2, 18), (6, 22), (8, -96), (9, -92), (12, -30)])
a.track("rightArm", "yaw", [(0, -4), (2, 24), (6, 26), (8, -54), (9, -56), (12, -4)])
a.track("rightArm", "roll", [(0, 6), (2, 10), (8, 26), (12, 6)])
a.track("leftArm", "pitch", [(0, -8), (2, -70), (6, -74), (8, -30), (12, -8)])
a.track("leftArm", "yaw", [(0, 0), (2, 20), (6, 22), (8, -10), (12, 0)])
a.track("leftArm", "roll", [(0, -6), (2, -12), (8, -20), (12, -6)])
a.track("torso", "yaw", [(0, 0), (2, 20), (6, 22), (8, -32), (9, -34), (12, 0)])
a.track("body", "pitch", [(0, 0), (2, 8), (6, 9), (8, 6), (12, 0)])
legs(a, [(0, 0, 0), (2, -11, 11), (4, 11, -11), (6, -11, 11), (8, -8, 8), (12, 0, 0)])
ANIMS.append(a)

a = Anim("ult_fury", 10)
# 검을 어깨 뒤로 비껴 들고 웅크린다 (이후 순간이동 베기마다 lv2_slash_1·2)
a.track("rightArm", "pitch", [(0, -30), (4, -150), (10, -146)])
a.track("rightArm", "yaw", [(0, -4), (4, 40), (10, 42)])
a.track("rightArm", "roll", [(0, 6), (4, -22), (10, -20)])
a.track("leftArm", "pitch", [(0, -8), (4, -64), (10, -60)])
a.track("leftArm", "yaw", [(0, 0), (4, 38), (10, 36)])
a.track("torso", "yaw", [(0, 0), (4, 28), (10, 26)])
a.track("body", "pitch", [(0, 0), (4, 7), (10, 6)])
legs(a, [(0, 0, 0), (4, -10, 10), (10, -10, 10)])
ANIMS.append(a)

TEMPO_TICKS = java_const("blade/BladeConfig.java", "TEMPO_TICKS")
a = Anim("ult_tempo", TEMPO_TICKS)
# 발도 자세: 검을 허리 왼쪽으로 당겨 두 손으로 쥐고 멈춘다 (숨 쉬듯 미세하게)
a.track("rightArm", "pitch", [(0, -30), (6, -42)] + [(t, -42 - 2 * ((t // 20) % 2)) for t in range(20, TEMPO_TICKS - 6, 20)]
        + [(TEMPO_TICKS - 4, -42), (TEMPO_TICKS, -40)])
a.track("rightArm", "yaw", [(0, -4), (6, -62), (TEMPO_TICKS, -62)])
a.track("rightArm", "roll", [(0, 6), (6, 30), (TEMPO_TICKS, 30)])
a.track("leftArm", "pitch", [(0, -8), (6, -30), (TEMPO_TICKS, -30)])
a.track("leftArm", "yaw", [(0, 0), (6, 34), (TEMPO_TICKS, 34)])
a.track("leftArm", "roll", [(0, -6), (6, -4), (TEMPO_TICKS, -4)])
a.track("torso", "yaw", [(0, 0), (6, -22), (TEMPO_TICKS, -22)])
a.track("body", "pitch", [(0, 0), (6, 5), (TEMPO_TICKS, 5)])
legs(a, [(0, 0, 0), (6, -10, 10), (TEMPO_TICKS, -10, 10)])
ANIMS.append(a)

a = Anim("ult_tempo_flash", 14)
# 일섬: 허리에서 단숨에 뽑아 반대편까지 긋고 멈춘다
a.track("rightArm", "pitch", [(0, -42), (2, -100), (3, -98), (9, -96), (14, -30)])
a.track("rightArm", "yaw", [(0, -62), (2, 72), (3, 76), (9, 74), (14, -4)])
a.track("rightArm", "roll", [(0, 30), (2, -42), (9, -40), (14, 6)])
a.track("leftArm", "pitch", [(0, -30), (2, -18), (9, -16), (14, -8)])
a.track("leftArm", "yaw", [(0, 34), (2, -20), (14, 0)])
a.track("torso", "yaw", [(0, -22), (2, 34), (3, 36), (9, 34), (14, 0)])
a.track("body", "pitch", [(0, 5), (2, 7), (9, 6), (14, 0)])
legs(a, [(0, -10, 10), (2, -12, 12), (9, -12, 12), (14, 0, 0)])
ANIMS.append(a)

a = Anim("ult_absorb", 26)
# 왼손을 뻗어 블랙홀을 붙잡고, 오른손 검을 치켜든다
a.track("rightArm", "pitch", [(0, -30), (6, -160), (20, -164), (26, -30)])
a.track("rightArm", "yaw", [(0, -4), (6, -10), (20, -10), (26, -4)])
a.track("leftArm", "pitch", [(0, -8), (5, -96), (8, -100)] + wobble(-98, 3.0, 10, 20, 2) + [(26, -8)])
a.track("leftArm", "yaw", [(0, 0), (5, 12), (20, 12), (26, 0)])
a.track("leftArm", "roll", [(0, -6), (5, -2), (26, -6)])
a.track("body", "pitch", [(0, 0), (6, -4), (20, -5), (26, 0)])
legs(a, [(0, 0, 0), (6, -6, 6), (20, -6, 6), (26, 0, 0)])
ANIMS.append(a)


# ───────────────────────── 0.3.0: 추락 참격, 발도 일섬, Lv.5 두 번째 궁극기

a = Anim("plunge", 60)
# 공중에서 두 손으로 검을 거꾸로 쥐고 머리 위로 → 떨어지는 동안 그대로 (땅에 닿으면 plunge_land)
a.track("rightArm", "pitch", [(0, -30), (4, -176), (60, -174)])
a.track("rightArm", "yaw", [(0, -4), (4, 14), (60, 14)])
a.track("rightArm", "roll", [(0, 6), (4, 0), (60, 0)])
a.track("leftArm", "pitch", [(0, -8), (4, -170), (60, -168)])
a.track("leftArm", "yaw", [(0, 0), (4, -16), (60, -16)])
a.track("body", "pitch", [(0, 0), (4, -4), (60, -4)])
legs(a, [(0, 0, 0), (4, -12, 6), (60, -12, 6)])
ANIMS.append(a)

a = Anim("plunge_land", 16)
# 내리꽂고 웅크렸다가 천천히 일어선다
a.track("rightArm", "pitch", [(0, -174), (2, -32), (3, -24), (10, -26), (16, -30)])
a.track("rightArm", "yaw", [(0, 14), (2, 6), (16, -4)])
a.track("rightArm", "roll", [(0, 0), (2, 8), (16, 6)])
a.track("leftArm", "pitch", [(0, -168), (2, -30), (3, -22), (10, -24), (16, -8)])
a.track("leftArm", "yaw", [(0, -16), (2, -6), (16, 0)])
a.track("body", "pitch", [(0, -4), (2, 10), (10, 9), (16, 0)])
a.track("head", "pitch", [(0, 0), (2, -12), (10, -10), (16, 0)])
legs(a, [(0, -12, 6), (2, -12, 12), (10, -12, 12), (16, 0, 0)])
ANIMS.append(a)

a = Anim("iai", 14)
# 우클릭을 모아 둔 자세(허리 왼쪽)에서 앞으로 미끄러지며 단숨에 가로로 긋는다
a.track("rightArm", "pitch", [(0, -40), (2, -96), (3, -94), (9, -90), (14, -30)])
a.track("rightArm", "yaw", [(0, -58), (2, 70), (3, 74), (9, 70), (14, -4)])
a.track("rightArm", "roll", [(0, 28), (2, -36), (9, -34), (14, 6)])
a.track("leftArm", "pitch", [(0, -36), (2, -20), (9, -18), (14, -8)])
a.track("leftArm", "yaw", [(0, 30), (2, -24), (14, 0)])
a.track("torso", "yaw", [(0, -24), (2, 32), (3, 36), (9, 32), (14, 0)])
a.track("body", "pitch", [(0, 5), (2, 9), (9, 8), (14, 0)])
legs(a, [(0, -8, 8), (2, -12, 12), (9, -12, 12), (14, 0, 0)])
ANIMS.append(a)

a = Anim("ult2_fury", 40)
# 검을 하늘의 달로 곧게 치켜들고 버틴다 (낙인) → 30틱에 단숨에 내리벤다
a.track("rightArm", "pitch", [(0, -30), (8, -180)] + wobble(-180, 2.0, 10, 28, 3, grow=True)
        + [(30, -20), (31, -14), (36, -18), (40, -30)])
a.track("rightArm", "yaw", [(0, -4), (8, 0), (28, 0), (30, -20), (40, -4)])
a.track("rightArm", "roll", [(0, 6), (8, 0), (28, 0), (30, 10), (40, 6)])
a.track("leftArm", "pitch", [(0, -8), (8, -30), (28, -34), (30, -60), (36, -50), (40, -8)])
a.track("leftArm", "yaw", [(0, 0), (8, 30), (28, 30), (30, 10), (40, 0)])
a.track("leftArm", "roll", [(0, -6), (8, -28), (28, -28), (30, -10), (40, -6)])
a.track("head", "pitch", [(0, 0), (8, -30), (28, -32), (30, 10), (36, 8), (40, 0)])
a.track("body", "pitch", [(0, 0), (8, -5), (28, -6), (30, 9), (36, 8), (40, 0)])
legs(a, [(0, 0, 0), (8, -6, 6), (28, -6, 6), (30, -12, 12), (36, -12, 12), (40, 0, 0)])
ANIMS.append(a)

a = Anim("ult2_absorb", 40)
# 두 팔을 활짝 벌려 공허를 펼친 뒤, 검을 앞으로 겨눠 지평선을 붙잡는다
a.track("rightArm", "pitch", [(0, -30), (8, -94), (20, -96), (26, -90)] + wobble(-90, 2.0, 28, 36, 2) + [(40, -30)])
a.track("rightArm", "yaw", [(0, -4), (8, -70), (20, -72), (26, -8), (36, -8), (40, -4)])
a.track("rightArm", "roll", [(0, 6), (8, 20), (20, 22), (26, 6), (40, 6)])
a.track("leftArm", "pitch", [(0, -8), (8, -94), (20, -96), (26, -100)] + wobble(-100, 3.0, 28, 36, 2, phase=1.0) + [(40, -8)])
a.track("leftArm", "yaw", [(0, 0), (8, 70), (20, 72), (26, 14), (36, 14), (40, 0)])
a.track("leftArm", "roll", [(0, -6), (8, -20), (20, -22), (26, -6), (40, -6)])
a.track("head", "pitch", [(0, 0), (8, -14), (20, -16), (26, 0), (40, 0)])
a.track("body", "pitch", [(0, 0), (8, -6), (20, -7), (26, 3), (36, 3), (40, 0)])
legs(a, [(0, 0, 0), (8, -4, 4), (26, -9, 9), (36, -9, 9), (40, 0, 0)])
ANIMS.append(a)


def main():
    os.makedirs(OUT, exist_ok=True)
    for f in os.listdir(OUT):
        if f.endswith(".json"):
            os.remove(os.path.join(OUT, f))
    for anim in ANIMS:
        with open(os.path.join(OUT, anim.name + ".json"), "w", encoding="utf-8") as f:
            json.dump(anim.to_json(), f, indent=1)
    print("player animations:", ", ".join(a.name for a in ANIMS))


if __name__ == "__main__":
    main()
