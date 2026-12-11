"""Audit the packaged native audiovisual resources, including every winding state."""
import json,sys,zipfile,itertools
from pathlib import Path
root='assets/industrialelectrodynamics/'
ns='industrialelectrodynamics:'
with zipfile.ZipFile(Path(sys.argv[1])) as z:
    names=set(z.namelist())
    def load(path):return json.loads(z.read(root+path))
    seen=set()
    def model(ref):
        assert ref.startswith(ns),ref
        path='models/'+ref.split(':',1)[1]+'.json'
        if path in seen:return
        seen.add(path)
        d=load(path)
        if d.get('parent','').startswith(ns):model(d['parent'])
        for val in d.get('textures',{}).values():
            assert not val.startswith(('create:','powergrid:')), (path,val)
            if val.startswith(ns):assert root+'textures/'+val.split(':',1)[1]+'.png' in names,(path,val)
        for e in d.get('elements',[]):
            assert all(-16<=a<=b<=32 for a,b in zip(e['from'],e['to'])),(path,e)
            for f in e['faces'].values():
                assert all(-16<=v<=32 for v in f.get('uv',[])),(path,f)
    def apply(a):
        for v in a if isinstance(a,list) else [a]:
            assert all(v.get(k,0) in (0,90,180,270) for k in ('x','y')),v
            model(v['model'])
    mp=load('blockstates/generator_winding.json')['multipart']
    assert len(mp)==60
    for axis,series_axis,series,part,left,right in itertools.product('xyz','xyz',('true','false'),('0','1','2'),('true','false'),('true','false')):
        s=dict(axis=axis,series_axis=series_axis,series=series,part=part,left=left,right=right)
        matching=[r for r in mp if all(s.get(k)==v for k,v in r.get('when',{}).items())]
        assert len(matching)==(1+(left=='true')+(right=='true') if series=='true' and axis!=series_axis else 1),(s,matching)
        for r in matching:apply(r['apply'])
    for name,count in [('generator_housing',8),('vertical_generator_housing',4),('generator_device_connector',72),('generator_carbon_pile',2),('generator_clutch',12),('generator_heavy_clutch',12),('mechanical_shaft',6),('mechanical_test_drive',6),('mechanical_dynamometer',6),('mechanical_gearbox',6),('create_kinetic_adapter',6)]:
        vs=load('blockstates/'+name+'.json')['variants'];assert len(vs)==count,(name,len(vs))
        for a in vs.values():apply(a)
    for k,v in load('sounds.json').items():
        for sound in v['sounds']:
            name=sound if isinstance(sound,str) else sound['name']
            if name.startswith(ns):assert root+'sounds/'+name.split(':',1)[1]+'.ogg' in names,(k,name)
    for p in ('generator_spark','magnetization'):
        for tex in load('particles/'+p+'.json')['textures']:
            if tex.startswith(ns):assert root+'textures/particle/'+tex.split(':',1)[1]+'.png' in names
    print('PASS: 216 winding states, 12 housing states, 72 connector states, carbon/clutch/mechanical models, audio and particle resources.')
