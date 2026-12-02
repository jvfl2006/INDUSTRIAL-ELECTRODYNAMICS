# IED cable acceptance bench (Minecraft 1.20.1)

Use a disposable creative world with cheats and PG overheating enabled; use a survival test entity for contact, not a real-world experiment. All electrical values below are game-only. No test requires breaking an existing installation. /ied cables reports the eight nearest loaded IED cable midpoints within 128 blocks: length, temperature, profile R, solver R, insulation state, instantaneous signed current/drop and instantaneous loss. /ied contacts reports active contacts, ports and accumulated solved energy. Commands require permission level 2.

## Bench 1: DC reference

Place a programmable source, a known resistive load (PG resistor), and the two cable runs. Set both to the same cable model. Place terminals 10 m apart (use reported length, not nominal span). Set load to 1 ohm, source internal resistance to 0.5 ohm; configure source:
```
/ied source X Y Z dc 24 0.5 100
/ied source X Y Z on
/ied cables
```
Expected for equal 10 m conductors at 20 C: I=24/(0.5+1+2R); voltage drop per cable=I*R; power per cable=I^2*R. Use actual lengths and temperatures when calculating. Repeat for all four profiles. Reference R per 10 m: 0.06896, 0.010775, 0.002462857, 0.001175 ohm respectively. No-load voltage is not proof of current delivery.

## Bench 2: topology and heat
- Two identical cables in parallel between the same terminals, if permitted by placement; otherwise use two equivalent branches via relays. Current splits equally when branch resistance is equal. KCL: source current equals sum of branch currents. For unlike parallel cable sections, current ratio equals inverse resistance ratio including relay/contact R.
- Two cable segments in series via a relay. Heat one; check that source current decreases at fixed supply voltage, and profile and solver R agree within about 0.1% plus display rounding. Inspect both cold and hot segments.
- Compare a 2.5 mm² cable with 70 mm² copper at comparable length and temperature. Thinner cable should dissipate more per metre at equal current. Do not compare heat at fixed voltage without accounting for current changes.
- Overload insulated 16 mm² cable in a disposable circuit by increasing game source voltage or reducing game load while respecting source trip settings. Record temperature and failure at 90 C. After cooling, the FAILED state must persist; save/reopen world to confirm. Overheating is provided by PG; this is a game calibration, not a thermal certification.

## Bench 3: AC
Configure /ied source X Y Z ac 24 60 0 0.5 100, then on. Use IED instruments for RMS. A purely resistive load has I_RMS=24/(0.5+Rload+Rout+Rreturn) and average wire loss I_RMS^2 R. /ied cables shows instantaneous values, not RMS. This stage does not implement cable inductance/capacitance.

## Bench 4: electrocution (game entities)
- Verify with /ied contacts. Use survival entities on a conductive return path and a grounded game source, not creative/spectator.
- De-energized bare cable: no sustained solved contact energy.
- Energized bare cable, grounded source and grounded entity: contact branch and positive solved energy; source current may increase.
- Floating source, one contacted pole, no other return: no sustained energy in the ideal circuit; any other earth path invalidates this test.
- Two different poles touched without ground: closed contact path, positive solved energy.
- Intact insulated cable, midspan contact only: no contact branch. Do not touch terminals. Repeat after insulation FAILED; contact should become eligible.
- Repeat with game PPE, wet entity, and a second entity. Compare contact energy and damage independently. Use an empty world to isolate other contacts.
- Test near span endpoints and in the middle of the sag. Current conventional contact adapter uses nearest endpoint as an approximation. Routed wire contact is not covered by this hanging-wire test.

## Bench 5: regression and persistence
Save/reload, unload/reload chunks, cut cables with cutters, break a terminal, use a transformer and a protection device in the same circuit, then test a converter and an old PG cable in a mixed circuit. Inspect for ghost current, missing wires, duplicate damage or failed reconnection. Repeat using a dedicated server where possible. Record build version, wire ID, length, temperature, voltage/current, /ied cables output, /ied contacts output and logs on failure.

Automated JUnit tests cover profile formulas, resource agreement, resistive solver circuits, parallel current sharing, series resistance change, sampled sinusoidal RMS, and ideal passive contact branches. They do not execute live Forge entity contact, Mixin application, optimized line aggregation or world persistence; these require the acceptance bench above.
