# Independence checklist (Build 130)

Check off only the scoped stage after verified regression evidence. Runtime effects and final world validation are distinct stages.
- [x] 1. Air switches / earth switches: native electrical and mechanical model, persistent state, command/measurement and tests.
- [x] 2. Tesla coils: native oscillating/coupled circuits and discharge energy.
- [ ] 3. World electrical effects: shock, arcs, corona, step potential, moving conductors and flash callbacks.
- [x] 4. Native instrument models and DM300 (isolated solver; live item handoff remains stage 6).
- [ ] 5. Cable entities, removal of remaining Power Grid superclass/endpoint dependencies.
- [ ] 6. Exclusive native live graph ownership and migration.
- [ ] 7. Remove mandatory Power Grid dependency, package required libraries.
- [ ] 8. Automated and real Minecraft regression, including old worlds and no-PG launch.

Stage 1 electrical/mechanical model validated in run 47552595797 (327/327, 247/247 baseline). Additional diagnostic command and thermal failure test in 58ffebb pending CI 47552721170. Detached model does not execute visual/world effects. Do not check off stage 3 or 6 based on this work.

Stage 1 final follow-up 47552839006 passed. Stage 2: Tesla model and new targeted tests passed; global regression 47553532029 failed unrelated existing switch exact numeric assertion (fixed in 78fb708). Stage 2 check mark awaits corrected full regression. Actual world discharge effects remain stage 3.

Stage 2 confirmed by 47554807396 full regression. Stage 3 electrical transient core passed, actual world effects still pending. Stage 4 native instrumentation model passed 348-test regression; direct additional mode/CT/PT tests pending 47555832099. Live item/API handoff remains pending stage 6. Do not mark stage 3 complete until world dispatch and cross-island behavior are resolved.

Instrumentation final evidence: CI 47555832099 completed success in all jobs. 351/351 candidate tests passed; 247/247 original baseline tests retained; 104 new passing identities, zero missing or failing original tests. New fixed-meter/CT/PT parity, active L/C probe and power/spectral tests passed. Stage 4 native model scope complete. Stage 3 world effects remains open; physical DM300, GUI and live API handoff and real Forge validation remain stages 6/8.

Stage 5 progress: standalone vanilla hanging-cable entity and renderer, native material/installation catalogue, cable lifetime leases and old-world metadata capture implemented; full CI 47556916775 passed 355/355 (247/247 baseline). Cut/migration follow-up CI 47557131876 pending at inspection. Do not check off stage 5 yet: actual placement still legacy, routed/old wire support, exact physical interaction and world ownership handoff not complete. Stage 3 also remains open.

Final cable follow-up: CI 47557131876 completed successfully in every job, 357/357 candidate tests, 247/247 original baseline retained. Cut and exact migration metadata tests passed. JAR audit: 141/691 classes directly reference PG; 550 do not. Original assets/data/LabRegistry unchanged. Stage 5 remains partially complete until native world placement/legacy conversion and ownership handoff; no Forge game run.

Stage 6 progress: actual exclusive authority and persistent native graph tested on disposable Forge dedicated server. 47558551949 verified five native ticks with zero legacy advance and controlled legacy resume; 47558992993 verified durable commit and restart (5→10 native ticks, same generation, no legacy reactivation). 365/365 full regression 47559039113. Latest actual native cable conversion and lease/file safeguards pending 47559378411/47559378398 at inspection. Keep stage 6 unchecked for production: only CI disposable world can commit persistent authority; normal player-world controls, effects, routed/unloaded cable migration and complete live integration outstanding. Stages 3 and 5 remain open.

### Final verified authority/cable evidence — 2026-12-05
- Functional revision `f3bf8074bffd2f9568d7ae39dcaad65384807cd0`: full comparative CI [47559378398](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/47559378398) SUCCESS, 367 passed, 0 failed/skipped; all 247 baseline test identities retained, 120 additional passing identities.
- Actual dedicated Forge [47559378411](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/47559378411) SUCCESS: five temporary exclusive native ticks with zero legacy advances and legacy resumption; durable native commit, resident legacy cable entity replacement preserving UUIDs, five committed ticks, server restart, native cable leases restored, same authority generation, restoredTicks=5 total=10. Prior conversion revision smoke 47559247987 also SUCCESS.
- Production migration remains gated. Steps 5/6 remain open: these are controlled disposable-world tests, not authorization to activate on arbitrary existing worlds. Ordinary placement, routed and unloaded legacy cables, loaded-device control/state adapters, world electrical effects, full client/gameplay verification and no-PG boot are outstanding. Power Grid remains mandatory for normal worlds.
