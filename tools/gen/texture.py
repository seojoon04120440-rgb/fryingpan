import numpy as np, ctypes, json, math
from PIL import Image
import model; from model import B
from sim import *
FN=[f for f,_ in FACES]; DENS={'shell':8,'screen':14,'gunmetal':5,'polymer':5}; D0=5
def rnd(v): return round(float(v),4)
def geo(uvs,tw,th,bones=B,ident='geometry.smart_minigun'):
    out=[]; k=0
    for n,b in bones.items():
        d=dict(name=n); 
        if b['parent']: d['parent']=b['parent']
        d['pivot']=[rnd(v) for v in b['pivot']]
        if b['rotation']: d['rotation']=b['rotation']
        cs=[]
        for c in b['cubes']:
            e=dict(origin=[rnd(v) for v in c['origin']],size=[rnd(v) for v in c['size']])
            if c['rotation']: e['pivot']=[rnd(v) for v in c['pivot']]; e['rotation']=[rnd(v) for v in c['rotation']]
            e['uv']=uvs[k]; k+=1
            if e['uv']: cs.append(e)
        if cs: d['cubes']=cs
        out.append(d)
    return {'format_version':'1.12.0','minecraft:geometry':[{'description':dict(identifier=ident,texture_width=tw,texture_height=th,visible_bounds_width=8,visible_bounds_height=4,visible_bounds_offset=[0,0.5,0]),'bones':out}]}
