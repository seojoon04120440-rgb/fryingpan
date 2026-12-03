"""게임 밖에서 모델을 그려 보는 작은 소프트웨어 렌더러 (z 버퍼, 텍스처, 마인크래프트 면 UV 규칙).

게임 화면이 아니므로 실제 모습과 조명은 조금 다를 수 있다.
"""
import math

import numpy as np
from PIL import Image


def rot_matrix(axis, deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    if axis == "x":
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    if axis == "y":
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def face_corners(f, t, face):
    x0, y0, z0 = f
    x1, y1, z1 = t
    # (위치, uv 모서리 번호) 순서: 왼쪽 위, 오른쪽 위, 오른쪽 아래, 왼쪽 아래
    return {
        "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
        "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
        "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
        "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
        "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
        "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
    }[face]


def element_quads(elements, texture, transform=None, tint=None):
    """[(4x3 꼭짓점, 4x2 uv(0..1), 텍스처 배열 또는 색)]"""
    tex = np.asarray(texture.convert("RGBA"), dtype=np.float32) / 255 if texture is not None else None
    quads = []
    for e in elements:
        rot = e.get("rotation")
        for face, spec in e["faces"].items():
            corners = np.array(face_corners(e["from"], e["to"], face), dtype=np.float64)
            if rot:
                o = np.array(rot["origin"], dtype=np.float64)
                corners = (rot_matrix(rot["axis"], rot["angle"]) @ (corners - o).T).T + o
            if transform is not None:
                corners = transform(corners)
            u0, v0, u1, v1 = [c / 16 for c in spec["uv"]]
            uvs = np.array([(u0, v0), (u1, v0), (u1, v1), (u0, v1)])
            quads.append((corners, uvs, tex if tint is None else tint))
    return quads


def box_quads(f, t, color, transform=None):
    els = [{"from": f, "to": t, "faces": {k: {"uv": [0, 0, 16, 16]} for k in
                                           ("north", "south", "east", "west", "up", "down")}}]
    return element_quads(els, None, transform, tint=np.array(color, dtype=np.float32) / 255)


def render(quads, view, size=(600, 600), scale=10.0, center=(0, 0, 0), light=(0.3, 0.8, 0.5), bg=(40, 44, 52),
           fov=None):
    """view: 3x3 (월드 → 화면: x 오른쪽, y 위, z 화면 밖으로). fov 를 주면 원근(카메라는 원점, -z 를 봄)."""
    w, h = size
    img = np.zeros((h, w, 3), dtype=np.float32)
    img[:] = np.array(bg) / 255
    zbuf = np.full((h, w), -1e9)
    light = np.array(light) / np.linalg.norm(light)
    center = np.array(center, dtype=np.float64)
    for corners, uvs, src in quads:
        p = (view @ (corners - center).T).T
        if fov:
            if (p[:, 2] > -0.05).any():
                continue
            f = (h / 2) / math.tan(math.radians(fov) / 2)
            sx = w / 2 + f * p[:, 0] / -p[:, 2]
            sy = h / 2 - f * p[:, 1] / -p[:, 2]
            sz = -1.0 / p[:, 2]
        else:
            sx = w / 2 + p[:, 0] * scale
            sy = h / 2 - p[:, 1] * scale
            sz = p[:, 2]
        n = np.cross(corners[1] - corners[0], corners[3] - corners[0])
        nn = np.linalg.norm(n)
        if nn < 1e-9:
            continue
        n = n / nn
        shade = 0.55 + 0.45 * max(0.0, float(np.dot(view.T @ light, n) if False else np.dot(n, light)))
        for tri in ((0, 1, 2), (0, 2, 3)):
            xs, ys, zs = sx[list(tri)], sy[list(tri)], sz[list(tri)]
            uv = uvs[list(tri)]
            minx, maxx = int(max(0, math.floor(xs.min()))), int(min(w - 1, math.ceil(xs.max())))
            miny, maxy = int(max(0, math.floor(ys.min()))), int(min(h - 1, math.ceil(ys.max())))
            if minx > maxx or miny > maxy:
                continue
            gx, gy = np.meshgrid(np.arange(minx, maxx + 1) + 0.5, np.arange(miny, maxy + 1) + 0.5)
            d = (ys[1] - ys[2]) * (xs[0] - xs[2]) + (xs[2] - xs[1]) * (ys[0] - ys[2])
            if abs(d) < 1e-9:
                continue
            a = ((ys[1] - ys[2]) * (gx - xs[2]) + (xs[2] - xs[1]) * (gy - ys[2])) / d
            b = ((ys[2] - ys[0]) * (gx - xs[2]) + (xs[0] - xs[2]) * (gy - ys[2])) / d
            c = 1 - a - b
            inside = (a >= -1e-6) & (b >= -1e-6) & (c >= -1e-6)
            if not inside.any():
                continue
            z = a * zs[0] + b * zs[1] + c * zs[2]
            sub = zbuf[miny:maxy + 1, minx:maxx + 1]
            mask = inside & (z > sub)
            if not mask.any():
                continue
            if isinstance(src, np.ndarray) and src.ndim == 3:
                u = a * uv[0, 0] + b * uv[1, 0] + c * uv[2, 0]
                v = a * uv[0, 1] + b * uv[1, 1] + c * uv[2, 1]
                th, tw = src.shape[:2]
                tx = np.clip((u * tw).astype(int), 0, tw - 1)
                ty = np.clip((v * th).astype(int), 0, th - 1)
                col = src[ty, tx]
                alpha = col[..., 3]
                mask = mask & (alpha > 0.1)
                rgb = col[..., :3]
            else:
                rgb = np.broadcast_to(src[:3], mask.shape + (3,))
            sub[mask] = z[mask]
            region = img[miny:maxy + 1, minx:maxx + 1]
            region[mask] = rgb[mask] * shade
    return Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8))


def front(elements, texture, path):
    quads = element_quads(elements, texture)
    views = [
        ("front", np.eye(3)),
        ("back", rot_matrix("y", 180)),
        ("side", rot_matrix("y", -90)),
        ("3/4", rot_matrix("x", 15) @ rot_matrix("y", -35)),
    ]
    tiles = [render(quads, v, size=(320, 820), scale=16, center=(8, 8, 8)) for _, v in views]
    out = Image.new("RGB", (320 * len(tiles), 820))
    for i, t in enumerate(tiles):
        out.paste(t, (320 * i, 0))
    out.save(path)
