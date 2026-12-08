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
        LABORATORY("laboratory", "programmable_source"),
        INFRASTRUCTURE("substation", "hv_breaker"),
        PROTECTION("protection_control", "industrial_fuse"),
        COMPONENTS("electrical_components", "ied_copper_16_insulated"),
        TOOLS("tools_safety", "hot_stick");
        public final String id, icon;
        Section(String id, String icon) { this.id=id; this.icon=icon; }
    }
    public record Family(String label, List<String> items) {
        public Family { items=List.copyOf(items); }
    }
    private static Family family(String label, String... ids) {
        return new Family(label,List.of(ids));
    }
    public static List<Family> families(Section section) {
        return switch(section) {
            case LABORATORY -> List.of(
                family("Sources", "programmable_source", "three_phase_test_source"),
                family("Battery development", "battery_core_test", "lead_acid_charger","cell_charger_bench","cell_charger_industrial"),
                family("Instruments", "dm300", "multimeter", "ammeter", "oscilloscope"),
                family("Bench transformer", "transformer_compact"),
                family("Tesla coil assembly", "tesla_controller", "tesla_base", "tesla_primary", "tesla_secondary", "tesla_top")
            );
            case INFRASTRUCTURE -> List.of(
                family("Instrument transformers", "mv_current_transformer", "hv_current_transformer", "hv245_current_transformer", "ehv_current_transformer", "mv_voltage_transformer", "hv_voltage_transformer", "hv245_voltage_transformer", "ehv_voltage_transformer"),
                family("Modular transformer system", "transformer_supervisor", "linked_primary_coil", "linked_secondary_coil", "module_core_straight", "module_bushing", "module_busbar", "module_tank_panel", "module_radiator"),
                family("Legacy transformer assembly", "transformer_controller", "module_winding", "module_secondary_winding"),
                family("Rotating machine modules", "module_stator", "module_rotor", "module_bearing"),
                family("Modular DC generator", "generator_clutch", "generator_induction_rotor", "generator_large_induction_rotor", "generator_housing", "vertical_generator_housing", "generator_commutator", "generator_vertical_commutator", "generator_winding", "generator_rheostat", "generator_carbon_pile_coil", "generator_carbon_pile", "generator_copper_coil", "generator_device_connector"),
                family("HVDC valve hall", "hvdc_station_69kv","hvdc_station_138kv","hvdc_station_230kv","hvdc_station_500kv","hvdc_valve_module","hvdc_link_capacitor","hvdc_cooling_skid","hvdc_ac_bay","hvdc_dc_bay","hvdc_filter_module","hvdc_reactor_module","hvdc_converter_transformer"),
                family("AC generator pickups","generator_ac_pickup_single","generator_ac_pickup_star","generator_ac_pickup_delta"),
                family("Mechanical transmissions", "mechanical_shaft", "mechanical_gearbox", "mechanical_test_drive", "mechanical_dynamometer", "create_kinetic_adapter","mechanical_governor"),
                family("Machine supports", "module_base", "module_frame"),
                family("High voltage circuit breakers", "mv_breaker", "hv_breaker", "hv245_breaker", "ehv_breaker"),
                family("Disconnectors", "mv_disconnector", "hv_disconnector", "hv245_disconnector", "ehv_disconnector"),
                family("Earthing switches", "mv_earth_switch", "hv_earth_switch", "hv245_earth_switch", "ehv_earth_switch"),
                family("Busbars", "hv_busbar", "hv_aluminium_busbar", "hv_busbar_junction"),
                family("Transmission lines", "three_phase_line"),
                family("Bushings", "mv_bushing", "hv145_bushing", "hv_bushing", "ehv_bushing"),
                family("Post insulators", "mv_post_insulator", "hv_post_insulator", "hv245_post_insulator", "ehv_post_insulator"),
                family("Suspension insulators", "mv_suspension", "hv145_suspension", "hv_suspension", "ehv_suspension"),
                family("Strain insulators", "mv_anchor", "hv145_anchor", "hv_anchor", "ehv_anchor"),
                family("Earthing", "hv_ground_rod", "earth_mesh"),
                family("Lattice towers", "tower_foundation", "tower_column", "tower_crossarm", "tower_brace")
            );
            case PROTECTION -> List.of(
                family("Fuses", "industrial_fuse"),
                family("Low voltage circuit breakers", "thermal_magnetic_breaker", "three_phase_breaker"),
                family("Residual current devices", "residual_current_breaker_2p", "residual_current_breaker_4p"),
                family("Overcurrent and pilot relays", "hv_overcurrent_relay", "hv_pilot_relay"),
                family("Other protection relays", "thermal_overload_relay", "voltage_protection_relay", "phase_monitor_relay"),
                family("Synchronism", "sync_check_breaker_mv"),
                family("Surge protection", "surge_protection_device", "mv_arrester", "hv_arrester", "hv245_arrester", "ehv_arrester")
            );
            case COMPONENTS -> List.of(
                family("Resistors", "resistor_bench", "resistor_ceramic", "resistor_industrial", "resistor_braking", "resistor_bank_module"),
                family("Lead-acid battery enclosures", "lead_battery_compact", "lead_battery_commercial", "lead_battery_industrial", "lead_battery_stationary", "lead_battery_high_capacity", "lead_battery_central"),
                family("Li-ion battery enclosures","cell_battery_li_ion_compact","cell_battery_li_ion_commercial","cell_battery_li_ion_industrial","cell_battery_li_ion_stationary","cell_battery_li_ion_high_capacity","cell_battery_li_ion_central"),
                family("NMC battery enclosures","cell_battery_nmc_compact","cell_battery_nmc_commercial","cell_battery_nmc_industrial","cell_battery_nmc_stationary","cell_battery_nmc_high_capacity","cell_battery_nmc_central"),
                family("LiFePO4 battery enclosures","cell_battery_lfp_compact","cell_battery_lfp_commercial","cell_battery_lfp_industrial","cell_battery_lfp_stationary","cell_battery_lfp_high_capacity","cell_battery_lfp_central"),
                family("LTO battery enclosures","cell_battery_lto_compact","cell_battery_lto_commercial","cell_battery_lto_industrial","cell_battery_lto_stationary","cell_battery_lto_high_capacity","cell_battery_lto_central"),
                family("NiCd battery enclosures","cell_battery_nicd_compact","cell_battery_nicd_commercial","cell_battery_nicd_industrial","cell_battery_nicd_stationary","cell_battery_nicd_high_capacity","cell_battery_nicd_central"),
                family("NiMH battery enclosures","cell_battery_nimh_compact","cell_battery_nimh_commercial","cell_battery_nimh_industrial","cell_battery_nimh_stationary","cell_battery_nimh_high_capacity","cell_battery_nimh_central"),
                family("Sodium-ion battery enclosures","cell_battery_sodium_ion_compact","cell_battery_sodium_ion_commercial","cell_battery_sodium_ion_industrial","cell_battery_sodium_ion_stationary","cell_battery_sodium_ion_high_capacity","cell_battery_sodium_ion_central"),
                family("Manufactured cells and pack materials","sealed_cell_li_ion","sealed_cell_nmc","sealed_cell_lfp","sealed_cell_lto","sealed_cell_nicd","sealed_cell_nimh","sealed_cell_sodium_ion","cell_insulation_stock","cell_support_stock","cell_bms_module"),
                family("Lead-acid construction materials", "lead_positive_plate_stock", "lead_negative_plate_stock", "lead_separator_stock", "lead_electrolyte_stock", "lead_partition_stock", "lead_busbar_stock"),
                family("Passive components", "industrial_capacitor", "industrial_reactor"),
                family("Copper cables", "ied_copper_2_5", "ied_copper_16_bare", "ied_copper_16_insulated", "ied_copper_70"),
                family("Aluminium cables", "ied_aluminium_240"),
                family("Legacy cables", "heavy_copper_cable", "insulated_control_cable", "overhead_aluminium"),
                family("Compact wire connection points", "ied_wire_terminal", "ied_wire_relay"),
                family("Industrial terminals and junctions", "ied_terminal", "ied_junction"),
                family("Winding connections", "three_phase_star_board", "three_phase_delta_board"),
                family("Rectifiers", "rectifier_single_phase", "rectifier_three_phase"),
                family("MV six-pulse rectifiers","mv_rectifier_3k3","mv_rectifier_6k6","mv_rectifier_13k8","mv_rectifier_34k5"),
                family("MV twelve-pulse rectifiers","mv_rectifier_12_3k3","mv_rectifier_12_6k6","mv_rectifier_12_13k8","mv_rectifier_12_34k5"),
                family("MV inverters","mv_inverter_3k3","mv_inverter_6k6","mv_inverter_13k8","mv_inverter_34k5"),
                family("Static frequency converters","frequency_converter_single","frequency_converter_three","mv_frequency_3k3","mv_frequency_6k6","mv_frequency_13k8","mv_frequency_34k5"),
                family("Inverters", "inverter_single_phase", "inverter_three_phase")
            );
            case TOOLS -> List.of(
                family("Commissioning tools", "hot_stick", "wire_cutters", "protection_link"),
                family("Insulating PPE", "insulating_shield", "insulating_gloves", "insulating_boots"),
                family("Arc PPE", "arc_helmet", "arc_jacket", "arc_leggings"),
                family("Faraday PPE", "faraday_helmet", "faraday_jacket", "faraday_leggings", "faraday_boots")
            );
        };
    }
    // Preserve old registry IDs for decoding existing saves, but retire them from creative selection.
    public static boolean retired(String id){return Set.of("transformer_controller","module_winding","module_secondary_winding","heavy_copper_cable","insulated_control_cable","overhead_aluminium").contains(id);}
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
