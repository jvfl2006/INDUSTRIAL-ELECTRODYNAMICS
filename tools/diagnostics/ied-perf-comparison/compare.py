#!/usr/bin/env python3
"""Aggregate A/B repetitions without treating failed or under-solved grids as speedups."""
import csv, pathlib, statistics, sys, math
root=pathlib.Path(sys.argv[1])
groups={}
for file in sorted(root.glob("*.csv")):
    if file.name=="comparison.csv":
        continue
    version=file.stem.split("-")[0]
    if version not in ("baseline","candidate"):
        continue
    with file.open(newline="") as fh:
        for row in csv.DictReader(fh):
            key=(row["scenario"],int(row["copies"]),row["mode"])
            groups.setdefault(key,{"baseline":[],"candidate":[]})[version].append(row)
if not groups:
    raise SystemExit("No benchmark data")
print("| Scenario | Copies | Mode | Coordinator p95 A/B (ms) | Coordinator speedup | Accepted A/B | Wall interval p95 A/B (ms) | Gate |")
print("|---|---:|---|---:|---:|---:|---:|---|")
header=["scenario","copies","mode","reps_a","reps_b","coord_p95_a_ms","coord_p95_b_ms","coord_speedup","wall_p95_a_ms","wall_p95_b_ms","accepted_a","accepted_b","elapsed_a_ms","elapsed_b_ms","lag_a","lag_b","alloc_a","alloc_b","gc_a_ms","gc_b_ms","energy_a_j","energy_b_j","soc_a","soc_b","gate"]
out=[]
def med(rows,key):
    values=[float(r[key]) for r in rows if not r.get("error")]
    return statistics.median(values) if values else math.nan
for (scenario,copies,mode),pair in sorted(groups.items()):
    a,b=pair["baseline"],pair["candidate"]
    if not a or not b or len(a)!=len(b):
        raise SystemExit(f"Unpaired case {scenario}/{copies}/{mode}")
    ca,cb=med(a,"coordinator_p95_ms"),med(b,"coordinator_p95_ms")
    aa,ab=med(a,"accepted"),med(b,"accepted")
    ea,eb=med(a,"load_j"),med(b,"load_j")
    sa,sb=med(a,"min_soc"),med(b,"min_soc")
    reasons=[]
    if any(r.get("error") for r in a+b): reasons.append("execution error")
    for rows in ([r for r in a if not r.get("error")],[r for r in b if not r.get("error")]):
        if any(int(r["suspended_devices"]) or int(r["converter_faults"]) for r in rows):
            reasons.append("suspension/fault")
        if mode=="throughput" and any(int(r["accepted"])!=int(r["requested"]) for r in rows):
            reasons.append("incomplete")
    if any(int(r["forced_waits"])>0 for r in b if not r.get("error")):
        reasons.append("forced wait")
    # A paced run may legitimately retain a backlog; compare equal electrical history only.
    if mode=="throughput":
        if abs(ea-eb)>max(.01,.01*max(abs(ea),abs(eb))) or abs(sa-sb)>.001:
            reasons.append("physical divergence")
        if scenario in {"battery_load","inverter_three_balanced","inverter_three_unbalanced","rectifier_single","rectifier_three","room_loaded"} and min(ea,eb)<=.001:
            reasons.append("no useful load")
    elif aa!=ab:
        reasons.append("different accepted histories")
    gate="; ".join(sorted(set(reasons))) or "OK"
    speedup=ca/cb if not reasons and cb>0 else ""
    wa,wb=med(a,"wall_p95_ms"),med(b,"wall_p95_ms")
    print(f"| {scenario} | {copies} | {mode} | {ca:.3f} / {cb:.3f} | {speedup:.2f}x | {aa:g} / {ab:g} | {wa:.3f} / {wb:.3f} | {gate} |" if speedup!="" else f"| {scenario} | {copies} | {mode} | {ca:.3f} / {cb:.3f} | — | {aa:g} / {ab:g} | {wa:.3f} / {wb:.3f} | {gate} |")
    out.append([scenario,copies,mode,len(a),len(b),ca,cb,speedup,wa,wb,aa,ab,med(a,"elapsed_ms"),med(b,"elapsed_ms"),med(a,"lag"),med(b,"lag"),med(a,"coordinator_alloc_bytes"),med(b,"coordinator_alloc_bytes"),med(a,"gc_ms"),med(b,"gc_ms"),ea,eb,sa,sb,gate])
with (root/"comparison.csv").open("w",newline="") as fh:
    w=csv.writer(fh);w.writerow(header);w.writerows(out)
print("\nCoordinator timings exclude simulator parking but include authority submission, queries, polling and acceptance. These are not in-game MSPT.")
