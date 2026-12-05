"""129.11: preserve existing models and verify independent logical ownership in the JAR."""
import pathlib, subprocess, sys, zipfile
root=pathlib.Path(__file__).resolve().parent.parent
base='36c1338364a9dca57d06231f23e37b94c7adea1c'
pkg='io/github/jvfl2006/industrialelectrodynamics/'
src='src/main/java/'+pkg
def git(*args):return subprocess.check_output(['git','-C',str(root),*args])
if len(sys.argv)==1:
    git('diff','--exit-code',base,'HEAD','--','solver-lab','src/main/resources','build.gradle','gradle')
    changed=git('diff','--name-status',base,'HEAD','--','src/main/java').decode().splitlines()
    assert set(changed)=={'A\t'+src+'EmbeddedPermanentGrid.java','A\t'+src+'EmbeddedGridSavedData.java'},changed
    print('Existing production Java, equipment ports, numerical engine, dependencies, and resources unchanged.')
else:
    with zipfile.ZipFile(sys.argv[1]) as z:
        names=z.namelist()
        for name in ('EmbeddedPermanentGrid','EmbeddedPermanentGrid$Device','EmbeddedPermanentGrid$Terminal','EmbeddedPermanentGrid$Cable','EmbeddedPermanentGrid$Island','EmbeddedGridSavedData'):
            assert pkg+name+'.class' in names,name
        for name in names:
            if name.startswith(pkg+'EmbeddedPermanentGrid') and name.endswith('.class'):
                data=z.read(name)
                for dependency in (b'org/patryk3211/powergrid/',b'net/minecraft/server/level/ServerLevel',b'net/minecraft/world/level/chunk/',b'net/minecraft/world/level/block/entity/'):
                    assert dependency not in data,(name,dependency)
        print('Independent topology and checkpoint envelope packaged; no PG, chunk, ServerLevel or BlockEntity dependency in logical owner.')
