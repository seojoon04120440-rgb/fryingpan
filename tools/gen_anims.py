"""
playerAnimator (emotecraft v3 JSON) motions for the Spear of Ares.

Every keyframe is written as a high-level pose (torso/head/arms relative to the
torso, legs absolute) and solved by rig.solve() so that the shoulders and the
neck stay attached when the torso turns or leans. Then:
  - the spear direction of the keyframe ("spear": direction, side) is turned into a
    playerAnimator "rightItem" rotation (posekit.solve_item), so the spear points
    exactly where the move needs it whatever the arm is doing;
  - two-handed keyframes ("left_grip": px along the shaft) solve the left arm by IK
    so the off hand really closes on the shaft.

Limits kept for grounded moves (user feedback on earlier mods): legs within +-12
degrees, whole-body rotation within +-8 degrees, no sinking the body into the floor.
Writes assets/ares_spear/player_animation/*.json and preview/anim_<name>.png
"""
import json
import math
import os
import sys
import numpy as np
import cv2

sys.path.insert(0, os.path.dirname(__file__))
import rig  # noqa: E402
import posekit as P  # noqa: E402

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "ares_spear", "player_animation")
PREV = os.path.join(os.path.dirname(__file__), "..", "preview")

# model-space directions (Y down, front = -Z, player's right = -X)
UP = np.array([0.0, -1.0, 0.0])
DOWN = np.array([0.0, 1.0, 0.0])
FWD = np.array([0.0, 0.0, -1.0])
BACK = np.array([0.0, 0.0, 1.0])
RIGHT = np.array([-1.0, 0.0, 0.0])
LEFT = np.array([1.0, 0.0, 0.0])


def d(*v):
    v = np.array(v, float)
    return v / np.linalg.norm(v)


def guard_pose(breath=0.0):
    """The standing-guard stance: spear planted upright at the right side, butt by the foot."""
    return {
        "torso": (0, 9 + breath * 1.0, 0),
        "rightArm": (-33 - breath * 2.0, -6, 15),
        "leftArm": (4 - breath * 3.0, 6, -9 - breath * 2.0),
        "spear": (d(-0.13, -1, -0.14), BACK),
    }


ANIMS = {}


def anim(name, length, keys, loop=False, return_tick=0, parts=None, stop_extra=4, first_person=False, note=""):
    ANIMS[name] = dict(length=length, keys=keys, loop=loop, return_tick=return_tick, parts=parts,
                       stop_extra=stop_extra, first_person=first_person, note=note)


# ------------------------------------------------------------------ idle (standing) and walking
legs_stance = {"rightLeg": (2, 0, 3), "leftLeg": (-7, -4, -3)}
anim("spear_idle", 80, [
    (0, {**guard_pose(0.0), **legs_stance}, "INOUTSINE"),
    (40, {**guard_pose(1.0), **legs_stance}, "INOUTSINE"),
    (80, {**guard_pose(0.0), **legs_stance}, "INOUTSINE"),
], loop=True, return_tick=0, note="standing guard, legs in a relaxed stance")

anim("spear_walk", 40, [
    (0, guard_pose(0.0), "INOUTSINE"),
    (20, guard_pose(0.6), "INOUTSINE"),
    (40, guard_pose(0.0), "INOUTSINE"),
], loop=True, return_tick=0, note="same upper body, legs left to vanilla walking")

# ------------------------------------------------------------------ extended thrust (12 ticks)
anim("spear_thrust", 13, [
    (0, guard_pose(0.0), "OUTQUAD"),
    (3, {"torso": (0, 28, 0), "rightArm": (-74, 18, 0), "leftArm": (-70, -30, 0),
         "spear": (d(0.05, -0.08, -1), DOWN), "left_grip": 6.5, "slide": -2.0,
         "rightLeg": (6, 0, 2), "leftLeg": (-8, 0, -2), "body": (0, 0, 0)}, "OUTEXPO"),
    (5, {"torso": (0, -20, 0), "rightArm": (-90, -6, 0), "leftArm": (-80, 10, 0),
         "spear": (d(0.0, 0.02, -1), DOWN), "left_grip": 9.0, "slide": 6.0,
         "rightLeg": (11, 0, 2), "leftLeg": (-12, 0, -2), "body": (6, 0, 0)}, "LINEAR"),
    (8, {"torso": (0, -18, 0), "rightArm": (-88, -4, 0), "leftArm": (-78, 8, 0),
         "spear": (d(0.0, 0.0, -1), DOWN), "left_grip": 8.8, "slide": 5.0,
         "rightLeg": (10, 0, 2), "leftLeg": (-11, 0, -2), "body": (5, 0, 0)}, "INOUTSINE"),
    (13, {**guard_pose(0.0), "rightLeg": (0, 0, 0), "leftLeg": (0, 0, 0), "body": (0, 0, 0)}, "INOUTSINE"),
], first_person=True, note="windup -> lunge -> recover, two-handed, banner hangs under the shaft")

