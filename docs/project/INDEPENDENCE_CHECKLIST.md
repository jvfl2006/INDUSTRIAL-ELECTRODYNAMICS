# Independence checklist (Build 130)

Check off only the scoped stage after verified regression evidence. Runtime effects and final world validation are distinct stages.
- [x] 1. Air switches / earth switches: native electrical and mechanical model, persistent state, command/measurement and tests.
- [ ] 2. Tesla coils: native oscillating/coupled circuits and discharge energy.
- [ ] 3. World electrical effects: shock, arcs, corona, step potential, moving conductors and flash callbacks.
- [ ] 4. Native instruments and DM300.
- [ ] 5. Cable entities, removal of remaining Power Grid superclass/endpoint dependencies.
- [ ] 6. Exclusive native live graph ownership and migration.
- [ ] 7. Remove mandatory Power Grid dependency, package required libraries.
- [ ] 8. Automated and real Minecraft regression, including old worlds and no-PG launch.

Stage 1 electrical/mechanical model validated in run 47552595797 (327/327, 247/247 baseline). Additional diagnostic command and thermal failure test in 58ffebb pending CI 47552721170. Detached model does not execute visual/world effects. Do not check off stage 3 or 6 based on this work.
