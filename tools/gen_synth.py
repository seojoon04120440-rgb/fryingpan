"""스테이지 신디사이저 3D 모델·텍스처 (사용자 사진 참고, 상표 글자·로고 없음).

- synth_mini: 들고 다니는 미니 건반 (25건반, 백라이트 패드 8개, 노브 4개, 페이더 4개, 버튼 8개, LED).
  설계 좌표 4배 크기로 만들고(가로 30 = 실제 7.5픽셀) 손에 들 때 Java 가 0.25배로 줄인다. 앞(+Z)이 연주자 쪽, 위가 +Y.
- synth_stage: 펼친 61건반 스테이지 신디사이저 + X 자 스탠드 (블록 실제 크기). 의자 없이 서서 친다.
  연주자가 서는 곳 = 모델 (8, 0, STAND_Z), 앞(건반 쪽) = 모델 -Z. 몸 좌표 = (8 - x, 24 - y, z - STAND_Z) (목 원점, 바닥 y=24).
  건반 윗면 높이는 굽지 않는 팔 끝(약 10픽셀)이 닿는 곳: 몸 y ≈ 8.6 (바닥 위 15.4).
출력: models/item/synth_mini.json, synth_stage.json, textures/item/synth.png, items/stage_synth.json
사용법: python3 tools/gen_synth.py [미리보기.png]
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

import gen_guitar as g

ROOT = g.ROOT
TEX = 64
RNG = np.random.default_rng(6161)
MINI_SCALE = 0.25          # 미니 건반 설계 좌표 → 실제 (Java SynthProps 와 같다)
MINI_GRIP = (0.5, 1.1, 9.0)  # 왼손이 받쳐 드는 곳 (미니 설계 좌표: 왼쪽 가장자리 가운데)
STAND_Z = 12.0
KEY_TOP = 15.4             # 흰 건반 윗면 높이 (모델 y)
KEY_FRONT = 7.7            # 흰 건반 앞 끝 (모델 z)
KEY_LEN = 5.0
KEY_X0, KEY_X1 = -6.0, 22.0  # 61건반 (흰 건반 36개)

SW = {}
NAMES = ["body", "panel", "white", "white_side", "black", "pad", "pad_lit", "knob", "fader", "screen", "screen_lit",
         "accent", "metal", "rubber", "led", "button"]
for i, n in enumerate(NAMES):
    SW[n] = ((i % 8) * 8, (i // 8) * 8)


def paint():
    img = np.zeros((TEX, TEX, 4), np.float32)

    def fill(name, rgb, noise, grad=0.0):
        x, y = SW[name]
        block = np.array(rgb, np.float32)[None, None, :] + RNG.normal(0, noise, (8, 8, 1))
        if grad:
            block += np.linspace(grad, -grad, 8)[:, None, None]
        img[y:y + 8, x:x + 8, :3] = np.clip(block, 0, 255)
        img[y:y + 8, x:x + 8, 3] = 255

    fill("body", (26, 26, 30), 2)            # 무광 검정 섀시
    fill("panel", (34, 34, 40), 2, 3)        # 윗판 (살짝 밝은 검정)
    fill("white", (238, 236, 230), 2, 4)     # 흰 건반
    fill("white_side", (200, 198, 192), 3)
    fill("black", (16, 16, 18), 2, 3)        # 검은 건반 (광택)
    fill("pad", (196, 198, 204), 3)          # 고무 패드
    fill("pad_lit", (236, 244, 255), 3)      # 백라이트 켜진 패드 (하얀 빛)
    fill("knob", (44, 44, 48), 4)
    fill("fader", (210, 212, 218), 4)
    fill("screen", (14, 22, 40), 3)          # 화면 (꺼진 남색)
    fill("screen_lit", (70, 150, 230), 10)   # 화면 (켜진 파랑)
    fill("accent", (40, 110, 220), 6)        # 파란 큰 다이얼
    fill("metal", (30, 30, 34), 3)           # 스탠드 (검정 분체 도장)
    fill("rubber", (12, 12, 12), 2)
    fill("led", (230, 60, 50), 10)
    fill("button", (120, 122, 128), 4)
    return Image.fromarray(img.astype(np.uint8), "RGBA")


def uv(name):
    x, y = SW[name]
    return [round((x + 1) / 4, 4), round((y + 1) / 4, 4), round((x + 7) / 4, 4), round((y + 7) / 4, 4)]


class Model:
    def __init__(self):
        self.elements = []

    def box(self, frm, to, faces, rotation=None):
        f = [min(a, b) for a, b in zip(frm, to)]
        t = [max(a, b) for a, b in zip(frm, to)]
        if any(b - a < 1e-3 for a, b in zip(f, t)):
            return
        if isinstance(faces, str):
            faces = {k: faces for k in ("north", "south", "east", "west", "up", "down")}
        el = {"from": [round(v, 4) for v in f], "to": [round(v, 4) for v in t],
              "faces": {k: {"uv": uv(v), "texture": "#t"} for k, v in faces.items() if v}}
        if rotation:
            axis, angle, origin = rotation
            el["rotation"] = {"axis": axis, "angle": angle, "origin": [round(v, 4) for v in origin]}
        self.elements.append(el)

    def knob(self, cx, cz, y0, r, h, name="knob", cap="button"):
        """원기둥 노브: 판 두 장을 겹쳐 팔각형처럼"""
        self.box((cx - r, y0, cz - r * 0.42), (cx + r, y0 + h, cz + r * 0.42), name)
        self.box((cx - r * 0.42, y0, cz - r), (cx + r * 0.42, y0 + h, cz + r), name)
        self.box((cx - r * 0.75, y0, cz - r * 0.75), (cx + r * 0.75, y0 + h, cz + r * 0.75), name,
                 ("y", 45, (cx, y0, cz)))
        self.box((cx - 0.12 * r, y0 + h, cz - r * 0.85), (cx + 0.12 * r, y0 + h + 0.05, cz - r * 0.2), cap)


WHITE_PATTERN = [0, 2, 4, 5, 7, 9, 11]       # 한 옥타브의 흰 건반 (C D E F G A B)
BLACK_AFTER = {0, 1, 3, 4, 5}                 # 이 흰 건반 뒤에 검은 건반 (C# D# F# G# A#)


def keys(m, x0, x1, white_count, front, length, top, black_len, gap, start_index=0):
    """front 에서 -Z 쪽(뒤)으로 length 만큼 흰 건반. 미니 건반은 반대 방향이라 length 를 음수로 준다."""
    w = (x1 - x0) / white_count
    back = front - length
    for i in range(white_count):
        a = x0 + i * w + gap / 2
        b = x0 + (i + 1) * w - gap / 2
        m.box((a, top - 1.0 * abs(length) / 5.0, back), (b, top, front),
              {"up": "white", "north": "white_side", "south": "white_side", "east": "white_side", "west": "white_side"})
    for i in range(white_count - 1):
        if (start_index + i) % 7 in BLACK_AFTER:
            cx = x0 + (i + 1) * w
            bw = w * 0.58
            bf = back + (black_len if length > 0 else -black_len)
            m.box((cx - bw / 2, top, back), (cx + bw / 2, top + 0.45 * abs(length) / 5.0, bf), "black")


# ---------------------------------------------------------------- 미니 건반 (설계 좌표, 4배)

def build_mini():
    m = Model()
    # 섀시: 30 × 18, 두께 2.2 (앞 +Z)
    m.box((0, 0, 0), (30, 2.0, 18), {"up": "panel", "down": "body", "north": "body", "south": "body", "east": "body",
                                    "west": "body"})
    m.box((0.3, 2.0, 0.3), (29.7, 2.2, 0.8), "body")                         # 뒤쪽 테두리
    # 25건반 (흰 15개): 오른쪽 앞, 앞 끝 z 17.6 에서 뒤로 8.4
    keys(m, 9.2, 29.6, 15, 17.6, 8.4, 2.9, 5.2, 0.14)
    m.box((9.0, 2.0, 9.0), (29.8, 2.25, 9.3), "body")                         # 건반 뒤 턱
    # 패드 8개 (2줄 × 4): 오른쪽 뒤, 백라이트
    for row in range(2):
        for col in range(4):
            x = 15.4 + col * 3.6
            z = 1.0 + row * 3.8
            lit = (row + col) % 3 == 0
            m.box((x, 2.0, z), (x + 3.2, 2.7, z + 3.3), {"up": "pad_lit" if lit else "pad", "north": "pad",
                                                         "south": "pad", "east": "pad", "west": "pad"})
    # 노브 4개 (왼쪽 뒤), 페이더 4개 (그 아래), 버튼 8개 (왼쪽 앞), LED 줄
    for i in range(4):
        m.knob(1.9 + i * 2.2, 2.6, 2.0, 0.85, 1.1)
        cx = 1.9 + i * 2.2
        m.box((cx - 0.18, 2.0, 5.0), (cx + 0.18, 2.08, 10.0), "rubber")          # 페이더 홈
        z = 6.2 + (i * 1.3) % 3.0
        m.box((cx - 0.6, 2.0, z), (cx + 0.6, 2.8, z + 0.9), "fader")
    for i in range(8):
        x = 0.9 + (i % 4) * 2.1
        z = 11.6 + (i // 4) * 2.4
        m.box((x, 2.0, z), (x + 1.5, 2.45, z + 1.5), "button")
    for i in range(4):
        m.box((1.2 + i * 2.1, 2.0, 16.6), (1.7 + i * 2.1, 2.2, 17.1), "led" if i == 0 else "button")
    # 바닥 고무발
    for x, z in ((1, 1), (28, 1), (1, 16), (28, 16)):
        m.box((x, -0.25, z), (x + 1.2, 0.0, z + 1.2), "rubber")
    return m.elements


# ---------------------------------------------------------------- 스테이지 신디사이저 + X 스탠드 (실제 크기)

def build_stage():
    m = Model()
    kb = KEY_TOP - 2.2              # 섀시 바닥
    back = KEY_FRONT - KEY_LEN      # 건반 뒤 끝
    panel_back = back - 5.4
    left, right = KEY_X0 - 1.6, KEY_X1 + 1.6
    # 섀시: 건반 아래 몸통 + 뒤쪽 윗판(조금 높다) + 양쪽 끝 볼
    m.box((left, kb, panel_back), (right, KEY_TOP - 1.0, KEY_FRONT + 0.6), "body")
    m.box((left, KEY_TOP - 1.0, panel_back), (right, KEY_TOP + 0.55, back), {"up": "panel", "north": "body",
                                                                             "south": "body", "east": "body",
                                                                             "west": "body", "down": "body"})
    for x0, x1 in ((left, KEY_X0), (KEY_X1, right)):
        m.box((x0, KEY_TOP - 1.0, back), (x1, KEY_TOP + 0.75, KEY_FRONT + 0.6), "body")
    m.box((left, kb, KEY_FRONT + 0.2), (right, KEY_TOP - 1.05, KEY_FRONT + 0.6), "body")      # 앞 레일
    # 61건반: C 부터 (흰 36개)
    keys(m, KEY_X0, KEY_X1, 36, KEY_FRONT, KEY_LEN, KEY_TOP, 3.1, 0.06)
    # 윗판: 왼쪽 노브 줄과 슬라이더, 가운데 화면, 오른쪽 큰 파란 다이얼과 버튼
    top = KEY_TOP + 0.55
    pz = (back + panel_back) / 2
    for i in range(4):
        m.knob(-3.6 + i * 1.6, back - 1.3, top, 0.45, 0.55)
        x = -3.6 + i * 1.6
        m.box((x - 0.1, top, back - 4.6), (x + 0.1, top + 0.05, back - 2.6), "rubber")
        m.box((x - 0.35, top, back - 3.9 + 0.3 * i), (x + 0.35, top + 0.4, back - 3.5 + 0.3 * i), "fader")
    m.box((4.6, top, pz - 1.6), (11.4, top + 0.12, pz + 1.6), "screen")
    m.box((5.0, top + 0.12, pz - 1.3), (11.0, top + 0.14, pz + 1.3), "screen_lit")
    m.box((5.6, top + 0.14, pz - 0.9), (8.2, top + 0.16, pz - 0.5), "white")                # 화면 속 글씨줄처럼
    m.box((5.6, top + 0.14, pz + 0.1), (10.2, top + 0.16, pz + 0.3), "screen")
    m.knob(13.6, pz, top, 1.0, 0.7, "accent", "white")
    for i in range(6):
        x = 15.6 + (i % 3) * 1.3
        z = pz - 1.2 + (i // 3) * 1.4
        m.box((x, top, z), (x + 0.9, top + 0.25, z + 0.8), "button" if i != 2 else "led")
    for i in range(8):
        m.box((0.6 + i * 0.9, top, back - 0.9), (1.2 + i * 0.9, top + 0.2, back - 0.4), "button")
    m.box((-7.2, KEY_TOP - 1.0, KEY_FRONT - 4.0), (-6.4, KEY_TOP + 0.3, KEY_FRONT - 1.4), "knob")
    # 고무발
    for x in (left + 1.0, right - 2.0):
        for z in (panel_back + 0.5, KEY_FRONT - 0.6):
            m.box((x, kb - 0.3, z), (x + 1.0, kb, z + 1.0), "rubber")
    # X 스탠드: 두 겹 X (가운데 축에서 교차), 바닥 받침 2개, 위 받침팔 2개
    zc = (KEY_FRONT + panel_back) / 2
    arm_y = kb - 0.3
    foot_y = 0.9
    half = (arm_y - foot_y) / 2
    cx, cy = 8.0, foot_y + half
    L = 2 * half * math.sqrt(2) + 0.6
    for dz in (-0.75, 0.75):
        for ang in (45, -45):
            m.box((cx - L / 2, cy - 0.42, zc + dz - 0.42), (cx + L / 2, cy + 0.42, zc + dz + 0.42), "metal",
                  ("z", ang, (cx, cy, zc + dz)))
    m.knob(cx, zc, cy - 0.5, 0.6, 1.0, "rubber", "metal")                                     # 축 (옆에서)
    m.box((cx - 0.55, cy - 0.55, zc - 1.6), (cx + 0.55, cy + 0.55, zc + 1.6), "metal")
    m.box((cx - 0.3, cy - 0.3, zc + 1.6), (cx + 0.3, cy + 0.3, zc + 3.0), "rubber")        # 높이 조절 손잡이
    for x in (cx - half, cx + half):
        m.box((x - 0.5, 0.0, zc - 5.0), (x + 0.5, foot_y, zc + 5.0), "metal")                # 바닥 받침
        for z in (zc - 5.6, zc + 5.0):
            m.box((x - 0.6, 0.0, z), (x + 0.6, 0.9, z + 0.6), "rubber")
        m.box((x - 0.45, arm_y - 0.8, zc - 4.8), (x + 0.45, arm_y, zc + 4.8), "metal")       # 위 받침팔
        for z in (zc - 5.2, zc + 4.8):
            m.box((x - 0.55, arm_y - 0.9, z), (x + 0.55, arm_y + 0.4, z + 0.5), "rubber")
    return m.elements


def bounds(els):
    pts = np.array([e["from"] for e in els] + [e["to"] for e in els])
    return pts.min(0), pts.max(0)


def display_for(els):
    import gen_drums
    return gen_drums.display_for(els, (35, -30, 0))     # 건반·패드가 있는 앞(+Z)과 윗면이 보이게


def main():
    tex = paint()
    tex.save(os.path.join(ROOT, "textures", "item", "synth.png"))
    t = {"t": "soundwave:item/synth", "particle": "soundwave:item/synth"}
    mini = build_mini()
    stage = build_stage()
    for els in (mini, stage):
        g.check(els)
    mm = g.model(t, mini, display_for(mini))
    mm["gui_light"] = "side"
    g.write_json("models/item/synth_mini.json", mm)
    g.write_json("models/item/synth_stage.json", g.model(t, stage))
    ref = lambda name: {"type": "minecraft:model", "model": "soundwave:item/" + name}   # noqa: E731
    g.write_json("items/stage_synth.json", {"model": {
        "type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
        "entries": [{"threshold": 1, "model": ref("synth_stage")}, {"threshold": 2, "model": ref("synth_mini")}],
        "fallback": {
            "type": "minecraft:select", "property": "minecraft:display_context",
            "cases": [{"when": ["thirdperson_righthand", "thirdperson_lefthand", "head", "firstperson_righthand",
                                "firstperson_lefthand"], "model": {"type": "minecraft:empty"}}],
            "fallback": ref("synth_mini")}}})
    print("mini", len(mini), bounds(mini), "stage", len(stage), bounds(stage))
    if len(sys.argv) > 1:
        import preview
        flip = np.diag([1.0, 1.0, 1.0])
        out = Image.new("RGB", (1040, 920))
        q1 = preview.element_quads(stage, tex)
        q2 = preview.element_quads(mini, tex)
        views = [(q1, preview.rot_matrix("x", 25) @ preview.rot_matrix("y", 180 + 20), 13, (8, 8, 3)),
                 (q1, preview.rot_matrix("x", 40) @ preview.rot_matrix("y", -15), 13, (8, 8, 3)),
                 (q2, preview.rot_matrix("x", 45) @ preview.rot_matrix("y", 0), 14, (15, 1, 9)),
                 (q1, preview.rot_matrix("y", 90), 13, (8, 8, 3))]
        for i, (q, v, sc, c) in enumerate(views):
            out.paste(preview.render(q, v @ flip, size=(520, 460), scale=sc, center=c), ((i % 2) * 520, (i // 2) * 460))
        out.save(sys.argv[1])


if __name__ == "__main__":
    main()
