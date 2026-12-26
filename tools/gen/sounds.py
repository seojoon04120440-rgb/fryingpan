import numpy as np, subprocess, os, wave
from scipy.signal import butter, sosfilt
SR=44100; O='../../src/main/resources/assets/cyber_heavy/tacz_sounds/smart_minigun/'; r=np.random.default_rng(3)
t=lambda d:np.arange(int(SR*d))/SR
def f(x,lo=None,hi=None,o=2):
    if lo: x=sosfilt(butter(o,lo,'hp',fs=SR,output='sos'),x)
    if hi: x=sosfilt(butter(o,hi,'lp',fs=SR,output='sos'),x)
    return x
nz=lambda d:r.normal(0,1,int(SR*d))
def save(n,x,peak=.85,loop=False):
    x=np.asarray(x); 
    if not loop: k=int(.004*SR); x[-k:]*=np.linspace(1,0,k); x[:32]*=np.linspace(0,1,32)
    x=x/np.abs(x).max()*peak; w=wave.open('/tmp/s.wav','wb'); w.setnchannels(1);w.setsampwidth(2);w.setframerate(SR);w.writeframes((x*32767).astype('<i2').tobytes());w.close()
    subprocess.run(['ffmpeg','-y','-loglevel','error','-i','/tmp/s.wav','-c:a','libvorbis','-q:a','5',O+n+'.ogg'],check=True)
def put(b,x,at): i=int(at*SR); n=min(len(x),len(b)-i); b[i:i+n]+=x[:n]
def motor(freq,amp,d,noise=.25):       # freq, amp: 시간 배열
    ph=2*np.pi*np.cumsum(freq)/SR; s=np.sin(ph)+.55*np.sin(2*ph+.4)+.35*np.sin(3*ph)+.22*np.sin(5.02*ph)+.14*np.sin(8.1*ph); w=.5+.5*np.sin(ph/6)
    return amp*(np.tanh(s*.9)*.6*(.8+.2*w)+noise*f(nz(d)[:len(freq)],700,5200)*(.6+.4*w))
# 사격: 짧고 단단한 저음 + 폭발 잡음 + 금속성
def shot(d,low,br,tail):
    x=t(d); b=np.sin(2*np.pi*(low*x+38*(1-np.exp(-x*42))/42*4))*np.exp(-x*26)*1.15
    n=f(nz(d),180,br)*np.exp(-x*34)*1.25; c=f(nz(d),2200,9500)*np.exp(-x*150)*.95; m=sum(np.sin(2*np.pi*q*x+i)*np.exp(-x*(60+12*i)) for i,q in enumerate((1240,1910,2870)))*.12
    tl=f(nz(d),110,1500)*np.exp(-x*tail)*.3; return np.tanh((b+n+c+m+tl)*1.5)
save('shoot',shot(.32,74,4600,13),.8); save('shoot_3p',f(shot(.55,62,2600,8),None,3600),.85)
d=.42;x=t(d);u=np.clip(x/.35,0,1);save('motor_spin_up',motor(70+330*u**1.33,.12+.88*u**.8,d)*np.where(x>.36,np.clip((d-x)/.06,0,1),1)+.25*f(nz(d),1500,6000)*np.exp(-x*70),.5)
d=1.6;x=t(d);u=np.clip(1-x/1.5,0,1)**1.5;save('motor_spin_down',motor(55+345*u,(.05+.95*u)*np.clip((d-x)/.15,0,1),d),.42)
def click(d,q,dec): x=t(d); return sum(np.sin(2*np.pi*a*x+i)*np.exp(-x*dec*(1+.3*i)) for i,a in enumerate(q))*.35+f(nz(d),1200,8000)*np.exp(-x*220)*.9
def thunk(d,lo): x=t(d); return np.sin(2*np.pi*(lo*x+6*(1-np.exp(-x*40))/4))*np.exp(-x*28)+f(nz(d),150,1800)*np.exp(-x*45)*.8+click(d,(780,1330,2210),55)
b=np.zeros(int(SR*.45));put(b,click(.12,(1500,2600),90)*.7,0);put(b,thunk(.3,110),.07);put(b,f(nz(.2),900,4000)*np.exp(-t(.2)*18)*.35,.12);save('mag_release',b,.6)
b=np.zeros(int(SR*.5));put(b,f(nz(.09),600,3500)*np.linspace(0,1,int(SR*.09))*.4,0);put(b,thunk(.38,82)*1.2,.07);put(b,click(.15,(1150,1980),70)*.6,.15);save('mag_insert',b,.75)
save('mag_tap',thunk(.25,140),.55)
d=.4;x=t(d);e=np.sin(np.pi*np.clip(x/d,0,1))**.7;ph=2*np.pi*np.cumsum(210+130*np.sin(np.pi*x/d))/SR;save('servo',e*(np.tanh(2*np.sin(ph))*.3+.2*np.sin(ph*3))+.18*e*f(nz(d),1500,5000),.3)
def tone(q,d,dec): x=t(d); return (np.sin(2*np.pi*q*x)+.25*np.sin(4*np.pi*q*x))*np.exp(-x*dec)*np.clip(x/.003,0,1)
b=np.zeros(int(SR*.42));put(b,tone(1180,.12,22),0);put(b,tone(1570,.3,14),.1);save('sync_ok',b,.32)
b=np.zeros(int(SR*.1));put(b,tone(2100,.09,48),0);put(b,click(.05,(3000,),150)*.3,0);save('ui_tap',b,.3)
b=np.zeros(int(SR*1.0));put(b,f(nz(.35),300,2600)*np.sin(np.pi*t(.35)/.35)*.5,0);put(b,thunk(.4,90)*.9,.5);put(b,click(.15,(900,1700),60)*.5,.68);put(b,click(.12,(1300,2300),80)*.35,.8);save('draw',b,.55)
print(sorted(os.listdir(O)))
