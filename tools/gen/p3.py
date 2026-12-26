"""3인칭 playerAnimator 포즈: 총 위치를 먼저 정하고, 두 손을 IK 로 총에 붙인 뒤, 총 쪽 오차는 right_item 으로 0 으로 만든다."""
import json, math, model
from sim import *; from PIL import Image
g=Geo('out_geo.json',np.array(Image.open('out_tex.png'))); SCL=.6
GR=(0,10.9,20.6); HD=(0,13.6,5.0)         # 뒤 그립 / 캐리 핸들 (지오)
code=lambda p:np.array([p[0],24-p[1],p[2]])/16
def Gd(grip,rot=(0,0,0)):                 # 총 자세: grip=모델공간 px, rot=도 (x,y,z)
    return T(*[v/16 for v in grip])@eul(rot)@S(SCL)@T(*(-code(GR)))
def basis(y,z):
    y=y/np.linalg.norm(y); z=z-(z@y)*y; z/=np.linalg.norm(z); return np.stack([np.cross(y,z),y,z],1)
def limb(S0,tgt,L,off,front,maxshift):
    d=tgt-S0; D=np.linalg.norm(d); R=math.hypot(L,off); sh=np.zeros(3)
    if D>R: s=min(D-R,maxshift); sh=d/D*s
    elif D<R: s=min(R-D,maxshift*.8); sh=-d/D*s
    S1=S0+sh; d=tgt-S1; a=np.array([off,L,0.0]); B=basis(d,front); A=basis(a,np.array([0,0,1.0])); return B@A.T,S1
DEF={n:np.array(PARTS[n][0],float) for n in PARTS}
def out(n,Rm,S1,near=None):
    m=np.eye(4);m[:3,:3]=Rm;e=eul_inv(m)
    if near is not None:
        c=[]
        for a in (e,[e[0]+180,180-e[1],e[2]+180]): a=[a[i]+360*round((near[i]-a[i])/360) for i in range(3)]; c.append((sum((a[i]-near[i])**2 for i in range(3)),a))
        e=min(c)[1]
    o=S1-DEF[n]; return dict(rotation=[round(float(v),3) for v in e],position=[round(float(o[0]),3),round(float(-o[1]),3),round(float(o[2]),3)])
G3=None
def upper(torso=(0,58,0),tpos=(0,0,0),grip=(-6.2,10.6,1.2),grot=(0,0,0),head=(0,0,0),lh=None,near=None):
    p={}; Rt=eul(torso)[:3,:3]; tp=np.array(tpos,float); p['torso']=dict(rotation=list(torso),position=[tp[0],-tp[1],tp[2]]); p['head']=dict(rotation=list(head),position=[round(tp[0],3),round(-tp[1],3),round(tp[2],3)])
    M=Gd(grip,grot); pt=lambda q:(M@np.append(code(q),1))[:3]*16; fr=Rt@np.array([0,0,1.0]); near=near or {}
    tr=pt(GR); tl=pt(HD) if lh is None else (pt(lh[1]) if lh[0]=='gun' else np.array(lh[1],float))
    Rr,Sr=limb(Rt@np.array([-5,2,0.])+tp,tr,9.0,-1.0,fr*.4+np.array([0,0,1.]),2.2); Rl,Sl=limb(Rt@np.array([5,2,0.])+tp,tl,9.0,1.0,fr*.4+np.array([-.3,0,1.]),4.8)
    p['right_arm']=out('right_arm',Rr,Sr,near.get('right_arm')); p['left_arm']=out('left_arm',Rl,Sl,near.get('left_arm'))
    q=dict(p); q['right_arm']={k:list(v) for k,v in p['right_arm'].items()}; pre=item_pre(q)     # right_item 없는 상태
    if G3 is not None:
        X=np.linalg.inv(pre)@M@np.linalg.inv(G3); e=eul_inv(X); n0=near.get('right_item',(0,0,0)); e=[e[i]+360*round((n0[i]-e[i])/360) for i in range(3)]; p['right_item']=dict(rotation=[round(float(v),3) for v in e],position=[round(float(X[0,3]*16),3),round(float(-X[1,3]*16),3),round(float(X[2,3]*16),3)])
    err=np.linalg.norm((part_m('left_arm',p)@np.array([1/16,9/16,0,1]))[:3]*16-tl); return p,M,err
