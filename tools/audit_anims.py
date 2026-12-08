"""모든 playerAnimator 동작 자동 점검 (틱마다 직선 보간으로 훑는다).

- 너무 빠른 회전 (한 틱에 45도 넘게, 스틱 돌리기는 빼고) / 키 사이 150도 넘는 뒤집힘
- 팔이 몸통·머리를 뚫음 (팔 가운데 선의 아래쪽 점들)
- 드럼: 팔·스틱이 북 통이나 심벌 판을 뚫음, 앉은 다리가 바닥을 뚫음
- 신디사이저: 손끝·팔이 건반 몸통 아래로 파고듦
- 반복 동작의 처음·끝이 다름
사용법: python3 tools/audit_anims.py [이름 접두어]
"""
import json
import math
import os
import sys

import numpy as np

import gen_drums as gd
import gen_synth as gs
import layout
from preview import rot_matrix

DIR = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "soundwave", "player_animations")
AXES = ("pitch", "yaw", "roll")
FAST = 45.0
DRUM_FLOOR = 12.0 + gd.HIP


def load(name):
    with open(os.path.join(DIR, name)) as f:
        data = json.load(f)
    tracks = {}
    for m in data["emote"]["moves"]:
        t = m["tick"]
        for part, vals in m.items():
            if part in ("tick", "easing", "turn"):
                continue
            for axis, v in vals.items():
                tracks.setdefault((part, axis), []).append((t, v))
    for k in tracks:
        tracks[k].sort()
    return data["emote"], tracks


def value(track, t):
    if t <= track[0][0]:
        return track[0][1]
    for (t0, v0), (t1, v1) in zip(track, track[1:]):
        if t0 <= t <= t1:
            return v0 if t1 == t0 else v0 + (v1 - v0) * (t - t0) / (t1 - t0)
    return track[-1][1]


def pose(tracks, part, t, default=(0.0, 0.0, 0.0)):
    out = []
    for i, axis in enumerate(AXES):
        tr = tracks.get((part, axis))
        out.append(value(tr, t) if tr else default[i])
    return tuple(out)


def keyed(tracks, part):
    return any((part, a) in tracks for a in AXES)


# ---------------------------------------------------------------- 몸

def in_box(p, lo, hi, shrink=0.6):
    return all(lo[i] + shrink < p[i] < hi[i] - shrink for i in range(3))


def arm_points(side, angles, ys=(4.0, 6.0, 8.0, 9.5)):
    pivot = layout.R_PIVOT if side == "r" else layout.L_PIVOT
    cx = -1.0 if side == "r" else 1.0
    m = layout.arm_matrix(*angles)
    return [pivot + m @ np.array([cx, y, 0.0]) for y in ys]


def body_hits(p):
    if in_box(p, (-4, 0, -2), (4, 12, 2)):
        return "몸통"
    if in_box(p, (-4, -8, -4), (4, 0, 4)):
        return "머리"
    return None


# ---------------------------------------------------------------- 드럼 (배치 좌표로 되돌려 검사)

def drum_old(p):
    """몸 좌표 → 키우기 전 배치 좌표"""
    fx, fy, fz = 8.0 - p[0], DRUM_FLOOR - p[1], p[2] + gd.SEAT_Z
    k = gd.KIT_SCALE
    return np.array([(fx - 8.0) / k + 8.0, fy / k, (fz - gd.SHIFT_Z - gd.THRONE[2]) / k + gd.THRONE[2]])


def cyl(o, c, r, y0, y1, margin=0.3):
    dx, dz = o[0] - c[0], o[2] - c[2]
    return dx * dx + dz * dz < (r - margin) ** 2 and y0 + margin < o[1] < y1 - margin


def drum_hits(p):
    o = drum_old(p)
    sx, sy, sz = gd.SNARE
    if cyl(o, (sx, 0, sz), gd.SNARE_R, sy - gd.SNARE_DEPTH, sy):
        return "스네어"
    fx, fy, fz = gd.FLOOR_TOM
    if cyl(o, (fx, 0, fz), gd.FLOOR_R, fy - gd.FLOOR_DEPTH, fy):
        return "플로어 탐"
    for (c, r, depth), name in zip(gd.TOMS, ("하이 탐", "미드 탐")):
        q = rot_matrix("x", -gd.TILT) @ (o - np.array(c)) + np.array(c)
        if cyl(q, c, r, c[1] - depth / 2, c[1] + depth / 2):
            return name
    kx, ky, kz = gd.KICK
    if (o[0] - kx) ** 2 + (o[1] - ky) ** 2 < (gd.KICK_R - 0.3) ** 2 and gd.KICK_FRONT < o[2] < gd.KICK_BACK:
        return "킥"
    for c, r, tilt, name in ((gd.HIHAT, gd.HIHAT_R, 0.0, "하이햇"), (gd.CRASH, gd.CRASH_R, gd.TILT, "크래시"),
                             (gd.RIDE, gd.RIDE_R, gd.TILT, "라이드")):
        q = rot_matrix("x", -tilt) @ (o - np.array(c)) + np.array(c)
        if (q[0] - c[0]) ** 2 + (q[2] - c[2]) ** 2 < (r - 0.4) ** 2 and abs(q[1] - c[1]) < 0.35:
            return name
    return None


