"""DJ 컨트롤러 & 런치패드 3D 모델·텍스처 (사용자 사진 참고, 상표 글자·로고 없음).

- dj_pad: 들고 다니는 8x8 그리드 런치패드 (64패드는 열마다 색이 다른 백라이트, 네 변에 둥근 버튼, 앞면 주황 띠).
  설계 좌표 4배 크기 (가로 32 = 실제 8픽셀), 손에 들 때 Java 가 0.25배. 앞(+Z)이 연주자 쪽, 위가 +Y.
- dj_deck: 펼친 듀얼 조그 휠 DJ 컨트롤러 + 스탠드 + 뒤쪽 노트북 받침 (블록 실제 크기).
  연주자가 서는 곳 = 모델 (8, 0, STAND_Z = 13), 앞(컨트롤러 쪽) = 모델 -Z. 몸 좌표 = (8 - x, 24 - y, z - STAND_Z).
  두 조그 휠(은빛 테 + 플래터), 가운데 믹서 (EQ 노브, 필터, VU LED, 채널 페이더 둘, 크로스페이더), 덱마다 퍼포먼스 패드 8개,
  템포 슬라이더, 재생·큐 버튼. 플래터는 따로 그려 돌린다 (dj_platter).
출력: models/item/dj_pad.json, dj_deck.json, dj_platter.json, textures/item/dj.png, items/dj_controller.json
사용법: python3 tools/gen_dj.py [미리보기.png]
"""
import os
import sys

import numpy as np
from PIL import Image

import gen_guitar as g

ROOT = g.ROOT
TEX = 64
RNG = np.random.default_rng(8181)
PAD_K = 0.9                      # 32 칸으로 그린 런치패드를 모델 범위(32 미만)에 넣으려고 0.9배
PAD_SCALE = 0.25 / PAD_K         # 그래서 손에 들 때는 0.2778배 (실제 가로 8픽셀)
PAD_GRIP = (0.5 * PAD_K, 1.3 * PAD_K, 16.0 * PAD_K)   # 왼손이 받쳐 드는 곳 (왼쪽 가장자리 가운데 아래)
STAND_Z = 13.0                   # 굽지 않는 팔 끝(약 10픽셀)이 조그·패드·페이더에 닿는 거리
DECK_TOP = 13.4                  # 컨트롤러 윗면 높이 (모델 y)
DECK_X0, DECK_X1 = -4.6, 20.6
DECK_Z0, DECK_Z1 = -0.4, 8.8     # 뒤 → 앞 (연주자 쪽)
JOGS = ((1.4, 4.3), (14.6, 4.3))
JOG_R = 3.6
PLATTER_R = 3.25
CH_X = (6.8, 9.2)                # 믹서 채널 둘
GRID_COLORS = ["blue", "orange", "magenta", "yellow", "cyan", "blue2", "sky", "green"]

NAMES = ["body", "panel", "rim", "platter", "screen", "screen_lit", "knob", "fader", "button", "led", "metal", "rubber",
         "laptop", "laptop_lit", "strip", "white", "blue", "orange", "magenta", "yellow", "cyan", "blue2", "sky", "green",
         "red", "purple", "led_g", "led_y", "groove"]
