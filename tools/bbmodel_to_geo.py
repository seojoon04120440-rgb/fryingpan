"""블록벤치 .bbmodel (Bedrock 형식) 을 모드용 geo.json + png 로 바꾼다.

python3 tools/bbmodel_to_geo.py model.bbmodel out.geo.json out.png [identifier]
"""
import base64
import io
import json
import sys

from PIL import Image


def convert(src, geo_out, png_out, ident="chainsaw_form"):
    d = json.load(open(src, encoding="utf-8"))
    groups = {g["uuid"]: g for g in d["groups"]}
    elements = {e["uuid"]: e for e in d["elements"]}
    res = d.get("resolution", {"width": 64, "height": 64})
    bones = []
    lo = [1e9] * 3
    hi = [-1e9] * 3

    def cube(e):
        f, t = e["from"], e["to"]
        out = {"origin": [-t[0], f[1], f[2]], "size": [t[i] - f[i] for i in range(3)]}
        for i in range(3):
            lo[i], hi[i] = min(lo[i], f[i]), max(hi[i], t[i])
        if e.get("inflate"):
            out["inflate"] = e["inflate"]
        r = e.get("rotation", [0, 0, 0])
        if any(abs(v) > 1e-6 for v in r):
            o = e.get("origin", [0, 0, 0])
            out["pivot"] = [-o[0], o[1], o[2]]
            out["rotation"] = [-r[0], -r[1], r[2]]
        if e.get("box_uv"):
            out["uv"] = e.get("uv_offset", [0, 0])
        else:
            uv = {}
            for face, fc in e["faces"].items():
                if fc.get("texture") is None:
                    continue
                u1, v1, u2, v2 = fc["uv"]
                if face in ("up", "down"):
                    # 블록벤치의 Bedrock 내보내기와 같게: 위·아래 면은 뒤집어 적는다
                    uv[face] = {"uv": [u2, v2], "uv_size": [u1 - u2, v1 - v2]}
                else:
                    uv[face] = {"uv": [u1, v1], "uv_size": [u2 - u1, v2 - v1]}
            out["uv"] = uv
        return out

    def walk(node, parent):
        g = groups[node["uuid"]]
        o = g.get("origin", [0, 0, 0])
        bone = {"name": g["name"], "pivot": [-o[0], o[1], o[2]]}
        if parent:
            bone["parent"] = parent
        r = g.get("rotation", [0, 0, 0])
        if any(abs(v) > 1e-6 for v in r):
            bone["rotation"] = [-r[0], -r[1], r[2]]
        cubes = [cube(elements[c]) for c in node.get("children", []) if isinstance(c, str) and elements[c].get("export", True)]
        if cubes:
            bone["cubes"] = cubes
        bones.append(bone)
        for c in node.get("children", []):
            if not isinstance(c, str):
                walk(c, g["name"])

    for top in d["outliner"]:
        if not isinstance(top, str):
            walk(top, None)
    size = max(hi[0] - lo[0], hi[2] - lo[2], hi[1] - lo[1]) / 16.0
    geo = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry." + ident, "texture_width": res["width"], "texture_height": res["height"],
                        "visible_bounds_width": max(4, round(size * 2 + 1)), "visible_bounds_height": max(4, round(size * 2 + 1)),
                        "visible_bounds_offset": [0, 1.5, 0]},
        "bones": bones}]}
    json.dump(geo, open(geo_out, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    used = {fc.get("texture") for e in d["elements"] for fc in e["faces"].values()}
    tex = [t for i, t in enumerate(d["textures"]) if i in used or t.get("uuid") in used]
    t = tex[0] if tex else d["textures"][0]
    Image.open(io.BytesIO(base64.b64decode(t["source"].split(",", 1)[1]))).save(png_out)


if __name__ == "__main__":
    convert(*sys.argv[1:])
