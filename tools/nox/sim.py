"""TaCZ 렌더 체인을 그대로 옮긴 미리보기 (BedrockModel / FirstPersonRenderGunEvent / GunItemTransforms / playerAnimator)."""
import numpy as np, ctypes, json, math
L=ctypes.CDLL('./core.so'); fp=ctypes.POINTER(ctypes.c_float); ip=ctypes.POINTER(ctypes.c_int)
def _f(a): return a.ctypes.data_as(fp)
def T(x,y,z): m=np.eye(4); m[:3,3]=(x,y,z); return m
def S(x,y=None,z=None): return np.diag([x,x if y is None else y,x if z is None else z,1.0])
def rot(ax,r):
    c,s=math.cos(r),math.sin(r); m=np.eye(4)
    i,j={'x':(1,2),'y':(2,0),'z':(0,1)}[ax]; m[i,i]=m[j,j]=c; m[i,j]=-s; m[j,i]=s; return m
def R(ax,d): return rot(ax,math.radians(d))
def eul(r): return R('z',r[2])@R('y',r[1])@R('x',r[0])           # ZYX
def eul_inv(m):                                                   # -> deg x,y,z
    sy=max(-1,min(1,-m[2,0])); y=math.asin(sy)
    if abs(sy)<.99999: return [math.degrees(v) for v in (math.atan2(m[2,1],m[2,2]),y,math.atan2(m[1,0],m[0,0]))]
    return [math.degrees(math.atan2(-m[1,2],m[1,1])),math.degrees(y),0.0]
FACES=[('up',(5,4,0,1)),('down',(2,3,7,6)),('east',(0,4,7,3)),('north',(1,0,3,2)),('west',(5,1,2,6)),('south',(4,5,6,7))]
class Geo:
    def __init__(s,path_or_dict,tex):
        g=path_or_dict if isinstance(path_or_dict,dict) else json.load(open(path_or_dict)); g=g['minecraft:geometry'][0]
        s.tex=tex; s.tw=g['description']['texture_width']; s.th=g['description']['texture_height']
        s.b={b['name']:b for b in g['bones']}; s.order=[b['name'] for b in g['bones']]; s.quads={}
        s.pos={};s.kids={n:[] for n in s.order}
        for n,b in s.b.items():
            p=b['pivot']; par=b.get('parent')
            if par: q=s.b[par]['pivot']; s.pos[n]=(p[0]-q[0],q[1]-p[1],p[2]-q[2]); s.kids[par].append(n)
            else: s.pos[n]=(p[0],24-p[1],p[2])
            V=[];UV=[]
            for c in b.get('cubes',[]):
                o,z=c['origin'],c['size'];i=c.get('inflate',0) or 0
                if c.get('rotation'):
                    cp=c['pivot']; x,y,zz=o[0]-cp[0],cp[1]-o[1]-z[1],o[2]-cp[2]; M=T(cp[0]-p[0],p[1]-cp[1],cp[2]-p[2])@eul(c['rotation'])
                else: x,y,zz=o[0]-p[0],p[1]-o[1]-z[1],o[2]-p[2]; M=np.eye(4)
                a=np.array([x-i,y-i,zz-i]);e=np.array([x+z[0]+i,y+z[1]+i,zz+z[2]+i])
                v=np.array([[a[0],a[1],a[2]],[e[0],a[1],a[2]],[e[0],e[1],a[2]],[a[0],e[1],a[2]],[a[0],a[1],e[2]],[e[0],a[1],e[2]],[e[0],e[1],e[2]],[a[0],e[1],e[2]]])
                v=(M[:3,:3]@v.T).T+M[:3,3]
                uv=c['uv']
                if isinstance(uv,list):
                    w,h,d=[int(k) for k in z];u0,v0=uv
                    uv={'up':dict(uv=[u0+d,v0],uv_size=[w,d]),'down':dict(uv=[u0+d+w,v0+d],uv_size=[w,-d]),'east':dict(uv=[u0,v0+d],uv_size=[d,h]),'north':dict(uv=[u0+d,v0+d],uv_size=[w,h]),'west':dict(uv=[u0+d+w,v0+d],uv_size=[d,h]),'south':dict(uv=[u0+d+w+d,v0+d],uv_size=[w,h])}
                for k,ix in FACES:
                    if k not in uv: continue
                    u1,v1=uv[k]['uv'];u2=u1+uv[k]['uv_size'][0];v2=v1+uv[k]['uv_size'][1]
                    V.append(v[list(ix)]);UV.append([[u2,v1],[u1,v1],[u1,v2],[u2,v2]])
            if V: s.quads[n]=(np.array(V)/16.0,np.array(UV,float)*np.array([tex.shape[1]/s.tw,tex.shape[0]/s.th]))
    def path(s,n):
        p=[]
        while n: p.append(n); n=s.b[n].get('parent')
        return p[::-1]
    def local(s,n,pose):
        q=pose.get(n,{}); o=q.get('position',(0,0,0)); m=T(o[0]/16,-o[1]/16,o[2]/16)@T(*[k/16 for k in s.pos[n]])@eul(s.b[n].get('rotation',(0,0,0)))
        m=m@eul(q.get('rotation',(0,0,0))); sc=q.get('scale',(1,1,1)); sc=(sc,)*3 if np.isscalar(sc) else sc
        return m@S(*sc)
    def world(s,n,pose):
        m=np.eye(4)
        for k in s.path(n): m=m@s.local(k,pose)
        return m
    def view_inv(s,n):
        m=np.eye(4)
        for k in s.path(n)[::-1]:
            r=s.b[k].get('rotation',(0,0,0)); m=m@R('x',-r[0])@R('y',-r[1])@R('z',-r[2]); p=s.pos[k]
            m=m@(T(-p[0]/16,-p[1]/16,-p[2]/16) if s.b[k].get('parent') else T(-p[0]/16,1.5-p[1]/16,-p[2]/16))
        return m
    def emit(s,M,pose,out,hide=()):
        def rec(n,m,ill):
            if n in hide or n in ('righthand_pos','lefthand_pos'): return
            m=m@s.local(n,pose); ill=ill or n.endswith('_illuminated')
            if n in s.quads: out.append((s.tex,)+xf(s.quads[n],m,ill))
            for k in s.kids[n]: rec(k,m,ill)
        for n in s.order:
            if not s.b[n].get('parent'): rec(n,M,False)
