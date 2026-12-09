"""체인소맨 모드의 모델(GeckoLib geo), 애니메이션, 텍스처, 아이템/블록 JSON 을 만든다.

python3 tools/gen_assets.py  (저장소 루트에서)

변신 모습(chainsaw_form)과 포치타는 **임시 모델**이다. 뼈 이름과 관절 위치만 지키면
블록벤치(Bedrock 모델 + GeckoLib 플러그인)로 모양과 텍스처를 마음대로 바꿔 끼울 수 있다.
  - 변신: root > body > head > head_mount / right_arm > right_forearm > right_mount ...
  - *_mount 뼈는 비어 있다: 톱날 같은 장식을 그 아래에 붙이면 팔꿈치·머리를 따라 움직인다.
"""
import json
import math
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "chainsawman")
DATA = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "data", "chainsawman")


def write_json(path, obj, compact=False):
    full = os.path.join(ROOT, path) if not path.startswith("data:") else os.path.join(DATA, path[5:])
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", encoding="utf-8") as f:
        if compact:
            json.dump(obj, f, ensure_ascii=False, separators=(",", ":"))
        else:
            json.dump(obj, f, ensure_ascii=False, indent=2)
        f.write("\n")


def save_png(path, img):
    full = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    img.save(full)


# ---------------------------------------------------------------- geo + 텍스처

def shade(rgb, k):
    return tuple(max(0, min(255, int(c * k))) for c in rgb)


class Geo:
    """뼈와 상자를 모아 Bedrock geo.json 과 박스 UV 텍스처를 함께 만든다."""

    def __init__(self, ident, tex_w, tex_h):
        self.ident = ident
        self.tw, self.th = tex_w, tex_h
        self.bones = []
        self.paint = []  # (uv, size, colors)
        self.cx = self.cy = self.row_h = 0

    def bone(self, name, parent, pivot, cubes=(), rotation=None):
        bone = {"name": name, "pivot": list(pivot)}
        if parent:
            bone["parent"] = parent
        if rotation:
            bone["rotation"] = list(rotation)
        out = []
        for cube in cubes:
            origin, size, color = cube[0], cube[1], cube[2]
            face = cube[3] if len(cube) > 3 else None
            uv = self._place(size)
            entry = {"origin": list(origin), "size": list(size), "uv": list(uv)}
            if len(cube) > 4 and cube[4]:
                entry["inflate"] = cube[4]
            out.append(entry)
            self.paint.append((uv, size, color, face))
        if out:
            bone["cubes"] = out
        self.bones.append(bone)

    def _place(self, size):
        w, h, d = (math.ceil(v) for v in size)
        fw, fh = 2 * (w + d), d + h
        if self.cx + fw > self.tw:
            self.cx = 0
            self.cy += self.row_h
            self.row_h = 0
        uv = (self.cx, self.cy)
        self.cx += fw
        self.row_h = max(self.row_h, fh)
        if self.cy + fh > self.th:
            raise SystemExit(f"{self.ident}: texture {self.tw}x{self.th} too small")
        return uv

    def geo_json(self):
        return {
            "format_version": "1.12.0",
            "minecraft:geometry": [{
                "description": {
                    "identifier": "geometry." + self.ident,
                    "texture_width": self.tw, "texture_height": self.th,
                    "visible_bounds_width": 4, "visible_bounds_height": 4,
                    "visible_bounds_offset": [0, 1.5, 0],
                },
                "bones": self.bones,
            }],
        }

    def texture(self, seed=1, noise=10):
        rnd = random.Random(seed)
        img = Image.new("RGBA", (self.tw, self.th), (0, 0, 0, 0))
        px = img.load()
        for (u, v), size, color, face in self.paint:
            w, h, d = (math.ceil(s) for s in size)
            regions = {
                "top": (u + d, v, w, d, 1.12), "bottom": (u + d + w, v, w, d, 0.72),
                "right": (u, v + d, d, h, 0.88), "front": (u + d, v + d, w, h, 1.0),
                "left": (u + d + w, v + d, d, h, 0.88), "back": (u + 2 * d + w, v + d, w, h, 0.8),
            }
            for name, (x0, y0, rw, rh, k) in regions.items():
                for y in range(rh):
                    for x in range(rw):
                        base = color(name, x, y, rw, rh) if callable(color) else color
                        if base is None:
                            continue
                        n = 1.0 + (rnd.random() - 0.5) * noise / 100.0
                        c = shade(base, k * n)
                        px[x0 + x, y0 + y] = c + (255,)
            if face and "front" in regions:
                x0, y0, rw, rh, _ = regions["front"]
                face(px, x0, y0, rw, rh)
        return img


def anim_file(anims):
    return {"format_version": "1.8.0", "animations": anims}


def sample(length, fn, step=0.1, loop=True):
    """fn(t) -> [x,y,z] 를 step 간격으로 찍어 keyframe 으로"""
    frames = {}
    n = int(round(length / step))
    for i in range(n + 1):
        t = round(i * step, 4)
        if i == n and loop:
            v = fn(0.0)
        else:
            v = fn(t)
        frames[f"{t:.2f}".rstrip("0").rstrip(".") if t else "0.0"] = [round(c, 2) for c in v]
    return frames


def keys(*pairs):
    """(시각, [x,y,z]) 들을 keyframe 사전으로"""
    return {(f"{t:.3f}".rstrip("0").rstrip(".") if t else "0.0"): list(v) for t, v in pairs}


# ---------------------------------------------------------------- 변신 모습 (관절 마네킹)

