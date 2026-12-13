#!/usr/bin/env python3
"""Deterministic original LVT-1700 Minecraft geometry; art dimensions only.
Generates a segmented mesh binary, texture atlas and optional OBJ inspection files.
No HBM assets are used. Only Python standard library is required."""
import argparse, gzip, math, random, struct, zlib
from collections import defaultdict
from pathlib import Path
from generate_leviathan_study import Mesh

AX=5.5
SECTIONS=[('bearing_0',0,3,1),('hp_ip',3,11,7),('bearing_1',11,13,12),
          ('lp_a',13,21,17),('bearing_2',21,23,22),('lp_b',23,31,27),
          ('bearing_3',31,33,32),('lp_c',33,41,37),('bearing_4',41,43,41)]
MATERIALS=[
 ('paint',(55,86,111)),('flange',(104,119,129)),('steel',(160,174,183)),
 ('base',(48,57,65)),('bolt',(86,91,97)),('bronze',(155,112,61)),
 ('guard',(207,154,40)),('blade',(185,199,206)),('stator',(100,117,129)),
 ('insulation',(137,145,149)),('black',(29,38,43)),('red',(159,53,44)),
 ('plate_hp',(31,47,59)),('plate_a',(31,47,59)),('plate_b',(31,47,59)),
 ('plate_c',(31,47,59)),('plate_main',(31,47,59)),('green',(48,171,111))]
MAT={name:i for i,(name,_) in enumerate(MATERIALS)}
# Tiny original industrial labels, engraved rather than a copied manufacturer brand.
GLYPHS={'A':[14,17,17,31,17,17,17],'B':[30,17,17,30,17,17,30],
'C':[14,17,16,16,16,17,14],'D':[30,17,17,17,17,17,30],
'E':[31,16,16,30,16,16,31],'H':[17,17,17,31,17,17,17],
'I':[31,4,4,4,4,4,31],'L':[16,16,16,16,16,16,31],
'N':[17,25,21,19,17,17,17],'P':[30,17,17,30,16,16,16],
'T':[31,4,4,4,4,4,4],'V':[17,17,17,17,17,10,4],
'0':[14,17,19,21,25,17,14],'1':[4,12,4,4,4,4,14],
'7':[31,1,2,4,8,8,8],'-':[0,0,0,31,0,0,0],
'/':[1,2,2,4,8,8,16],' ':[0]*7}
def png(path,w,h,pixels):
    def chunk(name,data):
        return struct.pack('>I',len(data))+name+data+struct.pack('>I',zlib.crc32(name+data)&0xffffffff)
    rows=b''.join(b'\0'+bytes(pixels[y*w*3:(y+1)*w*3]) for y in range(h))
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',w,h,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(rows,9))+chunk(b'IEND',b''))
def atlas(path):
    size=64;w=512;h=256;data=bytearray(w*h*3)
    for idx,(name,base) in enumerate(MATERIALS):
        ox=(idx%8)*size;oy=(idx//8)*size;rng=random.Random(831+idx)
        for y in range(size):
            for x in range(size):
                grain=rng.randint(-3,3)+(int(3*math.sin(y*.7)) if name in ('steel','blade','flange','bolt') else 0)
                edge=-9 if x in (0,63) or y in (0,63) else 0
                at=((oy+y)*w+ox+x)*3
                data[at:at+3]=bytes(max(0,min(255,c+grain+edge)) for c in base)
        label={'plate_hp':'HP/IP','plate_a':'LP-A','plate_b':'LP-B','plate_c':'LP-C','plate_main':'LVT-1700'}.get(name)
        if label:
            scale=1 if len(label)>6 else 2;left=(64-len(label)*6*scale)//2;top=(64-7*scale)//2
            for i,ch in enumerate(label):
                for y,row in enumerate(GLYPHS.get(ch,[0]*7)):
                    for x in range(5):
                        if row&(1<<(4-x)):
                            for dy in range(scale):
                                for dx in range(scale):
                                    at=((oy+top+y*scale+dy)*w+ox+left+i*6*scale+x*scale+dx)*3
                                    data[at:at+3]=bytes((216,228,235))
    png(path,w,h,data)
def select(m,g,mat):m.select(g,mat)
def box(m,g,mat,x0,x1,y0,y1,z0,z1):
    if x1>x0 and y1>y0 and z1>z0:select(m,g,mat);m.box(x0,x1,y0,y1,z0,z1)
def dot(a,b):return sum(x*y for x,y in zip(a,b))
def sub(a,b):return tuple(x-y for x,y in zip(a,b))
def cross(a,b):return (a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0])
def unit(a):
    n=math.sqrt(dot(a,a))
    return tuple(x/n for x in a) if n>1e-10 else (0,1,0)
