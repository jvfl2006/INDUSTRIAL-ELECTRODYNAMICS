"""Compare the actual circuit implementations against the accepted 129.5 source."""
import pathlib, re, subprocess
base = '0ef9b5d51e76b8f71f30be87328ae6eb801d0b27'
root = pathlib.Path('src/main/java/io/github/jvfl2006/industrialelectrodynamics')
def old(path):
    return subprocess.check_output(['git','show',f'{base}:{path.as_posix()}'],text=True)
def compact(s):
    return re.sub(r'\s+', '', s)
direct = ['ProgrammableSourceEntity','LabDeviceEntity','GridEntity','TeslaEntity','PersistentGridSeriesDevice']
models = ['PhaseModel','TransformerCircuitModel','ConverterModel','ProtectionModel']
for name in direct + models:
    path=root/(name+'.java')
    current=path.read_text()
    current=re.sub(r'\b(b|builder)\.(addWire|addComponent)\(', r'\1.add(', current)
    if name in direct:
        current=re.sub(r'\(CircuitBuilder nativeBuilder\)\s*\{\s*var (b|builder)=new PowerGridCircuitAccess\(nativeBuilder\);',
                       lambda m:'(CircuitBuilder '+m[1]+'){',current,count=1)
    else:
        current=re.sub(r'void (buildCircuit|build)\(CircuitBuilder b[^)]*\)\s*\{\s*\1\(new PowerGridCircuitAccess\(b\)[^;]*;\s*\}\s*','',current,count=1)
        current=re.sub(r'io\.github\.jvfl2006\.industrialelectrodynamics\.api\.CircuitConstruction<[^>]+> b','CircuitBuilder b',current,count=1)
    assert compact(current)==compact(old(path)), f'Unexpected equation or construction change in {name}'
for part in ['physics','battery','persistence','mixin','visual']:
    assert not subprocess.check_output(['git','diff','--name-only',base,'HEAD','--',str(root/part)],text=True).strip(), f'Unexpected change to {part}'
assert not subprocess.check_output(['git','diff','--name-only',base,'HEAD','--','src/main/resources','build.gradle'],text=True).strip()
# Ensure physical-cable maintenance retains the original resistance math and operation order.
cable=root/'IndustrialCableRuntime.java'
before=old(cable)
start=before.index('        if(!(cable instanceof WireEntity entity))return;',before.index('public static void update('))
end=before.index('\n    }',start)
original=before[start:end]
replacement=(root/'PowerGridCableAccess.java').read_text()
assert compact(original.replace('resistance(cable,profile)','targetOhms.getAsDouble()')) in compact(replacement)
print('Verified original circuit bodies, order, cable resistance math, physics, persistence, mixins and resources.')

# Fixed pre-API reference: compare cumulative changes, not only the previous preview.
original_base = 'f4672ab62da3ae3c7b5cd8a9f94511d7bb1c0b5c'
for part in ['physics','battery','persistence','visual']:
    assert not subprocess.check_output(['git','diff','--name-only',original_base,'HEAD','--',str(root/part)],text=True).strip(), f'Cumulative regression in {part}'
assert not subprocess.check_output(['git','diff','--name-only',original_base,'HEAD','--','src/main/resources','build.gradle'],text=True).strip(), 'Cumulative resource/build change'
# Verify all pre-0.3 changes to original production sources were additive,
# except the existing graph mixin declaration gaining a read-only interface.
delta = subprocess.check_output(['git','diff','--unified=0',original_base,base,'--','src/main/java','src/main/resources'],text=True)
path = None
for line in delta.splitlines():
    if line.startswith('diff --git '):
        path = line.split(' b/',1)[1]
    elif line.startswith('-') and not line.startswith('---'):
        assert path == str(root/'mixin/PersistentWorldNetworksMixin.java') and line[1:] == 'public abstract class PersistentWorldNetworksMixin {', ('Unexpected pre-0.3 removal',path,line)
# No production file from the original mod may disappear.
assert not subprocess.check_output(['git','diff','--diff-filter=D','--name-only',original_base,'HEAD','--','src/main'],text=True).strip()
print('Verified cumulative 129.3 reference: original physics, battery, persistence, visuals, resources and pre-0.3 source preservation.')
