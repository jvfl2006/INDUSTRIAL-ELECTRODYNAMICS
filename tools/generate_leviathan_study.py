#!/usr/bin/env python3
"""Original game-space Leviathan mesh study. Run with Python 3; output OBJ/MTL.
Not a Minecraft renderer or a real equipment design. Coordinates are blocks."""
import math
import argparse
from pathlib import Path
from collections import Counter

AXIS=5.5
PALETTE={'paint':(.15,.27,.38),'flange':(.37,.44,.49),'steel':(.62,.67,.71),
         'base':(.19,.23,.28),'bolt':(.27,.30,.33),'bronze':(.53,.37,.20),
         'guard':(.77,.55,.12),'blade':(.72,.76,.79),'stator':(.39,.47,.52)}
class Mesh:
    def __init__(self):
        self.vertices=[];self.faces=[];self.group='base';self.material='base'
    def select(self,group,material):
        self.group=group;self.material=material
    def polygon(self,points):
        n=len(self.vertices)+1
        self.vertices.extend(points)
        self.faces.append((self.group,self.material,tuple(range(n,n+len(points)))))
    def box(self,x0,x1,y0,y1,z0,z1):
        p=[(x0,y0,z0),(x1,y0,z0),(x1,y1,z0),(x0,y1,z0),
           (x0,y0,z1),(x1,y0,z1),(x1,y1,z1),(x0,y1,z1)]
        for f in ((3,2,1,0),(4,5,6,7),(0,1,5,4),(3,7,6,2),(0,4,7,3),(1,2,6,5)):
            self.polygon([p[i] for i in f])
    def shell(self,x0,x1,r,inner=0,start=0,stop=2*math.pi,n=48,y=AXIS,z=AXIS):
        def point(x,rad,a):return (x,y+rad*math.cos(a),z+rad*math.sin(a))
        for i in range(n):
            a=start+(stop-start)*i/n;b=start+(stop-start)*(i+1)/n
            self.polygon([point(x0,r,a),point(x0,r,b),point(x1,r,b),point(x1,r,a)])
            if inner:
                self.polygon([point(x1,inner,a),point(x1,inner,b),point(x0,inner,b),point(x0,inner,a)])
                self.polygon([point(x0,inner,a),point(x0,inner,b),point(x0,r,b),point(x0,r,a)])
                self.polygon([point(x1,r,a),point(x1,r,b),point(x1,inner,b),point(x1,inner,a)])
            else:
                self.polygon([(x0,y,z),point(x0,r,b),point(x0,r,a)])
                self.polygon([(x1,y,z),point(x1,r,a),point(x1,r,b)])
        if inner and stop-start<2*math.pi-1e-8:
            for a,reverse in ((start,True),(stop,False)):
                points=[point(x0,inner,a),point(x0,r,a),point(x1,r,a),point(x1,inner,a)]
                self.polygon(points[::-1] if reverse else points)
    def blade(self,x,r0,r1,a,chord,twist):
        # Sculpted, tapered visual blades: four span sections, closed surface.
        rings=[]
        for i in range(5):
            q=i/4;r=r0+(r1-r0)*q;c=chord*(1-.45*q)
            angle=a+twist*q
            ring=[]
            for j in range(8):
                phi=j*2*math.pi/8
                axial=x+c*.5*math.cos(phi)
                theta=angle+(c*.17*math.sin(phi)+.13*c*math.sin(phi)**2)/r
                ring.append((axial,AXIS+r*math.cos(theta),AXIS+r*math.sin(theta)))
            rings.append(ring)
        self.polygon(rings[0][::-1]);self.polygon(rings[-1])
        for k in range(4):
            for j in range(8):
                jj=(j+1)%8
                self.polygon([rings[k][j],rings[k][jj],rings[k+1][jj],rings[k+1][j]])
    def write(self,target):
        target.parent.mkdir(parents=True,exist_ok=True)
        mtl=target.with_suffix('.mtl')
        mtl.write_text(''.join(f'newmtl {k}\nKd {v[0]} {v[1]} {v[2]}\nKa 0.1 0.1 0.1\nKs 0.2 0.2 0.2\nNs 24\n\n' for k,v in PALETTE.items()))
        with target.open('w') as f:
            f.write(f'mtllib {mtl.name}\n')
            for v in self.vertices:f.write('v %.6f %.6f %.6f\n'%v)
            previous=None
            for group,mat,indices in self.faces:
                if previous!=(group,mat):f.write(f'g {group}\nusemtl {mat}\n');previous=group,mat
                f.write('f '+' '.join(map(str,indices))+'\n')
