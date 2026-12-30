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
MAT=dict(bone=(214,218,223),shell=(38,41,46),frame=(19,21,24),polymer=(27,29,33),steel=(84,92,100),glow=(255,38,26),dim=(150,14,16),hot=(255,150,120))
# ---- 뼈대
bone('views',None,(0,0,0)); bone('idle_view','views',(4.6,17.4,9.5),[2,-1.5,0]); bone('iron_view','views',(0,15.17,12))
bone('refit_view','views',(24,11,-1),[0,89.9,0]); bone('refit_extended_mag_view','views',(12,3.5,-2),[0,90,0]); bone('refit_scope_view','views',(8.1,16.5,-4),[0,120,0])
bone('positioning',None,(0,0,-8)); bone('thirdperson_hand','positioning',(0,8.6,4.2)); bone('ground','positioning',(0,2,0)); bone('fixed','positioning',(.95,9.5,-1),[0,90,0])
bone('camera',None,(4.6,17.4,9.5)); bone('root',None,(0,9,4)); bone('gun','root',(0,9,4)); bone('constraint','gun',(0,15.3,2))
bone('muzzle_flash','gun',(0,11.6,-19.4)); bone('muzzle_pos','gun',(0,11.6,-19)); bone('shell','gun',(-1.6,11.8,-1.0)); bone('scope_pos','gun',(0,14.05,-.6))
Q=bone('body','gun',(0,9,4))
# 위 몸통: 검은 뼈대에 흰 장갑판
box(Q,(-1.45,10.3,-8.6),(1.45,13.2,7.4),'shell'); box(Q,(-1.15,13.1,-8),(1.15,13.55,6.6),'frame')
for i in range(9): box(Q,(-.95,13.5,-7.6+1.5*i),(.95,14.05,-6.7+1.5*i),'frame')
for s in (1,-1):
    box(Q,(s*1.4,10.55,.9),(s*1.85,13.0,7.0),'bone'); box(Q,(s*1.4,11.5,-3.4),(s*1.85,13.0,.55),'bone'); box(Q,(s*1.4,10.55,-3.4),(s*1.75,11.15,.2),'shell')
    box(Q,(s*1.4,10.6,-6.1),(s*1.85,12.2,-3.8),'bone'); box(Q,(s*1.4,12.5,-5.6),(s*1.8,13.0,-3.8),'bone'); box(Q,(s*1.4,11.7,-7.9),(s*1.8,12.9,-6.6),'bone')
    box(Q,(s*1.8,11.2,2.3),(s*1.98,12.4,4.4),'frame')
