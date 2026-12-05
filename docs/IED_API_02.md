# IED API 0.2 — read-only observability

Base: 129.4 (686fa83bd92a78e022804eacd010a4800f58864c), itself the complete 129.3 addon. No solver or NBT migration. No changes to equipment registries, resources, recipes, interactions or electrical circuit construction. Existing PG dependency stays mandatory.

The pure Java DeviceReadAccess extends the source read contract with immutable snapshots. The adapter reads the existing live models, existing cached catalogue states (explicit CHECKPOINT provenance), native external nodes and saved transmission-line parts. Terminal voltage is an instantaneous solver reference voltage, not RMS or a guaranteed earth voltage. A bound node or resolved cable is not proof of energization. An absent value is unknown, not zero. Detached equipment can be bound but not solved; only published measurement windows are exposed. Remote battery chemistry state is available but its port measurement is not; remote reactives expose history, not an invented RMS meter. Tesla, grounds, mesh and air switches remain subject to their original loaded-world behavior. No detached capability is created by this change. Raw contact/shock and arc-event APIs, DM-300 port interactions, mutation/circuit-building contracts, and non-transmission native edges are not migrated.

## Commands (operator, current dimension)

- /ied api status
- /ied api source <x> <y> <z> (unchanged diagnostic)
- /ied api device <x> <y> <z>
- /ied api terminal <x> <y> <z> <zero-based terminal index>
- /ied api cables <x> <y> <z> (saved transmission parts attached to a block, first 12 shown; API caps result at 64)
- /ied api graph (counts native transmission parts and external nodes, not every electrical branch)

Queries do not load chunks, create graph nodes, bind/unbind circuits, solve a step or call mutating persistence writers. The graph reference is taken from an existing preSolve callback only when the persistent runtime is enabled and its catalogue is not quarantined. No graph scan occurs until a command requests one. All queries run on the server thread. Graph queries are O(number of native saved parts/nodes) on demand; no periodic traversal added. Metrics are selected, not a copy of the GUI NBT; keys and units are provisional.

## Acceptance

Run existing tests, snapshot invariants, API standalone javac, and the existing full-JAR asset checks. Verify no existing numerical implementation or resources changed. Then test in a copy of the 129.3/129.4 world: all old circuits and panels, cable rendering, compare device diagnostics to GUI, source/load across teleport and reload. Inspect unresolved parts and terminal status before/after visiting source. API observes, never repairs topology. Do not replace the known-good world or merge until tested in game.
