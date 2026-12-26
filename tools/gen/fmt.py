import json
P='../../src/main/resources/assets/cyber_heavy/'
def comp(o):
    out='{\n"format_version": "%s",\n"animations": {\n'%o['format_version']; items=[]
    for n,a in o['animations'].items():
        L=[f'  "{k}": {json.dumps(v)}' for k,v in a.items() if k!='bones']; bs=[]
        for b,c in a['bones'].items():
            bs.append(f'    "{b}": {{'+', '.join('"%s": '%ch+(json.dumps(v) if not isinstance(v,dict) else '{\n'+',\n'.join(f'      "{t}": {json.dumps(x)}' for t,x in v.items())+'\n    }') for ch,v in c.items())+'}')
        L.append('  "bones": {\n'+',\n'.join(bs)+'\n  }'); items.append(f'"{n}": {{\n'+',\n'.join(L)+'\n}')
    s=out+',\n'.join(items)+'\n}\n}\n'; assert json.loads(s)==json.loads(json.dumps(o)); return s
open(P+'animations/smart_minigun.animation.json','w').write(comp(json.load(open('out_anim.json'))))
open(P+'player_animator/smart_minigun.player_animation.json','w').write(comp(json.load(open('out_player.json'))))
