import json, math, bisect
from sim import *; from hands import *
from PIL import Image
g=Geo('out_geo.json',np.array(Image.open('out_tex.png')))
A={}
def r3(v): return [round(float(x),3) for x in v]
def k(v): return {'post':r3(v),'lerp_mode':'catmullrom'}
def T_(t): return f'{t:.4f}'.rstrip('0').rstrip('.') if '.' in f'{t:.4f}' and not float(t).is_integer() else f'{t:.1f}'
def cr(d): return {T_(t):k(v) for t,v in sorted(d.items())}
def lin(d): return {T_(t):r3(v if not np.isscalar(v) else (v,)*3) for t,v in sorted(d.items())}
def ev(ch,t):
    if not isinstance(ch,dict): return list(ch) if not np.isscalar(ch) else [ch]*3
    ks=sorted((float(a),(b['post'] if isinstance(b,dict) else b),isinstance(b,dict)) for a,b in ch.items()); ts=[x[0] for x in ks]
    if t<=ts[0]: return ks[0][1]
    if t>=ts[-1]: return ks[-1][1]
    i=bisect.bisect_right(ts,t)-1; u=(t-ts[i])/(ts[i+1]-ts[i]); p1,p2=np.array(ks[i][1]),np.array(ks[i+1][1])
    if not(ks[i][2] or ks[i+1][2]): return list(p1+(p2-p1)*u)
    p0=np.array(ks[max(i-1,0)][1]);p3=np.array(ks[min(i+2,len(ks)-1)][1])
    return list(.5*((2*p1)+(-p0+p2)*u+(2*p0-5*p1+4*p2-p3)*u*u+(-p0+3*p1-3*p2+p3)*u**3))
def pose_at(main=None,t=0,blends=()):
    p={}
    for clip,tt in ((A['static_idle'],0),)+(((A[main],t),) if main else ()):
        for b,c in clip['bones'].items():
            for ch,v in c.items(): p.setdefault(b,{})[ch]=ev(v,tt)
    for clip,tt in blends:
        for b,c in A[clip]['bones'].items():
            q=p.setdefault(b,{})
            for ch,v in c.items():
                e=ev(v,tt)
                if ch=='scale': q[ch]=[a*z for a,z in zip(q.get(ch,(1,1,1)),e)]
                else: q[ch]=[a+z for a,z in zip(q.get(ch,(0,0,0)),e)]
    for i in (1,2,3): p[f'mag_extended_{i}']={'scale':(0,0,0)}
    return p
def pt(bone,pose,p):   # 정지 자세 기준 지오 점 p 가 애니메이션 뒤에 가는 곳 (root 기준)
    M=g.world(bone,pose)@np.linalg.inv(g.world(bone,{})); q=M@np.array([p[0]/16,(24-p[1])/16,p[2]/16,1]); return (q[0]*16,24-q[1]*16,q[2]*16)
RP=hand(g,'right',*RH); LP=hand(g,'left',*LH)
A['static_idle']=dict(loop=True,animation_length=1.0,bones={'righthand':RP,'lefthand':LP})
SND=lambda n:{'effect':'cyber_heavy:smart_minigun/'+n}
# ---- 회전 계열: barrel_rotator 의 Z 축. 1200 deg/s, 각 클립 끝은 60도의 배수 (6총열 대칭이라 이음새가 안 보임)
W=1200.0
def upc(T,A0,n,N): return {round(T*i/N,4):A0*(i/N)**n for i in range(N+1)}
up=upc(.35,180,W*.35/180,7)
A['spin_up']=dict(animation_length=.35,bones={
 'barrel_rotator':{'rotation':lin({t:(0,0,a) for t,a in up.items()})},
 'eye_iris_illuminated':{'rotation':lin({0:(0,0,0),.35:(0,0,-120)}),'scale':lin({0:1,.12:.82,.35:1.12})},
 'eye_core_illuminated':{'scale':lin({0:1,.1:.6,.35:1.3})},'gyro':{'rotation':lin({0:(0,0,0),.35:(-180,0,0)})},
 'root':{'rotation':cr({0:(0,0,0),.08:(-.35,.1,.9),.2:(.25,-.1,-.45),.35:(0,0,0)}),'position':cr({0:(0,0,0),.1:(0,-.12,.1),.24:(0,.05,.05),.35:(0,0,0)})},
 'camera':{'rotation':cr({0:(0,0,0),.1:(0,0,.25),.22:(0,0,-.12),.35:(0,0,0)})}},sound_effects={'0.0':SND('motor_spin_up')})
