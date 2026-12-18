"""
Smooth-mesh toolkit for the spear / altar (no Minecraft cubes).

Everything is built from quads (x, y, z, u, v, nx, ny, nz) in model pixels
(1/16 block), the same space an item model uses: the renderer in the mod
scales by 1/16 after the display transform's translate(-0.5).

- lathe():  surfaces of revolution (shaft, rings, sauroter, pedestal)
- loft():   closed cross-section swept along Y (diamond-section spear head)
- write_bin(): the binary format SpearMesh.java reads
- Raster:   numpy z-buffer rasterizer with Minecraft's entity lighting, for previews
"""
import math
import struct
import numpy as np
import cv2


class Mesh:
    def __init__(self):
        self.quads = []  # list of 4 x (x,y,z,u,v,nx,ny,nz)

    def add(self, q):
        self.quads.append([list(map(float, v)) for v in q])

    def extend(self, other):
        self.quads += other.quads

    def array(self):
        return np.array(self.quads, np.float32).reshape(-1, 4, 8)


def _norm(v):
    n = np.linalg.norm(v)
    return v / n if n > 1e-9 else v


def lathe(profile, seg, region, cx=8.0, cz=8.0, flat=False, phase=0.0, v_range=None, mirror_u=1.0):
    """
    profile: [(y, r), ...] bottom -> top.  region: (u0, v0, u1, v1) in 0..1 atlas coords.
    UV: u = angle around, v = along the profile (arc length), mapped into the region.
    flat=True gives faceted (cut) surfaces.
    """
    m = Mesh()
    P = np.array(profile, float)
    # arc length for v
    L = np.concatenate([[0], np.cumsum(np.hypot(np.diff(P[:, 0]), np.diff(P[:, 1])))])
    total = L[-1] if L[-1] > 0 else 1.0
    if v_range is None:
        v_range = (0.0, 1.0)
    u0, v0, u1, v1 = region

    def uv(a_i, p_i):
        uu = u0 + (u1 - u0) * (a_i / seg) * mirror_u
        t = L[p_i] / total
        vv = v0 + (v1 - v0) * (v_range[0] + (v_range[1] - v_range[0]) * (1 - t))
        return uu, vv

    # smooth profile normals (in the r-y plane): perpendicular to the averaged tangent
    pn = []
    for i in range(len(P)):
        a = P[max(i - 1, 0)]
        b = P[min(i + 1, len(P) - 1)]
        dy, dr = b[0] - a[0], b[1] - a[1]
        pn.append(_norm(np.array([dy, -dr])))  # (radial, y) components
    for i in range(len(P) - 1):
        (ya, ra), (yb, rb) = P[i], P[i + 1]
        if ra < 1e-6 and rb < 1e-6:
            continue
        for k in range(seg):
            a0 = 2 * math.pi * k / seg + phase
            a1 = 2 * math.pi * (k + 1) / seg + phase
            pts = []
            for (ang, ai, yy, rr, pi) in ((a0, k, ya, ra, i), (a1, k + 1, ya, ra, i), (a1, k + 1, yb, rb, i + 1),
                                          (a0, k, yb, rb, i + 1)):
                x = cx + rr * math.cos(ang)
                z = cz + rr * math.sin(ang)
                pts.append((x, yy, z, ang, ai, pi))
            if flat:
                pa = np.array(pts[0][:3]); pb = np.array(pts[1][:3]); pc = np.array(pts[2][:3]); pd = np.array(pts[3][:3])
                fn = _norm(np.cross(pc - pa, pb - pd))
                if np.dot(fn, np.array([math.cos((a0 + a1) / 2), 0, math.sin((a0 + a1) / 2)])) < 0:
                    fn = -fn
            quad = []
            for (x, yy, z, ang, ai, pi) in pts:
                if flat:
                    n = fn
                else:
                    radial, ny = pn[pi]
                    n = np.array([radial * math.cos(ang), ny, radial * math.sin(ang)])
                uu, vv = uv(ai, pi)
                quad.append((x, yy, z, uu, vv, n[0], n[1], n[2]))
            # winding: outward facing (counter-clockwise seen from outside)
            m.add(quad[::-1])
    return m


