# Long-distance grid milestone — experimental

## Reproduced in a real world

A two-conductor line between (-235,-60,350) and (-220,-60,2100), approximately 1750 m endpoint separation, used predominantly 240 mm² aluminium cable. At 240 V RMS / 60 Hz, the unloaded voltage reached 240 V while the source was loaded. Removing the source's force-loaded chunk immediately removed output; reloading it restored output. Conversely, unloading the resistive load reduced source current to effectively zero, and reloading it restored about 0.229 A / 54.896 W. The circuit recovered after save/reopen. The two load measurements imply approximately 0.717 ohm total series resistance including the 0.01 ohm source resistance; exact conductor length, temperature and connections were not isolated. Unloaded thermal evolution was not tested. The user's visual test confirmed increasing Entity Distance restores cable visibility.

## First implementation: client cable visibility

Only installed IED hanging/routed cables use the effective client chunk render distance instead of the normal entity distance slider. The existing Power Grid world-space bounding box and frustum are used. Upstream hanging-wire LOD already exists; keep it rather than introducing a duplicate geometry generator. The client change neither requests chunk tickets nor expands server entity tracking. A cable must still be present on the client to render. Dedicated server and client startup, actual visibility with normal entity distance, both cable types, frustum edges and frame-time comparisons remain acceptance gates.

## Persistent simulation — design and required implementation, not yet shipped

Do not cancel ElectricBehaviour.pause/unload or retain unloaded BlockEntity instances as active components. Their callbacks can access terrain, neighbours, entities and structures, and stale references can duplicate circuits on reload. The existing Power Grid WorldNetworks SavedData persists transmission line parts, not independent active component state. Review the exact pinned upstream binary before modifying lifecycle.

Use one per-dimension authoritative electrical graph and existing MNA solver. Split electrical state and terminal identity from Minecraft block/entity views. A versioned SavedData catalogue must identify masters by dimension, block position, equipment type, stable terminal indices and generation; preserve topology and saved device state. Each equipment family needs an explicitly tested detached adapter using the same production physical model, not an approximate parallel solver. World views bind/unbind without creating a second electrical element. Real placement/removal and structure invalidation must be separate from chunk unload. Load/reload reconcile identities and reject stale generations. Never silently retain a destroyed component. Persist changes on server thread; avoid retaining LevelChunk, BlockEntity or Entity references. No force-loading as normal operation.

Implementation sequence:
1. Stable terminal identities and authoritative model ownership; atomic attach/detach/reconcile with topology migration and tests.
2. Programmable source and resistive loads: preserve waveform phase, settings, trip state, resistance, thermal capacity, accumulated energy. Do not infer a remote ground from unloaded terrain.
3. Reactive devices, transformers, converters and batteries: preserve capacitor charge, inductor current/flux, converter buffers, state of charge, temperature, losses and protection history.
4. Cable parts: stable part ID, material/section/length, temperature, insulation failure, resistance; one thermal owner whether loaded or not. Update the existing optimized line aggregate consistently. Queue physical visual/drop reconciliation; ensure failed cables no longer conduct before chunk reload.
5. Protection and multiblock devices: explicit topology and state; deterministic trips, fuse damage and contact transitions. Distinguish electrical/thermal state from effects requiring loaded world entities. On ambiguous structure or environmental state, fail safely and surface diagnostics.
6. Versioned save/restart and old-world migration, bounded work queues, profiling and memory budgets. Do not mark complete until repeated load/unload cycles prove no duplicates, state rollback, phantom generation or lost failures.

## Distant Horizons — optional future integration

Terrain LOD does not automatically include wire entities. Investigate the exact Forge 1.20.1 DH API/version and existing entity LOD integrations before selecting an approach. A separate, versioned visual segment catalogue may support a client-only far-distance renderer, with bounded spatial subscriptions, material/colour/sag, deletion invalidation, dimension/world identity, and a strict handoff between normal and far meshes. No mandatory DH dependency; no server electrical effects. Preserve existing near geometry and benchmark LOD. Do not claim DH support until a real client test succeeds.

## Acceptance matrix (not yet passed for new implementation)

- Real loaded/unloaded source and load, without force-load, at 2/10/50 km; both conductors, DC and AC, measured voltage, current, frequency, phase and power.
- Compare loaded vs detached resistor, cable, battery, converter, fuse and breaker trajectories for equal simulation time. Check energy input/output/loss/stored-energy balance and thermal/insulation failures.
- Remove/rebuild equipment and wires, repeated chunk handoff, save/restart, multiple players and dimensions. Check graph counts and no duplicate source/load.
- Measure tick time, memory and frame time on progressively larger networks; retain original Forge GameTests and Laboratory split checks.
- At ordinary Entity Distance, check hanging and routed wires near/far in 8/16/32 chunk views and with/without DH; check deletion, reconnect, camera direction and segment seams. Server tracking and unloaded geometry remain separate tasks.
