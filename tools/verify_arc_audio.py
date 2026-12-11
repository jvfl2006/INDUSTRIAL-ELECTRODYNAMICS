#!/usr/bin/env python3
import json, sys, zipfile, struct
with zipfile.ZipFile(sys.argv[1]) as z:
    base='assets/industrialelectrodynamics/'
    defs=json.loads(z.read(base+'sounds.json'))
    for name,count in {'arc_snap':4,'arc_impact':4,'arc_tail':3,'arc_sustain':3,'corona_hiss':3}.items():
        assert len(defs[name]['sounds'])==count,name
        for item in defs[name]['sounds']:
            path=base+'sounds/'+item['name'].split(':')[1]+'.ogg'
            data=z.read(path);p=data.index(b'\x01vorbis')
            assert data.startswith(b'OggS') and data[p+11]==1 and struct.unpack_from('<I',data,p+12)[0]==44100,path
            assert len(data)>1000,path
    print('17 original mono 44.1 kHz arc assets verified in packaged JAR')
