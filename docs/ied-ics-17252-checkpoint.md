# IED-ICS 172.52 | Industrial control-room checkpoint

**EXPERIMENTAL CANDIDATE, NOT A FINAL COMPLETE RELEASE**

Branch: wip-ied-ics-17252-automation-rooms
Parent: wip-ied-ics-17251-hbm-integration at c9f28eabbfe17d77fecbd8cdde7fb8ba4f565e01
Minecraft: Forge 1.20.1, Java 17
Version: 0.5.0-alpha.8-ics-experimental.172.52

## Architectural constraints

Use existing IED and HBM machines as authoritative. No duplicate reactor/turbine/electrical solver, chunk forcing, world replacement, arbitrary HBM radio commands, redistribution of the GPL HBM binary, or fictitious telemetry. UI and controls are localized in en-US and pt-BR.

The user specification archived as Texto colado(10).txt stops partway through section 2. It states six system objectives; all further requirements not provided must not be invented or declared complete.

## Previously implemented: ICS 172.49-172.51

- Nine original physical craftable instruments: monitor, gauge, indicator, numitron, chart recorder, Leviathan stop button, HBM passive RTTY receiver, six-channel matrix and physical industrial data cable.
- Live server-owned registry with GOOD, STALE, INVALID and OFFLINE quality, actual real solver values and bounded history; native IED/Leviathan, Forge energy/fluid and optional HBM ROR/RTTY adapters.
- Physical cable routes require loaded chunks and bounded BFS of 512 nodes. Old panels without the network-mode field retain their direct links.
- Independent HIGH/LOW alarms with hysteresis/acknowledgment plus persistent alarm/event journal. Secure Leviathan original governor/TRIP/shaft brake/relief operations.
- Real HBM RBMK console multi-column heat, rods and neutron-flux read-only aggregates.
- English and Portuguese manual and model resources.

## New 172.52 feature: Full RBMK 15x15 process overview

- An IED monitor linked to an original HBM beta2 RBMK console exposes a dedicated 225-cell 15x15 grid.
- Displays native console cell type and actual loaded console scan metadata, including temperature, fraction of rod extraction and fuel data when present.
- The six original HBM screen types/captions are read and can be cycled by an authorized operator.
- The operator may set one selected manual control-rod extraction to 0-100 percent or request AZ-5 emergency shutdown, with deliberate confirmation. Commands invoke ONLY original HBM MachineRbmkConsoleBlockEntity.handleControl actions 0, 1, 3, retaining its native rod/scram behavior and physical effects.
- Each request needs a valid IED instrument identity, exact saved HBM target, instrument operator access, physical wired route when configured, loaded HBM console and a player standing within the original HBM C2S 20-block permission distance. Direct writes to HBM's reactor fields and raw ROR/RTTY commands are forbidden.
- This interface is a process map and restricted local operator panel, not an unrestricted global HBM reactor remote-control bypass.

## New 172.52 feature: Persistent multiplayer roles

- New placed instruments automatically adopt the placing player's UUID as owner. Grants persist in the panel's NBT and are limited to 16 users each.
- VIEWER reads physical instruments. ENGINEER changes linked signals, alarm settings, panel configuration. OPERATOR may also operate native IED/HBM machinery. OWNER grants/revokes access and can perform both. Server OP2 administrators can recover instruments.
- Roles and ownership are validated on the server for each configuration or machine operation. The access manager GUI accepts a UUID and a selected role.
- Legacy 172.49-172.51 unclaimed panels keep their original editable state for compatibility. They require OP2 for machine operation until an administrator claims and delegates them.
- HBM's native 20-block distance boundary, loaded chunk checks and world build permissions are never weakened by a role.

## New 172.52 feature: Durable process historian

- Per-dimension server SavedData named ied_ics_process_history_v1 archives only authoritative GOOD numerical readings.
- Samples are spaced at least 1200 ticks (one Minecraft minute), capped at 180 per stream (about 3h), with at most 96 streams per dimension. Old inactive streams are evicted instead of growing indefinitely.
- Saved data with unknown schema or corrupt values is quarantined unchanged, never cleared as an implicit repair.
- Monitor HMI toggles between live chart and minute-spaced long-term archive. Admin command: /ied ics archive <pos> <signal>.

