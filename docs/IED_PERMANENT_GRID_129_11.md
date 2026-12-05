# 129.11 — Permanent logical topology (experimental)

Based on 129.10. The Java MNA and all production equipment/physics code are unchanged. The full mod still runs Power Grid in gameplay. The new classes are not registered with game events, not attached to world blocks, and do not read the old catalog automatically.

## Logical ownership

- Each device has a stable UUID, dimension-local packed block position, type and copied checkpoint payload.
- Each terminal is identified by device UUID + terminal index. Each cable has a UUID and two terminal references, plus its explicit electrical resistance.
- The manager validates terminal identities, positions and ownership and groups devices into independent scheduling islands. All poles of a device form one scheduling group; actual conductance, open contacts and isolation remain the numerical model's responsibility.
- The creating thread exclusively owns the manager. One explicit tick advances each island once using the requested number of MNA substeps, then advances its device models once. Duplicate or reversed game ticks are rejected. Failed ticks latch the manager in a fault state rather than automatically replaying partial physics.
- View presence is diagnostic only; it never removes, recreates or advances a circuit. There is no chunk or Level dependency.
- Actual topology edits are staged before replacing affected islands. Unaffected islands retain the same solver/model objects and reading state. Changed islands are reconstructed from model checkpoints, so their solver warm-up and transient measurement history can reset. No claim of bit-exact continuity through actual rewiring or reload.
- A resistance edit updates the existing cable branch without rebuilding topology. This is an explicit resistive cable, not yet the complete IED cable thermal/inductive/capacitive model.
- Readings are absent until a converged solve; no fabricated zero for missing/different islands.

## Persistence

Schema 1 uses NBT with stable device/cable IDs and existing device checkpoint payloads. Save/restore reconstructs the circuit without any physical block being loaded. The dedicated SavedData envelope (ied_embedded_grid_v1) can be registered by a later exclusive world owner. An invalid schema or invalid topology is quarantined, retaining the input tag. There is no current automatic disk registration or legacy migration. The owner must mark successful edits dirty and advance exactly once per tick; no concurrent Power Grid ownership.

## Verification scope

Automated tests compare a 1,750-block source/load pair under changing view presence with a control, exercise compressed NBT round-trip, actual split/merge, preservation of unaffected islands, duplicate tick rejection, invalid edits and quarantine. This is a logical model test, not an actual Minecraft teleport/chunk-unload test. Cable installation/rendering, full thermal behavior, terrain grounding, arcs, DM300 and unported equipment still require world adapters. Before gameplay activation, implement an exclusive ownership handoff, old-save migration and independent EJML runtime packaging; confirm backend and numerical parity in actual worlds.
