# Engine overhaul — execution checkpoint (not a release)
Base: 033ca4a6901ccb90ef8357840145ca8421c30f34 (fix-solver-recovery-17268).
Main remains 128.1. No existing branch will be changed.
Baseline Forge CI: run 49903948125 completed successfully (historical).
Local environment: Java 21 runtime, no javac, no Gradle; Eclipse ECJ 3.38.0 target 17 with exact solver-lab Maven dependency versions; ordinary standalone test source sets (not pinned upstream reference test source set). Baseline 52/52 passed.
Invariants: no residual tolerance relaxation, no additional physical commits, no registry or save schema changes, no release until acceptance gates pass.

## Executed results
- A (partial): isolated kernel counter instrumentation and reproducible synthetic linear MNA benchmark. No exact user-room/Forge fixture yet.
- B (partial): actual coefficient mutations invalidate LU; no-op direct stamps retain it; all publicly visible matrix output operations invalidate conservatively; dense external read is now a defensive snapshot (no in-tree callers). Periodic scaling checks exact matrix versions, then compares the full scaled buffer if a refresh is necessary. No tolerance change. Same nonzero pattern and exact floating-point coefficient equality required; no approximation of a stale factor.
- Candidate source snapshot: ordinary standalone tests 56/56, including 4 new tests for mutation, repeated RHS, scale refresh, singular rejection and matrix outputs. Existing full upstream parity suite and Forge integration not run in this environment.
- C–H: not completed. No adaptive/hybrid/parallel changes, no persistence changes, no converter changes. Do not label this branch finished or distribute a build.

### Kernel experiment
Three JVM processes per variant, each with 1,000 warm-up and 5,000 measured MNA solve calls per dimension (12, 100, 500, 1000). Same 60 Hz synthetic source and resistive chain; all samples validated against the native residual and source constraint. AMD EPYC 9V74 shared environment, Linux 6.18.64, OpenJDK 21.0.13.1, heap 256–512 MB (ECJ target 17). CPU is NOT the player's Ryzen 7 7700; no Forge tick, thermal, energy ledger or HBM results.
Baseline was instrumented with only the attached counter patch to count equivalent operations. Both variants run the same MatrixCacheBenchmark. Exact CSVs included.
All sizes: baseline 100 factorizations/5000 solve calls, branch 0/5000 after warm-up. Checksums agree to printed precision in all repetitions. Latency results mixed and noisy; the cost of the actual nonlinear user room is still unknown. No broad performance claim.

Reproduction: apply baseline-counter-only.patch to an unmodified 033ca4a checkout ONLY for comparison. Compile solver-lab main plus MatrixCacheBenchmark with the solver-lab dependency versions, JDK 17, and run the class with -Xms256m -Xmx512m on both versions. Local standalone test command used ECJ 3.38.0 `-17 -proc:none`, with solver-lab/src/main and solver-lab/src/test only, and JUnit ConsoleLauncher 1.10.3 `execute --scan-class-path --details=summary`. The referenceTest source set requires its separate pinned upstream and root project dependencies. No test was deleted or marked skipped.

## DoD status
| Gate | Status |
|---|---|
| Correct source and isolated branch | PASS |
| Unique production version | BLOCKED — no production candidate |
| Exact real room and measured full baseline | FAIL — only linear kernel |
| Factorization hot-path reduction | PARTIAL — periodic scaling measured; converter cost not measured |
| Full exact cache and residual coverage | PARTIAL — standalone tests passed, Forge/parity not run |
| Nonlinear solver / true adaptive interval / multirate / fast paths | FAIL — not implemented |
| Incremental topology / persistence / save-reload | FAIL — not implemented or validated |
| Local recovery / integration equipment families | FAIL — no new implementation or full regressions |
| Parallel island ownership and determinism | FAIL — not implemented |
| Scaling of actual full grid and 20 TPS | BLOCKED — no full integration benchmark |
| Full Forge/CI and packaged JAR | BLOCKED — no validated release; local Gradle and JDK17 runtime unavailable |

No production version change and no JAR have been made for this unfinished branch. Continue from this source checkpoint and the supplied contract, without shipping any intermediate releases.

