"""
Player rig = the vanilla PlayerEntityModel + playerAnimator transform chain, in numpy.

Used to (1) turn high-level poses (torso/arm angles relative to the torso)
into the absolute part values playerAnimator wants, and (2) render previews
of the player holding the 3D spear exactly the way the game chains it:

  entity:   scale(-1,-1,1) . translate(0,-1.501,0)          (model px, Y down, front = -Z)
  body:     translate(b.xyz + 0.7) . Rz Ry Rx . translate(-0.7)   (playerAnimator "body", blocks)
  arm:      translate(pivot/16) . rotationZYX(roll, yaw, pitch)
  held item (HeldItemFeatureRenderer): rotX(-90) . rotY(180) . translate(+-1/16, 2/16, -10/16)
  playerAnimator "rightItem": translate(pos/16) . Rz . Ry . Rx
  display:  translate(t) . rotationXYZ(rx, ry, rz) . scale(s) . translate(-0.5)
"""
import math
import numpy as np

D2R = math.pi / 180.0


def Rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0, 0], [0, c, -s, 0], [0, s, c, 0], [0, 0, 0, 1]], float)


def Ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s, 0], [0, 1, 0, 0], [-s, 0, c, 0], [0, 0, 0, 1]], float)


def Rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0, 0], [s, c, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]], float)


def T(x, y, z):
    m = np.eye(4)
    m[:3, 3] = (x, y, z)
    return m


def S(x, y=None, z=None):
    y = x if y is None else y
    z = x if z is None else z
    return np.diag([x, y, z, 1.0])


def zyx(p, y, r):
    """ModelPart rotation: rotationZYX(roll, yaw, pitch) = Rz*Ry*Rx (radians)."""
    return Rz(r) @ Ry(y) @ Rx(p)


def euler_zyx(R):
    """Inverse of zyx(): 3x3 (or 4x4) -> (pitch, yaw, roll) radians."""
    R = R[:3, :3]
    sy = -R[2, 0]
    sy = max(-1.0, min(1.0, sy))
    yaw = math.asin(sy)
    if abs(sy) < 0.9999:
        pitch = math.atan2(R[2, 1], R[2, 2])
        roll = math.atan2(R[1, 0], R[0, 0])
    else:
        pitch = math.atan2(-R[1, 2], R[1, 1])
        roll = 0.0
    return pitch, yaw, roll


# vanilla rest pivots (model px)
REST = {
    "head": (0.0, 0.0, 0.0),
    "torso": (0.0, 0.0, 0.0),
    "rightArm": (-5.0, 2.0, 0.0),
    "leftArm": (5.0, 2.0, 0.0),
    "rightLeg": (-1.9, 12.0, 0.1),
    "leftLeg": (1.9, 12.0, 0.1),
}

# cuboids relative to the pivot (model px)
CUBES = {
    "head": ((-4, -8, -4), (4, 0, 4)),
    "torso": ((-4, 0, -2), (4, 12, 2)),
    "rightArm": ((-3, -2, -2), (1, 10, 2)),
    "leftArm": ((-1, -2, -2), (3, 10, 2)),
    "rightLeg": ((-2, 0, -2), (2, 12, 2)),
    "leftLeg": ((-2, 0, -2), (2, 12, 2)),
}


