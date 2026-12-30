"""녹스: 블랙월 기관단총의 모델, 무늬, 움직임, 그림. 좌표: 앞 = -Z, 위 = +Y, 사수의 왼쪽 = +X."""
import json, math, random, os, numpy as np
from PIL import Image
RES=os.environ.get('RES','/home/claude/retrochrome/src/main/resources/'); AS=RES+'assets/retrochrome/'; DA=RES+'data/retrochrome/'
B={}
def bone(n,parent=None,pivot=(0,0,0),rotation=None): B[n]=dict(parent=parent,pivot=list(pivot),rotation=rotation,cubes=[]); return n
def box(b,p0,p1,mat,rot=None,pivot=None):
    o=[min(a,c) for a,c in zip(p0,p1)]; s=[abs(a-c) for a,c in zip(p0,p1)]
    if rot and pivot is None: pivot=[o[i]+s[i]/2 for i in range(3)]
    B[b]['cubes'].append(dict(origin=o,size=s,rotation=list(rot) if rot else None,pivot=list(pivot) if rot else None,mat=mat))
MAT=dict(bone=(212,215,218),shell=(58,62,69),frame=(27,29,33),polymer=(41,44,50),steel=(112,120,128),glow=(255,38,26),dim=(150,14,16),hot=(255,150,120))
# ---- 뼈대
bone('views',None,(0,0,0)); bone('idle_view','views',(4.6,17.4,9.5),[2,-1.5,0]); bone('iron_view','views',(0,15.17,12))
bone('refit_view','views',(24,11,-1),[0,89.9,0]); bone('refit_extended_mag_view','views',(12,3.5,-2),[0,90,0]); bone('refit_scope_view','views',(8.1,16.5,-4),[0,120,0])
bone('positioning',None,(0,0,-8)); bone('thirdperson_hand','positioning',(0,8.6,4.2)); bone('ground','positioning',(0,2,0)); bone('fixed','positioning',(.95,9.5,-1),[0,90,0])
bone('camera',None,(4.6,17.4,9.5)); bone('root',None,(0,9,4)); bone('gun','root',(0,9,4)); bone('constraint','gun',(0,15.3,2))
bone('muzzle_flash','gun',(0,11.6,-19.4)); bone('muzzle_pos','gun',(0,11.6,-19)); bone('shell','gun',(-1.6,11.8,-1.0)); bone('scope_pos','gun',(0,14.05,-.6))
Q=bone('body','gun',(0,9,4))
# 한 덩어리로 흐르는 몸통: 검은 뼈대 위에 큰 흰 덮개, 붉은 이음선 하나, 앞은 위아래로 갈라진 턱
def pair(b,p0,p1,mat,rot=None,pivot=None):      # 좌우 대칭
    for s in (1,-1): box(b,(s*p0[0],*p0[1:]),(s*p1[0],*p1[1:]),mat,rot and (rot[0],s*rot[1],s*rot[2]),pivot and (s*pivot[0],*pivot[1:]))