def loft(stations, uv_fn, cx=8.0, cz=8.0, cap_bottom=False):
    """
    stations: [(y, [(x, z), ...] closed loop, counter-clockwise seen from +Y), ...]
    Strips between loop points; normals are per strip across the section (crisp facets)
    and averaged along Y (smooth along the length).
    uv_fn(x, y, z, side) -> (u, v)
    """
    m = Mesh()
    nS = len(stations)
    npt = len(stations[0][1])
    # face normals per (station segment i, strip j)
    FN = np.zeros((nS - 1, npt, 3))
    for i in range(nS - 1):
        ya, la = stations[i]
        yb, lb = stations[i + 1]
        for j in range(npt):
            j2 = (j + 1) % npt
            a = np.array([cx + la[j][0], ya, cz + la[j][1]])
            b = np.array([cx + la[j2][0], ya, cz + la[j2][1]])
            c = np.array([cx + lb[j2][0], yb, cz + lb[j2][1]])
            d = np.array([cx + lb[j][0], yb, cz + lb[j][1]])
            n = np.cross(b - a, d - a)
            if np.linalg.norm(n) < 1e-9:
                n = np.cross(c - d, a - d) if np.linalg.norm(np.cross(c - d, a - d)) > 1e-9 else np.array([0, 1.0, 0])
            FN[i, j] = _norm(n)
    for i in range(nS - 1):
        ya, la = stations[i]
        yb, lb = stations[i + 1]
        for j in range(npt):
            j2 = (j + 1) % npt

            def vn(si):
                acc = np.zeros(3)
                for s in (si - 1, si):
                    if 0 <= s < nS - 1:
                        acc += FN[s, j]
                return _norm(acc)
            na, nb = vn(i), vn(i + 1)
            pts = [(la[j], ya, na), (la[j2], ya, na), (lb[j2], yb, nb), (lb[j], yb, nb)]
            quad = []
            side = 1 if (la[j][1] + la[j2][1]) >= 0 else -1
            for (xz, yy, n) in pts:
                x, z = cx + xz[0], cz + xz[1]
                u, v = uv_fn(x, yy, z, side)
                quad.append((x, yy, z, u, v, n[0], n[1], n[2]))
            m.add(quad)
    return m


def write_bin(path, parts):
    """parts: [(name, layer:int, Mesh)]  big-endian, read by SpearMesh.java (DataInputStream)."""
    with open(path, "wb") as f:
        f.write(struct.pack(">iii", 0x4152534D, 1, len(parts)))
        for name, layer, mesh in parts:
            nb = name.encode("ascii")
            f.write(struct.pack(">H", len(nb)) + nb)
            arr = mesh.array()
            f.write(struct.pack(">bi", layer, arr.shape[0]))
            f.write(arr.astype(">f4").tobytes())


def flip_winding(mesh):
    out = Mesh()
    for q in mesh.quads:
        out.add(q[::-1])
    return out


# ------------------------------------------------------------------ preview rasterizer
L0 = _norm(np.array([0.2, 1.0, -0.7]))
L1 = _norm(np.array([-0.2, 1.0, 0.7]))


