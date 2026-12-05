"""Structural regression against the owner's last pre-migration baseline.
This does not establish gameplay/electrical parity. Intentional asset or registry
changes must update the recorded baseline exceptions, not silently skip checks."""
import argparse
import json
from collections import Counter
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
    # Track shared migration workstreams, not misleading percentages of features.
    plan = json.loads((ROOT / "docs/project/PG_DEPENDENCY_INVENTORY.json").read_text())
    groups = {}
    for batch in plan["batches"]:
        for root in batch["roots"]:
            assert root not in groups, f"duplicate migration root: {root}"
            groups[root] = batch["id"]
    def source_root(name):
        return name[len(PKG):-len(".class")].split("$", 1)[0]
    counts = Counter(groups.get(source_root(name), "UNCLASSIFIED") for name in legacy)
    for batch in plan["batches"]:
        print(f'Migration batch {batch["id"]}: {counts[batch["id"]]} direct references '
              f'(snapshot: {len(batch["baseline_classes"])}) — {batch["title"]}')
    print(f'Unclassified PG references: {counts["UNCLASSIFIED"]}')
    for name in legacy:
        if source_root(name) not in groups:
            print("UNCLASSIFIED PG reference:", name)
    # Report new dependencies explicitly; do not weaken the existing strict no-PG gate.
    assert sum(counts.values()) == len(legacy)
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
