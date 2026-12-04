# Industrial Electrodynamics

**Experimental electrical and electromechanical simulation for Minecraft Forge 1.20.1.**

![Minecraft 1.20.1](https://img.shields.io/badge/Minecraft-1.20.1-green) ![Forge](https://img.shields.io/badge/Forge-47.4.28-orange) ![Status](https://img.shields.io/badge/Status-Closed%20Alpha-yellow)

Industrial Electrodynamics (IED) is an educational laboratory and industrial power-system addon for Create: Power Grid. It explores circuit physics, electrical instrumentation, configurable power equipment and electromechanics through Minecraft. Reproducible tests and independent technical criticism are essential.

## Closed-alpha testing — start here

**Current main development version: build 128.1**, rebuilt directly from build 127.1.

[Build 128.1 — Actions](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/47418516461) · [Source](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/tree/b83a40f1a23109b5777f6087a16309fe9d39b09d) · [Installation](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/b83a40f1a23109b5777f6087a16309fe9d39b09d/docs/INSTALLATION.md) · [Changes and test gates](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/b83a40f1a23109b5777f6087a16309fe9d39b09d/docs/LONG_DISTANCE_GRID.md).

The new build contains the selected cable visibility fix and build-system correction, with no remote-testing addon or Supabase connection. CI and client validation are pending; until they pass, use the [previous tested build 127.1](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/47231612207/artifacts/15785094226). Persistent simulation in unloaded chunks and Distant Horizons compatibility remain planned, not implemented.

The active source branch is [alpha7-tesla](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/tree/alpha7-tesla). The default branch is the landing page and historical source. Logical build numbers are separate from GitHub Actions run numbers.

The active branch includes programmable AC/DC sources, passive components, block instruments, the portable DM-300 clamp multimeter, transformers, three-phase equipment, power conversion, protection, cable profiles, infrastructure, lead-acid battery construction and charging, and modular Tesla coils with experimental discharge models.

These are game-scale models, not a certified engineering or electrical-safety simulator. Use a separate test world and matching versions. Keep backups. No public redistribution is authorized; project license is pending. IED is independent of the third-party dependency authors.

## Repository layout

- `main`: historical source snapshot and project landing page.
- `alpha7-tesla`: current development and closed-alpha documentation.
- `alpha6-development` and `develop`: earlier development branches, retained for reference.

For the original default-branch README, see [historical revision](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/76c7b832cec6a8b522b32fc83e9b3b48bc7f7273/README.md). The documents on this branch describe older snapshots; use the linked active-branch guides for testing.
