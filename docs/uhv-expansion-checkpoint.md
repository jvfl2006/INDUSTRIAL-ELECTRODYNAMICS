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

## Continuation — operations UX and asset acceptance (2026-12-08)

- Retried baseline run 48092196780 after Maven Central returned HTTP 429; workflow
  reported success and published candidate artifact 16184427028. This is the
  previously validated source baseline, not the new operations filter candidate.
- `1c89490`: extended asset gate covers every declared direction, all four
  beacon modes, 17 distinct expansion block models, inventory parents, packaged
  textures, bilingual strings, recipes and loot-table presence. Static preflight
  passed on the subsequent native run. Packaged checks on the latest source
  still require confirmation.
- `949fdfd`, `abd42e3`: complete localized console row hover details (name,
  position, status); corrected intermediate Java type error in the translation
  helper. Do not interpret earlier failed runs as a solver regression.
- `82169e4`, `089bb88`, `8ed4a0d`: both read-only operations consoles now
  offer All / Warnings / Faults filters, localized in English and Portuguese.
  Filtering only affects the already observed bounded snapshot; server discovery,
  alarm output, electrical state and coverage totals are unchanged. Empty
  filtered results are distinguished from an empty observation; pagination is
  reset on filter changes and clamped on refresh.
- `c340536`, `28a52f6`, `ab0bcb0`: real Forge graphical fixture cycles all
  three modes in both console screens, asserts row counts, button labels and
  pagination, and requires four new filter screenshots in CI.
- Latest source validation:
  https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48096863841
- Latest graphical validation:
  https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48096863805
- Both latest workflows were in progress at checkpoint time. No new candidate
  JAR or graphical approval is claimed for these source changes.

Next: inspect both latest workflows and fix any reported regression, then
continue the outstanding A–F gates. Prefer a complete checked-out worktree
for cross-file implementations and full-world tests. No lot is closed by
the operations UX and asset audit alone.

## Continuation — service access and station event history (2026-12-08)

- Repeated both previous pipelines after Maven HTTP 429 and Minecraft asset
  download failures. Native run 48096863841 and graphical run 48096863805
  completed successfully at `ab0bcb0`.
- `7291535`, `e17fb9b`: two new craftable traversal blocks: industrial access
  ladder (vanilla climbable tag) and guarded catwalk. Four orientations,
  authored collision/model geometry, no electrical nodes or tick work.
- `98ae6c7`: station event logger observes only a neighboring Minecraft alarm
  beacon. Bounded 16-event transition history, deduplication, absent/unloaded
  distinction, persistent block entity, read-only empty-hand / sneak interaction.
  No native electrical device, output control or chunk tickets.
- `503461c`: extended independent creative inventory expectations and added
  family/order assertions. Corrected previous hardcoded inventory failures.
- Native run 48100173754 at `503461c` succeeded. Static and packaged contracts
  cover 20 block models, 17 expansion IDs, 271 bilingual catalog items.
  Forge logs confirm access block orientation/collision/climb tag checks,
  event history bounds and transitions, and persistence through actual restart.
  No player climbing movement test or full-world performance guarantee is claimed.
- Latest native-validated candidate: `503461c`, artifact 16184604260:
  https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48100173754
- `f434161`: actual client test scene for access models. Graphical job
  48099545435 reported success; screenshots still require manual visual review.
- `a5b1a58`: added real Create motor/shaft/IED adapter/native shaft fixture,
  including source removal. Run 48100580850 pending; this is not a complete
  mechanical-to-electrical generation chain test.
- `f7df929`: expanded graphical scene with station event recorder and actual
  client interaction; latest native run 48100859079 and graphical run
  48100858975 were in progress at checkpoint time.
- New access parts fulfill a subset of B/E structural/gameplay requirements;
  station logger fulfills a subset of D/E instrumentation requirements. Do not
  mark B, C, D or E complete. Remaining equipment families and acceptance
  gates below remain open.

Next: check latest native/graphical runs, fix failures and continue missing
gameplay equipment families; do not substitute more interface polish for
completion. The source of truth remains the original A–F specification.

## Continuation — experimental assembly and converter automation (2026-12-08)

- Previous runs 48100859079 (native), 48100858975 (graphical) and
  48100580850 (actual Create shaft) all completed successfully. Previous fully
  validated candidate was `f7df929`, artifact 16186785780.
- `8ee6ffc`: experimental multi-winding supervisor with distinct Minecraft
  assembly admission (32+ cells and two groups of each winding type), its
  own model/collision, localization, recipe and catalog entry. Uses the same
  native supervisor simulation, not a new physical rating or electrical
  capacity. Existing supervisor admission is unchanged.
- Native runs 48114888244 and 48115077351 approved the new unpowered
  experimental world structure, including short-loop rejection, four-group
  formation, footprint verification and dismantle. Restart of the ordinary
  fixture passed; the new experimental assembly itself was dismantled before
  restart, so its individual restart acceptance remains open.
- `131ca91`: actual graphical fixture for the experimental supervisor
  requires a four-group panel payload, baked model and ten screenshots.
  Graphical run 48115077536 was still running at this checkpoint.
- `84bc32d`: craftable converter pause module; local Minecraft redstone
  requests STOP on the adjacent advanced converter using the existing native
  control path. No automatic start/reset, no electrical graph device, no
  claim of real equipment protection. Native validation 48115425983 passed,
  including real placed redstone stop and no restart when the signal is
  removed. The catalog now has 273 bilingual items and the expansion asset
  gate covers 22 models / 19 IDs.
- Latest approved candidate at checkpoint: `84bc32d`, artifact 16192873221:
  https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48115425983
  The defined 300-cell idle workload reported authority p95 18.960 ms
  (20 samples); not a full-world performance claim.
- `474b9d2`: adds an ordinary Minecraft game-chain fixture using actual
  Create rotation, placed native generator, converter, compact transformer,
  distribution, load and recorder. No synthetic mechanical sample injection.
  The new gate requires observed delivery, energy ledger, history and
  topology cleanup. Run 48116125459 is pending; no integrated chain approval
  is claimed until the real-world-in-game test passes.

Next: inspect 48116125459 and 48115077536, diagnose failures if present, and
complete remaining distinct equipment families and acceptance gates.
The experimental supervisor is structural gameplay progression, not a
validated new electrical envelope. All six lots remain partial.

## Continuation — actual gameplay chain and phase observation (2026-12-08)

- Run 48116125459 failed the ordinary in-game Create chain because the observed
  commutator output polarity was negative at the converter input. Commit
  `e8994bf` corrects the disposable fixture wiring, asserts positive input
  before conversion, and requires meaningful delivered energy rather than
  floating-point noise. No production solver or mechanical sampling change.
- Native run 48120943135 at `e8994bf` passed the actual Create-driven chain,
  converter energy ledger, compact transformer, distribution, load, recorder,
  graph cleanup, and subsequent same-world restart. This closes the tested
  ordinary gameplay chain requirement, not every converter family or range.
  Approved candidate artifact 16195961684:
  https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48120943135
- Repeated graphical run 48115077536 after Forge early-window startup timeout.
  The retry passed the ten experimental supervisor panel screenshot gate.
  Manual visual review of these new captures remains open.
