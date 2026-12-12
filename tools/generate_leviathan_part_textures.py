#!/usr/bin/env python3
"""Original LVT-1700 operator graphics and industrial materials."""
from pathlib import Path
import random, math, sys
from generate_leviathan_runtime import png, GLYPHS

out = Path(sys.argv[1])/'assets/industrialelectrodynamics/textures/block/leviathan_parts'
palette = {'paint':(47,76,101),'dark':(35,45,54),'steel':(140,155,166),'edge':(83,96,108),
'bronze':(153,109,62),'guard':(204,155,39),'black':(19,30,38),'screen':(13,34,43),
'green':(42,185,112),'red':(190,48,43),'label':(33,50,60),'vent':(32,42,51)}
N = 64

def rect(data,x0,y0,x1,y1,color):
    for y in range(y0,y1):
        for x in range(x0,x1):
            p=(y*N+x)*3
            data[p:p+3]=color

def label(data,word,x,y,sx=1,sy=1,color=(204,225,232)):
    for i,ch in enumerate(word):
        for row,bits in enumerate(GLYPHS[ch]):
            for col in range(5):
                if bits & (1<<(4-col)):
                    rect(data,x+(i*6+col)*sx,y+row*sy,x+(i*6+col+1)*sx,y+(row+1)*sy,color)

for i,(name,base) in enumerate(palette.items()):
    rng=random.Random(721+i)
    data=bytearray()
    for y in range(N):
        for x in range(N):
            shade=rng.randint(-2,2)
            if name in ('steel','edge','bronze'):
                shade+=round(4*math.sin(y*.75)+2*math.sin(y*2.7))
            if name in ('paint','dark'):
                shade+=round(2*math.sin(x*.18)*math.sin(y*.23))
            if name in ('green','red'):
                shade+=round(9*(1-math.hypot(x-31.5,y-31.5)/45))
            data.extend(max(0,min(255,c+shade)) for c in base)
    if name=='vent':
        for y in range(5,59,8):
            rect(data,4,y,60,y+1,(87,105,115))
            rect(data,4,y+1,60,y+5,(10,17,22))
            rect(data,4,y+5,60,y+6,(47,61,70))
    if name=='label':
        rect(data,0,0,64,64,(25,40,50))
        rect(data,1,2,63,62,(83,103,114))
        rect(data,3,6,61,58,(25,43,54))
        label(data,'LVT-1700',8,11,1,6)
    if name=='screen':
        rect(data,0,0,64,64,(12,29,38))
        rect(data,2,2,62,62,(35,68,80))
        rect(data,3,3,61,61,(11,30,40))
        # Permanent panel legend only: no invented live operating measurements.
        label(data,'LVT-1700',7,6,1,1)
        rect(data,6,17,58,18,(65,101,116))
        for x,y in ((7,23),(34,23),(7,41),(34,41)):
            rect(data,x,y,x+23,y+14,(32,60,72))
            rect(data,x+1,y+1,x+22,y+13,(14,34,44))
            rect(data,x+3,y+4,x+20,y+5,(77,108,121))
            rect(data,x+3,y+9,x+20,y+10,(58,86,101))
        rect(data,6,58,58,59,(65,101,116))
    png(out/(name+'.png'),N,N,data)
print('Generated original Leviathan component textures:',len(palette),'at',N,'px')