sh={round(.05*i,4):v for i,v in enumerate([(0,0,0),(.05,.03,-.06),(-.04,.05,.05),(.05,-.04,.04),(-.05,-.03,-.05),(.03,.04,.05),(0,0,0)])}
A['spin_loop']=dict(loop=True,animation_length=.3,bones={
 'barrel_rotator':{'rotation':lin({0:(0,0,0),.3:(0,0,360)})},'eye_iris_illuminated':{'rotation':lin({0:(0,0,0),.3:(0,0,-120)}),'scale':lin({0:1.12})},
 'eye_core_illuminated':{'scale':lin({0:1.3,.15:1.18,.3:1.3})},'gyro':{'rotation':lin({0:(0,0,0),.3:(-360,0,0)})},'root':{'position':lin(sh)}})
Td,An=1.5,720.0; n=W*Td/An; dn={round(Td*i/20,4):An*(1-(1-i/20)**n) for i in range(21)}
A['spin_down']=dict(animation_length=Td,bones={
 'barrel_rotator':{'rotation':lin({t:(0,0,a) for t,a in dn.items()})},'eye_iris_illuminated':{'rotation':lin({t:(0,0,-a*240/An) for t,a in dn.items()}),'scale':lin({0:1.12,.5:1})},
 'eye_core_illuminated':{'scale':lin({0:1.3,.3:.85,.7:1})},'gyro':{'rotation':lin({t:(-a,0,0) for t,a in dn.items()})}},sound_effects={'0.0':SND('motor_spin_down')})
# ---- 사격: 반동만 담당 (회전은 spin_loop 와 겹쳐 재생)
A['fire']=dict(animation_length=.12,bones={'root':{'position':cr({0:(0,0,0),.03:(.02,.05,.42),.07:(-.02,-.02,.12),.12:(0,0,0)}),'rotation':cr({0:(0,0,0),.03:(.28,-.12,.22),.07:(-.08,.1,-.14),.12:(0,0,0)})},
 'ammo_belt':{'position':cr({0:(0,0,0),.03:(.1,-.12,0),.08:(-.05,.08,0),.12:(0,0,0)})},'eye_core_illuminated':{'scale':lin({0:1,.03:1.22,.12:1})},
 'heat_ring_illuminated':{'scale':lin({0:1,.03:1.06,.12:1})},'camera':{'rotation':cr({0:(0,0,0),.03:(-.1,.05,.18),.08:(.04,-.04,-.1),.12:(0,0,0)})}})
A['fire_kick']=dict(animation_length=.2,bones={'root':{'position':cr({0:(0,0,0),.035:(.06,.22,1.25),.1:(-.03,-.08,.4),.2:(0,0,0)}),'rotation':cr({0:(0,0,0),.035:(1.25,-.45,.9),.1:(-.25,.3,-.4),.2:(0,0,0)})},
 'ammo_belt':{'position':cr({0:(0,0,0),.04:(.22,-.25,0),.11:(-.1,.12,0),.2:(0,0,0)})},'eye_core_illuminated':{'scale':lin({0:1,.04:1.4,.2:1})},
 'camera':{'rotation':cr({0:(0,0,0),.035:(-.55,.18,.55),.1:(.15,-.12,-.3),.2:(0,0,0)})}})
A['eye_idle']=dict(loop=True,animation_length=4.0,bones={'eye_iris_illuminated':{'rotation':cr({0:(0,0,0),1.2:(0,0,30),1.5:(0,0,-15),2.8:(0,0,-15),3.1:(0,0,40),4:(0,0,0)})},'eye_core_illuminated':{'scale':cr({0:(1,1,1),1:(.86,.86,1),2:(1,1,1),3:(.86,.86,1),4:(1,1,1)})}})
_,PV=fp_items(g,{},arms=False)
def v2r(rootp,v,point):        # 화면 공간(오른쪽,위,앞쪽=-Z, 단위=1/16블록) -> root 기준 지오 좌표/방향
    M=np.linalg.inv(PV@g.world('root',{'root':rootp})@np.linalg.inv(g.world('root',{}))); q=M@np.array([v[0]/16,v[1]/16,v[2]/16,1 if point else 0])
    return (q[0]*16,(24-q[1]*16) if point else -q[1]*16,q[2]*16)
