# Industrial Electrodynamics

**Experimental electrical and electromechanical simulation for Minecraft Forge 1.20.1.**

![Minecraft 1.20.1](https://img.shields.io/badge/Minecraft-1.20.1-green) ![Forge 47.4.28](https://img.shields.io/badge/Forge-47.4.28-orange) ![Java 17](https://img.shields.io/badge/Java-17-blue) ![Status](https://img.shields.io/badge/Status-Closed%20Alpha-yellow)

IED is an educational laboratory and industrial power-system addon built on Create: Power Grid. Its goal is to make electrical engineering concepts tangible through configurable circuits, instrumentation and large-scale equipment, while preserving the enjoyment of Minecraft. The project uses AI-assisted development; technical review, reproducible experiments and correction of implementation errors are central to its development.

## Start here — closed alpha

The current testing baseline is **Alpha 7, development build 114 (attempt 1 if the original run was not retried)**, from commit `d1fb5e5e6e07`. CI completed successfully; this does not establish physical accuracy or full game compatibility.

- [Build 114 — Actions](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/46967923734) (sign in; download the artifact if available and extract the JAR).
- [Installation and first circuit](docs/INSTALLATION.md)
- [Experimental test protocol](docs/TESTING.md)
- [Known issues and model boundaries](KNOWN_ISSUES.md)

Use a separate creative test world, keep backups and report the exact JAR version. Do not assume that worlds created in one experimental build can safely be opened in another.

## What is in development?

| System | Implemented families / experimental features |
| --- | --- |
| Laboratory | Programmable AC/DC and three-phase sources, resistors, capacitors, reactors, block-based voltage/frequency and current meters, oscilloscope |
| Transformers | Compact and modular assemblies, configurable windings, magnetic coupling, approximate saturation |
| Three-phase power | Star/delta boards, neutral connections, line models and diagnostics |
| Power conversion | Single/three-phase diode rectifiers and averaged inverters |
| Protection | Fuses, breakers, residual-current, voltage, overload and phase-monitor protection |
| Infrastructure | Busbars, instrument transformers, substations, towers, electrodes and cables with material/section/thermal properties |
| Energy storage | Configurable lead-acid construction, material and layout editor, diagnostics, powered CC/CV bench charger |
| High voltage | Modular Tesla coil, simulated arcs, corona, contact, insulation and grounding effects |

These features exist in the development source; their implementation and validation maturity differ. See [component guide](docs/COMPONENTS.md) and [physics reference](docs/PHYSICS.md).

## Technical approach

SI quantities, solver-derived measurements, explicit return paths, reactive companion models and finite energy budgets where implemented. IED extends the Power Grid backend rather than replacing it. Energy conservation is a validation objective, not a claim of perfect conservation in every circuit or topology change.

## Documentation

[Dependencies](docs/DEPENDENCIES.md) · [Physics](docs/PHYSICS.md) · [Components](docs/COMPONENTS.md) · [Testing](docs/TESTING.md) · [Roadmap](docs/ROADMAP.md) · [Changelog](CHANGELOG.md) · [Contributing](CONTRIBUTING.md)

Screenshots and annotated circuit diagrams will be added after the test round; see [image guidelines](docs/images/README.md).

## Build from source

JDK 17, Gradle 8.8 and the pinned dependencies are required. Use the [CI workflow](.github/workflows/build.yml) as the build reference, including electrical audio generation. Run `gradle --no-daemon clean build` after preparing the required assets. CI development versions include the workflow run number and attempt.

## Project status and safety

The repository is private during closed testing. The project license is pending; no permission for public redistribution is implied. Third-party mods are not bundled. IED is independent of the dependency authors. Immersive Engineering and HBM integration are not current requirements.

This is a game-scale educational approximation, not certified engineering, medical, electrical-safety or design software. Never use game behavior to establish real safe voltages, PPE, equipment ratings or procedures.
