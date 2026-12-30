import numpy as np, math
from sim import *
def cd(v): return np.array([v[0],-v[1],v[2]],float)
def nrm(v): v=np.array(v,float); return v/np.linalg.norm(v)
SC=(.78,1.8,.78)
def hand(g,side,G,D,up=(0,1,0),near=None,Rroot=None):
    """주먹 중심 G(지오 좌표), 팔 방향 D(주먹->팔꿈치) 를 만족하는 righthand/lefthand 본의 position/rotation."""
    Y=-cd(nrm(D)); Z=cd(up)-(cd(up)@Y)*Y; Z=nrm(Z); X=np.cross(Y,Z); W=np.eye(4); W[:3,:3]=np.stack([X,Y,Z],1)
    Rq=W@R('z',180); n=side+'hand'; px=-5 if side=='right' else 5; f=np.array([px+(-1 if side=='right' else 1),2+8.2,0,16])/16; f[3]=1
    loc=(R('z',180)@f); loc=np.array([loc[0]*SC[0],loc[1]*SC[1],loc[2]*SC[2]]); off=Rq[:3,:3]@loc
    rest=np.zeros(3)
    for k in g.path(n): rest+=np.array(g.pos[k])/16
    tgt=np.array([G[0],24-G[1],G[2]])/16; o=(tgt-off-rest)*16
    e=eul_inv(Rq); 
    if near is not None:
        alt=[e,[e[0]+180,180-e[1],e[2]+180]]; best=None
        for a in alt:
            a=[a[i]+360*round((near[i]-a[i])/360) for i in range(3)]; d=sum((a[i]-near[i])**2 for i in range(3))
            if best is None or d<best[0]: best=(d,a)
        e=best[1]
    return dict(position=[round(float(o[0]),3),round(float(-o[1]),3),round(float(o[2]),3)],rotation=[round(float(v),3) for v in e],scale=list(SC))
RH=((0,10.7,20.8),(-.42,-.32,.85)); LH=((.1,13.6,5.0),(.68,-.36,.47))