OFF=(-9,-17,-9); OFFD=(-.35,-.85,.4)
# ---- 재장전
DG=(-10.2,1.9,7.0)              # 드럼 손잡이
LD=(.72,.42,.35)                # 드럼을 잡을 때 팔 방향
def seq(points,dt=.0667):       # [(t,G,D)] -> 조밀한 손 키 (직접 계산이라 드럼에서 미끄러지지 않음)
    return points
def lerpv(a,b,u): return tuple(a[i]+(b[i]-a[i])*u for i in range(3))
def sm(u): u=max(0,min(1,u)); return u*u*(3-2*u)
def reload(name,L,empty):
    # 시간표 (초)
    s=L/4.2; t=lambda x:round(x*s,3)
    root={'rotation':{0:(0,0,0),t(.35):(-3,12,14),t(.75):(-8,26,32),t(1.0):(-7,25,31),t(1.2):(-10,29,37),t(1.65):(-7,26,32),t(2.2):(-8,27,34),t(2.42):(-4,23,27),t(2.62):(-8,27,33),t(2.78):(-5,24,29),t(3.0):(-7,24,30),t(3.55):(1.4,-1.5,-3),t(3.85):(-.5,.3,.8),L:(0,0,0)},
          'position':{0:(0,0,0),t(.35):(3.5,2.2,-4.5),t(.75):(9.2,2.8,-12.5),t(1.2):(9.4,1.6,-12.5),t(1.65):(9.2,2.6,-12.5),t(2.2):(9.2,2.3,-12.6),t(2.42):(9.0,3.8,-12.2),t(2.62):(9.2,2.8,-12.6),t(2.78):(9,3.5,-12.2),t(3.0):(8.6,2.6,-12),t(3.55):(-.3,-.6,.4),t(3.85):(0,.2,0),L:(0,0,0)}}
    dp={0:(0,0,0),t(.95):(0,0,0),t(1.05):(-.5,-.4,0),t(1.2):(-1.4,-1.6,0),t(1.55):(-14,-24,8),t(1.65):(-14,-24,8),t(2.1):(-6.5,-6.5,2.5),t(2.32):(-1.0,-1.6,.2),t(2.42):(.12,.15,0),t(2.5):(0,0,0),t(2.7):(0,0,0),t(2.76):(.15,.12,0),t(2.86):(0,0,0),L:(0,0,0)}
    dr={0:(0,0,0),t(.95):(0,0,0),t(1.2):(0,0,-8),t(1.55):(10,0,-38),t(1.65):(10,0,-38),t(2.1):(4,0,-20),t(2.32):(0,0,-5),t(2.42):(0,0,1),t(2.5):(0,0,0),L:(0,0,0)}
    ch=lambda d:{'c':cr(d)}
    N=int(round(L/.05)); P={};Rr={}; hp={};hr={}; near=LP['rotation']
    for i in range(N+1):
        tt=round(i*.05,3); tt=min(tt,L); d={'drum_mag':{'position':ev(cr(dp),tt),'rotation':ev(cr(dr),tt)}}; P[tt]=d['drum_mag']['position'];Rr[tt]=d['drum_mag']['rotation']
        Gd=pt('drum_mag',d,DG); u=tt/s; rp={c:ev(cr(v),tt) for c,v in root.items()}; LD=tuple(nrm(v2r(rp,(-.25,-.62,.74),False)))
        if u<.12: G,D=LH
        elif u<.72: a=sm((u-.12)/.6); mid=(-2,18,9); G=lerpv(lerpv(LH[0],mid,a),lerpv(mid,Gd,a),a); D=lerpv(LH[1],LD,a)
        elif u<2.55: G,D=Gd,LD
        elif u<2.76: a=sm((u-2.55)/.12)if u<2.67 else 1-sm((u-2.67)/.09); G=(Gd[0]-1.6*a,Gd[1]+2.6*a,Gd[2]); D=LD      # 툭 쳐서 고정
        elif u<2.95: G,D=Gd,LD
        elif u<3.55: a=sm((u-2.95)/.6); mid=(-2,18,9); G=lerpv(lerpv(Gd,mid,a),lerpv(mid,LH[0],a),a); D=lerpv(LD,LH[1],a)
        else: G,D=LH
        h=hand(g,'left',G,D,near=near); near=h['rotation']; hp[tt]=h['position'];hr[tt]=h['rotation']
    def thin(d,eps):            # 직선으로 표현되는 키는 버림
        ts=sorted(d);out=[ts[0]];
        i=0
        while i<len(ts)-1:
            j=i+1
            while j+1<len(ts):
                ok=all(max(abs(d[ts[m]][q]-(d[ts[i]][q]+(d[ts[j+1]][q]-d[ts[i]][q])*(ts[m]-ts[i])/(ts[j+1]-ts[i]))) for q in range(3))<eps for m in range(i+1,j+1))
                if not ok: break
                j+=1
            out.append(ts[j]);i=j
        return {a:d[a] for a in out}
    belt={0:(0,0,0),t(.85):(0,0,0),t(.95):(-.5,.9,0),t(1.2):(-1.8,-.6,0),t(1.55):(-14.5,-23,8),t(1.65):(-14.5,-23,8),t(2.1):(-7,-5,2.5),t(2.32):(-1.4,.4,.2),t(2.45):(0,0,0),L:(0,0,0)}
    beltr={0:(0,0,0),t(.85):(0,0,0),t(1.2):(0,0,-14),t(1.55):(10,0,-45),t(1.65):(10,0,-45),t(2.1):(4,0,-28),t(2.32):(0,0,-9),t(2.45):(0,0,0),L:(0,0,0)}
    b={'root':{c:cr(v) for c,v in root.items()},'drum_mag':{'position':lin(thin(P,.02)),'rotation':lin(thin(Rr,.05))},'ammo_belt':{'position':cr(belt),'rotation':cr(beltr)},
       'righthand':RP,'lefthand':{'position':lin(thin(hp,.03)),'rotation':lin(thin(hr,.12)),'scale':list(SC)},
       'camera':{'rotation':cr({0:(0,0,0),t(.5):(.5,-1.0,1.2),t(1.2):(1.0,-1.6,1.6),t(2.3):(.6,-1.2,1.0),t(2.42):(-.5,-.8,.4),t(2.6):(.5,-1.0,.9),t(2.8):(-.2,-.6,.5),t(3.5):(-.3,.2,-.4),L:(0,0,0)})},
       'eye_core_illuminated':{'scale':lin({0:1,t(.9):1,t(1.0):.25,t(2.42):.25,t(2.55):1.5,t(2.8):1})},'eye_iris_illuminated':{'rotation':lin({0:(0,0,0),t(2.45):(0,0,0),t(3.4):(0,0,360)})},
       'hud_face_illuminated':{'scale':lin({0:(1,1,1),t(1.0):(1,1,1),t(1.05):(1,.04,1),t(2.42):(1,.04,1),t(2.5):(1,1,1)})}}
    e0=3.25; spin={0:(0,0,0),t(e0):(0,0,0)}
    if empty:                   # 빈 총: 급탄 확인 회전 2회전
        for i in range(1,13): u=i/12; spin[round(t(e0)+(L-t(e0)-.05)*u,3)]=(0,0,720*(u*u*(3-2*u)))
    else:
        for i in range(1,9): u=i/8; spin[round(t(e0)+.7*u,3)]=(0,0,120*(u*u*(3-2*u)))
    b['barrel_rotator']={'rotation':lin(spin)}
    snd={T_(t(.15)):SND('servo'),T_(t(.92)):SND('mag_release'),T_(t(1.75)):SND('servo'),T_(t(2.38)):SND('mag_insert'),T_(t(2.76)):SND('mag_tap'),T_(t(3.2)):SND('sync_ok')}
    A[name]=dict(animation_length=L,bones=b,sound_effects=snd)
