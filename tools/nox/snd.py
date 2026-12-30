"""녹스의 소리. 전부 직접 합성한다."""
import numpy as np, subprocess, wave, os
from scipy.signal import butter, sosfilt
SR=44100; O=os.environ.get('RES','/home/claude/retrochrome/src/main/resources/')+'assets/retrochrome/tacz_sounds/nox/'; os.makedirs(O,exist_ok=True); r=np.random.default_rng(9)
t=lambda d:np.arange(int(SR*d))/SR
def f(x,lo=None,hi=None,o=2):
    if lo: x=sosfilt(butter(o,lo,'hp',fs=SR,output='sos'),x)
    if hi: x=sosfilt(butter(o,hi,'lp',fs=SR,output='sos'),x)
    return x
nz=lambda d:r.normal(0,1,int(SR*d))
def crush(x,k,b): y=np.repeat(x[::k],k)[:len(x)]; return np.round(y*b)/b
def save(n,x,peak):
    x=np.array(x,float); k=int(.005*SR); x[-k:]*=np.linspace(1,0,k); x[:24]*=np.linspace(0,1,24); x=x/np.abs(x).max()*peak
    w=wave.open('/tmp/s.wav','wb'); w.setnchannels(1);w.setsampwidth(2);w.setframerate(SR);w.writeframes((x*32767).astype('<i2').tobytes());w.close()
    subprocess.run(['ffmpeg','-y','-loglevel','error','-i','/tmp/s.wav','-c:a','libvorbis','-q:a','5',O+n+'.ogg'],check=True)
def put(b,x,at): i=int(at*SR); n=min(len(x),len(b)-i); b[i:i+n]+=x[:n]
def shot(d,hi):
    x=t(d); low=np.sin(2*np.pi*(68*x+30*(1-np.exp(-x*38))/38*4))*np.exp(-x*24)*1.2; body=f(nz(d),160,hi)*np.exp(-x*38)*1.2; snap=f(nz(d),2500,9000)*np.exp(-x*160)*.8
    glitch=crush(np.sign(np.sin(2*np.pi*np.cumsum(420*np.exp(-x*14)+95)/SR))*np.exp(-x*20),11,6)*.34; tail=crush(f(nz(d),300,1800)*np.exp(-x*13),23,5)*.22
    return np.tanh((low+body+snap+glitch+tail)*1.5)
save('shoot',shot(.3,4800),.78); save('shoot_3p',f(shot(.5,2800),None,3800),.85)
def whisper(d,a,b,up):
    x=t(d); u=x/d; q=a+(b-a)*u**1.5; s=np.sign(np.sin(2*np.pi*np.cumsum(q)/SR)); e=(u**1.3 if up else (1-u)**1.4); return crush(s*e*.3+f(nz(d),700,5200)*e*.5,int(9+8*(not up)),7)
def click(d,q,dec): x=t(d); return sum(np.sin(2*np.pi*a*x+i)*np.exp(-x*dec*(1+.3*i)) for i,a in enumerate(q))*.35+f(nz(d),1200,8000)*np.exp(-x*220)*.9
def thunk(d,lo): x=t(d); return np.sin(2*np.pi*(lo*x+6*(1-np.exp(-x*40))/4))*np.exp(-x*28)+f(nz(d),150,1800)*np.exp(-x*45)*.8+click(d,(780,1330,2210),55)
b=np.zeros(int(SR*.9));put(b,f(nz(.2),400,2600)*np.sin(np.pi*t(.2)/.2)*.25,.05);put(b,click(.1,(1500,2600),90)*.7,.4)
for i in range(6): put(b,click(.06,(2100+170*i,3300),130)*.5,.45+.05*i)
put(b,whisper(.45,700,120,False)*.7,.42);save('mag_out',b,.5)
b=np.zeros(int(SR*.8));put(b,whisper(.45,120,620,True)*.6,0)
for i in range(6): put(b,click(.07,(1300+130*i,2500),100)*.6,.14+.06*i)
put(b,thunk(.3,95)*1.3,.52);save('mag_in',b,.65)
b=np.zeros(int(SR*.9));put(b,whisper(.22,90,900,True)*.8,0);x=t(.65);put(b,np.tanh(2.5*np.sin(2*np.pi*(52*x+20*(1-np.exp(-x*20))/20)))*np.exp(-x*7)*.9+crush(f(nz(.65),200,2400)*np.exp(-x*9),17,6)*.6,.21);save('ignite',b,.7)
b=np.zeros(int(SR*.75));put(b,f(nz(.3),300,2600)*np.sin(np.pi*t(.3)/.3)*.4,0);put(b,whisper(.3,160,760,True)*.5,.12);put(b,thunk(.3,100)*.8,.4);save('draw',b,.5)
print(sorted(os.listdir(O)))
