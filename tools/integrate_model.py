"""사용자가 보낸 변신 모델(.bbmodel)을 모드에 넣는다.

python3 tools/integrate_model.py 받은파일.bbmodel

1. organize_bbmodel 로 뼈·칸 정리 (색은 그대로)
2. 톱니(가늘고 짧은 상자)를 톱날마다 따로 '체인' 뼈 둘로 나눈다: 날의 위쪽 줄(a)과 아래쪽 줄(b).
   애니메이션이 두 줄을 반대 방향으로 톱니 간격만큼 밀었다 되돌려서 체인이 도는 것처럼 보이게 한다.
   - 머리: 얼굴 앞쪽(z > -7.4)의 이빨은 빼고 머리 톱날의 톱니만
   - 팔: 팔뚝 안의 톱니
3. models/chainsaw_form.bbmodel 로 저장하고, geo.json·png·체인 방향(models/chain_axes.json)을 만든다
"""
import json
import os
import subprocess
import sys
import uuid as uuidlib

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(HERE)
ASSETS = os.path.join(REPO, "src", "main", "resources", "assets", "chainsawman")


def tooth(e):
    s = sorted(abs(e["to"][i] - e["from"][i]) for i in range(3))
    return s[0] <= 0.32 and s[1] <= 0.32 and 0.6 <= s[2] <= 2.4


def center(e):
    return np.array([(e["from"][i] + e["to"][i]) / 2 for i in range(3)])


def split_chains(d):
    groups = {g["uuid"]: g for g in d["groups"]}
    elements = {e["uuid"]: e for e in d["elements"]}

    def find(nodes, name):
        for n in nodes:
            if isinstance(n, str):
                continue
            if groups[n["uuid"]]["name"] == name:
                return n
            r = find(n.get("children", []), name)
            if r:
                return r
        return None

    axes = {}
    for parent, prefix, keep in (("head", "head_chain", lambda c: c[2] < -7.4),
                                 ("right_forearm", "right_chain", lambda c: True),
                                 ("left_forearm", "left_chain", lambda c: True)):
        node = find(d["outliner"], parent)
        if node is None or find(d["outliner"], prefix + "_a"):
            continue
        ids = [c for c in node.get("children", []) if isinstance(c, str) and tooth(elements[c])
               and keep(center(elements[c]))]
        if len(ids) < 6:
            continue
        pts = np.array([center(elements[u]) for u in ids])
        mean = pts.mean(axis=0)
        _, _, vt = np.linalg.svd(pts - mean)
        axis, across = vt[0], vt[1]
        if axis[np.argmax(np.abs(axis))] < 0:
            axis = -axis
        sides = {"a": [], "b": []}
        for u, p in zip(ids, pts):
            sides["a" if np.dot(p - mean, across) >= 0 else "b"].append(u)
        # 톱니 간격: 같은 줄에서 날 방향으로 이웃한 톱니 사이 거리의 가운데 값
        gaps = []
        for side in sides.values():
            t = sorted(float(np.dot(center(elements[u]) - mean, axis)) for u in side)
            gaps += [b - a for a, b in zip(t, t[1:]) if b - a > 0.3]
        spacing = float(np.median(gaps)) if gaps else 1.0
        origin = groups[node["uuid"]]["origin"]
        node["children"] = [c for c in node["children"] if c not in ids]
        for side, members in sides.items():
            if not members:
                continue
            gid = str(uuidlib.uuid4())
            g = {"name": f"{prefix}_{side}", "origin": list(origin), "rotation": [0, 0, 0], "uuid": gid,
                 "export": True, "isOpen": False, "visibility": True, "autouv": 0, "color": 0,
                 "mirror_uv": False, "locked": False}
            d["groups"].append(g)
            groups[gid] = g
            node["children"].append({"uuid": gid, "isOpen": False, "children": members})
        # 애니메이션 위치 값: GeckoLib 은 x 를 뒤집어 그리므로 bbmodel 방향의 x 부호를 바꿔 적는다
        direction = [round(float(-axis[0]), 4), round(float(axis[1]), 4), round(float(axis[2]), 4)]
        axes[prefix] = {"direction": direction, "spacing": round(min(max(spacing, 0.6), 3.0), 3),
                        "teeth": {k: len(v) for k, v in sides.items()}}
    return axes


