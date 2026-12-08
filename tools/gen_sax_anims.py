"""알토 색소폰의 playerAnimator 3인칭 모션 (player_animations/alto_*.json).

몸 좌표 (픽셀): +X 플레이어 왼쪽, +Y 아래, -Z 앞, 목 = 원점.
- 색소폰은 넥 스트랩으로 몸 앞에 걸려 있고, 마우스피스 끝은 늘 입(머리 앞면 아래)에 물려 있다.
  색소폰 놓임은 "saxProp" 부분 (회전 x/y/z 도 + 위치 x/y/z 픽셀: 모델 원점이 오는 몸 좌표) 에 담아 Java(SaxProps) 가 그린다.
  머리가 움직이면 (벨 들어 올리기, 그루브) 마우스피스가 입을 따라가게 색소폰도 함께 돌린다.
- 왼손 손끝은 위쪽 펄 키, 오른손 손끝은 아래쪽 펄 키를 누른다 (팔이 굽지 않는 길이에 맞춰 sax_fit 으로 찾은 각도).
- 자세히 보기: 입에서 떼어 앞으로 내려 키를 하나씩 눌러 보고 → 마우스피스·리드를 눈앞에서 살피고 → 다시 물고 테스트 톤.
"""
import math
import sys

import numpy as np
from scipy.optimize import minimize
from scipy.spatial.transform import Rotation

import gen_sax as gs
import layout
import preview
from gen_drum_anims import Anim

S = 0.5
B = np.diag([-1.0, -1.0, 1.0])
R_PIVOT, L_PIVOT = layout.R_PIVOT, layout.L_PIVOT
R_TIP = np.array([-1.0, 10.1, -0.6])
L_TIP = np.array([1.0, 10.1, -0.6])
MOUTH_LOCAL = np.array([0.0, -1.7, -3.7])      # 머리 안에서 입 (앞면 아래 가운데, 살짝 안쪽)
# sax_fit 탐색 결과
REST_YAW, REST_TILT, REST_ROLL = -20.0, 22.0, 24.0
HEAD = (6.0, 0.0, 0.0)
MISSES = {}


def head_matrix(h):
    return layout.arm_matrix(h[0], h[1], h[2])


def frame(yaw=0.0, tilt=0.0, roll=0.0):
    return preview.rot_matrix("y", REST_YAW + yaw) @ preview.rot_matrix("x", REST_TILT + tilt) \
        @ preview.rot_matrix("z", REST_ROLL + roll) @ B


class Place:
    """색소폰 놓임: 머리 자세 h 에서 마우스피스 끝이 입에 오게 (off 가 있으면 그만큼 떨어뜨린다)"""

    def __init__(self, h=HEAD, yaw=0.0, tilt=0.0, roll=0.0, off=(0.0, 0.0, 0.0)):
        hm = head_matrix(h)
        rest = head_matrix(HEAD)
        self.f = hm @ rest.T @ frame(yaw, tilt, roll)
        mouth = hm @ MOUTH_LOCAL
        self.t = mouth - S * self.f @ np.array(gs.MOUTH) + np.asarray(off, float)
        self.head = h

    def body(self, p):
        p = np.atleast_2d(np.asarray(p, float))
        return self.t + S * (self.f @ p.T).T

    def prop(self):
        z, y, x = Rotation.from_matrix(self.f).as_euler("ZYX", degrees=True)
        return (round(float(x), 3), round(float(y), 3), round(float(z), 3)), tuple(round(float(v), 3) for v in self.t)


def pearl(y, lift=0.0):
    r = gs.body_r(y)
    return np.array([8.0, y, gs.BODY_Z - r - 0.6 - lift])


