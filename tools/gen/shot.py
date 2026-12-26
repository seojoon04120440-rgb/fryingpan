import sys; from sim import *; from PIL import Image
tex=np.array(Image.open('out_tex.png')); g=Geo('out_geo.json',tex)
BG=lambda W,H:np.linspace(0,1,H)[:,None,None]*np.array([-60,-62,-64])+np.array([150,156,164])+np.zeros((H,W,3))
def gun(eye,at=(0,18/16,-3/16),fov=30,W=900,H=500,pose={},hide=('mag_extended_1','mag_extended_2','mag_extended_3','positioning'),bg=BG):
    # 지오 좌표(블록)로 보기: +X 는 사수의 왼쪽 -> 화면이 뒤집히지 않도록 X 부호를 뒤집어 그림
    out=[]; g.emit(T(0,1.5,0)@R('z',180),pose,out,hide); e=np.array(eye)/16; a=np.array(at)
    it,l=look(out,(-e[0],e[1],e[2]),(-a[0],a[1],a[2])); return render(it,W,H,fov,bg,l,bright=1.12)[0]
if __name__=='__main__':
    c=(0,4.5/16,-3/16)
    a=gun((80,38,-75),c);b=gun((95,14,6),c);d=gun((-80,40,-60),c);e=gun((55,55,75),c)
    Image.fromarray(np.concatenate([np.concatenate([a,b],1),np.concatenate([d,e],1)],0)).save('/tmp/m.png')
