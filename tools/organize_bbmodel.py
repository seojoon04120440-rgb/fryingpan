"""사용자 .bbmodel 정리 2단계: 뼈 정리 + 묻힌 상자 삭제 + 겹친 텍스처 칸 나누기 (보이는 모양·색은 그대로).

python3 tools/organize_bbmodel.py in.bbmodel out.bbmodel

뼈 정리 (좌표는 그대로, 어느 뼈를 따라 움직일지만 바꿈):
- 팔 옆(가운데에서 4.5 넘게, 높이 20 아래)에 있는 상자/폴더 -> 그쪽 팔뚝(right_forearm / left_forearm)
- 뼈 밖에 떨어진 머리 쪽 상자 -> head 안의 tongue 뼈 (혀): 회전 중심은 입 안쪽 끝
- 내용이 똑같은 폴더는 하나만, 빈 bone* 폴더는 삭제, bone* 이름은 알아보기 쉽게 바꿈
텍스처 칸:
- 같은 칸을 같이 쓰던 면들 중 '모양·크기가 똑같은 조각'(복제한 톱니 등)은 계속 한 칸을 같이 씀
- 그 밖에 칸이 겹치던 면은 모두 자기 칸을 새로 받고, 지금 보이던 그림을 그대로 옮겨 그린다
"""
import base64
import io
import json
import math
import os
import sys
import uuid as uuidlib

from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
import dedupe_bbmodel  # noqa: E402

KEEP = {"root", "waist", "body", "chest_mount", "head", "head_mount", "right_arm", "right_forearm", "right_mount",
        "left_arm", "left_forearm", "left_mount", "right_leg", "right_shin", "left_leg", "left_shin", "tongue"}


def center(e):
    return [(e["from"][i] + e["to"][i]) / 2 for i in range(3)]


def arm_side(e):
    c = center(e)
    if c[1] < 20 and abs(c[0]) > 4.5:
        return "right_forearm" if c[0] > 0 else "left_forearm"
    return None


