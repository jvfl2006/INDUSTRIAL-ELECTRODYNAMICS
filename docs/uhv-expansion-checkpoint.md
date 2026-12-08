# UHV expansion — development checkpoint

Branch: `wip-ac-generation-conversion`.

Scope: Minecraft gameplay only. Virtual device classes, geometry, simulated energy
and thermal accounting are not real equipment specifications.

## Verified baseline and new implementation

- Native solver rejects nonfinite results; invalid islands are suspended and rolled
  back without stopping independent islands. Suspension/recovery survives saves.
- Modular supervisor retains winding preferences and independent settings. Reinforced
  structures, virtual heat ledger, functional attached thermal services and a dedicated
  monumental console are implemented. Architectural facades remain decorative.
- Six extended laboratory converter variants reuse bounded game energy budgets.
  Stop commands are independent of draft setpoints. Ordinary inverter transfer,
  loss accounting, stop and reload regressions pass.
- Native distribution terminals and junctions, two read-only operations consoles
  and an adjacent station alarm beacon are functional. The beacon outputs Minecraft
  redstone status, distinguishes absent/partial observations and does not control
  the underlying electrical simulation.
- Operations discovery is bounded to loaded chunks; stale readings are visibly
  invalidated. Meter observations are grouped by island once per game tick.
- Quality recorder has bounded historical measurement windows, events and waveform
  display; historical readings are not presented as current live observations.
- Direct blockstate variants replaced expensive multipart model dispatch without
  changing existing world identities. Dedicated Forge graphical smoke passed.
- Converter screens and catalog are bilingual; clipped UI labels have tooltips.

## Validation evidence

- Full native validation, candidate packaging and same-world restart passed at
  `02e0493`: https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48090410987
- Ordinary simulated generator/converter/supervisor/distribution/load/recorder
  chain passed its integrated graph regression, including recorded energy,
  historical measurement persistence and stop after restore. Mechanical input in
  this test is sampled by the fixture, not an actual Create shaft assembly.
- Actual Forge world formed and dismantled a 300-cell unpowered monumental
  supervisor. A separate remote supervisor survived chunk unload/reload with its
  original device identity and was dismantled after reattachment.
- Forge ran with Create 6.0.8 loaded and Power Grid absent. This verifies startup
  and tested native behavior, not every possible Create integration.
- Measured native authority workload (run 48090410987): 300 unpowered cells,
  12 devices, 10 islands, 20 measured ticks; p95 authority 25.607 ms, validation
  7.634 ms, solver 10.039 ms. Earlier run 48088706329 measured 31.381 ms authority.
  These are CI-runner measurements of a defined subsystem, not proof of full-world
  20 TPS under arbitrary load.
- The 64 independent circuit regression and solver workload passed.
- Actual client graphical run 48083560318 produced 20 distinct screenshots:
  ten supervisor tabs, seven extended converter tabs, two operations panels and
  cable rendering. Screenshots were visually reviewed. Subsequent UI fixes passed
  graphical run 48088285091.
- Two intermediate test failures (alarm classifier class initialization, missing
  quality-recorder native panel dispatch) were corrected and revalidated.

## Current source changes

- `5aacd22`: native validation and graphical gate both passed, including all three
  quality recorder tabs (run 48090543424). The three captures from run 48090410653
  were visually reviewed; the graph, events and historical windows were legible.
- `b0f0af5`: actual placed recorder measured an ordinary game circuit and retained
  historical windows with the same identity after restarting the Forge world.
  Full native validation and packaging passed in run 48091213877.
- Latest verified functional candidate: `b0f0af5`, artifact 16181439010.
  https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48091213877
- The latest 300-cell unpowered workload measured p95 authority 39.257 ms,
  validation 12.041 ms and solver 18.635 ms (20 samples); runner timings vary.
- Candidate JARs are published only by successful native validation runs. A
  successful intermediate package does not constitute completion of the expansion.

## Acceptance gates

| Lot | Evidence | Still outstanding |
| --- | --- | --- |
| A | Isolation, rollback, finite-value validation, persistent recovery, defined workloads | Complete requested numerical/energy audit and broader full-world performance testing |
| B | Reinforced modular structure, functional virtual services, 300-cell formation, actual chunk lifecycle | Distinct remaining colossal equipment families and energized gameplay validation across requested ranges |
| C | Six lab converter variants, ordinary integrated game-graph chain | Complete remaining families, real Create-driven chain including all requested stages, full virtual range validation |
| D | Distribution parts, read-only operations consoles, redstone alarm and quality recorder | Remaining infrastructure families and requested operating-envelope acceptance |
| E | Dedicated models, bilingual catalog and real client screenshots | Remaining equipment assets and comprehensive orientation/lighting/manual review |
| F | Native compilation, regression suite, packaged resource checks and restart without Power Grid | All remaining A–E requirements and final manual release acceptance |

The extreme experimental source/recorder numerical range is not an operational
rating for every device. Do not label this branch as a complete A–F release until
the outstanding gates have actually been met.