def tube(m,g,mat,a,b,r,n=24,inner=0):
    select(m,g,mat);axis=unit(sub(b,a));basis=unit(cross(axis,(0,1,0) if abs(axis[1])<.9 else (1,0,0)));other=cross(axis,basis)
    def ring(c,rad):
        return [tuple(c[k]+rad*(basis[k]*math.cos(i*2*math.pi/n)+other[k]*math.sin(i*2*math.pi/n)) for k in range(3)) for i in range(n)]
    ra,rb=ring(a,r),ring(b,r)
    if inner:ia,ib=ring(a,inner),ring(b,inner)
    for i in range(n):
        j=(i+1)%n
        m.polygon([ra[i],ra[j],rb[j],rb[i]])
        if inner:
            m.polygon([ib[i],ib[j],ia[j],ia[i]])
            m.polygon([ia[i],ia[j],ra[j],ra[i]])
            m.polygon([rb[i],rb[j],ib[j],ib[i]])
        else:
            m.polygon([a,ra[j],ra[i]])
            m.polygon([b,rb[i],rb[j]])
def shell(m,g,mat,a,b,r,inner,start,stop,n):
    select(m,g,mat)
    count=max(1,math.ceil((b-a)/1.3))
    def point(x,rad,theta):return (x,AX+rad*math.cos(theta),AX+rad*math.sin(theta))
    for i in range(n):
        t=start+(stop-start)*i/n;u=start+(stop-start)*(i+1)/n
        for j in range(count):
            x=a+(b-a)*j/count;xx=a+(b-a)*(j+1)/count
            m.polygon([point(x,r,t),point(x,r,u),point(xx,r,u),point(xx,r,t)])
            if inner:m.polygon([point(xx,inner,t),point(xx,inner,u),point(x,inner,u),point(x,inner,t)])
        if inner:
            m.polygon([point(a,inner,t),point(a,inner,u),point(a,r,u),point(a,r,t)])
            m.polygon([point(b,r,t),point(b,r,u),point(b,inner,u),point(b,inner,t)])
    if inner and stop-start<2*math.pi-1e-8:
        for theta,reverse in ((start,True),(stop,False)):
            q=[point(a,inner,theta),point(a,r,theta),point(b,r,theta),point(b,inner,theta)]
            m.polygon(q[::-1] if reverse else q)
def bolt(m,g,x,y,z,n=12):
    tube(m,g,'flange',(x,y,z),(x,y+.035,z),.105,n)
    tube(m,g,'bolt',(x,y+.035,z),(x,y+.135,z),.077,6)
def foundation(m,a,b,lod):
    for z in (1.15,8.85):
        box(m,'outside_foundation','base',a,b,.05,.7,z,z+1)
        box(m,'outside_foundation','flange',a,b,.66,.82,z-.05,z+1.05)
    for x in range(math.ceil(a),math.ceil(b)):
        if x%2==0:
            box(m,'outside_crossbeam','base',x,min(b,x+.48),.15,.82,1.15,9.85)
            if lod==0:
                for z in (1.4,9.6):bolt(m,'outside_anchor',x+.22,.82,z)
def shaft(m,a,b,n):
    select(m,'rotating_shaft','steel');m.shell(a,b,.43,n=n)
    for x in (a+.08,b-.13):
        select(m,'rotating_shaft','flange');m.shell(x,x+.05,.47,n=n)
def header(m,a,b,n):
    start=max(a,9);end=min(b,37)
    if end>start:
        tube(m,'outside_header','insulation',(start,10.25,AX),(end,10.25,AX),.32,n)
        for x in (start,end-.08):
            tube(m,'outside_header_flange','flange',(x,10.25,AX),(x+.08,10.25,AX),.4,n)
        if a>=13 and b-a>=8:
            x=(start+end)/2
            box(m,'cover_header_bracket','base',x-.12,x+.12,9.53,10.03,AX-.25,AX+.25)
