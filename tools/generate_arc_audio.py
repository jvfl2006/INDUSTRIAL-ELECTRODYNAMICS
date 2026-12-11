#!/usr/bin/env python3
"""Original procedural plasma acoustics. No source recordings."""
import array, math, pathlib, random, struct, subprocess, sys, tempfile, wave
FS=44100
TAU=math.tau
OUT=pathlib.Path(sys.argv[1])/'assets/industrialelectrodynamics/sounds'
OUT.mkdir(parents=True, exist_ok=True)
SPECS={'arc_snap':(4,.32,.70),'arc_impact':(4,.78,.72),'arc_tail':(3,1.65,.56),'arc_sustain':(3,2.4,.60),'corona_hiss':(3,1.8,.40)}
def synth(kind,variant,duration,peak):
    rng=random.Random(1721500+100*list(SPECS).index(kind)+variant)
    count=round(duration*FS)
    low=mid=fast=pop=slowpop=phase=0.
    raw=[]
    base=48+rng.uniform(-8,8)
    ripple=92+rng.uniform(-16,16)
    for i in range(count):
        t=i/FS;n=rng.uniform(-1,1)
        low+=.013*(n-low);mid+=.09*(n-mid);fast+=.55*(n-fast)
        high=n-fast;band=fast-mid
        phase+=TAU*(ripple+16*math.sin(TAU*3.7*t))/FS
        plasma=.38+.62*(.5+.5*math.sin(phase))**3
        rate=155 if kind=='arc_sustain' else 120*math.exp(-4*t)+25
        if rng.random()<rate/FS:
            pop+=rng.uniform(.4,1.15)*rng.choice((-1,1));slowpop+=rng.uniform(.18,.65)
        pop*=.91;slowpop*=.997
        rasp=.68*band+.42*high+.38*pop+.14*math.sin(phase)*slowpop
        if kind=='arc_snap':
            x=(1.10*high+.85*band+.16*low)*math.exp(-t*47)+rasp*.60*math.exp(-t*12)*plasma
            x+=.15*math.sin(TAU*(290*t-90*t*t))*math.exp(-t*18)
        elif kind=='arc_impact':
            press=(math.sin(TAU*(base*t+35*(1-math.exp(-8*t))/8))+.32*math.sin(TAU*2*base*t))*math.exp(-t*8)
            x=.70*press+.95*low*math.exp(-t*5)+.46*rasp*plasma*math.exp(-t*7)+.35*band*math.exp(-t*35)
        elif kind=='arc_tail':
            x=(1-math.exp(-t*16))*math.exp(-t*3.2)*(1.8*low+.38*mid+.18*rasp*plasma+.14*math.sin(TAU*(base+10)*t))
        elif kind=='arc_sustain':
            x=(.72+.18*math.sin(TAU*1.25*t)+.10*math.sin(TAU*3.75*t+.8))*(rasp*plasma+.22*low+.12*math.sin(phase))
        else:x=.35*high+.45*band+.045*pop+.055*math.sin(phase*1.8)
        raw.append(x)
    if kind in ('arc_impact','arc_tail'):
        original=raw[:]
        for delay,decay in ((.037,.24),(.079,.15),(.131,.11),(.211,.07)):
            k=round((delay+variant*.003)*FS)
            for i in range(k,count):raw[i]+=decay*original[i-k]
    edge=.006 if kind in ('arc_sustain','corona_hiss') else .002
    release=edge if kind in ('arc_sustain','corona_hiss') else .065
    for i in range(count):
        fade=min(1.,i/(FS*edge),(count-1-i)/(FS*release))
        raw[i]=math.tanh(raw[i]*1.25)*(.5-.5*math.cos(math.pi*max(0.,fade)))
    gain=peak/max(1e-9,max(map(abs,raw)))
    return [round(v*gain*32767) for v in raw]
def verify(path):
    decoded=subprocess.check_output(['ffmpeg','-v','error','-i',str(path),'-ac','1','-ar',str(FS),'-f','f32le','-'])
    x=array.array('f');x.frombytes(decoded)
    if sys.byteorder!='little':x.byteswap()
    if not x or not all(math.isfinite(v) for v in x):raise ValueError('nonfinite '+str(path))
    peak=max(map(abs,x));rms=math.sqrt(sum(v*v for v in x)/len(x))
    if not .008<rms<.45 or not .1<peak<.98:raise ValueError(f'bad levels {path} peak={peak} rms={rms}')
    print(f'{path.name}: {len(x)/FS:.3f}s peak={peak:.3f} rms={rms:.3f}')
with tempfile.TemporaryDirectory() as tmp:
    src=pathlib.Path(tmp)/'original.wav'
    for kind,(variants,duration,peak) in SPECS.items():
        for variant in range(1,variants+1):
            x=synth(kind,variant,duration,peak)
            with wave.open(str(src),'wb') as w:
                w.setparams((1,2,FS,0,'NONE','not compressed'))
                w.writeframes(struct.pack('<'+'h'*len(x),*x))
            target=OUT/f'{kind}_{variant}.ogg'
            subprocess.run(['ffmpeg','-y','-v','error','-i',str(src),'-ac','1','-c:a','libvorbis','-q:a','5',str(target)],check=True)
            verify(target)