box(Q,(-1.3,10.9,-9.2),(1.3,12.7,7.2),'shell'); box(Q,(-1.2,8.7,-5.0),(1.2,10.8,6.6),'frame')
# 위 덮개: 옆판, 45도로 깎인 어깨, 등줄기
pair(Q,(1.3,11.15,-2.2),(1.72,12.75,7.0),'bone'); pair(Q,(1.3,11.15,-9.6),(1.66,12.75,-2.55),'bone')
CH=(0,0,45)
pair(Q,(.95,13.0,-2.2),(2.0,13.4,7.0),'bone',CH,(1.32,13.12,0)); pair(Q,(.95,13.0,-9.6),(2.0,13.36,-2.55),'bone',CH,(1.32,13.12,0))
box(Q,(-.95,12.6,-9.9),(.95,13.55,7.0),'shell'); pair(Q,(.34,13.5,-9.7),(.8,13.86,-2.6),'shell'); box(Q,(-.8,13.5,2.6),(.8,13.86,6.9),'shell')
box(Q,(-.34,13.4,-9.7),(.34,13.62,-2.6),'frame')
box(Q,(-.8,13.5,-2.7),(.8,13.72,2.7),'frame')
for i in range(4): box(Q,(-.8,13.7,-2.5+1.35*i),(.8,14.05,-1.75+1.35*i),'shell')
# 옆판의 얕은 홈과 나사, 탄피 구멍
pair(Q,(1.7,11.5,1.9),(1.8,12.4,4.8),'frame'); pair(Q,(1.6,11.45,-8.2),(1.74,11.85,-5.2),'frame'); pair(Q,(1.6,12.15,-8.2),(1.74,12.35,-6.4),'frame')
box(Q,(-1.8,11.35,-1.6),(-1.6,12.3,1.2),'frame'); box(Q,(-1.86,11.5,-.9),(-1.7,12.15,1.0),'steel')
# 아래 몸통: 탄창집에서 손잡이로 흐르는 선
box(Q,(-1.42,8.5,-4.9),(1.42,10.55,.5),'shell'); box(Q,(-1.42,7.1,-4.35),(1.42,8.8,-.25),'shell'); box(Q,(-1.38,7.2,-5.1),(1.38,10.5,-4.2),'shell',(9,0,0),(0,7.2,-4.4))
pair(Q,(1.4,7.35,-3.95),(1.56,7.75,-.65),'bone'); box(Q,(-1.38,8.9,.4),(1.38,10.55,6.3),'polymer'); pair(Q,(1.36,9.3,1.2),(1.5,10.1,2.2),'steel')
box(Q,(-1.15,7.9,2.5),(1.15,9.2,6.0),'polymer')
# 앞 손잡이판: 앞으로 갈수록 얇아진다
box(Q,(-1.15,8.9,-10.6),(1.15,10.6,-4.8),'frame'); box(Q,(-1.25,8.35,-10.2),(1.25,9.3,-5.0),'polymer',(-6,0,0),(0,8.8,-5.0))
for i in range(3): box(Q,(-1.32,8.75+.12*i,-6.6-1.15*i),(1.32,9.5+.12*i,-6.15-1.15*i),'frame')
box(Q,(-.8,7.3,-10.2),(.8,9.4,-9.4),'polymer',(24,0,0),(0,9.4,-9.8))
# 손잡이와 방아쇠
gr=(18,0,0); gp=(0,8,4.6)
box(Q,(-.92,3.0,3.2),(.92,8.6,5.7),'polymer',gr,gp); box(Q,(-1.02,3.5,3.6),(1.02,7.2,5.2),'shell',gr,gp); box(Q,(-.8,3.0,5.5),(.8,8.4,6.05),'frame',gr,gp); box(Q,(-1.02,2.5,3.0),(1.02,3.05,6.1),'shell',gr,gp)
box(Q,(-.4,5.5,-.2),(.4,5.9,4.2),'frame'); box(Q,(-.4,5.5,-.5),(.4,7.6,-.05),'frame',(14,0,0),(0,5.6,-.1)); bone('trigger',Q,(0,8.0,1.7)); box('trigger',(-.24,6.2,1.35),(.24,8.9,1.8),'steel')
# 개머리판: 덮개 선이 그대로 이어지는 삼각 뼈대
box(Q,(-.95,11.3,6.9),(.95,12.9,13.0),'shell'); pair(Q,(.9,11.6,7.6),(1.12,12.7,12.4),'bone'); pair(Q,(.45,12.85,7.4),(1.3,13.15,12.6),'bone',CH,(.85,12.95,0)); box(Q,(-.6,12.8,6.9),(.6,13.3,12.8),'shell')
box(Q,(-.65,8.75,6.2),(.65,9.6,13.2),'frame',(9,0,0),(0,9.2,6.4)); box(Q,(-1.05,7.3,12.7),(1.05,13.25,13.8),'polymer',(-5,0,0),(0,13.2,13.2)); box(Q,(-1.15,7.1,13.6),(1.15,13.3,14.2),'frame',(-5,0,0),(0,13.2,13.2)); pair(Q,(1.0,8.6,12.95),(1.14,10.6,13.4),'bone',(-5,0,0),(0,13.2,13.2))
box(Q,(-1.55,10.7,6.95),(1.55,13.1,7.35),'shell')
# 가늠자
S=bone('sight',Q,(0,14,0))
for s in (1,-1): box(S,(s*.6,13.8,4.7),(s*.86,14.95,5.3),'frame'); box(S,(s*.6,13.8,5.2),(s*.86,14.5,6.0),'frame')
box(S,(-.86,13.8,4.6),(.86,14.2,5.8),'frame'); box(S,(-.36,13.8,-9.4),(.36,14.2,-8.3),'frame'); box(S,(-.12,14.1,-9.1),(.12,15.05,-8.8),'frame')
bone('sight_illuminated',S,(0,15,0)); box('sight_illuminated',(-.13,15.0,-9.12),(.13,15.27,-8.78),'glow')
for s in (1,-1): box('sight_illuminated',(s*.66,14.72,5.28),(s*.8,14.86,5.33),'glow')
# 붉은 이음선 하나, 등줄기의 틈
G=bone('seam_illuminated',Q,(0,10.8,0)); box(G,(-1.34,10.62,-10.4),(1.34,10.94,6.9),'glow'); box(G,(-.17,13.55,-9.4),(.17,13.7,-2.9),'glow')
pair(G,(1.3,11.2,-2.52),(1.6,12.75,-2.24),'glow')
E_=bone('eye_illuminated',Q,(0,11.95,3.35)); pair(E_,(1.78,11.82,2.3),(1.86,12.08,4.4),'glow'); pair(E_,(1.8,11.86,2.9),(1.9,12.04,3.8),'hot')
# 심지와 위아래 턱
C=bone('core_illuminated',Q,(0,11.6,-13)); box(C,(-.34,11.26,-18.2),(.34,11.94,-8.4),'glow'); box(C,(-.17,11.43,-18.5),(.17,11.77,-8.4),'hot')
box(Q,(-1.0,10.4,-10.4),(1.0,12.8,-9.2),'frame'); box(Q,(-.62,10.98,-14.6),(.62,12.22,-14.1),'steel'); box(Q,(-.62,10.98,-12.4),(.62,12.22,-11.9),'steel')
JU=bone('jaw_up',Q,(0,13.0,-9.8)); JL=bone('jaw_low',Q,(0,9.6,-9.8)); up=(6,0,0); lo=(-8,0,0); pu=(0,13.0,-9.8); pl=(0,9.6,-9.8)
box(JU,(-.95,12.75,-17.4),(.95,13.5,-9.6),'shell',up,pu); pair(JU,(.9,12.0,-16.7),(1.5,12.9,-9.75),'bone',up,pu); pair(JU,(.6,13.0,-16.7),(1.72,13.34,-9.75),'bone',(up[0],0,45),(1.2,13.0,-9.8))
box(JU,(-.98,11.95,-18.9),(.98,12.95,-16.2),'bone',(15,0,0),(0,12.6,-16.4)); box(JU,(-.3,13.4,-15.4),(.3,13.6,-10.2),'frame',up,pu)
box(JL,(-.9,9.35,-16.4),(.9,10.05,-9.6),'shell',lo,pl); pair(JL,(.85,9.45,-15.6),(1.32,10.45,-9.9),'polymer',lo,pl); box(JL,(-.65,9.3,-18.2),(.65,10.0,-16.0),'bone',(-15,0,0),(0,9.6,-15.2))
bone('jaw_up_illuminated',JU,(0,12.6,-13)); box('jaw_up_illuminated',(-.6,12.62,-16.4),(.6,12.8,-10.2),'dim',up,pu); bone('jaw_low_illuminated',JL,(0,10,-13)); box('jaw_low_illuminated',(-.6,10.0,-15.4),(.6,10.16,-10.2),'dim',lo,pl)
# 이빨: 턱에 붙어 서로 맞물린다
for i in range(4):
    z=-11.3-1.45*i; q=.62-.05*i; y=11.95+.02*i; pair(JU,(.98-.0*i,y-.42,z-q/2),(1.34,y+.5,z+q/2),'bone',up,pu)
    if i<3: z-=.72; pair(JL,(.92,10.3,z-q/2),(1.2,10.95,z+q/2),'steel',lo,pl)
