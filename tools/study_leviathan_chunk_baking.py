#!/usr/bin/env python3
"""Offline geometry partition experiment. Does not register a runtime renderer.

Use the same source faces and UV convention as the existing entity renderer.
Retain all static faces (including inspection-relevant interiors); exclude
covers, valve stems and rotating pieces from the static set.
Split into 16^3 chunk sections, not merely horizontal chunks.
"""
import argparse
import collections
import itertools
import json
import math
from pathlib import Path
from generate_leviathan_runtime import SECTIONS, build, MAT, cross, sub, dot, unit

EPS=1e-9

def static(group):
    return not group.startswith(("cover_", "rotating_", "inside_rotating_", "valve_stem"))

def rotate(v, turns):
    x,y,z=v
    return ((x,y,z),(11-z,y,x),(43-x,y,11-z),(z,y,43-x))[turns]

def direction(v, turns):
    x,y,z=v
    return ((x,y,z),(-z,y,x),(-x,y,-z),(z,y,-x))[turns]

def area(tri):
    n=cross(sub(tri[1][:3],tri[0][:3]),sub(tri[2][:3],tri[0][:3]))
    return .5*math.sqrt(dot(n,n))

def triangles(vertices):
    if len(vertices)==4:
        quads=[vertices]
    elif len(vertices)==3:
        quads=[vertices+[vertices[-1]]]
    else:
        quads=[[vertices[0],vertices[i],vertices[i+1],vertices[i+1]] for i in range(1,len(vertices)-1)]
    for q in quads:
        n=cross(sub(q[1],q[0]),sub(q[2],q[0]))
        if dot(n,n)<1e-18:
            continue
        uv=((0,1),(1,1),(1,0),(0,0))
        verts=[tuple(p)+uv[i] for i,p in enumerate(q)]
        for indices in ((0,1,2),(2,3,0)):
            tri=[verts[i] for i in indices]
            if area(tri)>EPS:
                yield tri,unit(n)

def clip(poly, axis, boundary, keep_upper):
    if not poly:
        return []
    out=[]
    def inside(v):
        return v[axis]>=boundary if keep_upper else v[axis]<=boundary
    a=poly[-1]
    ia=inside(a)
    for b in poly:
        ib=inside(b)
        if ia!=ib:
            t=(boundary-a[axis])/(b[axis]-a[axis])
            v=[x+(y-x)*t for x,y in zip(a,b)]
            v[axis]=boundary
            out.append(tuple(v))
        if ib:
            out.append(b)
        a,ia=b,ib
    return out

def span(tri,axis):
    lo=min(v[axis] for v in tri)
    hi=max(v[axis] for v in tri)
    first=math.floor(lo/16)
    last=first if hi==lo else max(first,math.ceil(hi/16)-1)
    return range(first,last+1)

def partition(tri):
    for cell in itertools.product(*(span(tri,i) for i in range(3))):
        poly=tri
        for axis,c in enumerate(cell):
            poly=clip(poly,axis,c*16,True)
            poly=clip(poly,axis,(c+1)*16,False)
            if len(poly)<3:
                break
        for i in range(1,len(poly)-1):
            piece=[poly[0],poly[i],poly[i+1]]
            if area(piece)>EPS:
                yield cell,piece

def source(lod):
    records=[]
    dynamic=0
    for section in SECTIONS:
        mesh=build(section,lod)
        for group,mat,indices in mesh.faces:
            vertices=[mesh.vertices[i-1] for i in indices]
            for tri,n in triangles(vertices):
                if not static(group):
                    dynamic+=1
                    continue
                records.append((section[0],group,MAT[mat],tri,n))
    return records,dynamic

def audit(records,turns,offset):
    buckets=collections.Counter()
    original=0.
    split=0.
    pieces=0
    crossings=0
    for section,group,material,tri,normal in records:
        world=[]
        for v in tri:
            p=rotate(v[:3],turns)
            world.append(tuple(p[i]+offset[i] for i in range(3))+v[3:])
        expected=area(world)
        original+=expected
        transformed_normal=direction(normal,turns)
        actual=0.
        touched=set()
        for cell,piece in partition(world):
            a=area(piece)
            actual+=a
            buckets[cell]+=1
            pieces+=1
            touched.add(cell)
            for v in piece:
                assert all(cell[i]*16-EPS<=v[i]<=(cell[i]+1)*16+EPS for i in range(3)),(cell,v)
                assert -EPS<=v[3]<=1+EPS and -EPS<=v[4]<=1+EPS,v
            n=cross(sub(piece[1][:3],piece[0][:3]),sub(piece[2][:3],piece[0][:3]))
            # Preserve winding relative to the original triangle; mesh normals are unchanged.
            original_cross=cross(sub(world[1][:3],world[0][:3]),sub(world[2][:3],world[0][:3]))
            assert dot(n,original_cross)>0,(section,group,cell)
            assert abs(dot(transformed_normal,transformed_normal)-1)<1e-6
        if len(touched)>1:
            crossings+=1
        assert abs(expected-actual)<=max(2e-8,expected*1e-8),(section,group,expected,actual)
        split+=actual
    assert abs(original-split)<=max(1e-5,original*1e-8)
    return dict(turns=turns,offset=offset,source_triangles=len(records),pieces=pieces,
                crossing_triangles=crossings,sections=len(buckets),area_before=original,area_after=split,
                largest_section_triangles=max(buckets.values(),default=0))

def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("--output",type=Path,required=True)
    parser.add_argument("--lod",type=int,choices=range(5),default=1)
    args=parser.parse_args()
    records,dynamic=source(args.lod)
    # Include negative coordinates, near-boundary placement, and vertical-section crossings.
    offsets=((0,64,0),(15,79,15),(-17,-1,-9),(7,71,13))
    reports=[audit(records,t,o) for t in range(4) for o in offsets]
    report=dict(lod=args.lod,static_triangles=len(records),dynamic_triangles=dynamic,cases=reports)
    args.output.parent.mkdir(parents=True,exist_ok=True)
    args.output.write_text(json.dumps(report,indent=2)+"\n")
    for r in reports:
        print("IED_LEVIATHAN_CHUNK_PARTITION",json.dumps(r,separators=(",",":")))
    print("IED_LEVIATHAN_CHUNK_PARTITION_PASS",len(reports),"cases",args.lod)

if __name__=="__main__":
    main()