def lower(rf,lf,torso=(0,58,0),hy=0,near=None):
    p={};Rt=eul((0,torso[1]*.8,0))[:3,:3]; near=near or {}
    for n,sx,f in (('right_leg',-1.9,rf),('left_leg',1.9,lf)):
        H=Rt@np.array([sx,0,0.])+np.array([0,12+hy,.1]); d=np.array(f,float)-H; H2=H+d*(1-12/np.linalg.norm(d)) if np.linalg.norm(d)>12 else H; d=np.array(f,float)-H2
        yaw=math.radians(torso[1]*(.75 if sx<0 else .25)); fr=np.array([math.sin(yaw),0,math.cos(yaw)]); p[n]=out(n,basis(d,fr),H2,near.get(n))
    return p
# hold 자세로 thirdperson_hand 를 역산
HOLD=dict(torso=(-4,58,-2),grip=(-6.2,10.8,1.0),grot=(-2,0,0))
p0,M0,_=upper(**HOLD); pre=item_pre(p0); Cst=T(-.5,-.5,-.5)@T(.5,2,.5)@S(-1,-1,1)@T(0,1.5,0); tail=T(0,-1.5,0)@T(0,1.5,0)@S(SCL)@T(0,-1.5,0)
N=np.linalg.inv(Cst)@np.linalg.inv(pre)@M0@np.linalg.inv(tail); Rn=np.eye(4);Rn[:3,:3]=N[:3,:3].T; HR=[round(v,3) for v in eul_inv(Rn)]; pv=-N[:3,:3].T@N[:3,3]*16/SCL; HP=[round(float(pv[0]),3),round(float(-pv[1]),3),round(float(pv[2]),3)]
g.b['thirdperson_hand']['pivot']=HP;g.b['thirdperson_hand']['rotation']=HR; g.pos['thirdperson_hand']=(HP[0],-HP[1],HP[2]); G3=gun3(g,SCL)
assert np.abs(pre@G3-M0).max()<1e-3
AN={}
def build(name,L,f,loop=None,step=2,parts=None,dense=False):
    n=int(round(L*20)); near={}; tr={}; worst=0
    ticks=list(range(0,n+1,step)); 
    if ticks[-1]!=n: ticks.append(n)
    for tk in ticks:
        r=f(tk/20,tk/n); p=r[0] if isinstance(r,tuple) else r
        if isinstance(r,tuple): worst=max(worst,r[2])
        near={k:v['rotation'] for k,v in p.items()}
        for b,c in p.items():
            for ch,v in c.items(): tr.setdefault(b,{}).setdefault(ch,{})[tk]=v
        build.near=near
    bones={b:{ch:({f'{tk/20:.2f}':{'vector':[round(float(x),3) for x in v],'easing':'linear'} for tk,v in d.items()} if max(np.ptp(np.array(list(d.values())),0))>.01 else [round(float(x),3) for x in d[0]]) for ch,d in c.items()} for b,c in tr.items()}
    a={}; 
    if loop: a['loop']=True
    a['animation_length']=L; a['bones']=bones; AN[name]=a; print(f'{name:18s} {L:4.2f}s keys {len(ticks):3d} 왼손 오차 {worst:.2f}px')
