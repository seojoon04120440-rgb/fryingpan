"""콘서트 바이올린·활·송진 3D 모델 (사용자 사진: 붉은 호박색 니스의 클래식 바이올린, 상표 없음).

설계 좌표는 2배 크기(손에 들 때 Java 가 0.5배): 바이올린 길이 30 (= 실제 15픽셀), 활 37 (= 18.5픽셀).
바이올린: 긴 축 -Z 쪽이 스크롤(머리), +Z 쪽이 꼬리(엔드핀), 윗판이 +Y, 가운데 x = 8. 스크롤 쪽을 보며 오른쪽(+X)이 E 현.
활: 프로그(손잡이)가 +Z, 팁이 -Z, 스틱 위(+Y)·말털 아래(-Y).
출력: models/item/violin.json, violin_bow.json, violin_rosin.json, violin_icon.json, textures/item/violin.png,
items/concert_violin.json
사용법: python3 tools/gen_violin.py [미리보기.png]
"""
import math
import os
import sys

import numpy as np
from PIL import Image

import gen_guitar as g

ROOT = g.ROOT
TEX = 64
RNG = np.random.default_rng(1715)
SCALE = 0.5

SW = {}
NAMES = ["top", "back", "rib", "edge", "ebony", "maple", "bridge", "string", "gold", "fhole", "scroll", "silver",
         "hair", "stick", "pearl", "rosin"]
