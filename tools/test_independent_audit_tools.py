"""Independent audit tool regression tests: actual Java bytecode and synthetic JARs."""
import contextlib
import io
import json
import pathlib
import subprocess
import tempfile
import unittest
import zipfile

import audit_legacy_linkage as linkage
import verify_independent_jar as strict


class AuditToolsTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.TemporaryDirectory()
        cls.addClassCleanup(cls.tmp.cleanup)
        cls.root = pathlib.Path(cls.tmp.name)
        src = cls.root / "src"
        out = cls.root / "classes"
        out.mkdir()
        sources = {
            linkage.PG + "Stub": "public class Stub {}",
            linkage.IED + "Direct": "public class Direct { public org.patryk3211.powergrid.Stub x; }",
            linkage.IED + "Middle": "public class Middle { Direct direct; }",
            linkage.IED + "NativeRoot": "public class NativeRoot { Middle middle; }",
            linkage.IED + "NativeClean": "public class NativeClean { public int value() { return 42; } }",
            linkage.IED + "CycleA": "public class CycleA { CycleB b; }",
            linkage.IED + "CycleB": "public class CycleB { CycleA a; Direct d; }",
            linkage.IED + "NativeShortcut": "public class NativeShortcut { Direct d; Middle m; }",
        }
        java_files = []
        for name, body in sources.items():
            f = src / (name + ".java")
            f.parent.mkdir(parents=True, exist_ok=True)
            f.write_text("package " + name.rsplit("/", 1)[0].replace("/", ".") + ";\n" + body)
            java_files.append(str(f))
        subprocess.run(["javac", "--release", "17", "-d", str(out), *java_files], check=True)
        cls.classes = {str(f.relative_to(out)).replace("\\", "/"): f.read_bytes()
                       for f in out.rglob("*.class")}
        cls.graph_jar = cls.root / "graph.jar"
        with zipfile.ZipFile(cls.graph_jar, "w") as z:
            for name, data in cls.classes.items():
                if name.startswith(linkage.IED):
                    z.writestr(name, data)
        with contextlib.redirect_stdout(io.StringIO()):
            cls.report = linkage.audit(cls.graph_jar)

    def test_direct_and_transitive(self):
        p, pg = linkage.IED, linkage.PG
        self.assertEqual(self.report["direct"], {p+"Direct": [pg+"Stub"]})
        self.assertEqual(self.report["potential_paths"][p+"NativeRoot"],
                         [p+"NativeRoot", p+"Middle", p+"Direct", pg+"Stub"])
        self.assertEqual(self.report["frontier"][p+"Middle"], [p+"Direct"])

    def test_clean_class_excluded(self):
        self.assertNotIn(linkage.IED+"NativeClean", self.report["potential_paths"])
        self.assertNotIn(linkage.IED+"NativeClean", self.report["native_paths"])

    def test_shortest_path_and_cycles(self):
        p, pg = linkage.IED, linkage.PG
        self.assertEqual(self.report["potential_paths"][p+"NativeShortcut"],
                         [p+"NativeShortcut", p+"Direct", pg+"Stub"])
        self.assertEqual(self.report["potential_paths"][p+"CycleA"],
                         [p+"CycleA", p+"CycleB", p+"Direct", pg+"Stub"])

    def test_bad_class_rejected(self):
        with self.assertRaises(ValueError):
            linkage.refs(b"not a class")

    def make_jar(self, *, dirty=False, missing=False):
        target = self.root / ("fixture-"+str(dirty)+"-"+str(missing)+".jar")
        nested = io.BytesIO()
        with zipfile.ZipFile(nested, "w") as lib:
            for name in sorted(strict.EJML_CLASSES):
                if not missing or not name.endswith("SimpleMatrix.class"):
                    # Only presence is being tested, not actual EJML execution.
                    lib.writestr(name, b"fixture")
            if dirty:
                lib.writestr(linkage.PG+"Stub.class", self.classes[linkage.PG+"Stub.class"])
        with zipfile.ZipFile(target, "w") as z:
            meta = 'modLoader="javafml"\n'
            if dirty:
                meta += '[[dependencies.industrialelectrodynamics]]\nmodId="powergrid"\n'
            z.writestr("META-INF/mods.toml", meta)
            z.writestr("industrialelectrodynamics.mixins.json", json.dumps(
                {"mixins": ["LegacyMixin"] if dirty else [], "client": []}))
            z.writestr("META-INF/licenses/PowerGrid/LICENSE", "fixture")
            if not missing:
                z.writestr("META-INF/licenses/PowerGrid/NOTICE", "fixture")
            z.writestr("META-INF/jarjar/lib.jar", nested.getvalue())
            z.writestr(linkage.IED+"NativeClean.class", self.classes[linkage.IED+"NativeClean.class"])
            if dirty:
                z.writestr(linkage.IED+"Direct.class", self.classes[linkage.IED+"Direct.class"])
                z.writestr("data/powergrid/example.json", "{}")
        return target

    def test_strict_clean_archive(self):
        self.assertEqual(strict.inspect(self.make_jar()), [])

    def test_strict_dirty_archive(self):
        errors = strict.inspect(self.make_jar(dirty=True))
        self.assertEqual(len(errors), 5, errors)
        for fragment in ("Direct.class", "lib.jar!/", "PG data resource:", "mod metadata", "active mixins"):
            self.assertTrue(any(fragment in e for e in errors), (fragment, errors))

    def test_strict_missing_requirements(self):
        errors = strict.inspect(self.make_jar(missing=True))
        self.assertEqual(len(errors), 2, errors)
        self.assertTrue(any("notice missing" in e for e in errors))
        self.assertTrue(any("SimpleMatrix.class" in e for e in errors))

    def test_cli_strict_exit_status(self):
        tool = pathlib.Path(strict.__file__).resolve()
        clean, dirty = self.make_jar(), self.make_jar(dirty=True)
        for args, expected in [([str(clean)], 0), ([str(dirty)], 1), (["--inventory", str(dirty)], 0)]:
            result = subprocess.run(["python3", str(tool), *args], capture_output=True, text=True)
            self.assertEqual(result.returncode, expected, result.stdout+result.stderr)
            if str(dirty) in args:
                self.assertIn("NOT INDEPENDENT", result.stdout)


if __name__ == "__main__":
    unittest.main(verbosity=2)
