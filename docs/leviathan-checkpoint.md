# Project Leviathan LVT-1700 — foundation checkpoint

Development only. Not a playable machine or a release candidate.

Base: urban 172.24 (71900df) plus thermal ledger changes from 172.18
(910c12f). The latter's AC validation succeeded but its Lot B gameplay
validation failed; it is not fully validated. Keep the original branches intact.

The supplied HBM Modernized 0.3.0-beta.2 JAR was inspected with javap.
Its ForgeFluidHandlerAdapter exposes getDemand, transferFluid, getFluidAvailable,
useUpFluid and pressure-range methods; its native turbine implements the
standard sender and receiver interfaces. FT_Coolable exposes coolsTo,
amountReq, amountProduced and heatEnergy. These are integration candidates,
not evidence that in-game interoperability works.

This checkpoint adds discrete equivalent-mass batch accounting (including
normal -> spent at 100:1), a conservative externally supplied enthalpy budget,
bounded rotor energy bookkeeping, and the shared 43 x 11 x 11 geometry anchors.
No calibrated IF97 profile, runtime steam tank, HBM capability adapter, actual
shaft endpoint, governor, multiblock formation, model, screen, audio or creative
tab is implemented here. No production registry changes. No JAR is advertised.

Next: verify actual fluid identifiers and all trait values at runtime; define
and validate a thermodynamic boundary profile; implement transactions,
bidirectional mechanical load feedback and persistence; construct the four-body
machine and validate the full visual and gameplay requirements from the user
specification. Rotor work inputs must be bounded by a real simulated torque
characteristic and time step before world integration. Geometry anchors are
artistic references, not manufacturing dimensions.

The development CI tests only the dependency-free foundation and is not
a substitute for Forge/Create/HBM and graphical validation.

## Second checkpoint

First CI (49002035285): compileJava completed, generateArcAudio failed because ffmpeg was missing. Install the same audio dependency as the urban CI. Adds a pure Java transactional inlet/exhaust reservoir, snapshot validation, simulated fill/drain, and one-use stale-plan rejection. No Forge/HBM world connection yet. New tests verify capacity, revision invalidation and restoration.

## Geometry study

Adds deterministic original OBJ/MTL generation for a four-body closed and inspection study. Groups include shaft, five bearing pedestals, casings, split flanges, fasteners, rotors and partial stationary rings. It is an initial visual study, not a final model: valves, steam manifolds, full stators, true open exhaust geometry, materials/UVs, runtime animations, collision, LOD, renderer and in-game visual review remain outstanding. CI checks finite coordinates and envelope; these are not visual approval. No player-facing release.

## Integrated headless prototype checkpoint

Nine new implementation commits add explicit grade profiles, fractional admission, bounded governor, profile-bound steam transactions, compensated energy ledger, headless simulation loop, sided Forge IFluidHandler adapter, sparse oriented structure blueprint, and bounded telemetry/phase. This tenth commit adds regression tests for their interaction. Synthetic profiles in tests are not IF97 calibration. The adapter is not registered on an in-world block and its registry identifiers and tag compatibility have not been verified in HBM. No formed collision structure, world tick integration, Create load coupling, GUI, animations, final mesh or release JAR is claimed. Test results are pending CI. No published build version is reused because no new mod JAR is released by this foundation workflow.

## Construction frame registration

Previous headless CI 49003466243 succeeded. This checkpoint registers ten real construction blocks in the dedicated HBM tab, adds bilingual catalog entries, recoverable item drops, persistent UUID ownership and four-direction validation. Shift-use the empty-handed supervisor to claim or release a complete frame. Models in this checkpoint are explicitly construction markers, not the final turbine. Operational fluid, mechanical and client rendering integration are not enabled. No release JAR is published.

## Integrated implementation checkpoint — 172.25

The original foundation entries above are historical. The current branch now has the registered HBM tab, physical four-orientation structure and collision ownership, versioned steam/energy persistence, server operation, sided fluid capabilities, native mechanical coupling, IF97-based nominal game profile, segmented runtime mesh and texture generator, seven-tab controls, local cutaway, interlocked maintenance and original soundscape. Ten survival recipes and unresolved-part coordinates are included. The dedicated CI world fixture checks formation, obstruction rejection, reload and dismantling with HBM absent. It does not prove HBM native pipe compatibility, loaded Create network behavior, visual quality, or every requested operating regime. The 172.25 package is an internal experimental candidate only; release remains gated on actual HBM/Create integration and visual approval.
