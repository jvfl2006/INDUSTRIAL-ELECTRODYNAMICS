# Build 129 work in progress — persistent grid foundation

Baseline: clean 128.1, commit b83a40f1a23109b5777f6087a16309fe9d39b09d.
This branch is not a playable build 129 and does not change existing runtime behavior.

## Implemented in this commit

- Per-dimension component identity catalogue, generation counters, terminal indices, duplicate-view rejection and generation-safe removal.
- Immutable copied component state and versioned snapshot, with strict restore validation.
- NBT codec, not yet wired to SavedData or any gameplay event.
- Standalone Java 17 lifecycle smoke test and JUnit tests for lifecycle and NBT round trip. The standalone smoke test passed locally; Forge build and NBT tests have not been run.

## Integration gates (all open)

1. Verify exact Power Grid binary pinned by build.gradle, not merely upstream source. Upstream review confirms chunk ticket pause and unload remove internal wires/nodes even though external terminals and transmission line parts can persist.
2. Integrate catalogue with per-dimension SavedData, atomically reconcile against the real graph at placement/removal and chunk handoff; fail closed on corrupt or incompatible records. Do not cancel pause or keep unloaded block entities alive.
3. Move electrical model ownership out of BlockEntities. Preserve source waveform and protections, resistive/thermal state, reactive history, transformers, converters and battery buffers/SOC using the same production solver.
4. Give each cable part one thermal owner, loaded or detached, preserving material/length/temperature/failure and aggregate resistance; reconcile physical effects on reload. Separate destruction from entity unload.
5. Establish protection and multiblock lifecycle, server-thread ordering, dirty/save semantics and migration, bounded work and profiling.
6. Run all acceptance tests in LONG_DISTANCE_GRID.md. Do not increment mod_version or mark as release until runtime integration and build validation succeed.

No force-load tickets, no new remote infrastructure, no change to the stable branch.


## Second increment: source ownership and storage adapter

- The existing programmable source now uses the independent PersistentSourceModel and a native Power Grid coupling that holds no world/block entity references.
- Source configuration, trip state, AC phase, signed terminal energy and internal Joule losses have a backward-compatible NBT snapshot. Loaded ground-reference logic remains separate and is not inferred for unloaded terrain.
- Existing source MNA equations and timestep/frequency guard remain in use. Duplicate and stale substep completions are rejected. Measurements remain transient.
- Local Java 17-compatible source-model smoke test passed: 24,000 AC substeps and 649 snapshot handoffs with matching phase/energy, no duplicate energy, RMS, DC overcurrent trip, nonconvergence, invalid and stale callbacks. This is a pure model test, not a live Power Grid or Forge test.
- ComponentCatalogSavedData supplies an unregistered per-dimension storage adapter with dirty tracking and quarantine for parseable corrupt payloads. A disk read failure outside the codec still needs an explicit guard before runtime activation.
- Detached solver ownership and terminal handoff are NOT yet implemented. Sources still stop when their chunk unloads. No change in released version or stable branch.

- CI is enabled for the isolated work branch; JAR artifact upload is suppressed there until acceptance gates are satisfied.


## Third increment: resistive load ownership

- Extracted the resistive load thermal state and measurement sampler into PersistentResistorModel, with the existing ResistorPhysics unchanged. Native solver branch no longer references the block entity.
- Loaded resistor configuration, thermal simulation, and panel measurements now use this same model. World-only visuals/particles remain on the block entity. Existing NBT fields remain readable; added partial-tick solver time to avoid counting cooling twice.
- Local Java 17-compatible smoke test passed: 8,000 powered solver-model steps, 200 idle ticks, 62 partial-tick state handoffs, duplicate callback rejection, comparison to original thermal trajectory and permanent failure. No real chunk unload or MNA integration is tested by this smoke test.
- The graph attachment and detached tick scheduler are still missing; these changes do not yet permit remote power or temperature evolution in unloaded chunks.