DIR={}
# 탄창: 앞으로 휜 한 줄, 가는 붉은 창
M=bone('magazine',Q,(0,7.4,-2.3)); SEG=[]
def magat(i): return 7.4-1.3*i, -2.3-.085*i*i, -4.2*i
for i in range(5):
    y,z,a=magat(i); n=bone(f'mag_{i+1}',M,(0,y,z),[a,0,0]); SEG.append(n)
    box(n,(-.95,y-1.42,z-1.5),(.95,y,z+1.5),'shell'); box(n,(-1.04,y-1.36,z-1.62),(1.04,y-.0,z-1.0),'polymer'); box(n,(-1.04,y-1.36,z+1.05),(1.04,y,z+1.6),'polymer')
    g=bone(f'mag_{i+1}_illuminated',n,(0,y-.6,z)); box(g,(-1.0,y-1.12,z-.32),(1.0,y-.22,z+.28),'glow')
y,z,a=magat(5); bone('mag_standard',M,(0,y,z),[a,0,0]); box('mag_standard',(-1.14,y-.5,z-1.75),(1.14,y,z+1.7),'bone')
for k in (1,2,3):
    n=bone(f'mag_extended_{k}',M,(0,y,z),[a,0,0]); g=bone(f'mag_extended_{k}_illuminated',n,(0,y,z))
    for j in range(k): box(n,(-.95,y-.86-.85*j,z-1.5),(.95,y-.85*j,z+1.5),'shell'); box(g,(-1.0,y-.7-.85*j,z-.32),(1.0,y-.15-.85*j,z+.28),'glow')
    box(n,(-1.14,y-.45-.85*k,z-1.75),(1.14,y-.85*k,z+1.7),'bone')
