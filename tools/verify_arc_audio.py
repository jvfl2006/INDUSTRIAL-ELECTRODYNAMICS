#!/usr/bin/env python3
import json, sys, zipfile, struct
with zipfile.ZipFile(sys.argv[1]) as z:
    base='assets/industrialelectrodynamics/'
    defs=json.loads(z.read(base+'sounds.json'))
    for name,count in {'arc_snap':6,'arc_impact':6,'arc_tail':5,'arc_sustain':6,'arc_roar':5,'corona_hiss':4}.items():
        assert len(defs[name]['sounds'])==count,name
        for item in defs[name]['sounds']:
            path=base+'sounds/'+item['name'].split(':')[1]+'.ogg'
            data=z.read(path);p=data.index(b'\x01vorbis')
            assert data.startswith(b'OggS') and data[p+11]==1 and struct.unpack_from('<I',data,p+12)[0]==44100,path
            assert len(data)>1000,path
    print('32 original mono 44.1 kHz arc assets verified in packaged JAR')
