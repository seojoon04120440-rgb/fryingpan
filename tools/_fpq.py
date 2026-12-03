import numpy as np, fp_layout as fp, preview, math, itertools
def to_cam(local, ex):
    dx,dy,dz,rx,ry,rz=ex; R=preview.rot_matrix('y',ry)@preview.rot_matrix('x',rx)@preview.rot_matrix('z',rz)
    v=fp.S*(fp.basis() @ (np.atleast_2d(local)-fp.ANCHOR).T)
    return (fp.POS + np.array([dx,dy,dz]) + (R@v).T)[0]
def scr(p):
    f=270/2/math.tan(math.radians(35)); return (round(240+f*p[0]/-p[2]), round(135-f*p[1]/-p[2]), round(-p[2],2))
best=[]
for dx,dy,ry,rz in itertools.product((0.3,0.45,0.6),(0.1,0.2,0.3),(0,15,30),(-10,0,10)):
    ex=(dx,dy,0,0,ry,rz)
    h=scr(to_cam((7.5,29,8.5),ex)); b=scr(to_cam((8,-7,8),ex))
    if h[2]<0.25: continue
    score=abs(h[0]-140)+abs(h[1]-110)+abs(b[0]-400)*0.5+abs(b[1]-250)*0.5
    best.append((score,ex,h,b))
best.sort()
for x in best[:6]: print(x)