# ------------------------------------------------------------------ war's roar (30 ticks)
anim("wars_roar", 30, [
    (0, {**guard_pose(0.0), "head": (0, 0, 0), "rightLeg": (0, 0, 0), "leftLeg": (0, 0, 0)}, "OUTQUAD"),
    (6, {"torso": (16, 6, 0), "head": (14, 0, 0), "rightArm": (-28, 22, 10), "leftArm": (-30, 24, 0),
         "spear": (d(-0.1, -1, -0.25), BACK), "rightLeg": (4, 0, 5), "leftLeg": (-4, 0, -5)}, "OUTBACK"),
    (10, {"torso": (-12, 0, 0), "head": (-30, 0, 0), "rightArm": (-168, -8, 14), "leftArm": (-18, 0, -78),
          "spear": (d(-0.12, -1, 0.18), BACK), "rightLeg": (2, 0, 9), "leftLeg": (-2, 0, -9)}, "INOUTSINE"),
    (21, {"torso": (-10, 0, 0), "head": (-26, 4, 0), "rightArm": (-164, -6, 12), "leftArm": (-14, 0, -72),
          "spear": (d(-0.1, -1, 0.15), BACK), "rightLeg": (2, 0, 9), "leftLeg": (-2, 0, -9)}, "INOUTQUAD"),
    (30, {**guard_pose(0.0), "head": (0, 0, 0), "rightLeg": (0, 0, 0), "leftLeg": (0, 0, 0)}, "INOUTSINE"),
], first_person=False, note="gather -> chest out, spear and fist up, roar to the sky")

# ------------------------------------------------------------------ meteor slam
overhead_down = (d(0.0, 0.75, -0.66), UP)
anim("slam_charge", 16, [
    (0, {"torso": (-6, 0, 0), "head": (6, 0, 0), "rightArm": (-172, 10, -4), "leftArm": (-150, -30, 0),
         "spear": overhead_down, "left_grip": 4.5}, "INOUTSINE"),
    (8, {"torso": (-7, 0, 0), "head": (6, 0, 0), "rightArm": (-175, 10, -5), "leftArm": (-152, -30, 0),
         "spear": (d(0.0, 0.72, -0.69), UP), "left_grip": 4.5}, "INOUTSINE"),
    (16, {"torso": (-6, 0, 0), "head": (6, 0, 0), "rightArm": (-172, 10, -4), "leftArm": (-150, -30, 0),
          "spear": overhead_down, "left_grip": 4.5}, "INOUTSINE"),
], loop=True, return_tick=0, first_person=True, note="charging: reverse grip overhead, legs free to walk")

anim("slam_air", 14, [
    (0, {"torso": (-8, 0, 0), "head": (4, 0, 0), "rightArm": (-170, 10, -4), "leftArm": (-150, -30, 0),
         "spear": overhead_down, "left_grip": 4.5, "rightLeg": (-35, 0, 6), "leftLeg": (-15, 0, -6)}, "OUTQUAD"),
    (6, {"torso": (-14, 0, 0), "head": (-6, 0, 0), "rightArm": (-178, 8, -6), "leftArm": (-160, -28, 0),
         "spear": (d(0.0, 0.6, -0.8), UP), "left_grip": 4.5, "rightLeg": (-55, 0, 8), "leftLeg": (-25, 0, -8)}, "INOUTSINE"),
    (10, {"torso": (12, 0, 0), "head": (20, 0, 0), "rightArm": (-150, 8, -6), "leftArm": (-140, -26, 0),
          "spear": (d(0.0, 0.9, -0.44), UP), "left_grip": 4.5, "rightLeg": (-30, 0, 8), "leftLeg": (-10, 0, -8)}, "INOUTSINE"),
    (14, {"torso": (14, 0, 0), "head": (22, 0, 0), "rightArm": (-146, 8, -6), "leftArm": (-136, -26, 0),
          "spear": (d(0.0, 0.92, -0.4), UP), "left_grip": 4.5, "rightLeg": (-28, 0, 8), "leftLeg": (-8, 0, -8)}, "INOUTSINE"),
], loop=True, return_tick=10, first_person=True, note="leap (tuck) -> dive held until the impact")

