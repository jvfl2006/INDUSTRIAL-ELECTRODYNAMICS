"""Reject placeholder assets and missing original textures in the distributable JAR."""
from pathlib import Path
from zipfile import ZipFile
import json
roles='supervisor foundation bearing hp_body lp_body hp_rotor lp_rotor coupling inlet exhaust'.split()
ns='assets/industrialelectrodynamics/'
jars=list(Path('build/libs').glob('*-all.jar'))
assert len(jars)==1, jars
with ZipFile(jars[0]) as jar:
    names=set(jar.namelist())
    for role in roles:
        model=json.loads(jar.read(ns+'models/block/leviathan_'+role+'.json'))
        assert model.get('parent')!='minecraft:block/cube_all',role
        assert len(model.get('elements',[]))>=12,role
        for key,value in model['textures'].items():
            assert value.startswith('industrialelectrodynamics:block/leviathan_parts/'),(role,key,value)
            assert ns+'textures/'+value.split(':')[1]+'.png' in names,(role,value)
        item=json.loads(jar.read(ns+'models/item/leviathan_'+role+'.json'))
        assert item['parent']=='industrialelectrodynamics:block/leviathan_'+role,role
    assert ns+'leviathan/mesh/hp_ip_0.bin.gz' in names
print('PACKAGED LEVIATHAN PASS: 10 original component models and all original materials')