def stick_points(side, arm, stick):
    pivot = layout.R_PIVOT if side == "r" else layout.L_PIVOT
    hand = layout.R_HAND if side == "r" else layout.L_HAND
    ra = layout.arm_matrix(*arm)
    rs = layout.arm_matrix(*stick)
    return [pivot + ra @ (hand + rs @ np.array([0.0, 0.0, -d])) for d in (1.5, 3.0, 4.5)]


# ---------------------------------------------------------------- 신디사이저

SYN_TOP = 24.0 - gs.KEY_TOP


def synth_hits(p):
    """건반 몸통 안 (모델 좌표로 되돌려): 건반·윗판·앞 레일 상자 안으로 0.5 넘게 파고들면"""
    fx, fy, fz = 8.0 - p[0], 24.0 - p[1], p[2] + gs.STAND_Z
    if not (gs.KEY_X0 - 1.6 < fx < gs.KEY_X1 + 1.6):
        return None
    kb = gs.KEY_TOP - 2.2
    back = gs.KEY_FRONT - gs.KEY_LEN
    boxes = ((back, gs.KEY_FRONT, kb, gs.KEY_TOP), (back - 5.4, back, kb, gs.KEY_TOP + 0.55),
             (gs.KEY_FRONT, gs.KEY_FRONT + 0.6, kb, gs.KEY_TOP - 1.05))
    for z0, z1, y0, y1 in boxes:
        if z0 + 0.3 < fz < z1 - 0.1 and y0 < fy < y1 - 0.5:
            return "건반 몸통"
    return None


def audit(name):
    emote, tracks = load(name)
    issues = []
    end = emote["endTick"]
    # 빠른 회전 / 뒤집힘
    for (part, axis), tr in tracks.items():
        if part in ("rightStick", "leftStick", "leftProp") or axis not in AXES:
            continue
        for (t0, v0), (t1, v1) in zip(tr, tr[1:]):
            dt = max(1, t1 - t0)
            if abs(v1 - v0) > 150:
                issues.append(f"{t0}->{t1} {part}.{axis} {v0:.0f}->{v1:.0f} 뒤집힘")
            elif abs(v1 - v0) / dt > FAST:
                issues.append(f"{t0}->{t1} {part}.{axis} {abs(v1 - v0) / dt:.0f}도/틱")
    if emote["isLoop"]:
        for (part, axis), tr in tracks.items():
            if tr[0][0] == 0 and tr[-1][0] == end and abs(tr[0][1] - tr[-1][1]) > 1.0:
                issues.append(f"반복 끝이 다름 {part}.{axis} {tr[0][1]}≠{tr[-1][1]}")
    drum = name.startswith("drum_") and name not in ("drum_carry.json", "drum_clash.json", "drum_inspect.json")
    synth = name.startswith("synth_") and name not in ("synth_carry.json", "synth_press.json", "synth_inspect.json")
    seen = set()
    for t in range(0, end + 1):
        for side, part in (("r", "rightArm"), ("l", "leftArm")):
            if not keyed(tracks, part):
                continue
            arm = pose(tracks, part, t)
            pts = arm_points(side, arm)
            what = next((h for h in map(body_hits, pts) if h), None)
            if what and (part, what) not in seen:
                issues.append(f"{t} {part} 이(가) {what} 을(를) 뚫음 {tuple(round(v) for v in arm)}")
                seen.add((part, what))
            if drum:
                stick_part = "rightStick" if side == "r" else "leftStick"
                sticks = stick_points(side, arm, pose(tracks, stick_part, t)) if keyed(tracks, stick_part) else []
                for idx, p in enumerate(pts[1:] + sticks):
                    h = drum_hits(p)
                    if h and (t, part, h) not in seen and (part, h, t - 1) not in seen:
                        issues.append(f"{t} {part}{'(스틱)' if idx >= len(pts) - 1 else ''} → {h} 뚫음")
                        seen.add((t, part, h))
                        seen.add((part, h, t))
                        break
            if synth:
                for p in pts[1:]:
                    h = synth_hits(p)
                    if h and (part, h, t - 1) not in seen:
                        issues.append(f"{t} {part} → {h}")
                    if h:
                        seen.add((part, h, t))
        if drum:
            for side, part, pivot in (("r", "rightLeg", np.array([-1.9, 12.0, 0.0])), ("l", "leftLeg", np.array([1.9, 12.0, 0.0]))):
                if keyed(tracks, part):
                    foot = pivot + layout.arm_matrix(*pose(tracks, part, t)) @ np.array([0.0, 12.0, -2.0])
                    if foot[1] > DRUM_FLOOR + 0.6 and (part, "floor") not in seen:
                        issues.append(f"{t} {part} 발끝이 바닥을 뚫음 ({foot[1] - DRUM_FLOOR:.1f})")
                        seen.add((part, "floor"))
    return issues


def main():
    prefix = sys.argv[1] if len(sys.argv) > 1 else ""
    total = 0
    for name in sorted(os.listdir(DIR)):
        if not name.startswith(prefix):
            continue
        issues = audit(name)
        total += len(issues)
        if issues:
            print(f"== {name}: {len(issues)}")
            for i in issues[:14]:
                print("   ", i)
            if len(issues) > 14:
                print("    ...")
    print("total", total)


if __name__ == "__main__":
    main()