def bearing(m,label,a,b,anchor,lod,n):
    x=(a+b)/2
    box(m,'outside_bearing_base','flange',max(a,x-1),min(b,x+1),.82,1.02,2.05,8.95)
    box(m,'outside_pedestal','base',x-.75,x+.75,1.02,4.82,4.45,6.55)
    box(m,'outside_pedestal','flange',x-.9,x+.9,4.45,4.82,4.28,6.72)
    shell(m,'outside_bearing_housing','paint',x-.7,x+.7,.94,.48,math.pi/2,3*math.pi/2,n)
    shell(m,'cover_bearing_housing','paint',x-.7,x+.7,.94,.48,-math.pi/2,math.pi/2,n)
    for z in (AX-.96,AX+.96):
        box(m,'outside_bearing_flange','flange',x-.78,x+.78,5.36,5.51,z-.16,z+.16)
        for k in range(3 if lod<2 else 1):
            bolt(m,'cover_bearing_fasteners',x-.5+k*.5,5.51,z)
    for dx in (-.72,.65):
        tube(m,'rotating_collar','bronze',(x+dx,AX,AX),(x+dx+.08,AX,AX),.64,n,.43)
    tube(m,'outside_oil_line','bronze',(x,4.45,6.4),(x,3.7,6.85),.075,12)
    tube(m,'outside_oil_line','bronze',(x,3.7,6.85),(x,1.1,6.85),.075,12)
    if label in ('bearing_0','bearing_4'):
        direction=-1 if label=='bearing_0' else 1
        cx=x+direction*.8
        lo=max(a,cx-.16);hi=min(b,cx+.16)
        if hi>lo:
            tube(m,'rotating_coupling','steel',(lo,AX,AX),(hi,AX,AX),.75,n,.43)
            for i in range(8 if lod<2 else 4):
                angle=i*2*math.pi/(8 if lod<2 else 4);yy=AX+.62*math.cos(angle);zz=AX+.62*math.sin(angle)
                tube(m,'rotating_coupling','bolt',(lo,yy,zz),(hi,yy,zz),.055,6)
        if label=='bearing_0':
            box(m,'outside_turning_gear','paint',.18,1.2,1.05,2.15,6.65,8.05)
            box(m,'outside_turning_gear','guard',.18,1.2,2.15,2.26,6.65,8.05)
            tube(m,'outside_turning_gear','steel',(.7,2.1,7.35),(.7,4.4,6.2),.13,12)
            box(m,'outside_nameplate','plate_main',.15,1.35,1.3,1.95,6.62,6.65)
        else:
            box(m,'outside_coupling_guard','guard',42.3,43,4.65,4.82,4.55,6.45)
            box(m,'outside_coupling_guard','guard',42.3,43,6.18,6.35,4.55,6.45)
