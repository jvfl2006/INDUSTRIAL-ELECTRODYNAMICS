#!/usr/bin/env python3
"""Build-only IF97 sample table for a virtual HBM compatibility profile.
Not HBM's native pressures, not equipment design, not a certified steam cycle.
Only numerical outputs are shipped; the GPL Python package is not bundled."""
import math
import argparse
from pathlib import Path
from iapws import IAPWS97

def generate():
    # Nominal pressure assignments are gameplay decisions. Steam temperatures
    # match the HBM categories. Spent vapor is a virtual wet-vapor boundary.
    grades=['ULTRA','SUPER','DENSE','NORMAL','SPENT']
    states=[IAPWS97(P=16,T=873.15),IAPWS97(P=5,T=723.15),
            IAPWS97(P=1,T=573.15),IAPWS97(P=.1,T=373.15),
            IAPWS97(P=.01,x=.95)]
    rows=['# IAPWS-IF97 via iapws 1.5.5; game-assigned states; nominal profile v1',
          '# kg per equivalent mass unit: one water mB = 0.001 kg = 100 units',
          'mass=0.00001']
    def values(a):
        return [a.P*1e6,a.T,a.h*1000,a.s*1000]
    for i in range(4):
        a,b=states[i:i+2]
        ideal=IAPWS97(P=b.P,s=a.s)
        assert a.P>b.P and a.h>=b.h>=ideal.h and b.s>=a.s,(grades[i],a.h,b.h,ideal.h,a.s,b.s)
        row=values(a)+values(b)+[ideal.h*1000,.85,.98]
        assert all(math.isfinite(x) for x in row)
        rows.append(grades[i]+','+','.join(format(x,'.17g') for x in row))
    return '\n'.join(rows)+'\n'
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('--output',type=Path,default=Path('build/leviathan-profile/steam-profile.csv'));a=p.parse_args()
    out=generate();a.output.parent.mkdir(parents=True,exist_ok=True);a.output.write_text(out);print(out,end='')
