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

## Validation and construction notes — 172.29

The 172.25 CI run 49006512490 compiled, passed focused Leviathan tests, packaged the internal archive, and passed real Forge formation/obstruction checks in four orientations. Later 172.26 compilation failed on a Java forward reference; 172.28 corrects that reference. Latest verification is required before distribution.

Construction: reserve a 43 x 11 x 11 block volume plus access around it. The supervisor sits at local (0,1,5), longitudinal axis points in its facing direction. All listed markers must face the same direction. The two foundation rows run at local z=1 and 9, y=0. Place bearings at x=1,12,22,32,41, y=5,z=5. Rotor centers: x=7,17,27,37 at y=5,z=5. HP casing markers occupy x=3..10,y=5,z=3 and 7; LP casing markers occupy x=13..20,23..30,33..40,y=5,z=1 and 9. Steam inlet is (5,10,5); exhaust markers are (17,1,5),(27,1,5),(37,1,5); mechanical coupling is (42,5,5). Verify exact coordinates against LeviathanBlueprint and use the supervisor's assembly page for missing positions. Form only with empty collision cells. Use the assembly page to release the structure.

Integration: connect the HBM steam line to the upper face of the inlet and compatible exhaust lines beneath the outlet markers. Select an exhaust grade lower than the incoming grade. The nominal IF97 pressure labels are assigned gameplay values, not measured HBM pipe pressures. The HBM beta.2 Forge adapter handles pressure class zero and has a first-nonempty-fluid substitution behavior; admission exposes a virtual empty transfer slot to preserve actual incoming identity. Internal reservoir quantities appear in the console. Return-inlet mode, after closing admission, permits extracting unused steam of its original grade. Do not mix different grades. Connect native IED shafts/gearboxes or the existing Create mechanical adapter to the forward face of the rear coupling. The turbine outputs shaft energy, not electrical energy directly. Full live HBM/Create/induction generator chain testing has not yet been performed with the supplied beta.2 JAR. This is a limitation, not a passed test.

Controls: start with STOP, choose grade and setpoint, apply SPEED or MANUAL; monitor valve, RPM, available torque, delivered energy and exhaust capacity. Maintenance requires stopped rotor, closed valve and empty tanks. Cutaway selection on the shaft page is local and changes no physics. Service resets the explicitly virtual bearing wear estimate. All numerical profiles are game abstractions, not real turbine engineering specifications.

The graphical workflow runs a disposable actual Minecraft client, captures external/cutaway views and all seven read-only tab layouts, and checks that all four body renderers executed. Its screenshot existence checks do not constitute visual approval or operating-load validation. The exact HBM 0.3.0-beta.2 binary was inspected locally, not redistributed through GitHub. The release gates remain actual HBM/Create operation, visual inspection, load/performance evidence and a passing latest CI run.

## Single-block deployment and visual correction — 172.32

The 172.29 construction items were still placeholder vanilla cubes; its successful graphical fixture did not check the creative inventory or unformed parts. Those ten models have been replaced with original industrial geometries, twelve generated material textures and a distinct operator cabinet. The registered supervisor ID remains unchanged for existing worlds. Place it in creative mode with 43 x 11 x 11 clear space extending in the placement direction; deployment is automatic, or sneak-use to retry after removing an obstruction. Survival deployment requires the missing construction items in the player's main inventory and consumes them only after successful formation. Existing correct parts are reused. No terrain is replaced or chunks force-loaded. The HBM tab is ordered immediately after the laboratory tab.

The updated world fixture exercises automatic deployment from only the supervisor, obstruction rejection without residual markers, persistence and dismantling. The client fixture now checks the actual rebuilt creative tabs and non-placeholder baked models, and attempts a screenshot of the HBM creative inventory. An archive audit checks the delivered JAR for all ten models and their material textures. These are verification gates, not results until CI completes. Visual artistic approval and live HBM/Create load integration remain pending.

## 172.33: ground-level deployment

Newly placed supervisors select a separate, persisted ground layout at local (0,0,0). The foundation starts at the same Y as the cabinet; the older (0,1,5) arrangement remains available for existing structures. Tests cover nonoverlapping required/proxy cells in all orientations and the actual fixture deploys from the new origin. CI runs supersede older runs on the development branch to reduce concurrent dependency downloads. Earlier 172.31 CI failed on upstream Maven HTTP 429, not a diagnosed Java source error.

