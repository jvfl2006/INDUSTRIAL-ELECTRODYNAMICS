"""Fail closed if the extracted code differs outside the reviewed host/package substitutions."""
import json, pathlib, re, subprocess, sys
root = pathlib.Path(__file__).resolve().parent.parent
manifest = json.loads((root/'solver-lab/upstream.json').read_text())
upstream = pathlib.Path(sys.argv[1])
def git(*args):
    return subprocess.check_output(['git','-C',str(upstream),*args])
assert git('rev-parse','HEAD').decode().strip() == manifest['commit']
pkg = 'io.github.jvfl2006.industrialelectrodynamics.solverlab'
def replace(s,a,b):
    assert a in s, ('missing expected upstream boundary', a)
    return s.replace(a,b)
for f in manifest['files']:
    raw = git('show',f"{manifest['commit']}:{f['source']}")
    blob = subprocess.check_output(['git','hash-object','--stdin'], input=raw).decode().strip()
    assert blob == f['blob'], (f['source'],blob,f['blob'])
    s = raw.decode('utf-8')
    name=pathlib.Path(f['source']).name
    s=re.sub(r'package org\.patryk3211\.powergrid\.electricity\.sim(?:\.solver)?;',f'// Modified for IED: package relocation and explicit solver host boundary.\npackage {pkg};',s)
    if name=='JavaMNA.java':
        s=re.sub(r'^import (?:static )?org\.patryk3211\.powergrid\.[^\n]+\n','',s,flags=re.M)
        for a,b in [
            ('ElectricalNetwork network','MnaHost network'),
            ('CSolver.SolverBackend','IMNA.Backend'),
            ('var nodes = network.getNodes();','int nodeCount = network.nodeCount();'),
            ('nodes.size()','nodeCount'),
            ('nodes.get(i) instanceof ICouplingNode','network.isCouplingNode(i)'),
            ('network.getValue(nodes.get(i))','network.previousValue(i)'),
            ('network.countUpdates = false;','network.countUpdates(false);'),
            ('network.countUpdates = true;','network.countUpdates(true);'),
            ('network.innerHooks','network.innerHooks()'),
            ('network.maxIterations.apply(network.hasHooks())','network.maxIterations(network.hasHooks())'),
            ('ModdedConfigs.logsEnabled()','network.logsEnabled()'),
            ('LOGGER','network.logger()')]:
            s=replace(s,a,b)
    elif name=='DynamicallyTypedMatrix.java':
        s=replace(s,'import static org.patryk3211.powergrid.electricity.sim.ElectricalNetwork.G_MIN;',f'import static {pkg}.MnaHost.G_MIN;')
    elif name=='IMNA.java':
        s=replace(s,'import org.patryk3211.powergrid.config.CSolver;','')
        s=replace(s,'CSolver.SolverBackend type();','enum Backend { JAVA }\n    Backend type();')
    elif name=='PerformanceCounter.java':
        s=replace(s,'import org.patryk3211.powergrid.PowerGrid;','import org.slf4j.LoggerFactory;')
        s=replace(s,'PowerGrid.LOGGER','LoggerFactory.getLogger(PerformanceCounter.class)')
    actual=(root/f['file']).read_bytes().decode('utf-8')
    assert s == actual, ('unreviewed source change',f['file'])
    assert 'org.patryk3211.powergrid' not in actual
    print('Source parity:',name,blob)
for name in ['LICENSE','NOTICE']:
    assert (root/'solver-lab'/name).read_bytes() == git('show',f"{manifest['commit']}:{name}"), name
print('All six upstream files match the pinned source after only the explicit host/package substitutions; license and notice match.')