## Continuation from 7777c93 — nonlinear kernel and sparse ordering (incomplete)
- C partial: bounded reversible-trial active set rescue (only after 3 ordinary native iterations; both tangent and chord evaluated using actual nonlinear residual, fallback restores the initial iterate). Explicit hook opt-in for inverter, bridge diode, magnetic core, laminated core loss, charger output and advanced converter controller. No physical history advanced by the new iteration API. Other hooks retain legacy path.
- B partial: sparse symmetric row/column permutation by stable degree/index for strongly nonuniform native MNA matrices (>=32, maximum degree >=16 and >=4x mean); actual LU still performs numeric pivoting. Permutation is fixed for compatible workspace, mapped RHS/solution each call, and reset on shape/backend change. Failed ordered factorization retries original ordering. No stale exact factor accepted. Low accumulated coefficient drift allows bounded iterative refinement with old factor ONLY as a direction; residual of current scaled A checked up to 2 corrections; original physical residual remains mandatory. Large changes use exact LU. No accuracy criterion changed.
- Standalone tests: 70 passed, 0 failed (52 original plus prior/new tests, plus actual battery, rectifier, inverter adapter tests). ECJ target17, Java21 runtime. New tests include asymmetric hub permutation, backend conversion and invalidation, accepted refinement versus exact refactor, singular fallback. Advanced controller/other root classes still require Forge compilation and regressions.
- Mixed branch fixture includes actual inverter, three transformer couplings, saturable core, diode bridge, capacitor, battery and armature stamps with deterministic source setpoints and changing load. It does not instantiate full converter or generator controls, mechanical integration, world persistence or player room. Prior high-capacitance/limited-current startup variant failed both baseline (sample 10) and initial active path (sample 11); keep as explicit stress option, not a passing fixture.
- One exploratory process: baseline p50 at rooms 1/4/16 = 23.646/175.045/5046.351 µs; ordered candidate 33.290/65.820/197.969 µs. Same load energy and battery commit counts. 16-room benefit targets LU fill-in shared hub; small case regressed in that run. Initial unconditional active and ungated refinement were measured slower and replaced; do not claim universal gain. Repeated process CSVs pending.
- Test-only workflow added for this branch: preserves baseline HBM and asset checks, runs Forge test and standalone lab, publishes no JAR.
- D–H not complete. Exact game room, four generation units, adaptive step/ledger, persistence, deterministic isolation/parallel and full game acceptance remain unmet.

## Repeated mixed-kernel results and detached checkpoint
Three independent JVMs per variant, 512 warm-up / 2048 measured samples per dimension, same hardware and instrumentation constraints as above. Six raw CSVs attached. Median of the three process-level percentiles (microseconds):

| Rooms | Base p50 | Candidate p50 | Base p95 | Candidate p95 | Base p99 | Candidate p99 |
|---:|---:|---:|---:|---:|---:|---:|
| 1 | 32.669 | 32.459 | 117.698 | 104.077 | 184.840 | 177.148 |
| 4 | 166.692 | 58.078 | 368.357 | 190.408 | 528.639 | 306.483 |
| 16 | 5070.986 | 184.529 | 10153.416 | 505.944 | 14529.745 | 924.938 |

Printed load-energy sums equal baseline for all sizes (135.119372624, 540.477490495, 2161.90996198), battery commits 2560/10240/40960. These are aggregate fixture measurements, not an energy-conservation proof or Forge server performance. Stress fixture remains failing on both versions; no approval criteria relaxed. Counter aggregation now retains work across MNA reallocations and rejected attempts, and tick workload exports solves, factors, hits, residuals, rescues, refinements. Removed per-microstep Date allocation from performance counter.

Persistence partial: detach typed cable state, copied device NBT, diagnostics and projections into an immutable checkpoint frame; materialize existing save schema on actual save/recovery rather than serializing the entire root each settled tick. Initial/load fallback still supports serialized tag. This is not true per-device dirty incremental persistence; device NBT capture and list allocations remain. Added Forge-level detached projection/failure recovery regression; not locally run. Standalone source tests after changes: 70/70. No proof yet for save/reload, unloaded chunks or server-thread latency.

Environment impediments: installed Java 21 runtime only, no javac or Gradle; local ECJ target17 suffices for isolated compilation, not root ForgeGradle/games. Direct Gradle distribution download redirected to unreachable GitHub; Oracle JDK17 download HTTP 403; alternate guessed Temurin asset unavailable. Test-only branch workflow committed at fd51b373; querying push workflow runs returned empty, so no observed Forge result, not a passing CI run.

Next executable acceptance work: run test-only workflow in a Forge-capable runner, validate detached frame regression and full existing root suite; reproduce exact contract room including actual controls and dynamic loads with baseline and new tick counters, resolve high-capacitance startup failure, then implement remaining adaptive integration, per-device dirtiness, incremental topology and deterministic parallel islands using the original conservation/error gates. Do not generate a release until every original gate passes.

### Allocation and CPU profile follow-up
Same fixture and processes (one additional process per variant), JVM ThreadMXBean thread-allocated bytes and current-thread CPU time per sample, measured across entire warm benchmark sample loop (not Forge or GC pause totals). Raw `*-mixed-alloc.csv` added.
| Rooms | Base bytes/sample | Candidate bytes/sample | Base CPU µs/sample | Candidate CPU µs/sample |
|---:|---:|---:|---:|---:|
| 1 | 5330 | 5237 | 39.909 | 45.173 |
| 4 | 17078 | 18153 | 204.589 | 74.134 |
| 16 | 103479 | 104764 | 5657.974 | 216.233 |

