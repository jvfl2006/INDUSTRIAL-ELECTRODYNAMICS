# Changelog

## Alpha 7 — build 128.1 candidate (clean 127.1 baseline)

- Client-only IED cable render-distance override using effective chunk distance and existing geometry-aware bounds; retain upstream hanging cable LOD.
- Add visibility geometry regression tests and document reproduced long-distance failure and acceptance gates.
- Persistent unloaded component/thermal/protection simulation, expanded server tracking and Distant Horizons support are not implemented in this candidate.
- Rebuilt directly on build 127.1; only selected cable visibility and build-system changes carried forward. Client acceptance and CI pending.

## Alpha 7 — development builds 124–127 (pre-alpha reliability audit)

- Lead-acid discharge: remove uncalibrated direct overcurrent/pulse damage; retain physical energy, thermal and chemical accounting and failure criteria.
- Separate recoverable numerical battery isolation from irreversible physical failure; creative reset after disconnecting all cables.
- Correct variable-step and offset frequency measurement, uniform trace handling, invalid measurement windows and stale data.
- Validate source settings and battery commissioning; improve cable initialization and contact cleanup across topology changes.
- Conservatively debit unresolved converter export reservations, reject invalid charger inputs and preserve distinct unresolved energy counters; improve converter and protection cooling.
- Add 14 regression tests across builds 125–127, including native Power Grid MNA battery and DM-300 circuits, in addition to build 124 regressions.
- [CI build 127.1](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/47231612207) succeeded, including packaged JAR and asset checks. In-game acceptance remains pending.

## Alpha 7 — development build 123.1 (DM-300)

- Portable DM-300 clamp multimeter with solver-derived readings, physical probe branches, True RMS and electrical diagnostics.
- Live held-item LCD, configurable HUD, 3D test leads and animated clamp.
- Connection lifetime and measurement validation revisions; localized in-game help.
- Compact held-item pose, 12-position rotary selector, selectable subfunctions, active-sector markings, mode-specific connection instructions and ratings.
- NCV, inrush and simultaneous three-phase analysis are not yet implemented.
- [CI build 123.1](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/47227510124) succeeded; full in-game validation remains pending.

## Alpha 7 — 0.5.0-alpha.7-tesla, build 114 baseline

Development snapshot through commit `d1fb5e5e6e07`. This consolidates feature families for closed testing, not a claim of completed independent validation.

- Modular Tesla coil, high-voltage/discharge and contact work.
- Industrial cable profiles, connectors and insulation-state migration.
- Extended infrastructure, resistors and equipment assemblies.
- Inherited rectifiers, averaged inverters, protection and three-phase diagnostics.
- Configurable lead-acid construction, materials, layout and metrics; powered CC/CV bench charger and creative commissioning.
- CI build 114 succeeded. In-game independent testing pending.

## Historical development log

# 0.4.0-alpha.2 — Heavy grid integration
- Independent modular windings, closed magnetic paths in three dimensions, passive shared coupling and approximate saturation.
- Bus junctions and automatic connections, ground meshes, MV/EHV variants and linked pilot protection.
- Dedicated three-phase source, configurable pi line and ganged breaker.
- Animated contact states, 3D procedural arc channels, environmental effects and game contact loads, PPE and damage types.
- Native cable tags and compatibility, additional models, localization, tests.
- Legacy transformer retained. See docs/ALPHA-0.4.0-alpha.2.md for test protocol and explicit limitations.

# 0.2.2 — Reactive initialization hotfix
- Guard absent initial history during superclass circuit construction.
- Restore complete saved reactive history after configuration is applied, before the next solve.
- Retain trapezoidal equations and existing block IDs. World-load validation pending.

# 0.2.1 — Reactive physics correction
- Replace Power Grid CR/LR series models in IED industrial blocks with local trapezoidal Norton companions; no global solver patch.
- Remove per-substep artificial state leakage. Persist both history variables; migrate existing saved charge/current.
- Add discrete energy balance, ideal LC, frequency response and step-size-change regression tests.
- Existing block IDs, instruments, menus and commands unchanged. Validation in Minecraft pending.

# Changelog

## 0.2.0 — Industrial laboratory
- Native source configuration screen, server-validated apply, editable AC/DC, output, voltage, frequency, phase, resistance and peak trip; live measured values.
- Industrial capacitor and reactor using Power Grid series CR/LR solver models; configuration and stored state in NBT.
- Independent voltage/frequency multimeter, series RMS ammeter and voltage oscilloscope with solver-sampled trace.
- Distinct custom block geometry using vanilla textures; English and Brazilian Portuguese UI labels.
- Existing source ID and command syntax preserved. No duplicated resistors or small PCB capacitors.
- 0.1.0: user validated initialization hotfix, 24/48 V DC, trip, AC 1/50/59/60 Hz on 10-ohm load. 60 Hz required saved multiTicks configuration.
- 0.2.0 integration and game startup pending validation.


## 0.1.0 — Programmable Source
- Bloco de laboratório conectado ao solver Power Grid por ProvidedVoltageSourceCoupling.
- Configuração CC/CA por comandos, resistência interna, fase inicial, bloqueio por amostragem insuficiente e disparo de pico.
- Leitura RMS e potência por janela de amostras do solver.
- Modelo de bloco e nomes EN/PT-BR; configuração NBT.
- Sem GUI, limitação CV/CC, transformador novo ou osciloscópio nesta compilação.
- 0.0.1 aprovada pelo usuário; 0.1.0 aguarda CI e validação no jogo.


## 0.0.1 — Foundation
- Estrutura inicial Forge e dependências versionadas.
- Modelo de referência de tensão CC/CA e acumulador de medições RMS/potência/energia.
- Testes JUnit para sinais de referência.
- Documentação, roadmap e protocolo de aceitação.
- Nenhuma alteração da rede Power Grid e nenhum bloco novo nesta versão.
- Build e execução no Minecraft dependem de validação.

