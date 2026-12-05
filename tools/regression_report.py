"""Generate evidence-based regression report from actual JUnit XML, never infer
success from missing/skipped reports. Baseline comparison is by test identity,
not proof that unchanged names imply identical behavior."""
import argparse
import pathlib
import re
import sys
import xml.etree.ElementTree as ET

def read(root):
    cases = {}
    benchmarks = []
    for path in sorted(root.rglob("TEST-*.xml")):
        suite = ET.parse(path).getroot()
        for t in suite.iter("testcase"):
            key = (t.attrib["classname"], t.attrib["name"])
            status = ("FAIL" if t.find("failure") is not None or t.find("error") is not None
                      else "SKIP" if t.find("skipped") is not None else "PASS")
            if key in cases:
                raise ValueError(f"duplicate test identity: {key}")
            cases[key] = status
        for out in suite.iter("system-out"):
            benchmarks.extend(line for line in (out.text or "").splitlines() if line.startswith("REGRESSION_BENCH "))
    return cases, benchmarks

def category(cls):
    name = cls.rsplit(".", 1)[-1]
    if re.search(r"Visual|Geometry|Layout|TerminalBox|CableVisibility|MotionProfile|DM300Selector|DM300ModeInfo|CreativeCatalog|ResourceTest|MeshParity", name):
        return "Graphics / geometry / resources"
    if re.search(r"ApiAdapter|ObservationMapper|WorldSnapshot|PermanentGrid|Topology|ConnectionIndex|CableEntityFrame|CableSavedState|Catalog|StartupLineReplay|Handoff|CablePlacementPlan", name):
        return "Electrical API / topology / persistence"
    if re.search(r"Parity|Mna|Solver|StandaloneNetwork|Circuit|Physics|Thermal|Model|Energy|Battery|Protection|Reference|Measurement|DM300|Phasor|Frequency|Transformer|Inverter|Resistor|Source|Cable|Arc|Discharge|Tesla|Winding|Rectifier|Reactive|Exposure|Insulation|Voltage|Ground|Earth|Core|Line|Ringing|ThreePhase", name):
        return "Electrical / mathematical / physical models"
    return "Other unit tests"

def counts(cases):
    return [sum(v == s for v in cases.values()) for s in ("PASS", "FAIL", "SKIP")]

def line(s):
    print(s)

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("current", type=pathlib.Path)
    parser.add_argument("--baseline", type=pathlib.Path)
    parser.add_argument("--output", type=pathlib.Path)
    args = parser.parse_args()
    current, bench = read(args.current)
    baseline = read(args.baseline)[0] if args.baseline else None
    output = []
    def emit(s):
        output.append(s)
        line(s)
    emit("# IED regression evidence")
    emit("| Suite | Passed | Failed | Skipped |")
    emit("|---|---:|---:|---:|")
    for group in sorted({category(k[0]) for k in current}):
        p, f, s = counts({k:v for k,v in current.items() if category(k[0]) == group})
        emit(f"| {group} | {p} | {f} | {s} |")
    p,f,s = counts(current)
    emit(f"| **Current total** | **{p}** | **{f}** | **{s}** |")
    emit("")
    for k,v in sorted(current.items()):
        if v != "PASS": emit(f"- {v}: {k[0]}.{k[1]}")
    bad = not current or f > 0
    if baseline is not None:
        bp,bf,bs = counts(baseline)
        missing = sorted(k for k,v in baseline.items() if v == "PASS" and current.get(k) != "PASS")
        shared = sum(v == "PASS" and current.get(k) == "PASS" for k,v in baseline.items())
        emit(f"Baseline 129.3: {bp} passed, {bf} failed, {bs} skipped; {shared} passing test identities shared.")
        emit(f"New test identities: {len(current.keys()-baseline.keys())}; baseline passing tests no longer passing/present: {len(missing)}.")
        for k in missing: emit(f"- BASELINE REGRESSION: {k[0]}.{k[1]} ({current.get(k,'MISSING')})")
        bad |= not baseline or bf > 0 or bool(missing)
    emit("")
    emit("## Solver timing (informational, not a performance threshold)")
    for sample in bench: emit("- " + sample)
    if not bench: emit("- NOT RUN / no timing samples recorded.")
    emit("")
    emit("NOT VERIFIED: live Forge client/server, pixel-level GPU rendering, real chunk unload/reload, RAM/FPS, world effects, startup without Power Grid.")
    emit("Status: " + ("FAIL / incomplete evidence" if bad else "PASS for executed checks only"))
    if args.output:
        args.output.parent.mkdir(parents=True,exist_ok=True)
        args.output.write_text("\n".join(output)+"\n",encoding="utf-8")
    return int(bad)

if __name__ == "__main__":
    sys.exit(main())