Computational cost improvement in large fixture is not an allocation reduction. Smaller fixture CPU regressed in this repetition. Added reuse of bounded native voltage sweep buffers across ticks with unchanged monitor set, and reuse for overlapping terminals when set changes. Count reset prevents stale sample reuse; regression covers unavailable terminals, rejected samples, changed monitor set and clear. This addresses an identifiable runtime allocation, not yet measured as a Forge CPU/GC win.

CI availability update: test-only workflow run 49921686941 for 682f4e6bdf5cc42104996bff8de405a1a44071ab is executing; HBM ABI and asset checks passed; root Gradle test in progress when queried. No release artifacts.

### Targeted allocation profile and correction
JFR profile of 16-room fixture (`-XX:StartFlightRecording=filename=mixed-candidate.jfr,settings=profile,dumponexit=true`), weighted sampled allocation stack sites in mixed-allocation-jfr-sampled.txt (not exact totals). Dominant sampled objects: JavaMNA residual callback, PowerDiode tangent, CoreMagnetics companion, ElectricalNetwork conductance callback. Reused instance-owned callbacks and branch-owned magnetic companion workspace; cached the two immutable diode segment tangents and removed transient tangent allocation from direct current evaluation. No change in equations/thresholds/physical commit. Added exact tangent/current comparison and invalid-input/companion workspace regression. Isolated 83/83 including magnetic/rectifier reference unit tests; not an upstream pinned parity or Forge result.

Measured subsequent candidate process in candidate-mixed-alloc-optimized.csv: allocated bytes/sample 1636/4416/52847 at 1/4/16 rooms, against baseline 5330/17078/103479. CPU time/sample 42.785/83.960/246.808 µs, not a universal latency improvement relative to the previous candidate; p99 in larger case fluctuated. Printed load energy and battery commits unchanged. No full-world allocation profile.

CI 49921686941: root Forge Gradle test step succeeded; later independent lab step was cancelled on superseding branch commit, so entire workflow is not green. Run 49922243973 for 45617c3001ef86690dbec01a4133807a2ac5120e was at root Gradle test on last query. These are test-only runs, no production build. Exact contract world, adaptive time, topology and concurrency acceptance still open.

### Independent kernel concurrency and full native room fixture
Static PerformanceCounter diagnostic no longer shares a single start timestamp across threads; each thread has an owned start buffer and the aggregate is synchronized. Registry uses a concurrent snapshot list. This is a thread-safety prerequisite, not a runtime solver worker pool. The new independent mixed-kernel test compares serial and four workers, 1/2/3/4 rooms each, deterministic energy within 1e-8 relative and exact battery commit counts; all 84 isolated tests passed. This does not prove Forge task ownership, field/shaft coupling or deterministic full-world commit.

Added NativeBatteryRoomFixtureTest with actual native battery, legacy LV three-phase inverter controller, three modular supervisors, industrial MV passive bridge, variable resistive load and reload. It is a synthetic room, not actual player world; smoke timings after 40 ticks are not acceptance benchmark. Requires Forge runner; first execution pending. Root Gradle regression succeeded again on 68969c78 (run 49922744955); independent lab still in progress at latest query. No production JAR.

CI run 49922744955 completed SUCCESS (root Gradle and independent solver lab); applies to 68969c78, not to subsequent concurrency/room changes.

### Additional rejected and accepted optimizations
Tested native primitive state lookup in place of boxed lookup, together with the thread-safe counters. No clear allocation improvement over prior profile (52973 bytes/sample at 16 rooms); reverted the duplicate lookup implementation, retained raw rejected-experiment CSV. Also tried fixed L2 merit rather than fixed L-infinity during active-set rescue: stress still fails at sample 10 (raw residual 0.015434405517363551); reverted, no tolerance modification. In actual advanced converter hot path removed the transient singleton output-port array and repeated AC phase index lookup via Arrays.asList; exact same phase order and ledger equations. Requires root Forge CI.

### CI and smoke fixture correction
Run 49923348928 for b415246e completed SUCCESS (both Gradle suites, one room regression test, no failures). However its smoke assertion only checked positive load energy. Log: p50 3.721873 ms, p95 3.871611 ms, max 3.905795 ms, load 1.48728219904e-24 J; this is numerical leakage, NOT a valid active-room benchmark or proof of energy transfer. One 12 V battery for only 4 simulated seconds does not adequately exercise the normal finite DC-link precharge. Revised fixture uses four batteries in series, 160 warm-up and 80 measured ticks, load change, and >0.1 J minimum actual load work. This is a correction of the fixture and strengthens its test, not a relaxation of numerical acceptance. Must rerun and inspect real energy; latest source still unvalidated.

Added same-runner baseline worktree execution of the exact room fixture at 033ca4a, including generated assets and raw test XML result printed into CI log; baseline or candidate failure remains visible. This is smoke evidence, not full macrobenchmark.