## New 172.52 feature: Optional alarm-to-Redstone output

- HIGH and LOW alarm instruments can output standard weak Redstone strength 15 when an actual evaluated alarm latch is active.
- Completely disabled by default, including migrated worlds, and configurable under the Alarms tab.
- Latch transitions or toggling output update Redstone neighbors only if the output actually changes. Stale and offline measurements never become fabricated zeros or falsely clear alarms.

## CI and verification levels

1. IED-ICS asset validator checks geometry, nine survival recipes, item/blockstate/loot assets and translation key parity.
2. Pure Java regression tests validate signal registry, ROR parser, RTTY numeric timestamps, cable route limits, matrix channels, alarm latches/events, new role ACL and historian.
3. Forge 1.20.1 Java 17 compilation, reobfuscated JarJar build and distinct versioned candidate artifact.
4. Independent HBM binary API contract checks the official published v0.3.0-beta.2 Forge JAR signatures using javap and never redistributes it.
5. A new actual dedicated-server startup workflow attempts both a standalone Forge IED dev server and a server including official HBM beta2 and its required Architectury 9.2.14. The status of this separate workflow MUST be checked before reporting runtime compatibility.

## Real gameplay tests still required

- World migration and persistence of all nine physical instruments, ACL owner/delegates, alarm latches, historian, physical cables and Redstone state.
- Actual HBM RBMK console behavior: 225 cell map, six screens, manual vs automatic rods, native AZ-5, 20-block gating and invalid/missing entities.
- Live client/UI smoke tests at multiple GUI scales and four orientations, EN/PT language switching, multiplayer players with each role, Forge server restart.
- Shaders: Complementary Reimagined via Oculus and Embeddium vs without shaders. 10/100/500 control-room instrument FPS/tick/VRAM stress test.
- Sustained 3-hour historian size/tick profiling, loss-of-signal alarm and Redstone transitions.

## Unfinished original-scope work

- Complete modular multiblock industrial wall panel editor; 3D animated individual industrial levers/keypads and configurable connected control-room monitors.
- General PLC-style control scripts and authenticated industrial radio/cross-dimensional network. Current automation is deliberately restricted to physical alarm-to-Redstone.
- Dedicated native HBM 7x7 graphics editor and radio-torch programming. IED's radio integration remains passive so arbitrary channels cannot receive unsafe command strings.
- Role directory with username lookup instead of exact UUID input, and full multiplayer security/performance certification.
- Real gameplay verification of all functions, GUI scaling, shaders and dedicated integrated Minecraft server runtime.

**Release gate:** CI passes do not imply all requirements are completed. Do not tag or merge the experimental candidate into stable as though it is the final full IED-ICS.

## Runtime integration validation findings (2026-12-14)

- Standalone IED development Forge server booted successfully in the dedicated-server smoke workflow.
- The first attempt to load the official production HBM beta2 JAR into ForgeGradle's development `runServer` failed before world initialization with HBM's `LevelImpactMixin` failing to resolve `@Shadow f_46425_` in official-named `net.minecraft.world.level.Level`. This is a development/production remapping mismatch candidate, **not evidence that the IED-ROR bridge was executed or tested in game**.
- The development smoke workflow is now intentionally standalone-only. A new independent `ied-ics-production-hbm-smoke.yml` installs the actual official Forge 47.4.28 server from the Forge Maven, installs the official distributable IED JAR + HBM v0.3.0-beta.2 and Architectury Forge 9.2.14, then checks for an actual `Done (...)` server ready marker. This test must pass before claiming combined runtime compatibility.
- JAR compile and JUnit checks passed (GitHub Actions run `49342342987`, artifact `16785287013`). HBM API bytecode contract passed (run `49342343230`). Neither test verifies shader FPS, in-world interaction, owner/group bypass or gameplay behavior.
