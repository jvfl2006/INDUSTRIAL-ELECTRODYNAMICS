# Build 131: modular DC machine port

Reference source: https://github.com/patryk3211/PowerGrid/tree/f2f987df6a6f6abda3be8473cd0c2bea1660337e
Reference binary: Power Grid 0.6.2, Minecraft 1.20.1; Ponder generator_1/2/3, generator_clutch, generator_winding, parallel_generator_winding, generator_housing, carbon_pile and rheostat.
Reference example assemblies: https://createmod.com/schematics/create-power-grid-electricity-generator and https://createmod.com/schematics/power-generator-from-power-grid.

## Required playable scope (not yet registered)
- generator_clutch: Create kinetic interface, generator AND motor modes, redstone coupling, stress and telemetry.
- generator_induction_rotor and generator_large_induction_rotor: modular shaft, magnetic field collection, animated models.
- generator_commutator and generator_vertical_commutator: two electrical output terminals, aggregate field/resistance, shared assembly source.
- winding and copper_coil item: right-click two Create shafts with the coil to construct the stator; RL impedance, temperature and series wiring.
- generator_housing and vertical_generator_housing: connect windings around corners.
- Device Connector: connect the winding and commutator to native IED cables; reuse native terminal/connector infrastructure where appropriate.
- rheostat: kinetic variable resistance for self-excitation control.
- carbon_pile_coil and carbon_pile: variable resistance from excitation current; coal block stack and trim setting; automatic voltage regulation.
- textures, meshes, sounds, recipes, tooltips, Ponder structures/scenes, Creative entries and display integration.

## Acceptance
External DC excitation; correct polarity and reversal; open-circuit vs loaded voltage and reaction torque; self-excitation with residual magnetism and correct feedback; adjustable rheostat; automatic carbon pile regulation; modular length and both rotor sizes; both orientations; motor mode; redstone clutch; save/reload and chunk boundaries; no Power Grid classes/runtime; regression against native baseline; Forge/Create CI and in-world tests.

## Initial implementation notes
Solver coupling and rotor contract, standalone excitation helpers, and the Create segmented rotor behavior are staged. Block registration, native terminal/solver lifecycle, winding construction, clutch block and controls, visuals/audio, hazard effects and regulation remain unimplemented. Original rotor settings are provisional constants. The original client audio, entity collision damage and legacy electric sync hooks are deliberately not copied into this first mechanical stage. Review original topology rebuild and unit scaling before world activation.

## Stage 2
The clutch block and block entity are relocated with native registration injection; not registered yet. Original stress impact constants are provisional and the UI uses a generic Create icon until original icons are ported. Rheostat and carbon-pile mathematical primitives and tests are staged; no world electrical branches yet. Apache-2.0 and upstream NOTICE verified and retained in solver-lab; asset-specific provenance must be maintained when importing assets.

## Stage 3
Staged both housing classes, winding connection and field-provider contracts, and both rotor sizes with 4/12-position field sampling. No registration or playable generator yet; rotor placement overlap checks, native persistent field sampling across unloaded chunks, electrical branches and graphics still require integration. The field provider currently samples only loaded entities; do not use it as the durable electrical authority.

## Stage 4
Detached native MNA implementations for commutator, RL winding, three-terminal rheostat and four-terminal carbon-pile regulator are now wired into the device factory. The commutator receives explicit mechanical samples; RPM/field are not restored as an active drive. New regression tests exercise solver and snapshot behavior. These types are deliberately not admitted by the world runtime until a shaft topology/terminal/ownership bridge exists. Carbon coil/gain defaults are provisional and winding thermal failure, original multi-block winding topology and visual assets are not yet integrated. No claim of in-world parity.

## Stage 5
Registered the five mechanical blocks and corresponding items, added original upstream geometry and byte-identical textures under the IED namespace, loot tables and English/Portuguese labels. Rotor rendering is temporarily static. These are experimental mechanical parts, not a complete electrical generator. No new world electrical admission or recipes yet. Asset origin: patryk3211/PowerGrid, pinned revision above, Apache-2.0; JSON namespace references adapted. CI correction: generator numeric helper renamed to avoid inherited method shadowing; subsequent attempt was blocked by HTTP 429 from Maven Central.

## Stage 6: experimental full circuit path
All core electrical blocks registered and admitted by the native device factory, with native cable terminal geometry. A resident assembly bridge samples one commutator per shaft, feeds field/RPM/inertia and returns torque. Unloaded/ambiguous assemblies produce no generated EMF. Original winding resistance 7.5 ohm, carbon coil 50 ohm, gain 10 and 20 ohm per stack section (max five). Rheostat arm and trim have provisional sneak-use controls. Copper coil is a direct-placement winding block item; native IED terminals replace the device connector. Electrical models are temporary, not upstream art. Original winding multi-block placement, series housing wiring, kinetic rheostat, multi-commutator aliases, animation/audio, recipes, Ponder and thermal failures remain incomplete; no in-game validation yet. Do not treat this as upstream feature parity.

## Stage 7
Added two-shaft coil construction, persistent winding-series and housing-corner contacts, a native housing device, animated rotor renderer, basic IED recipes, and controller inertia rebuild reset. Housing wrench rotation is temporarily blocked to preserve terminal identity; break and replace to change orientation. The coil placement uses server-side prevalidation but still requires in-world protection and placement regression tests. Current winding model is block-segment based, not the full original multipart geometry. Original commutator/clutch renderers, sound, Ponder, thermal failures, Create-driven rheostat, and exact upstream multi-commutator alias behavior remain to be validated or implemented.

## Stage 8
Registered native device connector with an internal persistent contact to the selected adjacent terminal, shaft-driven rheostat adjustment from resident Create shafts, original commutator and clutch partial renderers, generator loop audio, original regulator/commutator block models, and a native illustrative Ponder storyboard. Existing shaft assembly still supports one commutator only; no phantom generation when the shaft is unloaded. The rheostat uses adjacent shaft speed rather than a full Create kinetic block entity and does not yet support sequencer instructions. Original winding artwork is imported but some visual geometry remains provisional; thermal destruction, exact stress/energy unit calibration and original Ponder scene parity remain open. No in-game tests performed.

## Consolidated test candidate
Version 131.0 and CI packaging added. Native full circuit regression covers external excitation, armature load, torque and no saved RPM after reload. Packaging verifies generator registry inventory and no original Power Grid class namespace. This is an experimental build; do not use an irreplaceable save. The remaining limitations recorded above are intentional, not parity claims.

## 131.1 modular excitation correction
Observed in game: connecting both cables to a single visible winding energized only that section. The old topology was a straight chain with individually exposed taps, and did not group neighboring winding rows or correctly treat housings as group adapters. The new graph groups compatible series sections through straight/lateral adjacency and reciprocal housing faces, then connects each real RL section once in deterministic series order. Two Generator Device Connectors attached anywhere to the group select the two ends (normal right click = A, sneak right click = B). No direct new cable taps on series sections; preexisting direct taps are preserved for removal, not silently rerouted. Disconnect old excitation cables before retesting. Each section retains 7.5 ohms and its own solved current; use about 7.5 V per section for 1 A. Models use original winding texture and continuous geometry, connectors have distinguishable lugs; isolated winding retains two terminals. Automated tests cover multiple rows, corners, connector placement at interior, order independence, source current, save/restore and splitting. Client-side appearance and placement still need in-game verification. Housing geometry is still provisional and placement orientation must be compatible.