L0=np.array([.2,1,-.7]);L0/=np.linalg.norm(L0);L1=np.array([-.2,1,.7]);L1/=np.linalg.norm(L1)
def xf(q,m,ill):
    V,UV=q; P=np.einsum('ij,nkj->nki',m[:3,:3],V)+m[:3,3]
    N=np.cross(P[:,1]-P[:,0],P[:,2]-P[:,0]); N/=np.maximum(np.linalg.norm(N,axis=1,keepdims=True),1e-9)
    return P,UV,N,ill
def render(items,W,H,fov,bg,lights=None,ss=2,world_to_view=None,bright=1.0,sgn=1):
    W2,H2=W*ss,H*ss; zb=np.zeros((H2,W2),np.float32); col=np.zeros((H2,W2,3),np.float32); f=H2/2/math.tan(math.radians(fov)/2)
    l0,l1=lights or (L0,L1); texs=[];tid={};TT=[];TI=[]
    for tex,P,UV,N,ill in items:
        if id(tex) not in tid: tid[id(tex)]=len(texs);texs.append(tex)
        # 면이 보이는 쪽 법선으로 (엔티티 셰이더는 컬링 없음)
        if ill: sh=np.full((len(P),3),1.0)
        else:
            c=P.mean(1); N=np.where((np.einsum('ij,ij->i',N,c)>0)[:,None],-N,N)
            d=np.minimum(1,.6*(np.maximum(0,N@l0)+np.maximum(0,N@l1))+.4)*bright; sh=np.repeat(d[:,None],3,1)
        for a,b,c in ((0,1,2),(0,2,3)):
            TT.append(np.concatenate([P[:,[a,b,c]].reshape(len(P),9),UV[:,[a,b,c]].reshape(len(P),6),sh],1)); TI.append(np.full(len(P),tid[id(tex)],np.int32))
    TT=np.ascontiguousarray(np.concatenate(TT),np.float32);TI=np.concatenate(TI)
    ptr=(ctypes.c_void_p*len(texs))(*[t.ctypes.data for t in texs]);tw=np.array([t.shape[1] for t in texs],np.int32);th=np.array([t.shape[0] for t in texs],np.int32)
    L.raster(W2,H2,_f(zb),_f(col),len(TT),_f(TT),TI.ctypes.data_as(ip),ptr,tw.ctypes.data_as(ip),th.ctypes.data_as(ip),ctypes.c_float(f))
    m=(zb>0)[...,None]; B=np.empty((H2,W2,3),np.float32); B[:]=bg if not callable(bg) else bg(W2,H2)
    im=np.where(m,col,B); a=m.astype(np.float32)
    im=im.reshape(H,ss,W,ss,3).mean((1,3)); a=a.reshape(H,ss,W,ss,1).mean((1,3)); return np.clip(im,0,255).astype(np.uint8),(a*255).astype(np.uint8)
def solid(c): t=np.zeros((1,1,4),np.uint8); t[0,0]=(*c,255); return t
def boxq(o,z):   # java ModelPart box (px, y down)
    a=np.array(o,float);e=a+z; v=np.array([[a[0],a[1],a[2]],[e[0],a[1],a[2]],[e[0],e[1],a[2]],[a[0],e[1],a[2]],[a[0],a[1],e[2]],[e[0],a[1],e[2]],[e[0],e[1],e[2]],[a[0],e[1],e[2]]])
    return np.array([v[list(ix)] for _,ix in FACES])/16,np.zeros((6,4,2))