def organize(d, log):
    groups = {g["uuid"]: g for g in d["groups"]}
    elements = {e["uuid"]: e for e in d["elements"]}

    def name(node):
        return groups[node["uuid"]]["name"]

    def find(nodes, wanted):
        for n in nodes:
            if isinstance(n, str):
                continue
            if name(n) == wanted:
                return n
            r = find(n.get("children", []), wanted)
            if r:
                return r
        return None

    def cubes_in(node):
        out = []
        for c in node.get("children", []):
            out += [c] if isinstance(c, str) else cubes_in(c)
        return out

    def detach(nodes, target):
        for n in list(nodes):
            if n is target:
                nodes.remove(n)
                return True
            if not isinstance(n, str) and detach(n.get("children", []), target):
                return True
        return False

    def sig(node):  # 폴더에 바로 들어 있는 상자들
        return sorted((tuple(round(v, 3) for v in elements[u]["from"]), tuple(round(v, 3) for v in elements[u]["to"]),
                       tuple(round(v, 2) for v in elements[u].get("rotation", [0, 0, 0])))
                      for u in node.get("children", []) if isinstance(u, str) and u in elements)

    head = find(d["outliner"], "head")

    # 1. 같은 내용의 폴더 지우기
    seen = {}
    removed_dup = 0

    def dedupe_groups(nodes):
        nonlocal removed_dup
        for n in list(nodes):
            if isinstance(n, str):
                continue
            if name(n) not in KEEP:
                s = json.dumps(sig(n))
                if sig(n) and s in seen:
                    # 똑같은 상자만 지우고, 그 안의 다른 폴더는 남은 쪽으로 옮긴다
                    keep = seen[s]
                    for c in list(n.get("children", [])):
                        if isinstance(c, str):
                            elements.pop(c, None)
                            removed_dup += 1
                        else:
                            keep.setdefault("children", []).append(c)
                    detach(d["outliner"], n)
                    continue
                seen[s] = n
            dedupe_groups(n.get("children", []))
    dedupe_groups(d["outliner"])
    log["duplicate_folder_cubes_removed"] = removed_dup

    # 2. 팔 옆에 있는 bone* 폴더와 상자를 팔뚝으로
    moved = 0
    forearms = {s: find(d["outliner"], s) for s in ("right_forearm", "left_forearm")}
    for n in list(head.get("children", [])):
        if isinstance(n, str):
            side = arm_side(elements[n])
            if side:
                head["children"].remove(n)
                forearms[side]["children"].append(n)
                moved += 1
        elif name(n) not in KEEP:
            cs = cubes_in(n)
            sides = {arm_side(elements[u]) for u in cs}
            if cs and len(sides) == 1 and None not in sides:
                side = sides.pop()
                head["children"].remove(n)
                forearms[side]["children"].append(n)
                moved += len(cs)
    log["arm_cubes_moved_from_head"] = moved

    # 3. 뼈 밖의 상자: 팔 옆이면 팔뚝, 머리 높이면 머리, 나머지는 가장 가까운 기본 상자(몸통·팔·다리)의 뼈
    loose = [u for u in d["outliner"] if isinstance(u, str)]
    d["outliner"] = [n for n in d["outliner"] if not isinstance(n, str)]
    base = {}
    for bone_name in ("body", "right_arm", "right_forearm", "left_arm", "left_forearm",
                      "right_leg", "right_shin", "left_leg", "left_shin"):
        node = find(d["outliner"], bone_name)
        for u in (node or {}).get("children", []):
            if isinstance(u, str) and elements[u]["name"] == bone_name:
                base[bone_name] = (node, elements[u])
    placed = {}
    for u in loose:
        e = elements[u]
        c = center(e)
        side = arm_side(e)
        if side:
            target = forearms[side]
        elif c[1] >= 24.0 and abs(c[0]) <= 6.0:
            target = head
        else:
            def dist(item):
                b = item[1]
                return sum(max(b["from"][i] - c[i], 0.0, c[i] - b["to"][i]) ** 2 for i in range(3))
            target = min(base.values(), key=dist)[0] if base else head
        target["children"].append(u)
        placed[name(target)] = placed.get(name(target), 0) + 1
    log["loose_cubes_placed"] = placed

    # 4. 빈 bone* 폴더 지우고 이름 정리
    def prune(nodes):
        out = []
        for n in nodes:
            if isinstance(n, str):
                out.append(n if n in elements else None)
                continue
            n["children"] = [c for c in prune(n.get("children", [])) if c is not None]
            if name(n) not in KEEP and not cubes_in(n):
                continue
            out.append(n)
        return out
    d["outliner"] = [n for n in prune(d["outliner"]) if n is not None]
    used = {n["uuid"] for n in _all_nodes(d["outliner"])}
    d["groups"] = [g for g in d["groups"] if g["uuid"] in used]
    for side in ("right", "left"):
        fa = find(d["outliner"], side + "_forearm")
        count = 0
        for n in _all_nodes(fa.get("children", [])):
            g = groups[n["uuid"]]
            if g["name"] not in KEEP:
                count += 1
                g["name"] = f"{side}_saw" + ("" if count == 1 else f"_{count}")
    d["elements"] = [e for e in d["elements"] if e["uuid"] in elements]


def _all_nodes(nodes):
    for n in nodes:
        if not isinstance(n, str):
            yield n
            yield from _all_nodes(n.get("children", []))


