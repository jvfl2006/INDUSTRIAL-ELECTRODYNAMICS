# IED-ICS 172.50 | Technical checkpoint (EXPERIMENTAL)

This is not a finished release of the full IED Industrial Control System specification. The input text archived as Texto colado(10).txt ends in the middle of Section 2; missing chapters have not been invented. The HBM 0.3.0-beta.2 JAR was not present in this conversation. Do not claim HBM RBMK/RTTY/ROR support without auditing that binary.

## Baseline

- Branch: wip-ied-ics-17250-integration.
- Parent: wip-ied-ics-17249 commit c025ebaaa259f84a2e6703d51937428243352ce2.
- Minecraft 1.20.1, Forge, Java 17.
- Version prefix: 0.5.0-alpha.8-ics-experimental.172.50; each CI archive includes an additional unique run and attempt identifier.
- The original Leviathan, generator and electrical solvers remain authoritative. No registry keys were removed; no mandatory HBM dependency was added.

## Controls and instrumentation implemented

- Six physical instruments: ICS monitor, analog-style gauge housing with live numerical readout, alarm indicator, numeric display, chart recorder, emergency-stop button. Models, item assets, blockstates, drops and Creative inventory are registered.
- In-world display uses server-synchronized actual values, signal quality, selected metric and alarm state. The chart recorder receives at most 24 real samples per update and displays measured history with discontinuities where readings are invalid. No dummy animation or random numbers.
- GUI monitor has signal coordinates and metric editing, measured timeline, two alarm limits with independent HIGH/LOW hysteresis/acknowledgment, and a network mode selector.
- Alarm thresholds and state persist per physical instrument in NBT. Instrument identity tokens and linked coordinates also persist.
- Dedicated Leviathan operator screen for real setpoint (SPEED), STOP, shaft brake, and exhaust relief controls. Original Leviathan authorization/interlocks remain in place. Each requires operator confirmation and admin permission level 2; all actions are refused when the linked target is stale/unloaded or wired route is disconnected. Emergency button is limited to emergency TRIP, which the ordinary monitor also supports.
- Existing IED native solver adapters, Leviathan data and read-only Forge energy/fluid capability observations. FE quantities stay labeled FE, not watts. Optional third-party providers can register a bounded read-only numeric API; this does not by itself integrate any HBM-specific ROR values.
- Wires: 6-way ICS Data Cable; state-based multipart models; server-side breadth-first route through actual loaded cable blocks, bounded to 512 relay nodes and fail-closed with unloaded chunks. New monitors begin in wired mode. Old 172.49 persisted panels without the network setting retain the direct-link mode, preserving worlds.
- Portuguese (pt-BR) and American English (en-US) translations for the new interface and family. The prior 13-chapter automation handbook remains.

## Typical use

1. Put the ICS monitor close to your control room. Link it to a machine position and a real metric. For Leviathan telemetry, use the SUPERVISOR block position.
2. Place ICS Data Cables from a block adjacent to the monitor to a block adjacent to the target, without crossing unloaded chunks. On the Alarms tab enable or disable physical cable routing. New panels require cable by default.
3. Select rpm, target_rpm, power_w, shaft_brake, opening, tripped, or another metric actually published by that equipment. Missing values will be OFFLINE or STALE, not zero.
4. Configure HIGH/LOW thresholds and hysteresis on Alarms.
5. For remote Leviathan control, use the Control tab on a MONITOR with permission level 2. The server rechecks the token, destination, loaded status, cable route, original Leviathan identity and original equipment interlocks.
6. HBM/other mods can publish generic Forge energy_fe, energy_capacity_fe, tank0_mb and tank0_capacity_mb values if their blocks expose those capabilities. This does not imply RBMK read access.

## Verification gates

- CI workflow: .github/workflows/ied-ics-validation.yml.
- Test classes: IcsSignalBusTest, IcsAlarmLatchTest and IcsNetworkRoutesTest.
- Required: green Gradle Forge Java compilation, JUnit suite, production reobfuscation and a candidate artifact.
- Not yet verified in-game: new GUI controls, exact BER placement and shaders, large control-room render cost, multiplayer and dedicated-server interaction, migration with previously saved 172.49 panels.
- No documented tested HBM 0.3.0-beta.2 ROR/RTTY adapter; source JAR required for class/method audit and a real multiplayer integration test.

## Still missing for full specification

- Verified HBM-specific RBMK instruments, radio torch configuration and ROR/RTTY telemetry compatibility.
- Full-scale modular wall panels, configurable lever/keypad arrays, control-room multi-screen editors and richer 3D animations.
- Long-lived multi-machine historian, server-persisted global alarm and event journal, severity/roles/export, user access policy beyond administrator controls.
- Cross-dimensional industrial communication, authenticated radio topology and performance-stress/latency/failure simulations.
- End-to-end automated and live gameplay acceptance criteria for the COMPLETE original specification.

**Release gate:** This is an experimental candidate only, never advertise it as the final complete ICS while any essential specification item remains missing or untested.