anim("slam_impact", 18, [
    (0, {"torso": (34, 0, 0), "head": (26, 0, 0), "rightArm": (-58, 6, -4), "leftArm": (-52, -22, 0),
         "spear": (d(0.0, 1, -0.32), BACK), "left_grip": 4.8, "rightLeg": (12, 0, 10), "leftLeg": (-12, 0, -10),
         "body": (6, 0, 0)}, "LINEAR"),
    (7, {"torso": (30, 0, 0), "head": (20, 0, 0), "rightArm": (-55, 6, -4), "leftArm": (-50, -22, 0),
         "spear": (d(0.0, 1, -0.3), BACK), "left_grip": 4.8, "rightLeg": (12, 0, 10), "leftLeg": (-12, 0, -10),
         "body": (5, 0, 0)}, "INOUTSINE"),
    (18, {**guard_pose(0.0), "head": (0, 0, 0), "rightLeg": (0, 0, 0), "leftLeg": (0, 0, 0), "body": (0, 0, 0)},
     "INOUTSINE"),
], first_person=True, note="spear driven into the ground, braced wide")

# ------------------------------------------------------------------ execution flourish (16 ticks)
anim("execution", 16, [
    (0, guard_pose(0.0), "OUTQUAD"),
    (3, {"torso": (0, -25, 0), "rightArm": (-80, -20, 0), "leftArm": (-10, 0, -40), "spear": (d(0.2, 0.5, -1), DOWN)},
     "LINEAR"),
    (6, {"torso": (0, -10, 0), "rightArm": (-100, 0, 20), "leftArm": (-10, 0, -45), "spear": (d(-1, 0.3, 0.2), DOWN)},
     "LINEAR"),
    (9, {"torso": (0, 15, 0), "rightArm": (-120, 10, 25), "leftArm": (-5, 0, -35), "spear": (d(0.2, -0.4, 1), UP)},
     "OUTQUAD"),
    (12, {**guard_pose(0.0), "torso": (0, 14, 0)}, "INOUTSINE"),
    (16, guard_pose(0.0), "INOUTSINE"),
], first_person=False, note="spin the spear around the body and plant it again")

# ------------------------------------------------------------------ heir's ascension (26 ticks)
anim("ascension", 26, [
    (0, {**guard_pose(0.0), "head": (0, 0, 0)}, "OUTQUAD"),
    (5, {"torso": (12, 0, 0), "head": (20, 0, 0), "rightArm": (-20, 15, 10), "leftArm": (-25, -15, -10),
         "spear": (d(0, -1, -0.2), BACK)}, "OUTBACK"),
    (10, {"torso": (-12, 0, 0), "head": (-34, 0, 0), "rightArm": (-175, -4, 8), "leftArm": (-30, 0, -95),
          "spear": (d(0, -1, 0.05), BACK)}, "INOUTSINE"),
    (19, {"torso": (-11, 0, 0), "head": (-30, 0, 0), "rightArm": (-176, -4, 8), "leftArm": (-28, 0, -92),
          "spear": (d(0, -1, 0.05), BACK)}, "INOUTSINE"),
    (26, {**guard_pose(0.0), "head": (0, 0, 0)}, "INOUTSINE"),
], note="crouch, then burst upright with the spear raised")

# ------------------------------------------------------------------ succession ritual
anim("ritual_invoke", 40, [
    (0, {"torso": (-6, 0, 0), "head": (-22, 0, 0), "rightArm": (-168, 0, 6), "leftArm": (-35, 0, -42)}, "INOUTSINE"),
    (20, {"torso": (-8, 0, 0), "head": (-26, 0, 0), "rightArm": (-172, 0, 8), "leftArm": (-38, 0, -46)}, "INOUTSINE"),
    (40, {"torso": (-6, 0, 0), "head": (-22, 0, 0), "rightArm": (-168, 0, 6), "leftArm": (-35, 0, -42)}, "INOUTSINE"),
], loop=True, return_tick=0, note="raising the Mark of War to the sky while the omen gathers (no spear yet)")

