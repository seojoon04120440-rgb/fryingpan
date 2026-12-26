"""M134-S 지오메트리. 좌표: 앞 = -Z, 위 = +Y, 사수의 왼쪽 = +X. 배럴 회전축 = (0, 4)."""
import math
AX,AY=0.0,4.0
B={}            # name -> dict(parent,pivot,rotation,cubes)
def bone(n,parent=None,pivot=(0,0,0),rotation=None): B[n]=dict(parent=parent,pivot=list(pivot),rotation=rotation,cubes=[]); return n
def box(b,p0,p1,mat,rot=None,pivot=None,**k):
    o=[min(a,c) for a,c in zip(p0,p1)]; s=[abs(a-c) for a,c in zip(p0,p1)]
    if rot and pivot is None: pivot=[o[i]+s[i]/2 for i in range(3)]
    B[b]['cubes'].append(dict(origin=o,size=s,rotation=list(rot) if rot else None,pivot=list(pivot) if rot else None,mat=mat,**k))
def cyl(b,cx,cy,z0,z1,r,n,mat,eps=.012,**k):
    w=2*r*math.tan(math.pi/n)
    for i in range(n//2):
        e=eps*i; box(b,(cx-w/2,cy-r,z0+e),(cx+w/2,cy+r,z1-e),mat,(0,0,i*360/n),(cx,cy,(z0+z1)/2),axis=(cx,cy),**k)
def cylx(b,x0,x1,cy,cz,r,n,mat,eps=.012,**k):
    w=2*r*math.tan(math.pi/n)
    for i in range(n//2):
        e=eps*i; box(b,(x0+e,cy-r,cz-w/2),(x1-e,cy+r,cz+w/2),mat,(i*360/n,0,0),((x0+x1)/2,cy,cz),**k)
def ring(b,cx,cy,z0,z1,r,t,n,mat,a0=0,only=None,**k):
    w=2*r*math.tan(math.pi/n)
    for i in range(n):
        if only and i not in only: continue
        e=.01*(i%2); box(b,(cx-w/2,cy+r-t,z0+e),(cx+w/2,cy+r,z1-e),mat,(0,0,a0+i*360/n),(cx,cy,(z0+z1)/2),axis=(cx,cy),**k)
def polar(b,cx,cy,ang,r0,r1,w,z0,z1,mat,**k):   # 축에서 바깥으로 뻗은 상자
    box(b,(cx-w/2,cy+r0,z0),(cx+w/2,cy+r1,z1),mat,(0,0,ang),(cx,cy,(z0+z1)/2),**k)
def beam(b,p,q,w,h,mat,ext=0,roll=0,**k):
    d=[q[i]-p[i] for i in range(3)]; L=math.sqrt(sum(v*v for v in d)); d=[v/L for v in d]; m=[(p[i]+q[i])/2 for i in range(3)]; L+=2*ext
    box(b,(m[0]-w/2,m[1]-h/2,m[2]-L/2),(m[0]+w/2,m[1]+h/2,m[2]+L/2),mat,(math.degrees(math.asin(d[1])),math.degrees(math.atan2(d[0],d[2])),roll),m,**k)
def hose(b,pts,t,mat,**k):
    for i in range(len(pts)-1): beam(b,pts[i],pts[i+1],t-.02*(i%2),t-.02*(i%2),mat,ext=t*.28,**k)

# ---------------------------------------------------------------- 뼈대
bone('views',None,(0,12,12))
bone('idle_view','views',(7.2,20.0,22.0),[10,-2.5,-4])
bone('iron_view','views',(0,17.05,24),[0,0,0])
bone('refit_view','views',(32,19,-31),[15,126,0])
bone('refit_scope_view','views',(16,21,18),[18,35,0])
bone('refit_extended_mag_view','views',(-27,3,-4),[2,-112,0])
bone('refit_laser_view','views',(-20,14,-16),[12,-128,0])
bone('positioning',None,(0,0,0)); bone('fixed','positioning',(2,3,-1),[0,90,0]); bone('ground','positioning',(0,-3,0)); bone('thirdperson_hand','positioning',(0,10,20),[90,0,0])
bone('root',None,(0,6,10)); bone('gun','root',(0,4,8))
bone('constraint','gun',(0,12,0)); bone('camera',None,(4,16,14))
bone('body','gun',(0,4,8))
bone('muzzle_flash','gun',(0,4,-26.2)); bone('shell','gun',(-4.6,3.4,8.2),[0,0,0])
bone('scope_pos','gun',(0,14.05,10.9)); bone('laser_pos','gun',(-3.45,9.9,1.2),[0,0,90])
R=bone('barrel_rotator','gun',(AX,AY,0))

# ---------------------------------------------------------------- 6연장 로터
cyl(R,AX,AY,-22.6,-.6,.8,8,'steel')
BR=2.12
for i in range(6):
    a=math.radians(60*i); bx,by=AX+BR*math.sin(a),AY+BR*math.cos(a); n=bone(f'barrel_{i+1}',R,(round(bx,4),round(by,4),0))
    cyl(n,bx,by,-25.0,-.4,.62,8,'barrel',axis0=1)
    cyl(n,bx,by,-25.7,-23.5,.8,8,'muzzle'); cyl(n,bx,by,-24.75,-24.35,.86,8,'steel')
    box(n,(bx-.34,by-.34,-25.76),(bx+.34,by+.34,-25.6),'bore')
    cyl(n,bx,by,-13.6,-13.1,.74,8,'steel'); cyl(n,bx,by,-3.6,-2.6,.76,8,'gunmetal')
def clamp(z0,z1,r,lobes,mat='gunmetal'):
    cyl(R,AX,AY,z0,z1,r,16,mat)
    if lobes:
        for i in range(6): polar(R,AX,AY,60*i,BR-.2,r+lobes,1.75,z0+.12,z1-.12,mat); polar(R,AX,AY,60*i,r+lobes-.05,r+lobes+.1,.5,(z0+z1)/2-.25,(z0+z1)/2+.25,'bolt')
clamp(-22.9,-21.6,2.85,.35); clamp(-18.4,-17.8,2.75,0); clamp(-11.4,-9.6,2.95,.3); clamp(-5.4,-4.7,2.75,0)
cyl(R,AX,AY,-2.7,-1.0,3.0,16,'gunmetal')
for i in range(12): polar(R,AX,AY,30*i+15,2.9,3.35,.5,-2.5,-1.3,'steel')
bone('heat_ring_illuminated',R,(AX,AY,-21.3)); ring('heat_ring_illuminated',AX,AY,-21.5,-21.2,2.62,.35,16,'glow_red')
bone('rotor_glow_illuminated',R,(AX,AY,-10.5))
for i in range(6): polar('rotor_glow_illuminated',AX,AY,60*i+30,2.9,3.06,.62,-11.0,-10.0,'glow_cyan')
bone('rotor_ring_illuminated',R,(AX,AY,-3)); ring('rotor_ring_illuminated',AX,AY,-2.98,-2.78,2.7,.3,16,'glow_cyan')

# ---------------------------------------------------------------- 리시버
Q='body'
cyl(Q,AX,AY,-1.0,2.6,3.5,16,'gunmetal'); ring(Q,AX,AY,-1.35,-.55,3.85,.55,16,'steel')
ring(Q,AX,AY,1.0,1.5,3.72,.4,16,'shell')
cyl(Q,AX,AY,2.6,12.8,3.05,16,'gunmetal')
for z in (4.0,5.0): ring(Q,AX,AY,z,z+.5,3.25,.4,16,'steel')
cyl(Q,AX,AY,12.8,15.8,3.7,16,'gunmetal'); cyl(Q,AX,AY,15.8,16.9,3.0,16,'polymer'); cyl(Q,AX,AY,16.9,17.3,1.8,16,'steel')
for i in range(8): polar(Q,AX,AY,45*i+22.5,3.05,3.95,.95,12.5,13.2,'steel'); polar(Q,AX,AY,45*i+22.5,3.2,3.6,.4,15.7,16.0,'bolt')
# 전면 가드 후프 (바디와 4점 연결)
ring(Q,AX,AY,-2.7,-1.8,5.05,.42,20,'steel')
for a in (45,135,225,315): polar(Q,AX,AY,a,3.4,4.75,.7,-2.45,-.9,'gunmetal')
# 스마트 아머 셸
for s in (1,-1):
    x=lambda v:s*v
    box(Q,(x(2.7),2.6,5.8),(x(3.75),6.0,12.2),'shell'); box(Q,(x(2.7),5.75,5.8),(x(3.55),6.7,12.2),'shell',(0,0,-s*28),(x(3.3),6.0,9))
    box(Q,(x(2.6),1.75,6.2),(x(3.45),2.8,11.8),'polymer')
    box(Q,(x(3.6),4.5,6.4),(x(3.92),5.5,9.2),'polymer'); 
    for z in (6.25,11.6):
        for y in (3.0,): box(Q,(x(3.7),y,z),(x(3.86),y+.42,z+.42),'bolt')
bone('body_glow_illuminated',Q,(0,4,9))
for s in (1,-1):
    box('body_glow_illuminated',(s*3.7,5.72,6.1),(s*3.84,5.9,11.9),'glow_cyan'); box('body_glow_illuminated',(s*3.85,4.85,6.7),(s*3.97,5.15,8.9),'glow_cyan')
box(Q,(-2.0,6.5,-.6),(2.0,7.5,14.2),'gunmetal'); box(Q,(-1.5,7.4,2.6),(1.5,7.85,12.6),'polymer')
for i in range(7): box(Q,(-1.1,7.8,3.2+1.3*i),(1.1,8.05,3.9+1.3*i),'steel')
# 하부: 자이로 안정화 포드 + 냉각 핀
box(Q,(-1.6,-.4,3.2),(1.6,1.4,12.0),'gunmetal')
for i in range(8): box(Q,(-1.95,-.75,3.6+1.02*i),(1.95,1.0,4.05+1.02*i),'polymer')
box(Q,(-1.2,-1.0,-.6),(1.2,1.0,2.6),'gunmetal')
bone('gyro',Q,(0,-1.0,1.0)); cylx('gyro',-1.9,1.9,-1.0,1.0,1.15,8,'shell'); cylx('gyro',-2.15,2.15,-1.0,1.0,.55,8,'steel')
bone('gyro_glow_illuminated','gyro',(0,-1,1)); cylx('gyro_glow_illuminated',-1.98,-1.9,-1.0,1.0,.85,8,'glow_cyan'); cylx('gyro_glow_illuminated',1.9,1.98,-1.0,1.0,.85,8,'glow_cyan')

# ---------------------------------------------------------------- 파워 셀 (왼쪽 하단 원통)
PX,PY=5.6,.9
cyl(Q,PX,PY,2.6,13.0,2.05,16,'polymer')
for z0,z1 in ((2.0,3.2),(12.6,13.8)): cyl(Q,PX,PY,z0,z1,2.25,16,'gunmetal')
cyl(Q,PX,PY,13.7,14.4,1.3,16,'steel'); cyl(Q,PX,PY,1.4,2.1,1.5,16,'steel')
for z in (4.9,10.2):
    ring(Q,PX,PY,z,z+.8,2.3,.35,16,'steel'); polar(Q,PX,PY,-52,2.1,2.75,1.0,z-.1,z+.9,'gunmetal'); polar(Q,PX,PY,-52,2.7,2.95,.45,z-.5,z+1.3,'steel')
    box(Q,(2.2,1.0,z-.1),(4.2,2.5,z+.9),'gunmetal')
bone('cell_glow_illuminated',Q,(PX,PY,8))
for i in range(4): polar('cell_glow_illuminated',PX,PY,-24,1.95,2.14,.55,6.1+.98*i,6.85+.98*i,'glow_cyan')
ring('cell_glow_illuminated',PX,PY,1.3,1.5,1.3,.15,16,'glow_cyan')
hose(Q,[(5.2,1.9,14.1),(4.9,3.2,15.4),(3.9,4.6,16.2),(2.6,5.2,16.5)],.62,'rubber')
hose(Q,[(6.2,1.2,14.2),(6.1,.2,15.6),(4.4,-.3,16.3),(2.2,1.6,16.4)],.5,'rubber')

# ---------------------------------------------------------------- 캐리 프레임
F=bone('carry_frame',Q,(0,8,6)); W=2.75
for s in (1,-1):
    x=s*W
    box(F,(x-.42,7.0,-1.6),(x+.42,7.9,15.4),'gunmetal')
    beam(F,(x,7.5,-1.1),(x,10.8,2.0),.78,.78,'gunmetal',.1); box(F,(x-.4,10.55,1.8),(x+.4,11.35,9.8),'gunmetal')
    beam(F,(x,10.8,9.6),(x,7.5,14.8),.78,.78,'gunmetal',0); beam(F,(x,7.6,3.4),(x,10.9,7.2),.62,.62,'steel',.1); beam(F,(x,7.6,10.8),(x,10.9,7.2),.62,.62,'steel',.1)
    box(F,(x-.55,10.2,6.3),(x+.55,11.45,8.1),'shell'); box(F,(x-.55,6.85,2.6),(x+.55,8.05,4.2),'shell'); box(F,(x-.55,6.85,10.0),(x+.55,8.05,11.6),'shell')
    for z in (3.1,3.7,10.5,11.1): box(F,(x+s*.5,7.3,z-.16),(x+s*.64,7.62,z+.16),'bolt')
    for z in (6.7,7.7): box(F,(x+s*.5,10.7,z-.16),(x+s*.64,11.02,z+.16),'bolt')
    box(F,(x-.6,6.0,-.6),(x+.3 if s>0 else x+.6,7.3,.6),'steel'); box(F,(x-.6,5.6,13.4),(x+.6,7.3,14.6),'steel')
for z in (1.9,8.9): box(F,(-W,10.6,z),(W,11.3,z+.8),'gunmetal')
box(F,(-1.3,11.25,8.3),(1.3,12.9,13.0),'gunmetal'); box(F,(-1.0,12.8,8.9),(1.0,13.8,12.8),'shell'); box(F,(-.95,13.65,8.6),(.95,14.05,12.9),'steel')
beam(F,(0,11.6,12.6),(0,8.0,14.6),1.5,.6,'gunmetal',.1)
for i in range(5): box(F,(-1.05,13.72,8.9+.86*i),(1.05,13.98,9.25+.86*i),'gunmetal')
bone('frame_glow_illuminated',F,(0,11,5))
for s in (1,-1): box('frame_glow_illuminated',(s*(W+.36),10.85,2.6),(s*(W+.46),11.05,6.0),'glow_cyan')
# 캐리 핸들
H=bone('carry_handle',F,(0,13.4,5))
box(H,(-.55,11.2,1.9),(.55,13.3,2.9),'gunmetal'); box(H,(-.55,11.2,7.3),(.55,13.3,8.3),'gunmetal')
beam(H,(0,13.0,2.1),(0,13.7,2.9),.95,.8,'gunmetal',.1); beam(H,(0,13.7,7.3),(0,13.0,8.1),.95,.8,'gunmetal',.1)
cyl(H,0,13.55,2.6,7.6,.62,8,'rubber')
for i in range(6): cyl(H,0,13.55,3.0+.75*i,3.3+.75*i,.7,8,'polymer')

# ---------------------------------------------------------------- 스마트 사이트 (배율 장착 시 숨김: TaCZ 특수 본 sight)
S=bone('sight','carry_frame',(0,14,11.4))
box(S,(-1.0,14,10.2),(1.0,14.9,12.8),'gunmetal'); box(S,(-1.35,14.7,10.4),(1.35,15.45,12.2),'shell')
for s in (1,-1): box(S,(s*1.35,15,10.5),(s*1.68,18.3,11.9),'shell'); box(S,(s*1.05,18.2,10.5),(s*1.6,18.7,11.9),'shell',(0,0,s*-38),(s*1.35,18.45,11.2))
box(S,(-1.25,18.45,10.5),(1.25,18.8,11.9),'shell'); box(S,(1.6,16.2,10.8),(1.95,17.4,11.6),'polymer'); box(S,(-1.95,16.2,10.8),(-1.6,17.4,11.6),'polymer')
bone('reticle_illuminated',S,(0,17.05,11.2)); G='reticle_illuminated'
ring(G,0,17.05,11.18,11.22,.62,.045,16,'glow_cyan'); box(G,(-.05,17,11.17),(.05,17.1,11.23),'glow_red')
for a in (0,90,180,270): polar(G,0,17.05,a,.62,.9,.045,11.18,11.22,'glow_cyan')
box(G,(-.75,15.5,11.18),(.75,15.545,11.22),'glow_cyan'); 
for s in (1,-1): box(G,(s*1.2,16.3,11.18),(s*1.24,17.8,11.22),'glow_cyan')

# ---------------------------------------------------------------- HUD 스크린 (왼쪽 앞)
U=bone('hud_screen','carry_frame',(8.3,12.7,-.4),[-20,2,0]); HX,HY,HZ=8.3,12.7,-.4
def hb(x0,y0,z0,x1,y1,z1,m,b=U): box(b,(HX+x0,HY+y0,HZ+z0),(HX+x1,HY+y1,HZ+z1),m)
hb(-1.9,-1.25,-.35,1.9,1.25,.2,'polymer'); hb(-2.05,-1.4,-.5,2.05,1.4,-.2,'shell'); hb(-1.95,1.2,-.45,1.95,1.5,.4,'shell'); hb(-1.95,-1.5,-.45,1.95,-1.2,.4,'shell')
hb(-2.1,-1.2,-.4,-1.8,1.2,.3,'shell'); hb(1.8,-1.2,-.4,2.1,1.2,.3,'shell'); hb(-1.2,-.8,-.75,1.2,.8,-.45,'gunmetal')
for i in range(4): hb(-.95,-.6+.34*i,-.88,.95,-.44+.34*i,-.7,'polymer')
beam('carry_frame',(2.9,10.9,2.4),(5.6,11.9,-.5),.6,.55,'steel',.1); beam('carry_frame',(5.6,11.9,-.5),(7.6,12.6,-.9),.7,.6,'gunmetal',.15); cylx('carry_frame',5.2,6.0,11.9,-.5,.55,8,'bolt')
bone('hud_face_illuminated',U,(HX,HY,HZ+.25)); hb(-1.75,-1.12,.19,1.75,1.12,.25,'screen','hud_face_illuminated')
bone('ammo_count_text_show_pos','hud_face_illuminated',(HX,HY-.08,HZ+.32))

# ---------------------------------------------------------------- 센서 코어 eye
EY=10.55
E=bone('eye','carry_frame',(0,EY,-.6))
cyl(E,0,EY,-2.2,1.6,1.65,16,'shell'); ring(E,0,EY,-2.7,-2.0,1.95,.45,16,'gunmetal'); ring(E,0,EY,.6,1.1,1.8,.3,16,'steel')
for s in (1,-1): box(E,(s*1.4,EY-.75,-1.2),(s*2.5,EY+.75,.8),'gunmetal'); box(E,(s*1.0,7.4,-.6),(s*1.6,EY-.5,.6),'gunmetal')
bone('eye_iris_illuminated',E,(0,EY,-2.3)); ring('eye_iris_illuminated',0,EY,-2.36,-2.16,1.4,.32,16,'glow_cyan')
for a in (0,120,240): polar('eye_iris_illuminated',0,EY,a,.7,1.1,.3,-2.34,-2.18,'glow_cyan')
bone('eye_core_illuminated',E,(0,EY,-2.3)); cyl('eye_core_illuminated',0,EY,-2.62,-2.1,.55,8,'glow_red')
bone('eye_back_illuminated',E,(0,EY,1.6)); ring('eye_back_illuminated',0,EY,1.55,1.72,1.3,.28,16,'glow_cyan'); cyl('eye_back_illuminated',0,EY,1.55,1.7,.4,8,'glow_red')
# 우측 라이다 모듈
box(Q,(-4.35,8.6,-1.2),(-3.0,10.0,2.4),'polymer'); box(Q,(-4.5,8.45,-1.5),(-2.95,10.15,-.9),'shell')
bone('lidar_glow_illuminated',Q,(-3.7,9.3,-1.5)); box('lidar_glow_illuminated',(-4.15,8.95,-1.62),(-3.75,9.6,-1.48),'glow_cyan'); box('lidar_glow_illuminated',(-3.55,8.95,-1.62),(-3.25,9.6,-1.48),'glow_red')

# ---------------------------------------------------------------- 급탄부 + 벨트 + 드럼 (오른쪽)
cyl(Q,-4.3,5.4,3.6,10.4,1.75,8,'gunmetal'); cyl(Q,-4.3,5.4,3.0,3.7,1.3,8,'steel'); cyl(Q,-4.3,5.4,10.3,11.0,1.3,8,'steel')
box(Q,(-4.6,3.4,4.2),(-2.6,5.4,10.0),'gunmetal'); box(Q,(-5.3,2.4,6.2),(-3.4,3.8,9.6),'polymer'); box(Q,(-5.35,2.6,6.6),(-5.2,3.5,9.2),'bore')
D=bone('drum_mag',Q,(-8.0,-1.6,7)); DX,DY=-8.0,-1.7
cyl(D,DX,DY,2.8,11.2,3.95,16,'polymer')
for z0,z1 in ((2.2,3.4),(10.6,11.8)): cyl(D,DX,DY,z0,z1,4.2,16,'gunmetal')
ring(D,DX,DY,6.7,7.3,4.1,.35,16,'steel')
for z0,z1 in ((11.7,12.1),(1.9,2.3)): cyl(D,DX,DY,z0,z1,2.9,16,'shell'); cyl(D,DX,DY,z0-.2 if z0<5 else z0,z1 if z0<5 else z1+.2,1.0,8,'steel')
for i in range(6): polar(D,DX,DY,60*i,2.0,3.9,.7,11.7,12.0,'gunmetal'); polar(D,DX,DY,60*i,2.0,3.9,.7,2.0,2.3,'gunmetal')
box(D,(-4.6,-2.6,4.2),(-2.0,-.2,9.8),'gunmetal'); box(D,(-3.2,-1.6,5.0),(-1.7,.6,9.0),'steel')
beam(D,(-10.2,1.9,4.4),(-10.2,1.9,9.6),.7,.7,'rubber'); 
for z in (4.4,9.6): polar(D,DX,DY,31.5,3.9,4.7,.8,z-.35,z+.35,'gunmetal')
bone('drum_glow_illuminated',D,(DX,DY,7))
for i in range(5): polar('drum_glow_illuminated',DX,DY,-52,3.85,4.03,.62,3.9+.55*i,4.3+.55*i,'glow_cyan'); 
for i in range(5): polar('drum_glow_illuminated',DX,DY,62,3.85,4.03,.62,7.7+.55*i,8.1+.55*i,'glow_cyan')
ring('drum_glow_illuminated',DX,DY,1.82,1.98,2.4,.14,16,'glow_cyan'); ring('drum_glow_illuminated',DX,DY,12.02,12.2,2.4,.14,16,'glow_cyan')
# 확장 탄창 단계별 외형 (TaCZ 특수 본)
bone('mag_standard',D,(DX,DY,7))
for k,(z,mat) in enumerate(((12.2,'shell'),(13.2,'gunmetal'),(14.2,'shell')),1):
    n=bone(f'mag_extended_{k}',D,(DX,DY,7))
    for j in range(k): cyl(n,DX,DY,12.1+1.05*j,13.1+1.05*j,3.7-.25*j,16,('shell','gunmetal','shell')[j]); 
    g=bone(f'mag_ext{k}_glow_illuminated',n,(DX,DY,12))
    ring(g,DX,DY,12.1+1.05*k-.1,12.1+1.05*k+.05,3.0-.25*k,.25,16,'glow_cyan')
A=bone('ammo_belt',Q,(-5.6,6.4,7))
path=[(-5.35,6.75),(-6.6,7.25),(-7.95,7.05),(-9.05,6.2),(-9.75,5.0),(-10.0,3.7),(-9.7,2.5)]
for i in range(len(path)-1):
    p,q=path[i],path[i+1]; a=math.degrees(math.atan2(q[1]-p[1],-(q[0]-p[0]))); mx,my=(p[0]+q[0])/2,(p[1]+q[1])/2; ln=math.hypot(q[0]-p[0],q[1]-p[1])
    for z0,z1 in ((4.7,5.2),(8.8,9.3)): box(A,(mx-ln/2-.12,my-.62,z0),(mx+ln/2+.12,my+.62,z1),'steel',(0,0,a),(mx,my,7))
    box(A,(mx-ln/2-.05,my-.62,5.1),(mx+ln/2+.05,my-.34,8.9),'polymer',(0,0,a),(mx,my,7))
box(A,(-10.7,1.7,4.5),(-8.9,2.7,9.5),'gunmetal'); box(A,(-5.9,5.9,4.5),(-4.8,7.3,9.5),'gunmetal')
BC=bone('bullet_chain',A,(-7.6,6.8,7))
import itertools
def along(d):
    for i in range(len(path)-1):
        p,q=path[i],path[i+1]; l=math.hypot(q[0]-p[0],q[1]-p[1])
        if d<=l: return p[0]+(q[0]-p[0])*d/l,p[1]+(q[1]-p[1])*d/l,math.degrees(math.atan2(q[1]-p[1],-(q[0]-p[0])))
        d-=l
tot=sum(math.hypot(path[i+1][0]-path[i][0],path[i+1][1]-path[i][1]) for i in range(len(path)-1)); N=10
for i in range(N):
    x,y,a=along((i+.5)*tot/N*.97)
    for r in (0,45): box(BC,(x-.3,y-.3+.12,6.0),(x+.3,y+.3+.12,8.75-(.01 if r else 0)),'brass',(0,0,a+r),(x,y+.12,7.4))
    box(BC,(x-.19,y-.19+.12,5.25),(x+.19,y+.19+.12,6.05),'copper',(0,0,a),(x,y+.12,5.6)); box(BC,(x-.36,y-.3,7.2),(x+.36,y+.44,7.6),'steel',(0,0,a),(x,y+.07,7.4))

# ---------------------------------------------------------------- 후방 스페이드 그립
K=bone('rear_grip',Q,(0,7,18.6))
box(K,(-1.3,4.2,16.6),(1.3,7.4,18.0),'gunmetal'); box(K,(-1.05,5.4,17.8),(1.05,7.0,20.2),'gunmetal')
g0,g1=(0,6.6,19.2),(0,12.6,21.7)
beam(K,g0,g1,1.65,2.1,'polymer',.2); beam(K,g0,g1,1.95,1.5,'polymer',.05)
for i in range(4):
    t=.22+.17*i; beam(K,(0,g0[1]+6*t-.62,g0[2]+2.5*t-1.05+.0),(0,g0[1]+6*t+.2,g0[2]+2.5*t-.72),1.5,.5,'rubber')
beam(K,(0,12.3,21.55),(0,13.5,22.1),2.0,2.3,'gunmetal'); beam(K,(0,12.6,20.3),(0,13.35,20.7),1.2,.7,'steel')
beam(K,(0,7.0,18.0),(0,9.0,17.6),.7,.35,'steel',.1); beam(K,(0,9.0,17.6),(0,11.2,18.9),.7,.35,'steel',.1); beam(K,(0,11.2,18.9),(0,11.9,20.4),.7,.35,'steel',.1)
beam(K,(0,9.6,19.2),(0,11.0,19.6),.45,.5,'glow_dim')
bone('grip_glow_illuminated',K,(0,13,21.8)); beam('grip_glow_illuminated',(0,13.45,22.0),(0,13.68,22.1),.9,1.0,'glow_red')
hose(K,[(-1.0,12.6,22.2),(-2.1,11.6,23.0),(-2.6,9.6,22.8),(-2.4,7.6,21.0),(-1.9,6.0,18.8),(-1.6,5.2,17.2)],.5,'rubber')
# ---------------------------------------------------------------- 손
def arm(side):
    s=-1 if side=='right' else 1; h=bone(side+'hand','root',(s*6,18,8)); n=bone(side+'hand_pos',h,(s*6,18,8))
arm('right'); arm('left')
NC=sum(len(b['cubes']) for b in B.values())
if __name__=='__main__': print('bones',len(B),'cubes',NC)
