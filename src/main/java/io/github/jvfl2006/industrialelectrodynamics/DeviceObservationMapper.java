package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.*;
import io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Residency;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Explicit scalar projection. Never retains NBT, calls persistence writers, or fabricates missing data. */
final class DeviceObservationMapper {
    private DeviceObservationMapper(){}
    static final class Values {
        final Map<String,Double> numbers=new LinkedHashMap<>();
        final Map<String,Boolean> flags=new LinkedHashMap<>();
        final Map<String,String> text=new LinkedHashMap<>();
        void n(String key,double v){if(Double.isFinite(v))numbers.put(key,v);}
        void b(String key,boolean v){flags.put(key,v);}
        void s(String key,String v){if(v!=null)text.put(key,v);}
        void copy(CompoundTag tag,String... pairs){
            for(String pair:pairs){
                int colon=pair.indexOf(':');String from=pair.substring(0,colon),to=pair.substring(colon+1);
                Tag value=tag.get(from);
                if(value==null)continue;
                // b/ and s/ mark typed flags and strings, not raw NBT bytes.
                if(to.startsWith("b/")){if(tag.contains(from,Tag.TAG_BYTE))b(to.substring(2),tag.getBoolean(from));}
                else if(to.startsWith("s/")){if(tag.contains(from,Tag.TAG_STRING))s(to.substring(2),tag.getString(from));}
                else if(tag.contains(from,99))n(to,tag.getDouble(from));
            }
        }
        void meter(CompoundTag t,String prefix){
            if(!t.getBoolean("measured"))return;
            copy(t,"vrms:"+prefix+"rms_V","irms:"+prefix+"rms_A","vdc:"+prefix+"mean_V","idc:"+prefix+"mean_A",
                "watts:"+prefix+"active_W","va:"+prefix+"apparent_VA","pf:"+prefix+"power_factor",
                "joules:"+prefix+"window_J","frequency:"+prefix+"Hz","dt:"+prefix+"step_s",
                "instantV:"+prefix+"instant_V","instantI:"+prefix+"instant_A");
        }
        DeviceObservation finish(String kind,Residency residency,Origin origin,int terminals){
            return new DeviceObservation(kind,residency,origin,terminals,numbers,flags,text);
        }
    }
    static String kindId(String type){
        if(type.equals(UrbanDistributionBoard.TYPE))return "urban_distribution_board";
        if(type.equals(UrbanEnergyBridge.TYPE))return type;
        if(type.startsWith("urban_transformer:"))return UrbanPoleTransformer.Rating.valueOf(type.substring(18)).id;
        if(type.startsWith("coil:")||type.startsWith("conductor:")||type.equals("supervisor")||type.equals("source")||type.equals("lead_charger")||type.equals("tesla")||type.startsWith("transformer:"))return type;
        if(EmbeddedGeneratorDevices.acOutput(type))return "generator_ac_pickup_"+type.substring("generator:ac_".length());
        if(type.startsWith("generator:"))return type;
        if(type.startsWith("cell_charger:"))return "cell_charger_"+type.substring(13).toLowerCase(java.util.Locale.ROOT);
        if(type.startsWith("phase:"))return PhaseKind.valueOf(type.substring(6)).id;
        if(type.startsWith("hvdc:"))return HvdcRating.valueOf(type.substring(5)).id;
        if(type.startsWith("converter:"))return ConverterKind.valueOf(type.substring(10)).id;
        if(type.startsWith("protection:"))return ProtectionKind.valueOf(type.substring(11)).id;
        if(type.startsWith("grid:"))return GridKind.valueOf(type.substring(5)).id;
        return LabKind.valueOf(type).id;
    }
    static DeviceObservation source(io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.SourceObservation observation){
        var v=new Values();var s=observation.snapshot();
        if(s.isEmpty())return v.finish("source",observation.residency(),Origin.NONE,2);
        var data=s.get();v.b("enabled",data.enabled());v.b("tripped",data.tripped());v.s("state",data.operatingState());
        v.n("nominal_dc_V",data.dcVolts());v.n("nominal_ac_V",data.acRmsVolts());v.n("nominal_Hz",data.frequencyHz());
        v.n("source_ohm",data.resistanceOhms());v.n("trip_A",data.peakTripAmps());v.n("step_s",data.stepSeconds());
        v.n("delivered_J",data.deliveredJoules());v.n("loss_J",data.internalLossJoules());
        data.measurement().ifPresent(m->{v.n("main.rms_V",m.rmsVolts());v.n("main.rms_A",m.rmsAmps());v.n("main.active_W",m.activeWatts());
            v.n("main.apparent_VA",m.apparentVA());v.n("main.power_factor",m.powerFactor());v.n("main.window_J",m.energyJoules());v.n("main.window_s",m.seconds());});
        return v.finish("source",observation.residency(),Origin.LIVE_MODEL,2);
    }
    static void signal(CompoundTag t,io.github.jvfl2006.industrialelectrodynamics.physics.SignalSampler.Snapshot m){
        if(m!=null){PanelData.putReading(t,m.reading());t.putDouble("dt",m.dt());t.putDouble("frequency",m.frequency());t.putDouble("instantV",m.instantaneousV());t.putDouble("instantI",m.instantaneousI());}
    }
    static CompoundTag transformerValues(io.github.jvfl2006.industrialelectrodynamics.physics.TransformerDesign design,boolean modular,double magEnergy,io.github.jvfl2006.industrialelectrodynamics.physics.SignalSampler.Snapshot primary,io.github.jvfl2006.industrialelectrodynamics.physics.SignalSampler.Snapshot secondary){
        var t=new CompoundTag();t.putString("kind","transformer");t.putBoolean("formed",design!=null);t.putBoolean("modular",modular);
        if(design!=null){t.putInt("np",design.primaryTurns());t.putInt("ns",design.secondaryTurns());t.putDouble("rp",design.primaryR());t.putDouble("rs",design.secondaryR());t.putDouble("lm",design.magnetizing());}
        t.putDouble("energy",magEnergy);
        transformerReading(t,"p",primary);transformerReading(t,"s",secondary);return t;
    }
    private static void transformerReading(CompoundTag t,String k,io.github.jvfl2006.industrialelectrodynamics.physics.SignalSampler.Snapshot s){
        if(s==null)return;var r=s.reading();t.putBoolean(k+"measured",true);t.putDouble(k+"v",r.rmsVolts());t.putDouble(k+"i",r.rmsAmps());t.putDouble(k+"p",r.activeWatts());t.putDouble(k+"s",r.apparentVA());t.putDouble(k+"pf",r.powerFactor());t.putDouble(k+"f",s.frequency());
    }
    static DeviceObservation panel(String kind,int terminals,Residency residency,CompoundTag t){
        if(t==null)return new Values().finish(kind,residency,Origin.NONE,terminals);
        var v=new Values();
        v.copy(t,"state:s/state","diagnosis:s/diagnosis","faultCode:s/fault_code","cause:s/trip_cause",
            "formed:b/formed","enabled:b/enabled","tripped:b/tripped","failed:b/failed","requested:b/requested",
            "closed:b/closed","live:b/live","isolated:b/isolated","wired:b/wired","arc:b/arc","earth:b/earth");
        switch(t.getString("kind")){
            case "transformer" -> {
                v.copy(t,"p:primary_setting_turns","s:secondary_setting_turns","np:primary_turns","ns:secondary_turns",
                    "rp:primary_ohm","rs:secondary_ohm","lm:magnetizing_H","energy:magnetic_J","modular:b/modular");
                for(String p:new String[]{"p","s"})if(t.getBoolean(p+"measured")){
                    String k=p.equals("p")?"primary.":"secondary.";
                    v.copy(t,p+"v:"+k+"rms_V",p+"i:"+k+"rms_A",p+"p:"+k+"active_W",p+"s:"+k+"apparent_VA",p+"pf:"+k+"power_factor",p+"f:"+k+"Hz");
                }
            }
            case "phase" -> {
                v.copy(t,"volts:nominal_V","hz:nominal_Hz","resistance:source_ohm","trip:trip_A","length:line_m",
                    "rp:line_ohm_per_m","lp:line_H_per_m","cp:line_F_per_m","tripCause:s/trip_cause","phaseGuard:b/phase_guard","phase:initial_phase_deg");
                var phases=t.getList("phases",Tag.TAG_COMPOUND);
                for(int i=0;i<Math.min(3,phases.size());i++)v.meter(phases.getCompound(i),"phase_"+(i+1)+".");
                if(t.getBoolean("lineMeasured"))v.copy(t,"vab:line_AB_V","vbc:line_BC_V","vca:line_CA_V","neutral:neutral_A",
                    "totalW:total_W","totalVA:total_VA","totalPF:total_PF","unbalance:unbalance","sequence:s/sequence","phaseLoss:b/phase_loss");
                if(t.getBoolean("phasors"))v.copy(t,"phasorHz:phasor_Hz","phasorA:phasor_A_V","phasorB:phasor_B_V",
                    "phasorC:phasor_C_V","angleB:angle_B","angleC:angle_C");
            }
            case "converter" -> {
                v.copy(t,"fault:b/fault","inverter:b/inverter","volts:nominal_V","hz:nominal_Hz","rating:rated_A",
                    "heat:thermal_state","load:load","lossJ:loss_J","unresolvedJ:unresolved_J","storedJ:stored_J","capacityJ:capacity_J",
                    "outputW:output_W","startupStatus:s/startup_status");
                v.meter(t,"dc.");
                if(t.getBoolean("measured"))v.copy(t,"ab:ac_AB_V","bc:ac_BC_V","ca:ac_CA_V","lossW:loss_W","inputW:input_W");
                if(t.getBoolean("acCurrentMeasured"))for(int i=0;i<4;i++)v.copy(t,"acRms"+i+":ac_"+i+".rms_A","acPeak"+i+":ac_"+i+".peak_A");
            }
            case "protection" -> {
                v.copy(t,"mode:s/mode","poles:poles","rating:rated_A","amps:setting_A","leakage:leakage_A",
                    "nominal:nominal_V","delay:delay_s","lossJ:loss_J","heat:thermal_state","testing:b/testing","surgeEnergy:surge_J");
                if(t.getBoolean("measured"))v.copy(t,"residual:residual_A","current:max_A","minV:min_V","maxV:max_V","unbalance:unbalance","sequence:s/sequence");
            }
            case "lead_charger" -> {
                v.copy(t,"volts:absorption_V","floatV:float_V","amps:limit_A","status:s/state","fault:s/fault","storedJ:stored_J","lossJ:loss_J","unresolvedJ:unresolved_J");
                if(t.getBoolean("measured"))v.copy(t,"inV:input_V","inA:input_A","outV:output_V","outA:output_A","target:target_V","limit:current_limit_A");
            }
            case "synchronizer" -> {
                v.copy(t,"closed:b/closed","ready:b/ready","armed:b/armed","fault:s/fault","generatorV:generator_V","busV:bus_V","generatorHz:generator_Hz","busHz:bus_Hz","angle:angle_deg","deltaHz:delta_Hz","deltaV:delta_V","stable:stable_s","lossJ:loss_J","sequenceMatch:b/sequence_match");
            }
            case "hvdc" -> v.copy(t,"formed:b/formed","enabled:b/enabled","acToDc:b/ac_to_dc","storedJ:stored_J","lossJ:loss_J","inputJ:input_J","outputJ:output_J","temperature:temperature_C","fault:s/fault","status:s/status","compensation:compensation_mode","estimatedVar:estimated_var","reactiveEnergy:reactive_J","reactiveLoss:reactive_loss_J","interfaceLoss:interface_copper_loss_J","interfaceEnergy:interface_stored_J","valveMaxT:max_valve_C","valveMaxDamage:max_valve_damage","failedValves:failed_valves");
            case "advanced_converter" -> {
                v.copy(t,"mode:s/mode","faultCode:s/fault","status:s/state","enabled:b/enabled","live:b/live","acRating:ac_rating_V","dcRating:dc_rating_V","watts:rating_W","amps:rating_A","hz:target_Hz","volts:target_V","inV:input_rms_V","inA:input_rms_A","inputW:input_W","outV:output_rms_V","outA:output_rms_A","outputW:output_W","inputHz:input_Hz","outputHz:output_Hz","storedJ:stored_J","capacityJ:capacity_J","temperature:temperature_C","lossJ:loss_J","inputJ:input_J","outputJ:output_J","unresolvedJ:unresolved_J");
                v.copy(t,"phaseShift:relative_phase_deg","phaseShiftError:interleaving_error_deg",
                    "secondaryFrequencyDifference:secondary_frequency_difference_Hz","sameSequence:b/same_phase_sequence");
            }
            case "generator_ac" -> {
                if(t.contains("thermalTripSample",Tag.TAG_COMPOUND))v.copy(t.getCompound("thermalTripSample"),"origin:s/thermal_trip_origin","temperatureBefore:thermal_trip_before_C","temperatureAfter:thermal_trip_after_C","lossDeltaJ:thermal_trip_step_loss_J","lossTotalJ:thermal_trip_total_loss_J","stepSeconds:thermal_trip_step_s");
                v.copy(t,"connection:s/connection","fault:s/fault","enabled:b/enabled","active:b/active","rpm:rpm","hz:nominal_Hz","poles:poles","field:field","reactionTorque:reaction_Nm","meanReactionTorque:mean_reaction_Nm","armatureInductance:armature_H","armatureStoredJ:armature_stored_J","armatureDampingJ:armature_numerical_J","armatureAuditJ:armature_audit_J","thermalCapacity:thermal_capacity_J_K","mechanicalJ:shaft_J","electricalJ:output_J","lossJ:loss_J","temperature:temperature_C","peakVoltage:recorded_peak_V","peakCurrent:recorded_peak_A","voltageLimit:voltage_limit_V","currentLimit:current_limit_A","temperatureLimit:temperature_limit_C");
                for(int j=0;j<3;j++)v.copy(t,"v"+j+":phase"+j+".rms_V","i"+j+":phase"+j+".rms_A","w"+j+":phase"+j+".active_W");
            }
            case "cell_charger" -> {
                v.copy(t,"chemistry:s/chemistry","rating:s/rating","mode:s/mode","status:s/state","fault:s/fault",
                    "series:series_groups","parallel:parallel_cells","amps:limit_A","target:target_V","ratedW:rated_W",
                    "stored:stored_J","capacity:capacity_J","loss:loss_J","inputJ:input_J","outputJ:output_J","unresolved:unresolved_J","deliveredAh:delivered_Ah","complete:b/complete");
                if(t.getBoolean("measured"))v.copy(t,"inV:input_V","inA:input_A","outV:output_V","outA:output_A","inputW:input_W","outputW:output_W");
            }
            case "cell_pack" -> {
                v.copy(t,"chemistry:s/chemistry","reference:s/reference","case:s/enclosure","configured:b/configured",
                    "nominalV:nominal_V","nominalAh:nominal_Ah","series:series_groups","parallel:parallel_cells","busbar:busbar_mm2","massKg:mass_kg","occupied:volume_fraction","busbarR:busbar_ohm",
                    "copperKg:copper_kg","chargeV:charge_V","cutV:cutoff_V","maxCharge:max_charge_A","continuous:continuous_A",
                    "ambient:ambient_C","soc:soc_fraction","maxSOC:max_soc_fraction","soh:soh_fraction",
                    "capacity:capacity_Ah","remainingAh:remaining_Ah","temperature:temperature_C","cycles:cycles",
                    "damage:damage","ocv:open_circuit_V","resistance:internal_ohm","polarization:polarization_V",
                    "chemicalJ:chemical_J","rcJ:polarization_J","heatJ:heat_J","terminalJ:terminal_J","balanceHeatJ:balance_heat_J",
                    "bmsInstalled:b/bms_installed","bmsEnabled:b/bms_enabled","bmsBalance:b/bms_balance","bmsTrip:s/bms_trip","thermalLinks:thermal_links");
                if(t.getBoolean("measured"))v.copy(t,"voltage:terminal_V","current:discharge_A","power:output_W","dt:step_s");
            }
            case "battery" -> {
                v.copy(t,"chemistry:s/chemistry","soc:soc_fraction","soh:soh_fraction","polarization:polarization_V",
                    "temperature:temperature_C","cycles:cycles","damage:damage","heatJ:heat_J","terminalJ:terminal_J",
                    "fault:s/fault","configured:b/configured","ocv:open_circuit_V","capacity:capacity_Ah","remainingAh:remaining_Ah","nominalV:nominal_V","resistance:internal_ohm","chemicalJ:chemical_J","rcJ:polarization_J");
                if(t.getBoolean("measured"))v.copy(t,"voltage:terminal_V","current:discharge_A","dt:step_s");
            }
            case "grid" -> {
                v.copy(t,"rating:rated_A","voltage:rated_V","limit:limit_A","heat:thermal_state","loss:loss_J",
                    "insulationWear:insulation_wear","peak:peak_V","motion:motion_step","conducting:b/conducting","earthQuality:earth_quality","earthResistance:earth_ohm","earthSampled:b/earth_sampled","gap:gap_m","weatherWet:b/weather_wet");
                v.copy(t,"dividerRatio:nominal_divider_ratio");
                v.meter(t,"main.");
                if(t.getBoolean("primaryMeasured"))v.copy(t,"primaryV:primary.rms_V");
                if(t.getBoolean("secondaryMeasured"))v.copy(t,"auxI:secondary.rms_A");
                if(t.getBoolean("aux"))v.copy(t,"auxV:secondary.rms_V","burdenI:burden.rms_A");
            }
            case "supervisor" -> {v.copy(t,"p:primary_turns","s:secondary_turns","segments:core_sections","energy:magnetic_J","flux:flux_Wb","saturated:b/saturated");var coils=t.getList("coils",Tag.TAG_COMPOUND);for(int i=0;i<coils.size();i++)v.meter(coils.getCompound(i),"winding_"+(i+1)+".");}
            case "tesla" -> v.copy(t,"fault:s/fault","p:primary_turns","s:secondary_turns","stored:stored_J",
                "heat:heat_J","input:input_W","loss:loss_J","emittedW:emitted_W","discharge:last_discharge_J","arcMode:s/arc_mode");
            default -> {
                v.copy(t,"resistance:setting_ohm","actualR:actual_ohm","temperature:temperature_C","energy:energy_J",
                    "thermalJ:thermal_J","damage:damage","value:component_value","stored:stored_state","reactiveVoltage:history_V","reactiveCurrent:history_A");
                v.meter(t,"main.");
            }
        }
        return v.finish(kind,residency,Origin.LIVE_MODEL,terminals);
    }
    static DeviceObservation checkpoint(String kind,int terminals,Residency residency,CompoundTag root){
        var v=new Values();
        if(root.contains("IEDTesla",Tag.TAG_COMPOUND))v.copy(root.getCompound("IEDTesla"),"formed:b/formed","enabled:b/enabled","p:primary_turns","s:secondary_turns","stored:stored_J","heat:heat_J","loss:loss_J","fault:s/fault");
        else if(root.contains("IEDLeadCharger",Tag.TAG_COMPOUND))v.copy(root.getCompound("IEDLeadCharger"),"volts:absorption_V","floatV:float_V","amps:limit_A","enabled:b/enabled","storedJ:stored_J","lossJ:loss_J","unresolvedJ:unresolved_J","fault:s/fault");
        else if(root.contains("IEDCellCharger",Tag.TAG_COMPOUND))v.copy(root.getCompound("IEDCellCharger"),
            "chemistry:s/chemistry","series:series_groups","parallel:parallel_cells","amps:limit_A","enabled:b/enabled",
            "stored:stored_J","loss:loss_J","inputJ:input_J","outputJ:output_J","unresolved:unresolved_J","fault:s/fault");
        else if(root.contains("IEDCellPack",Tag.TAG_COMPOUND)){
            var pack=root.getCompound("IEDCellPack");v.copy(pack,"ambient:ambient_C","numericalFault:b/isolated","fault:s/fault");
            boolean assembled=pack.contains("design",Tag.TAG_COMPOUND)&&pack.contains("state",Tag.TAG_COMPOUND);v.b("configured",assembled);
            if(assembled){
                var design=pack.getCompound("design");v.copy(design,"chemistry:s/chemistry","case:s/enclosure","series:series_groups","parallel:parallel_cells","busbar:busbar_mm2");
                var state=pack.getCompound("state");v.copy(state,"terminalJ:terminal_J","balanceHeatJ:balance_heat_J");
                var groups=state.getList("groups",Tag.TAG_COMPOUND);
                if(!groups.isEmpty()){
                    double minSoc=1,maxSoc=0,minSoh=1,temp=-100,cycles=0,damage=0,heat=state.getDouble("busbarHeatJ")+state.getDouble("balanceHeatJ");boolean failed=false;
                    for(int i=0;i<groups.size();i++){var g=groups.getCompound(i);minSoc=Math.min(minSoc,g.getDouble("soc"));maxSoc=Math.max(maxSoc,g.getDouble("soc"));minSoh=Math.min(minSoh,g.getDouble("soh"));temp=Math.max(temp,g.getDouble("temperature"));cycles=Math.max(cycles,g.getDouble("cycles"));damage=Math.max(damage,g.getDouble("damage"));heat+=g.getDouble("heatJ");failed|=g.getBoolean("failed");}
                    v.n("soc_fraction",minSoc);v.n("max_soc_fraction",maxSoc);v.n("soh_fraction",minSoh);v.n("temperature_C",temp);v.n("cycles",cycles);v.n("damage",damage);v.n("heat_J",heat);v.b("failed",failed);
                }
            }
            if(pack.contains("bms",Tag.TAG_COMPOUND))v.copy(pack.getCompound("bms"),"installed:b/bms_installed","enabled:b/bms_enabled","balance:b/bms_balance","trip:s/bms_trip");
        }
        else if(root.contains("IEDBattery",Tag.TAG_COMPOUND))v.copy(root.getCompound("IEDBattery"),
            "chemistry:s/chemistry","soc:soc_fraction","soh:soh_fraction","polarization:polarization_V","temperature:temperature_C",
            "cycles:cycles","damage:damage","heatJ:heat_J","terminalJ:terminal_J","failed:b/failed","isolated:b/isolated","fault:s/fault");
        else if(root.contains("IEDDevice",Tag.TAG_COMPOUND))v.copy(root.getCompound("IEDDevice"),
            "resistance:setting_ohm","value:component_value","temperature:temperature_C","dissipated:energy_J","damage:damage",
            "failed:b/failed","reactiveVoltage:history_V","reactiveCurrent:history_A");
        else if(root.contains("IEDTransformer",Tag.TAG_COMPOUND))v.copy(root.getCompound("IEDTransformer"),
            "p:primary_setting_turns","s:secondary_setting_turns","formed:b/formed","w:width_blocks","h:height_blocks","pc:primary_sections","sc:secondary_sections");
        else if(root.contains("IEDPhase",Tag.TAG_COMPOUND))v.copy(root.getCompound("IEDPhase"),
            "volts:nominal_V","hz:nominal_Hz","resistance:source_ohm","trip:trip_A","length:line_m","rp:line_ohm_per_m","lp:line_H_per_m",
            "cp:line_F_per_m","enabled:b/enabled","tripped:b/tripped","tripCause:s/trip_cause");
        else if(root.contains("IEDConverter",Tag.TAG_COMPOUND))v.copy(root.getCompound("IEDConverter"),
            "formed:b/formed","fault:b/fault","enabled:b/enabled","faultCode:s/fault_code","volts:nominal_V","hz:nominal_Hz",
            "storedJ:stored_J","heat:thermal_state","lossJ:loss_J","unresolvedJ:unresolved_J","load:load");
        else if(root.contains("IEDProtection",Tag.TAG_COMPOUND))v.copy(root.getCompound("IEDProtection"),
            "requested:b/requested","closed:b/closed","tripped:b/tripped","cause:s/trip_cause","lossJ:loss_J","surgeEnergy:surge_J",
            "amps:setting_A","leakage:leakage_A","nominal:nominal_V","delay:delay_s");
        else if(root.contains("IEDGrid",Tag.TAG_COMPOUND))v.copy(root.getCompound("IEDGrid"),
            "closed:b/requested","tripped:b/tripped","failed:b/failed","heat:thermal_state","loss:loss_J","insulationWear:insulation_wear","motion:motion_step");
        else if(root.contains("IEDSource",Tag.TAG_COMPOUND))v.copy(root.getCompound("IEDSource"),
            "Enabled:b/enabled","Tripped:b/tripped","DC:nominal_dc_V","RMS:nominal_ac_V","Hz:nominal_Hz","Resistance:source_ohm","TripAmps:trip_A",
            "DeliveredJ:delivered_J","InternalLossJ:loss_J");
        return v.finish(kind,residency,Origin.CHECKPOINT,terminals);
    }
}