def solve(pivot, offset, target, roll, ref=None, name=None):
    target = np.asarray(target, float)

    def err(v):
        h = layout.hand(pivot, offset, (v[0], v[1], roll))
        e = float(np.sum((h - target) ** 2))
        if ref is not None:
            e += 0.0006 * ((v[0] - ref[0]) ** 2 + (v[1] - ref[1]) ** 2)
        return e
    best = None
    starts = [(-60, 30), (-60, -30), (-45, 0), (-80, 40), (-80, -40)]
    if ref is not None:
        starts.insert(0, (ref[0], ref[1]))
    for s in starts:
        r = minimize(err, s, method="Nelder-Mead", options={"xatol": 1e-3, "fatol": 1e-7, "maxiter": 3000})
        if best is None or r.fun < best.fun:
            best = r
    pose = (round(float(best.x[0]), 1), round(float(best.x[1]), 1), roll)
    MISSES[name or "?"] = float(np.linalg.norm(layout.hand(pivot, offset, pose) - target))
    return pose


LEFT, RIGHT = gs.LEFT_KEYS, gs.RIGHT_KEYS


class Poser:
    """한 동작 안에서 직전 팔 자세를 기억해 다음 키를 가깝게 푼다"""

    def __init__(self, a):
        self.a = a
        self.l = None
        self.r = None

    def key(self, t, place=None, lk=1, rk=1, ll=0.0, rl=0.0, easing="easeInOutSine", name="k", hands=True):
        place = place or Place()
        rot, pos = place.prop()
        self.a.key(t, "saxProp", rot, easing)
        for axis, v in zip(("x", "y", "z"), pos):
            self.a.moves.append({"tick": int(t), "easing": easing, "saxProp": {axis: v}})
        self.a.key(t, "head", place.head, easing)
        if hands:
            self.l = solve(L_PIVOT, L_TIP, place.body(pearl(LEFT[lk], ll))[0], -10.0, self.l, "l_" + name)
            self.r = solve(R_PIVOT, R_TIP, place.body(pearl(RIGHT[rk], rl))[0], 10.0, self.r, "r_" + name)
            self.a.key(t, "leftArm", self.l, easing)
            self.a.key(t, "rightArm", self.r, easing)
        return self


def bob(h, dp):
    return (h[0] + dp, h[1], h[2])


# ---------------------------------------------------------------- 동작

def idle():
    a = Anim("alto_idle", 40, loop=True)
    p = Poser(a)
    for t, k in ((0, 0.0), (10, 1.0), (20, 0.0), (30, 1.0), (40, 0.0)):
        p.key(t, Place(bob(HEAD, k), yaw=-1.5 * k), ll=0.3 * k, rl=0.2 * k, name="idle")
    return a.write()


STACCATO_KEYS = ((0, 2), (1, 1), (2, 0), (2, 2))     # 음마다 누르는 왼손·오른손 키


def staccato(i):
    """스타카토 한 음: 손가락을 들었다 새 키를 '탁', 머리를 살짝 끄덕"""
    a = Anim("alto_staccato_%d" % (i + 1), 6)
    p = Poser(a)
    lk, rk = STACCATO_KEYS[i]
    p.key(0, Place(), name="st")
    p.key(1, Place(), lk=lk, rk=rk, ll=0.9, rl=0.9, easing="easeOutQuad", name="st")
    p.key(2, Place(bob(HEAD, 3.0 + i), tilt=1.5), lk=lk, rk=rk, easing="easeInQuad", name="st")
    p.key(6, Place(), name="st")
    return a.write()


def blast():
    """브라스 블래스트: 숨을 들이쉬며 웅크렸다가 벨을 번쩍 들며 내지른다"""
    a = Anim("alto_blast", 12)
    p = Poser(a)
    p.key(0, Place(), name="bl")
    p.key(3, Place(bob(HEAD, 8.0), tilt=5.0), ll=0.4, rl=0.4, name="bl")
    p.key(5, Place(bob(HEAD, -8.0), tilt=-12.0), lk=0, rk=0, easing="easeOutQuad", name="bl")
    p.key(8, Place(bob(HEAD, -6.0), tilt=-10.0), lk=0, rk=0, name="bl")
    p.key(12, Place(), name="bl")
    return a.write()