near=lambda:getattr(build,'near',{})
s=lambda u,k=1,ph=0:math.sin(2*math.pi*(u*k+ph))
def A3(a,b): return tuple(x+y for x,y in zip(a,b))
def H(dt=(0,0,0),dp=(0,0,0),dg=(0,0,0),dr=(0,0,0),hd=(0,0,0),base=HOLD,lh=None): return upper(A3(base['torso'],dt),dp,A3(base['grip'],dg),A3(base['grot'],dr),hd,lh,near())
AIM=dict(torso=(-2,64,-3),grip=(-5.6,9.0,.4),grot=(-1,0,0)); RUN=dict(torso=(9,46,0),grip=(-6.6,11.2,.4),grot=(9,-6,4))
build('hold_upper',2.0,lambda t,u:H((.8*s(u),.6*s(u,1,.1),0),(0,.18*s(u),0),(0,.28*s(u,1,-.05),0),(.6*s(u,1,.2),0,0),(1.2*s(u),2,0)),True,4)
build('walk_upper',1.0,lambda t,u:H((1.5*s(u,2),4*s(u),1.2*s(u)),(.2*s(u),.45*abs(s(u))-.2,0),(.35*s(u),.5*abs(s(u,1,-.05))-.2,.35*s(u)),(1.6*s(u,2,.1),1.2*s(u),1.5*s(u)),(1*s(u,2),-1*s(u),0)),True,2)
build('run_upper',.7,lambda t,u:H((2*s(u,2),6*s(u),2.5*s(u)),(.3*s(u),.8*abs(s(u))-.4,0),(.6*s(u),.9*abs(s(u,1,-.06))-.4,.6*s(u)),(2.5*s(u,2,.1),2*s(u),3*s(u)),(-6+1.5*s(u,2),-2*s(u),0),RUN),True,1)
build('aim_upper',2.0,lambda t,u:H((.4*s(u),.3*s(u),0),(0,.08*s(u),0),(0,.12*s(u),0),(.3*s(u,1,.2),0,0),(4,10,-6),AIM),True,4)
CR=dict(torso=(12,54,-2),grip=(-6.2,10.9,-1.2),grot=(-1,0,0))
build('crouch_walk_upper',1.2,lambda t,u:H((1*s(u,2),3*s(u),1*s(u)),(.15*s(u),.3*abs(s(u)),0),(.3*s(u),.35*abs(s(u)),.25*s(u)),(1*s(u,2,.1),1*s(u),1*s(u)),(-8,0,0),CR),True,2)
FT=lambda t:[(0,0,0),(1,.6,1),(.45,-.5,-.6),(0,0,0)][min(3,int(round(t*20)))]
build('normal_fire_upper',.15,lambda t,u:H((-1.6*FT(t)[0],-1.4*FT(t)[0],.6*FT(t)[1]),(0,0,.25*FT(t)[0]),(.12*FT(t)[2],.1*FT(t)[1],.85*FT(t)[0]),(1.4*FT(t)[0],.6*FT(t)[1],.8*FT(t)[2]),(.8*FT(t)[0],2,0)),None,1)
build('aim_fire_upper',.15,lambda t,u:H((-1.1*FT(t)[0],-1*FT(t)[0],.4*FT(t)[1]),(0,0,.18*FT(t)[0]),(.08*FT(t)[2],.06*FT(t)[1],.55*FT(t)[0]),(.8*FT(t)[0],.4*FT(t)[1],.5*FT(t)[2]),(4+.5*FT(t)[0],10,-6),AIM),None,1)
sm=lambda x:(lambda v:v*v*(3-2*v))(max(0,min(1,x)))
def kf(ks,t):
    for (a,p),(b,q) in zip(ks,ks[1:]):
        if t<=b: u=sm((t-a)/(b-a)); return tuple(x+(y-x)*u for x,y in zip(p,q))
    return ks[-1][1]
def rel(t,u):
    dr=kf([(0,(0,0,0)),(.6,(-10,-6,16)),(2.3,(-11,-6,17)),(2.42,(-7,-5,13)),(2.8,(-9,-6,15)),(3.6,(1.5,0,-2)),(4.2,(0,0,0))],t); dg=kf([(0,(0,0,0)),(.6,(.6,-.8,.5)),(2.3,(.6,-.7,.5)),(2.42,(.5,-1.3,.3)),(2.8,(.6,-.8,.5)),(3.6,(0,.3,0)),(4.2,(0,0,0))],t)
    dt=kf([(0,(0,0,0)),(.6,(4,12,4)),(1.5,(9,22,6)),(2.0,(8,20,6)),(2.42,(4,12,3)),(2.9,(4,12,3)),(3.6,(-1,-1,0)),(4.2,(0,0,0))],t)
    P,M,_=upper(A3(HOLD['torso'],dt),(0,0,0),A3(HOLD['grip'],dg),A3(HOLD['grot'],dr),near=near()); w=lambda q:(M@np.append(code(q),1))[:3]*16
    a,b=w(HD),w((-6,2.6,4.6)); hip=np.array([2.5,13.5,-4.5]); m=(a+b)/2+np.array([3,-3,-2.5])
    L=kf([(0,tuple(a)),(.35,tuple(m)),(.75,tuple(b)),(1.05,tuple(b)),(1.5,tuple(hip)),(1.75,tuple(hip)),(2.35,tuple(b)),(2.6,tuple(b)),(2.68,tuple(b+np.array([0,-1.6,-.5]))),(2.78,tuple(b)),(2.95,tuple(b)),(3.3,tuple(m)),(3.6,tuple(a)),(4.2,tuple(a))],t)
    hd=kf([(0,(0,2,0)),(.6,(14,-10,4)),(1.5,(18,8,0)),(2.4,(14,-10,4)),(3.0,(8,-6,2)),(3.7,(0,2,0)),(4.2,(0,2,0))],t); return H(dt,(0,0,0),dg,dr,hd,lh=('w',L))