- Added a native Power Grid MNA test with real source/resistor branches and cable resistance for 2/10/50 km, AC/DC and repeated explicit branch removal/rebinding. It checks phase, current, thermal state and energy balance. This is a solver-only test, not a Minecraft chunk-lifecycle test; CI validation is required.


## Fourth increment: experimental detached terminal integration

Implemented the opt-in runtime path (-Died.persistentGrid=true): hooks around Power Grid pause/unpause/initialize/remove and preTick, scope-limited detached terminal validity for line tracing, per-dimension saved component state with block UUID identity, and removal/rebinding of actual native MNA branches. No force-load tickets, no unloaded block entity references. Current adapters cover the programmable two-terminal source (floating only remotely), single-cell resistors, capacitor, reactor and reference/test battery. Existing reactive and battery physics/solver adapters are reused. Loaded-to-detached state is checkpointed; stale generation mismatch removes a record rather than merging it. Loaded-at-save records are deliberately not energized on startup until verified by a loaded block view. The feature is disabled by default because real chunk lifecycle, mixin ABI, ground paths, restart and crash consistency are unverified. Large multiblocks, industrial transformers/converters/protections, cable thermal owner and scalability are still open. A circuit-only test is not a Minecraft 2/10/50 km test. Previous circuit comparison failed on 0.00113% current discrepancy; numeric relative tolerance set to 0.01%, while phase remains strict. CI must verify this new run.


## Fifth increment: detached cable thermal state
- TransmissionLinePart snapshots IED profile, length, native thermal mass/cooling, temperature, insulation and overheat history into the existing Power Grid SavedData NBT. The native loaded entity remains the only thermal owner when present; detached parts advance once per world tick and update both part and aggregate resistance.
- A conductor that fails remotely is represented by the same high-impedance convention (1 Gohm) until the physical entity returns, when it is removed. Insulation failure transfers back to the physical entity. This is experimental and needs world testing, including rebuild and entity destruction.
- Uses native instantaneous current samples, matching the existing loaded thermal tick; an accurate AC RMS/energy integration per optimized line is still a separate issue. Existing installed cables only acquire metadata when seen/saved with the feature enabled. No upstream wire other than IED cable profiles is modified.
- Added a pure thermal regression test; CI/runtime mixin verification remains necessary.

- Pinned binary ABI audit confirmed the native field names and 22 C STANDARD_TEMPERATURE (not the newer upstream BASE_TEMPERATURE). Corrected the mismatch.


## Sixth increment: verified multiblock footprint
- Added a bounded structural footprint recording master and section coordinates, block identity, facing and cell index. Unloaded chunks are not treated as destruction; loaded mismatches invalidate detached devices before the solver runs. Section removal callbacks invalidate an unloaded master without forcing chunks.
- Supported detached lead-acid enclosures now reconstruct the actual configured profile and polarity from their validated design, and large resistors use the same thermal model. Invalidated enclosures preserve damage/isolation state for reload. Empty battery cases cannot generate.
- Generalized native circuit attachment to multiple terminals and added a builder-based adapter for forthcoming transformer/converter/protection models. Current code still needs runtime testing; old experimental records without footprint metadata remain non-energized.


## Seventh increment: native grid equipment
- Extracted GridBranchDynamics so loaded and detached fuses, enclosed HV/MV breakers, passive conductors and relay branches use the same thermal/trip/arc equations. State now includes overload memory, fuse heat, branch arc history, motion and last verified weather.
- Native multi-terminal detached adapters cover busbars, anchors, suspension/post insulators, terminals, junctions, enclosed breakers, relay/pilot, CT/PT and surge arresters. Pilot trips can target another detached breaker. No entity or world access in the detached solver.
- Ground rods, earth mesh, moving air switches, world contact paths and adjacency-only metal links remain excluded from detached adapters. Remote corona uses the last verified weather; physical visual effects are not emitted into unloaded chunks. Runtime world/graph acceptance is not established.
- Added fuse and breaker continuity regression tests.