reload('reload',4.2,False); reload('reload_empty',5.0,True)
# ---- 점검
L=7.2
insp={'rotation':{0:(0,0,0),.45:(2,-6,5),.9:(3,-9,7),1.5:(2,-8,6),2.1:(0,-52,23),2.55:(1,-57,26),3.2:(-1,-53,23),3.75:(-4,30,16),4.15:(0,49,27),4.7:(2,45,24),5.2:(-15,6,4),5.6:(-17,3,3),6.3:(-15,4,2),6.7:(1.8,-1,-2.5),6.95:(-.5,.2,.6),L:(0,0,0)},
      'position':{0:(0,0,0),.45:(.6,1.0,-.8),.9:(1.0,1.5,-1.5),1.5:(1.0,1.4,-1.5),2.1:(3.6,5.4,-12.5),2.55:(4.2,6.2,-13.5),3.2:(4.0,5.8,-13),3.75:(8,4,-14),4.15:(11.6,3.4,-16),4.7:(11.4,3.8,-15.6),5.2:(1.2,3.6,-4),5.6:(.8,4.0,-3.4),6.3:(.8,3.8,-3.4),6.7:(0,-.7,.4),6.95:(0,.2,0),L:(0,0,0)}}
hp={};hr={};near=LP['rotation'];TP=(8.3,12.4,.9);TD=(.55,-.55,.63)
for i in range(int(round(L/.05))+1):
    t=round(i*.05,3)
    def mix(a,b,u): return lerpv(a[0],b[0],sm(u)),lerpv(a[1],b[1],sm(u))
    rp={c:ev(cr(v),t) for c,v in insp.items()}; Ho=(v2r(rp,OFF,True),tuple(nrm(v2r(rp,OFFD,False))))
    H0,Ht,Hn=LH,(TP,TD),((9.0,13.8,3.8),TD)
    if t<.45: G,D=H0
    elif t<.85: G,D=mix(H0,Hn,(t-.45)/.4)
    elif t<.97: G,D=mix(Hn,Ht,(t-.85)/.12)
    elif t<1.1: G,D=mix(Ht,Hn,(t-.97)/.13)
    elif t<1.22: G,D=mix(Hn,Ht,(t-1.1)/.12)
    elif t<1.75: G,D=mix(Ht,Ho,(t-1.22)/.53)
    elif t<4.75: G,D=Ho
    elif t<5.3: G,D=mix(Ho,H0,(t-4.75)/.55)
    else: G,D=H0
    h=hand(g,'left',G,D,near=near);near=h['rotation'];hp[t]=h['position'];hr[t]=h['rotation']
