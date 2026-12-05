"""Verify the additive transitional world bridge; never allow an accidental solver handoff."""
import pathlib, subprocess, sys, zipfile
root=pathlib.Path(__file__).resolve().parent.parent
base='657130b90be0c27d8daebfdedfb140bc5e0cb98d'
pkg='io/github/jvfl2006/industrialelectrodynamics/'
src='src/main/java/'+pkg
added=('EmbeddedWorldSnapshot','EmbeddedWorldGraphView','EmbeddedWorldBridge','EmbeddedWorldCommands')
modified=('PersistentGridRuntime','EmbeddedSolverCommands','mixin/PersistentWorldNetworksMixin')
def git(*args):return subprocess.check_output(['git','-C',str(root),*args])
if len(sys.argv)==1:
    git('diff','--exit-code',base,'HEAD','--','solver-lab','src/main/resources','build.gradle','gradle')
    rows=git('diff','--name-status',base,'HEAD','--','src/main/java').decode().splitlines()
    assert set(rows)=={'A\t'+src+n+'.java' for n in added}|{'M\t'+src+n+'.java' for n in modified},rows
    diff=git('diff','--unified=0',base,'HEAD','--','src/main/java').decode()
    removed=[l for l in diff.splitlines() if l.startswith('-') and not l.startswith('---')]
    assert removed==['-        return Commands.literal("engine").requires(s -> s.hasPermission(2))','-public abstract class PersistentWorldNetworksMixin implements io.github.jvfl2006.industrialelectrodynamics.GridGraphReadView {'] or set(removed)<={
        '-        return Commands.literal("engine").requires(s -> s.hasPermission(2))',
        '-public abstract class PersistentWorldNetworksMixin implements io.github.jvfl2006.industrialelectrodynamics.GridGraphReadView {'},removed
    print('Original equipment/solver code and resources unchanged; bridge additions only.')
else:
    with zipfile.ZipFile(sys.argv[1]) as z:
        names=set(z.namelist())
        for n in added:
            assert pkg+n+'.class' in names,n
        assert pkg+'EmbeddedWorldSnapshot$Capture.class' in names
        assert pkg+'EmbeddedWorldBridge$Session.class' in names
        print('World bridge classes present in packaged JAR.')