def body(m,label,a,b,lod,n):
    lp=label.startswith('lp');r=4.1 if lp else 2.6;center=(a+b)/2
    shell(m,'outside_lower_casing','paint',a,b,r,r-.18,math.pi/2,3*math.pi/2,n)
    shell(m,'cover_upper_casing','paint',a,b,r,r-.18,-math.pi/2,math.pi/2,n)
    for x in (a+.04,b-.23):
        shell(m,'outside_end_flange','flange',x,x+.18,r+.12,r-.2,math.pi/2,3*math.pi/2,n)
        shell(m,'cover_end_flange','flange',x,x+.18,r+.12,r-.2,-math.pi/2,math.pi/2,n)
        # End diaphragm closes the casing around shaft, not a hollow floating pipe.
        shell(m,'outside_end_diaphragm','steel',x,x+.11,r-.18,.49,math.pi/2,3*math.pi/2,n)
        shell(m,'cover_end_diaphragm','steel',x,x+.11,r-.18,.49,-math.pi/2,math.pi/2,n)
    for i in range(3 if lod<2 else 2):
        x=a+1.1+(b-a-2.2)*i/(max(1,(3 if lod<2 else 2)-1))
        shell(m,'outside_rib','flange',x-.075,x+.075,r+.07,r-.025,math.pi/2,3*math.pi/2,n)
        shell(m,'cover_rib','flange',x-.075,x+.075,r+.07,r-.025,-math.pi/2,math.pi/2,n)
    for z in (AX-r,AX+r):
        box(m,'outside_split_flange','flange',a,b,AX-.14,AX+.045,z-.22,z+.22)
        for k in range((20,10,4,3,2)[lod]):
            count=(20,10,4,3,2)[lod]
            x=a+.23+(b-a-.46)*k/(count-1)
            if lod<4:bolt(m,'cover_flange_fasteners',x,AX+.045,z,n=12 if lod==0 else 6)
        for x in (a+.9,b-.9):
            zz=AX+math.copysign(r*.60,z-AX)
            box(m,'outside_support_plate','flange',x-.65,x+.65,.82,1.03,2.05,8.95)
            box(m,'outside_pedestal','base',x-.48,x+.48,1.03,AX-r*.75,zz-.42,zz+.42)
            box(m,'outside_support_flange','flange',x-.58,x+.58,AX-r*.8,AX-r*.75+.08,zz-.55,zz+.55)
    if lod<2:
        for x in (a+1.8,b-1.8):
            # Connected lifting lugs on the crown; rings have through-holes.
            yy=AX+r-.04
            box(m,'cover_lug_base','flange',x-.21,x+.21,yy-.1,yy+.1,AX-.26,AX+.26)
            tube(m,'cover_lug','guard',(x-.10,yy+.23,AX),(x+.10,yy+.23,AX),.21,16,.10)
    plate={'hp_ip':'plate_hp','lp_a':'plate_a','lp_b':'plate_b','lp_c':'plate_c'}[label]
    box(m,'outside_plate_mount','base',center-.82,center+.82,AX-.64,AX-.12,AX+r-.1,AX+r+.07)
    box(m,'outside_plate',plate,center-.72,center+.72,AX-.56,AX-.2,AX+r+.07,AX+r+.10)
    # Axial end seals and instrumentation, attached to the casing.
    for x in (a+.4,b-.4):
        tube(m,'outside_seal','bronze',(x-.10,AX,AX),(x+.10,AX,AX),.59,n,.43)
        if lod<2:
            tube(m,'outside_instrument','steel',(x,AX+r*.65,AX+r*.72),(x,AX+r*.72+.18,AX+r*.80),.055,12)
    if lp:
        # Open exhaust hood with visible ribbed sides and a bottom flange.
        z0=AX-r*.63;z1=AX+r*.63
        for z in (z0,z1-.16):box(m,'outside_exhaust_wall','paint',a+.4,b-.4,1.02,AX-r*.72,z,z+.16)
        for x in (a+.4,b-.56):box(m,'outside_exhaust_end','paint',x,x+.16,1.02,AX-r*.72,z0,z1)
        for x in (a+.4,center,b-.4):
            box(m,'outside_exhaust_rib','flange',x-.075,x+.075,1.02,AX-r*.72,z0-.06,z0+.15)
            box(m,'outside_exhaust_rib','flange',x-.075,x+.075,1.02,AX-r*.72,z1-.15,z1+.06)
        for lo,hi in ((a+.4,center-.4),(center+.4,b-.4)):
            box(m,'outside_exhaust_floor','flange',lo,hi,1.02,1.2,z0,z1)
        for lo,hi in ((z0,AX-.4),(AX+.4,z1)):
            box(m,'outside_exhaust_floor','flange',center-.4,center+.4,1.02,1.2,lo,hi)
        tube(m,'outside_exhaust_flange','flange',(center,1,AX),(center,1.28,AX),.48,n,.32)
        tube(m,'outside_distribution_branch','insulation',(center,AX+r-.1,AX),(center,10.25,AX),.37,n)
        tube(m,'outside_distribution_flange','flange',(center,AX+r-.08,AX),(center,AX+r+.06,AX),.46,n,.30)
    else:
        tube(m,'outside_inlet','insulation',(5.5,AX+r-.12,AX),(5.5,10.94,AX),.40,n)
        tube(m,'outside_inlet_flange','flange',(5.5,10.83,AX),(5.5,11,AX),.52,n,.36)
        tube(m,'outside_valve_body','paint',(5.5,8.75,AX),(5.5,9.55,AX),.62,n,.36)
        tube(m,'outside_valve_actuator','flange',(5.5,9.17,AX+.54),(5.5,9.17,AX+1.2),.27,n)
        tube(m,'valve_stem','steel',(5.5,9.17,AX+1.2),(5.5,9.17,AX+1.56),.10,n)
        box(m,'valve_stem','guard',5.22,5.78,9.0,9.34,AX+1.54,AX+1.73)
        tube(m,'outside_hp_discharge','insulation',(9,AX+r-.1,AX),(9,10.25,AX),.32,n)
    # Rows of original three-dimensional curved blades. LP flow is double-sided.
    rows=(10,8,4,3,2)[lod]
    for i in range(rows):
        x=a+.65+i*(b-a-1.3)/(rows-1)
        q=abs(x-center)/((b-a)/2) if lp else i/(rows-1)
        tip=r*(.48+.47*q);root=max(.72,tip*.51)
        select(m,'inside_rotating_discs','steel');m.shell(x-.135,x+.135,root,.39,n=n)
        count=(48+int(16*q)) if lod==0 else (24+int(8*q)) if lod==1 else (12,8,4)[lod-2]
        select(m,'inside_rotating_blades','blade')
        for j in range(count):
            m.blade(x,root,tip,j*2*math.pi/count,.27,.16 if x>center else -.16)
        # Alternative visual-only annular sweep for fast rotors; original blades remain intact.
        tube(m,'inside_rotating_sweep','blade',(x-.09,AX,AX),(x+.09,AX,AX),tip,max(12,n),root)
        if i<rows-1:
            sx=x+.32
            shell(m,'inside_stator_ring','stator',sx-.05,sx+.07,r-.19,r-.35,math.pi/2,3*math.pi/2,n)
            select(m,'inside_stationary_vanes','stator')
            # Lower stationary half stays in the inspection cutaway.
            for j in range(count//2):
                angle=math.pi/2+(j+.5)*math.pi/(count//2)
                m.blade(sx,root+.08,r-.22,angle,.22,-.09 if x>center else .09)
def build(section,lod):
    label,a,b,anchor=section;n=(48,24,12,8,6)[lod];m=Mesh()
    foundation(m,a,b,lod);shaft(m,a,b,n);header(m,a,b,n)
    if label.startswith('bearing'):bearing(m,label,a,b,anchor,lod,n)
    else:body(m,label,a,b,lod,n)
    assert all(math.isfinite(c) for v in m.vertices for c in v)
    assert all(a-1e-6<=v[0]<=b+1e-6 and 0<=v[1]<=11+1e-6 and 0<=v[2]<=11 for v in m.vertices),(label,lod)
    return m
def write_binary(m,path):
    groups=defaultdict(dict)
    for group,mat,indices in m.faces:
        v=[m.vertices[i-1] for i in indices]
        if len(v)==4:quads=[v]
        elif len(v)==3:quads=[v+[v[-1]]]
        else:quads=[[v[0],v[i],v[i+1],v[i+1]] for i in range(1,len(v)-1)]
        for quad in quads:
            normal=cross(sub(quad[1],quad[0]),sub(quad[2],quad[0]))
            if dot(normal,normal)<1e-18:continue
            # De-duplicate byte-identical oriented faces in the same animation/material group.
            # Winding, UV corner order and normal are part of the serialized key.
            face=struct.pack('>15f',*(x for p in quad for x in p),*unit(normal))
            groups[group,MAT[mat]][face]=None
    path.parent.mkdir(parents=True,exist_ok=True)
    with path.open('wb') as raw, gzip.GzipFile(fileobj=raw,mode='wb',mtime=0) as out:
        out.write(struct.pack('>II',0x4c565431,len(groups)))
        for (group,mat),quads in groups.items():
            name=group.encode('ascii');out.write(struct.pack('>H',len(name))+name)
            out.write(struct.pack('>BI',mat,len(quads)))
            for face in quads:
                out.write(face)
    return sum(len(v) for v in groups.values())
def main():
    p=argparse.ArgumentParser();p.add_argument('--output',type=Path,required=True);p.add_argument('--obj',type=Path);a=p.parse_args()
    root=a.output/'assets/industrialelectrodynamics'
    atlas(root/'textures/leviathan/material_atlas.png')
    terrain=root/'textures/block/leviathan_terrain_atlas.png'
    terrain.parent.mkdir(parents=True,exist_ok=True)
    terrain.write_bytes((root/'textures/leviathan/material_atlas.png').read_bytes())
    totals=[0]*5
    for section in SECTIONS:
        for lod in range(5):
            m=build(section,lod);totals[lod]+=write_binary(m,root/'leviathan/mesh'/f'{section[0]}_{lod}.bin.gz')
            if a.obj and lod==0:
                # Existing Mesh.write uses the source palette, so supply the new
                # original material colors as its palette for offline OBJ export.
                import generate_leviathan_study as study
                study.PALETTE.update({k:tuple(c/255 for c in rgb) for k,rgb in MATERIALS})
                m.write(a.obj/(section[0]+'.obj'))
    assert all(a>b for a,b in zip(totals,totals[1:])),totals
    print('LVT segmented quads (high/medium/low/distant/silhouette):',totals)
if __name__=='__main__':main()