for s,side in ((-1,'right'),(1,'left')): bone(side+'hand','root',(s*6,18,8)); bone(side+'hand_pos',side+'hand',(s*6,18,8))

# ---- 무늬: 면마다 제 크기에 맞는 칸(도트 2칸 = 1픽셀)
def bake(bones,ident):
    N=256; A=np.zeros((N,N,4),np.uint8); cache={}; cur=[0,0,0]; R=random.Random(1)
    def cell(m,w,h):
        w=max(1,min(64,round(w*2)));h=max(1,min(64,round(h*2)))
        k=R.randrange(3); 
        if (m,w,h,k) in cache: return cache[m,w,h,k]
        if cur[0]+w>N: cur[0]=0;cur[1]+=cur[2];cur[2]=0
        x,y=cur[0],cur[1]; cur[0]+=w; cur[2]=max(cur[2],h); assert y+h<=N
        for j in range(h):
            for i in range(w):
                f=1+(R.random()-.5)*(.035 if m=='bone' else .09)
                if min(w,h)>2: f+=.10*(j==0)-.13*(j==h-1)+(.05 if m!='bone' else 0)*(i in(0,w-1))
                if m in('glow','hot','dim'): f=1-.25*(R.random()<.22)
                A[y+j,x+i]=[min(255,int(c*f)) for c in MAT[m]]+[255]
        cache[m,w,h,k]=(x,y,w,h); return cache[m,w,h,k]
    out=[]
    for n,b in bones.items():
        cs=[]
        for c in b['cubes']:
            w,h,d=c['size']; uv={}
            for f,(a,e) in dict(north=(w,h),south=(w,h),east=(d,h),west=(d,h),up=(w,d),down=(w,d)).items():
                x,y,p,q=cell(c['mat'],a,e); uv[f]=dict(uv=[x,y],uv_size=[p,q])
            q=dict(origin=[round(v,4) for v in c['origin']],size=[round(v,4) for v in c['size']],uv=uv)
            if c['rotation']: q.update(rotation=c['rotation'],pivot=[round(v,4) for v in c['pivot']])
            cs.append(q)
        e=dict(name=n,pivot=b['pivot']); 
        if b['parent']: e['parent']=b['parent']
        if b['rotation']: e['rotation']=b['rotation']
        if cs: e['cubes']=cs
        out.append(e)
    return {'format_version':'1.12.0','minecraft:geometry':[dict(description=dict(identifier=ident,texture_width=N,texture_height=N,visible_bounds_width=5,visible_bounds_height=3,visible_bounds_offset=[0,.75,0]),bones=out)]},A
