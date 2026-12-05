import pathlib, subprocess, sys, zipfile
root=pathlib.Path(__file__).resolve().parent.parent
base='43f177ae6c066f21e42d0990e40e5193029d7882'
pkg='io/github/jvfl2006/industrialelectrodynamics/'
src='src/main/java/'+pkg
def git(*args):return subprocess.check_output(['git','-C',str(root),*args])
if len(sys.argv)==1:
    git('diff','--exit-code',base,'HEAD','--','solver-lab','src/main/resources','build.gradle','gradle')
    rows=git('diff','--name-status',base,'HEAD','--','src/main/java').decode().splitlines()
    assert set(rows)=={'A\t'+src+'EmbeddedCableThermal.java'}|{'M\t'+src+n+'.java' for n in ('EmbeddedPermanentGrid','EmbeddedWorldBridge','EmbeddedWorldSnapshot')},rows
    print('Original game models, physics, cable mixins, resources and engine untouched.')
else:
    with zipfile.ZipFile(sys.argv[1]) as z:
        for n in ('EmbeddedCableThermal','EmbeddedPermanentGrid$CableSample'):
            assert pkg+n+'.class' in z.namelist(),n
        print('Cable thermal integration packaged.')
