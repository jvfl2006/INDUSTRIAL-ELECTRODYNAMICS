"""Original procedural game audio. No recordings or external samples."""
import math, random, pathlib, sys, wave, array, subprocess, tempfile
out=pathlib.Path(sys.argv[1])/"assets/industrialelectrodynamics/sounds"
out.mkdir(parents=True,exist_ok=True)
rate=22050
for index, name in enumerate(("shaft","steam","bearing","alarm")):
    rng=random.Random(70831+index)
    n=rate*4
    noise=[rng.uniform(-1,1) for _ in range(n)]
    smooth=0
    samples=array.array("h")
    for i in range(n):
        t=i/rate
        smooth=.94*smooth+.06*noise[i]
        s=lambda f:math.sin(2*math.pi*f*t)
        if name=="shaft":v=.25*s(25)+.12*s(50)+.08*s(100)+.07*s(150)+.08*smooth
        elif name=="steam":v=.32*(noise[i]-smooth)+.24*smooth+.035*s(75)
        elif name=="bearing":v=.19*s(75)+.1*s(125)+.12*smooth+.025*s(250)
        else:v=(.21*s(440)+.12*s(660))*max(0,s(.5))**2
        fade=min(1,i/400,(n-1-i)/400)
        samples.append(int(max(-1,min(1,v*fade))*32767))
    if sys.byteorder!="little":samples.byteswap()
    with tempfile.TemporaryDirectory() as d:
        wav=pathlib.Path(d)/"sample.wav"
        with wave.open(str(wav),"wb") as f:
            f.setnchannels(1);f.setsampwidth(2);f.setframerate(rate);f.writeframes(samples.tobytes())
        subprocess.run(["ffmpeg","-v","error","-y","-i",str(wav),"-c:a","libvorbis","-q:a","4",str(out/("leviathan_"+name+".ogg"))],check=True)
print("Leviathan original sound layers: 4")
