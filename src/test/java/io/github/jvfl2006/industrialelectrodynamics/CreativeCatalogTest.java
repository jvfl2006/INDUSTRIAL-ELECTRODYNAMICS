package io.github.jvfl2006.industrialelectrodynamics;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CreativeCatalogTest {
    @Test void allCurrentItemsAssignedExactlyOnce() {
        Set<String> ids=new java.util.HashSet<>(Set.of("mechanical_shaft","mechanical_gearbox","mechanical_test_drive","mechanical_dynamometer","create_kinetic_adapter",
            "generator_clutch", "generator_heavy_clutch", "generator_induction_rotor", "generator_large_induction_rotor", "generator_housing", "vertical_generator_housing",
            "generator_commutator", "generator_vertical_commutator", "generator_winding", "generator_rheostat", "generator_carbon_pile_coil", "generator_carbon_pile", "generator_copper_coil", "generator_device_connector",
            "wire_cutters", "dm300", "ammeter", "arc_helmet", "arc_jacket", "arc_leggings", "earth_mesh", "ehv_anchor",
            "ehv_arrester", "ehv_breaker", "ehv_bushing", "ehv_current_transformer", "ehv_disconnector", "ehv_earth_switch",
            "ehv_post_insulator", "ehv_suspension", "ehv_voltage_transformer", "faraday_boots", "faraday_helmet", "faraday_jacket",
            "faraday_leggings", "heavy_copper_cable", "hot_stick", "hv145_anchor", "hv145_bushing", "hv145_suspension",
            "hv245_arrester", "hv245_breaker", "hv245_current_transformer", "hv245_disconnector", "hv245_earth_switch", "hv245_post_insulator",
            "hv245_voltage_transformer", "hv_aluminium_busbar", "hv_anchor", "hv_arrester", "hv_breaker", "hv_busbar",
            "hv_busbar_junction", "hv_bushing", "hv_current_transformer", "hv_disconnector", "hv_earth_switch", "hv_ground_rod",
            "hv_overcurrent_relay", "hv_pilot_relay", "hv_post_insulator", "hv_suspension", "hv_voltage_transformer", "ied_aluminium_240",
            "ied_copper_16_bare", "ied_copper_16_insulated", "ied_copper_2_5", "ied_copper_70", "ied_copper_70_insulated", "ied_junction", "ied_terminal", "ied_wire_terminal", "ied_wire_relay",
            "industrial_capacitor", "industrial_fuse", "industrial_reactor", "insulated_control_cable", "insulating_boots", "insulating_gloves",
            "insulating_shield", "inverter_single_phase", "inverter_three_phase", "linked_primary_coil", "linked_secondary_coil", "module_base",
            "module_bearing", "module_busbar", "module_bushing", "industrial_quality_recorder","experimental_voltage_recorder", "module_core_straight", "uhv_core_pack", "uhv_magnetic_volume", "uhv_winding_extension", "module_frame", "module_radiator",
            "module_rotor", "module_secondary_winding", "module_stator", "module_tank_panel", "module_winding", "multimeter",
            "mv_anchor", "mv_arrester", "mv_breaker", "mv_bushing", "mv_current_transformer", "mv_disconnector",
            "mv_earth_switch", "mv_post_insulator", "mv_suspension", "mv_voltage_transformer", "oscilloscope", "overhead_aluminium",
            "phase_monitor_relay", "programmable_source", "wide_span_programmable_source", "protection_link", "rectifier_single_phase", "rectifier_three_phase", "residual_current_breaker_2p",
            "residual_current_breaker_4p", "surge_protection_device", "tesla_base", "tesla_controller", "tesla_primary", "tesla_secondary",
            "tesla_top", "thermal_magnetic_breaker", "thermal_overload_relay", "three_phase_breaker", "three_phase_delta_board", "three_phase_line",
            "three_phase_star_board", "three_phase_test_source", "tower_brace", "tower_column", "tower_crossarm", "tower_foundation",
            "transformer_compact", "transformer_controller", "transformer_supervisor", "hv_industrial_supervisor", "ehv_industrial_supervisor", "uhv_supervisor", "experimental_supervisor", "voltage_protection_relay",
            "resistor_bench", "resistor_ceramic", "resistor_industrial", "resistor_braking", "resistor_bank_module", "battery_core_test", "lead_acid_charger", "lead_battery_compact", "lead_battery_commercial", "lead_battery_industrial", "lead_battery_stationary", "lead_battery_high_capacity", "lead_battery_central", "lead_positive_plate_stock", "lead_negative_plate_stock", "lead_separator_stock", "lead_electrolyte_stock", "lead_partition_stock", "lead_busbar_stock"
        ));
        for(String chemistry:List.of("li_ion","nmc","lfp","lto","nicd","nimh","sodium_ion")){
            ids.add("sealed_cell_"+chemistry);
            for(String size:List.of("compact","commercial","industrial","stationary","high_capacity","central"))ids.add("cell_battery_"+chemistry+"_"+size);
        }
        ids.addAll(List.of("generator_ac_pickup_single","generator_ac_pickup_star","generator_ac_pickup_delta"));
        // One registered industrial pickup, no assembly of phase outlet items.
        ids.add("generator_ac_pickup_star_industrial");
        ids.addAll(List.of("portable_radio_remote","ics_button","ics_data_cable","ics_gauge","ics_graph",
            "ics_indicator","ics_matrix","ics_monitor","ics_numitron","ics_radio"));
        ids.addAll(List.of("cell_insulation_stock","cell_support_stock","cell_bms_module","cell_charger_bench","cell_charger_industrial"));
        ids.addAll(List.of("mv_rectifier_3k3","mv_inverter_3k3","mv_frequency_3k3","mv_rectifier_6k6","mv_inverter_6k6","mv_frequency_6k6","mv_rectifier_13k8","mv_inverter_13k8","mv_frequency_13k8","mv_rectifier_34k5","mv_inverter_34k5","mv_frequency_34k5","frequency_converter_single","frequency_converter_three"));
        ids.addAll(List.of("mechanical_governor","sync_check_breaker_mv"));
        ids.addAll(List.of("hvdc_station_69kv","hvdc_station_138kv","hvdc_station_230kv","hvdc_station_500kv","hvdc_valve_module","hvdc_link_capacitor","hvdc_cooling_skid","hvdc_ac_bay","hvdc_dc_bay","hvdc_filter_module","hvdc_reactor_module","hvdc_converter_transformer"));
        ids.addAll(List.of("mv_rectifier_12_3k3","mv_rectifier_12_6k6","mv_rectifier_12_13k8","mv_rectifier_12_34k5"));
        ids.addAll(List.of("lab_extended_rectifier_single","lab_extended_inverter_single","lab_extended_frequency_single","lab_extended_rectifier_three","lab_extended_inverter_three","lab_extended_frequency_three"));
        ids.addAll(List.of("station_alarm_beacon","lab_extended_terminal","lab_extended_junction","conversion_operations_console","substation_operations_console","uhv_thermal_service","uhv_tank_cladding","uhv_gantry_column","uhv_cooling_facade","uhv_service_deck","uhv_access_ladder","uhv_guarded_catwalk","station_event_logger","converter_pause_module","three_phase_observation_panel","uhv_voltage_divider","uhv_disconnector"));
        ids.addAll(List.of("urban_street_led","urban_street_sodium","urban_floodlight","urban_high_bay","urban_ceiling_led","urban_tube_light","urban_concrete_pole","urban_wood_pole","urban_crossarm","urban_street_bracket","urban_transformer_bracket","urban_pole_transformer_single","urban_pole_transformer_three","urban_distribution_board","urban_energy_bridge"));
        ids.addAll(List.of("leviathan_supervisor", "leviathan_foundation", "leviathan_bearing", "leviathan_hp_body", "leviathan_lp_body", "leviathan_hp_rotor", "leviathan_lp_rotor", "leviathan_coupling", "leviathan_inlet", "leviathan_exhaust"));
        ids.addAll(List.of("universal_link_tool","modular_panel","rbmk_thermal_monitor","rbmk_rod_console","rbmk_rod_rotor","rbmk_log_panel","leviathan_monitor","industrial_button","industrial_lever","control_button_bank","rotary_selector_switch","emergency_scram_button","pilot_status_bank","signal_lamp","reactor_protection_relay","industrial_siren","sequencer_master_console","sequencer_stage_module","reactor_master_key","industrial_keypad","security_keycard","security_card_reader","control_desk_trim","hazard_warning_plate","cable_conduit_tray","ror_transmitter","ror_receiver","ror_reader","ror_controller","ror_logic","ror_counter","ror_blank_panel","ror_gauge","ror_graph","ror_numitron","ror_indicator","ror_keypad","ror_lever","ror_display","ror_designator","ror_pager","ror_telex","ror_autocal"));
        for(var section:CreativeCatalog.Section.values())if(section!=CreativeCatalog.Section.URBAN&&section!=CreativeCatalog.Section.HBM)ids.add("handbook_"+section.id);
        for(var k:GridKind.values())if(k.name().startsWith("CLASS_"))ids.add(k.id);
        assertEquals(ids,CreativeCatalog.validate(ids));
        assertEquals(13,CreativeCatalog.Section.values().length);
        assertEquals(15,CreativeCatalog.items(CreativeCatalog.Section.URBAN).size());
    }
    @Test void monumentalAccessAndStationEventFamilies(){
        assertEquals(CreativeCatalog.Section.TRANSFORMERS,CreativeCatalog.section("uhv_access_ladder"));
        assertEquals(CreativeCatalog.Section.TRANSFORMERS,CreativeCatalog.section("uhv_guarded_catwalk"));
        assertEquals(CreativeCatalog.Section.INFRASTRUCTURE,CreativeCatalog.section("station_event_logger"));
        assertEquals(CreativeCatalog.Section.CONVERSION,CreativeCatalog.section("converter_pause_module"));
        assertEquals(CreativeCatalog.Section.LABORATORY,CreativeCatalog.section("three_phase_observation_panel"));
        var service=CreativeCatalog.items(CreativeCatalog.Section.TRANSFORMERS);
        assertEquals(service.indexOf("uhv_access_ladder")+1,service.indexOf("uhv_guarded_catwalk"));
        var station=CreativeCatalog.items(CreativeCatalog.Section.INFRASTRUCTURE);
        assertEquals(station.indexOf("station_alarm_beacon")+1,station.indexOf("station_event_logger"));
        for(String id:List.of("uhv_access_ladder","uhv_guarded_catwalk","station_event_logger"))assertFalse(CreativeCatalog.retired(id));
    }
    @Test void retiredItemsAreNotNewEquipment(){
        assertTrue(CreativeCatalog.retired("module_winding"));
        assertTrue(CreativeCatalog.retired("heavy_copper_cable"));
        assertFalse(CreativeCatalog.retired("linked_primary_coil"));
        assertFalse(CreativeCatalog.retired("wire_cutters"));
        for(String id:List.of("ror_gauge","ror_graph","ror_numitron","ror_indicator","ror_keypad","ror_lever","ics_monitor","ics_graph","ics_button"))assertTrue(CreativeCatalog.retired(id));
        for(String id:List.of("universal_link_tool","modular_panel","rbmk_thermal_monitor","rbmk_rod_console","rbmk_rod_rotor","rbmk_log_panel","leviathan_monitor","industrial_button","industrial_lever","control_button_bank","rotary_selector_switch","emergency_scram_button","pilot_status_bank","signal_lamp","reactor_protection_relay","industrial_siren","sequencer_master_console","sequencer_stage_module","reactor_master_key","industrial_keypad","security_keycard","security_card_reader","control_desk_trim","hazard_warning_plate","cable_conduit_tray","ror_designator","ror_pager"))assertFalse(CreativeCatalog.retired(id));
    }
    @Test void leviathanIsOneVisibleInventoryItem(){
        assertEquals(List.of("leviathan_supervisor","universal_link_tool","modular_panel","rbmk_thermal_monitor","rbmk_rod_console","rbmk_rod_rotor","rbmk_log_panel","leviathan_monitor","industrial_button","industrial_lever","control_button_bank","rotary_selector_switch","emergency_scram_button","pilot_status_bank","signal_lamp","reactor_protection_relay","industrial_siren","sequencer_master_console","sequencer_stage_module","reactor_master_key","industrial_keypad","security_keycard","security_card_reader","control_desk_trim","hazard_warning_plate","cable_conduit_tray","ror_designator","ror_pager"),CreativeCatalog.items(CreativeCatalog.Section.HBM).stream().filter(id->!CreativeCatalog.retired(id)).toList());
    }
    @Test void familyOrderAndNoOrphans() {
        var infrastructure=CreativeCatalog.items(CreativeCatalog.Section.INFRASTRUCTURE);
        assertEquals(List.of("mv_bushing","hv145_bushing","hv_bushing","ehv_bushing"),infrastructure.subList(infrastructure.indexOf("mv_bushing"),infrastructure.indexOf("mv_bushing")+4));
        var protection=CreativeCatalog.items(CreativeCatalog.Section.PROTECTION);
        assertEquals(protection.indexOf("hv_breaker")+2,protection.indexOf("ehv_breaker"));
        assertEquals(infrastructure.indexOf("hv_disconnector")+2,infrastructure.indexOf("ehv_disconnector"));
        assertEquals(infrastructure.indexOf("ehv_disconnector")+1,infrastructure.indexOf("uhv_disconnector"));
        var components=CreativeCatalog.items(CreativeCatalog.Section.COMPONENTS);
        assertEquals(List.of("resistor_bench", "resistor_ceramic", "resistor_industrial", "resistor_braking", "resistor_bank_module"),components.subList(0,5));
        var wiring=CreativeCatalog.items(CreativeCatalog.Section.WIRING);
        assertEquals(List.of("ied_copper_2_5","ied_copper_16_bare","ied_copper_16_insulated","ied_copper_70"),wiring.subList(0,4));
        var tx=CreativeCatalog.items(CreativeCatalog.Section.TRANSFORMERS);
        assertEquals(tx.indexOf("hv_industrial_supervisor")+1,tx.indexOf("ehv_industrial_supervisor"));
        assertEquals(CreativeCatalog.Section.TRANSFORMERS,CreativeCatalog.section("hv_industrial_supervisor"));
        assertEquals(CreativeCatalog.Section.TRANSFORMERS,CreativeCatalog.section("ehv_industrial_supervisor"));
        assertEquals(CreativeCatalog.Section.TRANSFORMERS,CreativeCatalog.section("uhv_supervisor"));
        assertEquals(CreativeCatalog.Section.TRANSFORMERS,CreativeCatalog.section("experimental_supervisor"));
        assertEquals(CreativeCatalog.Section.GENERATION,CreativeCatalog.section("generator_ac_pickup_star"));
        assertEquals(CreativeCatalog.Section.CONVERSION,CreativeCatalog.section("hvdc_valve_module"));
        assertEquals(CreativeCatalog.Section.STORAGE,CreativeCatalog.section("cell_battery_lfp_central"));
        assertEquals(CreativeCatalog.Section.LABORATORY,CreativeCatalog.section("hv_current_transformer"));
        assertEquals(CreativeCatalog.Section.PROTECTION,CreativeCatalog.section("sync_check_breaker_mv"));
        for(var s:CreativeCatalog.Section.values())for(String id:CreativeCatalog.items(s))assertSame(s,CreativeCatalog.section(id));
        var ids=new ArrayList<String>();for(var s:CreativeCatalog.Section.values())ids.addAll(CreativeCatalog.items(s));
        ids.add("unassigned_future_item");assertThrows(IllegalStateException.class,()->CreativeCatalog.validate(ids));
        ids.remove("unassigned_future_item");ids.remove("hv_breaker");assertThrows(IllegalStateException.class,()->CreativeCatalog.validate(ids));
    }
}
