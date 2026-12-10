package io.github.jvfl2006.industrialelectrodynamics;
import java.util.Locale;
/** Every active catalog item has a specific functional education guide; related
 * physical variants share principles but keep independent live specifications. */
final class EducationGuide {
 private EducationGuide(){}
 static final String[] FIELDS={"purpose","operation","install","configure","principle","caution"};
 static String key(String id){
  for(var k:GridKind.values())if(k.id.equals(id))return "ied.education.grid."+k.family.name().toLowerCase(Locale.ROOT)+".";
  String guide=switch(id){
   case "programmable_source","wide_span_programmable_source" -> "source";
   case "three_phase_test_source" -> "phase_source";
   case "dm300" -> "dm300";
   case "multimeter" -> "voltmeter";
   case "experimental_voltage_recorder","industrial_quality_recorder","oscilloscope" -> "scope";
   case "three_phase_observation_panel" -> "observer";
   case "ammeter" -> "ammeter";
   case "battery_core_test" -> "battery_test";
   case "tesla_controller" -> "tesla_controller";
   case "tesla_base","tesla_primary","tesla_secondary","tesla_top" -> "tesla_parts";
   case "mechanical_test_drive" -> "drive";
   case "create_kinetic_adapter" -> "adapter";
   case "mechanical_shaft" -> "shaft";
   case "mechanical_gearbox" -> "gearbox";
   case "mechanical_governor" -> "governor";
   case "generator_clutch" -> "clutch";
   case "mechanical_dynamometer" -> "dyno";
   case "generator_induction_rotor","generator_large_induction_rotor" -> "rotor";
   case "generator_housing","vertical_generator_housing" -> "housing";
   case "generator_winding" -> "field";
   case "generator_copper_coil" -> "coil_tool";
   case "generator_device_connector" -> "generator_connector";
   case "generator_commutator","generator_vertical_commutator" -> "dc_collector";
   case "generator_ac_pickup_single","generator_ac_pickup_star","generator_ac_pickup_delta" -> "ac_collector";
   case "generator_rheostat" -> "rheostat";
   case "generator_carbon_pile_coil","generator_carbon_pile" -> "carbon";
   case "module_stator","module_rotor","module_bearing" -> "prototype";
   case "transformer_compact" -> "compact_tx";
   case "transformer_supervisor","hv_industrial_supervisor","ehv_industrial_supervisor","uhv_supervisor","experimental_supervisor","transformer_controller" -> "supervisor";
   case "module_core_straight" -> "core";
   case "linked_primary_coil","linked_secondary_coil","module_winding","module_secondary_winding" -> "winding";
   case "module_bushing" -> "tx_bushing";
   case "module_busbar" -> "tx_bus";
   case "module_tank_panel","module_radiator","uhv_tank_cladding","uhv_gantry_column","uhv_cooling_facade","uhv_service_deck","module_base","module_frame","tower_foundation","tower_column","tower_crossarm","tower_brace" -> "structure";
   case "uhv_core_pack" -> "corepack";
   case "uhv_magnetic_volume" -> "active_volume";
   case "uhv_winding_extension" -> "extension";
   case "uhv_thermal_service" -> "thermal_service";
   case "uhv_access_ladder","uhv_guarded_catwalk" -> "access";
   case "rectifier_single_phase","rectifier_three_phase","mv_rectifier_3k3","mv_rectifier_6k6","mv_rectifier_13k8","mv_rectifier_34k5","lab_extended_rectifier_single","lab_extended_rectifier_three" -> "rectifier";
   case "mv_rectifier_12_3k3","mv_rectifier_12_6k6","mv_rectifier_12_13k8","mv_rectifier_12_34k5" -> "rectifier12";
   case "inverter_single_phase","inverter_three_phase","mv_inverter_3k3","mv_inverter_6k6","mv_inverter_13k8","mv_inverter_34k5","lab_extended_inverter_single","lab_extended_inverter_three" -> "inverter";
   case "frequency_converter_single","frequency_converter_three","mv_frequency_3k3","mv_frequency_6k6","mv_frequency_13k8","mv_frequency_34k5","lab_extended_frequency_single","lab_extended_frequency_three" -> "frequency";
   case "conversion_operations_console","substation_operations_console" -> "console";
   case "converter_pause_module" -> "pause";
   case "hvdc_station_69kv","hvdc_station_138kv","hvdc_station_230kv","hvdc_station_500kv" -> "hvdc";
   case "hvdc_ac_bay","hvdc_converter_transformer","hvdc_filter_module","hvdc_valve_module","hvdc_link_capacitor","hvdc_cooling_skid","hvdc_reactor_module","hvdc_dc_bay" -> "hvdc_modules";
   case "lead_acid_charger" -> "lead_charger";
   case "cell_charger_bench","cell_charger_industrial" -> "cell_charger";
   case "lead_battery_compact","lead_battery_commercial","lead_battery_industrial","lead_battery_stationary","lead_battery_high_capacity","lead_battery_central" -> "lead_pack";
   case "lead_positive_plate_stock","lead_negative_plate_stock","lead_separator_stock","lead_electrolyte_stock","lead_partition_stock","lead_busbar_stock" -> "lead_stock";
   case "sealed_cell_li_ion","sealed_cell_nmc","sealed_cell_lfp","sealed_cell_lto","sealed_cell_nicd","sealed_cell_nimh","sealed_cell_sodium_ion" -> "cell_stock";
   case "cell_battery_li_ion_compact","cell_battery_li_ion_commercial","cell_battery_li_ion_industrial","cell_battery_li_ion_stationary","cell_battery_li_ion_high_capacity","cell_battery_li_ion_central","cell_battery_nmc_compact","cell_battery_nmc_commercial","cell_battery_nmc_industrial","cell_battery_nmc_stationary","cell_battery_nmc_high_capacity","cell_battery_nmc_central","cell_battery_lfp_compact","cell_battery_lfp_commercial","cell_battery_lfp_industrial","cell_battery_lfp_stationary","cell_battery_lfp_high_capacity","cell_battery_lfp_central","cell_battery_lto_compact","cell_battery_lto_commercial","cell_battery_lto_industrial","cell_battery_lto_stationary","cell_battery_lto_high_capacity","cell_battery_lto_central","cell_battery_nicd_compact","cell_battery_nicd_commercial","cell_battery_nicd_industrial","cell_battery_nicd_stationary","cell_battery_nicd_high_capacity","cell_battery_nicd_central","cell_battery_nimh_compact","cell_battery_nimh_commercial","cell_battery_nimh_industrial","cell_battery_nimh_stationary","cell_battery_nimh_high_capacity","cell_battery_nimh_central","cell_battery_sodium_ion_compact","cell_battery_sodium_ion_commercial","cell_battery_sodium_ion_industrial","cell_battery_sodium_ion_stationary","cell_battery_sodium_ion_high_capacity","cell_battery_sodium_ion_central" -> "cell_pack";
   case "cell_insulation_stock","cell_support_stock" -> "pack_stock";
   case "cell_bms_module" -> "bms";
   case "resistor_bench","resistor_ceramic","resistor_industrial","resistor_braking","resistor_bank_module" -> "resistor";
   case "industrial_capacitor" -> "capacitor";
   case "industrial_reactor" -> "reactor";
   case "three_phase_star_board" -> "star";
   case "three_phase_delta_board" -> "delta";
   case "ied_copper_2_5","ied_copper_16_bare","ied_copper_16_insulated","ied_copper_70","ied_aluminium_240","heavy_copper_cable","insulated_control_cable","overhead_aluminium" -> "cable";
   case "station_alarm_beacon" -> "beacon";
   case "station_event_logger" -> "logger";
   case "three_phase_line" -> "line";
   case "thermal_magnetic_breaker","three_phase_breaker" -> "multi_breaker";
   case "sync_check_breaker_mv" -> "sync";
   case "residual_current_breaker_2p","residual_current_breaker_4p" -> "rcd";
   case "thermal_overload_relay" -> "thermal_relay";
   case "voltage_protection_relay" -> "voltage_relay";
   case "phase_monitor_relay" -> "phase_relay";
   case "surge_protection_device" -> "spd";
   case "wire_cutters" -> "cutters";
   case "hot_stick" -> "hotstick";
   case "protection_link" -> "link";
   case "insulating_shield","insulating_gloves","insulating_boots" -> "insulation_ppe";
   case "arc_helmet","arc_jacket","arc_leggings" -> "arc_ppe";
   case "faraday_helmet","faraday_jacket","faraday_leggings","faraday_boots" -> "faraday";
   default -> null;
  };
  return guide==null?null:"ied.education.guide."+guide+".";
 }
 static ElectricalClass acClass(String id){
  for(var k:GridKind.values())if(k.id.equals(id))return k.electricalClass;
  for(var k:ConverterKind.values())if(k.id.equals(id))return ElectricalClass.containing(k.acRating);
  for(var k:HvdcRating.values())if(k.id.equals(id))return ElectricalClass.containing(k.ac);
  for(var k:LabKind.values())if(k.id.equals(id)&&k.resistive())return ElectricalClass.containing(k.resistor.volts());
  if(id.equals("sync_check_breaker_mv"))return ElectricalClass.MV;
  return null;
 }
}
