# IED-ICS experimental 172.49 | Implementation checkpoint

**Checkpoint, not a final release.** The original submitted prompt is larger than the implementation and the supplied text ends mid-diagram in section 2.

## Base and compatibility

- Repository: jvfl2006/INDUSTRIAL-ELECTRODYNAMICS
- Working branch: wip-ied-ics-17249
- Baseline commit: 4608c852af194ac822506f60b847b8f2c48f6434 (Leviathan 172.48)
- Minecraft 1.20.1, Forge, Java 17
- Experimental version: 0.5.0-alpha.8-ics-experimental.172.49, with a distinct CI-run suffix per candidate.
- No registry IDs removed, existing turbine physics untouched, no mandatory HBM dependency.

## Implemented

1. Server-owned dimension/coordinate/metric signal registry with GOOD, STALE, INVALID and OFFLINE qualities. History is 120 samples per signal; per-dimension budgets are 4,096 signals and 1,024 alarm transitions. Unmeasured data does not become a fake zero.
2. HIGH and LOW alarms with hysteresis, acknowledgment, bounded journal and out-of-order sample protection.
3. Native Leviathan sampling (RPM, opening, actual shaft output, relative steam flow, shaft loading, trip and maintenance, brake and exhaust valve) from the original running supervisor, without changing its solver.
4. Read-only and staggered sampling of valid linked native IED equipment from authoritative live panels: generators, transformers, grid instruments, phase devices and converters. The adapter verifies chunk residency and native identity; suspended or unsupported measurements are unavailable.
5. Physical 3D monitor and gauge blocks, item/block assets, loot tables, preserved world links, server-side permissions, source-coordinate/metric GUI, measured graphs and alarm state.
6. Creative tab for automation and supervision, full new UI translations and thirteen handbook chapters in Portuguese and English.
7. Limited remote Leviathan emergency trip on a linked monitor: administrator permission level 2, confirmation twice, loaded target, original server-side turbine identity and interlocks. Gauges cannot actuate machinery; no arbitrary HBM radio commands.

## Operator commands

- /ied ics inspect <x> <y> <z>
- /ied ics history <x> <y> <z> <signal>
- /ied ics events
- /ied ics alarm high <x> <y> <z> <signal> <threshold> <hysteresis>
- /ied ics alarm low <x> <y> <z> <signal> <threshold> <hysteresis>
- /ied ics ack high <x> <y> <z> <signal>
- /ied ics ack low <x> <y> <z> <signal>

Examples: Leviathan metrics rpm, power_w, opening, tripped; transformer primary pv, pi, pp, pf; secondary sv, si, sp, sf; grids vrms, irms, watts; generators rpm, hz, v0, i0, w0; phase vab, vbc, vca, totalW. Available signals depend on the source and actual measurement state.

## Validation evidence

- JUnit tests in IcsSignalBusTest test stale, invalid, true-zero, bounds, alarm hysteresis, acknowledgement and malformed signals.
- Workflow .github/workflows/ied-ics-validation.yml tests Forge compilation on Java 17, then jarJar and reobfJarJar, uploading candidate artifacts only if the build succeeds.
- CI run 49324878860 passed the initial core and generated candidate artifact 16774479062, before later device-adapter, loot, handbook and remote-command commits.
- The final HEAD after those edits needs its own successful CI. No in-game, dedicated-server, shader, HBM or world migration test is claimed.

## Release blockers

- HBM 0.3.0-beta.2 ROR/RTTY/RBMK compatibility is NOT implemented or verified; the source JAR referenced in the specification was not attached to this turn.
- Programmable industrial bus protocols, cross-chunk networking, automatic machine discovery and error/failure simulation.
- Modular configurable wall panels, buttons, levers, indicator lights, complete dashboards, physical room wiring, in-world animated numerical faces, high-fidelity operator console visuals.
- Broader remote actuators with roles, auditable access and per-machine permission policies.
- Persisted alarm definitions, severity and full event history, configuration import/export and multiplayer role management.
- Runtime verification of mods/shaders and dedicated servers, memory/performance profiles, crash regression, migration and restart persistence.
- Comprehensive audit against the full original specification, which is not entirely present in this pasted file.

**Policy:** Never call this experimental implementation a complete industrial control system or a final JAR. A green build is necessary but not sufficient.
