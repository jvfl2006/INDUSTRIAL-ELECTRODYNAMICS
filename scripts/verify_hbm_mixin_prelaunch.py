"""Stop startup regressions from loading Minecraft Block before mixin PREPARE.

This guard specifically protects PuzzlesLib BlockAccessor and other mods with
Block-targeted mixins. It does not claim to reproduce the full user's modpack.
"""
from pathlib import Path
path=Path("src/main/java/io/github/jvfl2006/industrialelectrodynamics/mixin/IedRorMixinPlugin.java")
src=path.read_text(encoding="utf-8")
assert "FMLLoader.getLoadingModList()" in src
assert 'getModFileById("hbm_m")' in src
for unsupported in ("Class.forName(", ".loadClass(", "BoxDuctBlock.class", "getDeclaredMethod("):
    # Only executable calls count; comments can describe the forbidden behavior.
    code="\n".join(l for l in src.splitlines() if not l.strip().startswith(("//","*","/*")))
    assert unsupported not in code, f"mixin plugin may eagerly resolve a Block: {unsupported}"
for name in ("HbmBoxDuctConnectionMixin","IedRorInterfaceMixin","LeviathanProxyRorMixin","HbmVirtualRttyMixin"):
    assert f'name.endsWith("{name}")' in src, name
print("IED_STARTUP_CLASSLOADING_GUARD_PASS: optional HBM mixins gated via metadata, no eager Block loading")
