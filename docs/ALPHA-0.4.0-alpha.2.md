# Heavy grid alpha.2 — acceptance protocol

This build changes circuit topology. Back up the world; use a disposable creative
test world. Forge 1.20.1 + Power Grid 0.6.2. Do not mix client/server versions
(network protocol 7). Nothing in this mod is an electrical safety specification.

## Independent transformer
Use the NEW supervisor and primary/secondary linked coils (legacy controller
still exists). Build one closed magnetic loop of 8–124 cells with exactly two
neighbors per cell. Each coil must follow a straight segment and its arrow
determines polarity. Horizontal and nonplanar paths are accepted. Put a single
supervisor beside one segment. Up to 16 coils, at least one of each type.
Configure group turns before wiring. Connect the individual copper terminals:
series aids/opposes depending on direction; parallel only equal voltage/polarity.
The supervisor has no visible power terminal. Verify no-load, loaded, reverse
power, energy, core knee, removal and chunk unload/reload. Disconnect and
discharge before modifying geometry or settings.

## Grid and protection
Verify straight bars and 4-way junctions connect ONLY aligned physical ends,
including rotating/removing/reloading. Ground mesh must connect to earth rods.
Compare MV, HV and EHV hardware. Use the CT secondary circuit for the pilot relay;
link relay to target breaker using protection link tool. Test trip, latch, reset,
opening under load and animation frames. Check CT burden remains in circuit.
Verify source, conductor and load current agree and loss is nonnegative.

## Three phase
A/B/C phase-to-neutral test source, shared trip latch. Set voltage as phase RMS,
not line-to-line. Wire phase-preserving to the eight-terminal pi section and
ganged breaker; connect N explicitly. Test balanced and unbalanced loads,
neutral current, phase order, per-pole trip, and cascaded RLC sections.
Pi sections model configurable per-length series R/L and two shunt C/2 per
phase to neutral. They are explicit lumped approximations, not automatic
distributed parameters along the native cable.

## Hazards
Test exposed terminals with grounded and floating circuits; compare dry/wet,
PPE, frequency and fault current in a disposable survival test. Observe local
switch arcs and nearby device/cable flashovers, rain, corona, thermal failure,
effects and persistence. Native bare wire contact is delegated to Power Grid;
IED adjusts native damage for PPE/wetness. IED body branches consume network
power. Native cable flashover uses a nearby endpoint electrically, not an exact
tap in the middle of the line. Ground step voltage is a simplified local game
model, not a soil field solve. Arc channel is procedural, not plasma CFD.
No full physiological model, no insulation certification, no skin effect,
mutual line coupling, radiation or realistic fault-clearing guarantee.