build('reload_upper',4.2,rel,None,2)
def mel(t,u):
    f=kf([(0,(0,)),(.1,(-.45,)),(.22,(1,)),(.34,(.75,)),(.6,(0,))],t)[0]; return H((3*f,-20*f,0),(0,0,-.5*f),(1.0*f,-2.2*f,-5.5*f),(-6*f,4*f,-4*f),(0,2-6*f,0))
build('melee_upper',.6,mel,None,1)
foot=lambda x,z,l=0:(x,24-l,z)
build('hold_lower',2.0,lambda t,u:lower(foot(-4.4,4.0),foot(2.0,-4.2)),True,40)
def gait(amp,lift,x,off=0,hy=0,ty=58):
    def f(t,u):
        a,b=s(u),s(u,1,.25); return lower(foot(-x,1.2+amp*a,max(0,b)*lift),foot(x*.55,-1.2-amp*a,max(0,-b)*lift),(0,ty,0),hy,near())
    return f
build('walk_lower',1.0,gait(4.6,2.2,3.2),True,2); build('run_lower',.7,gait(7.2,4.2,2.8,ty=44),True,1)
build('crouch_lower',2.0,lambda t,u:lower((-5.4,24,5.6),(2.6,24,-6.6),hy=0),True,40); build('crouch_walk_lower',1.2,gait(3.4,1.6,4.0),True,2)
AN['ride_lower']=dict(loop=True,animation_length=1.0,bones={'right_leg':dict(rotation=[-81,18,4.5],position=[0,0,0]),'left_leg':dict(rotation=[-81,-18,-4.5],position=[0,0,0])})
AN['empty']=dict(loop=True,bones={'body':{'rotation':[0,0,0]}})
json.dump({'format_version':'1.8.0','animations':AN},open('out_player.json','w')); json.dump(dict(pivot=HP,rotation=HR),open('out_hand.json','w')); print('thirdperson_hand',HP,HR)
def at(names,t):
    p={}
    for n in names:
        for b,c in AN[n]['bones'].items():
            for ch,v in c.items():
                if isinstance(v,dict):
                    ks=sorted((float(k),x['vector']) for k,x in v.items()); tt=t%AN[n]['animation_length'] if AN[n].get('loop') else min(t,AN[n]['animation_length'])
                    for (a,x),(b2,y) in zip(ks,ks[1:]):
                        if tt<=b2: w=(tt-a)/(b2-a); v=[i+(j-i)*w for i,j in zip(x,y)];break
                    else: v=ks[-1][1]
                p.setdefault(b,{})[ch]=v
    return p
HIDE={f'mag_extended_{k}':{'scale':(0,0,0)} for k in (1,2,3)}
def shot3(pose,eye=(2.4,1.5,-2.2),W=300,H=330,fov=42,at_=(0.1,.95,-.25),gp=HIDE,ss=2):
    it,l=look(tp_items(g,pose,SCL,gp),eye,at_); return render(it,W,H,fov,lambda W,H:np.linspace(0,1,H)[:,None,None]*np.array([-50,-52,-54])+np.array([160,166,174])+np.zeros((H,W,3)),l,ss=ss)[0]
if __name__=='__main__':
    V=[(2.2,1.5,-2.3),(-2.6,1.5,-1.4),(1.6,1.7,2.6)]
    rows=[]
    for nm,t in ((('hold_upper','hold_lower'),0),(('aim_upper','hold_lower'),0),(('run_upper','run_lower'),.15)): rows.append(np.concatenate([shot3(at(nm,t),v) for v in V],1))
    a=np.concatenate(rows,1); b=np.concatenate([shot3(at(('reload_upper','hold_lower'),t),(-1.2,1.6,-2.8)) for t in (.5,.9,1.6,2.4)]+[shot3(at(('walk_upper','walk_lower'),t)) for t in (.0,.25)]+[shot3(at(('crouch_walk_upper','crouch_walk_lower'),.2)),shot3(at(('hold_upper','crouch_lower'),.2)),shot3(at(('melee_upper','hold_lower'),.22))],1)
    Image.fromarray(np.concatenate([a,b],0)).save('/tmp/p3.png')