F35={'A':'010101111101101','B':'110101110101110','C':'011100100100011','D':'110101101101110','E':'111100110100111','F':'111100110100100','G':'011100101101011','H':'101101111101101','I':'111010010010111','K':'101101110101101','L':'100100100100111','M':'101111111101101','N':'110101101101101','O':'010101101101010','P':'110101110100100','R':'110101110101101','S':'011100010001110','T':'111010010010010','U':'101101101101111','V':'101101101101010','X':'101101010101101','Y':'101101010010010','0':'111101101101111','1':'010110010010111','2':'110001010100111','3':'110001010001110','4':'101101111001001','5':'111100110001110','6':'011100111101111','7':'111001010010010','8':'111101111101111','9':'111101111001110','-':'000000111000000','.':'000000000000010','/':'001001010100100',':':'000010000010000',' ':'0'*15,'%':'101001010100101'}
def text(img,s,x,y,col,sc=1):
    for ch in s:
        g=F35[ch]
        for i in range(15):
            if g[i]=='1':
                a,b=x+(i%3)*sc,y+(i//3)*sc; img[b:b+sc,a:a+sc,:3]=col
        x+=4*sc
BASE=dict(gunmetal=(47,50,56),steel=(84,89,97),barrel=(58,61,68),muzzle=(35,36,40),polymer=(29,31,35),rubber=(23,23,26),shell=(92,99,109),bolt=(122,126,132),brass=(205,158,74),copper=(178,102,62),bore=(5,5,7),glow_cyan=(92,240,255),glow_red=(255,62,58),glow_dim=(168,30,34),screen=(8,20,30))
GLOW=('glow_cyan','glow_red','screen')
def bake(bones=B,density=1.0,share=True,seed=7,ident='geometry.smart_minigun'):
    rng=np.random.default_rng(seed); flat=[(n,i,c) for n,b in bones.items() for i,c in enumerate(b['cubes'])]
    dum=[{f:dict(uv=[0,0],uv_size=[1,1]) for f in FN} for _ in flat]
    g=Geo(geo(dum,1,1,bones),np.zeros((1,1,4),np.uint8)); rest={n:g.world(n,{}) for n in bones}
    V=[];inv=[];half=[]
    cnt={}
    for ci,(n,i,c) in enumerate(flat):
        q=g.quads[n][0][6*i:6*i+6]; m=rest[n]; q=(np.einsum('ij,nkj->nki',m[:3,:3],q)+m[:3,3])*16; q[...,1]=24*1-q[...,1]; V.append(q)   # 지오 좌표(y 위)
        cen=q.reshape(-1,3).mean(0)
        e=[(q[1][0]-q[1][1]),(q[1][2]-q[1][1]),(q[2][2]-q[2][1])]; h=[max(np.linalg.norm(v),1e-4)/2 for v in e]; Rm=np.stack([v/np.linalg.norm(v) if np.linalg.norm(v)>1e-6 else np.zeros(3) for v in e])
        inv.append(np.concatenate([Rm,(-Rm@cen)[:,None]],1)); half.append(h)
    rotor=[('barrel_rotator' in g.path(n)) for n,_,_ in flat]; ext=[('mag_extended' in '/'.join(g.path(n))) for n,_,_ in flat]
    glow=[c['mat'] in GLOW for _,_,c in flat]
    boxes=np.zeros((len(flat),15),np.float32)
    for k in range(len(flat)): boxes[k,:12]=inv[k].ravel(); boxes[k,12:]=half[k]
    faces=[]
    for ci,(n,i,c) in enumerate(flat):
        for fi,f in enumerate(FN):
            q=V[ci][fi]; w=np.linalg.norm(q[0]-q[1]);h=np.linalg.norm(q[2]-q[1])
            if min(w,h)<1e-3: continue
            d=DENS.get(c['mat'],D0)*density; pw,ph=max(1,round(w*d)),max(1,round(h*d))
            if c['mat'] in('glow_cyan','glow_red','bore','glow_dim'): pw,ph=min(pw,3),min(ph,3)
            if c['mat']=='barrel': pw,ph=(max(1,round(w*d*.6)) if w>5 else pw),(max(1,round(h*d*.6)) if h>5 else ph)
            nrm=np.cross(q[1]-q[0],q[2]-q[1]); nrm/=np.linalg.norm(nrm); 
            if (q.mean(0)-V[ci].reshape(-1,3).mean(0))@nrm<0: nrm=-nrm
            uu=(np.arange(pw)+.5)/pw; vv=(np.arange(ph)+.5)/ph; P=q[1]+uu[None,:,None]*(q[0]-q[1])+vv[:,None,None]*(q[2]-q[1])
            faces.append(dict(ci=ci,f=f,w=w,h=h,pw=pw,ph=ph,P=P,n=nrm,bone=n,idx=i,cube=c,grp=1 if rotor[ci] else 2 if ext[ci] else 0,c0=V[ci].reshape(-1,3).mean(0),eu=(q[0]-q[1])/w,ev=(q[2]-q[1])/h))
    # 묻힌 면 제거 (조밀한 표본으로)
    def grpbox(gr): 
        k=[j for j in range(len(flat)) if ((rotor[j] and gr==1) or (not rotor[j] and gr!=1)) and (not ext[j] or gr==2) and not (gr==2 and False)]
        return k,np.ascontiguousarray(boxes[k])
    for gr in (0,1,2):
        fs=[f for f in faces if f['grp']==gr]
        if not fs: continue
        k,bx=grpbox(gr); mp={j:a for a,j in enumerate(k)}
        # 유리 레티클 등은 가리는 물체로 치지 않음
        pts=[];own=[];sp=[]
        for f in fs:
            q=V[f['ci']][FN.index(f['f'])]; a=np.linspace(.02,.98,max(4,min(24,int(f['w']*3)+3)));b=np.linspace(.02,.98,max(4,min(24,int(f['h']*3)+3)))
            P=(q[1]+a[None,:,None]*(q[0]-q[1])+b[:,None,None]*(q[2]-q[1])).reshape(-1,3)+f['n']*.004; sp.append(len(P)); pts.append(P); own+= [mp.get(f['ci'],-1)]*len(P)
        pts=np.ascontiguousarray(np.concatenate(pts),np.float32);own=np.array(own,np.int32);o=np.zeros(len(pts),np.uint8)
        L.inside(len(pts),_p(pts),own.ctypes.data_as(ip),len(k),_p(bx),ctypes.c_float(0.0),o.ctypes.data_as(ctypes.c_void_p))
        a=0
        for f,s in zip(fs,sp): f['hid']=o[a:a+s].all(); a+=s
    key=lambda f:(('B',f['idx'],f['f']) if f['bone'].startswith('barrel_') and f['bone']!='barrel_rotator' else ('C',f['idx']%4,f['f']) if f['bone']=='bullet_chain' else ('X',f['ci'],f['f'])) if share else ('X',f['ci'],f['f'])
    byk={}
    for f in faces: byk.setdefault(key(f),[]).append(f)
    keep=[fs for fs in byk.values() if not all(f['hid'] for f in fs)]; prim=[next(f for f in fs if not f['hid']) for fs in keep]
    # AO
    for gr in (0,1,2):
        fs=[f for f in prim if f['grp']==gr]
        if not fs: continue
        k,bx=grpbox(gr); k2=[a for a,j in enumerate(k) if not glow[j]]; bx=np.ascontiguousarray(bx[k2])
        P=np.ascontiguousarray(np.concatenate([(f['P'].reshape(-1,3)) for f in fs]),np.float32);N=np.ascontiguousarray(np.concatenate([np.repeat(f['n'][None],f['pw']*f['ph'],0) for f in fs]),np.float32);o=np.zeros(len(P),np.float32)
        L.ao(len(P),_p(P),_p(N),len(k2),_p(bx),48,ctypes.c_float(5.0),_p(o))
        # 발광체의 번짐광
        gi=[j for j in range(len(flat)) if flat[j][2]['mat'] in('glow_cyan','glow_red') and (rotor[j]==(gr==1)) and (not ext[j] or gr==2) and 'reticle' not in flat[j][0]]; gl=np.zeros((len(P),3),np.float32)
        for j in gi:
            c=V[j].reshape(-1,3).mean(0); area=min(3.0,max(half[j][0]*half[j][1],half[j][1]*half[j][2],half[j][0]*half[j][2])*4)
            d=c-P; r2=(d*d).sum(1); m=r2<16; co=np.clip((d[m]*N[m]).sum(1)/np.sqrt(r2[m]+1e-6)+.15,0,1)
            gl[m]+=(np.array(BASE[flat[j][2]['mat']],np.float32)/255)[None]*(area*co/(r2[m]*2.2+.5))[:,None]
        a=0
        for f in fs: s=f['pw']*f['ph']; f['ao']=np.clip(o[a:a+s],0,1).reshape(f['ph'],f['pw']);f['gl']=np.minimum(gl[a:a+s],.55).reshape(f['ph'],f['pw'],3); a+=s
    # 패킹
    tot=sum(f['pw']*f['ph'] for f in prim); size=256
    order=sorted(range(len(prim)),key=lambda i:(-prim[i]['ph'],-prim[i]['pw']))
    while True:
        HH=size//2 if size*size//2>tot*1.02 else size; x=y=sh=0;pos={};ok=size*HH>tot
        if ok:
            shelves=[]
            for i in order:
                f=prim[i]
                for s in shelves:
                    if f['ph']<=s[1] and s[2]+f['pw']<=size and f['ph']>s[1]*.0: pos[i]=(s[2],s[0]);s[2]+=f['pw'];break
                else:
                    if y+f['ph']>HH or f['pw']>size: ok=False;break
                    shelves.append([y,f['ph'],f['pw']]);pos[i]=(0,y);y+=f['ph']
        if ok: break
        size*=2
    A=np.zeros((HH,size,4),np.uint8);Sp=np.zeros((HH,size,4),np.uint8)
    for i,f in enumerate(prim):
        c,s=paint(f,rng); x,y=pos[i]; A[y:y+f['ph'],x:x+f['pw'],:3]=c; A[y:y+f['ph'],x:x+f['pw'],3]=255; Sp[y:y+f['ph'],x:x+f['pw']]=s
    uvs=[{} for _ in flat]
    for i,fs in enumerate(keep):
        x,y=pos[i];w,h=prim[i]['pw'],prim[i]['ph']; e=.02
        for f in fs: uvs[f['ci']][f['f']]=dict(uv=[rnd(x+e),rnd(y+e)],uv_size=[rnd(w-2*e),rnd(h-2*e)])
    print(ident,'faces',len(faces),'kept',sum(len(u) for u in uvs),'texels',tot,'atlas',size,HH)
    return geo(uvs,size,HH,bones,ident),A,Sp
def _p(a): return a.ctypes.data_as(ctypes.c_void_p)
def paint(f,rng):
    m=f['cube']['mat'];h,w=f['ph'],f['pw'];P=f['P'];n=f['n']; col=np.zeros((h,w,3),np.float32)+np.array(BASE[m],np.float32); sp=np.zeros((h,w,4),np.uint8); sp[...,3]=255
    U=(np.arange(w)+.5)/w*f['w'];Vv=(np.arange(h)+.5)/h*f['h']; du=np.minimum(U,f['w']-U)[None,:].repeat(h,0); dv=np.minimum(Vv,f['h']-Vv)[:,None].repeat(w,1)
    if m in('glow_cyan','glow_red'):
        c=np.zeros((h,w,3),np.float32)+np.array(BASE[m]); 
        if min(h,w)>=3: c[1:-1,1:-1]=c[1:-1,1:-1]*.5+127
        sp[...,0]=120;sp[...,1]=10;sp[...,3]=254; return np.clip(c,0,255).astype(np.uint8),sp
    if m=='screen' and f['f']=='south': return screen(w,h),np.dstack([np.full((h,w),200),np.full((h,w),12),np.zeros((h,w)),np.full((h,w),200)]).astype(np.uint8)
    if m in('bore','glow_dim','screen'): sp[...,:2]=40,10; return np.clip(col,0,255).astype(np.uint8),sp
    ns=rng.normal(0,1,(h,w)); long_u=f['w']>f['h']
    br=(rng.normal(0,1,(h,1)) if long_u else rng.normal(0,1,(1,w)))   # 결 방향
    amp=dict(gunmetal=.035,steel=.05,barrel=.045,muzzle=.04,polymer=.05,rubber=.06,shell=.018,bolt=.05,brass=.05,copper=.05)[m]
    val=1+amp*ns+amp*(.8 if m in('steel','barrel','brass') else .25)*br
    cylf='axis' in f['cube']
    # 모서리 마모: 원통 조각의 이음선에는 넣지 않음
    along_z_u=abs(f['eu'][2])>.9; ed=np.minimum(du,dv)
    if cylf: ed=du if along_z_u else dv
    if cylf and abs(n[2])>.9: ed=np.full((h,w),9.0)
    wear=dict(gunmetal=.62,steel=.42,barrel=.3,muzzle=.75,polymer=.45,rubber=.1,shell=.3,bolt=.2,brass=.15,copper=.1)[m]
    edge=np.clip(1-ed/.2,0,1)*(rng.random((h,w))*.6+.4); add=np.zeros_like(col)+(edge*wear*62)[...,None]
    if min(f['w'],f['h'])<.5: add*=.5
    scr=(rng.random((h,w))<.006)&(m in('gunmetal','muzzle','polymer','shell')); add[scr]+=26
    if m=='barrel':     # 열 착색
        t=np.clip((-P[...,2]-13)/11,0,1)[...,None]; tint=np.where(t<.5,np.array([66,60,60])*(t*2)+col*(1-t*2),np.array([54,55,82])*(t*2-1)+np.array([66,60,60])*(2-t*2)); col=tint
    if m=='muzzle': col=col*(1-.35*np.clip((-P[...,2]-24.6)/1.2,0,1))[...,None]
    big=min(f['w'],f['h'])>1.6 and not cylf
    if big and m in('gunmetal','polymer'):
        ln=np.abs(np.minimum(du,dv)-.42)<.11; col=np.where(ln[...,None],col*.55,col); 
    if m=='shell' and min(f['w'],f['h'])>1.0 and not cylf:
        ln=np.abs(np.minimum(du,dv)-.3)<.075; col=np.where(ln[...,None],col*.5,col); hi=np.abs(np.minimum(du,dv)-.44)<.065; add[hi]+=10
    if m=='shell' and cylf: 
        sl=(np.abs((P[...,2]*1.0)%1.6-.8)<.07); col=np.where(sl[...,None],col*.7,col)
    ao=f['ao'][...,None]; c=(col*val[...,None]+add)*(.26+.74*ao**.9)*(1.0+.10*n[1]); c=c+f['gl']*np.array([255,255,255])*(.55 if m!='steel' else .75)
    if m=='shell' and f['bone']=='body' and f['w']>5 and f['h']>3: decal(c,f)
    if m=='gunmetal' and f['bone']=='carry_frame' and f['w']>8: 
        pass
    sm=dict(gunmetal=95,steel=165,barrel=150,muzzle=80,polymer=60,rubber=20,shell=120,bolt=170,brass=185,copper=160)[m]; f0=dict(polymer=10,rubber=8,shell=30,brass=232,copper=234).get(m,230)
    sp[...,0]=np.clip(sm+18*ns+edge*40,0,255);sp[...,1]=f0; return np.clip(c,0,255).astype(np.uint8),sp
def decal(c,f):
    h,w=c.shape[:2]; mir=f['f']  # 글자는 바깥에서 봤을 때 바로 읽히는 방향 (u 증가 = 화면 오른쪽)
    lum=c.mean(2,keepdims=True); y0=int(h*.13)
    text(c,'M134-S',3,h-13,np.array([205,212,220])*.85); text(c,'CH-06',int(w*.6)+1,h-13,np.array([70,215,235])*.85)
    for i in range(int(w*.12),int(w*.40)):
        for j in range(3):
            if ((i+j)//2)%2==0: c[y0-1+j,i]=np.array([225,176,48])*.8
def screen(w,h):
    im=np.zeros((h,w,3),np.float32); yy=np.arange(h)[:,None]; im[:]=np.array([7,19,29]); im+= (np.array([5,14,18])*((yy%3==0)[...,None])); im[:,::6]+=np.array([2,8,11]); im[::6]+=np.array([2,8,11])
    C=np.array([82,232,250]);Dm=C*.42;Rd=np.array([255,84,74])
    L1=5
    for a,b in ((0,0),(0,h-1),(w-1,0),(w-1,h-1)):
        sx=1 if a==0 else -1; sy=1 if b==0 else -1
        for k in range(L1): im[b+sy*1,a+sx*(1+k)]=C; im[b+sy*(1+k),a+sx*1]=C
    text(im,'AMMO',4,4,Dm*1.5); text(im,'SMART',w-22,4,C); 
    for i in range(9): im[h-7:h-4,4+i*3:4+i*3+2]=C*.85 if i<7 else Rd*.9
    text(im,'SYNC',w-18,h-8,Dm*1.5)
    for i in range(6): im[h-12-i:h-11,w-9+0:w-9+0+1]=0
    for i in range(5): im[h//2-4+2*i,3:3+2+i%3]=Dm; im[h//2-4+2*i,w-5-i%3:w-3]=Dm
    return np.clip(im,0,255).astype(np.uint8)
if __name__=='__main__':
    g,A,Sp=bake(); json.dump(g,open('out_geo.json','w'),separators=(',',':')); Image.fromarray(A).save('out_tex.png'); Image.fromarray(Sp).save('out_tex_s.png')