- `6453920`: retain an unpowered experimental four-group supervisor across
  the actual server restart. Run 48121116470 reached assembly formation but
  failed the topology expectation: linked winding sections are separate native
  devices. `1d39372` corrects the expected fixture topology to include all four
  coil devices and requires membership and identity preservation. Do not claim
  individual experimental restart acceptance before the new CI succeeds.
- `761d138`: dedicated read-only three-phase observation panel, craftable,
  bilingual, with own model and matching collision geometry. It reads an
  adjacent supported loaded game's phase device and shows only finite observed
  RMS samples; missing/suspended observations are explicit. No new electrical
  graph component, persistent measurement cache or control operation. Unit and
  native world tests were added with catalog and resource checks.
- Intermediate run 48121772666 passed the phase observer native world marker,
  static/packaged resource checks and catalog (274 bilingual items, 23
  expansion block models). It failed later on the superseded experimental
  fixture device-count assertion. Run 48121933798 (`1d39372`) has passed the
  first world execution and was running its same-world restart at checkpoint.
- `82a7304`: dedicated read-only phase observer GUI with periodic snapshot
  refresh, expiration handling and a real graphical client screenshot gate.
  Latest native CI 48122316188; latest graphical CI 48122316155. Both were
  executing at checkpoint. The phase observer's earlier native world pass
  does not establish approval of the new GUI.
- Original specification consulted; no lot is fully closed. The ordinary
  Create gameplay chain and experimental graphical test have passed, while
  distinct remaining machine families, broader numeric acceptance, structural
  lifecycle verification and release gates remain open.

## Continuation — Lot A numerical audit and measured gameplay workload (2026-12-08)

- `52546a7`: checked matrix factorization rejects failed/nonfinite candidates;
  game solver restores the previous candidate on failure. Stable row norms
  avoid intermediate square overflow. Dense/sparse singular and mixed-scale
  fixtures pass. Independent native graph regression now covers 64 and 256
  ordinary virtual circuits with suspension, checkpoint and explicit recovery.
  Full native CI 48124945416 succeeded.
- `bd779d2`: ordinary AC/DC ledger audit uses 128 and 256 microsteps, checks
  source/load/series loss accounting and persistence. Real Forge fixture
  places, powers, observes and dismantles 32 ordinary game circuits (64 devices
  and 64 physical cables) while measuring 20 server event spans and authority
  samples. Full native CI 48125413119 succeeded, including restart.
- `b5cbecb`: sparse row norms visit only stored coefficients; matrix scaling
  refreshes after its configured reuse interval and full Jacobian rebuild.
  Arithmetic exceptions in island evaluation are transactionally isolated;
  structural/linkage failures still quarantine the authority. Both nonfinite
  residual and arithmetic-exception rollback tests verify independent circuit
  progress, checkpoint persistence and explicit recovery. Full native run
  48125785113 succeeded, including restart and candidate artifact 16197885772.
  https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48125785113
- Forge workload observations for the same 32-circuit fixture (20 samples):
  run 48125413119 p95 authority 11.713 ms / server event span 17.293 ms;
  run 48125785113 p95 authority 15.728 ms / server event span 20.712 ms.
  The latest 300-cell idle fixture measured authority p95 13.230 ms.
  These are defined CI runner observations, not arbitrary-world performance
  guarantees or real electrical equipment ratings.
- `518e252`: adds bounded, session-local numerical suspension diagnostics
  through the read-only native API and existing device command: reason, game
  tick, representative device identity, planned/attempted substeps, iterations,
  finite residual when available, bounded equipment locations and recovery
  strategy. Suspension persists; historical diagnostic details are explicitly
  unavailable after reload rather than fabricated. CI 48126799834 is pending.
- The earlier 19-point standalone voltage/energy sweep, virtual collector /
  supervisor reported-case graph regression, sequential meter regression,
  overheated collector trip/rearm tests, reactive companion timestep tests and
  structural quarantine/recovery path remain in the suite. This does not
  establish manual reproduction of the original player world or the root cause
  of its reported heating event.
- The solver core uses double state and matrix values, while legacy coupling
  coefficients and the network timestep calculation retain some float
  arithmetic. No arbitrary tolerance relaxation or protection-limit removal.
  Per-island required-substep selection is existing adaptive scheduling;
  general error-controlled retry/refinement is not claimed. Further complete
  precision-boundary/magnetic review and original-world manual reproduction
  remain open before declaring the original entire Lot A specification closed.

## Continuation — Lot A precision boundaries and virtual thermal evidence (2026-12-08)

- Numerical diagnostics commit `518e252` passed full native run 48126799834,
  including packaging, a real Forge world without Power Grid and restart.
- `b0b0a6e` migrates the native transformer coupling coefficient storage and
  construction interface to double, removes narrowing in both transformer
  and supervisor paths, and uses a double tick duration for the native graph.
  The standalone historical clock remains available for reference comparisons.
  Unit tests cover substep duration and coefficient representation.
  Full native run 48128020908 passed.
- `f8d015cb` adds persistent, read-only game thermal-trip evidence and guards
  nonfinite aggregate armature ledgers. A previously hot saved state preserves
  the recorded temperature and identifies its origin, without fabricating an
  unavailable prior sample. New solved thermal events record the game step
  duration, loss increment and temperatures before/after the event. No change
  to equipment limits, trip thresholds or thermal calibration.
  Full native run 48128225966 passed.
- `9a65da2` preserves double resistance through native source model, matrix
  adapter and checkpoints. Existing float views remain at the legacy rotor
  interface for compatibility. Added a magnetic history/loss rollback test
  and actual in-model game thermal-trip/reload test.
  Full native run 48128535989 passed, including world and restart, with
  candidate artifact 16197977804. The 32-circuit game fixture reported p95
  authority 25.544 ms and server event span 34.893 ms (20 samples).
- `49fc88e` removes residual coefficient narrowing in native construction,
  rejects explicitly corrupt saved magnetic history instead of silently
  replacing it with zero, and routes invalid solved reactive history through
  the island rollback path. Native run 48128981896 passed standalone and
  Forge unit regressions; packaging and world/restart remain pending at this
  checkpoint.
- Precision-boundary decision: native matrix values, stored histories, source
  settings and main coupling coefficients use double. Legacy commutator
  rotor interfaces retain float for existing mechanical compatibility;
  client waveform samples are compressed for presentation, not solver input;
  Minecraft's entity damage/rendering interfaces also use float.
  No claim of exhaustive precision changes in the optional comparative
  backend. No equipment ratings or protection envelopes were increased.
- Original incident: prior automated game graph reproductions and saved-hot
  state regression are present, including meter connection, overload lockout,
  explicit recovery, magnetic history persistence and independent-island
  progress. The actual player's original world and incident logs were not
  available for this session. The historic cause of its 1,900 C reading
  cannot be established from the recorded temperature alone. Keep this
  manual reproduction and root-cause acceptance explicit, not inferred
  from a successful CI test. General automatic error-controlled retries
  are not introduced; existing bounded per-device substep scheduling and
  explicit island recovery are retained.

## Continuation — Lot B industrial assembly families and diagnostics (2026-12-08)

