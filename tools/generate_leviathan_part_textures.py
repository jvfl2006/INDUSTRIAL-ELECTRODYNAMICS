#!/usr/bin/env python3
"""Original procedural material textures for Leviathan construction models."""
from pathlib import Path
import random, math, sys
from generate_leviathan_runtime import png
out=Path(sys.argv[1])/'assets/industrialelectrodynamics/textures/block/leviathan_parts'
palette={'paint':(47,76,101),'dark':(35,45,54),'steel':(140,155,166),'edge':(83,96,108),
'bronze':(153,109,62),'guard':(204,155,39),'black':(19,30,38),'screen':(13,34,43),
'green':(42,185,112),'red':(190,48,43),'label':(33,50,60),'vent':(32,42,51)}
for i,(name,base) in enumerate(palette.items()):
    rng=random.Random(721+i);n=32;data=[]
    for y in range(n):
        for x in range(n):
            shade=rng.randint(-3,3)
            if name in ('steel','edge','bronze'):shade+=round(4*math.sin(y*1.5))
            if x==0 or y==0:shade+=9
            if x==31 or y==31:shade-=12
            col=tuple(max(0,min(255,c+shade)) for c in base)
            if name=='vent' and 3<=x<=28 and y%5 in (1,2):col=(10,17,22)
            if name=='screen':
                if x in (2,29) or y in (2,29):col=(49,89,105)
                if 5<=x<=26 and y in (7,15,23):col=(35,69,80)
                if 5<=x<=23 and 19<=y<=21:col=(32,78,86)
                if 5<=x<=16 and 19<=y<=21:col=(74,198,147)
                if 5<=x<=26 and y==13-round(3*math.sin(x*.46)):col=(97,205,200)
                if 5<=x<=12 and 5<=y<=6:col=(181,222,230)
            if name=='label' and 5<=x<=26 and y in (9,10,15,16,22):col=(162,185,194)
            data.extend(col)
    png(out/(name+'.png'),n,n,data)
print('Generated original Leviathan component textures:',len(palette))
