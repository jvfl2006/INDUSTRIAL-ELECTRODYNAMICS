package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;

/**
 * Single source of truth for creative inventory placement.
 * Keep each family together and variants sorted by rating, capacity or size.
 * A new registered item must be explicitly assigned to exactly one family.
 * These are presentation IDs only; do not rename registry IDs to change display names.
 */
public final class CreativeCatalog {
    private CreativeCatalog() {}
    public enum Section {
        LABORATORY("laboratory", "dm300", 0x72d8f5),
        GENERATION("generation_mechanics", "generator_clutch", 0xffbd69),
        TRANSFORMERS("transformers", "transformer_compact", 0xc3a5ff),
        CONVERSION("power_conversion", "inverter_three_phase", 0x9eaaff),
        STORAGE("energy_storage", "lead_battery_compact", 0x9ade94),
        COMPONENTS("electrical_components", "industrial_capacitor", 0xffe18a),
        WIRING("wiring", "ied_copper_16_insulated", 0xe8b08a),
        INFRASTRUCTURE("substation", "hv_busbar", 0x9ab8c8),
        URBAN("urban_electrification", "urban_street_led", 0x79c9b5),
        PROTECTION("protection_control", "industrial_fuse", 0xff9b91),
        AUTOMATION("automation_control", "portable_radio_remote", 0x6ec8df),
        TOOLS("tools_safety", "hot_stick", 0xf6bbdf),
        HBM("hbm_integration", "leviathan_supervisor", 0x80b6da);
        public final String id, icon;public final int color;
        Section(String id,String icon,int color){this.id=id;this.icon=icon;this.color=color;}
    }
    static Section handbookSection(Section section){return section==Section.URBAN?Section.INFRASTRUCTURE:section==Section.HBM?Section.GENERATION:section;}
    public record Family(String label,List<String> items){public Family{items=List.copyOf(items);}}
    private static Family family(String label,String... ids){return new Family(label,List.of(ids));}
    public static List<Family> families(Section section){return switch(section){
        case LABORATORY -> List.of(
            family("Test sources", "programmable_source", "wide_span_programmable_source", "three_phase_test_source"),
            family("Measurement", "dm300", "multimeter", "experimental_voltage_recorder", "uhv_voltage_divider", "industrial_quality_recorder", "three_phase_observation_panel", "ammeter", "oscilloscope"),
            family("Current transformers", "mv_current_transformer", "hv_current_transformer", "hv245_current_transformer", "ehv_current_transformer", "lv_current_transformer", "uhv_current_transformer", "uhvplus_current_transformer", "experimental_current_transformer"),
            family("Voltage transformers", "mv_voltage_transformer", "hv_voltage_transformer", "hv245_voltage_transformer", "ehv_voltage_transformer", "lv_voltage_transformer", "uhv_voltage_transformer", "uhvplus_voltage_transformer", "experimental_voltage_transformer"),
            family("Battery experiments", "battery_core_test"),
            family("Tesla experiments", "tesla_controller", "tesla_base", "tesla_primary", "tesla_secondary", "tesla_top"),
            family("Engineering handbook", "handbook_laboratory")
        );
        case GENERATION -> List.of(
            family("Prime mover and drivetrain", "mechanical_test_drive", "create_kinetic_adapter", "mechanical_shaft", "mechanical_gearbox", "mechanical_governor", "generator_clutch", "generator_heavy_clutch", "mechanical_dynamometer"),
            family("Generator rotor and field", "generator_induction_rotor", "generator_large_induction_rotor", "generator_housing", "vertical_generator_housing", "generator_winding", "generator_copper_coil", "generator_device_connector"),
            family("DC and AC outputs", "generator_commutator", "generator_vertical_commutator", "generator_ac_pickup_single", "generator_ac_pickup_star", "generator_ac_pickup_delta", "generator_ac_pickup_star_industrial"),
            family("Field regulation", "generator_rheostat", "generator_carbon_pile_coil", "generator_carbon_pile"),
            family("Prototype machine parts", "module_stator", "module_rotor", "module_bearing"),
            family("Engineering handbook", "handbook_generation_mechanics")
        );
        case TRANSFORMERS -> List.of(
            family("Compact transformer", "transformer_compact"),
            family("Modular transformer", "transformer_supervisor", "module_core_straight", "linked_primary_coil", "linked_secondary_coil", "module_bushing", "module_busbar", "module_tank_panel", "module_radiator"),
            family("Industrial magnetic assembly", "hv_industrial_supervisor", "ehv_industrial_supervisor"),
            family("UHV magnetic expansion", "uhv_supervisor", "experimental_supervisor", "uhv_core_pack", "uhv_magnetic_volume", "uhv_winding_extension", "uhv_thermal_service"),
            family("Monumental architectural modules", "uhv_tank_cladding", "uhv_gantry_column", "uhv_cooling_facade", "uhv_service_deck"),
            family("Monumental service access", "uhv_access_ladder", "uhv_guarded_catwalk"),
            family("Compatibility", "transformer_controller", "module_winding", "module_secondary_winding"),
            family("Engineering handbook", "handbook_transformers")
        );
        case CONVERSION -> List.of(
            family("Rectifiers", "rectifier_single_phase", "rectifier_three_phase", "mv_rectifier_3k3", "mv_rectifier_6k6", "mv_rectifier_13k8", "mv_rectifier_34k5", "lab_extended_rectifier_single", "lab_extended_rectifier_three"),
            family("Twelve-pulse rectifiers", "mv_rectifier_12_3k3", "mv_rectifier_12_6k6", "mv_rectifier_12_13k8", "mv_rectifier_12_34k5"),
            family("Inverters", "inverter_single_phase", "inverter_three_phase", "mv_inverter_3k3", "mv_inverter_6k6", "mv_inverter_13k8", "mv_inverter_34k5", "lab_extended_inverter_single", "lab_extended_inverter_three"),
            family("Frequency conversion", "frequency_converter_single", "frequency_converter_three", "mv_frequency_3k3", "mv_frequency_6k6", "mv_frequency_13k8", "mv_frequency_34k5", "lab_extended_frequency_single", "lab_extended_frequency_three"),
            family("Conversion operation", "conversion_operations_console", "converter_pause_module"),
            family("HVDC stations", "hvdc_station_69kv", "hvdc_station_138kv", "hvdc_station_230kv", "hvdc_station_500kv"),
            family("HVDC AC and valve hall", "hvdc_ac_bay", "hvdc_converter_transformer", "hvdc_filter_module", "hvdc_valve_module", "hvdc_link_capacitor", "hvdc_cooling_skid", "hvdc_reactor_module", "hvdc_dc_bay"),
            family("Engineering handbook", "handbook_power_conversion")
        );
        case STORAGE -> List.of(
            family("Chargers", "lead_acid_charger", "cell_charger_bench", "cell_charger_industrial"),
            family("Flooded lead-acid", "lead_battery_compact", "lead_battery_commercial", "lead_battery_industrial", "lead_battery_stationary", "lead_battery_high_capacity", "lead_battery_central"),
            family("Lead-acid materials", "lead_positive_plate_stock", "lead_negative_plate_stock", "lead_separator_stock", "lead_electrolyte_stock", "lead_partition_stock", "lead_busbar_stock"),
            family("Cells and li_ion cases", "sealed_cell_li_ion", "cell_battery_li_ion_compact", "cell_battery_li_ion_commercial", "cell_battery_li_ion_industrial", "cell_battery_li_ion_stationary", "cell_battery_li_ion_high_capacity", "cell_battery_li_ion_central"),
            family("Cells and nmc cases", "sealed_cell_nmc", "cell_battery_nmc_compact", "cell_battery_nmc_commercial", "cell_battery_nmc_industrial", "cell_battery_nmc_stationary", "cell_battery_nmc_high_capacity", "cell_battery_nmc_central"),
            family("Cells and lfp cases", "sealed_cell_lfp", "cell_battery_lfp_compact", "cell_battery_lfp_commercial", "cell_battery_lfp_industrial", "cell_battery_lfp_stationary", "cell_battery_lfp_high_capacity", "cell_battery_lfp_central"),
            family("Cells and lto cases", "sealed_cell_lto", "cell_battery_lto_compact", "cell_battery_lto_commercial", "cell_battery_lto_industrial", "cell_battery_lto_stationary", "cell_battery_lto_high_capacity", "cell_battery_lto_central"),
            family("Cells and nicd cases", "sealed_cell_nicd", "cell_battery_nicd_compact", "cell_battery_nicd_commercial", "cell_battery_nicd_industrial", "cell_battery_nicd_stationary", "cell_battery_nicd_high_capacity", "cell_battery_nicd_central"),
            family("Cells and nimh cases", "sealed_cell_nimh", "cell_battery_nimh_compact", "cell_battery_nimh_commercial", "cell_battery_nimh_industrial", "cell_battery_nimh_stationary", "cell_battery_nimh_high_capacity", "cell_battery_nimh_central"),
            family("Cells and sodium_ion cases", "sealed_cell_sodium_ion", "cell_battery_sodium_ion_compact", "cell_battery_sodium_ion_commercial", "cell_battery_sodium_ion_industrial", "cell_battery_sodium_ion_stationary", "cell_battery_sodium_ion_high_capacity", "cell_battery_sodium_ion_central"),
            family("Pack assembly", "cell_insulation_stock", "cell_support_stock", "cell_bms_module"),
            family("Engineering handbook", "handbook_energy_storage")
        );
        case COMPONENTS -> List.of(
            family("Resistors", "resistor_bench", "resistor_ceramic", "resistor_industrial", "resistor_braking", "resistor_bank_module"),
            family("Energy storage and filtering", "industrial_capacitor", "industrial_reactor"),
            family("Winding connections", "three_phase_star_board", "three_phase_delta_board"),
            family("Engineering handbook", "handbook_electrical_components")
        );
        case WIRING -> List.of(
            family("Copper conductors", "ied_copper_2_5", "ied_copper_16_bare", "ied_copper_16_insulated", "ied_copper_70", "ied_copper_70_insulated"),
            family("Aluminium conductors", "ied_aluminium_240"),
            family("Wire connection points", "ied_wire_terminal", "ied_wire_relay", "ied_terminal", "ied_junction"),
            family("Extended laboratory distribution", "lab_extended_terminal", "lab_extended_junction", "lv_terminal", "hv245_terminal", "ehv_terminal", "uhv_terminal", "uhvplus_terminal", "experimental_terminal", "lv_junction", "hv245_junction", "ehv_junction", "uhv_junction", "uhvplus_junction", "experimental_junction"),
            family("Compatibility cables", "heavy_copper_cable", "insulated_control_cable", "overhead_aluminium"),
            family("Engineering handbook", "handbook_wiring")
        );
        case INFRASTRUCTURE -> List.of(
            family("Station operation", "substation_operations_console", "station_alarm_beacon", "station_event_logger"),
            family("Busbars", "hv_busbar", "hv_busbar_junction", "hv_aluminium_busbar", "lv_busbar", "mv_busbar", "hv245_busbar", "ehv_busbar", "uhv_busbar", "uhvplus_busbar", "experimental_busbar", "lv_aluminium_busbar", "mv_aluminium_busbar", "hv145_aluminium_busbar", "ehv_aluminium_busbar", "uhv_aluminium_busbar", "uhvplus_aluminium_busbar", "experimental_aluminium_busbar", "lv_busbar_junction", "mv_busbar_junction", "hv245_busbar_junction", "ehv_busbar_junction", "uhv_busbar_junction", "uhvplus_busbar_junction", "experimental_busbar_junction"),
            family("Three-phase line", "three_phase_line"),
            family("Bushings", "mv_bushing", "hv145_bushing", "hv_bushing", "ehv_bushing", "lv_bushing", "uhv_bushing", "uhvplus_bushing", "experimental_bushing"),
            family("Post insulators", "mv_post_insulator", "hv_post_insulator", "hv245_post_insulator", "ehv_post_insulator", "lv_post_insulator", "uhv_post_insulator", "uhvplus_post_insulator", "experimental_post_insulator"),
            family("Suspension insulators", "mv_suspension", "hv145_suspension", "hv_suspension", "ehv_suspension", "lv_suspension", "uhv_suspension", "uhvplus_suspension", "experimental_suspension"),
            family("Strain insulators", "mv_anchor", "hv145_anchor", "hv_anchor", "ehv_anchor", "lv_anchor", "uhv_anchor", "uhvplus_anchor", "experimental_anchor"),
            family("Disconnectors", "mv_disconnector", "hv_disconnector", "hv245_disconnector", "ehv_disconnector", "uhv_disconnector", "lv_disconnector", "uhvplus_disconnector", "experimental_disconnector"),
            family("Earthing switches", "mv_earth_switch", "hv_earth_switch", "hv245_earth_switch", "ehv_earth_switch", "lv_earth_switch", "uhv_earth_switch", "uhvplus_earth_switch", "experimental_earth_switch"),
            family("Earthing", "hv_ground_rod", "earth_mesh"),
            family("Machine foundations", "module_base", "module_frame"),
            family("Lattice towers", "tower_foundation", "tower_column", "tower_crossarm", "tower_brace"),
            family("Engineering handbook", "handbook_substation")
        );
        case URBAN -> List.of(
            family("Public lighting", "urban_street_led", "urban_street_sodium"),
            family("Industrial lighting", "urban_floodlight", "urban_high_bay", "urban_tube_light"),
            family("Residential lighting", "urban_ceiling_led"),
            family("Urban distribution transformers", "urban_pole_transformer_single", "urban_pole_transformer_three"),
            family("External energy bridge", "urban_energy_bridge"),
            family("Urban structures", "urban_concrete_pole", "urban_wood_pole", "urban_crossarm", "urban_street_bracket", "urban_transformer_bracket"),
            family("Residential distribution", "urban_distribution_board")
        );
        case PROTECTION -> List.of(
            family("Fuses and BT breakers", "industrial_fuse", "thermal_magnetic_breaker", "three_phase_breaker"),
            family("MV/HV circuit breakers", "mv_breaker", "hv_breaker", "hv245_breaker", "ehv_breaker", "lv_breaker", "uhv_breaker", "uhvplus_breaker", "experimental_breaker"),
            family("Synchronism", "sync_check_breaker_mv"),
            family("Residual current", "residual_current_breaker_2p", "residual_current_breaker_4p"),
            family("Protection relays", "hv_overcurrent_relay", "hv_pilot_relay", "thermal_overload_relay", "voltage_protection_relay", "phase_monitor_relay"),
            family("Surge protection", "surge_protection_device", "mv_arrester", "hv_arrester", "hv245_arrester", "ehv_arrester", "lv_arrester", "uhv_arrester", "uhvplus_arrester", "experimental_arrester"),
            family("Engineering handbook", "handbook_protection_control")
        );
        case AUTOMATION -> List.of(
            family("Industrial monitors", "ics_monitor", "ics_gauge", "ics_graph", "ics_numitron", "ics_indicator", "ics_matrix"),
            family("Control stations", "ics_button", "portable_radio_remote"),
            family("Industrial data bus", "ics_data_cable", "ics_radio"),
            family("Engineering handbook", "handbook_automation_control")
        );
        case HBM -> List.of(
            family("Leviathan complete deployment", "leviathan_supervisor", "leviathan_foundation", "leviathan_bearing", "leviathan_hp_body", "leviathan_lp_body", "leviathan_hp_rotor", "leviathan_lp_rotor", "leviathan_coupling", "leviathan_inlet", "leviathan_exhaust"),
            family("Universal link management", "universal_link_tool", "modular_panel", "rbmk_thermal_monitor", "rbmk_rod_console", "rbmk_rod_rotor", "rbmk_log_panel", "leviathan_monitor", "industrial_button", "industrial_lever", "control_button_bank", "rotary_selector_switch", "emergency_scram_button", "pilot_status_bank", "signal_lamp", "reactor_protection_relay", "industrial_siren", "sequencer_master_console", "sequencer_stage_module", "reactor_master_key", "industrial_keypad", "security_keycard", "security_card_reader", "control_desk_trim", "hazard_warning_plate", "cable_conduit_tray"),
            family("Legacy ROR IDs (save compatibility)", "ror_transmitter", "ror_receiver", "ror_reader", "ror_controller", "ror_logic", "ror_counter", "ror_blank_panel", "ror_gauge", "ror_graph", "ror_numitron", "ror_indicator", "ror_keypad", "ror_lever", "ror_display", "ror_designator", "ror_pager", "ror_telex", "ror_autocal")
        );
        case TOOLS -> List.of(
            family("Tools", "wire_cutters", "hot_stick", "protection_link"),
            family("Insulation", "insulating_shield", "insulating_gloves", "insulating_boots"),
            family("Arc protection", "arc_helmet", "arc_jacket", "arc_leggings"),
            family("Faraday clothing", "faraday_helmet", "faraday_jacket", "faraday_leggings", "faraday_boots"),
            family("Engineering handbook", "handbook_tools_safety")
        );
    };}
    private static final Map<String,Section> BY_ID=buildIndex();
    private static Map<String,Section> buildIndex(){var m=new LinkedHashMap<String,Section>();for(var s:Section.values())for(var id:items(s))if(m.putIfAbsent(id,s)!=null)throw new IllegalStateException("Duplicate catalog item "+id);return Map.copyOf(m);}
    public static Section section(String id){return BY_ID.get(id);}
    // Preserve old registry IDs for decoding existing saves, but retire them from creative selection.
    public static boolean retired(String id){return Set.of("ror_transmitter","ror_receiver","ror_reader","ror_controller","ror_logic","ror_counter","ror_blank_panel","ror_gauge","ror_graph","ror_numitron","ror_indicator","ror_keypad","ror_lever","ror_display","ror_telex","ror_autocal","ics_monitor","ics_gauge","ics_graph","ics_numitron","ics_indicator","ics_matrix","ics_button","ics_radio","transformer_controller","module_winding","module_secondary_winding","heavy_copper_cable","insulated_control_cable","overhead_aluminium","hv_industrial_supervisor","ehv_industrial_supervisor","uhv_supervisor","experimental_supervisor","leviathan_foundation","leviathan_bearing","leviathan_hp_body","leviathan_lp_body","leviathan_hp_rotor","leviathan_lp_rotor","leviathan_coupling","leviathan_inlet","leviathan_exhaust").contains(id);}
    public static List<String> items(Section section) {
        return families(section).stream().flatMap(f->f.items().stream()).toList();
    }
    public static Set<String> validate(Collection<String> registered) {
        Set<String> assigned=new LinkedHashSet<>();
        for(Section s:Section.values()) {
            List<String> items=items(s);
            if(!items.contains(s.icon))throw new IllegalStateException("Creative tab icon not in tab: "+s.id);
            for(String id:items) if(!assigned.add(id))throw new IllegalStateException("Duplicate creative item: "+id);
        }
        Set<String> missing=new TreeSet<>(registered); missing.removeAll(assigned);
        Set<String> unknown=new TreeSet<>(assigned); unknown.removeAll(registered);
        if(!missing.isEmpty()||!unknown.isEmpty())throw new IllegalStateException("IED creative catalog mismatch: missing="+missing+", unknown="+unknown);
        return Collections.unmodifiableSet(assigned);
    }
}