claim_low = (d(0.0, 1, -0.15), BACK)
anim("ritual_claim", 44, [
    (0, {"torso": (28, 0, 0), "head": (18, 0, 0), "rightArm": (-48, 6, 0), "leftArm": (-46, -14, 0),
         "spear": claim_low, "left_grip": -3.0, "rightLeg": (10, 0, 8), "leftLeg": (-12, 0, -8)}, "INOUTSINE"),
    (6, {"torso": (31, 0, 0), "head": (22, 0, 0), "rightArm": (-44, 6, 0), "leftArm": (-42, -14, 0),
         "spear": claim_low, "left_grip": -3.0, "rightLeg": (12, 0, 9), "leftLeg": (-12, 0, -9)}, "INOUTSINE"),
    (11, {"torso": (26, 0, 0), "head": (16, 0, 0), "rightArm": (-50, 6, 0), "leftArm": (-48, -14, 0),
          "spear": claim_low, "left_grip": -3.0, "rightLeg": (10, 0, 8), "leftLeg": (-12, 0, -8)}, "OUTEXPO"),
    (18, {"torso": (-10, 0, 0), "head": (-24, 0, 0), "rightArm": (-176, 0, 6), "leftArm": (-40, 0, -70),
          "spear": (d(0, -1, 0.05), BACK), "rightLeg": (0, 0, 5), "leftLeg": (0, 0, -5)}, "INOUTSINE"),
    (34, {"torso": (-9, 0, 0), "head": (-22, 0, 0), "rightArm": (-174, 0, 6), "leftArm": (-38, 0, -66),
          "spear": (d(0, -1, 0.05), BACK), "rightLeg": (0, 0, 5), "leftLeg": (0, 0, -5)}, "INOUTSINE"),
    (44, {**guard_pose(0.0), "head": (0, 0, 0), "rightLeg": (0, 0, 0), "leftLeg": (0, 0, 0)}, "INOUTSINE"),
], note="strain to pull the spear out of the altar, then raise it to the sky")


# ------------------------------------------------------------------ solving
def _solve_once(pose):
    hl = {k: v for k, v in pose.items() if k not in ("spear", "left_grip", "slide")}
    solved = rig.solve(hl)
    parts = rig.full_parts(solved)
    if "spear" in pose:
        direction, side = pose["spear"]
        ri = P.solve_item(parts, direction, side)
        slide = pose.get("slide", 0.0)
        Ri = rig.zyx(ri[0] * rig.D2R, ri[1] * rig.D2R, ri[2] * rig.D2R)[:3, :3]
        Dm = (rig.Rx(P.DISPLAY_TP[0][0] * rig.D2R) @ rig.Ry(P.DISPLAY_TP[0][1] * rig.D2R)
              @ rig.Rz(P.DISPLAY_TP[0][2] * rig.D2R))[:3, :3]
        pos = Ri @ Dm @ np.array([0.0, slide, 0.0])
        solved["rightItem"] = dict(x=float(pos[0]), y=float(pos[1]), z=float(pos[2]),
                                   pitch=ri[0] * rig.D2R, yaw=ri[1] * rig.D2R, roll=ri[2] * rig.D2R)
        parts = rig.full_parts(solved)
    miss = 0.0
    if "left_grip" in pose:
        a, miss = P.solve_left_hand(parts, pose["left_grip"] - pose.get("slide", 0.0))
        la = solved.get("leftArm") or parts["leftArm"]
        solved["leftArm"] = dict(x=la["x"], y=la["y"], z=la["z"], pitch=a[0], yaw=a[1], roll=a[2])
    return solved, miss


def solve_key(pose):
    """Two-handed keys: turn the right arm in (yaw) and the spear across the body just enough
    for the left fist to close on the shaft."""
    solved, miss = _solve_once(pose)
    if "left_grip" not in pose or miss < 0.8:
        return solved
    best = (miss, solved, 0, 0)
    rp, ry, rr = pose["rightArm"]
    direction, side = pose["spear"]
    for dyaw in range(-5, -50, -5):
        for lean in (0.0, 0.15, 0.3, 0.45):
            p2 = dict(pose)
            p2["rightArm"] = (rp, ry + dyaw, rr)
            dv = np.array(direction, float) + np.array([lean, 0, 0])   # lean the spear towards the left side
            p2["spear"] = (dv / np.linalg.norm(dv), side)
            s2, m2 = _solve_once(p2)
            score = m2 + abs(dyaw) * 0.02 + lean * 1.0
            if score < best[0] + abs(best[2]) * 0.02 + best[3]:
                best = (m2, s2, dyaw, lean)
            if m2 < 0.5:
                break
    if best[0] > 1.6:
        print(f"   ! left hand misses the shaft by {best[0]:.1f}px (yaw {best[2]}, lean {best[3]})")
    return best[1]


