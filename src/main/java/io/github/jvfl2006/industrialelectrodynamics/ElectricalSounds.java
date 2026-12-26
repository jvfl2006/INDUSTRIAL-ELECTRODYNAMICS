package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.*;
final class ElectricalSounds {
 static final DeferredRegister<SoundEvent> EVENTS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,IndustrialElectrodynamics.MOD_ID);
 static final RegistryObject<SoundEvent> ARC=register("arc_crackle"), HUM=register("tesla_hum"), GENERATOR=register("generator"), TRANSFORMER=register("transformer"), SPARK=register("spark"), MAGNETIZING=register("magnetizing");
 static final RegistryObject<SoundEvent> ARC_SNAP=register("arc_snap"), ARC_IMPACT=register("arc_impact"), ARC_TAIL=register("arc_tail"), ARC_SUSTAIN=register("arc_sustain"), ARC_ROAR=register("arc_roar"), CORONA=register("corona_hiss");
 static final RegistryObject<SoundEvent> LEVIATHAN_SHAFT=register("leviathan_shaft"),LEVIATHAN_STEAM=register("leviathan_steam"),LEVIATHAN_BEARING=register("leviathan_bearing"),LEVIATHAN_ALARM=register("leviathan_alarm");
 static final RegistryObject<SoundEvent> LEVIATHAN_VENT_OPEN=register("leviathan_vent_open"),LEVIATHAN_VENT_HISS=register("leviathan_vent_hiss"),LEVIATHAN_VENT_CLOSE=register("leviathan_vent_close");
 static final java.util.List<RegistryObject<SoundEvent>> SIRENS=java.util.List.of(
  register("siren_nuclear_whoop"), register("siren_air_raid"), register("siren_klaxon_horn"), register("siren_scram_bell"),
  register("siren_warn_beep"), register("siren_geiger_burst"), register("siren_steam_whistle"), register("siren_chime_info"),
  register("siren_containment_breach"), register("siren_reactor_trip"), register("siren_coolant_low"), register("siren_overtemp_pulse"),
  register("siren_grid_fault"), register("siren_overspeed"), register("siren_evacuate"), register("siren_all_clear"),
  register("siren_buzzer_relay"), register("siren_sonar_ping"), register("siren_arc_alarm"), register("siren_master_caution")
 );
 private static RegistryObject<SoundEvent> register(String id){return EVENTS.register(id,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(IndustrialElectrodynamics.MOD_ID,id)));}
}
