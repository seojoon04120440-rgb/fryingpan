"""블록벤치 .bbmodel 에서 다른 상자 속에 완전히 묻힌 상자와, 거의 같은 자리에 겹친 상자를 지운다.

python3 tools/dedupe_bbmodel.py in.bbmodel out.bbmodel

- 같은 뼈 안에서만 비교한다 (뼈가 다르면 따로 움직이니까)
- 상자 회전까지 계산해서, 꼭짓점 8개가 모두 다른 상자 면보다 0.01 이상 안쪽이면 '묻힌 상자'
- 꼭짓점이 모두 겹치는 똑같은 상자는 하나만 남긴다
- 표면에 붙인 얇은 장식(단추 줄, 버클 등)이나 조금이라도 삐져나온 상자는 남긴다
"""
import json
import math
import sys

import numpy as np

INSIDE = 0.01   # 묻힌 상자: 모든 꼭짓점이 큰 상자 면에서 이만큼 안쪽 (표면에 붙인 장식은 남김)
SAME = 0.02     # 같은 상자: 꼭짓점 8개가 이 거리 안에서 일치


def rot_matrix(r):
    x, y, z = (math.radians(v) for v in r)
    rx = np.array([[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]])
    ry = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]])
    rz = np.array([[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]])
    return rz @ ry @ rx


class Box:
    def __init__(self, e):
        self.e = e
        inf = e.get("inflate", 0) or 0
        self.lo = np.array(e["from"], float) - inf
        self.hi = np.array(e["to"], float) + inf
        self.o = np.array(e.get("origin", [0, 0, 0]), float)
        self.r = rot_matrix(e.get("rotation", [0, 0, 0]))
        self.vol = float(np.prod(np.maximum(self.hi - self.lo, 1e-3)))

    def corners(self):
        pts = np.array([[x, y, z] for x in (self.lo[0], self.hi[0]) for y in (self.lo[1], self.hi[1])
                        for z in (self.lo[2], self.hi[2])])
        return (pts - self.o) @ self.r.T + self.o

    def contains(self, pts):
        local = (pts - self.o) @ self.r + self.o  # 역회전
        return bool(np.all(local >= self.lo + INSIDE) and np.all(local <= self.hi - INSIDE))

    def same_as(self, other):
        a = self.corners()
        b = other.corners()
        return all(np.min(np.linalg.norm(b - p, axis=1)) <= SAME for p in a)


def main(src, dst):
    d = json.load(open(src, encoding="utf-8"))
    elements = {e["uuid"]: e for e in d["elements"]}
    groups = {g["uuid"]: g for g in d["groups"]}
    by_bone = {}

    def walk(node, bone):
        if isinstance(node, str):
            by_bone.setdefault(bone, []).append(node)
            return
        for c in node.get("children", []):
            walk(c, groups[node["uuid"]]["name"])
    for top in d["outliner"]:
        walk(top, None)

    remove = set()
    for bone, ids in by_bone.items():
        boxes = [Box(elements[u]) for u in ids if elements[u].get("export", True)]
        boxes.sort(key=lambda b: -b.vol)  # 큰 것부터: 작은 것이 큰 것에 묻히는지
        for i, small in enumerate(boxes):
            if small.e["uuid"] in remove or small.e["name"] == bone:
                continue
            pts = small.corners()
            for big in boxes:
                if big is small or big.e["uuid"] in remove:
                    continue
                if big.vol + 1e-6 < small.vol:
                    continue
                if big.contains(pts) or big.same_as(small):
                    remove.add(small.e["uuid"])
                    break

    def prune(node):
        if isinstance(node, str):
            return None if node in remove else node
        node["children"] = [c for c in (prune(c) for c in node.get("children", [])) if c is not None]
        return node
    d["outliner"] = [n for n in (prune(n) for n in d["outliner"]) if n is not None]
    d["elements"] = [e for e in d["elements"] if e["uuid"] not in remove]
    json.dump(d, open(dst, "w", encoding="utf-8"), ensure_ascii=False)
    print(json.dumps({"removed": len(remove), "left": len(d["elements"])}))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
