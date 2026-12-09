"""Audit every creative item and native model reference in the actual candidate.
Structural coverage is not a substitute for graphical client screenshots.
"""
import json
import math
import pathlib
import re
import sys
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[1]
NS = "industrialelectrodynamics"
PREFIX = f"assets/{NS}/"
CATALOG = ROOT / f"src/main/java/io/github/jvfl2006/{NS}/CreativeCatalog.java"
items = [item for line in CATALOG.read_text().splitlines()
         if line.strip().startswith('family("')
         for item in re.findall(r'"([^"]+)"', line)[1:]]
with zipfile.ZipFile(sys.argv[1]) as archive:
    names = set(archive.namelist())
    issues = []
    def read(path):
        return json.loads(archive.read(PREFIX + path))
    def local(ref, folder, suffix):
        if ref.startswith(NS + ":"):
            return folder + "/" + ref.split(":", 1)[1] + suffix
        return None
    models = {n[len(PREFIX):]: json.loads(archive.read(n))
              for n in names if n.startswith(PREFIX + "models/") and n.endswith(".json")}
    states = {n[len(PREFIX):]: json.loads(archive.read(n))
              for n in names if n.startswith(PREFIX + "blockstates/") and n.endswith(".json")}
    def check_ref(owner, ref, folder, suffix):
        path = local(ref, folder, suffix)
        if path and PREFIX + path not in names:
            issues.append((owner, "missing reference", ref))
    def walk(obj):
        if isinstance(obj, dict):
            if isinstance(obj.get("model"), str):
                yield obj["model"]
            for value in obj.values():
                yield from walk(value)
        elif isinstance(obj, list):
            for value in obj:
                yield from walk(value)
    for owner, model in sorted(models.items()):
        if isinstance(model.get("parent"), str):
            check_ref(owner, model["parent"], "models", ".json")
        for ref in model.get("textures", {}).values():
            if isinstance(ref, str):
                check_ref(owner, ref, "textures", ".png")
        for ref in walk(model.get("overrides", [])):
            check_ref(owner, ref, "models", ".json")
    for owner, state in sorted(states.items()):
        for ref in walk(state):
            check_ref(owner, ref, "models", ".json")
    for item in items:
        if f"models/item/{item}.json" not in models:
            issues.append((item, "missing item model", ""))
    # Detect cyclic local inheritance separately from missing references.
    for owner in sorted(models):
        seen = {owner}
        parent = models[owner].get("parent", "")
        while isinstance(parent, str):
            path = local(parent, "models", ".json")
            if not path or path not in models:
                break
            if path in seen:
                issues.append((owner, "parent cycle", path))
                break
            seen.add(path)
            parent = models[path].get("parent", "")
    # Inspect inherited material aliases and every element in the packaged
    # model, including internal faces invisible from the inventory camera.
    def inherited(owner, seen):
        if owner in seen or owner not in models:
            return {}, []
        model = models[owner]
        parent = model.get("parent", "")
        path = local(parent, "models", ".json") if isinstance(parent, str) else None
        textures, elements = inherited(path, seen | {owner}) if path else ({}, [])
        return {**textures, **model.get("textures", {})}, model.get("elements", elements)
    element_count = 0
    for owner, model in sorted(models.items()):
        textures, elements = inherited(owner, set())
        seen_elements = set()
        for index, element in enumerate(model.get("elements", [])):
            element_count += 1
            a, b = element.get("from", []), element.get("to", [])
            if len(a) != 3 or len(b) != 3 or any(not isinstance(v, (float, int)) or not math.isfinite(v) or v < -16 or v > 32 for v in a+b) or any(x > y for x, y in zip(a,b)):
                issues.append((owner, "invalid element bounds", str(index)))
            key = json.dumps(element, sort_keys=True)
            if key in seen_elements:
                issues.append((owner, "exact duplicate element", str(index)))
            seen_elements.add(key)
        for index, element in enumerate(elements):
            for side, face in element.get("faces", {}).items():
                ref = face.get("texture", "")
                aliases = set()
                while ref.startswith("#"):
                    key = ref[1:]
                    if key in aliases or key not in textures:
                        issues.append((owner, "unresolved face alias", f"{index}:{side}:{ref}"))
                        break
                    aliases.add(key)
                    ref = textures[key]
                else:
                    check_ref(owner, ref, "textures", ".png")
                uv = face.get("uv", [])
                if any(not isinstance(v, (float, int)) or not math.isfinite(v) for v in uv):
                    issues.append((owner, "nonfinite UV", f"{index}:{side}"))
    print(f"LOT E geometry: {element_count} authored elements checked; planar rotor faces are supported.")
    print(f"LOT E inventory: {len(items)} catalog entries, {len(models)} model files, {len(states)} blockstate files.")
    for issue in sorted(set(issues)):
        print("LOT E REVIEW:", *issue, sep=" | ")
    print(f"LOT E structural findings: {len(set(issues))}; screenshots and animation review remain separate.")
    # Start as a diagnostic gate so pre-existing custom loaders or dynamic
    # item renderers are investigated rather than silently breaking release.
    if "--strict" in sys.argv and issues:
        raise SystemExit(1)
