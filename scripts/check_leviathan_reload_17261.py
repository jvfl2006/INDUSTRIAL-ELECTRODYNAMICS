#!/usr/bin/env python3
"""Regression gate: loading must never implicitly destroy Leviathan blocks."""
from pathlib import Path

root = Path("src/main/java/io/github/jvfl2006/industrialelectrodynamics/turbine/leviathan")
part = (root / "LeviathanPartEntity.java").read_text(encoding="utf-8")
proxy = (root / "LeviathanProxyEntity.java").read_text(encoding="utf-8")

def body(src, start, end):
    assert start in src and end in src, (start, end)
    return src.split(start, 1)[1].split(end, 1)[0]

ticking = body(part, "@Override public void tick(){", "@Override protected void write(")
assert "release();" not in ticking, "Automatic tick-driven dismantle reintroduced"
assert "level.removeBlock(worldPosition,false)" not in ticking, "Part self-deletion reintroduced"
assert "LeviathanReloadGuard.inspect(" in ticking, "Missing readiness gate"
assert "ready=false;return;" in ticking, "Unavailable structure must suspend operations"

proxy_check = body(proxy, "public boolean checkOwner(){", "@Override public void onLoad(){")
assert "removeBlock(" not in proxy_check, "Orphan cleanup during reload reintroduced"
assert "validProxyOwner(identity)" in proxy_check, "Proxy owner verification lost"
assert "level.scheduleTick(pos,this,200+random.nextInt(100))" in (
    root / "LeviathanProxyBlock.java"
).read_text(encoding="utf-8"), "Proxy retry scheduling lost"

assert "if(isSupervisor())release(worldPosition);" in part, "Explicit supervisor destruction must still dismantle"
assert "if(validProxyOwner(id))release(broken);" in part, "Explicit collision break must still dismantle"
print("IED_LEVIATHAN_RELOAD_17261_STATIC_GUARD_PASS")
