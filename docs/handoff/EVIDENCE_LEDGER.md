# Evidence ledger (observed 2026-12-21; not fresh test execution)
Code 968660d410117c4ea85c3036331f2e635cbd5f44; docs-only handoff b886a4b. Live Actions metadata was rechecked in expanded documentation pass. Below job states are exact observations, not diagnoses. No additional tests executed for this handoff. For root cause retrieve logs and XML by job links; do not infer cause from failing step title alone.

## [50728652802 — Candidate 5 deep fault bench and historical comparison](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652802)
Run list snapshot: completed / failure; subsequent job snapshot below.

| Job | ID | Observed status | Failed step(s) |
|---|---|---|---|
| numerical | [156537202838](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652802/job/156537202838) | success | — |
| disk-recovery | [156537203136](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652802/job/156537203136) | failure | Rerun disk recovery and independent dimension proofs |

## [50728652735 — IED 173-renewed.2 internal candidate](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652735)
Run list snapshot: completed / failure; subsequent job snapshot below.

| Job | ID | Observed status | Failed step(s) |
|---|---|---|---|
| audit | [156537202877](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652735/job/156537202877) | failure | Run both unchanged 172.69 fault suites; Require all original fault observations safe |
| build | [156537203081](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652735/job/156537203081) | success | — |

## [50728652757 — Renewed stability and 172.69 upgrade](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652757)
Run list snapshot: in_progress / pending; subsequent job snapshot below.

| Job | ID | Observed status | Failed step(s) |
|---|---|---|---|
| baseline | [156537202637](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652757/job/156537202637) | success | — |
| validation (RenewedSoakTest.longRun) | [156537202849](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652757/job/156537202849) | success | — |
| validation (RenewedSixTest) | [156537202857](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652757/job/156537202857) | success | — |
| validation (RenewedSoakTest.held500) | [156537202864](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652757/job/156537202864) | success | — |
| validation (CheckpointCrashTest) | [156537202926](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652757/job/156537202926) | success | — |
| validation (RenewedSoakTest.churn) | [156537202961](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652757/job/156537202961) | success | — |
| validation (current-contract) | [156537202983](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652757/job/156537202983) | failure | Run suite |
| chunks | [156537202994](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652757/job/156537202994) | success | — |
| validation (RenewedChaos1250Test) | [156537203045](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652757/job/156537203045) | success | — |
| restart (1) | [156538443422](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652757/job/156538443422) | success | — |
| restart (2) | [156538443438](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652757/job/156538443438) | in_progress | — |
| restart (5) | [156538443462](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652757/job/156538443462) | in_progress | — |
| restart (3) | [156538443467](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652757/job/156538443467) | in_progress | — |
| restart (4) | [156538443485](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652757/job/156538443485) | in_progress | — |

## [50728652746 — IED Renewed.2 1250 deterministic chaos bench](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652746)
Run list snapshot: completed / failure; subsequent job snapshot below.

| Job | ID | Observed status | Failed step(s) |
|---|---|---|---|
| chaos / machine | [156537203062](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652746/job/156537203062) | success | — |
| chaos / environment-proxy | [156537203229](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652746/job/156537203229) | success | — |
| chaos / migration-synthetic | [156537203256](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652746/job/156537203256) | success | — |
| chaos / performance | [156537203319](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652746/job/156537203319) | success | — |
| chaos / recovery | [156537203352](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652746/job/156537203352) | success | — |
| chaos / concurrency | [156537203355](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652746/job/156537203355) | failure | Run named fault cases; Summarize and verify case coverage |
| chaos / persistence | [156537203364](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652746/job/156537203364) | success | — |
| chaos / numeric | [156537203402](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652746/job/156537203402) | success | — |
| chaos / dimension-proxy | [156537203406](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652746/job/156537203406) | failure | Run named fault cases; Summarize and verify case coverage |
| chaos / integration-proxy | [156537203432](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652746/job/156537203432) | success | — |
| chaos / residency-proxy | [156537203473](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652746/job/156537203473) | success | — |
| chaos / topology | [156537203513](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652746/job/156537203513) | success | — |

## [50728652767 — Candidate 5 real Forge corrupt save and double restart](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652767)
Run list snapshot: completed / success; subsequent job snapshot below.

| Job | ID | Observed status | Failed step(s) |
|---|---|---|---|
| actual-world (mixed) | [156537202744](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652767/job/156537202744) | success | — |
| actual-world (dcdc) | [156537203036](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652767/job/156537203036) | success | — |
| actual-world (admission) | [156537203056](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652767/job/156537203056) | success | — |
| actual-world (unknown) | [156537203065](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652767/job/156537203065) | success | — |
| actual-world (numerical) | [156537203095](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652767/job/156537203095) | success | — |

## [50728652764 — Renewed.2 independent recovery and real Forge audit](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652764)
Run list snapshot: completed / failure; subsequent job snapshot below.

| Job | ID | Observed status | Failed step(s) |
|---|---|---|---|
| recovered-dimensions | [156537202882](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652764/job/156537202882) | success | — |
| regression | [156537203160](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652764/job/156537203160) | failure | Existing native authority and grid tests |
| disposable-server (fresh) | [156537203224](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652764/job/156537203224) | failure | Exercise fresh native dimension lifecycle with Power Grid installed |
| disposable-server (migration) | [156537203254](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652764/job/156537203254) | failure | Launch real Forge dedicated server and exercise actual takeover |
| injected-recovery | [156537203258](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652764/job/156537203258) | failure | Inject eight new recovery-specific faults; Print results and enforce full coverage |

## Artifact list for 50728652735 (verified not expired at inspection)
- [Renewed-fault-evidence-50728652735](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652735/artifacts/17407756590), ID 17407756590, 13231 bytes (ZIP artifact), expires 2027-03-21T04:31:14Z.
- [DC-DC-rescue-test-evidence-50728652735](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652735/artifacts/17406699071), ID 17406699071, 11596 bytes (ZIP artifact), expires 2027-03-21T04:31:14Z.
- [IED-173-renewed.2-INTERNAL-CANDIDATE-50728652735](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50728652735/artifacts/17406474616), ID 17406474616, 14826878 bytes (ZIP artifact), expires 2027-03-21T04:31:14Z.
Package is internal candidate, not certified stable. This pass did not download or hash the archive; build verify logs contain archive hash. Real Forge five jobs pass (mixed, dcdc, admission, unknown, numerical); numerical deep job succeeds but disk comparison fails. Chaos old contract failures in concurrency and dimension-proxy; new/current contract job failed during stability. Multiple restart jobs were running; recheck. Do not claim full 1250 pass or full stability based on selected jobs. See TESTING_AND_BUILD.md for previous checkpoints and docs/project/TEST_HISTORY.md for older evidence. User reported working plant and successful emergency rescue, unverified against latest LinkTool3 GUI.