class Raster:
    def __init__(self, w, h, bg=(32, 32, 40), ss=2):
        self.ss = ss
        self.W, self.H = w * ss, h * ss
        self.color = np.zeros((self.H, self.W, 3), np.float32)
        self.color[:] = bg
        self.z = np.full((self.H, self.W), np.inf, np.float32)

    def draw(self, quads, tex, M, proj, light_dirs=(L0, L1), glow=None, two_sided=True, tint=None):
        """
        quads: (n,4,8) array in model px. M: 4x4 model->view (camera looks -Z, y up).
        proj: ('ortho', scale_px) or ('persp', focal_px)
        """
        if len(quads) == 0:
            return
        Ht, Wt = tex.shape[:2]
        P = quads[..., :3].reshape(-1, 3)
        N = quads[..., 5:8].reshape(-1, 3)
        UV = quads[..., 3:5].reshape(-1, 2)
        Ph = np.concatenate([P, np.ones((len(P), 1))], axis=1) @ M.T
        Nv = N @ M[:3, :3].T
        V = Ph[:, :3]
        cx, cy = self.W / 2, self.H / 2
        if proj[0] == "ortho":
            s = proj[1] * self.ss
            sx = cx + V[:, 0] * s
            sy = cy - V[:, 1] * s
            depth = -V[:, 2]
        else:
            f = proj[1] * self.ss
            zc = np.minimum(V[:, 2], -0.01)
            sx = cx + f * V[:, 0] / -zc
            sy = cy - f * V[:, 1] / -zc
            depth = -V[:, 2]
        sx = sx.reshape(-1, 4); sy = sy.reshape(-1, 4); dp = depth.reshape(-1, 4)
        UV = UV.reshape(-1, 4, 2); Nv = Nv.reshape(-1, 4, 3); Vw = V.reshape(-1, 4, 3)
        texf = tex.astype(np.float32)
        glowf = glow.astype(np.float32) if glow is not None else None
        for qi in range(len(sx)):
            for tri in ((0, 1, 2), (0, 2, 3)):
                xs = sx[qi, list(tri)]; ys = sy[qi, list(tri)]
                if proj[0] == "persp" and np.any(Vw[qi, list(tri), 2] > -0.05):
                    continue
                area = (xs[1] - xs[0]) * (ys[2] - ys[0]) - (xs[2] - xs[0]) * (ys[1] - ys[0])
                if abs(area) < 1e-6:
                    continue
                facing = area < 0  # counter-clockwise in screen (y down) => front
                if not two_sided and not facing:
                    continue
                x0 = max(int(np.floor(xs.min())), 0); x1 = min(int(np.ceil(xs.max())) + 1, self.W)
                y0 = max(int(np.floor(ys.min())), 0); y1 = min(int(np.ceil(ys.max())) + 1, self.H)
                if x1 <= x0 or y1 <= y0:
                    continue
                gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
                w0 = ((xs[1] - gx) * (ys[2] - gy) - (xs[2] - gx) * (ys[1] - gy)) / area
                w1 = ((xs[2] - gx) * (ys[0] - gy) - (xs[0] - gx) * (ys[2] - gy)) / area
                w2 = 1 - w0 - w1
                inside = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
                if not inside.any():
                    continue
                d = w0 * dp[qi, tri[0]] + w1 * dp[qi, tri[1]] + w2 * dp[qi, tri[2]]
                zb = self.z[y0:y1, x0:x1]
                vis = inside & (d < zb)
                if not vis.any():
                    continue
                uv = (w0[..., None] * UV[qi, tri[0]] + w1[..., None] * UV[qi, tri[1]] + w2[..., None] * UV[qi, tri[2]])
                tx = np.clip((uv[..., 0] * Wt).astype(int), 0, Wt - 1)
                ty = np.clip((uv[..., 1] * Ht).astype(int), 0, Ht - 1)
                c = texf[ty, tx]
                if c.shape[-1] == 4:
                    vis = vis & (c[..., 3] > 25)
                    if not vis.any():
                        continue
                n = (w0[..., None] * Nv[qi, tri[0]] + w1[..., None] * Nv[qi, tri[1]] + w2[..., None] * Nv[qi, tri[2]])
                n = n / (np.linalg.norm(n, axis=-1, keepdims=True) + 1e-9)
                if not facing:
                    n = -n
                # Minecraft entity lighting (DiffuseLighting in-world lights, view space approx)
                lit = 0.4 + 0.6 * (np.clip((n * light_dirs[0]).sum(-1), 0, None) + np.clip((n * light_dirs[1]).sum(-1), 0, None))
                lit = np.clip(lit, 0, 1)[..., None]
                col = c[..., :3] * lit
                if tint is not None:
                    col = col * np.array(tint, np.float32)
                if glowf is not None:
                    col = col + glowf[ty, tx][..., :3]
                self.color[y0:y1, x0:x1][vis] = np.clip(col[vis], 0, 255)
                zb[vis] = d[vis]

    def image(self):
        img = np.clip(self.color, 0, 255).astype(np.uint8)
        if self.ss > 1:
            img = cv2.resize(img, (self.W // self.ss, self.H // self.ss), interpolation=cv2.INTER_AREA)
        return img

    def alpha(self):
        a = (np.isfinite(self.z)).astype(np.float32) * 255
        if self.ss > 1:
            a = cv2.resize(a, (self.W // self.ss, self.H // self.ss), interpolation=cv2.INTER_AREA)
        return a.astype(np.uint8)