## 172.35 — operational, audiovisual and evidence refinement (not certified)

Baseline 172.34: foundation run 49013412574 and graphical run 49013412567 succeeded. Ten real client screenshots were visually inspected: creative tab, external, cutaway and seven read-only screens. The floor and notification cleanup are visible; operational data, close-up component detail and multi-angle artistic certification remain unproven.

Actual local verification against the packaged 172.34 JAR: all 27 compressed meshes decoded. Closed/cutaway quads respectively: LOD0 48,576/182,184; LOD1 23,904/74,228; LOD2 11,436/20,364. All four original OGG tracks decode with FFmpeg as 4-second mono 22,050 Hz Vorbis. A headless Java sweep against the packaged nominal steam profile completed 140,000 independent machine-ticks across one, two and four engines with varying loads and admissions, asserting mass and energy balance each tick; no assertion failed. This is not a multi-machine Minecraft render benchmark. Regression test added.

172.35 interpolates shared rotor motion, valve travel and maintenance lift; fades and smooths audio transitions; ties steam sound to actual equivalent mass throughput and mechanical layers to delivered shaft power; filters incompatible grades and enumerates the original inlet contents only in return mode. These changes require new CI validation. Frame interval percentiles are collected in the actual client. The extended fixture stages ten isolated models, captures front/rear views plus six machine details, and enforces evidence presence. Screenshots must be visually reviewed before certification.

The exact user-provided HBM beta.2 binary (SHA-256 3f0c77f4881ed842ad286b8ead890e908b98ea3d54d6d816c993192a48c47543) was re-inspected with javap. Its ForgeFluidHandlerAdapter transferFluid returns the unaccepted remainder, supports pressure class zero, and uses simulated drain for availability. The optional IED_LEVIATHAN_FIXTURE=4 in a disposable Forge world with that exact HBM and its Architectury dependency loaded invokes the real adapter reflectively on the formed IED ports, checks mixing rejection and original-grade return, applies a synthetic mechanical load to the real world operation and checks equivalent mass conservation and exhaust drain. It is not a live HBM duct-network/Create/induction chain test. No HBM binary or private download URL was committed. This fixture has not yet been executed with HBM loaded.

Release remains blocked until latest CI, actual loaded-HBM/duct and Create/IED generator integration, operational audiovisual observations, multi-machine client performance and expanded artistic evidence are verified. No definitive release JAR claimed.

## 172.37–172.38 performance checkpoint

172.37 (83bcd96): foundation 49028278661 and real graphical client 49028278619 succeeded; all four matched benchmark jobs 49028367422 succeeded. Median frame intervals in ms (closed / single LP / all): 0 machines 8.405 baseline; 1: 13.461 / 12.798 / 12.064; 2: 24.971 / 26.196 / 26.177; 4: 17.907 / 19.132 / 18.391. Runner variance is visible (two-machine job slower than four); these are software-rendered independent jobs, not hardware FPS guarantees. Packaged candidate artifact 16639579275 verified archive integrity and 45 mesh resources. Geometry count includes hidden cover/internal alternatives; no direct equivalence to per-frame draw count.

172.38 (3de421b): persistent client-local graphics selector in Shaft tab (JVM override for reproducibility), closed static batch merging, high-speed annular blade alternative at >=480 RPM with 360 RPM hysteresis (high-quality and maintenance retain detailed blades), tighter conservative section frustum bounds, visual state delta packets with 40-tick heartbeat, 96 MiB vertex-buffer budget retained. Physical solver and steam profile untouched. Foundation 49028950524, graphical 49028950562, extended 0/1/2/4/8/16 benchmark 49029007976 initiated; test branch synthetic 1500 RPM is visual only. No certification of those runs until complete. Chunk-baked static meshes, true instancing/Flywheel, occlusion beyond frustum, proxy ownership storage migration, long-duration hardware profiling and shader-pack compatibility remain unimplemented/unverified. Do not label as final certification or publish a final release on this basis.
