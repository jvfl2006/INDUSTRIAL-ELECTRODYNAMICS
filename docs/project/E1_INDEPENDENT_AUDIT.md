# Batch E1 independent runtime audit

Baseline: 0c6837e7efb76dcf2658e37e4c62167c893729d8 (D accepted).
This isolated branch is intentionally not a release. D and original branches are untouched.
The opt-in build removes PG from the development runtime, uses PG only as a transitional compiler/test oracle, packages the pinned EJML 0.44.0 libraries, and strips PG dependency metadata and legacy mixins from generated audit resources only. The existing disposable native fresh/restart fixtures assert PG is absent from the Forge mod list. The static gate lists remaining bytecode and data dependencies and fails until they are gone. No JAR is published by this workflow.
Remaining gates: resolve linkage and source/data references, remove compile/test PG dependency or isolate comparative tests, validate packaged reobfuscated artifact in actual Forge without PG, normal-world native activation (including integrated server), all existing test identities, client interaction and visual parity. Do not use this audit branch in user worlds.

## E1 follow-up
Initial audit 47603953737 failed at jarJar resolving EJML metadata from the unrelated Maven mirror (HTTP 502); no no-PG boot was executed. Resolve EJML exclusively via Maven Central, pin exact dependencies and separate test/package stages. Move six PG-linked auto-event subscribers into the conditional legacy registration bridge; split neutral DM300 item/network/renderer and event path from PG implementation, retain original callbacks when PG is installed. Not yet compiled or validated. Further direct references, resources, production activation and packaged client/server remain open.

## JarJar metadata correction
Audit 47604184866 completed compile and regression successfully, but JarJar rejected the bare version specification 0.44.0 before task execution. Restore the Maven-compatible range [0.44.0,0.44.1), retain the exact artifact pin 0.44.0 and the exclusive Maven Central resolution for org.ejml. Pending packaging and runtime validation; no independent release or no-PG boot certified.

## E1 linkage pass
Audit 47604483253 compiled, tested, packaged EJML and passed runtime classpath scan. Startup failed at LargeEquipmentAssembly.layout during registry block-state cache bake (missing IElectric). Replace legacy concrete class tests with shared registered equipment identity, move legacy discharge search into a PG-only class, keep native discharge geometry and grounding neutral, and remove obsolete PG data from audit output. Pending CI; no claim of zero references or release readiness.

## E1 resource regression correction
Audit 47604884468 (geometry-only) reached the actual dedicated server Done marker and IED_NO_PG_RUNTIME_PASS; the native owner's first validation then quarantined on unresolved IElectric. Audit 47604914572 compiled, ran 397 tests, 396 passed; CableResourceTest failed because the historical PG JSON was removed from main output. Copy the original source wire JSON into test-only resources for comparative verification, leaving the original assertions unchanged and preserving the strict packaged no-PG gate. Emit complete stack traces when native authority fails closed. Current combined candidate has not yet booted; no independent release.

## E1 footprint and texture pass
Audit 47605250063 passed compile, all regression tests and EJML packaging. Static findings fell from 157 to 143. Dedicated Forge boot confirmed PG absent; the detailed native tick stack identified PersistentGridFootprint.of during device admission (legacy ConverterBlock class load). Replace both converter type checks with registered identity and native section geometry. Vendor the three byte-identical wire textures from pinned Apache-2.0 upstream PowerGrid commit d681ac986adb92553ed4177c57e2e02bedb01672; preserve packaged upstream LICENSE/NOTICE and record blob provenance. Native texture IDs now use IED namespace. Client appearance and next server run remain unverified.
- src/main/resources/assets/industrialelectrodynamics/textures/special/copper_wire.png: upstream blob b52bf1e25b05e98322ac25669cb0a15524ead920
- src/main/resources/assets/industrialelectrodynamics/textures/special/insulated_wire.png: upstream blob 5dc15962bfc32e6f0bcb9cf613b8b509bfc57aa1
- src/main/resources/assets/industrialelectrodynamics/textures/special/iron_wire.png: upstream blob 9203d89da8feed005cd67a66a5889673cff31f53

## E1 development runtime correction
Audit 47605505179 passed compile and regression, packaged EJML, booted Forge with PG absent and passed the previous footprint linkage point. Native authority quarantined on missing org/ejml/data/DMatrixD1 in development runtime. ForgeGradle 6 documentation https://docs.minecraftforge.net/en/fg-6.x/dependencies/ requires minecraftLibrary for non-Minecraft dependencies to be visible in dev launches. Retain JarJar exact pin and Maven Central; replace runtimeOnly with minecraftLibrary. Electrical API and diagnostic command dispatch were also moved to a neutral native facade with optional legacy adapter in preceding commit. Both changes pending CI. Packaged production runtime remains a separate acceptance gate.

## E1 systematic linkage audit
Audit 47605761264 compiled and ran regression, packaged EJML and booted Forge with PG absent. Solver convergence messages appeared in-game; the fixture then stopped on IndustrialPartBlock.magnetic -> legacy LinkedCoilBlock -> missing IElectric. Switch magnetic classification to the original registered coil identities. Isolate legacy panel dispatch and cable renderer registration in separate compatibility classes; expose DM300 subscriber class publicly. Add constant-pool dependency graph reporting in CI, including direct references, shortest transitive paths, and boundary callers. The graph is conservative and does not prove conditional code executes; it supplements, not replaces, the zero-blocker release prerequisite and functional tests. Pending validation.