for i, n in enumerate(NAMES):
    SW[n] = ((i % 8) * 8, (i // 8) * 8)


def paint():
    img = np.zeros((TEX, TEX, 4), np.float32)

    def fill(name, rgb, noise, grain=None, flame=False):
        x, y = SW[name]
        block = np.array(rgb, np.float32)[None, None, :] + RNG.normal(0, noise, (8, 8, 1))
        if grain == "v":      # 가문비나무 윗판: 세로 결
            block += (np.sin(np.arange(8) * 2.4)[None, :, None] * 9)
        if flame:             # 단풍나무 뒤판: 비스듬한 불꽃무늬
            yy, xx = np.mgrid[0:8, 0:8]
            block += (np.sin((xx + yy * 0.6) * 1.6)[:, :, None] * 14)
        img[y:y + 8, x:x + 8, :3] = np.clip(block, 0, 255)
        img[y:y + 8, x:x + 8, 3] = 255

    fill("top", (150, 62, 26), 5, grain="v")       # 붉은 호박색 니스 (윗판)
    fill("back", (160, 74, 30), 5, flame=True)      # 뒤판 (불꽃무늬 단풍)
    fill("rib", (140, 58, 24), 5, flame=True)       # 옆판
    fill("edge", (70, 30, 14), 4)                   # 가장자리 퍼플링 (짙은 선)
    fill("ebony", (20, 18, 18), 2)                  # 흑단 (지판·줄감개·턱받침·테일피스)
    fill("maple", (176, 104, 50), 5)                # 목 (니스 얇게)
    fill("bridge", (226, 196, 150), 5)              # 브리지 (밝은 단풍)
    fill("string", (205, 205, 212), 4)              # 현
    fill("gold", (214, 172, 70), 6)                 # 미세 조율기
    fill("fhole", (24, 12, 8), 2)                   # F홀 속
    fill("scroll", (136, 56, 22), 6)
    fill("silver", (200, 202, 210), 6)
    fill("hair", (236, 230, 214), 3)                # 활 말털
    fill("stick", (96, 44, 22), 4)                  # 활 스틱 (페르남부코)
    fill("pearl", (236, 240, 246), 8)
    fill("rosin", (206, 140, 52), 6)                # 송진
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


# ---------------------------------------------------------------- 바이올린

TAIL_Z, NECK_Z = 15.0, -3.0          # 몸통 (꼬리 → 목)
NUT_Z = -9.6
PEG_Z1 = -12.6
SCROLL_Z = -15.4
BRIDGE_Z = 6.4
STRING_X = (-1.65, -0.55, 0.55, 1.65)   # G D A E (스크롤을 보며 왼쪽 → 오른쪽)
BRIDGE_TOP = (5.0, 5.35, 5.35, 5.0)
RIB_TOP = 2.6


def half_width(z):
    """몸통 윤곽 반폭: 아래 볼록(꼬리 쪽, 넓다) · C자 허리 · 위 볼록 (뾰족한 모서리 네 개)"""
    u = (TAIL_Z - z) / (TAIL_Z - NECK_Z)
    lower = 5.6 * math.sqrt(max(0.0, 1 - ((u - 0.27) / 0.29) ** 2))
    upper = 4.5 * math.sqrt(max(0.0, 1 - ((u - 0.80) / 0.21) ** 2))
    waist = 0.0
    if 0.47 <= u <= 0.68:
        waist = 3.25 - 0.35 * math.sin(math.pi * (u - 0.47) / 0.21)
    return max(lower, upper, waist)


def build_violin():
    m = Model()
    step = 0.5
    z = TAIL_Z
    while z > NECK_Z + 1e-6:
        z1 = z - step
        hw = half_width((z + z1) / 2)
        if hw > 0.3:
            m.box((8 - hw, 0.0, z1), (8 + hw, RIB_TOP, z), {"east": "rib", "west": "rib", "north": "rib", "south": "rib",
                                                            "up": "edge", "down": "edge"})
            for y0, y1, inset, name in ((RIB_TOP, RIB_TOP + 0.45, 0.45, "top"), (RIB_TOP + 0.45, RIB_TOP + 0.85, 1.6, "top"),
                                        (RIB_TOP + 0.85, RIB_TOP + 1.05, 2.7, "top"),
                                        (-0.4, 0.0, 0.45, "back"), (-0.75, -0.4, 1.6, "back"), (-0.95, -0.75, 2.7, "back")):
                w = hw - inset
                if w > 0.2:
                    m.box((8 - w, y0, z1), (8 + w, y1, z), name)
        z = z1
    # F홀 (위아래 둥근 눈 + 비스듬한 몸통 + 가운데 홈)
    for side in (-1, 1):
        cx = 8 + side * 2.15
        y = RIB_TOP + 0.45
        for i, zz in enumerate(np.linspace(8.1, 4.5, 8)):
            off = 0.35 * math.sin(math.pi * i / 7) * side
            m.box((cx + off - 0.16, y, zz - 0.25), (cx + off + 0.16, y + 0.42, zz + 0.25), "fhole")
        m.box((cx - 0.35 + 0.25 * side, y, 8.1), (cx + 0.35 + 0.25 * side, y + 0.43, 8.75), "fhole")
        m.box((cx - 0.35 - 0.1 * side, y, 3.85), (cx + 0.35 - 0.1 * side, y + 0.43, 4.5), "fhole")
        m.box((cx - 0.45 * side - 0.12, y, BRIDGE_Z - 0.1), (cx - 0.45 * side + 0.12, y + 0.43, BRIDGE_Z + 0.1), "fhole")
    # 목·지판·너트
    for i, zz in enumerate(np.arange(NECK_Z + 0.8, NUT_Z, -0.6)):
        k = (NECK_Z - zz) / (NECK_Z - NUT_Z)
        w = 1.15 - 0.2 * k
        m.box((8 - w, 2.2 + 0.3 * k, zz - 0.6), (8 + w, 3.9, zz), "maple")
    m.box((7.3, -0.95, NECK_Z - 0.2), (8.7, 0.0, NECK_Z + 1.0), "maple")           # 뒤판 버튼
    m.box((7.0, RIB_TOP, NECK_Z - 0.5), (9.0, 3.9, NECK_Z + 0.6), "maple")          # 목 뿌리
    n = 14
    for i in range(n):
        za = 4.2 + (NUT_Z - 4.2) * i / n
        zb = 4.2 + (NUT_Z - 4.2) * (i + 1) / n
        k = i / n
        w = 1.45 - 0.55 * k
        top = 4.95 - 0.5 * k
        m.box((8 - w, top - 0.55, zb), (8 + w, top, za), "ebony")
    m.box((8 - 1.25, 4.4, NUT_Z - 0.3), (8 + 1.25, 4.65, NUT_Z), "bridge")         # 너트
    # 줄감개집·줄감개·스크롤
    m.box((7.05, 2.0, PEG_Z1), (8.95, 4.3, NUT_Z - 0.3), "maple")
    m.box((7.45, 3.6, PEG_Z1 + 0.3), (8.55, 4.35, NUT_Z - 0.6), "fhole")            # 줄감개집 속
    for i, (zz, side) in enumerate(((-10.4, -1), (-11.5, 1), (-10.4, 1), (-11.5, -1))):
        x0 = 8 + side * 0.95
        x1 = 8 + side * 2.6
        m.box((min(x0, x1), 2.95, zz - 0.22), (max(x0, x1), 3.4, zz + 0.22), "ebony")
        kx = 8 + side * 2.6
        m.box((kx - 0.25, 2.45, zz - 0.65), (kx + 0.25, 3.9, zz + 0.65), "ebony")     # 줄감개 머리
        m.box((kx - 0.2, 2.95, zz - 0.2) if side > 0 else (kx - 0.5, 2.95, zz - 0.2),
              (kx + 0.5, 3.4, zz + 0.2) if side > 0 else (kx + 0.2, 3.4, zz + 0.2), "pearl")
    cy, cz = 3.4, -13.9
    for ang in (0, 45):
        rot = ("x", ang, (8, cy, cz)) if ang else None
        m.box((7.15, cy - 1.3, cz - 1.3), (8.85, cy + 1.3, cz + 1.3), "scroll", rot)
    m.box((6.95, cy - 0.7, cz - 0.7), (9.05, cy + 0.7, cz + 0.7), "edge", ("x", 22.5, (8, cy, cz)))   # 소용돌이 눈
    m.box((7.6, cy - 1.45, cz - 0.4), (8.4, cy + 1.45, cz + 0.4), "edge")                              # 가운데 홈
    # 브리지 (현이 지나는 위가 둥글다)
    m.box((8 - 2.25, RIB_TOP + 1.05, BRIDGE_Z - 0.16), (8 + 2.25, RIB_TOP + 1.5, BRIDGE_Z + 0.16), "bridge")
    for i, x in enumerate((-2.0, -1.1, 0.0, 1.1, 2.0)):
        top = 5.4 - 0.1 * abs(x) ** 1.6
        m.box((8 + x - 0.45, RIB_TOP + 1.5, BRIDGE_Z - 0.14), (8 + x + 0.45, top, BRIDGE_Z + 0.14), "bridge")
    m.box((8 - 0.6, 3.9, BRIDGE_Z - 0.15), (8 + 0.6, 4.6, BRIDGE_Z + 0.15), "fhole")                 # 브리지 가운데 구멍
    # 테일피스 + 미세 조율기 + 턱받침 + 엔드핀
    for i, zz in enumerate(np.linspace(9.0, 13.4, 6)):
        w = 1.35 - 0.12 * i
        m.box((8 - w, RIB_TOP + 1.05, zz), (8 + w, RIB_TOP + 1.55, zz + 0.8), "ebony")
    for x in STRING_X:
        m.box((8 + x * 0.7 - 0.15, RIB_TOP + 1.5, 9.2), (8 + x * 0.7 + 0.15, RIB_TOP + 1.95, 9.7), "gold")
    m.box((8 - 4.4, RIB_TOP + 0.6, 11.4), (8 - 0.4, RIB_TOP + 1.25, 14.6), "ebony")              # 턱받침 (G 현 쪽)
    m.box((8 - 4.0, RIB_TOP + 1.25, 11.8), (8 - 0.9, RIB_TOP + 1.45, 14.3), "ebony")
    m.box((8 - 3.6, 0.6, 13.6), (8 - 2.6, RIB_TOP + 0.6, 14.4), "gold")                             # 턱받침 다리
    m.box((8 - 1.6, 0.6, 13.6), (8 - 0.6, RIB_TOP + 0.6, 14.4), "gold")
    m.box((7.6, 0.9, TAIL_Z), (8.4, 1.7, TAIL_Z + 0.5), "ebony")                                  # 엔드핀
    m.box((7.85, 1.15, TAIL_Z + 0.5), (8.15, 1.45, TAIL_Z + 0.8), "pearl")
    # 현: 너트 → 브리지 (지판 위로 조금씩 오르며 모인다), 브리지 → 테일피스 (22.5도로 내려간다)
    for x, top in zip(STRING_X, BRIDGE_TOP):
        segs = 6
        for i in range(segs):
            za = NUT_Z + (BRIDGE_Z - NUT_Z) * i / segs
            zb = NUT_Z + (BRIDGE_Z - NUT_Z) * (i + 1) / segs
            k = (i + 0.5) / segs
            xx = 8 + x * (0.62 + 0.38 * k)
            yy = 4.7 + (top - 4.7) * k
            m.box((xx - 0.07, yy - 0.07, za), (xx + 0.07, yy + 0.07, zb), "string")
        length = 2.9 / math.cos(math.radians(22.5))
        mz = BRIDGE_Z + 1.4
        my = top - 0.55
        m.box((8 + x * 0.85 - 0.07, my - 0.07, mz - length / 2), (8 + x * 0.85 + 0.07, my + 0.07, mz + length / 2),
              "string", ("x", 22.5, (8 + x * 0.85, my, mz)))
    return m.elements


# ---------------------------------------------------------------- 활 (프로그 +Z, 팁 -Z)

BOW_BUTTON = 29.6
FROG_FRONT = 23.4
BOW_TIP = -7.4
HAIR_Y = -1.05
GRIP = (8.0, -0.35, 25.3)      # 오른손이 쥐는 곳 (프로그 위 스틱)


def build_bow():
    m = Model()
    # 스틱: 팁 쪽으로 조금 가늘어지고, 가운데가 말털 쪽으로 살짝 휜다 (활 휨)
    n = 12
    for i in range(n):
        za = FROG_FRONT + 4.0 - (FROG_FRONT + 4.0 - BOW_TIP) * i / n
        zb = FROG_FRONT + 4.0 - (FROG_FRONT + 4.0 - BOW_TIP) * (i + 1) / n
        k = (i + 0.5) / n
        w = 0.28 - 0.1 * k
        y = -0.25 * math.sin(math.pi * k)
        m.box((8 - w, y - w, zb), (8 + w, y + w, za), "stick")
    m.box((7.72, -0.28, FROG_FRONT + 4.0), (8.28, 0.28, BOW_BUTTON - 0.6), "stick")
    m.box((7.68, -0.32, FROG_FRONT + 0.2), (8.32, 0.32, FROG_FRONT + 3.0), "silver")       # 감은 은선 (그립)
    m.box((7.7, -0.3, BOW_BUTTON - 0.6), (8.3, 0.3, BOW_BUTTON), "ebony")                   # 나사 단추
    m.box((7.74, -0.26, BOW_BUTTON - 0.25), (8.26, 0.26, BOW_BUTTON - 0.1), "silver")
    # 프로그 (흑단 + 자개 눈 + 은 테)
    m.box((7.55, -1.65, FROG_FRONT), (8.45, -0.3, FROG_FRONT + 3.6), "ebony")
    m.box((7.5, -1.25, FROG_FRONT + 1.4), (8.5, -0.8, FROG_FRONT + 1.9), "pearl")
    m.box((7.52, -1.7, FROG_FRONT - 0.2), (8.48, -1.0, FROG_FRONT + 0.15), "silver")
    # 말털 (프로그 → 팁)
    m.box((7.6, HAIR_Y - 0.08, BOW_TIP + 0.8), (8.4, HAIR_Y + 0.08, FROG_FRONT), "hair")
    # 팁 (머리)
    m.box((7.7, HAIR_Y - 0.15, BOW_TIP), (8.3, 0.1, BOW_TIP + 0.9), "stick")
    m.box((7.72, HAIR_Y - 0.2, BOW_TIP - 0.12), (8.28, -0.4, BOW_TIP + 0.25), "pearl")
    return m.elements


def build_rosin():
    m = Model()
    m.box((6.6, 7.5, 7.0), (9.4, 8.5, 9.0), "rosin")
    m.box((6.4, 7.2, 6.8), (9.6, 7.5, 9.2), "ebony")
    return m.elements


VIOLIN_DZ = 2.0     # 모델 좌표 범위(-16~32)에 맞추려고 바이올린 전체를 +Z 로 2 옮긴다


def shifted(els, dx=0.0, dy=0.0, dz=0.0):
    out = []
    for e in els:
        e = {k: (dict(v) if isinstance(v, dict) else v) for k, v in e.items()}
        e["from"] = [round(e["from"][0] + dx, 4), round(e["from"][1] + dy, 4), round(e["from"][2] + dz, 4)]
        e["to"] = [round(e["to"][0] + dx, 4), round(e["to"][1] + dy, 4), round(e["to"][2] + dz, 4)]
        if "rotation" in e:
            r = dict(e["rotation"])
            r["origin"] = [round(r["origin"][0] + dx, 4), round(r["origin"][1] + dy, 4), round(r["origin"][2] + dz, 4)]
            e["rotation"] = r
        out.append(e)
    return out


def build_icon():
    """인벤토리 아이콘: 바이올린 옆에 활을 나란히"""
    return shifted(build_violin(), dz=VIOLIN_DZ) + shifted(build_bow(), dx=6.8, dy=1.0, dz=-4.0)


def main():
    import gen_drums
    tex = paint()
    tex.save(os.path.join(ROOT, "textures", "item", "violin.png"))
    t = {"t": "soundwave:item/violin", "particle": "soundwave:item/violin"}
    violin, bow, rosin, icon = shifted(build_violin(), dz=VIOLIN_DZ), build_bow(), build_rosin(), build_icon()
    for els in (violin, bow, rosin, icon):
        g.check(els)
    g.write_json("models/item/violin.json", g.model(t, violin))
    g.write_json("models/item/violin_bow.json", g.model(t, bow))
    g.write_json("models/item/violin_rosin.json", g.model(t, rosin))
    im = g.model(t, icon, gen_drums.display_for(icon, (60, 35, 0)))
    im["gui_light"] = "side"
    g.write_json("models/item/violin_icon.json", im)
    ref = lambda name: {"type": "minecraft:model", "model": "soundwave:item/" + name}   # noqa: E731
    g.write_json("items/concert_violin.json", {"model": {
        "type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
        "entries": [{"threshold": 1, "model": ref("violin")}, {"threshold": 2, "model": ref("violin_bow")},
                    {"threshold": 3, "model": ref("violin_rosin")}],
        "fallback": {
            "type": "minecraft:select", "property": "minecraft:display_context",
            "cases": [{"when": ["thirdperson_righthand", "thirdperson_lefthand", "head", "firstperson_righthand",
                                "firstperson_lefthand"], "model": {"type": "minecraft:empty"}}],
            "fallback": ref("violin_icon")}}})
    print("violin", len(violin), "bow", len(bow), "icon", len(icon))
    if len(sys.argv) > 1:
        import preview
        out = Image.new("RGB", (1040, 920))
        qv = preview.element_quads(violin, tex)
        qb = preview.element_quads(bow, tex)
        views = [(qv, preview.rot_matrix("x", 80) @ preview.rot_matrix("y", 180), 12, (8, 2, 2)),
                 (qv, preview.rot_matrix("x", 25) @ preview.rot_matrix("y", 140), 14, (8, 2, 2)),
                 (qv, preview.rot_matrix("x", 20) @ preview.rot_matrix("y", 60), 14, (8, 2, 2)),
                 (qb, preview.rot_matrix("x", 10) @ preview.rot_matrix("y", 100), 11, (8, -0.5, 11))]
        for i, (q, v, sc, c) in enumerate(views):
            out.paste(preview.render(q, v, size=(520, 460), scale=sc, center=c), ((i % 2) * 520, (i // 2) * 460))
        out.save(sys.argv[1])


if __name__ == "__main__":
    main()