def thin2(d,eps):
    ts=sorted(d);out=[ts[0]];i=0
    while i<len(ts)-1:
        j=i+1
        while j+1<len(ts) and all(max(abs(d[ts[m]][q]-(d[ts[i]][q]+(d[ts[j+1]][q]-d[ts[i]][q])*(ts[m]-ts[i])/(ts[j+1]-ts[i]))) for q in range(3))<eps for m in range(i+1,j+1)): j+=1
        out.append(ts[j]);i=j
    return {a:d[a] for a in out}
sp={0:(0,0,0),5.0:(0,0,0)}
for i in range(1,21): u=i/20; sp[round(5.0+1.7*u,3)]=(0,0,1080*(u**1.8/(u**1.8+(1-u)**2.2)))
A['inspect']=dict(animation_length=L,bones={'root':{c:cr(v) for c,v in insp.items()},'righthand':RP,'lefthand':{'position':lin(thin2(hp,.03)),'rotation':lin(thin2(hr,.12)),'scale':list(SC)},'barrel_rotator':{'rotation':lin(sp)},
 'hud_screen':{'rotation':cr({0:(0,0,0),.95:(0,0,0),1.0:(3,-1.5,0),1.12:(0,0,0),1.24:(3,-1.5,0),1.4:(0,0,0),L:(0,0,0)})},'eye_core_illuminated':{'scale':lin({0:1,.97:1,1.05:1.6,1.35:1,5.0:1,5.6:1.6,6.5:1.0,L:1})},
 'eye_iris_illuminated':{'rotation':lin({0:(0,0,0),1.0:(0,0,0),1.8:(0,0,180),5.0:(0,0,180),6.5:(0,0,720),L:(0,0,720)})},
 'camera':{'rotation':cr({0:(0,0,0),.9:(.2,.6,-.4),2.1:(.3,1.4,-1.2),3.2:(.3,1.3,-1.0),4.15:(.4,-1.4,1.3),4.7:(.4,-1.2,1.1),5.4:(-.9,0,.2),6.3:(-.8,0,.1),6.7:(.5,0,-.3),L:(0,0,0)})}},
 sound_effects={'0.05':SND('servo'),'0.97':SND('ui_tap'),'1.22':SND('ui_tap'),'1.7':SND('servo'),'3.4':SND('servo'),'4.95':SND('motor_spin_up'),'5.7':SND('motor_spin_down'),'6.6':SND('sync_ok')})
