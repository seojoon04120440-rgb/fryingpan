"""Preview sheet of the smooth spear mesh with the waving banner."""
import math
import os
import sys
import numpy as np
import cv2

sys.path.insert(0, os.path.dirname(__file__))
import gen_mesh as G  # noqa: E402
from mesh import Raster  # noqa: E402
from rig import Rx, Ry, T  # noqa: E402

OUT = os.path.join(os.path.dirname(__file__), "..", "preview")


def view(yaw, pitch, center):
    return Rx(math.radians(pitch)) @ Ry(math.radians(yaw)) @ T(-center[0], -center[1], -center[2])


def label(img, text):
    cv2.putText(img, text, (10, 22), cv2.FONT_HERSHEY_SIMPLEX, 0.55, (235, 235, 235), 1, cv2.LINE_AA)
    return img


def main():
    spear, tex, glow = G.main()
    os.makedirs(OUT, exist_ok=True)
    sq = spear.array()
    tiles = []
    for (yaw, pitch, center, scale, ttime, name) in (
        (-25, 8, (8, 8.2, 8), 14.0, 0.0, "3/4 front"),
        (-25, 8, (8, 8.2, 8), 14.0, 0.45, "banner wave t+0.45s"),
        (70, 5, (8, 8.2, 8), 14.0, 0.2, "side"),
        (-35, 15, (8, 19.0, 8), 48.0, 0.1, "head close-up"),
        (-20, 5, (12.0, 11.2, 8), 36.0, 0.3, "banner close-up"),
    ):
        r = Raster(480, 480, ss=2)
        M = view(yaw, pitch, center)
        r.draw(sq, tex, M, ("ortho", scale), glow=glow)
        r.draw(G.banner_mesh(ttime).array(), tex, M, ("ortho", scale), glow=glow)
        tiles.append(label(r.image(), name))
    sheet = np.concatenate(tiles, axis=1)
    cv2.imwrite(os.path.join(OUT, "spear_mesh.png"), cv2.cvtColor(sheet, cv2.COLOR_RGB2BGR))
    small = cv2.resize(tex, (512, 512), interpolation=cv2.INTER_AREA)
    cv2.imwrite(os.path.join(OUT, "spear_atlas.png"), cv2.cvtColor(small, cv2.COLOR_RGBA2BGRA))


if __name__ == "__main__":
    main()
