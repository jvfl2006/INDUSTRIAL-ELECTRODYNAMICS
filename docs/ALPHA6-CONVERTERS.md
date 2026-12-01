# Alpha.6 power conversion specification

Dimensions are occupied cells (width × height × depth), not model overhang.
- Single-phase rectifier: 1×2×1; two AC, DC+/DC−; four physical diode branches; 100 A game nominal.
- Three-phase rectifier: 2×2×1; three AC, DC+/DC−; six physical diode branches; 160 A game nominal. No neutral, no hidden ground, no transformer.
- Single-phase inverter: 1×2×1; DC+/DC−, two AC terminals; configurable RMS voltage/frequency; 100 A game nominal proposed.
- Three-phase inverter: 2×2×1; DC+/DC−, A/B/C/N; configurable phase RMS voltage/frequency/sequence; 160 A game nominal proposed. Explicit neutral is not protective earth.

Rectifiers: passive diode bridge with finite forward drop/resistance and reverse leakage. Raw pulsating DC, external filter capacitor optional. Display true mean/RMS DC and AC line RMS, active output, losses, load and fault. Losses generate a game thermal index; open output on overload, reset after cooling. Input power shown as output plus measured bridge/output-branch losses (no storage inside the cabinet). No reverse breakdown model in this revision.

Inverters: averaged switching, not high-frequency PWM. No implicit transformer or boost. Maximum voltage constrained by DC bus and topology; three-phase modulation limit to be stated in panel. Need measured DC input power, bounded DC-link energy, actual solved AC output power, finite loss, current limiting, undervoltage/fault behavior and no energy creation with disconnected input or externally driven AC terminals. Model must pass power conservation and backfeed tests before game registration.

Visual: shared industrial design language, distinct AC/DC terminal color, ceramic standoffs, copper busbars inside guarded bays, removable-looking service panels, edge rails, ventilation grilles and load-related fans. Mono and tri versions have actual cabinet cells. The controller is lower left, parts occupy remaining cells. Placement fails if volume obstructed. Breaking a part dismantles assembly; parts cannot drop extra controllers. No piston movement. No cosmetic placeholder for unimplemented inverter.

Current implementation: four cabinet variants, rectifier bridge and prototype averaged inverter ports, screen and fan render. Inverters use a current-limited piecewise-linear output port, budget from previously stored energy, passive bounded DC input with reverse diode and 100 MΩ numerical reference link. No high-frequency PWM, galvanic isolation claim, or energy recovery from driven AC. Initial conversion efficiency target 94%, additional diode and curtailed energy losses. Requires solver and in-world validation. Test actual placement/removal, chunk boundaries, wire alignment, rendering, thermal trip, AC and DC readings and both polarities in-game. No release until validated.