def relayout_uv(d, log, uv_size=128, px=8):
    tex = d["textures"][0]
    old = Image.open(io.BytesIO(base64.b64decode(tex["source"].split(",", 1)[1]))).convert("RGBA")
    ow, oh = tex.get("uv_width", uv_size), tex.get("uv_height", uv_size)
    sx, sy = old.width / ow, old.height / oh

    faces = []
    for e in d["elements"]:
        size = [abs(e["to"][i] - e["from"][i]) for i in range(3)]
        dims = {"north": (size[0], size[1]), "south": (size[0], size[1]), "east": (size[2], size[1]),
                "west": (size[2], size[1]), "up": (size[0], size[2]), "down": (size[0], size[2])}
        for f, fc in e["faces"].items():
            if fc.get("texture") is None or fc.get("texture") is False:  # 0 은 첫 텍스처라 그대로
                fc["texture"] = 0
                fc["uv"] = [0, 0, 0, 0]
            faces.append((e, f, fc, dims[f]))

    # 같은 칸 + 같은 면 + 같은 크기 = 같은 조각(복제본): 한 칸을 계속 같이 쓴다
    shared = {}
    for e, f, fc, dim in faces:
        key = (f, tuple(round(v, 3) for v in fc["uv"]), round(dim[0], 2), round(dim[1], 2))
        shared.setdefault(key, []).append((e, f, fc, dim))
    log["faces"] = len(faces)
    log["texture_slots"] = len(shared)

    for size in (uv_size, uv_size * 2):
        slots = []
        for key, members in shared.items():
            w = max(1, math.ceil(members[0][3][0] - 1e-6))
            h = max(1, math.ceil(members[0][3][1] - 1e-6))
            slots.append((w, h, key, members))
        slots.sort(key=lambda s: (-s[1], -s[0]))
        x = y = row = 0
        placed = []
        ok = True
        for w, h, key, members in slots:
            if x + w > size:
                x, y, row = 0, y + row, 0
            if y + h > size:
                ok = False
                break
            placed.append((x, y, w, h, key, members))
            x += w
            row = max(row, h)
        if ok:
            break
    else:
        raise SystemExit("텍스처 칸이 모자람")

    new = Image.new("RGBA", (size * px, size * px), (0, 0, 0, 0))
    for x, y, w, h, key, members in placed:
        u1, v1, u2, v2 = key[1]
        a, b = sorted((u1, u2))
        c, dd = sorted((v1, v2))
        box = (int(math.floor(a * sx)), int(math.floor(c * sy)), int(math.ceil(b * sx)), int(math.ceil(dd * sy)))
        if box[2] <= box[0] or box[3] <= box[1]:
            # 넓이가 0인 칸: 그 자리의 한 점 색으로 채운다
            pxl = old.getpixel((min(old.width - 1, max(0, box[0])), min(old.height - 1, max(0, box[1]))))
            patch = Image.new("RGBA", (w * px, h * px), pxl)
        else:
            patch = old.crop(box).resize((w * px, h * px), Image.NEAREST)
        new.paste(patch, (x * px, y * px))
        nu = [x, x + w] if u1 <= u2 else [x + w, x]
        nv = [y, y + h] if v1 <= v2 else [y + h, y]
        for e, f, fc, dim in members:
            fc["uv"] = [nu[0], nv[0], nu[1], nv[1]]
            fc["texture"] = 0
            e["box_uv"] = False  # 면마다 자기 칸 (얇은 상자도 최소 1칸)
            e.pop("uv_offset", None)
    buf = io.BytesIO()
    new.save(buf, "PNG")
    tex.pop("path", None)
    tex.update({"width": size * px, "height": size * px, "uv_width": size, "uv_height": size, "relative_path": "",
                "name": "chainsaw_form_paint.png", "saved": False,
                "source": "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()})
    d["resolution"] = {"width": size, "height": size}
    log["uv_size"] = size
    return new


def main(src, dst):
    d = json.load(open(src, encoding="utf-8"))
    log = {"cubes_before": len(d["elements"])}
    organize(d, log)
    tmp = dst + ".tmp"
    json.dump(d, open(tmp, "w", encoding="utf-8"), ensure_ascii=False)
    dedupe_bbmodel.main(tmp, tmp)
    d = json.load(open(tmp, encoding="utf-8"))
    os.remove(tmp)
    img = relayout_uv(d, log)
    log["cubes_after"] = len(d["elements"])
    json.dump(d, open(dst, "w", encoding="utf-8"), ensure_ascii=False)
    img.save(dst.rsplit(".", 1)[0] + "_texture.png")
    print(json.dumps(log, ensure_ascii=False))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