def solve(pose):
    """
    pose (degrees):
      torso: (pitch, yaw, roll) about the neck, hips kept on the legs
      head / rightArm / leftArm: rotation RELATIVE to the torso
      rightLeg / leftLeg: absolute
      body: (pitch, yaw, roll) whole player, bodyPos: (x,y,z) blocks
      rightItem: (pitch, yaw, roll), rightItemPos (px)
      armReach: {"rightArm": dz...} optional extra pivot offset in torso space
    returns {part: dict(x,y,z,pitch,yaw,roll)} absolute (radians for angles), only parts present.
    """
    out = {}
    tp, ty, tr = [a * D2R for a in pose.get("torso", (0, 0, 0))]
    Rt = zyx(tp, ty, tr)
    hip = np.array([0.0, 12.0, 0.0])
    top = hip - (Rt[:3, :3] @ np.array([0.0, 12.0, 0.0]))
    if "torso" in pose:
        out["torso"] = dict(x=top[0], y=top[1], z=top[2], pitch=tp, yaw=ty, roll=tr)
    for part in ("head", "rightArm", "leftArm"):
        if part in pose:
            p, y, r = [a * D2R for a in pose[part]]
            R = Rt @ zyx(p, y, r)
            ap, ay, ar = euler_zyx(R)
            local = np.array(REST[part]) + np.array(pose.get(part + "Offset", (0, 0, 0)))
            piv = top + Rt[:3, :3] @ local
            out[part] = dict(x=piv[0], y=piv[1], z=piv[2], pitch=ap, yaw=ay, roll=ar)
    for part in ("rightLeg", "leftLeg"):
        if part in pose:
            p, y, r = [a * D2R for a in pose[part]]
            piv = np.array(REST[part]) + np.array(pose.get(part + "Offset", (0, 0, 0)))
            out[part] = dict(x=piv[0], y=piv[1], z=piv[2], pitch=p, yaw=y, roll=r)
    if "body" in pose or "bodyPos" in pose:
        p, y, r = [a * D2R for a in pose.get("body", (0, 0, 0))]
        bx, by, bz = pose.get("bodyPos", (0, 0, 0))
        out["body"] = dict(x=bx, y=by, z=bz, pitch=p, yaw=y, roll=r)
    if "rightItem" in pose:
        p, y, r = [a * D2R for a in pose["rightItem"]]
        ix, iy, iz = pose.get("rightItemPos", (0, 0, 0))
        out["rightItem"] = dict(x=ix, y=iy, z=iz, pitch=p, yaw=y, roll=r)
    for k in ("rightArm", "leftArm", "rightLeg", "leftLeg", "torso"):
        if k in out and (k + "Bend") in pose:
            out[k]["bend"] = pose[k + "Bend"] * D2R
            out[k]["axis"] = pose.get(k + "BendAxis", 0) * D2R
    return out


def full_parts(solved):
    """Fill the parts the animation does not touch with the vanilla standing pose."""
    parts = {}
    for k, (x, y, z) in REST.items():
        parts[k] = dict(x=x, y=y, z=z, pitch=0.0, yaw=0.0, roll=0.0)
    # vanilla idle arms hang with a tiny outward roll
    parts["rightArm"]["roll"] = 0.05
    parts["leftArm"]["roll"] = -0.05
    for k, v in solved.items():
        parts[k] = dict(v)
    return parts


def part_matrix(p):
    return T(p["x"], p["y"], p["z"]) @ zyx(p["pitch"], p["yaw"], p["roll"])


def model_to_world(parts):
    """4x4 taking model px (Y down) to world px (Y up, player's right = +X, front = -Z)."""
    M = S(-1, -1, 1) @ T(0, -24.016, 0)
    if "body" in parts:
        b = parts["body"]
        B = (T(b["x"] * 16, b["y"] * 16 + 11.2, b["z"] * 16) @ Rz(b["roll"]) @ Ry(b["yaw"]) @ Rx(b["pitch"])
             @ T(0, -11.2, 0))
        M = B @ M
    return M


def display_matrix(rot, trans, scale):
    rx, ry, rz = [a * D2R for a in rot]
    return T(*trans) @ Rx(rx) @ Ry(ry) @ Rz(rz) @ S(scale) @ T(-8, -8, -8)


def held_item_matrix(parts, display, arm="rightArm"):
    """model px of the item model -> model px of the player (third person, right hand)."""
    M = part_matrix(parts[arm]) @ Rx(-90 * D2R) @ Ry(180 * D2R) @ T(1 if arm == "rightArm" else -1, 2, -10)
    if "rightItem" in parts and arm == "rightArm":
        it = parts["rightItem"]
        M = M @ T(it["x"], it["y"], it["z"]) @ Rz(it["roll"]) @ Ry(it["yaw"]) @ Rx(it["pitch"])
    return M @ display_matrix(*display)


def hand_point(parts, arm):
    """Centre of the fist (model px)."""
    local = np.array([-1.0 if arm == "rightArm" else 1.0, 10.0, 0.0, 1.0])
    return (part_matrix(parts[arm]) @ local)[:3]
