package io.github.jvfl2006.industrialelectrodynamics.ics;

import io.github.jvfl2006.industrialelectrodynamics.IndustrialElectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.LabRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Environment-gated production-binary integration smoke.
 *
 * This event runs only when a disposable CI process explicitly sets
 * IED_ICS_PRODUCTION_SMOKE=1; ordinary worlds are never modified or ticked.
 * The fixture makes Forge itself attest that IED, Architectury and HBM really
 * loaded, rather than inferring installation from filenames printed in logs.
 */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,
        bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class IcsProductionSmokeFixture {
    private IcsProductionSmokeFixture() {}

    @SubscribeEvent
    public static void started(ServerStartedEvent event){
        if(!"1".equals(System.getenv("IED_ICS_PRODUCTION_SMOKE")))return;
        try{
            var mods=ModList.get();
            if(!mods.isLoaded(IndustrialElectrodynamics.MOD_ID)
                    ||!mods.isLoaded("hbm_m")||!mods.isLoaded("architectury"))
                throw new IllegalStateException("Missing IED, HBM beta2 or Architectury mod");
            for(String name:new String[]{
                    "ics_monitor","ics_gauge","ics_graph","ics_indicator","ics_numitron",
                    "ics_button","ics_radio","ics_matrix","ics_data_cable"}){
                if(!ForgeRegistries.BLOCKS.containsKey(
                        new ResourceLocation(IndustrialElectrodynamics.MOD_ID,name)))
                    throw new IllegalStateException("ICS registered block missing: "+name);
            }
            if(!ForgeRegistries.BLOCK_ENTITY_TYPES.containsKey(
                    new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"ics_panel")))
                throw new IllegalStateException("ICS instrument entity type missing");
            var instrument=new IcsPanelEntity(BlockPos.ZERO,
                    LabRegistry.ICS_MONITOR.get().defaultBlockState());
            var snapshot=instrument.panel();
            if(!"ics_panel".equals(snapshot.getString("kind"))
                    ||!snapshot.hasUUID("token")||snapshot.getBoolean("linked")
                    ||!"OFFLINE".equals(snapshot.getString("quality")))
                throw new IllegalStateException("IED-ICS server instrument initialization invalid");
            Class<?> ror=Class.forName(
                    "com.hbm_m.api.redstoneoverradio.IRORValueProvider",
                    false,IcsProductionSmokeFixture.class.getClassLoader());
            if(ror.getMethod("provideRORValue",String.class).getReturnType()!=String.class)
                throw new IllegalStateException("HBM ROR getter has changed");
            Class<?> network=Class.forName(
                    "com.hbm_m.blockentity.network.radio.RTTYNetwork",
                    false,IcsProductionSmokeFixture.class.getClassLoader());
            if(network.getMethod("listen",net.minecraft.world.level.Level.class,
                    String.class).getReturnType()==void.class)
                throw new IllegalStateException("HBM RTTY receiver has changed");
            System.out.println("IED_ICS_PRODUCTION_SMOKE_PASS: IED=true HBM=true Architectury=true"
                    +" instruments=9 entity=ics_panel ROR=true RTTY=true dimension="
                    +event.getServer().overworld().dimension().location());
        }catch(Throwable error){
            System.err.println("IED_ICS_PRODUCTION_SMOKE_FAIL: "+error);
            throw new IllegalStateException("IED-ICS production binary integration smoke failed",error);
        }
    }
}