- Lot A final native run 48128981896 completed successfully, including packaging,
  actual world and restart. Original incident/manual root-cause acceptance is
  still open.
- `eb9f96b`: distinct craftable industrial HV and EHV Minecraft supervisors
  with separate construction admission rules, authored models, collision,
  bilingual catalog, recipes and panel identification. Existing conventional,
  monumental and experimental controllers are retained. The new families share
  the existing native simulation: their construction progression is not an
  independently validated electrical rating.
- `4ac40ef`: mounted reinforcement ownership is directional. Unrelated packs
  do not invalidate or belong to a structure; competing claims are rejected.
  Resident chunks are cached within each synchronous discovery/verification
  pass, without force-loading or keeping stale cross-tick caches. Loaded
  structure checks remain per validation tick.
- `790d9ae`: corrected two test-fixture assumptions (queued placement and
  next-tick structural invalidation), added actual-client checks for the two
  industrial diagnostic panels. Full native run 48133475113 passed, including
  distinct industrial family formation/dismantle, chunk lifecycle and restart
  of the retained experimental four-group structure. Candidate artifact
  16201262401:
  https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48133475113
- `d2c70fe`: actual placed ordinary sandbox two-stage chain with the new
  families, native cables, source, load and recorder; tests measured delivery,
  bounded energy accounting and cleanup. CI 48133733081 pending final outcome.
- `dd7ff60`: bounded assembly issue reports with observed/required game
  construction counts, translated failure reasons, mounted pack coordinates
  and schematic overlay. Native 48134217449 and graphical 48134217415 pending
  final outcome. Earlier graphical run 48132589405 succeeded, but did not
  exercise the new industrial diagnostic screens.
- Remaining acceptance: general volumetric/branched cores beyond the existing
  loop with directional reinforcement, independently differentiated magnetic
  equipment simulation, complete requested virtual-range validation, separate
  new-family restart coverage and manual visual review. The ordinary game
  fixture is not an acceptance test for every voltage range. No real-world
  equipment ratings, protection thresholds or physical construction guidance
  are implied.

## Continuation — Lot B volumetric gameplay structures and independent acceptance (2026-12-08)

- The ordinary two-stage industrial game chain passed in native runs
  48133733081, 48134217449, 48135343072, 48135793970 and 48136043755.
  Those full runs did not pass all downstream regression gates.
- `ab91159`: bounded directional support shells extending beyond the existing
  closed-loop spine, separate direct/outer support counts and diagram, and
  retained HV/EHV game assembly restart fixtures. The outer shell changes
  structural ownership and presentation, not the magnetic solver coefficients.
  Existing direct reinforcement behavior and conventional saves are preserved.
  Formation is capped at 512 structure cells and 2048 footprint observations;
  no arbitrary branched magnetic circuit or new electrical envelope is claimed.
- `ceda246`: isolate new graphical fixtures from the existing cabinet footprint;
  improve reload diagnostics. Graphical run 48135793868 passed, including the
  two actual industrial diagnostic panels and baked models. Screenshots:
  https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48135793868/artifacts/16201278339
  Manual review of the new images is still open.
- `089b5ec`: real 420-cell unpowered experimental platform with four winding
  groups, layered support volume, removal, validation and identity-preserving
  rebuild. The actual world marker passed in run 48136043755. That run later
  failed its Create motor propagation check, unrelated to the passed marker.
- `5a086a7`: validates bounded volume diagram counts, cell identities, and
  support depths; preserves legacy tags. Also tests missing-authority diagnostic
  access after a null-grid fix. Forge unit regressions passed in 48136269356.
- `de9b0cc`: separate development-only native Lot B gameplay/restart gate
  (48136557327); the isolated world lifecycle and actual same-world restart
  both passed. The retained HV, EHV and experimental assemblies and all nine
  coil identities were verified. Reports artifact 16203590107:
  https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48136557327
  The normal full suite is unchanged in scope.
- Remote cable reloading repeatedly failed after the industrial chain passed.
  Run 48135793970 proved that the three original cable entities were present
  but unattached. An explicit save flush did not fix it. Commit `aeeb96b`
  queues disk-loaded cable UUIDs and binds the original existing entity on
  authority validation, rather than relying on entity ticking. It restores
  the natural unload/reload fixture; never spawns replacement views or creates
  graph edges. Latest full run 48136938629 and isolated run 48136938783 are
  pending. Root-cause correction is not certified until the full test passes.
- Remaining original Lot B acceptance: independent magnetic equipment models
  and general branched magnetic topology are not implemented by the outer
  support shell; full requested virtual operating-range validation, latest
  native/isolated CI and manual graphical acceptance remain outstanding.
  No electrical ratings, protection limits or real equipment sizing were
  changed.

## Continuation — Lot B energized colossal acceptance and Create regression (2026-12-08)

- Full run 48136938629 at the cable attachment fix passed static, standalone,
  Forge unit, packaging and resource checks, but failed at the actual Create
  motor rotation fixture before reaching the remote cable reload gate.
  Root-cause correction of remote cable reattachment is therefore still open.
- Isolated Lot B run 48136938783 passed the actual game assembly lifecycle,
  ordinary industrial cascade and restart with retained HV/EHV/experimental
  structures. This confirms post-fix isolated acceptance, not the full suite.
- `f9c7f568`: the disposable Create scene now holds bounded fixture-only chunk
  tickets, initializes the passive shaft and adapter before the motor, and
  reports separate motor/shaft/port/native speeds on timeout. The original
  actual rotation, energy delivery, stop and cleanup assertions are retained.
  No production force-loading or synthetic speed injection. Full run
  48138409075 and isolated run 48138408978 were in progress at inspection.
- `607a2c06`: the actual 420-cell experimental Minecraft assembly must now
  deliver measurable energy to two independent secondary loads, meet the
  ordinary sandbox energy budget, stop and remove the temporary circuit with
  no orphan graph objects before proceeding to the existing support removal
  and identity-preserving rebuild. No model coefficients or ratings changed.
  Full run 48138795252 and isolated run 48138795386 are pending validation.
- Remaining: independently differentiated magnetic equipment models, general
  branched magnetic topology, requested virtual-range coverage, manual visual
  review, and successful latest full and isolated CI. Do not mark Lot B closed
  on the basis of the prior isolated success alone.

## Continuation — shared-flux magnetic return paths (2026-12-08)

- Isolated run [48138795386](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48138795386)
  passed the powered 420-cell structure with two secondary loads and restart of
  three retained families. Full run 48138795252 reached the same powered gate,
  then failed because the Create motor, shaft and port all reported zero RPM.
  Run 48138875208 initially failed on Maven HTTP 429 and reached the Forge smoke
  gate on retry. Cable reattachment still needs a passing full world test.
- The industrial, heavy industrial, monumental and experimental supervisors
  can now reduce closed cores with parallel passive return paths to a shared
  flux. `CoreReluctanceNetwork` calculates equivalent reluctance and winding
  polarity from the actual connected blocks and rejects a winding that can be
  bypassed by another return path. The oldest closed-loop layouts retain
  their prior equations and save format. The new model applies a shared
  saturation curve to the equivalent path. Separate flux and saturation per
  branch remain open, as do full operating-range and per-family acceptance.
