#!/usr/bin/env python3
import csv,sys
from pathlib import Path
p=Path(sys.argv[1])
def read(v):
    f=p/v/'summary.csv'
    return {r['key']:r for r in csv.DictReader(f.open())} if f.exists() else {}
b,c=read('baseline'),read('candidate')
with (p/'comparison.csv').open('w') as f:
    w=csv.writer(f);w.writerow(['key','baseline_validity','candidate_validity','baseline_p50_ns','candidate_p50_ns','baseline_p95_ns','candidate_p95_ns','baseline_p99_ns','candidate_p99_ns','p50_ratio_not_acceptance','baseline_source_j','candidate_source_j','baseline_load_j','candidate_load_j'])
    for k in sorted(b.keys()|c.keys()):
        u,v=b.get(k,{}),c.get(k,{})
        try: ratio=float(u['p50_ns'])/float(v['p50_ns'])
        except (ValueError,ZeroDivisionError,KeyError):ratio=''
        w.writerow([k,u.get('validity'),v.get('validity'),u.get('p50_ns'),v.get('p50_ns'),u.get('p95_ns'),v.get('p95_ns'),u.get('p99_ns'),v.get('p99_ns'),ratio,u.get('source_terminal_j'),v.get('source_terminal_j'),u.get('load_resistor_j'),v.get('load_resistor_j')])
print((p/'comparison.csv').read_text())
