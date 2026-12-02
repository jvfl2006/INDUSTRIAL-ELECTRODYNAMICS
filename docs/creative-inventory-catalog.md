# Creative inventory catalog

94 registered items across five tabs. No registry item/block IDs, electrical values or mechanics changed. Two original tab IDs retained; three new ones added. Item display names are English; generated internal multiblock sections inherit the parent name and remain non-items.

The order below is the actual creative inventory order. Vanilla's fixed grid wraps rows automatically; families are contiguous in slot order, not forced onto separate rows. No empty padding or duplicate copies. Forge relative tab ordering is requested; other mods can still affect page placement.

## IED | Laboratory (11)

- Sources: `programmable_source`, `three_phase_test_source`
- Instruments: `multimeter`, `ammeter`, `oscilloscope`
- Bench transformer: `transformer_compact`
- Tesla coil assembly: `tesla_controller`, `tesla_base`, `tesla_primary`, `tesla_secondary`, `tesla_top`

## IED | Power Infrastructure (41)

- Instrument transformers: `hv_current_transformer`, `hv_voltage_transformer`
- Modular transformer system: `transformer_supervisor`, `linked_primary_coil`, `linked_secondary_coil`, `module_core_straight`, `module_bushing`, `module_busbar`, `module_tank_panel`, `module_radiator`
- Legacy transformer assembly: `transformer_controller`, `module_winding`, `module_secondary_winding`
- Rotating machine modules: `module_stator`, `module_rotor`, `module_bearing`
- Machine supports: `module_base`, `module_frame`
- High voltage circuit breakers: `hv_breaker`, `ehv_breaker`
- Disconnectors: `hv_disconnector`, `ehv_disconnector`
- Earthing switches: `hv_earth_switch`
- Busbars: `hv_busbar`, `hv_aluminium_busbar`, `hv_busbar_junction`
- Transmission lines: `three_phase_line`
- Bushings: `mv_bushing`, `hv_bushing`, `ehv_bushing`
- Post insulators: `hv_post_insulator`, `ehv_post_insulator`
- Suspension insulators: `hv_suspension`
- Strain insulators: `hv_anchor`, `ehv_anchor`
- Earthing: `hv_ground_rod`, `earth_mesh`
- Lattice towers: `tower_foundation`, `tower_column`, `tower_crossarm`, `tower_brace`

## IED | Protection & Control (12)

- Fuses: `industrial_fuse`
- Low voltage circuit breakers: `thermal_magnetic_breaker`, `three_phase_breaker`
- Residual current devices: `residual_current_breaker_2p`, `residual_current_breaker_4p`
- Overcurrent and pilot relays: `hv_overcurrent_relay`, `hv_pilot_relay`
- Other protection relays: `thermal_overload_relay`, `voltage_protection_relay`, `phase_monitor_relay`
- Surge protection: `surge_protection_device`, `hv_arrester`

## IED | Electrical Components (18)

- Passive components: `industrial_capacitor`, `industrial_reactor`
- Copper cables: `ied_copper_2_5`, `ied_copper_16_bare`, `ied_copper_16_insulated`, `ied_copper_70`
- Aluminium cables: `ied_aluminium_240`
- Legacy cables: `heavy_copper_cable`, `insulated_control_cable`, `overhead_aluminium`
- Terminals and junctions: `ied_terminal`, `ied_junction`
- Winding connections: `three_phase_star_board`, `three_phase_delta_board`
- Rectifiers: `rectifier_single_phase`, `rectifier_three_phase`
- Inverters: `inverter_single_phase`, `inverter_three_phase`

## IED | Tools & Safety (12)

- Commissioning tools: `hot_stick`, `protection_link`
- Insulating PPE: `insulating_shield`, `insulating_gloves`, `insulating_boots`
- Arc PPE: `arc_helmet`, `arc_jacket`, `arc_leggings`
- Faraday PPE: `faraday_helmet`, `faraday_jacket`, `faraday_leggings`, `faraday_boots`

## Adding an item

Register the item under its stable ID, insert it into the appropriate family in CreativeCatalog, update en_us and the independent expected-ID test. Place variants in ascending rated voltage, current, capacity, or section area as applicable. Do not invent a nominal rating for a component with adjustable or unspecified values. Keep legacy items clearly labeled and grouped. Catalog validation checks real DeferredRegister item IDs for omissions and duplicates each time tabs are populated. Update the test snapshot intentionally when adding or retiring items. New components (resistors, capacitor variants, batteries, fuse variants) should join existing families or a new family in the corresponding tab without adding tabs by default.