- The full and isolated world fixtures require the colossal assembly to
  invalidate and reform after adding a magnetic cross-member, deliver energy
  to both loads in its new topology, and retain an experimental branched
  assembly across restart. The Create fixture now checks the actual motor by
  itself in the spawn chunk before connecting the shaft and IED adapter.
- Local JDK 17 and JUnit passed 6/6 magnetic tests. Static resources, all 25
  expansion models and the bilingual catalog of 276 items passed their
  preflights. The new Forge smoke and restart results must be checked before
  marking these world cases passed.

## Continuation — magnetic energy and Forge idle ticking (2026-12-08)

- Commit `e0193da` passed the actual branched two-load assembly, the industrial
  cascade and the restart of all three families in isolated run
  [48146500985](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48146500985).
  Its full run 48146501094 compiled, ran unit tests and passed the branched
  marker before the isolated Create motor test failed. The motor had a valid
  configured speed (-16 RPM), zero theoretical speed, no stress overload and
  no kinetic network. Only the disposable Create fixture now forces its spawn
  chunk to keep vanilla ticking block entities in the playerless world. It
  releases the chunk after the real motion/stop/energy assertions and on
  fixture failure. Full Forge validation of this change is pending.
- The thermal panel reports average simulated temperature and heat capacity
  from magnetic core volume and winding copper volume. The existing
  magnetizing branch resistance now credits its electrical loss to the heat
  ledger. Core and copper losses are exposed separately and covered by the
  native rollback and restore test. This model represents the series loss in
  the existing branch. Separate hysteresis and eddy-current models remain open.
- Local JDK 17 and JUnit passed 7/7 magnetic tests after adding thermal mass
  coverage. The full run must verify actual Create rotation, the magnetic
  heat ledger under load, cable view reattachment and same-world restart.

## Continuation — structural invalidation by chunk (2026-12-08)

- The previous `820ac01` run 48147570410 passed the solver, Forge unit tests,
  packaging, full Forge world and same-world restart steps. This establishes
  actual Create startup and stop, native cable lifecycle in the full test and
  the branched assembly's new thermal accounting on that revision.
- Latest full candidate recorded here: [820ac01 / 48147570410](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48147570410/artifacts/16207069698).
  It is a development JAR and leaves the outstanding A–F acceptance open.
- Manually reviewed the ten experimental supervisor tabs, the two unformed
  industrial diagnostic screens and the service access view captured by
  [48146500873](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48146500873).
  Unformed industrial screens displayed the global turn input limit as group
  capacity. The diagnostic now leaves that measurement unavailable until the
  assembly forms. The new client scene includes a branched core, displays its
  relative linear flux and checks that the panel received branch and thermal
  data. Its new screenshots still require review.
- Formed volume footprints are decoded once per structural specification.
  Normal core, winding, pack and controller callbacks invalidate the affected
  chunk in the authority's cache. A changed chunk, newly loaded chunk or
  staggered 20-tick audit verifies its cells before the solve. Missing chunks
  detach the observation and do not acquire tickets. Loaded coil identity is
  still checked each tick. Unformed and pre-volume layouts use the original
  full verification path.
- The colossal world fixture rotates a mounted pack in place with no neighbor
  notification and requires invalidation on the following authority tick,
  followed by reformation with the same controller identity and corrected
  support count. Isolated run 48148873343 passed this check and restart at
  `ed18cf3`. Its full run 48148873379 and client run 48148873473 are pending.

## Continuation — actual AC chain acceptance (2026-12-08)

- The full Forge test now also requires a real Create-driven single-phase AC
  collector, separate excitation supply, step-up transformer, physical native
  cables, step-down transformer, industrial resistor and quality recorder.
  It requires measured frequency and voltage changes, a closed armature
  energy ledger, delivered load energy, recorded history, shaft stop and
  graph cleanup. The motor uses Create's ordinary speed setting. The test
  exercises the ordinary sandbox range. Higher game ranges, star/delta
  chains and remaining converter families are separate acceptance cases.
- Next action is to inspect the new full Forge run and its AC chain marker.
  Diagnose any measured frequency, gate or accounting failure using the
  complete world report before proceeding with converter family expansion.

## Continuation — programmable three-phase offset and twelve-pulse test (2026-12-08)

- `ed18cf3` passed full Forge and packaging in [48148873379](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48148873379/artifacts/16209187246),
  including the in-place pack rotation, no-Power-Grid world and restart. Its
  actual client run [48148873473](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48148873473)
  passed the branched flux and thermal panel payload checks.
- `a0b9f7f` full run 48149446836 passed compilation, packaging and the earlier
  DC conversion chain. The new AC chain reached its work ledger gate and
  failed there. The gate now logs the full ledger and checks the already
  recorded unresolved shaft energy explicitly while requiring zero increase
  in unresolved energy during the steady interval. The total ledger still
  uses the original 0.5% budget. This requires a new full game validation.
- Programmable three-phase sources now accept and persist an initial phase
  angle, defaulting to zero on older saves. The twelve-pulse cabinet shows the
  measured offset error, frequency difference and sequence relationship of its
  two floating inputs. The new regression uses the actual two bridges and
  native sources, verifies delivered energy and checks the displacement after
  restoring the entire circuit. The phase offset is an initial setting. Two
  sources require a common start tick to get a prescribed relative angle.

## Continuation — winding geometry and measured AC acceptance (2026-12-08)

- Commit `ead5e90` passed standalone solver and Forge regressions, including
  the loaded twelve-pulse test and save/restore, actual Create AC and DC chains,
  packaging, the full native world and same-world restart. Verified candidate:
  [48150658188 artifact 16211096818](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48150658188/artifacts/16211096818).
  In the actual AC fixture, the pickup measured 4.264 Hz, step-up measured
  31.300 to 61.107 V RMS and step-down measured 61.104 to 30.170 V RMS.
  Recorded 75.899 J shaft work, 63.289 J electrical output, 12.610 J armature
  loss, 0.000022 J startup-unresolved, and 46.469 J at the industrial load.
  No unresolved increase was observed in the steady interval. This evidence
  applies to the ordinary single-phase game fixture.
- Manually inspected the branched experimental diagram, magnetics/thermal/energy
  tabs and both industrial diagnostic screens in client artifact 16209843407.
  Shortened the two clipped parameter labels. New final-client visual review
  is still required for changes after that artifact.
- Reinforcement installed directly around a winding now increases its simulated
  copper length, resistance and heat capacity according to the local core
  cross-section and the actual distribution of turns. Earlier saves continue
  to use their original winding length until the structure reforms. The
  conventional supervisor retains its original wiring geometry. The new
  colossal world check compares the resistance before and after adding a pack,
  then powers both secondaries and checks heat and energy over the same run.
  JDK 17 and JUnit passed 11/11 applicable magnetic and winding tests.

## Continuation — long transmission and UHV laboratory instrument (2026-12-08)

- `21fe7b0` passed the reinforced-winding colossal world case, isolated Lot B
  and its three-family restart in 48151718912, plus all gates of full run
  [48151718883](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48151718883/artifacts/16208844556)
  and graphical run 48151718888. Separate saturation of independently wound
  magnetic paths and the requested equipment-class range matrix remain open.