def charge():
    """오버블로우 차지 (40틱 반복): 몸을 좌우로 흔들며 트릴, 점점 앞으로 숙여 숨을 몰아넣는다"""
    a = Anim("alto_charge", 40, loop=True)
    p = Poser(a)
    for t in range(0, 41, 4):
        sway = math.sin(2 * math.pi * t / 40)
        trill = (t // 4) % 2
        p.key(t, Place((HEAD[0] + 3.0, HEAD[1] + 4.0 * sway, 3.0 * sway), yaw=6.0 * sway, tilt=3.0),
              lk=1, rk=1, ll=0.8 * trill, rl=0.0, easing="easeInOutSine", name="ch")
    return a.write()


def wave():
    """오버블로우 방출: 한껏 웅크렸다가 벨을 하늘로 치켜들며 길게 내지른다"""
    a = Anim("alto_wave", 18)
    p = Poser(a)
    p.key(0, Place(bob(HEAD, 6.0), tilt=6.0), ll=0.4, rl=0.4, name="wv")
    p.key(3, Place(bob(HEAD, -16.0), tilt=-24.0), lk=0, rk=0, easing="easeOutQuad", name="wv")
    p.key(11, Place(bob(HEAD, -14.0), tilt=-22.0, yaw=4.0), lk=0, rk=0, name="wv")
    p.key(18, Place(), name="wv")
    return a.write()


def solo():
    """알토 브라스 피날레 150틱 (alto_sax_solo.ogg: 150bpm, 16분음표 = 2틱)."""
    a = Anim("alto_solo", 150)
    p = Poser(a)
    p.key(0, Place(), name="so")
    # 0~31: 엇박 리프: 박마다 (8틱) 끄덕이며 좌우로 그루브, 2틱마다 키를 바꾼다
    for t in range(2, 32, 2):
        beat = (t % 8) == 0
        side = 1 if (t // 8) % 2 else -1
        p.key(t, Place(bob((HEAD[0], 5.0 * side, 2.0 * side), 3.0 if beat else 0.0), yaw=5.0 * side),
              lk=(t // 2) % 3, rk=(t // 2 + 1) % 3, ll=0.0 if t % 4 else 0.6, easing="linear", name="so")
    # 32~63: 블루스 벤드: 크게 천천히 흔들고, 벤드할 때 고개를 젖힌다
    for t, h, yaw, tilt, lk, rk in ((36, (8, -6, -4), -6, 3, 0, 1), (44, (2, 6, 5), 6, -4, 1, 0),
                                    (52, (-4, 4, 3), 3, -8, 0, 0), (58, (10, -4, -3), -4, 4, 2, 2),
                                    (63, (6, 0, 0), 0, 0, 1, 1)):
        p.key(t, Place(h, yaw=yaw, tilt=tilt), lk=lk, rk=rk, name="so")
    # 64~95: 16분음표 런: 2틱마다 손가락, 반 마디 첫 박에 끄덕
    for t in range(66, 96, 2):
        acc = (t - 64) % 16 == 0
        p.key(t, Place(bob(HEAD, 5.0 if acc else 1.0), tilt=2.0 if acc else 0.0), lk=(t // 2) % 3, rk=(t // 2) % 3,
              ll=0.5 if t % 4 else 0.0, rl=0.0 if t % 4 else 0.5, easing="linear", name="so")
    # 96~119: 트릴 크레셴도: 앞으로 숙이며 한 틱마다 손가락 떨기
    for t in range(96, 120, 2):
        k = (t - 96) / 24
        p.key(t, Place(bob(HEAD, 4.0 + 8.0 * k), tilt=3.0 + 6.0 * k), lk=1, rk=1, ll=0.7 if (t // 2) % 2 else 0.0,
              easing="linear", name="so")
    # 120~123 웅크림 → 124 알티시모: 벨을 하늘로 → 144 까지 버티고 → 150 돌아옴
    p.key(122, Place(bob(HEAD, 12.0), tilt=9.0), ll=0.4, name="so")
    p.key(126, Place(bob(HEAD, -18.0), tilt=-26.0), lk=0, rk=0, easing="easeOutQuad", name="so")
    p.key(136, Place((-16.0, 6.0, 4.0), tilt=-24.0, yaw=6.0), lk=0, rk=0, name="so")
    p.key(144, Place((-15.0, -4.0, -3.0), tilt=-22.0, yaw=-4.0), lk=0, rk=0, name="so")
    p.key(150, Place(), name="so")
    return a.write()


def inspect():
    """[I] 80틱 (alto_sax_inspect: 0.3~1.1초 키 패드 소리, 2.0초 리드 확인, 2.5초 테스트 톤 A4, 3.1초 옥타브 A5 + 릭)."""
    a = Anim("alto_inspect", 80)
    p = Poser(a)
    p.key(0, Place(), name="in")
    look = (24.0, 8.0, 0.0)
    keys_place = Place(look, yaw=18.0, tilt=-6.0, off=(0.0, 3.0, -3.0))
    p.key(5, keys_place, ll=0.8, rl=0.8, name="in")
    for i, t in enumerate((6, 10, 14, 18, 22)):     # 패드 소리와 같은 틱에 키를 하나씩 눌러 본다
        p.key(t, keys_place, lk=i % 3, rk=(i + 1) % 3, easing="easeInQuad", name="in")
        p.key(t + 2, keys_place, lk=i % 3, rk=(i + 1) % 3, ll=0.8, rl=0.8, easing="easeOutQuad", name="in")
    mp_place = Place((-4.0, -6.0, 0.0), yaw=-10.0, tilt=-16.0, off=(0.0, -1.0, -3.6))     # 마우스피스를 눈앞에
    p.key(28, mp_place, ll=0.5, rl=0.5, name="in")
    p.key(35, mp_place, ll=0.5, rl=0.5, name="in")
    p.key(39, Place(), name="in")                     # 다시 물고 (40틱 리드 확인)
    p.key(50, Place(bob(HEAD, 2.0)), lk=0, rk=0, name="in")
    p.key(60, Place(bob(HEAD, 0.0)), lk=0, rk=0, name="in")
    p.key(62, Place(bob(HEAD, -6.0), tilt=-8.0), lk=0, rk=1, ll=0.0, easing="easeOutQuad", name="in")
    for j, t in enumerate((68, 70, 72, 74)):
        p.key(t, Place(bob(HEAD, -2.0), tilt=-3.0), lk=j % 3, rk=(j + 1) % 3, easing="linear", name="in")
    p.key(80, Place(), name="in")
    return a.write()


# ---------------------------------------------------------------- 점검 + 미리보기

_PTS = None


def sax_points():
    global _PTS
    if _PTS is None:
        pts = []
        for e in gs.build_sax():
            f, t = np.array(e["from"]), np.array(e["to"])
            if min(t - f) < 0.25:
                continue
            c = (f + t) / 2
            if c[1] > 17.0 and c[2] > 12.5:      # 입에 무는 마우스피스는 뺀다
                continue
            for i in range(8):
                pts.append([f[0] if i & 1 else t[0], f[1] if i & 2 else t[1], f[2] if i & 4 else t[2]])
            pts.append(c)
        _PTS = np.array(pts)
    return _PTS


def depth(points, box, m=None, pivot=None, shrink=0.15):
    p = points if m is None else (m.T @ (points - pivot).T).T
    lo, hi = np.asarray(box[0]) + shrink, np.asarray(box[1]) - shrink
    d = np.minimum(p - lo, hi - p)
    return np.where(np.all(d > 0, axis=1), d.min(axis=1), 0.0)


def check():
    import os
    import audit_anims as aa
    head_box = ((-4, -8, -4), (4, 0, 4))
    torso = ((-4, 0, -2), (4, 12, 2))
    legs = ((-4, 12, -2), (4, 24, 2))
    rb = ((-3, -2, -2), (1, 7, 2))
    lb = ((-1, -2, -2), (3, 7, 2))
    out = []
    for name in sorted(os.listdir(aa.DIR)):
        if not name.startswith("alto_"):
            continue
        em, tr = aa.load(name)
        for t in range(em["endTick"] + 1):
            rot = aa.pose(tr, "saxProp", t)
            pos = np.array([aa.value(tr[("saxProp", k)], t) for k in ("x", "y", "z")])
            f = Rotation.from_euler("ZYX", [rot[2], rot[1], rot[0]], degrees=True).as_matrix()
            w = pos + S * (f @ sax_points().T).T
            hd = aa.pose(tr, "head", t)
            worst = {"머리": depth(w, head_box, head_matrix(hd), np.zeros(3)).max(), "몸통": depth(w, torso).max(),
                     "다리": depth(w, legs).max(),
                     "R팔": depth(w, rb, layout.arm_matrix(*aa.pose(tr, "rightArm", t)), R_PIVOT).max(),
                     "L팔": depth(w, lb, layout.arm_matrix(*aa.pose(tr, "leftArm", t)), L_PIVOT).max()}
            for k, v in worst.items():
                if v > 0.35:
                    out.append((name, t, k, round(float(v), 2)))
    return out


def render(path):
    import os
    from PIL import Image
    tex = Image.open(os.path.join(gs.ROOT, "textures", "item", "alto_sax.png")).convert("RGBA")
    els = gs.build_sax()

    def scene(place, l, r):
        q = preview.element_quads(els, tex, lambda c: place.body(c))
        skin, shirt, pants = (198, 150, 120), (40, 120, 150), (52, 52, 120)
        hm = head_matrix(place.head)
        q += preview.box_quads([-4, -8, -4], [4, 0, 4], skin, lambda c: (hm @ c.T).T)
        q += preview.box_quads([-4, 0, -2], [4, 12, 2], shirt)
        q += preview.box_quads([-4, 12, -2], [0, 24, 2], pants)
        q += preview.box_quads([0, 12, -2], [4, 24, 2], pants)
        for pivot, x0, x1, ang in ((R_PIVOT, -3, 1, r), (L_PIVOT, -1, 3, l)):
            m = layout.arm_matrix(*ang)
            q += preview.box_quads([x0, -2, -2], [x1, 7, 2], shirt, lambda c, m=m, p=pivot: (m @ c.T).T + p)
            q += preview.box_quads([x0, 7, -2], [x1, 10, 2], skin, lambda c, m=m, p=pivot: (m @ c.T).T + p)
        return q

    def arms(place, lk=1, rk=1):
        return (solve(L_PIVOT, L_TIP, place.body(pearl(LEFT[lk]))[0], -10.0),
                solve(R_PIVOT, R_TIP, place.body(pearl(RIGHT[rk]))[0], 10.0))
    places = [Place(), Place(bob(HEAD, -16.0), tilt=-24.0),
              Place((24.0, 8.0, 0.0), yaw=18.0, tilt=-6.0, off=(0.0, 3.0, -3.0))]
    flip = np.diag([1.0, -1.0, -1.0])
    views = [preview.rot_matrix("x", 15) @ preview.rot_matrix("y", 25) @ flip,
             preview.rot_matrix("x", 8) @ preview.rot_matrix("y", -80) @ flip,
             preview.rot_matrix("x", 10) @ preview.rot_matrix("y", 150) @ flip]
    size = 320
    out = Image.new("RGB", (size * len(places), size * len(views)))
    for i, pl in enumerate(places):
        l, r = arms(pl)
        sc = scene(pl, l, r)
        for j, v in enumerate(views):
            out.paste(preview.render(sc, v, size=(size, size), scale=9, center=(0, 6, -4)), (i * size, j * size))
    out.save(path)


def main():
    fns = [idle, blast, charge, wave, solo, inspect] + [lambda i=i: staccato(i) for i in range(4)]
    for fn in fns:
        d = fn()
        print(d["name"], len(d["emote"]["moves"]))
    worst = sorted(MISSES.items(), key=lambda kv: -kv[1])[:8]
    print("worst misses (px):", [(k, round(v, 2)) for k, v in worst])
    print("REST saxProp", Place().prop(), "HEAD", HEAD)
    hits = check()
    agg = {}
    for n, t, k, v in hits:
        agg[(n, k)] = max(agg.get((n, k), 0), v)
    print("hits", len(hits), sorted(agg.items()))
    if len(sys.argv) > 1:
        render(sys.argv[1])


if __name__ == "__main__":
    main()
