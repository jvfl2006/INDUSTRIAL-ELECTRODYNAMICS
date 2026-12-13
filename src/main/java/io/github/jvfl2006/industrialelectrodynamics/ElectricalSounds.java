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
 private static RegistryObject<SoundEvent> register(String id){return EVENTS.register(id,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(IndustrialElectrodynamics.MOD_ID,id)));}
}