- Lot D adds a passive UHV laboratory voltage divider with HV, OUT and shared
  COM terminals, an authored oriented model, recipe and bilingual panel and
  creative catalog. The virtual 1.2 MV class has a nominal 1000:1 unloaded
  ratio. Actual output follows the attached load. Its input leg goes open on
  overvoltage and the failed state persists in the native graph. The focused
  local Forge tests passed for the load/energy ledger, overload restore and
  catalog, and the resource checks passed for 277 bilingual catalog entries.
- Full native run [48153403552](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48153403552)
  passed its unit tests and packaging. Its compact world scene passed the
  2, 10 and 50 km nominal pi runs at 23.928, 23.686 and 22.308 V, respectively.
  These are electrical lengths modeled in a compact scene. A different
  smoke test covers cable residency beyond loaded chunks.
- The same world run reported 0 V at both ends of the compact divider
  installation driven from a 1.2 MV setpoint. That installation failed
  acceptance. The compact, exposed source terminals are a plausible arc
  path at that voltage in the game, and the failed run lacked the source
  trip diagnostics to establish it. The physical terminal gate now passes
  at 24 kV with a floating source. The strict 1.2 MV, 2 MV isolation and
  restart tests on the component remain in the automated suite. Verify a
  suitably isolated rated world installation separately, including the source
  trip state and the arc geometry, before certifying it.
- The graphical workflow checks the divider's four baked orientations and
  captures its instrument panel.

## Continuation — common start for phase-displaced sources (2026-12-08)

- Three-phase lab sources can be armed for a shared redstone signal.
  On activation they restart at each configured angle, so sources adjusted
  at different times can supply the existing twelve-pulse rectifier with a
  fixed displacement. Existing source saves open in manual mode. The
  configured mode persists, and local redstone is resampled on world load.
  Sampling never requires loading a missing chunk.
- The loaded two-bridge unit test checks that both sources wait for a signal,
  a 30° displacement, sequence, energy balance and synchronized restart.
  The long-line fixture installs a physical redstone block per source only
  after checking that each one is armed and inactive.
- Full run [48155787001](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48155787001)
  on `9945f40` passed native compilation, unit tests, packaging, world tests
  and restart without Power Grid. Its three formed cabinets and placed wiring
  measured 30.006° displacement, 537.550 J in the converter, 524.409 J out,
  13.141 J of converter losses and 524.393 J at the load. Removing the common
  trigger stopped both sources. The physical voltage divider measured
  23999.99999 V input and 23.99998 V at the tap. The independent Lot B run
  48155787022 passed. Workflow candidate artifact 16214355251 is the
  approved build for that source revision.
- The visible divider panel was inspected in graphical artifact 16212047706.
  That run checked all four baked orientations. The new phase-source screen
  is exercised separately in client run 48155786927. The first attempt hit
  Maven Central HTTP 429 during compilation and was retried without changing
  mod behavior.

## Continuation — native electrical envelope and workload instrumentation (2026-12-08)

- The standalone 19-voltage solver regression already covered DC from 24 V
  through 100 MV. The new direct-graph regression exercises the actual native
  programmable source and experimental recorder at each of those 19 points
  in DC and 60 Hz AC, checking current, voltage and energy against the
  analytical circuit. All 19 parameter cases passed locally. This is a
  numerical laboratory matrix. Physical world UHV operation has a separate
  acceptance gate.
- The 32-circuit Minecraft workload now records solver and footprint
  validation p95, attempted substeps, solver islands and observed process
  heap. Heap is the peak of 20 instantaneous JVM observations, not memory
  attributed to the mod or a general TPS guarantee. Earlier full run
  48155787001 recorded 14.625 ms server-event and 9.557 ms authority p95
  with that workload. Validate the extended columns in the next full run.

- Full run 48156750885 and isolated Lot B run 48156751009 on `161fae0`
  stopped at the workload fixture. The new assertion compared the solver's
  server tick number with the authority's durable count of completed ticks.
  The fixture now compares each metric with its own clock. World and restart
  acceptance must be repeated on the corrected head.
- Graphical run 48155786927 reached the phase source panel on its second
  attempt. Its offline player was in creative mode but lacked the operator
  permission required by the lab controls. The disposable loopback world
  now grants that permission to its test player. Normal server permissions
  are unaffected. The 24 kV divider panel was rendered before that failure.

## Continuation — winding temperature feedback

- Constructed supervisor windings use their retained thermal state and the
  existing copper coefficient to update series resistance at the world-tick
  boundary. Each electrical substep credits losses using the resistance
  that the circuit actually solved. Changing a series resistor preserves
  the inductor voltage and current history. Old winding records without
  geometric cross-sections retain their original fixed resistance.
- The world regression now requires the powered colossal installation's
  winding resistance to rise from its cold value. The unit regression checks
  both legacy and constructed windings and verifies retained temperature,
  resistance and magnetic history on save/reload and numerical rollback.
  Full run [48200121372](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48200121372)
  and isolated Lot B run 48200121382 passed on `bf77841`. The installed
  coil measured 0.1146666667 Ω cold and 0.1146667438 Ω at 20.000171 °C.
  Its two secondaries delivered energy and the same-world restart passed.
- The extended 32-circuit workload measured p95 of 14.335 ms across the
  server tick event, 10.211 ms authority, 6.557 ms solver and 0.526 ms
  footprint validation, with 9 solver islands and 1,152 substeps in the last
  sample. Peak sampled JVM heap was 911.2 MiB. The run used the disposable
  Forge world with Create installed and without Power Grid.
- Graphical run 48199796353 passed the corrected operator fixture. Manual
  inspection found that the phase screen panel exceeded the 240 GUI-pixel
  viewport. Its settings, phasors, traces and board layout were shortened
  to keep the full screen visible at that scale.

## Continuation — wide-span UHV air disconnector

- The 1.2 MV virtual class adds a 15 × 10 × 2 block twin-drive assembly
  with 14 blocks between blade pivots. The visible swing, hitboxes, two
  terminal aliases and modeled opening gap use the same geometry. It uses
  the existing EHV current and thermal limits. Assets include dedicated
  plinths, bushings, drive cabinets, class plates, inventory model, recipe
  and bilingual catalog entries. The creative catalog and translation
  verifier covers all 278 entries.
- The world test exercises both terminal cells of the installed 300-cell
  assembly at 24 V, a lightly loaded close-open cycle and complete cleanup.
  The geometry regression checks the full-open dry gap at the rated peak
  inside the numerical model. The graphical workflow captures the placed
  assembly and checks all four master orientations plus both terminal
  section models. The installed UHV-range wet/dry matrix remains open.
- Client run 48201111469 passed its baked-model and terminal checks.
  Reviewing the screenshot showed other lab blocks in front of the drive
  cabinets. The next graphical run uses a separate camera for the installed
  disconnector and also checks the phase-source panel with corrected spacing.

## Continuation — loaded Create star and delta pickups

- The native world workflow now exercises each registered three-phase
  collector on the real Create shaft. Three hard-wired loads check usable
  output on all phases. The star fixture measures line-to-line voltage
  alongside an armature referenced to the physical neutral. The delta
  fixture wires the loads between pairs of line terminals. Both compare
  frequency with shaft speed and account for shaft work, output, copper
  losses and energy at the three loads.
