# Build 130 — native grid rewrite (prototype, not a finished migration)

The repeated 129/129.1 restart and entity-distance failures motivated replacing the cable ownership, not another PG mixin. This branch preserves the old build untouched. The new target in native130 is a **standalone Forge 1.20.1 prototype** with only Forge and Minecraft dependencies. It is not the complete Industrial Electrodynamics mod: it deliberately excludes all legacy block entities, mixins and equipment until they are ported and tested.

## Implemented

- Native logical entities with UUID terminals, cable IDs, topology and independent spatial chunk index. A cable never spawns a Minecraft entity or a PG wire entity.
- Own sparse nodal factorization with one reference per floating island, Thevenin source, resistive load and AC substeps. Integrated Joule energy, temperature-dependent resistance, insulation and conductor failure. Geometry uses small-sag parabolic curve, Simpson arc length. No reactance, skin effect, inductive line coupling, nonlinear power electronics or terrain grounding yet.
- Versioned binary snapshot restored independently of chunks; Forge per-dimension SavedData adapter. Parseable invalid data is quarantined. Crash consistency and chunk-file/device identity mismatch still require tests.
- Own network channel and world-pass procedural tube mesh, based on server chunk range and actual client chunk availability. No entity distance option, no PG tracking. 8192 wire packet cap, bounded subscription radius; visually enlarged radius, plain colors, no textured mesh yet.
- Own native Item, Block and BlockEntity prototypes for source, 100-ohm load and junction. Creative-only placement; click right/left top terminal on devices, select another terminal, sneak on second click to remove a connection. Real block removal removes attached logical cables; unloading does not. No migration of old items or cables, no collision, shocks, arc contact, DM-300 or equipment GUI integration yet.
- Commands /iednative bench <metres> ac|dc, /iednative status, /iednative clear (destructive for native test records only; native blocks remain and can register again). Bench creates virtual terminals and two parallel 80 m span conductors, no terrain blocks or force-load tickets.

## Acceptance

Run native independent Java 17 CI: actual individual cable spans for 2/10/50 km, DC and 60 Hz AC, analytic current/voltage/power, energy conservation, snapshot round trip, restart under load, cable break, invalid snapshot rejection, spatial index and insulation failure.

Build standalone: gradle -p native130 clean build with Gradle 8.8 and Java 17. Verify Forge-only metadata and no legacy classes in the jar. Test with a fresh Forge-only profile and disposable world. Do NOT install as replacement for 129.1 in an existing save. Place own source/load/junction blocks and cable items; measure on the load. For automated virtual test, /iednative bench 2000 ac, teleport to reported far end, /iednative status, exit/reopen without visiting the source, then fully restart JVM. Repeat 10000 and 50000. Set entity distance minimum while chunk render distance stays high.

## Full 130 release blockers

Port native terminals and lifecycle to every existing equipment family (sources, reactors, capacitors, transformers, converters, batteries, protections, three-phase, ground, arcs, Tesla), own block interactions and multiplayer, native contact geometry, DM-300, compatibility adapters, migrate old wires with stable identities, upgrade tests for nonlinear/reactive solver and save integrity, actual in-world acceptance and profiling. Only then remove PG dependency from the complete legacy mod target. Do not release or advertise this as the finished 130.
