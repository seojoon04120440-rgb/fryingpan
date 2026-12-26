import json, copy, numpy as np, math
from PIL import Image
import model, texture, sim
P='../../src/main/resources/assets/cyber_heavy/'
h=json.load(open('out_hand.json'))
def setm(g):
    for b in g['minecraft:geometry'][0]['bones']:
        if b['name']=='thirdperson_hand': b['pivot']=h['pivot'];b['rotation']=h['rotation']
    return g
def hands(g):   # Blockbench 에서 손 위치를 볼 수 있게 팔 상자를 넣는다 (게임에서는 실제 팔로 대체됨)
    for b in g['minecraft:geometry'][0]['bones']:
        if b['name'] in('righthand_pos','lefthand_pos'): pass
    return g
g,A,S=texture.bake(); setm(g)
def dump(o,p): 
    d=copy.deepcopy(o['minecraft:geometry'][0]); s='{\n"format_version":"1.12.0",\n"minecraft:geometry":[{\n"description":'+json.dumps(d['description'])+',\n"bones":[\n'+',\n'.join(json.dumps(b,separators=(',',':')) if 'cubes' not in b else json.dumps({k:v for k,v in b.items() if k!='cubes'},separators=(',',':'))[:-1]+',"cubes":[\n'+',\n'.join(json.dumps(c,separators=(',',':')) for c in b['cubes'])+'\n]}' for b in d['bones'])+'\n]\n}]\n}\n'
    json.loads(s); open(p,'w').write(s)
dump(g,P+'geo_models/gun/smart_minigun.geo.json'); Image.fromarray(A).save(P+'textures/gun/uv/smart_minigun.png'); Image.fromarray(S).save(P+'textures/gun/uv/smart_minigun_s.png')
json.dump(g,open('out_geo.json','w'))
# LOD: 원통 면 수를 줄이고 작은 조각을 버린다
def lod():
    B={}
    for n,b in model.B.items():
        cs=[]
        for c in b['cubes']:
            s=sorted(c['size']); 
            if c['mat'] in('bolt','bore','copper') or (c['mat'] not in('glow_cyan','glow_red','screen') and s[2]<1.6): continue
            if 'glow' in c['mat'] and s[2]<.35: continue
            r=c['rotation']
            if 'axis' in c and r and s[2]>0:
                w,hh=c['size'][0],c['size'][1]; N=round(math.pi/math.atan(w/hh)) if hh>w*1.05 else 0
                full=abs(c['origin'][1]+hh/2-c['pivot'][1])<1e-6
                if full and N>=14:
                    k=round(r[2]*16/360)
                    if k%2: continue
                    nw=hh*math.tan(math.pi/8); c=dict(c,origin=[c['pivot'][0]-nw/2,c['origin'][1],c['origin'][2]],size=[nw,hh,c['size'][2]])
                elif full and 6<=N<=10:
                    if round(r[2]*8/360)%2: continue
                    k=round(r[2]*8/360)
                    if k: continue
                    nw=hh*.86; c=dict(c,origin=[c['pivot'][0]-nw/2,c['pivot'][1]-nw/2,c['origin'][2]],size=[nw,nw,c['size'][2]])
            cs.append(c)
        B[n]=dict(b,cubes=cs)
    return B
LB=lod(); print('lod cubes',sum(len(b['cubes']) for b in LB.values()))
lg,LA,_=texture.bake(LB,density=.42,ident='geometry.smart_minigun_lod'); setm(lg); dump(lg,P+'geo_models/gun/lod/smart_minigun.geo.json'); Image.fromarray(LA).save(P+'textures/gun/lod/smart_minigun.png')
# 아이콘
import shot
hide=('mag_extended_1','mag_extended_2','mag_extended_3','positioning')
def icon(gg,tex,W,H,fov,eye,at,rot=0):
    G=sim.Geo(gg,tex); out=[]; G.emit(sim.T(0,1.5,0)@sim.R('z',180),{},out,hide); e=np.array(eye)/16
    it,l=sim.look(out,(-e[0],e[1],e[2]),(-at[0],at[1],at[2])); im,a=sim.render(it,W,H,fov,(0,0,0),l,ss=3,bright=1.35); al=np.maximum(a,1)/255.; return np.dstack([np.clip(im/al,0,255).astype(np.uint8),a])
o=icon(g,A,1400,560,20,(150,4,0),(0,6/16,-2/16)); ys,xs=np.nonzero(o[...,3]>20); o=o[ys.min():ys.max()+1,xs.min():xs.max()+1]; hi=Image.fromarray(o); hi.thumbnail((1000,290),Image.LANCZOS); hc=Image.new('RGBA',(1024,298)); hc.paste(hi,((1024-hi.width)//2,(298-hi.height)//2)); hc.save(P+'textures/gun/hud/smart_minigun.png')
s=icon(g,A,900,900,24,(95,45,-70),(0,5/16,-3/16)); ys,xs=np.nonzero(s[...,3]>20); s=s[ys.min():ys.max()+1,xs.min():xs.max()+1]; im=Image.fromarray(s); im.thumbnail((62,62),Image.LANCZOS); q=Image.new('RGBA',(64,64)); q.paste(im,((64-im.width)//2,(64-im.height)//2)); q.save(P+'textures/gun/slot/smart_minigun.png')
big=Image.fromarray(s); big.thumbnail((236,236),Image.LANCZOS); bg=Image.new('RGBA',(256,256),(20,24,30,255)); bg.alpha_composite(big,((256-big.width)//2,(256-big.height)//2)); bg.save(P+'textures/pack.png')
# LOD 비교 그림
def v(gg,tex,eye): 
    G=sim.Geo(gg,tex); out=[]; G.emit(sim.T(0,1.5,0)@sim.R('z',180),{},out,hide); e=np.array(eye)/16; it,l=sim.look(out,(-e[0],e[1],e[2]),(0,5/16,-3/16)); return sim.render(it,700,420,34,(120,126,134),l,bright=1.1)[0]
c=np.concatenate([v(g,A,(70,34,-60)),v(lg,LA,(70,34,-60))],1); Image.fromarray(c).save('/tmp/lod.png')
i=Image.new('RGBA',(1100,320),(110,110,120,255)); hu=Image.open(P+'textures/gun/hud/smart_minigun.png'); print(hu.size); hu.thumbnail((700,300)); i.alpha_composite(hu,(10,10)); i.alpha_composite(q.resize((256,256),0),(780,20)); i.save('/tmp/icons.png')
