"""
Pose kit: player + spear previews and the solvers used by the animation generator.

- spear_display(): the third-person display transform (spear upright in the vanilla
  "holding an item" arm pose, banner trailing behind the player)
- solve_item(): playerAnimator "rightItem" rotation that points the spear where a
  keyframe wants it, whatever the arm is doing
- solve_left_hand(): left arm IK so the off hand really grips the shaft
- render_pose(): textured preview (player boxes + smooth spear + waving banner)
"""
import math
import os
import sys
import numpy as np
from scipy.optimize import least_squares

sys.path.insert(0, os.path.dirname(__file__))
import rig  # noqa: E402
from rig import Rx, Ry, Rz, T, S, D2R  # noqa: E402
from mesh import Mesh, Raster  # noqa: E402
import gen_mesh as G  # noqa: E402

GRIP = np.array([8.0, G.GRIP_Y, 8.0])
FIST_R = np.array([-1.0, 8.6, 0.0])   # right fist centre, arm-local px
FIST_L = np.array([1.0, 8.6, 0.0])
VANILLA_HOLD = {"rightArm": dict(x=-5, y=2, z=0, pitch=-18 * D2R, yaw=0.0, roll=0.0)}


def frame_rot(parts, arm="rightArm"):
    """Rotation of the item frame (before rightItem/display) in model space."""
    return (rig.part_matrix(parts[arm]) @ Rx(-90 * D2R) @ Ry(180 * D2R))[:3, :3]


def frame_full(parts, arm="rightArm"):
    return rig.part_matrix(parts[arm]) @ Rx(-90 * D2R) @ Ry(180 * D2R) @ T(1 if arm == "rightArm" else -1, 2, -10)


def target_rot(direction, side):
    """Rotation whose local +Y = direction and local +X ~ side (model space)."""
    y = np.array(direction, float); y /= np.linalg.norm(y)
    x = np.array(side, float); x = x - y * np.dot(x, y); x /= np.linalg.norm(x)
    z = np.cross(x, y)
    return np.stack([x, y, z], axis=1)


def euler_xyz(R):
    """R = Rx(a) Ry(b) Rz(c)  ->  (a, b, c) radians."""
    b = math.asin(max(-1.0, min(1.0, R[0, 2])))
    a = math.atan2(-R[1, 2], R[2, 2])
    c = math.atan2(-R[0, 1], R[0, 0])
    return a, b, c


# ---------------------------------------------------------------- display (third person)
UP = (0.0, -1.0, 0.0)        # model space: Y is down
BACK = (0.0, 0.0, 1.0)       # model space: the player faces -Z


def spear_display():
    parts = rig.full_parts(VANILLA_HOLD)
    F = frame_rot(parts)
    D = F.T @ target_rot(UP, BACK)
    rx, ry, rz = [round(a / D2R, 2) for a in euler_xyz(D)]
    Dm = (Rx(rx * D2R) @ Ry(ry * D2R) @ Rz(rz * D2R))[:3, :3]
    # grip lands on the fist centre
    full = frame_full(parts)
    fist_model = (rig.part_matrix(parts["rightArm"]) @ np.append(FIST_R, 1))[:3]
    target = (np.linalg.inv(full) @ np.append(fist_model, 1))[:3]
    trans = target - Dm @ (GRIP - 8.0)
    return (rx, ry, rz), tuple(round(float(v), 3) for v in trans), 1.0


DISPLAY_TP = spear_display()


def solve_item(parts, direction, side=BACK):
    """rightItem (pitch, yaw, roll) degrees that makes the spear point along `direction`."""
    F = frame_rot(parts)
    D = (Rx(DISPLAY_TP[0][0] * D2R) @ Ry(DISPLAY_TP[0][1] * D2R) @ Rz(DISPLAY_TP[0][2] * D2R))[:3, :3]
    Ri = F.T @ target_rot(direction, side) @ D.T
    p, y, r = rig.euler_zyx(Ri)
    return (p / D2R, y / D2R, r / D2R)


def spear_world(parts):
    """Model-space matrix of the spear model (px)."""
    return rig.held_item_matrix(parts, DISPLAY_TP)


