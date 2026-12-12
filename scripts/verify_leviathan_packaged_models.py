"""Audit packaged construction assets and every runtime mesh, not artistic approval."""
from pathlib import Path
from zipfile import ZipFile
import gzip
import json
import math
import struct
import zlib

ROLES = 'supervisor foundation bearing hp_body lp_body hp_rotor lp_rotor coupling inlet exhaust'.split()
SECTIONS = {'bearing_0': (0, 3), 'hp_ip': (3, 11), 'bearing_1': (11, 13),
            'lp_a': (13, 21), 'bearing_2': (21, 23), 'lp_b': (23, 31),
            'bearing_3': (31, 33), 'lp_c': (33, 41), 'bearing_4': (41, 43)}
NS = 'assets/industrialelectrodynamics/'
FACES = set('down up north south west east'.split())

def png_size(data):
    assert data[:8] == b'\x89PNG\r\n\x1a\n'
    p = 8
    size = None
    compressed = bytearray()
    while p < len(data):
        length, kind = struct.unpack_from('>I4s', data, p)
        body = data[p+8:p+8+length]
        assert len(body) == length
        assert zlib.crc32(kind+body) & 0xffffffff == struct.unpack_from('>I', data, p+8+length)[0]
        p += 12+length
        if kind == b'IHDR':
            w, h, depth, color, compression, filtering, interlace = struct.unpack('>IIBBBBB', body)
            assert depth == 8 and color == 2 and (compression, filtering, interlace) == (0, 0, 0)
            size = (w,h)
        elif kind == b'IDAT':
            compressed.extend(body)
        elif kind == b'IEND':
            assert length == 0 and p == len(data)
            break
    assert size and kind == b'IEND'
    w,h = size
    raw = zlib.decompress(compressed)
    assert len(raw) == h*(w*3+1)
    assert all(raw[i] <= 4 for i in range(0,len(raw),w*3+1))
    return size

def mesh(data, section):
    data = gzip.decompress(data)
    magic, groups = struct.unpack_from('>II', data)
    assert magic == 0x4c565431 and 0 < groups <= 512
    p, total = 8, 0
    seen = set()
    names = set()
    lo, hi = SECTIONS[section]
    for _ in range(groups):
        length = struct.unpack_from('>H',data,p)[0]
        p += 2
        name = data[p:p+length].decode('ascii')
        p += length
        material, count = struct.unpack_from('>BI',data,p)
        p += 5
        assert name and (name,material) not in seen and material < 18 and count > 0
        seen.add((name,material))
        names.add(name)
        assert p+count*60 <= len(data)
        for q in struct.iter_unpack('>15f',data[p:p+count*60]):
            assert all(math.isfinite(v) for v in q)
            for i in range(0,12,3):
                x,y,z = q[i:i+3]
                assert lo-1e-5 <= x <= hi+1e-5 and -1e-5 <= y <= 11+1e-5 and -1e-5 <= z <= 11+1e-5
            a = [q[3+i]-q[i] for i in range(3)]
            b = [q[6+i]-q[i] for i in range(3)]
            cross = (a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0])
            mag = math.sqrt(sum(v*v for v in cross))
            assert mag > 1e-9, (section,name,'degenerate face')
            assert abs(sum(v*v for v in q[12:])-1) < 1e-4
            assert sum(cross[i]*q[12+i] for i in range(3))/mag > .999, (section,name,'normal')
        p += count*60
        total += count
    assert p == len(data)
    required = {'outside_foundation','rotating_shaft'}
    if section.startswith('bearing'):
        required |= {'outside_pedestal','outside_bearing_housing','cover_bearing_housing'}
    else:
        required |= {'outside_lower_casing','cover_upper_casing','inside_rotating_blades','inside_rotating_sweep','inside_rotating_discs','inside_stator_ring'}
    assert required <= names, (section,required-names)
    return total

jars = list(Path('build/libs').glob('*-all.jar'))
assert len(jars)==1,jars
with ZipFile(jars[0]) as jar:
    names = set(jar.namelist())
    checked_textures = set()
    for role in ROLES:
        model = json.loads(jar.read(NS+'models/block/leviathan_'+role+'.json'))
        assert model.get('parent') != 'minecraft:block/cube_all',role
        assert len(model.get('elements',[])) >= 12,role
        textures = model['textures']
        for key,value in textures.items():
            assert value.startswith('industrialelectrodynamics:block/leviathan_parts/'),(role,key,value)
            texture = NS+'textures/'+value.split(':')[1]+'.png'
            if texture not in checked_textures:
                w,h = png_size(jar.read(texture))
                assert w == h and w >= 32 and w & (w-1) == 0,texture
                checked_textures.add(texture)
        for e in model['elements']:
            assert len(e['from']) == len(e['to']) == 3
            assert all(math.isfinite(a) and math.isfinite(b) and 0 <= a < b <= 16 for a,b in zip(e['from'],e['to'])),(role,e)
            assert e['faces'] and set(e['faces']) <= FACES
            for f in e['faces'].values():
                assert f['texture'].startswith('#') and f['texture'][1:] in textures
                uv = f.get('uv')
                if uv is not None:
                    assert len(uv)==4 and all(math.isfinite(x) and 0<=x<=16 for x in uv)
                    assert uv[0]!=uv[2] and uv[1]!=uv[3]
        item=json.loads(jar.read(NS+'models/item/leviathan_'+role+'.json'))
        assert item['parent']=='industrialelectrodynamics:block/leviathan_'+role,role
    assert png_size(jar.read(NS+'textures/leviathan/material_atlas.png')) == (512,256)
    totals = [0]*5
    for section in SECTIONS:
        counts = [mesh(jar.read(NS+'leviathan/mesh/'+section+'_'+str(lod)+'.bin.gz'),section) for lod in range(5)]
        assert all(a>=b for a,b in zip(counts,counts[1:])) and counts[0]>counts[-1], (section,counts)
        for lod,count in enumerate(counts):
            totals[lod] += count
    print('PACKAGED LEVIATHAN PASS: 10 component models,',len(checked_textures),'original PNGs, 45 runtime meshes; faces per LOD:',totals)
    print('Structural asset verification only; artistic and operational certification remain separate.')