box(Q,(-1.9,11.15,-3.2),(-1.45,11.5,.3),'frame')
box(Q,(-1.5,7.7,7.0),(1.5,13.2,7.7),'frame')
# 아래 몸통
box(Q,(-1.25,7.6,-5.4),(1.25,9.95,6.4),'frame'); box(Q,(-1.4,7.9,1.0),(1.4,9.6,5.8),'polymer'); box(Q,(-1.45,7.2,-4.4),(1.45,9.4,-.2),'shell')
box(Q,(-1.05,8.6,-9.6),(1.05,10.0,-5.4),'polymer'); box(Q,(-1.15,7.5,-9.4),(1.15,8.7,-8.5),'frame'); box(Q,(-1.0,8.0,-8.5),(1.0,8.7,-5.4),'frame')
for i in range(3): box(Q,(-1.2,8.75,-8.1+1.0*i),(1.2,9.6,-7.6+1.0*i),'frame')
# 손잡이와 방아쇠
gr=(16,0,0); gp=(0,8,4.4)
box(Q,(-.95,2.6,3.0),(.95,8.2,5.9),'polymer',gr,gp); box(Q,(-1.05,3.4,3.3),(1.05,4.2,5.95),'frame',gr,gp); box(Q,(-1.05,5.0,3.3),(1.05,5.8,5.95),'frame',gr,gp); box(Q,(-1.1,2.2,2.8),(1.1,2.8,6.1),'shell',gr,gp)
box(Q,(-.45,5.2,-.4),(.45,5.6,3.0),'frame'); box(Q,(-.45,5.4,-.8),(.45,7.8,-.35),'frame'); bone('trigger',Q,(0,7.7,1.7)); box('trigger',(-.25,5.9,1.3),(.25,7.8,1.8),'steel')
# 개머리판
for y0,y1 in ((11.9,12.7),(9.2,9.9)): box(Q,(-.6,y0,6.9),(.6,y1,12.6),'frame')
box(Q,(-1.0,7.6,12.4),(1.0,13.1,13.4),'shell'); box(Q,(-1.2,7.2,13.3),(1.2,13.4,14.1),'polymer'); box(Q,(-.8,10.1,9.6),(.8,11.7,12.5),'bone'); box(Q,(-.4,9.8,10.4),(.4,12.0,11.2),'frame')
# 가늠자
S=bone('sight',Q,(0,14,0))
for s in (1,-1): box(S,(s*.72,13.9,4.6),(s*1.0,14.95,5.2),'frame')
box(S,(-1.0,13.8,4.4),(1.0,14.3,5.6),'frame'); box(S,(-.3,13.8,-7.6),(.3,14.4,-6.9),'frame'); box(S,(-.12,14.3,-7.4),(.12,15.05,-7.1),'frame')
bone('sight_illuminated',S,(0,15,0)); box('sight_illuminated',(-.14,15.0,-7.42),(.14,15.3,-7.08),'glow')
for s in (1,-1): box('sight_illuminated',(s*.79,14.75,5.18),(s*.93,14.88,5.23),'glow')
# 이음새로 새는 붉은 빛
G=bone('seam_illuminated',Q,(0,10,0))
box(G,(-1.4,9.95,-8.4),(1.4,10.3,7.2),'dim')
for s in (1,-1):
    box(G,(s*1.4,9.98,-5.2),(s*1.47,10.27,6.8),'glow'); box(G,(s*1.42,11.2,-3.3),(s*1.5,11.45,.8),'glow'); box(G,(s*1.42,10.6,.55),(s*1.5,12.9,.9),'glow')
    box(G,(s*1.42,10.6,-3.8),(s*1.5,12.9,-3.4),'glow'); box(G,(s*1.42,12.2,-6.0),(s*1.5,12.5,-3.8),'dim'); box(G,(s*1.42,11.3,-6.6),(s*1.5,12.9,-6.1),'glow'); box(G,(s*1.42,10.6,-8.4),(s*1.5,11.6,-7.0),'dim')
E_=bone('eye_illuminated',Q,(0,11.8,3.35))
for s in (1,-1): box(E_,(s*1.95,11.55,2.75),(s*2.05,12.05,3.95),'glow'); box(E_,(s*1.97,11.7,3.1),(s*2.09,11.9,3.6),'hot')
# 총열: 붉은 심지와 떠 있는 조각
C=bone('core_illuminated',Q,(0,11.6,-13)); box(C,(-.42,11.18,-18.6),(.42,12.02,-8.4),'glow'); box(C,(-.2,11.4,-18.8),(.2,11.8,-8.4),'hot'); box(C,(-.8,10.8,-9.4),(.8,12.4,-8.5),'dim')
SH=bone('shards',Q,(0,11.6,-13)); rnd=random.Random(5); DIR={}
def shard(i,cx,cy,cz,cubes):
    n=bone(f'shard_{i}',SH,(cx,cy,cz)); r=math.hypot(cx,cy-11.6) or 1; DIR[n]=(cx/r,(cy-11.6)/r,-.5 if cz<-14 else -.15)
    for (dx,dy,dz,w,h,d,m) in cubes: box(n,(cx+dx-w/2,cy+dy-h/2,cz+dz-d/2),(cx+dx+w/2,cy+dy+h/2,cz+dz+d/2),m)