- These are ordinary-voltage energized gameplay cases. The experimental
  upper-voltage collector, transformer and line chain remains a separate
  acceptance test.
- Full run [48202082797](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48202082797)
  on `b29ed0b` passed tests, packaging, the native Forge world and restart.
  Star measured 18.484 V line-to-line and 10.476 V phase-to-neutral with
  16.662 J at the loads. Delta measured 10.476 V line-to-line with
  16.662 J at the loads. Both measured 4.264 Hz. The disconnector delivered
  voltage after electrical contact, reopened to an 8.083-block gap and
  removed the full footprint. This revision's JAR is artifact 16236003008.
- Manual review of client artifact 16236822316 verified the complete
  two-blade disconnector view and the source panel controls. The same
  graphical scene also supplied inspected captures of the operations
  consoles, station logger, phase observer, converter and quality recorder.

## Continuation — full-span laboratory fixtures for the divider

- Newly placed dividers use an 80-cell envelope with a separated high-side
  terminal and a low-side instrument bay. Existing compact dividers retain
  their placed state and electrical model. A separate 90-cell creative source
  uses the existing source settings, resistance and current-trip model
  with physically separate output terminals. Neither controller changes the
  game's arc thresholds or injects extra energy.
- The world validation retains the compact 24 kV case and adds a dry,
  physical 1.2 MV divider circuit with the separated terminals. It checks
  the measured ratio and losses, raises the source to 2 MV, then checks
  that the divider opens while the source remains untripped. The numerical
  divider test independently covers the durable overrange state.
- Full run [48202860819](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48202860819)
  on `cf63a36` passed the dry physical installation. At 1,199,999.99968 V DC
  input, the recorder measured 1,199.99879 V on the tap. The divider opened
  when the input was raised to 2 MV, and the programmable source stayed
  untripped. The same workflow passed packaging, the 32-circuit workload
  and same-world restart with Create present and Power Grid absent.
  Candidate artifact 16237447799 records that revision.
- The graphical workflow includes a wired, unpowered installation of the two
  assemblies. It checks every physical terminal section and both baked
  inventory models and captures a separate view.

## Verified candidate — `09c41f5`

- [Native Forge and packaging 48203331496](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48203331496)
  passed the numerical and in-game electrical suites, packaging and
  same-world restart with Create installed and Power Grid absent. The run
  reproduced the dry 1.2 MV divider measurement, 2 MV isolation, the
  two-source twelve-pulse cabinet, both loaded three-phase shaft fixtures,
  and the disconnector's contact and reopening. The native 32-circuit
  workload measured 46.688 ms server-event p95, 41.021 ms authority p95,
  31.138 ms solver p95 and 0.734 ms validation p95 across 20 samples.
- [Graphical Forge 48203331497](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48203331497)
  passed the wired wide-span source and divider scene, their inventory and
  terminal models, the full disconnector and the corrected phase screen.
  Manual review confirmed that both equipment bodies, high-side columns
  and connecting cables are visible in the wide-span screenshot.
- [Candidate JAR artifact 16237503182](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48203331496/artifacts/16237503182).
  JAR SHA-256 `3d23027a9786091759d32cc55b0d1032859ad42ca0599c687263f59a90b2f1ff`.
  The candidate supports manual Minecraft validation. The acceptance
  gates below still apply to the full expansion.

### Manual instrument check in Minecraft

1. In a disposable Minecraft world, place the UHV divider and inspect its
   three terminal labels. With the lab source off, wire the source across
   HV and COM. Wire the experimental recorder across OUT and COM. Open
   the panel and identify the input and output separately.
2. Run the source floating at 24 kV DC and compare both measured values
   with the panel's unloaded ratio. The experimental recorder should show
   close to 24 V. Compare with a different meter burden to see the effect
   of loading the tap.
3. Restore the recorder, stop the source and reopen the world. Verify the
   three terminals and their two cable pairs retain their graph connections.
4. For the full-span case, place the wide-span laboratory source and the
   divider so that the high-side terminal bays face the same side of the
   installation. Route the return leads separately. In dry game weather
   use 1.2 MV DC and compare the tap with the approximately 1.2 kV target.
   The overrange gate changes the input to 2 MV and checks the latched
   failure and the loss of output. Keep the world disposable for that test.

### Manual seccionadora check in Minecraft

1. Place the 300-cell UHV air disconnector in a clear area. Confirm both
   terminal highlights and the direction of the two blades.
2. Wire a 24 V source and a 1 kΩ bench load in series through the switch.
   Open its panel and use a hot stick to close it. Confirm that the blade
   end of travel is followed by a solved voltage across the load.
3. Reopen the switch and verify that voltage at the load falls near zero.
   Disable the source, remove the master block and verify that the two
   terminal sections and attached cable edges are retired.

### Manual check for the experimental branch geometry

1. Build an experimental supervisor with two primary and two secondary
   winding groups on a closed core. Place all winding groups below the height
   of an empty cross-member position between the core legs.
2. Record inductance, remove power, and add a cross-member above the four
   groups to create a second return path. Verify the same controller reforms,
   the magnetics tab shows two independent loops, and inductance increases.
3. Connect separate secondary loads and verify both receive energy. Save and
   reopen the world. Check that the structure, winding settings and terminal
   mappings are retained. Disconnect power and remove the cross-member to
   verify the original closed-loop geometry is recognized again.

## Continuation — converter family regression and game weather (2026-12-08)

- `185aaad` preserves an advanced converter's fault status during restore and
  subsequent solver steps, rejects a contradictory saved enabled/fault state,
  and adds configuration, persistence and explicit-reset checks across all
  24 advanced variants. No change to electrical ratings or trip thresholds.
  Native workflow [48205266756](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48205266756)
  was still in progress when checked.
- `199ce99` extends the packaged asset gate for all 24 advanced converter
  cabinets to compare exact master/section/fallback rotations and model
  indices, validate inventory models and their texture references, and
  check the master loot mapping. Native workflow
  [48205394623](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48205394623)
  was in progress.
- `a67407e` adds loaded ordinary-voltage native graph tests for each advanced
  inverter family, including every output phase, energy accounting and
  retained STOP after graph restore. Native workflow
  [48205508612](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48205508612)
  was in progress. This does not validate each family's full operating range.
- `86dc642` extends the real Forge disconnector fixture to repeat its
  ordinary-voltage switching cycle during Minecraft rain and restore clear
  weather before teardown. It does not certify the rated wet envelope or
  modify the simulated electrical protections. Native workflow
  [48205685285](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48205685285)
  was in progress.
- These four source revisions were committed to the development branch; no
  new candidate or acceptance closure is claimed until CI reports success.
  This session did not have a complete local checkout with network access
  to dependencies. The previous verified candidate remains `09c41f5`.

## Continuation — independent game cores and observation integrity (2026-12-08)

- The four source revisions `185aaad`, `199ce99`, `a67407e` and
  `86dc642` subsequently passed their complete native workflows. The
  combined documentation checkpoint `27d4bfe` also passed
  [48205749771](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48205749771).
  Its [candidate JAR](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48205749771/artifacts/16239131003)
  is a newer native-validated build; this is not a complete release.