def fix_tongue_and_blades(d, log):
    """혀 뼈에 섞인 밝은 색 조각(윗니)을 머리로 돌려보내고, 팔뚝의 톱날 부분을 *_blade 뼈로 묶는다
    (변신할 때 톱날이 팔에서 튀어나오는 크기 애니메이션용)."""
    import base64
    import io

    from PIL import Image
    groups = {g["uuid"]: g for g in d["groups"]}
    elements = {e["uuid"]: e for e in d["elements"]}

    def find(nodes, name):
        for n in nodes:
            if isinstance(n, str):
                continue
            if groups[n["uuid"]]["name"] == name:
                return n
            r = find(n.get("children", []), name)
            if r:
                return r
        return None

    tex = d["textures"][0]
    img = np.array(Image.open(io.BytesIO(base64.b64decode(tex["source"].split(",", 1)[1]))).convert("RGBA")).astype(float)
    sc = img.shape[1] / tex["uv_width"]

    def brightness(e):
        cols = []
        for fc in e["faces"].values():
            u1, v1, u2, v2 = fc["uv"]
            x0, x1 = sorted((u1, u2))
            y0, y1 = sorted((v1, v2))
            patch = img[int(y0 * sc):max(int(y0 * sc) + 1, int(y1 * sc)), int(x0 * sc):max(int(x0 * sc) + 1, int(x1 * sc))]
            px = patch.reshape(-1, 4)
            px = px[px[:, 3] > 0]
            if len(px):
                cols.append(px[:, :3].mean())
        return float(np.mean(cols)) if cols else 0.0

    tongue = find(d["outliner"], "tongue")
    head = find(d["outliner"], "head")
    moved = 0
    if tongue and head:
        for u in [c for c in tongue["children"] if isinstance(c, str)]:
            if brightness(elements[u]) > 100.0:  # 흰색·회색 = 이빨
                tongue["children"].remove(u)
                head["children"].append(u)
                moved += 1
    log["teeth_moved_out_of_tongue"] = moved

    for side in ("right", "left"):
        forearm = find(d["outliner"], side + "_forearm")
        if forearm is None or find(d["outliner"], side + "_blade"):
            continue
        keep = []
        blade = []
        for c in forearm["children"]:
            if isinstance(c, str) and elements[c]["name"] == side + "_forearm":
                keep.append(c)
            elif not isinstance(c, str) and groups[c["uuid"]]["name"] == side + "_mount":
                keep.append(c)
            else:
                blade.append(c)
        if not blade:
            continue
        o = groups[forearm["uuid"]]["origin"]
        gid = str(uuidlib.uuid4())
        g = {"name": side + "_blade", "origin": [o[0], 15, 0], "rotation": [0, 0, 0], "uuid": gid, "export": True,
             "isOpen": False, "visibility": True, "autouv": 0, "color": 0, "mirror_uv": False, "locked": False}
        d["groups"].append(g)
        groups[gid] = g
        forearm["children"] = keep + [{"uuid": gid, "isOpen": False, "children": blade}]
    return log


def main(src):
    out = os.path.join(REPO, "models", "chainsaw_form.bbmodel")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    subprocess.run([sys.executable, os.path.join(HERE, "organize_bbmodel.py"), src, out], check=True)
    d = json.load(open(out, encoding="utf-8"))
    axes = split_chains(d)
    print(json.dumps(fix_tongue_and_blades(d, {}), ensure_ascii=False))
    json.dump(d, open(out, "w", encoding="utf-8"), ensure_ascii=False)
    json.dump(axes, open(os.path.join(REPO, "models", "chain_axes.json"), "w"), indent=2)
    subprocess.run([sys.executable, os.path.join(HERE, "bbmodel_to_geo.py"), out,
                    os.path.join(ASSETS, "geo", "entity", "chainsaw_form.geo.json"),
                    os.path.join(ASSETS, "textures", "entity", "chainsaw_form.png"), "chainsaw_form"], check=True)
    leftover = out.rsplit(".", 1)[0] + "_texture.png"
    if os.path.exists(leftover):
        os.remove(leftover)
    print(json.dumps(axes, ensure_ascii=False))


if __name__ == "__main__":
    main(sys.argv[1])
