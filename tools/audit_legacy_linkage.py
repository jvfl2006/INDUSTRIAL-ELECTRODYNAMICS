#!/usr/bin/env python3
"""Conservative constant-pool linkage inventory, not a runtime reachability proof."""
import argparse
import collections
import json
import re
import struct
import zipfile
from pathlib import Path

IED = "io/github/jvfl2006/industrialelectrodynamics/"
PG = "org/patryk3211/powergrid/"
REF = re.compile(r"(?:io/github/jvfl2006/industrialelectrodynamics/|org/patryk3211/powergrid/)[A-Za-z0-9_$/]+")
def refs(data):
    if data[:4] != b"\xca\xfe\xba\xbe":
        raise ValueError("invalid class header")
    count = struct.unpack_from(">H", data, 8)[0]
    i, pos, found = 1, 10, set()
    while i < count:
        tag = data[pos]
        pos += 1
        if tag == 1:
            length = struct.unpack_from(">H", data, pos)[0]
            pos += 2
            value = data[pos:pos + length].decode("utf-8", errors="replace")
            pos += length
            found.update(REF.findall(value))
        elif tag in (3, 4, 9, 10, 11, 12, 17, 18):
            pos += 4
        elif tag in (5, 6):
            pos += 8
            i += 1
        elif tag in (7, 8, 16, 19, 20):
            pos += 2
        elif tag == 15:
            pos += 3
        else:
            raise ValueError(f"unknown constant pool tag {tag}")
        i += 1
    return found

def audit(path):
    with zipfile.ZipFile(path) as z:
        classes = {n[:-6]: refs(z.read(n)) for n in z.namelist()
                   if n.startswith(IED) and n.endswith(".class")}
    edges = {k: sorted(v & classes.keys() - {k}) for k, v in classes.items()}
    direct = {k: sorted(x for x in v if x.startswith(PG)) for k, v in classes.items()}
    direct = {k: v for k, v in direct.items() if v}
    reverse = collections.defaultdict(list)
    for a, links in edges.items():
        for b in links:
            reverse[b].append(a)
    # BFS from direct dependency roots gives a reproducible shortest path.
    next_hop = {k: None for k in direct}
    queue = collections.deque(sorted(direct))
    while queue:
        b = queue.popleft()
        for a in sorted(reverse[b]):
            if a not in next_hop:
                next_hop[a] = b
                queue.append(a)
    def route(k):
        chain = [k]
        while next_hop[chain[-1]] is not None:
            chain.append(next_hop[chain[-1]])
        return chain + [direct[chain[-1]][0]]
    def short(x):
        return x.removeprefix(IED).removeprefix(PG)
    affected = {k: route(k) for k in sorted(next_hop)}
    frontier = {k: [x for x in edges[k] if x in direct] for k in sorted(affected)
                if k not in direct}
    frontier = {k: v for k, v in frontier.items() if v}
    native = {k: v for k, v in affected.items()
              if k.removeprefix(IED).split("/")[-1].startswith("Native")}
    print(f"IED classes: {len(classes)}; direct PG linkage: {len(direct)}; "
          f"potential indirect linkage: {len(affected)-len(direct)}")
    print("Native-name paths (includes intentionally legacy fixtures/guarded paths):")
    for k, chain in native.items():
        if "$" not in k:
            print("  " + " -> ".join(map(short, chain)))
    print("Direct-boundary callers outside the direct dependency set:")
    for k, links in frontier.items():
        if "$" not in k:
            print("  " + short(k) + " -> " + ", ".join(map(short, links)))
    return {"classes": len(classes), "direct": direct, "potential_paths": affected,
            "native_paths": native, "frontier": frontier, "internal_edges": edges,
            "caveat": "Conservative constant pool references include descriptors and strings; "
                      "conditional or unexecuted code is not proof of runtime linkage."}

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jar", type=Path)
    parser.add_argument("--json", type=Path, required=True)
    args = parser.parse_args()
    args.json.write_text(json.dumps(audit(args.jar), indent=2, sort_keys=True) + "\n")