shard(1,1.35,12.3,-10.3,[(0,0,0,.6,1.7,2.4,'bone'),(-.35,.55,.2,.5,.6,1.9,'shell')])
shard(2,-1.35,12.3,-10.6,[(0,0,0,.6,1.7,2.9,'bone'),(.35,.55,.1,.5,.6,2.2,'shell')])
shard(3,1.3,10.7,-10.8,[(0,0,0,.6,1.1,2.6,'shell'),(-.3,-.35,0,.6,.5,2.0,'frame')])
shard(4,-1.3,10.7,-10.4,[(0,0,0,.6,1.1,2.0,'shell'),(.3,-.35,0,.6,.5,1.6,'frame')])
shard(5,0,13.1,-11.2,[(0,0,0,1.6,.55,3.0,'shell'),(0,.35,.4,1.0,.35,1.2,'frame')])
shard(6,1.4,12.5,-13.6,[(0,0,0,.55,1.1,1.9,'bone')]); shard(7,-1.45,12.2,-14.2,[(0,0,0,.55,1.4,1.6,'bone')])
shard(8,1.35,10.6,-14.2,[(0,0,0,.55,.9,2.2,'frame')]); shard(9,-1.3,10.5,-13.4,[(0,0,0,.6,.9,1.7,'shell'),(.2,-.3,-.9,.4,.4,.5,'frame')])
shard(10,0,13.25,-14.6,[(0,0,0,1.1,.5,1.7,'bone')]); shard(11,0,10.0,-12.6,[(0,0,0,1.2,.5,2.8,'frame')])
shard(12,1.5,11.9,-16.6,[(0,0,0,.5,1.2,1.0,'shell')]); shard(13,-1.55,12.4,-16.9,[(0,0,0,.45,.6,1.1,'bone')]); shard(14,-1.4,10.9,-16.4,[(0,0,0,.5,.8,1.4,'frame')])
shard(15,.4,13.3,-17.2,[(0,0,0,.7,.45,.8,'shell')]); shard(16,.3,10.0,-16.2,[(0,0,0,.8,.45,1.3,'bone')])
shard(17,1.0,12.9,-18.6,[(0,0,0,.4,.4,.5,'bone')]); shard(18,-1.0,10.4,-18.5,[(0,0,0,.4,.4,.5,'shell')])
# 탄창: 붉은 칸 다섯이 든 조각들
M=bone('magazine',Q,(0,7.4,-2.3)); SEG=[]
for i in range(5):
    y=7.1-1.35*i; n=bone(f'mag_{i+1}',M,(0,y-.6,-2.3)); SEG.append(n)
    box(n,(-.95,y-1.2,-3.7),(.95,y,-.9),'shell'); box(n,(-1.05,y-1.25,-3.85),(1.05,y,-3.4),'frame'); box(n,(-1.05,y-1.25,-1.2),(1.05,y,-.75),'frame')
    g=bone(f'mag_{i+1}_illuminated',n,(0,y-.6,-2.3)); box(g,(-1.0,y-.95,-3.1),(1.0,y-.3,-1.5),'glow')
bone('mag_standard',M,(0,.4,-2.3)); box('mag_standard',(-1.1,.0,-3.9),(1.1,.4,-.7),'bone')
for k in (1,2,3):
    n=bone(f'mag_extended_{k}',M,(0,.3,-2.3)); g=bone(f'mag_extended_{k}_illuminated',n,(0,.3,-2.3))
    for j in range(k): box(n,(-.95,-.75-.85*j,-3.7),(.95,.0-.85*j,-.9),'shell'); box(g,(-1.0,-.55-.85*j,-3.0),(1.0,-.2-.85*j,-1.6),'glow')
    box(n,(-1.1,-1.1-.85*(k-1),-3.9),(1.1,-.7-.85*(k-1),-.7),'bone')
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
                f=1+(R.random()-.5)*(.05 if m=='bone' else .16)+(.06 if j==0 and h>2 else 0)-(.08 if j==h-1 and h>2 else 0)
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
A['static_idle']=dict(loop=True,animation_length=4.0,bones=idle)
def burst(k,ts,vs,spin=0): 
    out={}
    for n in SHN:
        d=DIR[n]; i=int(n[6:]); out[n]={'position':cr({t:tuple(c*v*k*(.7+.06*i) for c in d) for t,v in zip(ts,vs)}),'rotation':cr({t:(spin*v*((i%3)-1),spin*v*((i%2)*2-1),spin*v*.6) for t,v in zip(ts,vs)})}
    return out
