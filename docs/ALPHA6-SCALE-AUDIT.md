# Individual equipment scale audit — alpha.6

Dimensions in occupied blocks, width × height × depth. These are gameplay envelopes, not certified physical engineering dimensions. Industrial devices are not enlarged uniformly. Legacy placements retain their previous state and wire positions; newly placed industrial variants use the larger cabinet.

## Alpha.6 equipment, including revised existing three-phase blocks

| Registry ID | New placement | Classification and decision |
|---|---|---|
| three_phase_test_source | 3×3×2 | Heavy programmable supply: control bay, bus/power modules, rear cooling; explicitly not a mechanical alternator. |
| three_phase_line | 2×2×1 | Lumped RLC line simulator, separate filter modules; not a literal transmission line. |
| three_phase_breaker | 3×3×2 | Three power-pole bays, control and service area. |
| three_phase_star_board | 1×1×1 | Passive terminal wiring board; remains a local junction, not a machine. |
| three_phase_delta_board | 1×1×1 | Passive six-terminal wiring board. |
| rectifier_single_phase | 1×2×1 | Compact power electronics cabinet. Complete inventory silhouette. |
| rectifier_three_phase | 3×3×2 | Heavy bridge conversion cabinet, full front cooling deck and rear cooling. |
| inverter_single_phase | 1×2×1 | Compact electronic drive cabinet. Complete inventory silhouette. |
| inverter_three_phase | 3×3×2 | Heavy electronic drive, distinct blue chassis and power-module bays. |
| industrial_fuse | 1×1×1 | Replaceable cartridge, intact and blown models. |
| thermal_magnetic_breaker | 1×1×1 | Low-voltage bipolar protective component, not HV switchgear. |
| residual_current_breaker_2p | 1×1×1 | Compact bipolar differential device. |
| residual_current_breaker_4p | 1×2×1 | Four-pole industrial panel, not a substation breaker. |
| voltage_protection_relay | 1×1×1 | Local monitoring and protection. |
| thermal_overload_relay | 2×2×1 | Industrial three-phase direct-current-path overload assembly; larger power bay. |
| phase_monitor_relay | 1×2×1 | Four-pole monitoring/protection panel. |
| surge_protection_device | 1×1×1 | Low-voltage replaceable shunt, distinct from HV arrester. |

## Legacy devices reviewed; no forced geometry migration in this pass

| Registry ID | Current envelope / intended role |
|---|---|
| programmable_source | 1 cell: bench AC/DC supply, stays compact. |
| industrial_capacitor | 1 cell: individual capacitor unit; a bank is built from units. |
| industrial_reactor | 1 cell: individual reactor, bench component. Larger power reactor is a separate future machine. |
| multimeter | 1 cell: bench instrument. |
| ammeter | 1 cell: bench instrument. |
| oscilloscope | 1 cell: bench instrument. |
| transformer_compact | 1 cell: small transformer, stays small. |
| transformer_controller | 1 cell: control of existing user-built variable-size transformer. |
| transformer_supervisor | 1 cell: monitoring, not transformer body. |
| linked_primary_coil | 1 cell: repeatable winding element. |
| linked_secondary_coil | 1 cell: repeatable winding element. |
| module_core_straight | Repeatable 1 cell core segment. |
| module_winding | Repeatable 1 cell winding. |
| module_secondary_winding | Repeatable 1 cell winding. |
| module_tank_panel | Repeatable 1 cell enclosure panel. |
| module_radiator | Repeatable 1 cell radiator. |
| module_bushing | Repeatable 1 cell functional conductor. |
| module_base | Repeatable 1 cell structural part. |
| module_stator | Repeatable 1 cell structural motor segment. |
| module_rotor | Repeatable 1 cell structural motor segment. |
| module_bearing | Repeatable 1 cell bearing. |
| module_busbar | Repeatable 1 cell conductor. |
| module_frame | Repeatable 1 cell structural frame. |
| hv_busbar | 1 cell conductor segment, expandable by chaining. |
| hv_aluminium_busbar | 1 cell conductor segment, expandable by chaining. |
| hv_busbar_junction | 1 cell junction. |
| earth_mesh | 1 cell mesh section, expandable by adjacency. |
| hv_ground_rod | 1 cell contact point; grounding redesign separate. |
| hv_pilot_relay | 1 cell control relay. |
| hv_overcurrent_relay | 1 cell protection relay; does not need giant switchgear housing. |
| mv_bushing | 1 cell feedthrough; appropriate for modest clearances. |
| hv_bushing | 1 cell currently; candidate taller 1×3×1 assembly. |
| ehv_bushing | 1 cell currently; candidate taller 1×5×1 assembly. |
| hv_anchor | 1 cell currently; candidate 2×2×1. |
| ehv_anchor | 1 cell currently; candidate 3×3×1. |
| hv_suspension | 1 cell currently; candidate lengthened 1×3×1 insulator string. |
| hv_post_insulator | 1 cell currently; candidate 1×3×1. |
| ehv_post_insulator | 1 cell currently; candidate 1×5×1. |
| hv_breaker | 1 cell currently; candidate 3×4×2 single-pole installation. |
| ehv_breaker | 1 cell currently; candidate 4×6×3 single-pole installation. |
| hv_disconnector | 1 cell currently; candidate 4×3×2 single-pole installation. |
| ehv_disconnector | 1 cell currently; candidate 6×5×3 single-pole installation. |
| hv_earth_switch | 1 cell currently; candidate 3×3×2. |
| hv_arrester | 1 cell currently; candidate 1×3×1. |
| hv_current_transformer | 1 cell currently; candidate 2×3×2. |
| hv_voltage_transformer | 1 cell currently; candidate 2×3×2. |
| tower_column | Repeatable 1 cell structural segment. |
| tower_crossarm | Repeatable 1 cell structural segment. |
| tower_brace | Repeatable 1 cell structural segment. |
| tower_foundation | Repeatable 1 cell foundation segment. |

Legacy HV/EHV dimensions above are proposed, NOT implemented. Scaling these requires redesigning exposed contact reach, corona, gap scans, mechanical blade pivot and arc endpoint coordinates. Merely wrapping the existing single-pole block in a decorative giant cabinet would undermine the electrical mechanics.

## Current implementation boundaries

- The eight new industrial cabinet families have real occupied cells, placement clearance checks, section teardown and full-size inventory models. The existing compact single-phase converters retain their two occupied cells and get full silhouette item models.
- All external electrical terminals are still in the controller cell. Cabinet service bays are not independent electrical endpoints; no decorative fake terminals. Distributed physical terminal ports are a separate task if required for clearances/wiring.
- No change to circuit topology or electrical rating. The existing compact placements should be picked up and placed again to obtain new geometry; no automatic growth around existing structures.
- Visual verification in the game, collision/placement across chunks, and interaction with Create wrenches remain acceptance tests.
