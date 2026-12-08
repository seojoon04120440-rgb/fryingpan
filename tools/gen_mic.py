"""보컬 마이크 3D 모델 (사용자 사진: 다이내믹 핸드헬드 마이크, 스탠드 마이크 + 삼각대 스탠드. 상표 글자·로고 없음).

- mic_hand: 손에 드는 마이크. 설계 좌표 4배 (손에서 0.25배 → 길이 약 5픽셀). 손잡이 → 머리 방향이 +Y.
  은빛 그물 공 모양 머리 + 은빛 띠 + 아래로 가늘어지는 짙은 회색 손잡이. 쥐는 곳 GRIP, 머리 가운데 HEAD.
- mic_stand: 펼친 마이크 스탠드 (블록 실제 크기): 삼각대 다리 + 높이 조절 손잡이 + 기둥 + 클립에 끼운 마이크 (입 쪽으로 기울임).
  가수가 서는 곳 = 모델 (8, 0, STAND_Z), 앞 = 모델 -Z. 마이크 머리는 입 바로 앞.
출력: models/item/mic_hand.json, mic_stand.json, textures/item/mic.png, items/vocal_mic.json
"""
import math
import os
import sys

import numpy as np
from PIL import Image

import gen_guitar as g

ROOT = g.ROOT
TEX = 32
RNG = np.random.default_rng(9191)
HAND_SCALE = 0.25
GRIP = (8.0, 6.0, 8.0)
HEAD = (8.0, 17.6, 8.0)
STAND_Z = 13.0
MOUTH = (8.0, 25.7, STAND_Z - 3.7)        # 서 있는 가수의 입 (모델 좌표)
CLIP = (8.0, 22.6, 5.2)                   # 스탠드 꼭대기 클립 (왼손이 쥐는 곳)
NAMES = ["grill", "band", "handle", "black", "metal", "rubber", "silver", "knob"]
SW = {n: ((i % 4) * 8, (i // 4) * 8) for i, n in enumerate(NAMES)}


def paint():
    img = np.zeros((TEX, TEX, 4), np.float32)

    def fill(name, rgb, noise, mesh=False):
        x, y = SW[name]
        block = np.array(rgb, np.float32)[None, None, :] + RNG.normal(0, noise, (8, 8, 1))
        if mesh:
            yy, xx = np.mgrid[0:8, 0:8]
            block -= ((((xx + yy) % 2) == 0) * 45)[:, :, None]
        img[y:y + 8, x:x + 8, :3] = np.clip(block, 0, 255)
        img[y:y + 8, x:x + 8, 3] = 255

    fill("grill", (200, 204, 210), 6, True)    # 은빛 그물
    fill("band", (220, 222, 228), 5)
    fill("handle", (58, 60, 64), 3)            # 짙은 회색 무광
    fill("black", (18, 18, 20), 2)
    fill("metal", (30, 30, 34), 3)             # 스탠드 (검정)
    fill("rubber", (12, 12, 12), 2)
    fill("silver", (176, 180, 188), 5)
    fill("knob", (40, 40, 44), 3)
    return Image.fromarray(img.astype(np.uint8), "RGBA")


def uv(name):
    x, y = SW[name]
    k = 16 / TEX
    return [round((x + 1) * k, 4), round((y + 1) * k, 4), round((x + 7) * k, 4), round((y + 7) * k, 4)]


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

    def disc(self, cx, cz, y0, r, h, name):
        k = 0.414
        for rot in (None, ("y", 45, (cx, y0, cz))):
            self.box((cx - r, y0, cz - r * k), (cx + r, y0 + h, cz + r * k), name, rot)
            self.box((cx - r * k, y0, cz - r), (cx + r * k, y0 + h, cz + r), name, rot)


def mic(m, base, s, axis_up=True):
    """손잡이 바닥 base 에서 위(+Y)로 선 마이크, s 배 크기 (손 모델은 s = 1 설계 좌표)"""
    bx, by, bz = base
    for i in range(7):                                         # 손잡이: 아래가 가늘다
        y0 = by + i * 2.0 * s
        r = (1.35 + 0.08 * i) * s
        m.disc(bx, bz, y0, r, 2.0 * s, "handle")
    m.disc(bx, bz, by - 0.4 * s, 1.1 * s, 0.4 * s, "black")     # 바닥 단자
    m.disc(bx, bz, by + 14.0 * s, 2.15 * s, 0.9 * s, "band")    # 은빛 띠
    cy = by + 14.0 * s + 3.6 * s
    for k in range(9):                                         # 그물 머리 (공)
        y0 = cy - 2.9 * s + k * 0.68 * s
        yc = y0 + 0.34 * s - cy
        r = math.sqrt(max(0.0, (2.95 * s) ** 2 - yc ** 2))
        if r > 0.3 * s:
            m.disc(bx, bz, y0, r, 0.68 * s, "grill")
    m.disc(bx, bz, cy - 0.4 * s, 3.1 * s, 0.5 * s, "band")      # 머리 가운데 띠


def build_hand():
    m = Model()
    mic(m, (8.0, 0.4, 8.0), 1.0)
    return m.elements


def build_stand():
    m = Model()
    px, pz = CLIP[0], CLIP[2]
    # 삼각대 다리 (바닥에서 기둥 아래 고리로)
    hub_y = 7.0
    for k in range(3):
        a = math.radians(90 + k * 120)
        fx, fz = px + 4.6 * math.cos(a), pz + 4.6 * math.sin(a)
        for i in range(8):
            t0, t1 = i / 8, (i + 1) / 8
            x0, z0, y0 = fx + (px - fx) * t0, fz + (pz - fz) * t0, 0.0 + hub_y * t0
            x1, z1, y1 = fx + (px - fx) * t1, fz + (pz - fz) * t1, 0.0 + hub_y * t1
            m.box((min(x0, x1) - 0.3, y0, min(z0, z1) - 0.3), (max(x0, x1) + 0.3, y1 + 0.3, max(z0, z1) + 0.3), "metal")
        m.box((fx - 0.45, 0.0, fz - 0.45), (fx + 0.45, 0.35, fz + 0.45), "rubber")
    m.disc(px, pz, hub_y - 0.5, 0.7, 1.4, "metal")
    m.box((px - 0.28, hub_y, pz - 0.28), (px + 0.28, 15.5, pz + 0.28), "metal")             # 아래 기둥 (굵다)
    m.disc(px, pz, 15.5, 0.55, 0.8, "knob")
    m.box((px + 0.4, 15.7, pz - 0.15), (px + 1.3, 16.1, pz + 0.15), "knob")                # 높이 조절 손잡이
    m.box((px - 0.2, 16.3, pz - 0.2), (px + 0.2, CLIP[1], pz + 0.2), "silver")              # 위 기둥 (가늘다)
    # 클립 + 마이크: 입 쪽으로 기울인다 (마이크 머리가 입 바로 앞)
    m.box((px - 0.5, CLIP[1] - 0.2, pz - 0.6), (px + 0.5, CLIP[1] + 0.9, pz + 0.6), "black")
    s = 0.25
    tilt = 45                                                  # x 축으로 45도 (머리가 가수 쪽 +Z 로)
    sub = Model()
    mic(sub, (8.0, CLIP[1] - 0.5, pz), s)
    for e in sub.elements:
        if "rotation" in e:     # 이미 y 로 돈 판: 기울임을 한 번 더 줄 수 없으니 x 기울임으로 바꾼다 (팔각 → 사각 근사)
            e.pop("rotation")
        e["rotation"] = {"axis": "x", "angle": tilt, "origin": [8.0, CLIP[1], pz]}
        m.elements.append(e)
    return m.elements


def head_of_stand():
    """기울인 스탠드 마이크의 머리 가운데 (모델 좌표)"""
    a = math.radians(45)
    dy = (HEAD[1] - 0.4 + 0.0) * 0.25 + (CLIP[1] - 0.5) - CLIP[1]
    return (8.0, CLIP[1] + dy * math.cos(a), CLIP[2] + dy * math.sin(a))


def main():
    import gen_drums
    tex = paint()
    tex.save(os.path.join(ROOT, "textures", "item", "mic.png"))
    t = {"t": "soundwave:item/mic", "particle": "soundwave:item/mic"}
    hand, stand = build_hand(), build_stand()
    for els in (hand, stand):
        g.check(els)
    hm = g.model(t, hand, gen_drums.display_for(hand, (0, -30, -35)))
    hm["gui_light"] = "side"
    g.write_json("models/item/mic_hand.json", hm)
    g.write_json("models/item/mic_stand.json", g.model(t, stand))
    ref = lambda name: {"type": "minecraft:model", "model": "soundwave:item/" + name}   # noqa: E731
    g.write_json("items/vocal_mic.json", {"model": {
        "type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
        "entries": [{"threshold": 1, "model": ref("mic_stand")}, {"threshold": 2, "model": ref("mic_hand")}],
        "fallback": {
            "type": "minecraft:select", "property": "minecraft:display_context",
            "cases": [{"when": ["thirdperson_righthand", "thirdperson_lefthand", "head", "firstperson_righthand",
                                "firstperson_lefthand"], "model": {"type": "minecraft:empty"}}],
            "fallback": ref("mic_hand")}}})
    print("hand", len(hand), "stand", len(stand), "stand mic head", np.round(head_of_stand(), 2), "mouth", MOUTH)
    if len(sys.argv) > 1:
        import preview
        out = Image.new("RGB", (1040, 460))
        qh = preview.element_quads(hand, tex)
        qs = preview.element_quads(stand, tex)
        out.paste(preview.render(qh, preview.rot_matrix("x", 15) @ preview.rot_matrix("y", 30), size=(520, 460),
                                 scale=18, center=(8, 10, 8)), (0, 0))
        out.paste(preview.render(qs, preview.rot_matrix("x", 10) @ preview.rot_matrix("y", 120), size=(520, 460),
                                 scale=14, center=(8, 13, 6)), (520, 0))
        out.save(sys.argv[1])


if __name__ == "__main__":
    main()