geo,TEX=bake(B,'geometry.nox')
import sim
from hands import hand
g=sim.Geo(geo,TEX)
# ---- 움직임
def r3(v): return [round(float(x),3) for x in v]
def cr(d): return {f'{t:.4f}'.rstrip('0').rstrip('.') if t%1 else f'{t:.1f}':{'post':r3(v),'lerp_mode':'catmullrom'} for t,v in sorted(d.items())}
def lin(d): return {f'{t:.4f}'.rstrip('0').rstrip('.') if t%1 else f'{t:.1f}':r3(v if not np.isscalar(v) else (v,)*3) for t,v in sorted(d.items())}
A={}; RH=((0,5.9,5.4),(-.4,-.34,.85)); LH=((0,7.9,-7.0),(.6,-.5,.62))
RP=hand(g,'right',*RH); LP=hand(g,'left',*LH); SND=lambda n:{'effect':'retrochrome:nox/'+n}
SHN=[n for n in B if n.startswith('shard_')]
def drift(n,t):
    i=int(n[6:]); a=.10+.05*min(1,(i-1)/11)*2; w=2*math.pi/4
    return (a*math.sin(w*t+i*1.7),a*math.sin(w*t*1+i*2.9),a*.8*math.cos(w*t+i*1.1)),(3*math.sin(w*t+i),3*math.cos(w*t+i*2),4*math.sin(w*t+i*3))
idle={'righthand':RP,'lefthand':LP,'eye_illuminated':{'scale':lin({0:(1,1,1),1.9:(1,1,1),2.0:(1,.2,1),2.1:(1,1,1),4:(1,1,1)})},'core_illuminated':{'scale':cr({0:(1,1,1),1:(1.12,1.12,1),2:(.94,.94,1),3:(1.1,1.1,1),4:(1,1,1)})}}
for n in SHN: idle[n]={'position':cr({t:drift(n,t)[0] for t in np.arange(0,4.01,.5)}),'rotation':cr({t:drift(n,t)[1] for t in np.arange(0,4.01,.5)})}
def jaws(d): return {'jaw_up':{'rotation':cr({t:(-v,0,0) for t,v in d.items()})},'jaw_low':{'rotation':cr({t:(v*.9,0,0) for t,v in d.items()})}}
idle.update(jaws({0:0,2:.9,4:0}))
A['static_idle']=dict(loop=True,animation_length=4.0,bones=idle)
def burst(k,ts,vs,spin=0): 
    out={}
    for n in SHN:
        d=DIR[n]; i=int(n[6:]); out[n]={'position':cr({t:tuple(c*v*k*(.7+.06*i) for c in d) for t,v in zip(ts,vs)}),'rotation':cr({t:(spin*v*((i%3)-1),spin*v*((i%2)*2-1),spin*v*.6) for t,v in zip(ts,vs)})}
    return out
A['shoot']=dict(animation_length=.3,bones={'root':{'position':cr({0:(0,0,0),.03:(.02,.06,.85),.08:(-.01,-.03,.3),.17:(0,0,-.05),.3:(0,0,0)}),'rotation':cr({0:(0,0,0),.03:(.75,-.2,.7),.08:(-.15,.12,-.5),.17:(.05,0,.15),.3:(0,0,0)})},
 'trigger':{'rotation':cr({0:(14,0,0),.1:(0,0,0),.3:(0,0,0)})},'core_illuminated':{'scale':lin({0:1,.03:(1.7,1.7,1.05),.12:1,.3:1})},'eye_illuminated':{'scale':lin({0:1,.03:(1.2,1.6,1.3),.15:1,.3:1})},
 'camera':{'rotation':cr({0:(0,0,0),.03:(-.2,.06,.3),.09:(.06,-.03,-.12),.2:(0,0,0),.3:(0,0,0)})},**burst(.5,(0,.035,.1,.2,.3),(0,1,.45,-.06,0),6),**jaws({0:0,.03:7,.1:3,.2:-.4,.3:0})})