- `e2e5eb1` recognizes bridge-separated closed groups in experimental
  Minecraft structures, with separate virtual histories and winding labels.
  Overlapping paths requiring a shared coupled model remain unsupported.
  The existing shared-flux case is retained. The isolated world and restart
  workflow [48206495772](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48206495772)
  passed; full native and graphical validation were still running when
  checked.
- `b35a7b6` adds the mandatory placed-block independent-core lifecycle
  fixture and requires its marker in the isolated Lot B and full workflows.
  [48206687656](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48206687656)
  passed the isolated placed-block lifecycle and same-world restart. Its
  log includes IED_NATIVE_INDEPENDENT_CORE_PASS and
  IED_NATIVE_LOT_B_RESTART_PASS. A full combined native/client candidate
  still requires its own validation.
- `68d3d27` makes the supervisor hide outdated server observations and
  disables server edits after a reply timeout. The operations console now
  prioritizes fault indications over pending status and reports incomplete
  coverage when no rows are visible but chunks are absent. Bilingual stale
  state text and alarm regression tests accompany these changes. A real
  client-panel timeout/recovery assertion is now required by the graphical
  workflow. New CI evidence is pending.
- No new equipment ratings, source limits or protection thresholds were
  changed in this continuation. The full class-range, cross-path coupling,
  remaining infrastructure families and manual release gates remain open.

## Owner acceptance — Lot A (2026-12-09)

The project owner confirmed completion of Lot A and explicitly removed it
from the remaining work. This closes the manual acceptance gate by owner
confirmation, not by a newly reproduced historical incident. Preserve the
existing solver regressions in subsequent builds.

## Volumetric game winding priority (2026-12-09)

- Owner requested physical multi-block winding thickness before further
  coupled-core refinements. The new winding extension occupies a real block,
  points toward its parent and belongs to the same axial section. Capacity,
  approximate copper length, resistance and thermal mass are derived from the
  counted game blocks. Legacy windings retain their original calculations.
- The extension uses the existing bounded assembly scan and a durable
  orientation-sensitive footprint. The game controller diagram includes the
  expanded cells. Assets, recipe and bilingual creative catalog are included.
- Placed winding expansion and contraction have since passed in-game tests.
  This is a Minecraft gameplay model, not a physical equipment rating.

## Continuation — Lot B integrated geometry and coupled game modes (2026-12-09)

- `e260a40`: active magnetic-volume block with counted outer layers and
  legacy passive-pack compatibility; occupied-piece budget expanded to
  2,048. Native full run 48353171539 and isolated run 48353171244 passed.
- `ae68add`: bounded shared magnetic game modes with separate approximate
  saturation histories; installed cross-path load energy, mode history and
  structural invalidation verified by isolated run 48354002324 and full
  run 48354002333. This is not a general nonlinear field solver.
  Native-validated candidate artifact 16311095013.
- `96496c2`: class-dependent virtual differential winding protection,
  durable latched trip, disconnected reset and bilingual protection panel.
  Isolated native run 48354579988 and graphical run 48354580076 passed.
  Initial full run hit Maven HTTP 429.
- `64f7843`: real 1,021-cell installed assembly verified in isolated
  run 48355168007; graphical run 48355168226 passed. The new graph-range
  regression caught a floating-island fault after a protection trip.
- `722df91`: corrected tripped winding topology and numerical reference
  without removing the virtual protection. Full Java regression passed;
  native combined and restart runs 48355862933 / 48355862777 pending at
  checkpoint.
- `66147eb`: installed high-range game source, expanded winding,
  secondary load and measured-energy regression. Full run 48356214976
  and isolated run 48356214406 pending at checkpoint.
- The 2,048 occupied-cell cap is implemented; the tested placed size is
  1,021, not a certification at the cap. Shared modal saturation is an
  approximation; real material/field behavior is outside scope. No full
  class-range or per-family loss validation is claimed.

## Owner priority — Lot B partial closure (2026-12-09)

The owner explicitly accepted partial closure of B and requested that manual
Minecraft validation be retained for later. Proceed to C rather than blocking
on B. Full native run 48356214976 and isolated run 48356214406 on `66147eb`
completed successfully, including the installed 46 kV virtual game fixture.
Candidate artifact: https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48356214976/artifacts/16309522965

Manual owner checklist (Minecraft only):
- Build thick, irregular magnetic cores and multi-layer winding extensions;
  confirm the controller identifies the geometry and counts capacity correctly.
- Test the reported 46 kV in-game source and transformer with loads; observe
  input/output, power, saturation, temperature and the virtual protection panel.
- Check HV/EHV/UHV class behavior and disconnected reset after a virtual trip.
- Save/reopen and unload/reload chunks; verify winding settings, identities,
  connections and magnetic state. Remove/reinstall an extension and verify reformation.
- Try larger structures within the implemented budget and shared-core assemblies;
  report graphical or numerical faults and performance observations.
Differentiated loss models, full operating-range acceptance and general nonlinear
shared-path modeling are deferred engineering work, not manual tests that can
implement missing behavior. Keep existing B regressions during C development.

## Continuation — Lot C integrated game conversion (2026-12-09)

- `d4b7c49`: actual Create shaft through two installed volumetric supervisors,
  with active outer magnetic cells, expanded windings and measured load.
  Full native run 48358888026 passed, including packaging and restart.
  The ordinary-voltage scene measured 31.826 -> 62.237 -> 30.732 V RMS
  at about 4.266 Hz, 116.228 J shaft work, 86.301 J generated,
  29.925 J armature loss and 45.613 J delivered to the load.
- `e808a56`: restored HVDC faults now prevent restart, stopped status is
  immediate, passive stored energy is restored, numerical ledgers guarded,
  and advanced converters check output overvoltage and reversed DC input.
  Regulated rectifiers request their own solver substeps. Full native run
  48359235762 passed, artifact 16312855087.
- `31ef64d`: high-range synthetic native game collector -> volumetric
  supervisor -> rectifier -> inverter -> load regression; inverter family
  high-range delivery and latched overvoltage cases. Java regression and
  packaging passed in run 48359766803; same-world restart was in progress
  when checked. The test shaft sample does not represent a placed Create
  generator operating at 46 kV.
- `ffcf61a`: native graph paired HVDC station transfer test for the four
  existing game classes, including both converter ledgers and STOP after
  restore. Full run 48360507519 was still validating.
- Do not close C or treat graph-only tests as physical placement acceptance.
  The full high-range Create scene, remaining converter-family range
  coverage and actual HVDC station lifecycle remain separate gates.

## Continuation — Lot C family coverage and station lifecycle (2026-12-09)

- The complete native workflow [48359766803](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48359766803) passed on `31ef64d`, including high-range synthetic game conversion and restart.
- The complete native workflow [48360507519](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48360507519) passed on `ffcf61a`, including paired virtual HVDC transfer across all four game classes, converter energy ledgers and retained STOP after restore.
  Native-validated [candidate artifact 16311638910](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48360507519/artifacts/16311638910).