def build(inspection=False):
    m=Mesh()
    m.select('foundation','base')
    for z in (1.1,8.9):m.box(0,43,0,.65,z,z+1)
    for x in range(0,43,2):m.box(x,min(x+.5,43),.65,1,1.1,9.9)
    m.select('main_shaft','steel');m.shell(0,43,.43,n=48)
    for i,x in enumerate((1.5,12,22,32,42)):
        m.select(f'bearing_{i}_pedestal','base');m.box(x-.72,x+.72,1,4.8,4.6,6.4)
        m.select(f'bearing_{i}_housing','paint');m.shell(x-.75,x+.75,.92,.49,n=48)
        m.select(f'bearing_{i}_collar','bronze');m.shell(x-.85,x-.7,.66,.44,n=48)
        m.select(f'coupling_{i}','steel');m.shell(x+.8,min(x+1,43),.65,.4,n=48)
    for label,a,b,r,lp in [('hp_ip',3,11,2.6,False),('lp_a',13,21,4.1,True),('lp_b',23,31,4.1,True),('lp_c',33,41,4.1,True)]:
        # Lower half is always present; upper half omitted in the inspection export.
        m.select(label+'_lower_casing','paint');m.shell(a,b,r,r-.16,math.pi/2,3*math.pi/2)
        if not inspection:
            m.select(label+'_upper_casing','paint');m.shell(a,b,r,r-.16,-math.pi/2,math.pi/2)
        m.select(label+'_pedestals','base')
        for x in (a+.8,b-.8):
            for z in (AXIS-r*.6,AXIS+r*.6):
                m.box(x-.45,x+.45,1,AXIS-r*.75,z-.5,z+.5)
        m.select(label+'_split_flange','flange')
        for z in (AXIS-r,AXIS+r):
            m.box(a,b,AXIS-.14,AXIS+.04,z-.22,z+.22)
            m.select(label+'_fasteners','bolt')
            for k in range(16):
                x=a+.25+(b-a-.5)*k/15
                m.box(x-.07,x+.07,AXIS+.04,AXIS+.15,z-.08,z+.08)
            m.select(label+'_split_flange','flange')
        m.select(label+'_end_flanges','flange')
        for x in (a,b-.2):
            m.shell(x,x+.2,r+.12,r-.17,math.pi/2,3*math.pi/2)
            if not inspection:m.shell(x,x+.2,r+.12,r-.17,-math.pi/2,math.pi/2)
        if inspection:
            for i in range(8):
                x=a+.75+i*(b-a-1.5)/7
                q=abs((x-(a+b)/2)/((b-a)/2)) if lp else i/7
                tip=r*(.45+.46*q);root=max(.7,tip*.53)
                m.select(label+'_rotor','steel');m.shell(x-.12,x+.12,root,.39,n=48)
                m.select(label+'_rotor','blade')
                count=32+int(16*q)
                for j in range(count):m.blade(x,root,tip,j*2*math.pi/count,.26,.14 if x>(a+b)/2 else -.14)
                if i<7:
                    m.select(label+'_stator','stator')
                    # Lower stationary ring leaves inspection view open.
                    m.shell(x+.35,x+.48,r-.18,r-.35,math.pi/2,3*math.pi/2)
        if lp:
            m.select(label+'_exhaust','flange');m.box(a+.4,b-.4,1,AXIS-r*.8,AXIS-r*.64,AXIS+r*.64)
    return m
def check(m):
    assert m.vertices and m.faces
    assert all(math.isfinite(c) for v in m.vertices for c in v)
    assert all(0<=v[0]<=43 and 0<=v[1]<=11 and 0<=v[2]<=11 for v in m.vertices)
    groups=Counter(g for g,_,_ in m.faces)
    assert 'main_shaft' in groups and all(g+'_lower_casing' in groups for g in ('hp_ip','lp_a','lp_b','lp_c'))
    return len(m.vertices),len(m.faces),len(groups)
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('--output',type=Path,default=Path('build/leviathan-study'));a=p.parse_args()
    for name,inspection in [('closed',False),('inspection',True)]:
        m=build(inspection);print(name,check(m));m.write(a.output/(name+'.obj'))
