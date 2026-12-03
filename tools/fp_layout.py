"""1인칭: 3인칭과 같은 방향(넥이 왼쪽 옆으로, 앞면은 앞·위)으로 멘 기타를 화면 아래쪽에 조금만 보이게 둔다.
고개를 숙이면 기타가 따라 올라와 더 보인다 (PITCH_FOLLOW). Java 의 GuitarFirstPerson 과 같은 계산.
미리보기는 원근(fov 70, 16:9)."""
import math
import sys

import numpy as np
from PIL import Image

import gen_guitar
import preview

ANCHOR = np.array([8.0, -7.0, 7.0])
POS = np.array([0.32, -0.66, -0.72])      # 기타 기준점의 카메라 공간 위치 (블록)
THETA = 27.0                              # 3인칭과 같은 넥 각도
FACE_TILT = 105.0                         # 앞면을 위·뒤(나를 향해)로 젖힌 각도
S = 1.0 / 16 * 0.5                        # 설계 1칸 → 블록
PITCH_FOLLOW = 0.55
R_SHOULDER = np.array([0.40, -0.95, 0.22])
L_SHOULDER = np.array([-0.40, -0.95, 0.22])
ARM = 0.75 * (9.5 + 13.0) / 16


def basis():
    t = math.radians(THETA)
    neck = np.array([-math.cos(t), math.sin(t), -0.12])
    neck /= np.linalg.norm(neck)
    a = math.radians(FACE_TILT)
    face = np.array([0.0, math.sin(a), -math.cos(a)])
    face = face - np.dot(face, neck) * neck
    face /= np.linalg.norm(face)
    x = np.cross(neck, face)
    return np.stack([x, neck, face], 1)


def to_cam(local, pitch=0.0):
    local = np.atleast_2d(local)
    p = POS + S * (basis() @ (local - ANCHOR).T).T
    return (preview.rot_matrix("x", pitch * PITCH_FOLLOW) @ p.T).T


def arm_quads(shoulder, hand_pos):
    d = hand_pos - shoulder
    d /= np.linalg.norm(d)
    w = 4 * 0.75 / 16
    side = np.cross(d, np.array([0, 1, 0.0]))
    side /= np.linalg.norm(side)
    up2 = np.cross(side, d)
    m = np.stack([side, up2, d], 1)
    start = hand_pos - d * ARM

    def tf(c):
        return start + (m @ c.T).T
    q = preview.box_quads([-w / 2, -w / 2, 0], [w / 2, w / 2, ARM * 0.8], (40, 120, 150), tf)
    q += preview.box_quads([-w / 2, -w / 2, ARM * 0.8], [w / 2, w / 2, ARM + 0.06], (198, 150, 120), tf)
    return q


def frame(pitch, tex, els):
    quads = preview.element_quads(els, tex, lambda c: to_cam(c, pitch))
    rot = preview.rot_matrix("x", pitch * PITCH_FOLLOW)
    fret = to_cam(np.array([10.0, 16.0, 8.6]), pitch)[0]
    strum = to_cam(np.array([9.0, -5.0, 10.9]), pitch)[0]
    quads += arm_quads(rot @ L_SHOULDER, fret)
    quads += arm_quads(rot @ R_SHOULDER, strum)
    return preview.render(quads, np.eye(3), size=(640, 360), fov=70, center=(0, 0, 0), bg=(120, 165, 230))


def main(path):
    tex = gen_guitar.paint()
    els = gen_guitar.build_guitar(model=False)
    tiles = [frame(p, tex, els) for p in (0.0, 35.0, 70.0)]
    out = Image.new("RGB", (640, 360 * 3))
    for i, t in enumerate(tiles):
        out.paste(t, (0, 360 * i))
    out.save(path)


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "/tmp/fp.png")
