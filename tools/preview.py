#!/usr/bin/env python3
"""
게임 밖 미리보기: GeckoLib geo.json + 텍스처를 간단한 소프트웨어 렌더러로 그린다 (게임 화면이 아님).
모양·텍스처 배치·비율을 확인하는 용도. 결과: tools/out/preview_*.png
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), "..")
ASSETS = os.path.join(ROOT, "src/main/resources/assets/relicblade")
OUT = os.path.join(os.path.dirname(__file__), "out")


def rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def geck_rot(rot):
    """GeckoLib: (-x, -y, z) 라디안, Z·Y·X 순서"""
    if not rot:
        return np.eye(3)
    x, y, z = [math.radians(v) for v in rot]
    return rz(z) @ ry(-y) @ rx(-x)


def mirror(p):
    return np.array([-p[0], p[1], p[2]], dtype=float)


def load(kind, name):
    geo = json.load(open(os.path.join(ASSETS, "geo", kind, name + ".geo.json")))["minecraft:geometry"][0]
    tex = np.asarray(Image.open(os.path.join(ASSETS, "textures", kind, name + ".png")).convert("RGBA"))
    glow_path = os.path.join(ASSETS, "textures", kind, name + "_glowmask.png")
    glow = np.asarray(Image.open(glow_path).convert("RGBA")) if os.path.exists(glow_path) else None
    return geo, tex, glow


def quads(geo, bone_extra=None):
    """(4 꼭짓점, 4 uv, 면 이름) 목록 (렌더 좌표 = 픽셀, x 거울)"""
    bones = {b["name"]: b for b in geo["bones"]}

    out = []
    for b in geo["bones"]:
        # 누적 변환: p -> R p + t
        chain = []
        n = b["name"]
        while n:
            chain.append(bones[n])
            n = bones[n].get("parent")
        R = np.eye(3)
        t = np.zeros(3)
        for bb in chain:  # 자식 -> 부모 순서로 바깥에 곱한다
            piv = mirror(bb["pivot"])
            Rb = geck_rot(bb.get("rotation"))
            if bone_extra and bb["name"] in bone_extra:
                Rb = Rb @ bone_extra[bb["name"]]
            # p' = Rb (p - piv) + piv
            R = Rb @ R
            t = Rb @ (t - piv) + piv
        for c in b.get("cubes", []):
            o = np.array(c["origin"], float)
            s = np.array(c["size"], float)
            inf = c.get("inflate", 0)
            o = o - inf
            s = s + 2 * inf
            x0, y0, z0 = o
            x1, y1, z1 = o + s
            corners = {
                "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
                "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
                "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
                "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
                "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
                "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
            }
            Rc = geck_rot(c.get("rotation"))
            pc = mirror(c["pivot"]) if "pivot" in c else np.zeros(3)
            for f, pts in corners.items():
                uvd = c["uv"].get(f)
                if not uvd:
                    continue
                u, v = uvd["uv"]
                w, h = uvd["uv_size"]
                uvs = [(u, v), (u + w, v), (u + w, v + h), (u, v + h)]
                ps = []
                for p in pts:
                    q = mirror(p)
                    if "rotation" in c:
                        q = Rc @ (q - pc) + pc
                    q = R @ q + t
                    ps.append(q)
                out.append((np.array(ps), np.array(uvs, float), f))
    return out


LIGHT = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.62, "west": 0.62}


def render(geo, tex, glow, view, size=512, scale=None, center=None, bg=(46, 48, 56), bone_extra=None):
    qs = quads(geo, bone_extra)
    pts = np.concatenate([q[0] for q in qs]) @ view.T
    lo, hi = pts.min(0), pts.max(0)
    if center is None:
        center = (lo + hi) / 2
    if scale is None:
        scale = size * 0.86 / max(hi[0] - lo[0], hi[1] - lo[1])
    img = np.zeros((size, size, 3), np.float32) + np.array(bg, np.float32)
    zbuf = np.full((size, size), -1e9, np.float32)
    th, tw = tex.shape[:2]
    for P, UV, f in qs:
        V = P @ view.T
        sx = (V[:, 0] - center[0]) * scale + size / 2
        sy = size / 2 - (V[:, 1] - center[1]) * scale
        sz = V[:, 2]
        normal = np.cross(V[1] - V[0], V[2] - V[0])
        if normal[2] <= 0:
            continue
        shade = 0.55 + 0.45 * abs(normal[2]) / (np.linalg.norm(normal) + 1e-9)
        for tri in ((0, 1, 2), (0, 2, 3)):
            xs, ys, zs = sx[list(tri)], sy[list(tri)], sz[list(tri)]
            uv = UV[list(tri)]
            minx, maxx = int(max(0, math.floor(xs.min()))), int(min(size - 1, math.ceil(xs.max())))
            miny, maxy = int(max(0, math.floor(ys.min()))), int(min(size - 1, math.ceil(ys.max())))
            if minx > maxx or miny > maxy:
                continue
            gy, gx = np.mgrid[miny:maxy + 1, minx:maxx + 1].astype(np.float32) + 0.5
            d = (ys[1] - ys[2]) * (xs[0] - xs[2]) + (xs[2] - xs[1]) * (ys[0] - ys[2])
            if abs(d) < 1e-9:
                continue
            l0 = ((ys[1] - ys[2]) * (gx - xs[2]) + (xs[2] - xs[1]) * (gy - ys[2])) / d
            l1 = ((ys[2] - ys[0]) * (gx - xs[2]) + (xs[0] - xs[2]) * (gy - ys[2])) / d
            l2 = 1 - l0 - l1
            inside = (l0 >= -1e-4) & (l1 >= -1e-4) & (l2 >= -1e-4)
            z = l0 * zs[0] + l1 * zs[1] + l2 * zs[2]
            region = zbuf[miny:maxy + 1, minx:maxx + 1]
            mask = inside & (z > region)
            if not mask.any():
                continue
            u = l0 * uv[0, 0] + l1 * uv[1, 0] + l2 * uv[2, 0]
            v = l0 * uv[0, 1] + l1 * uv[1, 1] + l2 * uv[2, 1]
            ui = np.clip(np.floor(u).astype(int), 0, tw - 1)
            vi = np.clip(np.floor(v).astype(int), 0, th - 1)
            col = tex[vi, ui]
            alpha = col[..., 3] > 0
            mask &= alpha
            rgb = col[..., :3].astype(np.float32) * shade * LIGHT[f]
            if glow is not None:
                gcol = glow[vi, ui]
                lit = gcol[..., 3] > 0
                rgb[lit] = gcol[lit][:, :3]
            sub = img[miny:maxy + 1, minx:maxx + 1]
            sub[mask] = rgb[mask]
            region[mask] = z[mask]
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8))


def view_matrix(yaw, pitch):
    return rx(math.radians(pitch)) @ ry(math.radians(yaw))


def main():
    os.makedirs(OUT, exist_ok=True)
    sheets = []
    for kind, name, views in (("item", "relic_blade_lv1", [(30, 15), (-150, 15), (90, 5)]),
                              ("item", "relic_blade_lv2", [(30, 15), (-150, 15), (90, 5)]),
                              ("entity", "embedded_blade", [(35, 22), (-120, 18), (0, 8)])):
        geo, tex, glow = load(kind, name)
        imgs = [render(geo, tex, glow, view_matrix(y, p), size=560) for y, p in views]
        sheet = Image.new("RGB", (560 * len(imgs), 580), (30, 30, 34))
        for i, im in enumerate(imgs):
            sheet.paste(im, (560 * i, 20))
        ImageDraw.Draw(sheet).text((8, 4), name + "  (self-renderer preview, not in-game)", fill=(220, 220, 220))
        sheet.save(os.path.join(OUT, "preview_%s.png" % name))
        sheets.append(sheet)
    print("saved to", OUT)


if __name__ == "__main__":
    main()
