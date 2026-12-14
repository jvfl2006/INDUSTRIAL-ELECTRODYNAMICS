# Industrial AC collector 172.57 — 3D model and native-output candidate

Experimental source branch: `wip-industrial-ac-collector-17257`. No claims of tested in-world assembly or released JAR.

## Purpose
A physically larger AC collector for Leviathan-driven generators that **reuses the existing `generator:ac_star` solver, rotary coupling, electrical energy ledger and seven-tab generator UI**. The original `generator_ac_pickup_star` block remains unchanged for existing worlds.

## New electrical blocks
- `generator_ac_pickup_star_industrial`: single native alternator owner (one for each shaft). The four original master node IDs remain A/B/C/N; its local cable pads are intentionally hidden.
- `generator_industrial_outlet_a`, `..._b`, `..._c`, `..._n`: four actual IED two-terminal passive connectors, each with one external copper/neutral bushing and one private backend contact to the matching native generator terminal. No additional EMF source.
- `generator_industrial_cabinet_base`: non-electrical structural cabinet, optional for appearance.

## Gallery footprint and orientation (first candidate)
The industrial collector master replaces the original star pickup at the generator shaft end, preserving its axis.
Build four cabinets on the same level, at lateral offsets -2, -1, +1 and +2 relative to the master. Then place the corresponding phase output **one block above** each base.
For master **axis Z**, the lateral direction is +X. For master **axis X**, the lateral direction is +Z. For vertical master **axis Y**, use +X.
Left to right along that lateral line, the outlets are **A, B, C, N**. The phase outputs only place when their required master exists at the exact relative position; a misplaced output cannot silently join an unrelated generator.
Optional cabinet base at master-above closes the upper crosshead. Total suggested visual gallery: **five blocks wide, two high, one block deep**, with additional cabinet-back layers possible as decoration.

## Models and materials
Six new baked JSON block models and matching item models (no third-party assets):
- Machined steel master flange, dark rotor throat, copper transfer windows, peripheral service ribs.
- Deep steel cabinets with corner braces, louvers, copper internal viewport, bolted top.
- Four separated porcelain stepped bushings, plated copper phase terminals and silver neutral terminal, distinct colored identification strips.
- Reinforced cabinet-base modules with large inset doors and service vents.

No large cross-block single-mesh model, no forced chunk loading or shader-only animation. The core keeps the existing dynamic rotor, while all external cabinets are static baked block models. Existing atelier steel/copper/ceramic/vent textures are reused.

## Electrical contract
One AC_STAR generator, four passive outlets. Each outlet's internal terminal 1 is wired by durable native topology to its matching master A/B/C/N, while external terminal 0 is cable-accessible.
No direct local cable pads on the industrial master. The original legacy collector and connectors remain unchanged. An isolated/disconnected outlet never creates voltage.
Remote topology is accepted only at the expected phase-specific position and only if the target master is marked industrial, not merely based on proximity.

## Adjustable protections
This candidate **reuses** the current `EmbeddedAcGenerator` voltage/current/temperature protection controls. As verified in source, the config validators require positive finite numbers for voltage and current, and finite temperatures >= absolute zero; they do not impose a fixed maximum threshold. UI uses free numeric fields. Protection values do not modify the physical generation magnitude.
No new thermal/overvoltage/current thresholds have been added for industrial outlets. Numerical solver errors still require correct handling rather than being suppressed.

## Pending verification
- Forge compilation, registry item/catalog and asset loading.
- Creative world placement on axis Z, X and Y, including shaft mechanical behavior and GUI.
- Native solver integration: each remote A/B/C/N outlet must match the same master terminal, without duplicate sources; test removed/replaced master, chunks, save/reload.
- Pick/place/cut cable on each bushing, no cable connection to hidden master terminals.
- Oculus + Complementary visual screenshots at multiple viewing angles with the gallery and rotating hub.
- Benchmark four complete galleries; adjust proportions/textures based on screenshots before release.
- Recipes and optional one-click assisted multi-block placement are intentionally not included in this modeling candidate.

This is a **model + source integration candidate**; do not call it a finished or tested production build.

## 172.57.2 corrective installation hotfix
The four phase items now use `IndustrialCollectorOutletItem` instead of plain `BlockItem`.
Hold any A/B/C/N outlet item and **right-click the industrial collector master itself**.
The item computes the matching terminal position from the placed master's actual AXIS
(X, Y or Z), creates a synthetic placement hit on that free cell and delegates
to Minecraft's standard BlockItem placement. No raw setBlock, no overwrites,
and no chunk loading; if the target is occupied, an action bar message displays
its exact coordinates. Normal manual placement at the predefined coordinates remains.
The separate models, existing-world registry names and native phase topology
are unchanged. This fixes difficult manual placement but does not purport to
complete the still-pending cohesive multiblock design or in-world connection tests.
