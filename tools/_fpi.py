import numpy as np, fp_layout as fp, gen_guitar, preview, math, sys
from PIL import Image
tex=gen_guitar.paint(); els=gen_guitar.build_guitar(model=False)
def extra(dx,dy,dz,rx,ry,rz):
    return np.array([dx,dy,dz]), preview.rot_matrix('y',ry)@preview.rot_matrix('x',rx)@preview.rot_matrix('z',rz)
def to_cam(local, ex):
    d,R=ex; local=np.atleast_2d(local)
    v=fp.S*(fp.basis() @ (local-fp.ANCHOR).T)   # 3xN
    return fp.POS + d + (R @ v).T
KEYS=eval(sys.argv[1])
tiles=[]
for ex,lh,rh in KEYS:
    e=extra(*ex)
    q=preview.element_quads(els,tex,lambda c,e=e: to_cam(c,e))
    q+=fp.arm_quads(fp.L_SHOULDER, to_cam(np.array(lh),e)[0]); q+=fp.arm_quads(fp.R_SHOULDER, to_cam(np.array(rh),e)[0])
    tiles.append(preview.render(q,np.eye(3),size=(480,270),fov=70,bg=(120,165,230)))
out=Image.new('RGB',(960,540))
for i,t in enumerate(tiles): out.paste(t,(480*(i%2),270*(i//2)))
out.save('/tmp/fp_inspect.png')