SKIN,SHIRT,PANTS,HAIR=solid((196,152,122)),solid((58,92,120)),solid((52,56,84)),solid((60,42,30))
def fp_items(g,pose,view='idle_view',ads=0,arms=True,hide=(),fov=60):
    M=g.view_inv(view)
    if ads: B=g.view_inv('iron_view'); M=lerpm(M,B,ads)
    P=T(0,1.5,0)@R('z',180)@T(0,1.5,0)@M@T(0,-1.5,0)
    out=[];g.emit(P,pose,out,hide)
    if arms:
        for n,px,bx in (('righthand_pos',-5,-3),('lefthand_pos',5,-1)):
            if n in g.b:
                m=P@g.world(n,pose)@R('z',180)@T(px/16,2/16,0)
                out.append((SHIRT,)+xf(boxq((bx,-2,-2),(4,7,4)),m,False)); out.append((SKIN,)+xf(boxq((bx,5,-2),(4,5,4)),m,False))
    return out,P
def lerpm(a,b,t):
    from scipy.spatial.transform import Rotation as Ro,Slerp
    m=np.eye(4); m[:3,3]=a[:3,3]*(1-t)+b[:3,3]*t; m[:3,:3]=Slerp([0,1],Ro.from_matrix([a[:3,:3],b[:3,:3]]))([t]).as_matrix()[0]; return m
# ---- 3인칭
PARTS={'head':((0,0,0),[((-4,-8,-4),(8,8,8),SKIN),((-4.25,-8.25,-4.1),(8.5,3,8.4),HAIR)]),'torso':((0,0,0),[((-4,0,-2),(8,12,4),SHIRT)]),
 'right_arm':((-5,2,0),[((-3,-2,-2),(4,7,4),SHIRT),((-3,5,-2),(4,5,4),SKIN)]),'left_arm':((5,2,0),[((-1,-2,-2),(4,7,4),SHIRT),((-1,5,-2),(4,5,4),SKIN)]),
 'right_leg':((-1.9,12,.1),[((-2,0,-2),(4,12,4),PANTS)]),'left_leg':((1.9,12,.1),[((-2,0,-2),(4,12,4),PANTS)])}
def part_m(n,pose):
    d=PARTS[n][0]; q=pose.get(n,{}); o=q.get('position',(0,0,0)); return T((d[0]+o[0])/16,(d[1]-o[1])/16,(d[2]+o[2])/16)@eul(q.get('rotation',(0,0,0)))
def item_pre(pose):      # ItemInHandLayer + HeldItemMixin
    m=part_m('right_arm',pose)@R('x',-90)@R('y',180)@T(1/16,.125,-.625); q=pose.get('right_item',{}); o=q.get('position',(0,0,0))
    return m@T(o[0]/16,-o[1]/16,o[2]/16)@eul(q.get('rotation',(0,0,0)))
def gun3(g,sc=.6):
    m=T(-.5,-.5,-.5)@T(.5,2,.5)@S(-1,-1,1)@T(0,1.5,0)
    for k in g.path('thirdperson_hand')[::-1]:
        r=g.b[k].get('rotation',(0,0,0)); p=g.pos[k]; m=m@R('x',-r[0])@R('y',-r[1])@R('z',-r[2])
        m=m@(T(*[-v*sc/16 for v in p]) if g.b[k].get('parent') else T(-p[0]*sc/16,(1.5-p[1]/16)*sc,-p[2]*sc/16))
    return m@T(0,-1.5,0)@T(0,1.5,0)@S(sc)@T(0,-1.5,0)
def tp_items(g,pose,sc=.6,gp={}):
    # 모델 공간: LivingEntityRenderer 의 scale(-1,-1,1), translate(0,-1.501,0), 플레이어 0.9375
    B=S(-1,-1,1)@S(.9375)@T(0,-1.501,0); out=[]
    for n,(d,bx) in PARTS.items():
        m=B@part_m(n,pose)
        for o,z,t in bx: out.append((t,)+xf(boxq(o,z),m,False))
    g.emit(B@item_pre(pose)@gun3(g,sc),gp,out); return out
def look(items,eye,at):
    eye,at=np.array(eye,float),np.array(at,float); f=at-eye;f/=np.linalg.norm(f); r=np.cross(f,(0,1,0));r/=np.linalg.norm(r);u=np.cross(r,f); V=np.stack([r,u,-f])
    return [(t,(P-eye)@V.T,UV,N@V.T,i) for t,P,UV,N,i in items],(V@L0,V@L1)
