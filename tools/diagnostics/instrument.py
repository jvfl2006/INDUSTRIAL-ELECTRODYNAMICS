#!/usr/bin/env python3
"""Apply identical diagnostic hooks to a detached worktree. No change to equations.
Raises on missing expected anchors; patch is intentionally not applied to production."""
from pathlib import Path
import sys,re,shutil
root=Path(sys.argv[1]); here=Path(__file__).resolve().parent
lab=root/'solver-lab/src/main/java/io/github/jvfl2006/industrialelectrodynamics/solverlab'
main=root/'src/main/java/io/github/jvfl2006/industrialelectrodynamics'
shutil.copyfile(here/'DiagnosticProbe.java',lab/'DiagnosticProbe.java')
P='io.github.jvfl2006.industrialelectrodynamics.solverlab.DiagnosticProbe'
def change(path,fn):
    s=path.read_text(); new=fn(s)
    assert new!=s,path
    path.write_text(new)
def replace(s,old,new):
    assert old in s,old
    return s.replace(old,new,1)
def wrap(s,name,key):
    # Existing method bodies use balanced braces; comments/strings are masked for matching.
    m=re.search(r'(?m)^[ \t]*(?:private|protected|public)\s+[^;{}\n]*?\b'+name+r'\([^;{}]*\)\s*\{',s)
    assert m,name
    start=m.end(); depth=1; end=start
    masked=re.sub(r'//[^\n]*|/\*.*?\*/|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'',lambda m:' '*len(m.group()),s,flags=re.S)
    while depth:
        c=masked[end];depth+=(c=='{')-(c=='}');end+=1
    return s[:start]+f'long __probe={P}.start(); {P}.hit("{key}");try{{'+s[start:end-1]+f'}}finally{{{P}.end("{key}",__probe);}}'+s[end-1:]
def net(s):
    s=replace(s,'conductanceDelta += Math.abs(change);',f'{P}.stamp(wire,change); conductanceDelta += Math.abs(change);')
    s=replace(s,'mna.jacobianAdd(row, column, change);',f'{P}.hit("coupling.stamp");mna.jacobianAdd(row, column, change);')
    m=re.search(r'wire\.stamp\([^;]+, change\);',s)
    assert m
    s=replace(s,m.group(0),f'{P}.enter(wire);try{{{m.group(0)}}}finally{{{P}.leave();}}')
    s=replace(s,'PERF.end();',f'{P}.afterStep(this); PERF.end();')
    for n,k in [('populateConductanceMatrix','assembly'),('prepareMatrices','prepareMatrices'),('computeRHS','rhs')]:
        s=wrap(s,n,k)
    return s
change(lab/'ElectricalNetwork.java',net)
def mna(s):
    for n,k in [('computeScales','scales'),('computeResidual','residual.rhs'),('evaluateResidual','residual.evaluate'),('prepareScaled','scale.prepare'),('singleTick','mna')]:
        s=wrap(s,n,k)
    return s
change(lab/'JavaMNA.java',mna)
def matrix(s):
    # Count actual EJML setA/solve calls, not merely requests to refactor.
    s,n=re.subn(r'(solverValid\s*=\s*[^;\n]*\.setA\([^;\n]+\);)',lambda m:'{long __p='+P+'.start();'+P+'.hit("factor."+solverType);'+m.group(1)+P+'.end("factor",__p);}',s)
    assert n>=4,n
    s,n=re.subn(r'(solver\.solve\([^;\n]+\);)',lambda m:'{long __p='+P+'.start();'+P+'.hit("solve");'+m.group(1)+P+'.end("solve",__p);}',s)
    assert n>=1,n
    if 'private void changedCoefficient(double old,double next)' in s:
        for sig in ['private void changedCoefficient(double old,double next){','private void changed() {']:
            s=replace(s,sig,sig+f'{P}.invalidation(refactorize);')
    else:
        s=replace(s,'public void markRefactorize() {','public void markRefactorize() {'+f'{P}.invalidation(refactorize);')
    return s
change(lab/'DynamicallyTypedMatrix.java',matrix)
def inverter(s):
    m=re.search(r'var t=(.+?)\?model.tangent\(v\):model.chord\(v\);',s)
    assert m,'inverter tangent expression'
    return replace(s,m.group(0),f'boolean __tangent={m.group(1)};{P}.trial(this,__tangent);var t=__tangent?model.tangent(v):model.chord(v);')
change(main/'EmbeddedInverterPortWire.java',inverter)
def grid(s):
    for n,k in [('sampleMeters','meter'),('advanceThermal','thermal'),('tripLinkedPilots','protection.pilot'),('tripSupervisorInsulation','protection.insulation'),('retryCandidate','retry.build')]:
        s=wrap(s,n,k)
    return s
change(main/'EmbeddedPermanentGrid.java',grid)
print('Diagnostic hooks installed in',root)
