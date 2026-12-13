#!/usr/bin/env python3
"""Generate original synthetic game electrical sounds; no recorded assets."""
import math, random, wave, struct, pathlib, subprocess, tempfile, sys
out=pathlib.Path(sys.argv[1]);out.mkdir(parents=True,exist_ok=True)
fs=22050
for name,duration in [('arc_crackle',.8),('tesla_hum',1.0)]:
    rng=random.Random(202607 if name=='arc_crackle' else 202608)
    values=[];prev=0
    for i in range(round(fs*duration)):
        t=i/fs;noise=rng.uniform(-1,1);hp=(noise-prev)*.5;prev=noise
        if name=='arc_crackle':
            pulse=.25+.75*(.5+.5*math.sin(2*math.pi*105*t))**5
            x=.40*hp*pulse+.17*math.sin(2*math.pi*220*t)*pulse+.09*math.sin(2*math.pi*460*t)
        else:
            x=(.24*math.sin(2*math.pi*110*t)+.12*math.sin(2*math.pi*220*t)+.075*math.sin(2*math.pi*330*t)+.025*hp)*(.8+.2*math.cos(2*math.pi*6*t))
        edge=min(1,t/.012,(duration-t)/.012)
        values.append(round(max(-1,min(1,x*edge))*32767))
    with tempfile.TemporaryDirectory() as d:
        src=pathlib.Path(d)/'source.wav'
        with wave.open(str(src),'wb') as w:
            w.setparams((1,2,fs,0,'NONE','not compressed'))
            w.writeframes(struct.pack('<'+'h'*len(values),*values))
        subprocess.run(['ffmpeg','-y','-loglevel','error','-i',str(src),'-c:a','libvorbis','-q:a','3',str(out/(name+'.ogg'))],check=True)


# Original pressure-relief audio, mechanically distinct from the running turbine.
# The open sound has a sharp metallic pop, the sustained vent is broadband
# pressurized steam, and closing has a short clank and fading hiss.
for name,duration,seed in [('leviathan_vent_open',.70,2026481),
                           ('leviathan_vent_hiss',1.00,2026482),
                           ('leviathan_vent_close',.60,2026483)]:
    rng=random.Random(seed)
    values=[];smooth=0.0
    for i in range(round(fs*duration)):
        t=i/fs
        raw=rng.uniform(-1.0,1.0)
        smooth=.93*smooth+.07*raw
        hiss=.34*raw+.27*smooth
        if name=='leviathan_vent_open':
            attack=min(1.0,t/.05)
            decay=.82+.18*math.exp(-t*5)
            click=(.43*math.sin(2*math.pi*520*t)+.20*math.sin(2*math.pi*830*t))*math.exp(-24*t)
            x=hiss*attack*decay+click
        elif name=='leviathan_vent_hiss':
            mod=.82+.12*math.cos(2*math.pi*3*t)
            x=hiss*mod+.08*math.sin(2*math.pi*91*t)+.035*math.sin(2*math.pi*183*t)
        else:
            clang=(.38*math.sin(2*math.pi*410*t)+.18*math.sin(2*math.pi*610*t))*math.exp(-21*t)
            x=hiss*math.exp(-6*t)+clang
        edge=min(1.0,t/.014,(duration-t)/.014)
        values.append(round(max(-1.0,min(1.0,x*max(0,edge)))*32767))
    with tempfile.TemporaryDirectory() as temp:
        source=pathlib.Path(temp)/'vent_source.wav'
        with wave.open(str(source),'wb') as wave_file:
            wave_file.setparams((1,2,fs,0,'NONE','not compressed'))
            wave_file.writeframes(struct.pack('<'+'h'*len(values),*values))
        subprocess.run(['ffmpeg','-y','-loglevel','error','-i',str(source),
                        '-c:a','libvorbis','-q:a','4',str(out/(name+'.ogg'))],check=True)
