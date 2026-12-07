import numpy as np, soundfile as sf, os, json
SR=22050
OUT='/home/user/sandbox/mod/src/main/resources/assets/forgotten_guardian/sounds'
os.makedirs(OUT,exist_ok=True)
rng=np.random.default_rng(5)
def T(d): return np.arange(int(SR*d))/SR
def norm(x,g=0.9):
    m=np.max(np.abs(x))+1e-9; return (x/m*g).astype(np.float32)
def save(n,x): sf.write(f'{OUT}/{n}.ogg',norm(x),SR,format='OGG',subtype='VORBIS')
def lp(x,a):
    y=np.zeros_like(x); s=0
    for i in range(len(x)): s+=a*(x[i]-s); y[i]=s
    return y
def gong(f=90,d=5.0):
    t=T(d); x=np.zeros_like(t)
    for k,(r,a) in enumerate([(1,1),(1.52,.8),(2.31,.6),(2.77,.5),(3.6,.4),(4.9,.3),(6.2,.2)]):
        x+=a*np.sin(2*np.pi*f*r*t+np.sin(2*np.pi*0.7*t)*0.6)*np.exp(-t*(0.8+k*0.45))
    x+=lp(rng.standard_normal(len(t)),0.2)*np.exp(-t*3)*0.4
    return x*(1-np.exp(-t*80))
def drum(f=60,d=0.9):
    t=T(d); fr=f*(1+2.5*np.exp(-t*25)); ph=2*np.pi*np.cumsum(fr)/SR
    return (np.sin(ph)*np.exp(-t*5)+lp(rng.standard_normal(len(t)),0.5)*np.exp(-t*30)*0.6)
def pluck(f,d=1.6):
    n=int(SR/f); buf=rng.uniform(-1,1,n); out=np.zeros(int(SR*d))
    for i in range(len(out)):
        out[i]=buf[i%n]; buf[i%n]=0.4985*(buf[i%n]+buf[(i+1)%n])
    return out
def bowed(f,d,vib=5.5):
    t=T(d); ph=2*np.pi*f*t+0.012*f*np.sin(2*np.pi*vib*t)/vib*2
    x=sum(np.sin(ph*h)/h**1.2 for h in range(1,9))
    env=np.minimum(1,t*6)*np.minimum(1,(d-t)*5)
    return x*env
save('gong',gong())
save('boom',np.concatenate([gong(45,3.5)*0.5+drum(38,3.5)[:int(SR*3.5)] if False else gong(45,3.5)])+np.pad(drum(40,1.5),(0,int(SR*2)))*1.2)
save('drum',drum())
t=T(1.4); w=lp(rng.standard_normal(len(t)),0.3); save('whoosh',w*np.sin(np.pi*t/1.4)**1.5)
t=T(2.0); x=sum(np.sin(2*np.pi*f*t)*np.exp(-t*(1.5+i)) for i,f in enumerate([1318,1760,2093,2637]));save('chime',x)
t=T(2.6); f=55+25*np.sin(np.pi*t/2.6); ph=2*np.pi*np.cumsum(f)/SR
r=sum(np.sin(ph*h)/h for h in range(1,12))*(1+0.5*np.sin(2*np.pi*35*t))+lp(rng.standard_normal(len(t)),0.3)*1.5
save('roar',r*np.sin(np.pi*t/2.6)**0.7)
# music: pentatonic (D E F# A B) Chinese-feel loops
pent=[293.66,329.63,369.99,440,493.88]
def note(i): return pent[i%5]*2**(i//5)
def theme(bpm,bars,melody_seed,drums_every,dark):
    beat=60/bpm; total=bars*4*beat; N=int(SR*total); out=np.zeros(N+SR*3)
    def add(sig,t0):
        s=int(t0*SR); out[s:s+len(sig)]+=sig[:len(out)-s]
    r=np.random.default_rng(melody_seed)
    add(gong(73.4,5)*0.5,0)
    for b in range(bars):
        t0=b*4*beat
        if dark: add(bowed(note(-5+[0,0,2,3][b%4]),4*beat)*0.18,t0)
        for q in range(4):
            if q%drums_every==0: add(drum(52 if q==0 else 70,0.8)*(0.9 if q==0 else 0.5),t0+q*beat)
        idx=int(r.integers(0,5))
        for s in range(8):
            idx=(idx+int(r.choice([-2,-1,1,1,2])))%10
            add(pluck(note(idx+5),1.3)*0.3,t0+s*beat/2)
        if b%2==0:
            m=int(r.integers(5,10))
            add(bowed(note(m),beat*3.5)*0.22,t0+beat*0.5)
    return out[:N]
save('theme_ancient',theme(84,12,2,2,True))
save('theme_true',theme(112,16,9,1,True))
print('ok')