def solve_left_hand(parts, along):
    """Left fist on the shaft, about `along` px from the grip (towards the tip if positive).
    The grip point may slide up to 6 px along the shaft so the arm can actually reach it."""
    W = spear_world(parts)
    g0 = (W @ np.append(GRIP, 1))[:3]
    g1 = (W @ np.append(GRIP + np.array([0, 1.0, 0]), 1))[:3]
    axis = g1 - g0
    piv = np.array([parts["leftArm"]["x"], parts["leftArm"]["y"], parts["leftArm"]["z"]])

    def err(a):
        m = T(*piv) @ rig.zyx(a[0], a[1], a[2])
        f = (m @ np.append(FIST_L, 1))[:3]
        p = g0 + axis * a[3]
        return np.concatenate([(f - p), [a[2] * 0.4, (a[3] - along) * 0.12]])
    best = None
    for guess in ((-1.2, 0.4, 0.0), (-0.6, 0.8, 0.0), (-1.6, 0.0, 0.0), (-2.2, 0.6, 0.2), (-2.8, -0.3, 0.0)):
        r = least_squares(err, list(guess) + [along], bounds=([-4, -3, -1.2, along - 6], [1.5, 3, 1.2, along + 6]))
        if best is None or r.cost < best.cost:
            best = r
    a = best.x
    reach = float(np.linalg.norm(err(a)[:3]))
    return a, reach


# ---------------------------------------------------------------- player mesh for previews
SKIN = (198, 150, 118); TUNIC = (120, 20, 28); ARMOR = (176, 122, 58); HAIR = (40, 26, 20); PANTS = (52, 36, 30)
PALETTE = np.zeros((16, 16, 4), np.uint8)
for i, c in enumerate((SKIN, TUNIC, ARMOR, HAIR, PANTS, (230, 230, 230), (20, 20, 20))):
    PALETTE[:, i * 2:i * 2 + 2, :3] = c
    PALETTE[:, i * 2:i * 2 + 2, 3] = 255
PCOL = {"skin": 0, "tunic": 1, "armor": 2, "hair": 3, "pants": 4, "white": 5, "dark": 6}


def cube(frm, to, col):
    m = Mesh()
    x1, y1, z1 = frm; x2, y2, z2 = to
    u = (PCOL[col] * 2 + 1) / 16.0
    faces = [((0, 0, -1), [(x1, y1, z1), (x2, y1, z1), (x2, y2, z1), (x1, y2, z1)]),
             ((0, 0, 1), [(x1, y1, z2), (x1, y2, z2), (x2, y2, z2), (x2, y1, z2)]),
             ((-1, 0, 0), [(x1, y1, z1), (x1, y2, z1), (x1, y2, z2), (x1, y1, z2)]),
             ((1, 0, 0), [(x2, y1, z1), (x2, y1, z2), (x2, y2, z2), (x2, y2, z1)]),
             ((0, -1, 0), [(x1, y1, z1), (x1, y1, z2), (x2, y1, z2), (x2, y1, z1)]),
             ((0, 1, 0), [(x1, y2, z1), (x2, y2, z1), (x2, y2, z2), (x1, y2, z2)])]
    for n, pts in faces:
        m.add([(*p, u, 0.5, *n) for p in pts])
    return m


def transform(mesh_arr, M):
    a = mesh_arr.copy()
    P = np.concatenate([a[..., :3].reshape(-1, 3), np.ones((a.shape[0] * 4, 1))], axis=1) @ M.T
    a[..., :3] = P[:, :3].reshape(-1, 4, 3)
    N = a[..., 5:8].reshape(-1, 3) @ M[:3, :3].T
    N /= np.linalg.norm(N, axis=1, keepdims=True) + 1e-9
    a[..., 5:8] = N.reshape(-1, 4, 3)
    return a