SW = {n: ((i % 8) * 8, (i // 8) * 8) for i, n in enumerate(NAMES)}


def paint():
    img = np.zeros((TEX, TEX, 4), np.float32)

    def fill(name, rgb, noise, pattern=None):
        x, y = SW[name]
        block = np.array(rgb, np.float32)[None, None, :] + RNG.normal(0, noise, (8, 8, 1))
        yy, xx = np.mgrid[0:8, 0:8]
        if pattern == "lit":       # 패드 백라이트: 가운데가 밝다
            block += (np.exp(-((xx - 3.5) ** 2 + (yy - 3.5) ** 2) / 10.0) * 40)[:, :, None]
        elif pattern == "grooves":  # 플래터 결
            block += ((xx % 2) * 10)[:, :, None]
        elif pattern == "brush":   # 은빛 헤어라인
            block += (np.sin(yy * 2.1) * 8)[:, :, None]
        img[y:y + 8, x:x + 8, :3] = np.clip(block, 0, 255)
        img[y:y + 8, x:x + 8, 3] = 255

    fill("body", (22, 22, 26), 2)
    fill("panel", (32, 32, 38), 2)
    fill("rim", (196, 200, 208), 5, "brush")
    fill("platter", (28, 28, 32), 2, "grooves")
    fill("screen", (12, 16, 26), 2)
    fill("screen_lit", (90, 160, 255), 10, "lit")
    fill("knob", (40, 40, 46), 3)
    fill("fader", (214, 216, 222), 4)
    fill("button", (70, 72, 80), 3)
    fill("led", (240, 70, 60), 8)
    fill("metal", (28, 28, 32), 3)
    fill("rubber", (12, 12, 12), 2)
    fill("laptop", (180, 184, 192), 4, "brush")
    fill("laptop_lit", (40, 44, 70), 6, "lit")
    fill("strip", (240, 120, 30), 6)
    fill("white", (236, 236, 240), 3)
    for name, rgb in (("blue", (60, 120, 255)), ("orange", (255, 120, 30)), ("magenta", (230, 60, 230)),
                      ("yellow", (240, 230, 60)), ("cyan", (60, 230, 220)), ("blue2", (90, 160, 255)),
                      ("sky", (170, 220, 255)), ("green", (60, 220, 90)), ("red", (240, 50, 60)),
                      ("purple", (150, 80, 255))):
        fill(name, rgb, 5, "lit")
    fill("led_g", (80, 240, 90), 6)
    fill("led_y", (250, 220, 60), 6)
    fill("groove", (14, 14, 16), 1)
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

    def disc(self, cx, cz, y0, r, h, name, top=None):
        """원판: 긴 판 넷 (둘은 45도) 을 겹쳐 16각형처럼"""
        faces = {s: name for s in ("north", "south", "east", "west", "down")}
        faces["up"] = top or name
        k = 0.414
        for rot in (None, ("y", 45, (cx, y0, cz))):
            self.box((cx - r, y0, cz - r * k), (cx + r, y0 + h, cz + r * k), faces, rot)
            self.box((cx - r * k, y0, cz - r), (cx + r * k, y0 + h, cz + r), faces, rot)

    def knob(self, cx, cz, y0, r, h, name="knob", cap="white"):
        self.disc(cx, cz, y0, r, h, name)
        self.box((cx - 0.12 * r, y0 + h, cz - r * 0.85), (cx + 0.12 * r, y0 + h + 0.04, cz - r * 0.2), cap)


# ---------------------------------------------------------------- 런치패드 (설계 좌표 4배)

def build_pad():
    m = Model()
    m.box((0, 0, 0), (32, 2.2, 32), {"up": "panel", "down": "body", "north": "body", "south": "strip", "east": "body",
                                     "west": "body"})
    m.box((0.2, 0.0, 31.9), (31.8, 0.7, 32.15), "strip")                    # 앞면 아래 주황 띠
    pitch, size, start = 3.1, 2.7, 3.6
    for row in range(8):
        for col in range(8):
            x = start + col * pitch
            z = start + row * pitch
            c = GRID_COLORS[col]
            m.box((x, 2.2, z), (x + size, 2.75, z + size), {"up": c, "north": c, "south": c, "east": c, "west": c})
    for i in range(8):     # 네 변의 둥근 버튼 (위 줄, 아래 줄, 왼쪽 줄, 오른쪽 줄)
        c = start + i * pitch + size / 2
        for (x, z), name in (((c, 1.8), "button"), ((c, 30.2), "button"), ((1.8, c), "green" if i % 2 else "button"),
                             ((30.2, c), "button")):
            m.disc(x, z, 2.2, 0.85, 0.35, "button", name)
    m.disc(1.8, 30.2, 2.2, 0.85, 0.4, "red")                               # 녹음 버튼
    for x, z in ((1, 1), (29.8, 1), (1, 29.8), (29.8, 29.8)):
        m.box((x, -0.25, z), (x + 1.2, 0.0, z + 1.2), "rubber")
    for e in m.elements:
        e["from"] = [round(v * PAD_K, 4) for v in e["from"]]
        e["to"] = [round(v * PAD_K, 4) for v in e["to"]]
        if "rotation" in e:
            e["rotation"]["origin"] = [round(v * PAD_K, 4) for v in e["rotation"]["origin"]]
    return m.elements


# ---------------------------------------------------------------- DJ 덱 + 스탠드 + 노트북 (실제 크기)

def build_deck():
    m = Model()
    top = DECK_TOP
    bottom = top - 1.8
    m.box((DECK_X0, bottom, DECK_Z0), (DECK_X1, top, DECK_Z1), {"up": "panel", "down": "body", "north": "body",
                                                               "south": "body", "east": "body", "west": "body"})
    m.box((DECK_X0 + 0.2, bottom + 0.3, DECK_Z1), (DECK_X1 - 0.2, top - 0.4, DECK_Z1 + 0.15), "button")   # 앞면 단자
    # 조그 휠: 은빛 테 + 어두운 우물 (플래터는 dj_platter 를 따로 돌려 그린다)
    for cx, cz in JOGS:
        m.disc(cx, cz, top - 0.05, JOG_R + 0.25, 0.35, "rim")
        m.disc(cx, cz, top + 0.3, JOG_R - 0.05, 0.08, "groove")
        m.box((cx - 0.15, top, cz + JOG_R + 0.35), (cx + 0.15, top + 0.4, cz + JOG_R + 0.6), "white")   # 기준 표시
        # 퍼포먼스 패드 8개 (2줄 × 4): 조그 앞
        for row in range(2):
            for col in range(4):
                x = cx - 2.5 + col * 1.3
                z = DECK_Z1 - 2.0 + row * 0.9
                c = ("red", "orange", "blue", "purple")[col] if row == 0 else ("green", "cyan", "yellow", "magenta")[col]
                m.box((x, top, z), (x + 1.1, top + 0.22, z + 0.75), {"up": c, "north": "rubber", "south": "rubber",
                                                                      "east": "rubber", "west": "rubber"})
    # 덱 바깥쪽: 템포 슬라이더 + 재생·큐 버튼
    for x in (DECK_X0 + 0.7, DECK_X1 - 0.7):
        m.box((x - 0.12, top, 1.6), (x + 0.12, top + 0.04, 6.6), "groove")
        m.box((x - 0.45, top, 3.6), (x + 0.45, top + 0.45, 4.2), "fader")
        for i, name in enumerate(("led_g", "led_y")):
            m.disc(x, DECK_Z1 - 1.6 + i * 1.0, top, 0.38, 0.22, "button", name)
    # 가운데 믹서
    for i, cx in enumerate(CH_X):
        for k, z in enumerate((0.7, 1.6, 2.5)):
            m.knob(cx, z, top, 0.34, 0.45)
        m.knob(cx, 4.1, top, 0.42, 0.5, "knob", "blue" if i == 0 else "orange")            # 필터
        m.box((cx - 0.1, top, 5.0), (cx + 0.1, top + 0.04, 7.2), "groove")                 # 채널 페이더 홈
        m.box((cx - 0.42, top, 5.8 + 0.5 * i), (cx + 0.42, top + 0.5, 6.2 + 0.5 * i), "fader")
    for k in range(8):                                                                     # VU LED
        name = "led" if k < 2 else "led_y" if k < 4 else "led_g"
        m.box((7.8, top, 0.6 + k * 0.45), (8.2, top + 0.08, 0.9 + k * 0.45), name)
    m.box((6.4, top, 7.75), (9.6, top + 0.04, 7.95), "groove")                             # 크로스페이더
    m.box((7.6, top, 7.45), (8.4, top + 0.5, 8.25), "fader")
    m.box((6.0, top, -0.2), (10.0, top + 0.1, 0.35), "screen_lit")                         # 작은 화면 줄
    for x in (DECK_X0 + 1.0, DECK_X1 - 2.0):                                               # 고무발
        for z in (DECK_Z0 + 0.4, DECK_Z1 - 1.4):
            m.box((x, bottom - 0.25, z), (x + 1.0, bottom, z + 1.0), "rubber")
    # 스탠드: 양쪽 옆 기둥 + 바닥 받침 + 위 받침팔 + 뒤 가로대
    sb = bottom - 0.25
    for x in (DECK_X0 + 1.2, DECK_X1 - 1.2):
        m.box((x - 0.45, 0.8, 3.6), (x + 0.45, sb, 4.5), "metal")
        m.box((x - 0.5, 0.0, -1.6), (x + 0.5, 0.8, 9.6), "metal")
        for z in (-1.8, 9.2):
            m.box((x - 0.6, 0.0, z), (x + 0.6, 0.6, z + 0.6), "rubber")
        m.box((x - 0.45, sb - 0.8, DECK_Z0 + 0.4), (x + 0.45, sb, DECK_Z1 - 0.4), "metal")
        # 노트북 받침 팔 (뒤로 올라간다)
        m.box((x - 0.35, sb - 0.8, -2.4), (x + 0.35, top + 3.4, -1.7), "metal")
    m.box((DECK_X0 + 1.2, 6.0, 3.7), (DECK_X1 - 1.2, 6.8, 4.4), "metal")
    shelf = top + 3.4
    m.box((DECK_X0 + 0.8, shelf - 0.35, -4.6), (DECK_X1 - 0.8, shelf, -1.4), "metal")
    # 노트북 (상표 없음): 바닥판 + 키보드 + 열린 화면 (연주자 쪽이 화면)
    lx0, lx1 = 3.0, 13.0
    m.box((lx0, shelf, -4.4), (lx1, shelf + 0.4, -1.4), "laptop")
    m.box((lx0 + 0.6, shelf + 0.4, -4.1), (lx1 - 0.6, shelf + 0.45, -2.5), "groove")
    m.box((lx0, shelf + 0.4, -4.8), (lx1, shelf + 6.4, -4.4), {"south": "laptop_lit", "north": "laptop", "east": "laptop",
                                                               "west": "laptop", "up": "laptop", "down": "laptop"})
    for k, c in enumerate(("blue", "orange", "green", "magenta")):                         # 화면 속 파형 줄
        m.box((lx0 + 0.8, shelf + 1.2 + k * 1.2, -4.38), (lx1 - 0.8, shelf + 1.5 + k * 1.2, -4.36), c)
    return m.elements


def build_platter():
    """조그 플래터 (가운데 = (8, 0, 8), 윗면 y 0.5): 홈 결 + 가운데 화면 + 하얀 표시줄"""
    m = Model()
    m.disc(8, 8, 0.0, PLATTER_R, 0.45, "platter")
    m.disc(8, 8, 0.45, 1.15, 0.08, "screen_lit")
    m.box((8.0 + 1.35, 0.45, 7.82), (8.0 + PLATTER_R - 0.2, 0.52, 8.18), "white")
    return m.elements


def bounds(els):
    pts = np.array([e["from"] for e in els] + [e["to"] for e in els])
    return pts.min(0), pts.max(0)


def main():
    import gen_drums
    tex = paint()
    tex.save(os.path.join(ROOT, "textures", "item", "dj.png"))
    t = {"t": "soundwave:item/dj", "particle": "soundwave:item/dj"}
    pad, deck, platter = build_pad(), build_deck(), build_platter()
    for els in (pad, deck, platter):
        g.check(els)
    pm = g.model(t, pad, gen_drums.display_for(pad, (35, -30, 0)))
    pm["gui_light"] = "side"
    g.write_json("models/item/dj_pad.json", pm)
    g.write_json("models/item/dj_deck.json", g.model(t, deck))
    g.write_json("models/item/dj_platter.json", g.model(t, platter))
    ref = lambda name: {"type": "minecraft:model", "model": "soundwave:item/" + name}   # noqa: E731
    g.write_json("items/dj_controller.json", {"model": {
        "type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
        "entries": [{"threshold": 1, "model": ref("dj_deck")}, {"threshold": 2, "model": ref("dj_pad")},
                    {"threshold": 3, "model": ref("dj_platter")}],
        "fallback": {
            "type": "minecraft:select", "property": "minecraft:display_context",
            "cases": [{"when": ["thirdperson_righthand", "thirdperson_lefthand", "head", "firstperson_righthand",
                                "firstperson_lefthand"], "model": {"type": "minecraft:empty"}}],
            "fallback": ref("dj_pad")}}})
    print("pad", len(pad), bounds(pad), "deck", len(deck), bounds(deck), "platter", len(platter))
    if len(sys.argv) > 1:
        import preview
        out = Image.new("RGB", (1040, 920))
        qp = preview.element_quads(pad, tex)
        qd = preview.element_quads(deck, tex)
        for cx, cz in JOGS:
            qd += preview.element_quads(platter, tex,
                                        lambda c, cx=cx, cz=cz: c + np.array([cx - 8.0, DECK_TOP + 0.3, cz - 8.0]))
        views = [(qp, preview.rot_matrix("x", 40) @ preview.rot_matrix("y", 200), 13, (14, 1, 14)),
                 (qd, preview.rot_matrix("x", 35) @ preview.rot_matrix("y", 180), 15, (8, 14, 4)),
                 (qd, preview.rot_matrix("x", 15) @ preview.rot_matrix("y", 140), 12, (8, 11, 4)),
                 (qd, preview.rot_matrix("x", 70) @ preview.rot_matrix("y", 180), 15, (8, 14, 4))]
        for i, (q, v, sc, c) in enumerate(views):
            out.paste(preview.render(q, v, size=(520, 460), scale=sc, center=c), ((i % 2) * 520, (i // 2) * 460))
        out.save(sys.argv[1])


if __name__ == "__main__":
    main()
