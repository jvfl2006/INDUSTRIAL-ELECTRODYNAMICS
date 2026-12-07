"""Verify packaged generator visual geometry; no external libraries needed."""
import json,sys,zipfile,itertools
from pathlib import Path
jar=Path(sys.argv[1])
with zipfile.ZipFile(jar) as z:
    root='assets/industrialelectrodynamics/'
    names=set(z.namelist())
    def load(p): return json.loads(z.read(root+p))
    def model(ref): return load('models/'+ref.split(':',1)[1]+'.json')
    def check(m):
        for e in m['elements']:
            assert all(0<=a<b<=16 for a,b in zip(e['from'],e['to'])),e
            for f in e['faces'].values():
                assert all(0<=v<=16 for v in f['uv']),f
                k=f['texture']
                if k.startswith('#'): k=m['textures'][k[1:]]
                if k.startswith('industrialelectrodynamics:'):
                    assert root+'textures/'+k.split(':',1)[1]+'.png' in names,k
    axes='xyz'
    variants=load('blockstates/generator_winding.json')['variants']
    assert len(variants)==18
    for magnetic,series in itertools.product(axes,repeat=2):
        for enabled in ('true','false'):
            m=model(variants[f'axis={magnetic},series={enabled},series_axis={series}']['model'])
            check(m)
            if enabled=='true' and magnetic!=series:
                s=axes.index(series); ma=axes.index(magnetic)
                core=m['elements'][0]
                assert core['from'][s]==0 and core['to'][s]==16
                assert core['from'][ma]==2 and core['to'][ma]==14
                for end in (0,16):
                    assert any((e['from'] if end==0 else e['to'])[ma]==end for e in m['elements'])
            elif enabled=='false':
                if magnetic=='x': expected=([13,10,2],[16,14,6]),([13,2,2],[16,6,6])
                elif magnetic=='z': expected=([2,10,13],[6,14,16]),([10,10,13],[14,14,16])
                else: expected=([2,13,2],[6,16,6]),([10,13,2],[14,16,6])
                assert [(e['from'],e['to']) for e in m['elements'][-2:]]==list(expected),magnetic
    directions={'west':(0,0),'east':(0,16),'down':(1,0),'up':(1,16),'north':(2,0),'south':(2,16)}
    ccw={'north':'west','west':'south','south':'east','east':'north'}
    def face_contact(m,face):
        i,end=directions[face]
        return any((e['from'] if end==0 else e['to'])[i]==end and all(e['from'][j]<=2 and e['to'][j]>=14 for j in range(3) if i!=j) for e in m['elements'])
    for name,vertical,count in [('generator_housing',False,8),('vertical_generator_housing',True,4)]:
        vs=load('blockstates/'+name+'.json')['variants']; assert len(vs)==count
        for state,v in vs.items():
            p=dict(x.split('=') for x in state.split(','))
            m=model(v['model']);check(m)
            ends=[p['facing'],ccw[p['facing']] if vertical else 'up' if p['up']=='true' else 'down']
            assert all(face_contact(m,f) for f in ends),(state,ends)
    vs=load('blockstates/generator_device_connector.json')['variants']
    assert len(vs)==72
    for v in vs.values():
        m=model(v['model']);check(m)
        assert m['elements'][0]['from'][2]==0
        assert m['elements'][-1]['from']==[5,5,13] and m['elements'][-1]['to']==[11,11,16]
print('Visual geometry: all 18 winding, 12 housing and 72 connector states verified.')
