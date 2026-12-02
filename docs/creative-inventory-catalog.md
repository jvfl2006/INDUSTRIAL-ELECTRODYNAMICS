# Creative inventory catalog

118 items across five tabs. Family order follows CreativeCatalog.java; existing items retained and 24 voltage-class variants added. See [substation voltage classes](substation-voltage-classes.md).

## LABORATORY

- Sources: `programmable_source`, `three_phase_test_source`
- Instruments: `multimeter`, `ammeter`, `oscilloscope`
- Bench transformer: `transformer_compact`
- Tesla coil assembly: `tesla_controller`, `tesla_base`, `tesla_primary`, `tesla_secondary`, `tesla_top`

## INFRASTRUCTURE

- Instrument transformers: `mv_current_transformer`, `hv_current_transformer`, `hv245_current_transformer`, `ehv_current_transformer`, `mv_voltage_transformer`, `hv_voltage_transformer`, `hv245_voltage_transformer`, `ehv_voltage_transformer`
- Modular transformer system: `transformer_supervisor`, `linked_primary_coil`, `linked_secondary_coil`, `module_core_straight`, `module_bushing`, `module_busbar`, `module_tank_panel`, `module_radiator`
- Legacy transformer assembly: `transformer_controller`, `module_winding`, `module_secondary_winding`
- Rotating machine modules: `module_stator`, `module_rotor`, `module_bearing`
- Machine supports: `module_base`, `module_frame`
- High voltage circuit breakers: `mv_breaker`, `hv_breaker`, `hv245_breaker`, `ehv_breaker`
- Disconnectors: `mv_disconnector`, `hv_disconnector`, `hv245_disconnector`, `ehv_disconnector`
- Earthing switches: `mv_earth_switch`, `hv_earth_switch`, `hv245_earth_switch`, `ehv_earth_switch`
- Busbars: `hv_busbar`, `hv_aluminium_busbar`, `hv_busbar_junction`
- Transmission lines: `three_phase_line`
- Bushings: `mv_bushing`, `hv145_bushing`, `hv_bushing`, `ehv_bushing`
- Post insulators: `mv_post_insulator`, `hv_post_insulator`, `hv245_post_insulator`, `ehv_post_insulator`
- Suspension insulators: `mv_suspension`, `hv145_suspension`, `hv_suspension`, `ehv_suspension`
- Strain insulators: `mv_anchor`, `hv145_anchor`, `hv_anchor`, `ehv_anchor`
- Earthing: `hv_ground_rod`, `earth_mesh`
- Lattice towers: `tower_foundation`, `tower_column`, `tower_crossarm`, `tower_brace`

## PROTECTION

- Fuses: `industrial_fuse`
- Low voltage circuit breakers: `thermal_magnetic_breaker`, `three_phase_breaker`
- Residual current devices: `residual_current_breaker_2p`, `residual_current_breaker_4p`
- Overcurrent and pilot relays: `hv_overcurrent_relay`, `hv_pilot_relay`
- Other protection relays: `thermal_overload_relay`, `voltage_protection_relay`, `phase_monitor_relay`
- Surge protection: `surge_protection_device`, `mv_arrester`, `hv_arrester`, `hv245_arrester`, `ehv_arrester`

## COMPONENTS

- Passive components: `industrial_capacitor`, `industrial_reactor`
- Copper cables: `ied_copper_2_5`, `ied_copper_16_bare`, `ied_copper_16_insulated`, `ied_copper_70`
- Aluminium cables: `ied_aluminium_240`
- Legacy cables: `heavy_copper_cable`, `insulated_control_cable`, `overhead_aluminium`
- Terminals and junctions: `ied_terminal`, `ied_junction`
- Winding connections: `three_phase_star_board`, `three_phase_delta_board`
- Rectifiers: `rectifier_single_phase`, `rectifier_three_phase`
- Inverters: `inverter_single_phase`, `inverter_three_phase`

## TOOLS

- Commissioning tools: `hot_stick`, `protection_link`
- Insulating PPE: `insulating_shield`, `insulating_gloves`, `insulating_boots`
- Arc PPE: `arc_helmet`, `arc_jacket`, `arc_leggings`
- Faraday PPE: `faraday_helmet`, `faraday_jacket`, `faraday_leggings`, `faraday_boots`

New IDs require catalog, localization, and expected-ID test updates. Keep families adjacent and variants sorted by rating. Never change a registry ID just to change a name.