def form():
    g = Geo("chainsaw_form", 64, 64)
    skin = (196, 188, 176)       # 임시: 밝은 회색 마네킹
    dark = (120, 112, 104)        # 팔뚝·정강이는 조금 어둡게 (관절이 잘 보이게)
    joint = (70, 66, 62)

    def limb(base):
        def color(face, x, y, w, h):
            if face in ("top", "bottom"):
                return joint if base is dark else base
            if y == 0 and base is dark:
                return joint
            return base
        return color

    def blank_face(px, x0, y0, w, h):
        # 얼굴 대신 가운데 가로줄 하나 (임시 표시)
        for x in range(1, w - 1):
            px[x0 + x, y0 + h // 2] = joint + (255,)

    g.bone("root", None, (0, 0, 0))
    g.bone("waist", "root", (0, 12, 0))
    g.bone("body", "waist", (0, 12, 0), [((-4, 12, -2), (8, 12, 4), limb(skin))])
    g.bone("chest_mount", "body", (0, 20, -2))
    g.bone("head", "body", (0, 24, 0), [((-4, 24, -4), (8, 8, 8), limb(skin), blank_face)])
    g.bone("head_mount", "head", (0, 32, 0))
    for side, sx in (("right", -1), ("left", 1)):
        ax = -8 if sx < 0 else 4
        g.bone(f"{side}_arm", "body", (5 * sx, 22, 0), [((ax, 18, -2), (4, 6, 4), limb(skin))])
        g.bone(f"{side}_forearm", f"{side}_arm", (6 * sx, 18, 0), [((ax, 12, -2), (4, 6, 4), limb(dark))])
        g.bone(f"{side}_mount", f"{side}_forearm", (6 * sx, 12, 0))
        lx = -3.9 if sx < 0 else -0.1
        g.bone(f"{side}_leg", "root", (1.9 * sx, 12, 0), [((lx, 6, -2), (4, 6, 4), limb(skin))])
        g.bone(f"{side}_shin", f"{side}_leg", (1.9 * sx, 6, 0), [((lx, 0, -2), (4, 6, 4), limb(dark))])
    # 모양과 텍스처는 사용자가 블록벤치로 만든 models/chainsaw_form.bbmodel 이 원본이다
    # (tools/bbmodel_to_geo.py 로 변환). 여기서는 파일이 없을 때만 임시 마네킹을 쓴다.
    if not os.path.exists(os.path.join(ROOT, "geo/entity/chainsaw_form.geo.json")):
        write_json("geo/entity/chainsaw_form.geo.json", g.geo_json())
        save_png("textures/entity/chainsaw_form.png", g.texture(seed=3, noise=8))

    # 회전 부호 (GeckoLib/블록벤치): 팔 x 음수 = 앞으로 듦, 팔뚝 x 음수 = 팔꿈치 굽힘,
    # 허벅지 x 음수 = 앞으로, 정강이 x 양수 = 무릎 굽힘, 몸 x 양수 = 앞으로 숙임,
    # 오른팔 z 양수 = 바깥으로, 왼팔 z 음수 = 바깥으로.
    S = math.sin
    T = math.tau

    def idle_bones():
        L = 2.4
        return L, {
            "body": {"rotation": sample(L, lambda t: [3 + 1.5 * S(T * t / L), 0, 0])},
            "head": {"rotation": sample(L, lambda t: [-2 + 2 * S(T * t / L + 1), 0, 0])},
            "right_arm": {"rotation": sample(L, lambda t: [-10, 0, 7 + 2 * S(T * t / L)])},
            "left_arm": {"rotation": sample(L, lambda t: [-10, 0, -7 - 2 * S(T * t / L)])},
            "right_forearm": {"rotation": sample(L, lambda t: [-28 - 4 * S(T * t / L), 0, 0])},
            "left_forearm": {"rotation": sample(L, lambda t: [-28 - 4 * S(T * t / L), 0, 0])},
            "right_leg": {"rotation": keys((0, [-4, 0, 2]))},
            "left_leg": {"rotation": keys((0, [-4, 0, -2]))},
            "right_shin": {"rotation": keys((0, [7, 0, 0]))},
            "left_shin": {"rotation": keys((0, [7, 0, 0]))},
        }

    def gait(L, thigh, shin, arm, fore, lean, bob, head):
        def leg(phase):
            return lambda t: [-thigh * S(T * t / L + phase), 0, 0]

        def knee(phase):
            # 다리가 뒤로 갈 때 무릎을 굽힌다
            return lambda t: [shin * max(0.0, S(T * t / L + phase + 0.9)) + 6, 0, 0]
        return {
            "root": {"position": sample(L, lambda t: [0, bob * abs(S(T * t / L)), 0])},
            "body": {"rotation": sample(L, lambda t: [lean, 6 * S(T * t / L), 0])},
            "head": {"rotation": sample(L, lambda t: [head, -6 * S(T * t / L), 0])},
            "right_leg": {"rotation": sample(L, leg(0.0))},
            "left_leg": {"rotation": sample(L, leg(math.pi))},
            "right_shin": {"rotation": sample(L, knee(0.0))},
            "left_shin": {"rotation": sample(L, knee(math.pi))},
            "right_arm": {"rotation": sample(L, lambda t: [arm * S(T * t / L) - 12, 0, 6])},
            "left_arm": {"rotation": sample(L, lambda t: [-arm * S(T * t / L) - 12, 0, -6])},
            "right_forearm": {"rotation": sample(L, lambda t: [-fore - 10 * max(0.0, S(T * t / L)), 0, 0])},
            "left_forearm": {"rotation": sample(L, lambda t: [-fore - 10 * max(0.0, -S(T * t / L)), 0, 0])},
        }

    anims = {}
    L, bones = idle_bones()
    anims["idle"] = {"loop": True, "animation_length": L, "bones": bones}
    anims["walk"] = {"loop": True, "animation_length": 1.0,
                     "bones": gait(1.0, 30, 45, 24, 30, 6, 0.6, -4)}
    anims["run"] = {"loop": True, "animation_length": 0.6,
                    "bones": gait(0.6, 48, 85, 42, 70, 16, 1.0, -14)}
    anims["sneak"] = {"loop": True, "animation_length": 1.2, "bones": {
        "root": {"position": keys((0, [0, -2.5, 0]))},
        "body": {"rotation": sample(1.2, lambda t: [26 + 2 * S(T * t / 1.2), 0, 0])},
        "head": {"rotation": keys((0, [-22, 0, 0]))},
        "right_leg": {"rotation": keys((0, [-24, 0, 4]))},
        "left_leg": {"rotation": keys((0, [-24, 0, -4]))},
        "right_shin": {"rotation": keys((0, [40, 0, 0]))},
        "left_shin": {"rotation": keys((0, [40, 0, 0]))},
        "right_arm": {"rotation": keys((0, [-30, 0, 12]))},
        "left_arm": {"rotation": keys((0, [-30, 0, -12]))},
        "right_forearm": {"rotation": keys((0, [-45, 0, 0]))},
        "left_forearm": {"rotation": keys((0, [-45, 0, 0]))},
    }}
    anims["fall"] = {"loop": True, "animation_length": 0.8, "bones": {
        "right_arm": {"rotation": sample(0.8, lambda t: [-140 + 8 * S(T * t / 0.8), 0, 35])},
        "left_arm": {"rotation": sample(0.8, lambda t: [-140 - 8 * S(T * t / 0.8), 0, -35])},
        "right_forearm": {"rotation": keys((0, [-20, 0, 0]))},
        "left_forearm": {"rotation": keys((0, [-20, 0, 0]))},
        "right_leg": {"rotation": keys((0, [-30, 0, 6]))},
        "left_leg": {"rotation": keys((0, [-8, 0, -6]))},
        "right_shin": {"rotation": keys((0, [50, 0, 0]))},
        "left_shin": {"rotation": keys((0, [25, 0, 0]))},
        "head": {"rotation": keys((0, [-12, 0, 0]))},
    }}

    def slash(side):
        s = 1 if side == "right" else -1
        arm, fore = f"{side}_arm", f"{side}_forearm"
        other = "left_arm" if side == "right" else "right_arm"
        return {"animation_length": 0.45, "bones": {
            arm: {"rotation": keys((0, [-10, 0, 7 * s]), (0.1, [-165, 15 * s, 25 * s]),
                                   (0.22, [-35, -20 * s, -15 * s]), (0.45, [-10, 0, 7 * s]))},
            fore: {"rotation": keys((0, [-28, 0, 0]), (0.1, [-70, 0, 0]), (0.22, [-5, 0, 0]), (0.45, [-28, 0, 0]))},
            "body": {"rotation": keys((0, [3, 0, 0]), (0.1, [-6, 18 * s, 0]), (0.22, [14, -22 * s, 0]),
                                      (0.45, [3, 0, 0]))},
            other: {"rotation": keys((0, [-10, 0, -7 * s]), (0.22, [20, 0, -20 * s]), (0.45, [-10, 0, -7 * s]))},
            "right_leg": {"rotation": keys((0, [-4, 0, 2]), (0.22, [-18 * s if s > 0 else 10, 0, 4]), (0.45, [-4, 0, 2]))},
            "left_leg": {"rotation": keys((0, [-4, 0, -2]), (0.22, [10 if s > 0 else -18, 0, -4]), (0.45, [-4, 0, -2]))},
        }}
    anims["attack_right"] = slash("right")
    anims["attack_left"] = slash("left")

    anims["spin"] = {"animation_length": 0.6, "bones": {
        "root": {"rotation": keys((0, [0, 0, 0]), (0.5, [0, -360, 0]), (0.6, [0, -360, 0])),
                 "position": keys((0, [0, 0, 0]), (0.25, [0, 2, 0]), (0.5, [0, 0, 0]))},
        "right_arm": {"rotation": keys((0, [-10, 0, 7]), (0.08, [-5, 0, 88]), (0.5, [-5, 0, 88]), (0.6, [-10, 0, 7]))},
        "left_arm": {"rotation": keys((0, [-10, 0, -7]), (0.08, [-5, 0, -88]), (0.5, [-5, 0, -88]), (0.6, [-10, 0, -7]))},
        "right_forearm": {"rotation": keys((0, [-28, 0, 0]), (0.08, [0, 0, 0]), (0.5, [0, 0, 0]), (0.6, [-28, 0, 0]))},
        "left_forearm": {"rotation": keys((0, [-28, 0, 0]), (0.08, [0, 0, 0]), (0.5, [0, 0, 0]), (0.6, [-28, 0, 0]))},
        "right_leg": {"rotation": keys((0, [0, 0, 0]), (0.08, [-10, 0, 18]), (0.5, [-10, 0, 18]), (0.6, [0, 0, 0]))},
        "left_leg": {"rotation": keys((0, [0, 0, 0]), (0.08, [-10, 0, -18]), (0.5, [-10, 0, -18]), (0.6, [0, 0, 0]))},
        "right_shin": {"rotation": keys((0, [7, 0, 0]), (0.08, [25, 0, 0]), (0.5, [25, 0, 0]), (0.6, [7, 0, 0]))},
        "left_shin": {"rotation": keys((0, [7, 0, 0]), (0.08, [25, 0, 0]), (0.5, [25, 0, 0]), (0.6, [7, 0, 0]))},
    }}
    # 가슴의 시동줄을 잡아 바깥으로 힘껏 당긴 뒤 머리를 젖힌다.
    anims["transform"] = {"animation_length": 1.3, "bones": {
        "right_arm": {"rotation": keys((0, [-10, 0, 7]), (0.25, [-55, 25, -12]), (0.45, [-60, 25, -10]),
                                       (0.6, [15, -20, 60]), (0.9, [10, -10, 55]), (1.3, [-10, 0, 7]))},
        "right_forearm": {"rotation": keys((0, [-28, 0, 0]), (0.25, [-115, 0, 0]), (0.45, [-120, 0, 0]),
                                           (0.6, [-8, 0, 0]), (0.9, [-10, 0, 0]), (1.3, [-28, 0, 0]))},
        "left_arm": {"rotation": keys((0, [-10, 0, -7]), (0.45, [-15, 0, -12]), (0.6, [-25, 0, -40]),
                                      (1.3, [-10, 0, -7]))},
        "left_forearm": {"rotation": keys((0, [-28, 0, 0]), (0.6, [-60, 0, 0]), (1.3, [-28, 0, 0]))},
        "head": {"rotation": keys((0, [0, 0, 0]), (0.45, [18, 0, 0]), (0.65, [-38, 0, 0]), (1.0, [-30, 0, 0]),
                                  (1.3, [0, 0, 0]))},
        "body": {"rotation": keys((0, [3, 0, 0]), (0.45, [16, -10, 0]), (0.65, [-12, 12, 0]), (1.3, [3, 0, 0]))},
        "right_leg": {"rotation": keys((0, [-4, 0, 2]), (0.65, [-12, 0, 10]), (1.3, [-4, 0, 2]))},
        "left_leg": {"rotation": keys((0, [-4, 0, -2]), (0.65, [4, 0, -10]), (1.3, [-4, 0, -2]))},
        "right_shin": {"rotation": keys((0, [7, 0, 0]), (0.65, [22, 0, 0]), (1.3, [7, 0, 0]))},
        "left_shin": {"rotation": keys((0, [7, 0, 0]), (0.65, [12, 0, 0]), (1.3, [7, 0, 0]))},
    }}
    # 시동줄을 당기는 순간(0.45초) 팔뚝의 톱날과 머리가 '팍' 튀어나온다: 작게 숨어 있다가 크게 부풀었다 제자리로
    burst_blade = keys((0, [0, 0, 0]), (0.42, [0, 0, 0]), (0.52, [1.3, 1.3, 1.3]), (0.6, [0.92, 0.92, 0.92]),
                       (0.68, [1.04, 1.04, 1.04]), (0.76, [1, 1, 1]))
    anims["transform"]["bones"]["right_blade"] = {"scale": burst_blade}
    anims["transform"]["bones"]["left_blade"] = {"scale": burst_blade}
    anims["transform"]["bones"]["head"]["scale"] = keys((0, [0.55, 0.55, 0.55]), (0.42, [0.55, 0.55, 0.55]),
                                                        (0.5, [1.25, 1.25, 1.25]), (0.6, [0.95, 0.95, 0.95]),
                                                        (0.7, [1, 1, 1]))
    # 다리를 넓게 벌려 낮추고, 팔은 옆으로 뻗은 채 팔꿈치를 꺾어 위로, 고개를 젖혀 포효
    roar_hold = [(0.0, 0.0), (0.35, 1.0), (1.6, 1.0), (2.0, 0.0)]

    def roar(target, rest):
        return keys(*[(t, [r + (v - r) * k for v, r in zip(target, rest)]) for t, k in roar_hold])
    anims["roar"] = {"animation_length": 2.0, "bones": {
        "root": {"position": roar([0, -3, 0], [0, 0, 0])},
        "right_leg": {"rotation": roar([-22, 0, 28], [-4, 0, 2])},
        "left_leg": {"rotation": roar([-22, 0, -28], [-4, 0, -2])},
        "right_shin": {"rotation": roar([42, 0, -12], [7, 0, 0])},
        "left_shin": {"rotation": roar([42, 0, 12], [7, 0, 0])},
        "body": {"rotation": roar([-10, 0, 0], [3, 0, 0])},
        "head": {"rotation": roar([-35, 0, 0], [0, 0, 0])},
        "right_arm": {"rotation": roar([-12, 0, 84], [-10, 0, 7])},
        "left_arm": {"rotation": roar([-12, 0, -84], [-10, 0, -7])},
        "right_forearm": {"rotation": roar([-8, 0, 92], [-28, 0, 0])},
        "left_forearm": {"rotation": roar([-8, 0, -92], [-28, 0, 0])},
    }}
    # ---- 스킬 동작 ----
    # 짧은 우클릭: 돌진 베기 (몸을 낮추고 양팔 톱을 앞으로 내지르며 미끄러진다)
    anims["dash"] = {"animation_length": 0.5, "bones": {
        "body": {"rotation": keys((0, [3, 0, 0]), (0.08, [28, 0, 0]), (0.3, [24, 0, 0]), (0.5, [3, 0, 0]))},
        "head": {"rotation": keys((0, [0, 0, 0]), (0.08, [-22, 0, 0]), (0.5, [0, 0, 0]))},
        "right_arm": {"rotation": keys((0, [-10, 0, 7]), (0.08, [-95, -20, 10]), (0.3, [-80, -25, 5]), (0.5, [-10, 0, 7]))},
        "left_arm": {"rotation": keys((0, [-10, 0, -7]), (0.08, [-95, 20, -10]), (0.3, [-80, 25, -5]), (0.5, [-10, 0, -7]))},
        "right_forearm": {"rotation": keys((0, [-28, 0, 0]), (0.08, [-5, 0, 0]), (0.5, [-28, 0, 0]))},
        "left_forearm": {"rotation": keys((0, [-28, 0, 0]), (0.08, [-5, 0, 0]), (0.5, [-28, 0, 0]))},
        "right_leg": {"rotation": keys((0, [-4, 0, 2]), (0.08, [-45, 0, 4]), (0.3, [-40, 0, 4]), (0.5, [-4, 0, 2]))},
        "left_leg": {"rotation": keys((0, [-4, 0, -2]), (0.08, [30, 0, -4]), (0.3, [25, 0, -4]), (0.5, [-4, 0, -2]))},
        "right_shin": {"rotation": keys((0, [7, 0, 0]), (0.08, [50, 0, 0]), (0.5, [7, 0, 0]))},
        "left_shin": {"rotation": keys((0, [7, 0, 0]), (0.08, [30, 0, 0]), (0.5, [7, 0, 0]))},
        "root": {"position": keys((0, [0, 0, 0]), (0.08, [0, -2, 0]), (0.3, [0, -1.5, 0]), (0.5, [0, 0, 0]))},
    }}
    # 우클릭 꾹: 갈아버리기 (양팔 톱을 앞에 모아 짓누르며 덜덜 떤다) - 따로 도는 grind 컨트롤러
    anims["grind"] = {"loop": True, "animation_length": 0.2, "bones": {
        "body": {"rotation": sample(0.2, lambda t: [18 + 1.5 * S(T * t / 0.1), 0, 0], step=0.05)},
        "head": {"rotation": keys((0, [-14, 0, 0]))},
        "right_arm": {"rotation": sample(0.2, lambda t: [-78 + 3 * S(T * t / 0.1), -18, 4], step=0.05)},
        "left_arm": {"rotation": sample(0.2, lambda t: [-78 - 3 * S(T * t / 0.1), 18, -4], step=0.05)},
        "right_forearm": {"rotation": keys((0, [-35, 0, 0]))},
        "left_forearm": {"rotation": keys((0, [-35, 0, 0]))},
        "right_leg": {"rotation": keys((0, [-25, 0, 4]))},
        "left_leg": {"rotation": keys((0, [15, 0, -4]))},
        "right_shin": {"rotation": keys((0, [30, 0, 0]))},
        "left_shin": {"rotation": keys((0, [20, 0, 0]))},
        "root": {"position": sample(0.2, lambda t: [0, -1.5 + 0.3 * S(T * t / 0.1), 0], step=0.05)},
    }}
    # X: 사슬 던지기 (오른팔을 앞으로 뻗었다가 잡아당김)
    anims["chain_throw"] = {"animation_length": 0.7, "bones": {
        "right_arm": {"rotation": keys((0, [-10, 0, 7]), (0.12, [-60, 20, -10]), (0.25, [-92, -5, 0]),
                                       (0.45, [-40, 10, 20]), (0.7, [-10, 0, 7]))},
        "right_forearm": {"rotation": keys((0, [-28, 0, 0]), (0.12, [-95, 0, 0]), (0.25, [-2, 0, 0]),
                                           (0.45, [-70, 0, 0]), (0.7, [-28, 0, 0]))},
        "body": {"rotation": keys((0, [3, 0, 0]), (0.12, [-4, 22, 0]), (0.25, [10, -18, 0]), (0.45, [-6, 10, 0]),
                                  (0.7, [3, 0, 0]))},
        "left_arm": {"rotation": keys((0, [-10, 0, -7]), (0.25, [10, 0, -25]), (0.7, [-10, 0, -7]))},
    }}
    # C: 폭주 (몸을 크게 젖히며 포효, 양팔 톱을 쳐든다)
    anims["rampage"] = {"animation_length": 1.2, "bones": {
        "root": {"position": keys((0, [0, 0, 0]), (0.25, [0, -2.5, 0]), (0.9, [0, -2.5, 0]), (1.2, [0, 0, 0]))},
        "body": {"rotation": keys((0, [3, 0, 0]), (0.25, [-16, 0, 0]), (0.9, [-14, 0, 0]), (1.2, [3, 0, 0]))},
        "head": {"rotation": keys((0, [0, 0, 0]), (0.25, [-42, 0, 0]), (0.9, [-38, 0, 0]), (1.2, [0, 0, 0]))},
        "right_arm": {"rotation": keys((0, [-10, 0, 7]), (0.25, [-160, 0, 30]), (0.9, [-155, 0, 28]), (1.2, [-10, 0, 7]))},
        "left_arm": {"rotation": keys((0, [-10, 0, -7]), (0.25, [-160, 0, -30]), (0.9, [-155, 0, -28]), (1.2, [-10, 0, -7]))},
        "right_forearm": {"rotation": keys((0, [-28, 0, 0]), (0.25, [-20, 0, 0]), (1.2, [-28, 0, 0]))},
        "left_forearm": {"rotation": keys((0, [-28, 0, 0]), (0.25, [-20, 0, 0]), (1.2, [-28, 0, 0]))},
        "right_leg": {"rotation": keys((0, [-4, 0, 2]), (0.25, [-18, 0, 22]), (0.9, [-18, 0, 22]), (1.2, [-4, 0, 2]))},
        "left_leg": {"rotation": keys((0, [-4, 0, -2]), (0.25, [-18, 0, -22]), (0.9, [-18, 0, -22]), (1.2, [-4, 0, -2]))},
        "right_shin": {"rotation": keys((0, [7, 0, 0]), (0.25, [35, 0, 0]), (0.9, [35, 0, 0]), (1.2, [7, 0, 0]))},
        "left_shin": {"rotation": keys((0, [7, 0, 0]), (0.25, [35, 0, 0]), (0.9, [35, 0, 0]), (1.2, [7, 0, 0]))},
    }}

    # ---- 체인 돌기: 톱니 줄 둘을 반대 방향으로 톱니 한 칸만큼 밀었다가 되돌린다 (빠르게 되풀이) ----
    axes_path = os.path.join(os.path.dirname(__file__), "..", "models", "chain_axes.json")
    axes = json.load(open(axes_path)) if os.path.exists(axes_path) else {}
    for name, length in (("chain_idle", 0.3), ("chain_fast", 0.1)):
        bones = {}
        for prefix, info in axes.items():
            dx, dy, dz = info["direction"]
            amp = info["spacing"]
            for side, sign in (("a", 1), ("b", -1)):
                end = [round(sign * amp * dx, 3), round(sign * amp * dy, 3), round(sign * amp * dz, 3)]
                bones[f"{prefix}_{side}"] = {"position": keys((0, [0, 0, 0]), (length * 0.98, end))}
        anims[name] = {"loop": True, "animation_length": length, "bones": bones}

    # 혀: 평소엔 숨기고(크기 0), 싸울 때 나와서 흔들린다 (따로 도는 tongue 컨트롤러)
    anims["tongue_in"] = {"loop": True, "animation_length": 1.0, "bones": {
        "tongue": {"scale": keys((0, [0, 0, 0]))}}}
    anims["tongue_out"] = {"loop": True, "animation_length": 1.2, "bones": {
        "tongue": {"scale": keys((0, [1, 1, 1])),
                   "rotation": sample(1.2, lambda t: [6 + 7 * S(T * t / 0.6), 9 * S(T * t / 1.2), 4 * S(T * t / 0.4)])}}}
    # 쓰레기통에서 깨어날 때(포효)도 처음에 톱날이 튀어나온다
    pop = keys((0, [0, 0, 0]), (0.1, [1.35, 1.35, 1.35]), (0.2, [0.92, 0.92, 0.92]), (0.3, [1, 1, 1]))
    anims["roar"]["bones"]["right_blade"] = {"scale": pop}
    anims["roar"]["bones"]["left_blade"] = {"scale": pop}
    write_json("animations/entity/chainsaw_form.animation.json", anim_file(anims))


# ---------------------------------------------------------------- 포치타 자리 (임시: 귀 달린 황갈색 강아지)

def pochita():
    g = Geo("pochita", 64, 64)
    fur = (200, 168, 120)
    belly = (226, 204, 168)
    dark = (90, 66, 46)

    def body_color(face, x, y, w, h):
        return belly if face == "bottom" else fur

    def dog_face(px, x0, y0, w, h):
        for ex in (1, w - 2):
            px[x0 + ex, y0 + 2] = (25, 20, 18, 255)

    def snout_face(px, x0, y0, w, h):
        px[x0 + w // 2, y0] = (30, 22, 20, 255)

    g.bone("root", None, (0, 0, 0))
    g.bone("body", "root", (0, 7, 0), [((-3.5, 4, -5), (7, 6, 11), body_color)])
    g.bone("head", "body", (0, 8, -5), [((-3, 5, -10), (6, 6, 5), fur, dog_face),
                                         ((-1.5, 5, -12), (3, 3, 2), belly, snout_face),
                                         ((-3, 11, -8), (1, 2, 2), dark), ((2, 11, -8), (1, 2, 2), dark)])
    g.bone("head_mount", "head", (0, 11, -7))
    g.bone("back_mount", "body", (0, 10, 0))
    for name, x, z in (("leg_front_right", -2, -3), ("leg_front_left", 2, -3),
                       ("leg_back_right", -2, 4), ("leg_back_left", 2, 4)):
        g.bone(name, "body", (x, 4, z), [((x - 1, 0, z - 1), (2, 4, 2), fur)])
    g.bone("tail", "body", (0, 9, 6), [((-0.5, 8.5, 6), (1, 1, 4), fur)])
    write_json("geo/entity/pochita.geo.json", g.geo_json())
    save_png("textures/entity/pochita.png", g.texture(seed=5, noise=10))

    S, T = math.sin, math.tau
    anims = {
        "idle": {"loop": True, "animation_length": 1.6, "bones": {
            "tail": {"rotation": sample(1.6, lambda t: [35, 28 * S(T * t / 0.4), 0])},
            "body": {"position": sample(1.6, lambda t: [0, 0.15 * S(T * t / 1.6), 0])},
            "head": {"rotation": sample(1.6, lambda t: [3 * S(T * t / 1.6), 4 * S(T * t / 3.2 * 2), 0])},
        }},
        "walk": {"loop": True, "animation_length": 0.5, "bones": {
            "leg_front_right": {"rotation": sample(0.5, lambda t: [32 * S(T * t / 0.5), 0, 0])},
            "leg_back_left": {"rotation": sample(0.5, lambda t: [32 * S(T * t / 0.5), 0, 0])},
            "leg_front_left": {"rotation": sample(0.5, lambda t: [-32 * S(T * t / 0.5), 0, 0])},
            "leg_back_right": {"rotation": sample(0.5, lambda t: [-32 * S(T * t / 0.5), 0, 0])},
            "body": {"position": sample(0.5, lambda t: [0, 0.4 * abs(S(T * t / 0.5)), 0])},
            "head": {"rotation": sample(0.5, lambda t: [4 * S(T * t / 0.5 * 2), 0, 0])},
            "tail": {"rotation": sample(0.5, lambda t: [40, 20 * S(T * t / 0.25), 0])},
        }},
        "sit": {"loop": True, "animation_length": 1.0, "bones": {
            "body": {"rotation": keys((0, [-24, 0, 0])), "position": keys((0, [0, -1.5, 0]))},
            "head": {"rotation": keys((0, [24, 0, 0]))},
            "leg_back_right": {"rotation": keys((0, [-66, 0, 0]))},
            "leg_back_left": {"rotation": keys((0, [-66, 0, 0]))},
            "leg_front_right": {"rotation": keys((0, [24, 0, 0]))},
            "leg_front_left": {"rotation": keys((0, [24, 0, 0]))},
            "tail": {"rotation": sample(1.0, lambda t: [70, 15 * S(T * t / 0.5), 0])},
        }},
        "injured": {"loop": True, "animation_length": 3.0, "bones": {
            "root": {"rotation": keys((0, [0, 0, 82])), "position": keys((0, [0, 3.5, 0]))},
            "body": {"position": sample(3.0, lambda t: [0, 0.12 * S(T * t / 1.5), 0])},
            "head": {"rotation": sample(3.0, lambda t: [6, 0, -10 + 3 * S(T * t / 3.0)])},
            "leg_front_right": {"rotation": keys((0, [-12, 0, 6]))},
            "leg_front_left": {"rotation": keys((0, [8, 0, -4]))},
            "leg_back_right": {"rotation": keys((0, [10, 0, 6]))},
            "leg_back_left": {"rotation": keys((0, [-6, 0, -4]))},
            "tail": {"rotation": keys((0, [-5, 0, 0]))},
        }},
        "bite": {"animation_length": 0.35, "bones": {
            "head": {"rotation": keys((0, [0, 0, 0]), (0.1, [-15, 0, 0]), (0.18, [22, 0, 0]), (0.35, [0, 0, 0])),
                     "position": keys((0, [0, 0, 0]), (0.18, [0, -0.5, -2]), (0.35, [0, 0, 0]))},
            "body": {"position": keys((0, [0, 0, 0]), (0.18, [0, 0, -1]), (0.35, [0, 0, 0]))},
        }},
    }
    write_json("animations/entity/pochita.animation.json", anim_file(anims))


# ---------------------------------------------------------------- 쓰레기통

def trash_can():
    g = Geo("trash_can", 128, 128)
    green = (58, 92, 64)
    rim = (44, 70, 50)

    def ribbed(face, x, y, w, h):
        if face in ("top", "bottom"):
            return shade(green, 0.85)
        c = green if x % 3 else shade(green, 0.72)
        if (x * 7 + y * 13) % 29 == 0:
            c = (118, 74, 40)  # 녹
        return c

    def lid_color(face, x, y, w, h):
        if face == "top" and (x + y) % 4 == 0:
            return shade(rim, 0.9)
        return rim

    g.bone("root", None, (0, 0, 0))
    g.bone("can", "root", (0, 0, 0), [((-6, 1, -6), (12, 12, 12), ribbed),
                                       ((-6.25, 0, -6.25), (12.5, 1, 12.5), rim),
                                       ((-6.5, 12, -6.5), (13, 1, 13), rim)])
    g.bone("lid", "can", (0, 13, 6.5), [((-6.5, 13, -6.5), (13, 2, 13), lid_color),
                                         ((-2, 15, -1), (4, 1, 2), (30, 30, 30))])
    write_json("geo/block/trash_can.geo.json", g.geo_json())
    save_png("textures/block/trash_can.png", g.texture(seed=9, noise=12))

    anims = {
        "shut": {"loop": True, "animation_length": 1.0, "bones": {"lid": {"scale": keys((0, [1, 1, 1]))}}},
        "open": {"loop": True, "animation_length": 1.0, "bones": {"lid": {"scale": keys((0, [0, 0, 0]))}}},
        "beat": {"animation_length": 0.3, "bones": {
            "can": {"scale": keys((0, [1, 1, 1]), (0.08, [1.05, 1.07, 1.05]), (0.3, [1, 1, 1]))},
            "lid": {"position": keys((0, [0, 0, 0]), (0.08, [0, 1.4, 0]), (0.3, [0, 0, 0])),
                    "rotation": keys((0, [0, 0, 0]), (0.08, [-9, 0, 3]), (0.3, [0, 0, 0]))},
        }},
        "burst": {"animation_length": 1.2, "bones": {
            "can": {"scale": keys((0, [1, 1, 1]), (0.06, [1.15, 0.9, 1.15]), (0.2, [1, 1, 1]))},
            "lid": {"position": keys((0, [0, 0, 0]), (0.15, [0, 22, -6]), (0.6, [0, 44, -20]), (1.0, [0, 30, -34])),
                    "rotation": keys((0, [0, 0, 0]), (0.3, [-200, 30, 60]), (1.0, [-640, 80, 160])),
                    "scale": keys((0, [1, 1, 1]), (0.98, [1, 1, 1]), (1.0, [0, 0, 0]), (1.2, [0, 0, 0]))},
        }},
    }
    write_json("animations/block/trash_can.animation.json", anim_file(anims))


# ---------------------------------------------------------------- 야쿠자 (바닐라 64x64 사람 피부 배치)

def yakuza():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    px = img.load()
    rnd = random.Random(11)
    suit, shirt, skin, hair, shoe = (28, 28, 34), (232, 232, 226), (214, 168, 132), (16, 14, 14), (14, 12, 12)

    def box(u, v, w, h, d, color):
        regions = [(u + d, v, w, d, 1.1), (u + d + w, v, w, d, 0.7), (u, v + d, d, h, 0.88),
                   (u + d, v + d, w, h, 1.0), (u + d + w, v + d, d, h, 0.88), (u + 2 * d + w, v + d, w, h, 0.82)]
        for i, (x0, y0, rw, rh, k) in enumerate(regions):
            for y in range(rh):
                for x in range(rw):
                    base = color(i, x, y, rw, rh)
                    n = 1.0 + (rnd.random() - 0.5) * 0.08
                    px[x0 + x, y0 + y] = shade(base, k * n) + (255,)

    def head(i, x, y, w, h):
        if i == 0:
            return hair
        if i == 1:
            return skin
        if y < 2:
            return hair
        if i == 3 and y == 3 and x in (1, 2, 3, 4, 5, 6):
            return (10, 10, 12)  # 선글라스
        if i == 5 and y < 6:
            return hair
        return skin

    def body(i, x, y, w, h):
        if i == 3 and 3 <= x <= 4:
            return (150, 20, 24) if y < 7 else shirt  # 셔츠 깃과 붉은 넥타이
        if i == 3 and 2 <= x <= 5 and y < 4:
            return shirt
        return suit

    def arm(i, x, y, w, h):
        if i == 1 or (i >= 2 and y >= h - 2):
            return skin
        return suit

    def leg(i, x, y, w, h):
        if i == 1 or (i >= 2 and y >= h - 2):
            return shoe
        return (22, 22, 26)

    box(0, 0, 8, 8, 8, head)
    box(16, 16, 8, 12, 4, body)
    box(40, 16, 4, 12, 4, arm)
    box(0, 16, 4, 12, 4, leg)
    box(32, 48, 4, 12, 4, arm)
    box(16, 48, 4, 12, 4, leg)
    save_png("textures/entity/yakuza.png", img)


# ---------------------------------------------------------------- 아이템 그림 (16x16)

def items():
    toast = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    p = toast.load()
    crust, bread, jam = (150, 92, 40), (232, 196, 132), (196, 28, 52)
    for y in range(2, 15):
        for x in range(2, 14):
            top = y < 6
            inside = (x - 8) ** 2 / 36 + (y - 5) ** 2 / 9 <= 1 if top else 2 <= x <= 13
            if not inside:
                continue
            edge = x in (2, 13) or y == 14 or (top and (x - 8) ** 2 / 36 + (y - 5) ** 2 / 9 > 0.7)
            c = crust if edge else bread
            if not edge and 4 <= x <= 11 and 5 <= y <= 12 and (x * 3 + y * 5) % 7 != 0:
                c = jam if (x + y) % 5 else (240, 70, 90)
            p[x, y] = c + (255,)
    save_png("textures/item/jam_toast.png", toast)

    can = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    p = can.load()
    for y in range(3, 16):
        for x in range(3, 13):
            c = (58, 92, 64) if x % 3 else (42, 68, 48)
            p[x, y] = c + (255,)
    for x in range(2, 14):
        p[x, 2] = (44, 70, 50, 255)
        p[x, 3] = (36, 56, 40, 255)
    for x in range(6, 10):
        p[x, 1] = (30, 30, 30, 255)
    save_png("textures/item/trash_can.png", can)

    particle = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
    p = particle.load()
    for y in range(16):
        for x in range(16):
            p[x, y] = ((58, 92, 64) if x % 3 else (42, 68, 48)) + (255,)
    save_png("textures/block/trash_can_particle.png", particle)


def jsons():
    write_json("items/jam_toast.json", {"model": {"type": "minecraft:model", "model": "chainsawman:item/jam_toast"}})
    write_json("items/trash_can.json", {"model": {"type": "minecraft:model", "model": "chainsawman:item/trash_can"}})
    write_json("models/item/jam_toast.json", {"parent": "minecraft:item/generated",
                                               "textures": {"layer0": "chainsawman:item/jam_toast"}})
    write_json("models/item/trash_can.json", {"parent": "minecraft:item/generated",
                                               "textures": {"layer0": "chainsawman:item/trash_can"}})
    write_json("models/block/trash_can.json", {"textures": {"particle": "chainsawman:block/trash_can_particle"}})
    variants = {}
    for facing in ("north", "south", "east", "west"):
        for occ in ("false", "true"):
            for opn in ("false", "true"):
                variants[f"facing={facing},occupied={occ},open={opn}"] = {"model": "chainsawman:block/trash_can"}
    write_json("blockstates/trash_can.json", {"variants": variants})
    write_json("data:recipe/jam_toast.json", {
        "type": "minecraft:crafting_shapeless", "category": "misc",
        "ingredients": ["minecraft:bread", "minecraft:sweet_berries"],
        "result": {"id": "chainsawman:jam_toast", "count": 2}})
    write_json("data:recipe/trash_can.json", {
        "type": "minecraft:crafting_shaped", "category": "decorations",
        "pattern": ["I I", "IGI", "III"],
        "key": {"I": "minecraft:iron_ingot", "G": "minecraft:green_dye"},
        "result": {"id": "chainsawman:trash_can", "count": 1}})
    write_json("data:loot_table/blocks/trash_can.json", {
        "type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item",
                                                                         "name": "chainsawman:trash_can"}],
                                               "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    sounds = {}
    for name, sub in (("heartbeat", "subtitles.chainsawman.heartbeat"), ("chainsaw_rev", "subtitles.chainsawman.rev"),
                      ("chainsaw_idle", "subtitles.chainsawman.idle"), ("chainsaw_hit", "subtitles.chainsawman.hit"),
                      ("cord_pull", "subtitles.chainsawman.cord"), ("lid_burst", "subtitles.chainsawman.burst"),
                      ("pochita_bark", "subtitles.chainsawman.bark")):
        sounds[name] = {"subtitle": sub, "sounds": ["chainsawman:" + name]}
    write_json("sounds.json", sounds)


if __name__ == "__main__":
    form()
    pochita()
    trash_can()
    yakuza()
    items()
    jsons()
    print("assets written")