# ---- 꺼내기 / 넣기 / 달리기
A['draw']=dict(animation_length=1.2,bones={'root':{'rotation':cr({0:(34,-20,14),.3:(17,-13,9),.62:(-4,2,-4),.82:(1.6,-.8,1.8),1.0:(-.4,.2,-.4),1.2:(0,0,0)}),'position':cr({0:(-5,-17,7),.3:(-2.2,-6,3),.62:(.2,1.2,-.4),.82:(0,-.6,.2),1.0:(0,.15,0),1.2:(0,0,0)})},'righthand':RP,'lefthand':LP,
 'barrel_rotator':{'rotation':lin({0:(0,0,0),.45:(0,0,30),.7:(0,0,90),.95:(0,0,117),1.15:(0,0,120)})},'eye_core_illuminated':{'scale':lin({0:.01,.45:.01,.6:1.7,.8:1})},'eye_iris_illuminated':{'scale':lin({0:.01,.5:.01,.72:1.15,.85:1}),'rotation':lin({0:(0,0,-240),.5:(0,0,-240),1.0:(0,0,0)})},
 'hud_face_illuminated':{'scale':lin({0:(1,.02,1),.62:(1,.02,1),.72:(1,1,1)})},'reticle_illuminated':{'scale':lin({0:(.01,.01,1),.7:(.01,.01,1),.85:(1.25,1.25,1),1.0:(1,1,1)})},
 'camera':{'rotation':cr({0:(0,0,0),.35:(.8,-.4,-.5),.66:(-.9,.2,.4),.85:(.3,0,-.15),1.2:(0,0,0)})}},sound_effects={'0.0':SND('draw'),'0.62':SND('sync_ok')})
A['put_away']=dict(animation_length=.7,bones={'root':{'rotation':cr({0:(0,0,0),.15:(-3,2,-3),.7:(36,-20,16)}),'position':cr({0:(0,0,0),.15:(0,.8,-.3),.7:(-5,-18,7)})},'righthand':RP,'lefthand':LP,'eye_core_illuminated':{'scale':lin({0:1,.3:.05,.7:.01})},'hud_face_illuminated':{'scale':lin({0:(1,1,1),.2:(1,1,1),.28:(1,.02,1)})}})
RN=((6.5,-7,5),(-.6,-2.6,1.0))
A['run_start']=dict(animation_length=.3,bones={'root':{'rotation':cr({0:(0,0,0),.15:(4,-3,4),.3:RN[0]}),'position':cr({0:(0,0,0),.15:(-.2,-1.8,.6),.3:RN[1]})}})
def add(a,b): return tuple(x+y for x,y in zip(a,b))
A['run']=dict(loop=True,animation_length=.8,bones={'root':{'rotation':cr({t:add(RN[0],v) for t,v in {0:(0,0,0),.1:(1.2,-.8,1.2),.2:(0,-1.6,2.2),.3:(-.8,-.8,1.2),.4:(0,0,0),.5:(1.2,.8,-1.2),.6:(0,1.6,-2.2),.7:(-.8,.8,-1.2),.8:(0,0,0)}.items()}),
 'position':cr({t:add(RN[1],v) for t,v in {0:(0,0,0),.1:(.35,-.75,0),.2:(.65,0,.15),.3:(.35,.45,0),.4:(0,0,0),.5:(-.35,-.75,0),.6:(-.65,0,.15),.7:(-.35,.45,0),.8:(0,0,0)}.items()})}})
A['run_hold']=dict(animation_length=.3,loop=True,bones={'root':{'rotation':r3(RN[0]),'position':r3(RN[1])}})
A['run_end']=dict(loop='hold_on_last_frame',animation_length=.45,bones={'root':{'rotation':cr({0:RN[0],.2:(-1.2,1,-1.2),.32:(.5,-.2,.4),.45:(0,0,0)}),'position':cr({0:RN[1],.2:(.1,.5,-.2),.32:(0,-.15,0),.45:(0,0,0)})}})
json.dump({'format_version':'1.8.0','animations':A},open('out_anim.json','w'),indent=None)
print({k:v['animation_length'] for k,v in A.items()}, len(json.dumps(A)))
