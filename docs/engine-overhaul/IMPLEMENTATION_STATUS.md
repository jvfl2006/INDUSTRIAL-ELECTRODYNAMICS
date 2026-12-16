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
