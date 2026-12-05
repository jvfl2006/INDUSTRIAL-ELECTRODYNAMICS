# IED 129.7 — isolated Java MNA laboratory

This is a **non-playable standalone Java library**, not a Minecraft mod and not a replacement for the 129.6 JAR. The game remains on the original Power Grid backend. This branch intentionally does not modify any game production source, resource, dependency, saved format, or existing equipment.

## Exact origin and scope

Upstream Power Grid v0.6.2, commit d681ac986adb92553ed4177c57e2e02bedb01672, Apache-2.0. Original copyright headers, LICENSE, NOTICE and per-file Git blob hashes retained. EJML 0.44.0 is the upstream version. Six upstream files are copied; the only modifications are package relocation, logger/config host boundary, and replacing ElectricalNetwork accesses with MnaHost calls. The LU and dense/sparse matrix logic, residual computation, scaling, Newton iteration, search and precision constants are preserved. The engine's own code is independent of Minecraft, Forge, Create and Power Grid. It still needs a host to assemble and stamp matrices, dispatch component callbacks and manage state.

Power Grid also supports a separate native backend. This experiment extracts JavaMNA only; it does not establish numerical or performance parity with NativeMNA, and must not silently replace a live backend. The actual runtime backend and configuration must be confirmed before migration.

## Tests

- gradle -p solver-lab clean test jar: standalone numerical circuit tests with no game dependency.
- gradle --init-script solver-lab/reference.init.gradle test --tests '*PinnedJavaMnaParityTest': identical stamped systems through the extracted Java engine and the JavaMNA class in the same binary dependency used by IED 129.6. Compare IEEE-754 double bit patterns and convergence flags at every step; exercise dense and sparse matrices, AC/DC excitation, nonlinear residual callback, warm-up, and matrix rebuild. This is not a full circuit/solver-network lifecycle test.
- verify_upstream.py checks exact pinned original source and applies only approved textual substitutions. CI separately ensures game source and dependency files are identical to 129.6.

## Next boundary

Extract ElectricalNetwork scheduling and native node/coupling/branch contracts; migrate host callbacks and state indexing, then compare complete device circuits against the 129.3 baseline. Do not change production solver selection or remove Power Grid until that is accepted. Build a permanent IED-owned topology/cable layer later. Preserve optional compatibility with existing PG networks separately.
