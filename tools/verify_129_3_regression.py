"""Structural regression against the owner's last pre-migration baseline.
This does not establish gameplay/electrical parity. Intentional asset or registry
changes must update the recorded baseline exceptions, not silently skip checks."""
import argparse
import pathlib
import subprocess
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
BASE = "f4672ab62da3ae3c7b5cd8a9f94511d7bb1c0b5c"
PKG = "io/github/jvfl2006/industrialelectrodynamics/"
parser = argparse.ArgumentParser()
parser.add_argument("jar", type=pathlib.Path)
parser.add_argument("--require-no-pg", action="store_true")
args = parser.parse_args()

subprocess.run(["git", "-C", str(ROOT), "diff", "--exit-code", BASE, "HEAD", "--",
                "src/main/resources/assets", "src/main/resources/data",
                "src/main/java/" + PKG + "LabRegistry.java"], check=True)
print("129.3 structural parity: tracked assets, data and LabRegistry unchanged.")
with zipfile.ZipFile(args.jar) as jar:
    names = jar.namelist()
    classes = sorted(n for n in names if n.startswith(PKG) and n.endswith(".class"))
    legacy = [n for n in classes if b"org/patryk3211/powergrid" in jar.read(n)]
    for required in ("IedElectricBlock", "IedHorizontalElectricBlock", "IedElectricBlockEntity",
                     "EmbeddedPermanentGrid", "PhysicalCableSnapshot"):
        assert PKG + required + ".class" in names, required
    print(f"IED classes with direct PG bytecode references: {len(legacy)}/{len(classes)}")
    for name in legacy:
        print("PG reference:", name)
    metadata = jar.read("META-INF/mods.toml").decode()
    if args.require_no_pg:
        assert not legacy, "remaining direct PG class references"
        import tomllib
        parsed = tomllib.loads(metadata)
        for dependencies in parsed.get("dependencies", {}).values():
            for dependency in dependencies:
                assert dependency.get("modId") != "powergrid" or not dependency.get("mandatory", True), "PG still mandatory"
        print("Static no-PG gate passed; actual Forge startup still required.")
    else:
        print("PG dependency audit only; no independence or live regression certification.")
