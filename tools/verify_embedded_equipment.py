"""129.10 guard: only additive device ports, canonical mathematical source unchanged."""
import pathlib, re, subprocess, sys, zipfile
root=pathlib.Path(__file__).resolve().parent.parent
base='d71c5740660be2684bb0a290c44fb18a21aa4333'
pkg='io.github.jvfl2006.industrialelectrodynamics'
prefix='src/main/java/'+pkg.replace('.','/')+'/'
names='PersistentSourceCoupling PersistentResistorBranch TrapezoidalReactiveWire MonitoredResistance BatteryPortWire PowerDiodeWire InverterPortWire SurgeClampWire RectifierCircuit TransformerCircuitModel PhaseModel ConverterModel ProtectionModel PersistentGridDevice PersistentGridSeriesDevice'.split()
def git(*args):return subprocess.check_output(['git','-C',str(root),*args])
if len(sys.argv)==1:
    git('diff','--exit-code',base,'HEAD','--','solver-lab','src/main/resources','build.gradle','gradle')
    changes=git('diff','--name-status',base,'HEAD','--','src/main/java').decode().splitlines()
    expected={'A\t'+prefix+'Embedded'+name+'.java' for name in names+['CircuitAccess']}
    assert set(changes)==expected,changes
    for name in names[:13]:
        s=git('show',base+':'+prefix+name+'.java').decode()
        s=re.sub(r'^[ \t]*void (?:build|buildCircuit)\(CircuitBuilder b[^\n]*new PowerGridCircuitAccess\(b\)[^\n]*\n','',s,flags=re.M)
        s=re.sub(r'^import org\.patryk3211\.powergrid\.electricity\.base\.[^\n]+\n','',s,flags=re.M)
        s=re.sub(r'org\.patryk3211\.powergrid\.electricity\.sim\.(?:(?:node|solver)\.)?',pkg+'.solverlab.',s)
        for n in names:
            s=re.sub(r'\b'+n+r'\b','Embedded'+n,s)
        s=s.replace('package '+pkg+';','package '+pkg+';\n\n// Embedded backend port of '+name+'; physics and callbacks unchanged.')
        assert s==(root/(prefix+'Embedded'+name+'.java')).read_text(),name
    for name in names+['CircuitAccess']:
        assert 'org.patryk3211.powergrid' not in (root/(prefix+'Embedded'+name+'.java')).read_text(),name
    print('Original 129.9 production sources and resources unchanged; 13 direct model ports match exact renamed source; 2 checkpoint adapters and circuit builder added.')
else:
    with zipfile.ZipFile(sys.argv[1]) as z:
        for name in names+['CircuitAccess']:
            path=pkg.replace('.','/')+'/Embedded'+name+'.class'
            assert path in z.namelist(),path
            assert b'org/patryk3211/powergrid/' not in z.read(path),path
        print('All 16 embedded equipment classes are packaged; no direct Power Grid references in port class files.')
