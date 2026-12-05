"""Fail closed if embedding changes game physics or omits engine classes/licenses."""
import pathlib, subprocess, sys, zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
BASE = "cacbb86912ec6c92199f612366da10ea72cdd4de"
PKG = "io/github/jvfl2006/industrialelectrodynamics/"
JAVA = "src/main/java/" + PKG
LAB = ROOT / "solver-lab"
def git(*args):
    return subprocess.check_output(["git", "-C", str(ROOT), *args])

def verify_sources():
    git("diff", "--exit-code", BASE, "HEAD", "--", "solver-lab", "src/main/resources", "gradle")
    changes = git("diff", "--name-status", BASE, "HEAD", "--", "src/main/java").decode().splitlines()
    assert set(changes) == {
        "A\t" + JAVA + "EmbeddedSolverCommands.java",
        "A\t" + JAVA + "EmbeddedSolverProbe.java",
        "M\t" + JAVA + "ElectricalApiCommands.java",
    }, changes
    command = JAVA + "ElectricalApiCommands.java"
    before = git("show", BASE + ":" + command).decode()
    expected = before.replace(
        ".then(RuntimeApiCommands.meter()).then(RuntimeApiCommands.events())",
        ".then(RuntimeApiCommands.meter()).then(RuntimeApiCommands.events())\n            .then(EmbeddedSolverCommands.tree())")
    assert (ROOT / command).read_text() == expected
    print("Verified exact 129.8 engine sources, unchanged game physics, registries, resources and existing code except one command registration.")

def verify_jar(jar):
    with zipfile.ZipFile(jar) as z:
        names = set(z.namelist())
        for source in (LAB / "src/main/java" / PKG / "solverlab").glob("*.java"):
            assert PKG + "solverlab/" + source.stem + ".class" in names, source
        classes_dir = ROOT / "build/classes/java/main"
        for compiled in (classes_dir / PKG / "solverlab").rglob("*.class"):
            assert compiled.relative_to(classes_dir).as_posix() in names, compiled
        for name in ("EmbeddedSolverCommands", "EmbeddedSolverProbe", "EmbeddedSolverProbe$Result"):
            assert PKG + name + ".class" in names, name
        for name in ("LICENSE", "NOTICE", "upstream.json", "NETWORK_129_8.md"):
            assert z.read("META-INF/licenses/PowerGrid/" + name) == (LAB / name).read_bytes(), name
        engine = [n for n in names if n.startswith(PKG + "solverlab/") and n.endswith(".class")]
        assert len(engine) >= 32, len(engine)
        for name in engine:
            data = z.read(name)
            assert b"org/patryk3211/powergrid/" not in data, name
            assert b"net/minecraft/" not in data, name
        assert not any(n.startswith(PKG + "solverlab/") and ("Test.class" in n or "ParityTest" in n or "IedReactivePort.class" in n) for n in names)
        assert not any(n.startswith("org/ejml/") for n in names), "Unexpected duplicated EJML classes"
        print(f"Verified {len(engine)} packaged engine class files, all license/provenance files, no PG/Minecraft references in core and no test classes.")

if __name__ == "__main__":
    if len(sys.argv) == 1:
        verify_sources()
    elif len(sys.argv) == 2:
        verify_jar(pathlib.Path(sys.argv[1]))
    else:
        raise SystemExit("usage: verify_embedded_solver.py [JAR]")
