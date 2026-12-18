"""Turntable-style preview sheet of the 3D spear (orthographic, textured)."""
import os
import sys
import numpy as np
import cv2

sys.path.insert(0, os.path.dirname(__file__))
import gen_spear  # noqa: E402
from mcmodel import render, rot_matrix  # noqa: E402

OUT = os.path.join(os.path.dirname(__file__), "..", "preview")


def ortho(yaw, pitch, scale, size, center):
    R = rot_matrix("x", pitch) @ rot_matrix("y", yaw)

    def M(P):
        V = (R @ (P - center).T).T * scale
        V[:, 0] += size / 2
        V[:, 1] += size / 2            # y up (render() flips to screen)
        out = np.stack([V[:, 0], V[:, 1], V[:, 2]], axis=1)
        return out
    return M


def render_ortho(E, tex, yaw, pitch, scale, size, center):
    M0 = ortho(yaw, pitch, scale, size, center)

    # render() expects view coords with y up for normals; we pass screen coords and
    # flip normals' y sign effect by using a wrapper
    def M(P):
        V = M0(P)
        return np.stack([V[:, 0], V[:, 1], V[:, 2]], axis=1)
    img = render(E, tex, lambda P: _flipy(M(P), size), size=size)
    return img


def _flipy(V, size):
    # render() wants y up and uses x,y directly as pixel coords; convert back
    out = V.copy()
    out[:, 1] = V[:, 1]
    return out


def checker(size, c1=(38, 38, 46), c2=(30, 30, 37)):
    img = np.zeros((size, size, 3), np.uint8)
    s = 16
    for y in range(0, size, s):
        for x in range(0, size, s):
            img[y:y + s, x:x + s] = c1 if (x // s + y // s) % 2 == 0 else c2
    return img


def composite(rgba, bg):
    a = rgba[..., 3:4] / 255.0
    return (rgba[..., :3] * a + bg * (1 - a)).astype(np.uint8)


def main():
    E, tex = gen_spear.main()
    os.makedirs(OUT, exist_ok=True)
    size = 520
    views = [(0, 0, "front"), (90, 0, "side"), (35, -20, "3/4"), (-140, 18, "back 3/4")]
    tiles = []
    for yaw, pitch, label in views:
        M = ortho(yaw, pitch, 10.0, size, np.array([8, 8, 8.0]))

        def Mv(P, M=M):
            V = M(P)
            V[:, 1] = V[:, 1]
            return V
        # render() treats V[:,1] as screen y directly when orthographic; normals use V too.
        img = render(E, tex, Mv, size=size)
        img = img[::1]
        t = composite(img, checker(size))
        cv2.putText(t, label, (10, 24), cv2.FONT_HERSHEY_SIMPLEX, 0.6, (230, 230, 230), 1, cv2.LINE_AA)
        tiles.append(t)
    # close-up of the head
    M = ortho(28, -12, 34.0, size, np.array([8, 25.5, 8.0]))
    img = render(E, tex, M, size=size)
    t = composite(img, checker(size))
    cv2.putText(t, "head close-up", (10, 24), cv2.FONT_HERSHEY_SIMPLEX, 0.6, (230, 230, 230), 1, cv2.LINE_AA)
    tiles.append(t)
    sheet = np.concatenate(tiles, axis=1)
    cv2.imwrite(os.path.join(OUT, "spear_model.png"), cv2.cvtColor(sheet, cv2.COLOR_RGB2BGR))
    big = cv2.resize(tex, (256, 256), interpolation=cv2.INTER_NEAREST)
    cv2.imwrite(os.path.join(OUT, "spear_atlas.png"), cv2.cvtColor(big, cv2.COLOR_RGBA2BGRA))
    print("ok")


if __name__ == "__main__":
    main()