def player_parts_mesh(parts):
    """List of (quads in model space) for the player boxes."""
    out = []
    spec = {
        "head": [(((-4, -8, -4), (4, 0, 4)), "skin"), (((-4.2, -8.4, -4.2), (4.2, -5.6, 4.2)), "hair"),
                 (((-4.2, -8.4, 2.0), (4.2, -1.5, 4.2)), "hair")],
        "torso": [(((-4, 0, -2), (4, 12, 2)), "tunic"), (((-4.3, 0, -2.3), (4.3, 6.5, 2.3)), "armor")],
        "rightArm": [(((-3, -2, -2), (1, 10, 2)), "skin"), (((-3.25, -2.25, -2.25), (1.25, 2, 2.25)), "armor")],
        "leftArm": [(((-1, -2, -2), (3, 10, 2)), "skin"), (((-1.25, -2.25, -2.25), (3.25, 2, 2.25)), "armor")],
        "rightLeg": [(((-2, 0, -2), (2, 12, 2)), "pants"), (((-2.2, 6, -2.2), (2.2, 12, 2.2)), "armor")],
        "leftLeg": [(((-2, 0, -2), (2, 12, 2)), "pants"), (((-2.2, 6, -2.2), (2.2, 12, 2.2)), "armor")],
    }
    for part, cubes in spec.items():
        M = rig.part_matrix(parts[part])
        for (frm, to), col in cubes:
            out.append(transform(cube(frm, to, col).array(), M))
    return np.concatenate(out, axis=0)


_SPEAR = None


def spear_assets():
    global _SPEAR
    if _SPEAR is None:
        spear = G.build_spear()
        tex, glow = G.paint()
        _SPEAR = (spear.array(), tex, glow)
    return _SPEAR


def render_pose(solved, yaw=200, pitch=8, size=360, time_s=0.0, scale=7.0, center_y=15.0, banner=True):
    parts = rig.full_parts(solved)
    W = rig.model_to_world(parts)
    sq, tex, glow = spear_assets()
    cam = Rx(pitch * D2R) @ Ry(yaw * D2R) @ T(0, -center_y, 0)
    r = Raster(size, size, bg=(34, 34, 42), ss=2)
    # ground grid line
    ground = Mesh()
    ground.add([(-20, 0, -20, 0.69, 0.5, 0, 1, 0), (20, 0, -20, 0.69, 0.5, 0, 1, 0), (20, 0, 20, 0.69, 0.5, 0, 1, 0),
                (-20, 0, 20, 0.69, 0.5, 0, 1, 0)])
    g = ground.array()
    r.draw(g, (PALETTE * np.array([0.35, 0.35, 0.4, 1])).astype(np.uint8), cam, ("ortho", scale))
    r.draw(transform(player_parts_mesh(parts), W), PALETTE, cam, ("ortho", scale))
    SM = W @ rig.held_item_matrix(parts, DISPLAY_TP)
    r.draw(transform(sq, SM), tex, cam, ("ortho", scale), glow=glow)
    if banner:
        r.draw(transform(G.banner_mesh(time_s).array(), SM), tex, cam, ("ortho", scale), glow=glow)
    return r.image()


# ---------------------------------------------------------------- first person
FP_BASE = np.array([0.56 * 16, -0.52 * 16, -0.72 * 16])   # HeldItemRenderer.applyEquipOffset (right hand)


def fp_display(direction=(-0.22, 1.0, -0.62), side=(0.55, 0.0, 1.0), grip_at=(1.4, 1.2, -1.0), scale=0.78):
    """firstperson_righthand display: spear direction / banner side / grip position in view space."""
    Dm = target_rot(direction, side)
    rx, ry, rz = [round(a / D2R, 2) for a in euler_xyz(Dm)]
    Dm = (Rx(rx * D2R) @ Ry(ry * D2R) @ Rz(rz * D2R))[:3, :3]
    trans = np.array(grip_at) - Dm @ ((GRIP - 8.0) * scale)
    return (rx, ry, rz), tuple(round(float(v), 3) for v in trans), scale


def render_fp(display, size=(480, 270), time_s=0.0, fov=70):
    sq, tex, glow = spear_assets()
    w, h = size
    r = Raster(w, h, bg=(120, 160, 205), ss=2)
    f = (h / 2) / math.tan(math.radians(fov / 2))
    M = T(*FP_BASE) @ rig.display_matrix(*display)
    r.draw(transform(sq, np.eye(4)), tex, M, ("persp", f), glow=glow)
    r.draw(G.banner_mesh(time_s).array(), tex, M, ("persp", f), glow=glow)
    img = r.image()
    # crosshair
    cx, cy = w // 2, h // 2
    img[cy - 4:cy + 5, cx] = 255
    img[cy, cx - 4:cx + 5] = 255
    return img