def unwrap(prev, cur):
    """Keep consecutive angles continuous (no 350 degree spins between keyframes)."""
    if prev is None:
        return cur
    out = cur
    while out - prev > math.pi:
        out -= 2 * math.pi
    while out - prev < -math.pi:
        out += 2 * math.pi
    return out


def build(name, spec):
    keys = []
    for tick, pose, ease in spec["keys"]:
        keys.append((tick, solve_key(pose), ease))
    used = set()
    for _, s, _ in keys:
        used |= set(s.keys())
    # parts used anywhere must be present in every keyframe (else they would snap)
    moves = []
    prev = {}
    for tick, s, ease in keys:
        full = rig.full_parts(s)
        mv = {"tick": tick, "easing": "EASE" + ease if ease != "LINEAR" else "LINEAR"}
        for part in sorted(used):
            if part in s:
                p = s[part]
            elif part == "rightItem":
                p = dict(x=0, y=0, z=0, pitch=0, yaw=0, roll=0)
            elif part == "body":
                p = dict(x=0, y=0, z=0, pitch=0, yaw=0, roll=0)
            else:
                p = full[part]
            entry = {}
            for ax in ("x", "y", "z"):
                entry[ax] = round(float(p[ax]), 4)
            for ax in ("pitch", "yaw", "roll"):
                key = (part, ax)
                val = unwrap(prev.get(key), float(p[ax]))
                prev[key] = val
                entry[ax] = round(math.degrees(val), 3)
            if "bend" in p:
                entry["bend"] = round(math.degrees(p["bend"]), 3)
                entry["axis"] = round(math.degrees(p.get("axis", 0)), 3)
            mv[part] = entry
        moves.append(mv)
    length = spec["length"]
    emote = {
        "beginTick": 0,
        "endTick": length,
        "stopTick": length + (0 if spec["loop"] else spec["stop_extra"]),
        "isLoop": spec["loop"],
        "returnTick": spec["return_tick"],
        "nsfw": False,
        "degrees": True,
        "moves": moves,
    }
    data = {"version": 3, "name": name, "author": "ares_spear", "description": spec["note"], "emote": emote}
    return data, keys


def main(preview=True):
    os.makedirs(OUT, exist_ok=True)
    os.makedirs(PREV, exist_ok=True)
    for name, spec in ANIMS.items():
        print("anim", name)
        data, keys = build(name, spec)
        with open(os.path.join(OUT, name + ".json"), "w") as f:
            json.dump(data, f, indent=1)
        if preview:
            tiles = []
            for tick, s, _ in keys:
                yaw = 200 if name != "spear_thrust" else 240
                img = P.render_pose(s, yaw=yaw, size=260, scale=5.2, center_y=17, time_s=tick / 20)
                cv2.putText(img, f"{name} t{tick}", (6, 16), cv2.FONT_HERSHEY_SIMPLEX, 0.42, (235, 235, 235), 1, cv2.LINE_AA)
                tiles.append(img)
            side = []
            for tick, s, _ in keys:
                img = P.render_pose(s, yaw=270, size=260, scale=5.2, center_y=17, time_s=tick / 20)
                side.append(img)
            sheet = np.concatenate([np.concatenate(tiles, 1), np.concatenate(side, 1)], 0)
            cv2.imwrite(os.path.join(PREV, f"anim_{name}.png"), cv2.cvtColor(sheet, cv2.COLOR_RGB2BGR))
    # the Java side needs to know which motions show in first person
    with open(os.path.join(PREV, "anim_index.json"), "w") as f:
        json.dump({k: {"length": v["length"], "loop": v["loop"], "first_person": v["first_person"]}
                   for k, v in ANIMS.items()}, f, indent=1)


if __name__ == "__main__":
    main("--no-preview" not in sys.argv)