- `2731a8b` adds loaded AC-input family graph coverage for rectifiers (including twelve-pulse) and frequency converters, per-load energy and retained STOP. The first run 48361402835 failed when the 34.5 kV virtual frequency test lost its AC input during precharge; the source-trip hypothesis is not yet proven.
- `179b9cf` gives the synthetic test supply a separate current budget and explicitly checks that the supply is live before accepting the measurement. No production ratings or protection thresholds were changed.
- `3dbf0a9`, `53828c8`, `bb238dc` add and require a real Forge fixture for two physically placed, unpowered HVDC stations, DC terminal connections, independent direction commands, STOP, structure-loss latch and complete removal. This is a lifecycle test, not powered placed-station acceptance.
- Combined native validation [48361874271](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/48361874271) on `179b9cf` is pending. Do not promote a candidate until the actual run succeeds.

Manual Lot C owner checklist (Minecraft only, disposable world):

- Exercise the user's high-range Create generator with the volumetric transformer cascade, load and recorder. Compare shaft work, generated and delivered game energy, losses, measured frequency and stable transformer readings.
- Check the rectifier, inverter and frequency converter panels at their intended game classes, including stop, fault indication, explicit reset and save/reopen.
- Assemble a pair of HVDC stations, validate their formation and transfer using a supported game source and load, inspect the energy and passive-interface panels, then verify stop, structure loss and reload.
- Report any abnormal heating, protection trips, unstable readings, graphical or topology regressions. Preserve the Lot B manual checklist.

## Acceptance gates

| Lot | Evidence | Still outstanding |
| --- | --- | --- |
| A | Numerical diagnostics CI passed; checked factorization, precision migration, transactional numerical rollback, 256-island graph tests, AC/DC energy audit, 32 active game circuits in Forge, native restart; thermal evidence | **Closed — owner acceptance confirmed 2026-12-09.** No remaining Lot A release gate; no arbitrary-world TPS guarantee. |
| B | Volumetric windings and active magnetic layers, 2,048-cell budget (1,021-cell placed fixture passed), bounded coupled game modes and cross-path load transfer, differentiated winding protection, three-family native restart, installed 46 kV game fixture and full native CI passed | **Partially closed by owner; proceed to C.** Manual gameplay checklist retained below; full class-range/geometry/loss matrix and more detailed loss models deferred, not certified complete. |
| C | Actual Create volumetric transformer cascade at ordinary game voltage; native converter protection and HVDC interlock fixes; high-range synthetic collector, inverter and four-class HVDC pair graph tests passed; AC-input family and placed station lifecycle tests added | High-range physical Create cascade, combined CI on new tests, powered placed-station acceptance, full operating-range matrix and manual review |
| D | Distribution equipment, 2/10/50 km pi sections, 300-cell air disconnector, ordinary game weather lifecycle, physical dry 1.2 MV divider and 2 MV isolation | Remaining UHV equipment families, broader protection interactions, weather and physically distributed grid acceptance |
| E | Dedicated models, bilingual catalog and real client screenshots | Remaining equipment assets and comprehensive orientation/lighting/manual review |
| F | Native compilation, regression suite, packaged resource checks and restart without Power Grid | All remaining B–E requirements and final manual release acceptance |

### Next verification cases

- B: deferred to owner gameplay acceptance and any resulting corrective work;
  use the retained checklist below. Development priority is now C.
- C: run a loaded Create-driven cascade near the reported 46 kV input,
  including the frequency and shaft-work measurements.
- D: extend station protection and repeat the installed divider and switch
  checks with changing weather and independently loaded remote chunks.
- E/F: inspect the remaining inventory and placed variants in both locales,
  then qualify one candidate across the installation and performance matrix.

The extreme experimental source/recorder numerical range is not an operational
rating for every device. Do not label this branch as a complete A–F release until
the outstanding gates have actually been met.


### Critical game report: dimensional quarantine after a standard transformer overload (2026-12-09)
A player-reported 690 V AC, 10:2000 turns, five sections per winding, 10 kA source trip setting produced cable failure and a durable convergence quarantine. Source review found the successful-island count was compared against the topology after insulation protection could split it, and numerical recovery only disabled AC generator collectors. The patch validates the evaluated island population before rebuilding and disables enabled programmable sources during explicit numerical recovery. Added deterministic bound-winding trip, reported-settings and checkpoint recovery regressions. The synthetic tests do not reproduce the exact installed cable material or physical world; CI and same-world gameplay recovery remain acceptance gates. No structural-quarantine bypass or relaxed solver tolerance.


### Priority containment hardening (2026-12-09)
The strict full-convergence report now uses the population evaluated at the start of the tick, not the post-protection topology. A successful electrical insulation trip must not be mistaken for numerical divergence by bounded compatibility trials. Active-island validation still distinguishes suspended numerical failures from structural faults. Added durable-authority regression combining a bound winding insulation trip, injected numerical residual failure in a separate circuit, healthy independent load, persisted suspension, restart and explicit recovery. No global quarantine bypass or tolerance changes. New CI and same-world player acceptance are required; the combined fault injection is synthetic.


### Volumetric winding visual correction (post-134)
- User confirmed 3,200 turns per group with four attached extensions per group; independent static stacked bands did not align with the native dynamic winding renderer.
- Render traversal follows transverse parent-facing mounting directions, creates a shared cross-section per coil, joins adjacent cells at exact edges and normalizes visual density by installed capacity. No electrical capacity, insulation or topology changes. Registry ID and facing are retained. The baked world model is a recessed mounting insert; the item has a separate copper-band preview.
- Regression checks cover single-side, four-side/nested, rectangular footprints and low/medium/full density. The actual Forge graphical fixture constructs multi-face and nested extensions on an unpowered HV transformer, changes turns through the supervisor, records actual renderer counts and captures low/front, full/front, oblique and rear PNGs. Keep terminal-facing end surfaces clear for cable access.
- **Acceptance pending:** compile, graphical run and actual PNG inspection. Do not distribute the JAR as visually validated until these checks pass.


### Metre-scale transformer calibration (2026-12-09)
- New or reformed placed supervisors carry geometryScale=1. Previously formed saved supervisors without the tag retain the original calibration and stored electrical history; existing structures can adopt the new calibration by reforming with sources off. No automatic live-state reinterpretation.
- The basic eight-pixel core has 0.25 m² effective nominal section and one metre nominal path per cell. Each currently recognized lane contributes that area; this is not yet a geometry-derived full-block cross-section. Existing coupled/independent reductions use the same selected scale. Relative permeability, 1.45 T knee, and insulation limits remain unchanged.
- Approximate mean turn length is 2.5 m for the basic winding, scaling with the existing transverse-cell approximation. Conductor cross-section remains 6 mm²; resistance and copper/core heat capacities follow the new lengths and area. This is not a detailed winding-window or current-density model.
- Analytical 39 kV RMS at 50 Hz with 1,000 turns yields 0.703 T in the basic metric section under ideal sinusoidal assumptions. The standard supervisor still has its existing 36 kV RMS-equivalent insulation envelope. No claim of actual placed-generator convergence.
- Regression added for legacy compatibility, metric knee/inductance, thermal mass, and winding length. Pending: native CI, placed high-voltage overload and restart tests, actual adaptive solid cross-section with exterior winding wrap, leakage/cooling recalibration and graphical acceptance. No JAR promoted at this checkpoint.