def lerpv(a,b,u): return tuple(a[i]+(b[i]-a[i])*u for i in range(3))
def sm(u): u=max(0,min(1,u)); return u*u*(3-2*u)
def lefthand(keys,L):
    P={};Rr={};near=LP['rotation']
    for i in range(int(round(L/.05))+1):
        t=min(L,round(i*.05,3)); k=[x for x in keys if x[0]<=t][-1]; nx=[x for x in keys if x[0]>t]; 
        if nx: u=sm((t-k[0])/(nx[0][0]-k[0])); Gg,D=lerpv(k[1],nx[0][1],u),lerpv(k[2],nx[0][2],u)
        else: Gg,D=k[1],k[2]
        h=hand(g,'left',Gg,D,near=near); near=h['rotation']; P[t]=h['position'];Rr[t]=h['rotation']
    return {'position':lin(P),'rotation':lin(Rr),'scale':LP['scale']}
def reload(name,L,empty):
    root={'rotation':cr({0:(0,0,0),.25:(-3,18,8),.5:(-8,38,16),1.0:(-9,41,18),1.45:(-9,40,16),1.6:(-3,36,12),1.75:(-9,39,16),2.0:(-3,16,6),L-.15:(-.6,-.5,-1),L:(0,0,0)}),'position':cr({0:(0,0,0),.25:(2.0,2.2,-2.8),.5:(5.0,5.0,-7.5),1.0:(5.4,5.6,-8),1.45:(5.2,5.2,-8),1.6:(5.0,6.4,-7.6),1.75:(5.0,5.2,-7.8),2.0:(2.0,1.8,-3),L-.15:(0,-.15,.1),L:(0,0,0)})}
    pal=((.6,-1.6,-1.9),(.42,-.62,.66)); out_=((3.4,-6.5,2.5),(.35,-.7,.62)); tap=((.6,-.4,-1.9),(.42,-.62,.66))
    b={'root':root,'righthand':RP,'lefthand':lefthand([(0,*LH),(.18,*LH),(.55,*pal),(.8,*pal),(1.0,*out_),(1.2,*pal),(1.52,*pal),(1.6,*tap),(1.7,*tap),(2.05,*LH),(L,*LH)],L)}
    R=random.Random(3)
    for i,n in enumerate(SEG+['mag_standard']):
        s=.42+.05*(5-i); e=1.08+.06*(5-i) if False else 1.05+.075*i; dx,dz=R.uniform(-1.6,1.6),R.uniform(-1,1.4)
        b[n]={'position':cr({0:(0,0,0),s:(0,0,0),s+.1:(dx*.4,-.6,dz*.4),s+.32:(dx*1.6,-5.5,dz*1.6),e:(-dx*1.4,-6,dz),e+.22:(-dx*.3,-.8,dz*.2),e+.3:(0,.12,0),e+.36:(0,0,0),L:(0,0,0)}),
              'rotation':cr({0:(0,0,0),s:(0,0,0),s+.32:(dx*70,60*dz,90*dx),e:(-80*dx,40,-70*dz),e+.3:(0,0,0),L:(0,0,0)}),'scale':lin({0:1,s+.08:1,s+.32:0,e:0,e+.2:.9,e+.3:1,L:1})}
    b['eye_illuminated']={'scale':lin({0:1,.45:1,.5:(1,.1,1),1.6:(1,.1,1),1.68:(1.3,1.8,1.3),1.9:1,L:1})}
    b['camera']={'rotation':cr({0:(0,0,0),.5:(.4,-.8,.8),1.0:(.6,-1,1.0),1.6:(-.5,-.6,.4),1.75:(.3,-.6,.6),2.0:(0,-.2,.1),L:(0,0,0)})}
    sn={'0.0':SND('mag_out'),'1.05':SND('mag_in')}
    if empty:      # 꺼졌던 심지가 다시 불붙는다
        b['core_illuminated']={'scale':lin({0:1,.1:(.15,.15,1),1.95:(.15,.15,1),2.12:(2.1,2.1,1.05),2.3:1,L:1})}; b.update(burst(1.0,(0,.12,.4,1.7,1.95,2.12,2.3,2.45,L),(0,-.1,-.2,-.2,-.3,1.5,.2,-.05,0),14)); b.update(jaws({0:0,.12:-1,.4:-3,1.7:-3,1.95:-3.5,2.12:17,2.32:3,2.5:-.6,L:0})); sn['1.9']=SND('ignite')
    A[name]=dict(animation_length=L,bones=b,sound_effects=sn)
