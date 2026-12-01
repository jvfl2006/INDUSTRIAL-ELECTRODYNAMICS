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
