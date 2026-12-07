# Multichemistry construction — WIP, not a playable build

Base: generator 133.2 source on build-133.1-generator-visuals. This branch must not be released or compiled as a finished update until the acceptance checklist is complete.

## Reference provenance
Existing CSB, Saft SBM84, Samsung INR21700-50E and EVE LF280K references remain intact (see battery-core.md). Samsung is generic Li-ion, not verified NMC. Separate NMC reference: NGE NMC5, 5.45 Ah, 3.66 V, prismatic 120.6 x 12.6 x 69.1 mm, nominal energy density 105 Wh/kg, published 4000 cycles at 80% SOH: https://www.nge-tech.cn/products/cell/prismatic-nmc-cell
Toshiba SCiB 23 Ah, 2.3 V, 116 x 22 x 106 mm, approximately 550 g: https://www.global.toshiba/ww/products-solutions/battery/scib/product-next/product/cell/high-energy.html
Panasonic eneloop AA, minimum 1.9 Ah, 1.2 V, 14.5 x 50.5 mm, 27 g: https://www.panasonic.com/global/energy/products/eneloop/br/lineup/eneloop.html
HiNa NaCR32140-MP10, 10 Ah and 3 V, manufacturer product announcement: https://www.hinabattery.com/en/index.php?id=77 ; catalogue https://www.nacells.com/en/catalog/oc-product-hina-official-cell-1 . Sodium dimensions and mass are provisional catalogue estimates.
Certification example for a separate Molicel P42A reference: https://www.molicel.com/wp-content/uploads/2202-IECA1-INR21700P42A-001-Cert.pdf (IEC 62133-2:2017+A1:2021). It does not certify any IED model or the NGE cell.
Industrial lithium safety requirements: https://webstore.iec.ch/en/publication/64073 (IEC 62619:2022).
Portable nickel systems: https://webstore.iec.ch/en/publication/82493 (IEC 62133-1:2026).
All OCV tables, effective DC impedance, thermal parameters, charge envelopes, cycle/aging and abuse parameters of the new profiles are preliminary simulation estimates unless explicitly tied to published conditions. No claims of certification, safe physical pack design, or validated predictive failure thresholds. The NiCd physical envelope is provisional and needs primary-source confirmation.

## Present in this commit
- Distinct experimental chemistry profiles; no changes to original lead parameters.
- Six existing enclosure dimensions reused solely as geometry; sealed-cell formats, S/P, clearance, layout moves, copper losses, mass and volume validation.
- Independent state per series group, symmetric parallel members, conserved energy accounting; a bare pack has no implicit BMS. Protection policy is a direction-specific decision, not yet connected to a switch.
- JUnit coverage for packing, copper, group mismatch, energy accounting and protection; not yet executed.

## Release gates (unchecked means incomplete)
- [ ] Primary datasheet curves digitized, charge and aging calibrated by chemistry; verify exact cell dimensions and provenance.
- [ ] Actual Forge block registration for all case sizes and chemistries; geometry, collision, terminal positions, rotations, open/sealed models, textures and inventory icons.
- [ ] Dedicated build studio, inspect view, material deposition, layout editor, save draft, complete telemetry and cell/group inspection.
- [ ] Per-chemistry material logistics; no fake creation of energy when assembled; cells and other materials consumed atomically.
- [ ] NBT schema with group states, validated reload, break/place behavior and authoritative native solver adapter.
- [ ] Optional BMS with independently measured group voltage, directional isolation, latching, reset and dissipative balance; thermal coupling and appropriate per-chemistry failure and charging mechanisms.
- [ ] Dedicated CC/CV and nickel charge termination; finite input/output energy, configurable ratings.
- [ ] Climate sampled into persistent thermal state; no chunk-force-loading regressions.
- [ ] Lightning and protection system is a separate unfinished feature; no release claim.
- [ ] Full automated regression suite and Forge/in-game acceptance; no build before implementation complete.

## Second WIP commit
Added strict group-state NBT, materials calculations, an unregistered native floating MNA adapter, and tests for round-trip and material authorization. The adapter is not yet connected to block registration, inventory or UI. Do not confuse the isolated model with a playable battery. No tests or build executed.

## Third WIP commit
Added 42 new enclosure registrations (seven chemistry families, six sizes), a first native studio with five views, material item/catalog wiring and per-chemistry exterior model variants through existing geometry generation. New cells are manufactured gameplay components, not editable flooded electrodes. Material item icons are placeholders. The 3D appearance, screen usability, break/place projection, material transaction and all native integration remain uncompiled and unvalidated. Charger and BMS actuation, chemistry calibration, thermal coupling and lightning remain release gates.

## Fourth WIP commit
Reduced enum initializer size by reusing immutable collision envelopes, corrected creative-catalog regression fixture and item color generation. Added a first optional, inventory-funded BMS with latched next-step contactor trip and energy-accounted passive balancing. Added resident biome/rain temperature sampling (retains last sample when unloaded) and preliminary chemistry-dependent calendar and thermal effects. BMS is bidirectional isolation with manual reset, not directional FET actuation, and must be validated in-game. New battery charging equipment and lightning are not yet implemented. No compilation, tests or release.

## Fifth WIP commit
Added separate four-terminal multichemistry bench and industrial charger candidates, a common charge controller with lithium/sodium CC/CV termination and preliminary nickel constant-current delta-V/charge/time termination (no automatic float), finite input/output energy buffers and complete electrical telemetry. The nickel profile cannot infer battery temperature from the two output wires; this is not a real-world charger design. Tests are authored but not executed. Charging calibration, complete visual acceptance, native smoke tests, thermal coupling and lightning remain unfinished. No compilation or release.
