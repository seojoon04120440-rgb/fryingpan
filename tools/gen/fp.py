from anims import *
BGf=lambda W,H:np.where((np.arange(H)[:,None,None]<H*.52),np.array([126,170,226]),np.array([104,142,78]))+np.zeros((H,W,3))
def shot(main=None,t=0,bl=(('eye_idle',0),),W=480,H=270,ads=0,ss=2):
    it,_=fp_items(g,pose_at(main,t,bl),ads=ads); return render(it,W,H,60,BGf,ss=ss)[0]
if __name__=='__main__':
    import sys
    def sheet(c,ts,cols,o): 
        im=[shot(c,t) for t in ts]; im+= [np.zeros_like(im[0])]*(-len(im)%cols); Image.fromarray(np.concatenate([np.concatenate(im[i:i+cols],1) for i in range(0,len(im),cols)],0)).save(o)
    sheet('reload',[.2,.5,.8,1.05,1.3,1.5,1.9,2.2,2.45,2.65,3.1,3.6],4,'/tmp/rl.png'); sheet('inspect',[.5,.97,1.5,1.9,2.6,3.4,3.8,4.2,4.8,5.3,6.2,6.8],4,'/tmp/ins.png'); sheet('draw',[0,.2,.4,.55,.7,.9,1.1,1.2],4,'/tmp/dr.png')