A['shoot']=dict(animation_length=.3,bones={'root':{'position':cr({0:(0,0,0),.03:(.02,.06,.85),.08:(-.01,-.03,.3),.17:(0,0,-.05),.3:(0,0,0)}),'rotation':cr({0:(0,0,0),.03:(.75,-.2,.7),.08:(-.15,.12,-.5),.17:(.05,0,.15),.3:(0,0,0)})},
 'trigger':{'rotation':cr({0:(14,0,0),.1:(0,0,0),.3:(0,0,0)})},'core_illuminated':{'scale':lin({0:1,.03:(1.7,1.7,1.05),.12:1,.3:1})},'eye_illuminated':{'scale':lin({0:1,.03:(1.2,1.6,1.3),.15:1,.3:1})},
 'camera':{'rotation':cr({0:(0,0,0),.03:(-.2,.06,.3),.09:(.06,-.03,-.12),.2:(0,0,0),.3:(0,0,0)})},**burst(.85,(0,.035,.1,.2,.3),(0,1,.45,-.06,0),9)})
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
        b['core_illuminated']={'scale':lin({0:1,.1:(.15,.15,1),1.95:(.15,.15,1),2.12:(2.1,2.1,1.05),2.3:1,L:1})}; b.update(burst(1.0,(0,.12,.4,1.7,1.95,2.12,2.3,2.45,L),(0,-.12,-.35,-.35,-.6,2.4,.3,-.1,0),14)); sn['1.9']=SND('ignite')
    A[name]=dict(animation_length=L,bones=b,sound_effects=sn)
reload('reload_tactical',2.25,False); reload('reload_empty',2.75,True)
A['draw']=dict(animation_length=.65,bones={'root':{'position':cr({0:(1.5,-9,3),.2:(.5,-2.2,.8),.38:(0,.35,-.2),.5:(0,-.08,0),.65:(0,0,0)}),'rotation':cr({0:(-38,14,-18),.2:(-9,4,-5),.38:(2.4,-.8,1.2),.5:(-.4,.1,-.3),.65:(0,0,0)})},'righthand':RP,'lefthand':LP,
 'core_illuminated':{'scale':lin({0:(.05,.05,1),.3:(.05,.05,1),.42:(1.8,1.8,1.05),.6:1,.65:1})},**burst(1.0,(0,.2,.35,.45,.65),(5,3.2,.6,-.1,0),40)},sound_effects={'0.0':SND('draw')})
A['put_away']=dict(animation_length=.3,bones={'root':{'position':cr({0:(0,0,0),.12:(.3,-1.6,.4),.3:(1.5,-9,3)}),'rotation':cr({0:(0,0,0),.12:(-7,3,-4),.3:(-38,14,-18)})},'righthand':RP,'lefthand':LP,**burst(1.0,(0,.15,.3),(0,-.2,-.4))})
L=4.6
def inspect(name,empty):
    A[name]=dict(animation_length=L,bones={'root':{'rotation':cr({0:(0,0,0),.5:(-6,24,14),1.0:(-8,46,16),2.6:(-7,44,14),3.1:(-10,-14,-16),3.4:(-11,-18,-19),4.0:(-8,-15,-16),4.4:(.8,.6,1),L:(0,0,0)}),'position':cr({0:(0,0,0),.5:(1.5,1.4,-1.6),1.0:(6.5,3.6,-9),2.6:(6.4,3.5,-9),3.1:(.6,1.5,-1),4.0:(.4,1.5,-.8),4.4:(0,-.2,.1),L:(0,0,0)})},
     'righthand':RP,'lefthand':lefthand([(0,*LH),(.2,*LH),(.7,(5.5,3.5,2),(.4,-.7,.6)),(2.8,(5.5,3.5,2),(.4,-.7,.6)),(3.3,*LH),(L,*LH)],L),
     'shards':{'rotation':cr({0:(0,0,0),1.0:(0,0,0),1.7:(0,0,150),2.4:(0,0,360),2.55:(0,0,364),2.7:(0,0,360),L:(0,0,360)})},**burst(1.0,(0,.9,1.4,2.0,2.45,2.65,L),(0,0,1.7,1.7,-.25,0,0),25),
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
