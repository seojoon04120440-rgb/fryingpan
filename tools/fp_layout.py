"""1인칭: 기타를 화면 아래에 비스듬히 두고, 어깨(카메라 아래 뒤)에서 손까지 팔을 잇는다.
Java 의 GuitarFirstPerson 과 같은 계산. 미리보기는 원근(fov 70, 16:9)."""
import math
import sys

import numpy as np

import gen_guitar
import preview

ANCHOR = np.array([8.0, -7.0, 8.0])
POS = np.array([0.40, -0.47, -0.78])     # 기타 바디(앵커)의 카메라 공간 위치 (블록)
NECK = np.array([-1.0, 0.40, -0.50])     # 넥 방향 (헤드 쪽)
FACE = np.array([0.10, 0.70, 0.70])      # 앞면이 향하는 쪽 (대략 위·뒤: 내려다보는 기타)
S = 1.0 / 16 * 0.62                      # 모델 1칸 → 블록
R_SHOULDER = np.array([0.42, -0.62, 0.30])
L_SHOULDER = np.array([-0.42, -0.62, 0.30])
ARM = 0.75 * (9.5 + 13.0) / 16           # drawArm 손 가운데 ~ 어깨 끝 길이 (블록)


def basis():
    n = NECK / np.linalg.norm(NECK)
    f = FACE - np.dot(FACE, n) * n
    f /= np.linalg.norm(f)
    x = np.cross(n, f)
    return np.stack([x, n, f], 1)


def to_cam(local):
    local = np.atleast_2d(local)
    return POS + S * (basis() @ (local - ANCHOR).T).T


def arm_quads(shoulder, hand_pos, color):
    d = hand_pos - shoulder
    d /= np.linalg.norm(d)
    # 손에서 어깨 쪽으로 ARM 만큼, 굵기 4px*0.75
    w = 4 * 0.75 / 16
    up = np.array([0, 1, 0.0])
    side = np.cross(d, up)
    side /= np.linalg.norm(side)
    up2 = np.cross(side, d)
    m = np.stack([side, up2, d], 1)
    start = hand_pos - d * ARM

    def tf(c):
        return start + (m @ c.T).T
    q = preview.box_quads([-w / 2, -w / 2, 0], [w / 2, w / 2, ARM * 0.8], (40, 120, 150), tf)
    q += preview.box_quads([-w / 2, -w / 2, ARM * 0.8], [w / 2, w / 2, ARM + 0.06], (198, 150, 120), tf)
    return q


def main(path):
    tex = gen_guitar.paint()
    els = gen_guitar.build_guitar(model=False)
    quads = preview.element_quads(els, tex, lambda c: to_cam(c))
    fret = to_cam(np.array([10.0, 16.0, 8.6]))[0]
    strum = to_cam(np.array([9.0, -5.0, 10.6]))[0]
    quads += arm_quads(L_SHOULDER, fret, None)
    quads += arm_quads(R_SHOULDER, strum, None)
    img = preview.render(quads, np.eye(3), size=(854, 480), fov=70, center=(0, 0, 0))
    img.save(path)
    print("fret", np.round(fret, 3), "strum", np.round(strum, 3))


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "/tmp/fp.png")