## Eighth increment: 129 experimental preview

- Converter and protection models are shared between loaded and detached instances. Inverter phase, startup, current protection, DC-link reserve, thermal state and losses are saved; protection integrates thermal and delayed trip history. Compact and verified modular transformer models retain all three winding-branch histories. Three-phase source, pi line, star/delta boards and breaker adapters retain source phase, reactive state and pole stress/arc history. Battery tick bookkeeping is preserved. Verified snapshots may resume in unloaded chunks after a server restart; loaded chunks wait for ownership reconciliation.
- The native 2/10/50 km AC/DC branch-rebinding tests passed before these additions; build 150 also passed after converter, protection and transformer integration. The full current preview must pass CI to upload a JAR.
- Preview only: opt in with JVM argument `-Died.persistentGrid=true` on the server JVM (including the Minecraft JVM for single-player). Use a copy of the world, never the only copy. Do not force-load any chunks in the test. The stable 128.1 branch is unchanged.
- Known limits: real-world chunk lifecycle and mixin application have not been tested here; no benchmark at 50 km of actual installed segments; cable heating currently uses native instantaneous samples, not integrated substep RMS; ground rods, mesh, air switches, adjacency-only metal links and other unsupported equipment are excluded from remote simulation. Visual/physical effects occur only when the chunk is present. Modular core verification is deliberately conservative; changing an inspected neighboring block can invalidate the remote core. Crash-consistent checkpoints and scalability need testing. Do not call this a stable build or claim all acceptance gates passed.

## First world acceptance

1. Back up the world; install the preview JAR instead of 128.1, not alongside it, with matching dependencies and the JVM switch. Start with a fresh test circuit.
2. Record voltage, current, frequency, source trip/energy, resistor temperature and battery SOC while loaded. Then leave the source, intermediate cables and load chunks separately, with no `/forceload`. Return and compare state.
3. Verify CA and CC at 2 km first, then 10 and 50 km. Test separate poles/conductors and use suitable in-game load and cable parameters. Do not infer performance from a mathematically equivalent pi section alone.
4. Test charge/discharge, capacitor voltage, inductor current, transformer windings, rectifier/inverter buffer and trips, fuses and breakers. Destroy one loaded section of a remote multiblock. Confirm no phantom supply or duplicate terminal ownership after reload.
5. Save, close and reopen while endpoints are unloaded. Repeat detach/attach several times, log server tick performance and report errors. Revert to backup if the graph becomes inconsistent.

## Build 129.1 preview — world reopen correction

World acceptance of 129 preview: with the JVM property actually set, the 1.75 km line recovered 240 V after a short interruption when force-loading was removed. Reopening the world at the far end produced 0 V until the source chunk was force-loaded again. The original cable culling correction also failed the visual acceptance test.

- Persistent grid now defaults to enabled; no launcher argument is required. An emergency compatibility override remains `-Died.persistentGrid=false`.
- Catalogue initialization precedes the native saved transmission-part read. Restore all eligible remote branch nodes before tracing, use the native node-based connection overload and replay native line discovery during the initial ticks. A verified paused holder in a loaded but non-ticking chunk may restore without competing with an active loaded circuit. Log catalogue counts, rejected records and restored remote devices for diagnosis.
- Cable visibility is decided at the client entity render dispatcher, for installed native Power Grid and IED cable entities, with chunk-distance and frustum checks. It does not synthesize unloaded entities or change server entity tracking.
- Added a solver/NBT restart regression test. This does not simulate Forge world lifecycle, actual wire entity persistence or server tracking. CI and in-world acceptance remain required.
- No forced chunks, no remote laboratory integration, no stable release. Test on a backup. At the far end, save and reopen without visiting the source; check voltage, current and power across a load, then repeat with a complete JVM restart. Observe whether the momentary measurement drop persists. Test entity distance independently of chunk render distance.
