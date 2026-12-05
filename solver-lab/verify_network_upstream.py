"""Validate the additional 129.8 relocated network classes against the pinned upstream."""
import pathlib,re,subprocess,sys
root=pathlib.Path(__file__).resolve().parent.parent
upstream=pathlib.Path(sys.argv[1])
commit='d681ac986adb92553ed4177c57e2e02bedb01672'
pkg='io.github.jvfl2006.industrialelectrodynamics.solverlab'
dest=root/'solver-lab/src/main/java'/pkg.replace('.','/')
paths="""AbstractElectricWire.java ElectricWire.java SwitchedWire.java node/INetworkElement.java node/INode.java node/IElectricNode.java node/ICouplingNode.java node/ElectricNode.java node/FloatingNode.java node/CouplingNode.java node/VoltageSourceCoupling.java node/ProvidedVoltageSourceCoupling.java node/CurrentSourceNode.java node/TransformerCoupling.java calculation/IStamped.java solver/IAdmittanceAdder.java solver/IOuterHook.java solver/IMultiHooks.java solver/IStaticResidual.java solver/ISolverHook.java node/ITimeAwareWire.java ElectricalNetwork.java special/CapacitorWire.java special/InductorWire.java special/LRSeriesWire.java special/CRSeriesWire.java""".split()
def git(*args):return subprocess.check_output(['git','-C',str(upstream),*args])
assert git('rev-parse','HEAD').decode().strip()==commit
for f in paths:
    raw=git('show',commit+':src/main/java/org/patryk3211/powergrid/electricity/sim/'+f)
    s=raw.decode()
    s=re.sub(r'^package org\.patryk3211\.powergrid\.electricity\.sim(?:\.[a-z]+)?;',f'// Modified for IED: package relocation only.\npackage {pkg};',s,flags=re.M)
    s=re.sub(r'^import org\.patryk3211\.powergrid\.electricity\.sim\.[^\n]+\n','',s,flags=re.M)
    s=s.replace('import static org.patryk3211.powergrid.electricity.sim.ElectricalNetwork.G_MIN;',f'import static {pkg}.ElectricalNetwork.G_MIN;')
    if f=='solver/ISolverHook.java':
        s=s.replace('package relocation only.','package relocation and MnaHost iteration hook contract.').replace('public interface ISolverHook {','public interface ISolverHook extends MnaHost.IterationHook {')
    if f=='ElectricalNetwork.java':
        s=s.replace('package relocation only.','package relocation, logging and Java-only solver host; split ports not yet supported.')
        s=re.sub(r'^import net\.createmod\.catnip\.data\.Pair;\n|^import org\.patryk3211\.powergrid\.[^\n]+\n','',s,flags=re.M)
        for a,b in [
            ('public class ElectricalNetwork implements IStamped {','public class ElectricalNetwork implements IStamped, MnaHost {'),
            ('CSolver.SolverBackend','IMNA.Backend'),
            ('        if(!backend.isSupported())\n            return;\n',''),
            ('mna = backend.create(this);','mna = new JavaMNA(this);'),
            ('Pair<INode, Double>','SavedValue'),
            ('Pair.of(node, node.getStateValue())','new SavedValue(node, node.getStateValue())'),
            ('pair.getFirst(), pair.getSecond()','pair.node(), pair.value()'),
            ('PowerGrid.LOGGER','org.slf4j.LoggerFactory.getLogger(ElectricalNetwork.class)'),
            ('ModdedConfigs.logsEnabled()','logsEnabled()'),
            ('                } else if (node instanceof TransmissionLinePort) {\n                    shouldAnchor = false;\n',''),
            ('    private IMNA mna;', '''    private IMNA mna;
    private record SavedValue(INode node,double value) {}
    private boolean loggingEnabled;
    public void setLogsEnabled(boolean enabled){loggingEnabled=enabled;}
    @Override public int nodeCount(){return nodes.size();}
    @Override public boolean isCouplingNode(int index){return nodes.get(index) instanceof ICouplingNode;}
    @Override public double previousValue(int index){return getValue(nodes.get(index));}
    @Override public void countUpdates(boolean enabled){countUpdates=enabled;}
    @Override public Iterable<ISolverHook> innerHooks(){return innerHooks;}
    @Override public int maxIterations(boolean hasHooks){return maxIterations.apply(hasHooks);}
    @Override public Logger logger(){return LOGGER;}
    @Override public boolean logsEnabled(){return loggingEnabled;}''')]:
            assert a in s,(f,a)
            s=s.replace(a,b)
    assert s==(dest/pathlib.Path(f).name).read_bytes().decode(),f
    print('Network source parity:',f)
# Original IED trapezoidal implementation: only rename/relocate test adapter.
source=root/'src/main/java/io/github/jvfl2006/industrialelectrodynamics/TrapezoidalReactiveWire.java'
s=source.read_text().replace('package io.github.jvfl2006.industrialelectrodynamics;',f'package {pkg};')
s=re.sub(r'^import org\.patryk3211\.powergrid\.[^\n]+\n','',s,flags=re.M).replace('TrapezoidalReactiveWire','IedReactivePort')
assert s==(root/'solver-lab/src/referenceTest/java'/pkg.replace('.','/')/'IedReactivePort.java').read_text()
print('Verified 26 upstream network classes and exact test-only IED reactive adapter.')
