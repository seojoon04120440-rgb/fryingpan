"""사용자가 만든 .bbmodel 의 구조와 UV 를 정리한다 (모양·색은 바꾸지 않음).

python3 tools/fix_bbmodel.py in.bbmodel out.bbmodel

1. 완전히 똑같은 자리에 겹친 상자 지우기 (깜빡임 원인)
2. 머리 쪽 상자가 팔 뼈에 들어가 있으면 head 뼈로 옮기기 (좌표는 그대로)
3. 모든 상자를 면마다 따로 칸을 갖는 UV 로 바꾸고, 128x128 칸(1024px)에 겹치지 않게 배치
   - 두께 0.1 같은 얇은 상자도 최소 1칸을 받아서 칠할 수 있게 된다
   - 텍스처는 블록벤치 템플릿처럼 면 방향별 색으로 새로 채운다 (색칠 전 상태)
"""
import base64
import io
import json
import math
import sys
import uuid as uuidlib

from PIL import Image, ImageDraw

UV = 128          # UV 칸 수
PX = 8            # 칸 하나당 픽셀 (기존 512px/64칸 과 같은 선명도)
FACE_COLORS = {   # 블록벤치 템플릿 색과 비슷하게
    "north": (120, 204, 255), "south": (255, 244, 150), "east": (255, 166, 160),
    "west": (120, 230, 150), "up": (236, 246, 255), "down": (104, 112, 132),
}


def walk(node, groups, path, out):
    if isinstance(node, str):
        out.append((node, path))
        return
    name = groups[node["uuid"]]["name"]
    for child in node.get("children", []):
        walk(child, groups, path + [node], out)


def main(src, dst):
    d = json.load(open(src, encoding="utf-8"))
    elements = {e["uuid"]: e for e in d["elements"]}
    groups = {g["uuid"]: g for g in d["groups"]}

    placed = []
    for top in d["outliner"]:
        walk(top, groups, [], placed)
    parent_node = {u: path[-1] if path else None for u, path in placed}

    def outliner_node(name):
        found = []

        def find(node):
            if isinstance(node, str):
                return
            if groups[node["uuid"]]["name"] == name:
                found.append(node)
            for c in node.get("children", []):
                find(c)
        for top in d["outliner"]:
            find(top)
        return found[0]

    head = outliner_node("head")
    report = {"duplicates": 0, "moved_to_head": 0, "thin": 0}

    # 1. 겹친 상자
    seen = set()
    remove = set()
    for e in d["elements"]:
        key = (tuple(round(v, 4) for v in e["from"]), tuple(round(v, 4) for v in e["to"]),
               tuple(round(v, 3) for v in e.get("rotation", [0, 0, 0])),
               tuple(round(v, 4) for v in e.get("origin", [0, 0, 0])))
        if key in seen:
            remove.add(e["uuid"])
        seen.add(key)
    report["duplicates"] = len(remove)

    # 2. 팔 뼈 안의 머리 상자 (뼈 이름과 같은 원래 상자는 두고, 몸 가운데 위쪽에 있는 것)
    move = []
    for u, path in placed:
        if u in remove or not path:
            continue
        bone = groups[path[-1]["uuid"]]["name"]
        e = elements[u]
        if bone in ("left_arm", "right_arm", "left_forearm", "right_forearm") and e["name"] != bone:
            cx = (e["from"][0] + e["to"][0]) / 2
            cy = (e["from"][1] + e["to"][1]) / 2
            if abs(cx) <= 5.0 and cy >= 16.0:
                move.append(u)
    report["moved_to_head"] = len(move)

    def prune(node):
        if isinstance(node, str):
            return None if (node in remove or node in move) else node
        node["children"] = [c for c in (prune(c) for c in node.get("children", [])) if c is not None]
        return node
    d["outliner"] = [n for n in (prune(n) for n in d["outliner"]) if n is not None]
    head = outliner_node("head")
    head["children"] = [u for u in move] + head.get("children", [])
    d["elements"] = [e for e in d["elements"] if e["uuid"] not in remove]

    # 3. 면마다 UV 칸 배치
    tex_index = 1 if len(d["textures"]) > 1 else 0
    rects = []
    for e in d["elements"]:
        size = [abs(e["to"][i] - e["from"][i]) for i in range(3)]
        if min(size) < 1.0:
            report["thin"] += 1
        dims = {"north": (size[0], size[1]), "south": (size[0], size[1]), "east": (size[2], size[1]),
                "west": (size[2], size[1]), "up": (size[0], size[2]), "down": (size[0], size[2])}
        for face, (fw, fh) in dims.items():
            rects.append((max(1, math.ceil(fw - 1e-6)), max(1, math.ceil(fh - 1e-6)), e, face))
    rects.sort(key=lambda r: (-r[1], -r[0]))
    x = y = row = 0
    img = Image.new("RGBA", (UV * PX, UV * PX), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    for w, h, e, face in rects:
        if x + w > UV:
            x, y, row = 0, y + row, 0
        if y + h > UV:
            raise SystemExit("UV 칸이 모자람")
        e["faces"][face] = {"uv": [x, y, x + w, y + h], "texture": tex_index}
        c = FACE_COLORS[face]
        draw.rectangle([x * PX, y * PX, (x + w) * PX - 1, (y + h) * PX - 1], fill=c + (255,),
                       outline=tuple(int(v * 0.8) for v in c) + (255,))
        x += w
        row = max(row, h)
    for e in d["elements"]:
        e["box_uv"] = False
        e["autouv"] = 0
        e.pop("uv_offset", None)

    buf = io.BytesIO()
    img.save(buf, "PNG")
    t = d["textures"][tex_index]
    # 같은 폴더의 옛 텍스처 파일을 이름으로 불러오지 않게: 이름을 바꾸고 경로를 지운다
    t.pop("path", None)
    t.update({"name": "chainsaw_form_paint.png", "relative_path": "", "id": "0", "width": UV * PX, "height": UV * PX, "uv_width": UV, "uv_height": UV,
              "source": "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode(), "saved": False})
    d["resolution"] = {"width": UV, "height": UV}
    d["textures"] = [t]  # 쓰지 않는 텍스처는 뺀다
    d.pop("texture_groups", None)
    for e in d["elements"]:
        for fc in e["faces"].values():
            fc["texture"] = 0
    json.dump(d, open(dst, "w", encoding="utf-8"), ensure_ascii=False)
    img.save(dst.rsplit(".", 1)[0] + "_texture.png")
    report["cubes"] = len(d["elements"])
    report["uv_rows_used"] = y + row
    print(json.dumps(report, ensure_ascii=False))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
