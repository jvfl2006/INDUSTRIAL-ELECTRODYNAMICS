"""Standalone audit: no release claim until every check passes."""
import argparse
import io
import json
import pathlib
import sys
import tomllib
import zipfile

PG_MARKERS = (b"org/patryk3211/powergrid/", b"org.patryk3211.powergrid.")
EJML_CLASSES = {
    "org/ejml/data/DMatrixRMaj.class",
    "org/ejml/dense/row/CommonOps_DDRM.class",
    "org/ejml/sparse/csc/CommonOps_DSCC.class",
    "org/ejml/simple/SimpleMatrix.class",
}

def inspect(path):
    errors = []
    found = set()
    def scan(archive, prefix=""):
        for name in archive.namelist():
            if name in EJML_CLASSES:
                found.add(name)
            if name.endswith(".class"):
                if name.startswith("org/patryk3211/powergrid/") or any(marker in archive.read(name) for marker in PG_MARKERS):
                    errors.append("PG class reference: " + prefix + name)
            if name.startswith("data/powergrid/") or "/powergrid/wire_types/" in name:
                errors.append("PG data resource: " + prefix + name)
            if name.endswith(".jar"):
                with zipfile.ZipFile(io.BytesIO(archive.read(name))) as child:
                    scan(child, prefix + name + "!/")
    with zipfile.ZipFile(path) as archive:
        scan(archive)
        metadata = tomllib.loads(archive.read("META-INF/mods.toml").decode())
        for deps in metadata.get("dependencies", {}).values():
            for dep in deps:
                if dep.get("modId") == "powergrid":
                    errors.append("Power Grid still declared in mod metadata")
        config = json.loads(archive.read("industrialelectrodynamics.mixins.json"))
        if any(config.get(k) for k in ("mixins", "client", "server")):
            errors.append("Legacy mixin configuration still contains active mixins")
        if "META-INF/licenses/PowerGrid/LICENSE" not in archive.namelist():
            errors.append("Embedded upstream license missing")
        if "META-INF/licenses/PowerGrid/NOTICE" not in archive.namelist():
            errors.append("Embedded upstream notice missing")
    errors.extend("Missing packaged EJML class: " + name for name in sorted(EJML_CLASSES - found))
    return errors

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--inventory", action="store_true", help="Report blockers without claiming success")
    parser.add_argument("jar", type=pathlib.Path)
    args = parser.parse_args()
    blockers = inspect(args.jar)
    for blocker in blockers:
        print(blocker)
    print(f"Standalone static blockers: {len(blockers)}")
    if blockers:
        print("NOT INDEPENDENT; audit only.")
        sys.exit(0 if args.inventory else 1)
    print("Static prerequisites passed; real Forge client/server validation still required.")
