# Industrial Electrodynamics

**Experimental electrical and electromechanical simulation for Minecraft Forge 1.20.1.**

![Minecraft 1.20.1](https://img.shields.io/badge/Minecraft-1.20.1-green) ![Forge](https://img.shields.io/badge/Forge-47.4.28-orange) ![Status](https://img.shields.io/badge/Status-Closed%20Alpha-yellow)

Industrial Electrodynamics (IED) is an educational laboratory and industrial power-system addon for Create: Power Grid. It explores circuit physics, electrical instrumentation, configurable power equipment and electromechanics through Minecraft. Reproducible tests and independent technical criticism are essential.

## Latest development — build 137.1 candidate

[Current source](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/tree/67c4fd87118dcb0ca3b1c73ce654964986cbd823) · [Build 137.1 CI](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/47416885411) · [Long-distance grid design and test gates](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/675f63fcf1ce3bcb7d3ace5c2d3d5b26880b7543/docs/LONG_DISTANCE_GRID.md).

This candidate changes client cable visibility only. Build 136.1 was blocked by an external Maven HTTP 502 during dependency resolution; build 137.1 excludes Log4j metadata from that mirror. CI and graphical validation are pending; persistent unloaded electrical/thermal components, expanded server tracking and Distant Horizons remain open. The optional Laboratory is not required for normal play. The recommended closed-alpha installation remains 127.1 until a replacement is validated.

## Closed-alpha testing — start here

> **Recommended closed-alpha baseline: build 127.1 (pre-remote-laboratory).**
> [Download build 127.1](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/47231612207/artifacts/15785094226) · [Pinned source](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/tree/de491ca1d8254c5f58846d772d519dabb8fe9700) · [Installation guide](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/de491ca1d8254c5f58846d772d519dabb8fe9700/docs/INSTALLATION.md)
>
> Builds 128 onward are internal development/testing builds and are not recommended for ordinary testers at this time. The optional IED Laboratory addon and remote-testing infrastructure are experimental; do not install them for ordinary play. A successful CI run does not constitute a stable public release. Build 127.1 is the recommended pre-laboratory baseline, not a guarantee of bug-free gameplay.

**The current development branch is [alpha7-tesla](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/tree/alpha7-tesla).** This default branch contains an older implementation; it is not the current test source.

The recommended pre-laboratory test build is **Alpha 7, build 127.1**, from commit [de491ca1d825](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/commit/de491ca1d8254c5f58846d772d519dabb8fe9700). CI completed successfully; full independent physical and in-game validation remains pending.

| Resource | Purpose |
| --- | --- |
| [Build 127.1 — Actions](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/47231612207) | Download the recommended pre-laboratory JAR while available |
| [Installation](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/de491ca1d8254c5f58846d772d519dabb8fe9700/docs/INSTALLATION.md) | Exact dependencies and setup |
| [Component guide](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/de491ca1d8254c5f58846d772d519dabb8fe9700/docs/COMPONENTS.md) | Current equipment and development notes |
| [Physics reference](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/de491ca1d8254c5f58846d772d519dabb8fe9700/docs/PHYSICS.md) | Equations, model assumptions and numerical boundaries |
| [Test protocol](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/de491ca1d8254c5f58846d772d519dabb8fe9700/docs/TESTING.md) | Reproducible circuits with theoretical references |
| [Changelog](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/de491ca1d8254c5f58846d772d519dabb8fe9700/CHANGELOG.md) | Development history |
| [Roadmap](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/de491ca1d8254c5f58846d772d519dabb8fe9700/docs/ROADMAP.md) | Planned work |
| [Report an issue](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/issues/new/choose) | Bugs, physical discrepancies and suggestions |

**Recommended baseline artifact:** `industrial-electrodynamics-0.5.0-alpha.7-tesla-dev.127.1-47231612207-1`. Open the Actions run, sign in with repository access if required, download the artifact ZIP and extract the JAR. The artifact is retained until March 3, 2027 (unless removed earlier). This is a development build, not a published release.

The active branch includes programmable AC/DC sources, passive components, block instruments, the portable DM-300 clamp multimeter, transformers, three-phase equipment, power conversion, protection, cable profiles, infrastructure, lead-acid battery construction and charging, and modular Tesla coils with experimental discharge models.

These are game-scale models, not a certified engineering or electrical-safety simulator. Use a separate test world and matching versions. Keep backups. No public redistribution is authorized; project license is pending. IED is independent of the third-party dependency authors.

## Repository layout

- `main`: historical source snapshot and project landing page.
- `alpha7-tesla`: current development and closed-alpha documentation.
- `alpha6-development` and `develop`: earlier development branches, retained for reference.

For the original default-branch README, see [historical revision](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/blob/76c7b832cec6a8b522b32fc83e9b3b48bc7f7273/README.md). The documents on this branch describe older snapshots; use the linked active-branch guides for testing.