reload('reload_tactical',2.25,False); reload('reload_empty',2.75,True)
A['draw']=dict(animation_length=.65,bones={'root':{'position':cr({0:(1.5,-9,3),.2:(.5,-2.2,.8),.38:(0,.35,-.2),.5:(0,-.08,0),.65:(0,0,0)}),'rotation':cr({0:(-38,14,-18),.2:(-9,4,-5),.38:(2.4,-.8,1.2),.5:(-.4,.1,-.3),.65:(0,0,0)})},'righthand':RP,'lefthand':LP,
 'core_illuminated':{'scale':lin({0:(.05,.05,1),.3:(.05,.05,1),.42:(1.8,1.8,1.05),.6:1,.65:1})},**burst(1.0,(0,.2,.35,.45,.65),(1.6,1.4,.4,-.05,0),20),**jaws({0:16,.22:15,.38:-1.5,.5:.4,.65:0})},sound_effects={'0.0':SND('draw')})
A['put_away']=dict(animation_length=.3,bones={'root':{'position':cr({0:(0,0,0),.12:(.3,-1.6,.4),.3:(1.5,-9,3)}),'rotation':cr({0:(0,0,0),.12:(-7,3,-4),.3:(-38,14,-18)})},'righthand':RP,'lefthand':LP,**burst(1.0,(0,.15,.3),(0,-.2,-.4))})
L=4.6
def inspect(name,empty):
    A[name]=dict(animation_length=L,bones={'root':{'rotation':cr({0:(0,0,0),.5:(-6,24,14),1.0:(-8,46,16),2.6:(-7,44,14),3.1:(-10,-14,-16),3.4:(-11,-18,-19),4.0:(-8,-15,-16),4.4:(.8,.6,1),L:(0,0,0)}),'position':cr({0:(0,0,0),.5:(1.5,1.4,-1.6),1.0:(6.5,3.6,-9),2.6:(6.4,3.5,-9),3.1:(.6,1.5,-1),4.0:(.4,1.5,-.8),4.4:(0,-.2,.1),L:(0,0,0)})},
     'righthand':RP,'lefthand':lefthand([(0,*LH),(.2,*LH),(.7,(5.5,3.5,2),(.4,-.7,.6)),(2.8,(5.5,3.5,2),(.4,-.7,.6)),(3.3,*LH),(L,*LH)],L),
     **jaws({0:0,.95:0,1.3:18,2.35:15,2.5:-1.5,2.65:0,L:0}),**burst(1.0,(0,.9,1.35,2.35,2.5,2.65,L),(0,0,1.1,1.0,-.1,0,0),22),
     'core_illuminated':{'scale':lin({0:1,1.0:1,1.5:(1.5,1.5,1),2.4:(1.5,1.5,1),2.55:(.6,.6,1),2.8:1,L:1})},'camera':{'rotation':cr({0:(0,0,0),1:(.5,-1,.6),2.6:(.4,-.8,.4),3.3:(.2,.6,-.5),L:(0,0,0)})}},sound_effects={'1.1':SND('draw')})
inspect('inspect',False); inspect('inspect_empty',True)
# ---- 미리보기 도구
def ev(ch,t):
    if not isinstance(ch,dict): return list(ch) if not np.isscalar(ch) else [ch]*3
    ks=sorted((float(a),(b['post'] if isinstance(b,dict) else b)) for a,b in ch.items()); ts=[x[0] for x in ks]
    return [float(np.interp(t,ts,[k[1][q] for k in ks])) for q in range(3)]
