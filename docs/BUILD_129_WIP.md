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
