# Lead-acid visual inspection
The Plates tab now shows the real occupied footprint of the first deck, and Inspect shows a selectable deck, series/string identity, cell cross-section and paged magnification. Copper lines are schematic rectilinear connections, not physical crossing clearance. All temperature, SOC, SOH and damage data remain pack-wide; independent chemistry and liquid loss are not modeled. Fill in the drawing represents the configured electrolyte percentage, not measured liquid height. Extreme cell counts may require inspecting a numbered cell or magnifying plates. No changes to the battery solver.

## Visual case variants
All six sizes have four generated world models per section: open/sealed and normal/reversed. The case is an empty shell before assembly, with a terminal support beam; the closed lid and darker shell appear once assembly succeeds. Positive insulation is red and negative insulation is black; contact metal stays silver. Draft save and assembly update the state, and periodic reconciliation handles older saves and reloaded sections. Collision volumes remain the existing enclosure reservation; the open interior is visual, not walkable. Inventory icons represent the empty case.
 
## Manual acceptance checks
1. On each of the six case sizes, change series, parallel, width, height, plate count, thickness, separator and electrolyte fill. Switch the main preview between plan and section; Inspect should track the current design without saving.
2. Select compartments, inspect another deck, and magnify dense plate stacks. Moving a cell in Layout should move its footprint and series links in Inspect. Cross-section horizontal scale is expanded for readability.
3. Save a reversed draft, then assemble with adequate material. The red and black terminals should exchange positions; no draft edits should remain possible after assembly.
4. Quit/reload, rotate placement in all four directions, and break/re-place a configured case. Verify restored NBT, electrical polarity and the sealed model. Confirm no extra circuit nodes on sections and no changes to energy accounting.
5. Inspect a charged, discharged and damaged battery. Pack-wide telemetry should update, and disconnected electrical values should display -- rather than a misleading zero.