def pose(main=None,t=0,add=False):
    p={}
    for clip,tt in ((A['static_idle'],0),)+(((A[main],t),) if main else ()):
        for b,c in clip['bones'].items():
            for ch,v in c.items(): p.setdefault(b,{})[ch]=ev(v,tt)
    for i in (1,2,3): p[f'mag_extended_{i}']={'scale':(0,0,0)}
    return p
HIDE=('mag_extended_1','mag_extended_2','mag_extended_3','positioning')
def view(eye,at,fov=24,W=800,H=450,main=None,t=0,bg=(120,140,165),geom=None,bright=1.12):
    G=geom or g; out=[]; G.emit(sim.T(0,1.5,0)@sim.R('z',180),pose(main,t),out,HIDE); it,l=sim.look(out,(-eye[0]/16,eye[1]/16,eye[2]/16),(-at[0]/16,at[1]/16,at[2]/16)); return sim.render(it,W,H,fov,bg,l,ss=2,bright=bright)
SKY=lambda W,H:np.where((np.arange(H)[:,None,None]<H*.52),np.array([126,170,226]),np.array([104,142,78]))+np.zeros((H,W,3))
def fp(main=None,t=0,ads=0,W=480,H=270): return sim.render(sim.fp_items(g,pose(main,t),ads=ads)[0],W,H,60,SKY)[0]
def dump(o,p): os.makedirs(os.path.dirname(p),exist_ok=True); open(p,'w').write(json.dumps(o,separators=(',',':')))
def save(im,p): os.makedirs(os.path.dirname(p),exist_ok=True); Image.fromarray(im).save(p)
if __name__=='__main__':
    dump(geo,AS+'geo_models/gun/nox_geo.json'); save(TEX,AS+'textures/gun/uv/nox.png'); dump({'format_version':'1.8.0','animations':A},AS+'animations/nox.animation.json')
    LB={n:dict(b,cubes=[c for c in b['cubes'] if max(c['size'])>1.0 or n.endswith('_illuminated')]) for n,b in B.items()}
    lg,LT=bake(LB,'geometry.nox_lod'); dump(lg,AS+'geo_models/gun/lod/nox.json'); save(LT,AS+'textures/gun/lod/nox.png')
    def icon(eye,W,H,fov,size,pad):
        im,a=view(eye,(0,8,-2.5),fov,W,H,bg=(0,0,0),bright=1.35); al=np.maximum(a,1)/255.; o=np.dstack([np.clip(im/al,0,255).astype(np.uint8),a]); ys,xs=np.nonzero(o[...,3]>20); o=Image.fromarray(o[ys.min():ys.max()+1,xs.min():xs.max()+1]); o.thumbnail((size[0]-pad,size[1]-pad),Image.LANCZOS)
        c=Image.new('RGBA',size); c.paste(o,((size[0]-o.width)//2,(size[1]-o.height)//2)); return c
    icon((150,8,-2.5),1400,700,16,(512,170),6).save(os.makedirs(AS+'textures/gun/hud',exist_ok=True) or AS+'textures/gun/hud/nox.png'); icon((95,40,-70),900,900,20,(64,64),2).save(os.makedirs(AS+'textures/gun/slot',exist_ok=True) or AS+'textures/gun/slot/nox.png')
    print('cubes',sum(len(b['cubes']) for b in B.values()),'bones',len(B))
    a=[view(e,(0,8,-2.5))[0] for e in ((90,26,-60),(110,8,-2.5),(-80,34,-55),(55,34,80))]; Image.fromarray(np.concatenate([np.concatenate(a[:2],1),np.concatenate(a[2:],1)],0)).save('/tmp/n1.png')
    b=[fp()]+[fp(ads=1)]+[fp('shoot',.03)]+[fp('draw',t) for t in (.1,.3)]+[fp('reload_empty',t) for t in (.5,.7,1.0,1.3,1.6,2.12)]+[fp('inspect',t) for t in (1.0,1.7,3.3)]; b+=[b[0]]*(-len(b)%4)
    Image.fromarray(np.concatenate([np.concatenate(b[i:i+4],1) for i in range(0,len(b),4)],0)).save('/tmp/n2.png')
