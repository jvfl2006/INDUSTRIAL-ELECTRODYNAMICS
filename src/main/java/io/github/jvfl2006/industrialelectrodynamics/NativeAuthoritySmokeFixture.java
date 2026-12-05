package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import com.mojang.logging.LogUtils;

/** CI-only fixture in a freshly generated, disposable dedicated server.
 * Inert unless BOTH the explicit environment flag and exact test level name match.
 * No public command, player data, production world mutation or persistent activation. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class NativeAuthoritySmokeFixture {
    private static final boolean ENABLED="1".equals(System.getenv("IED_AUTHORITY_SMOKE"));
    private static int phase,age;
    private static BlockPos a,b;
    private static long frozenSamples;
    private static int nativeTicks;
    private static void require(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent ev){
        if(!ENABLED||ev.phase!=TickEvent.Phase.END||!(ev.level instanceof ServerLevel l)||l!=l.getServer().overworld()
            ||!l.getServer().isDedicatedServer()||!"ied_authority_smoke_world".equals(l.getServer().getWorldData().getLevelName())||phase>=5)return;
        try{
            require(l.players().isEmpty(),"unexpected players in CI fixture");
            age++;
            require(age<600,"fixture exceeded tick budget");
            if(phase==0){
                require(l.getGameTime()<1000,"fixture requires newly generated world");
                var spawn=l.getSharedSpawnPos();int x=(spawn.getX()>>4)*16+4,z=(spawn.getZ()>>4)*16+4;
                a=new BlockPos(x,spawn.getY()+6,z);b=a.offset(4,0,0);
                if(!l.hasChunkAt(a))return;
                require(l.getBlockState(a).isAir()&&l.getBlockState(b).isAir(),"fixture positions occupied");
                require(l.setBlock(a,LabRegistry.SOURCE.get().defaultBlockState(),3),"source placement");
                require(l.setBlock(b,LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState(),3),"resistor placement");
                phase=1;age=0;return;
            }
            if(phase==1&&age>=30){
                require(l.getBlockEntity(a) instanceof ProgrammableSourceEntity,"missing source");
                var source=(ProgrammableSourceEntity)l.getBlockEntity(a);
                source.earthReference(false);source.configure(new SourceSettings(true,24,0,0,0,.25,100));
                for(int i=0;i<2;i++){
                    var from=new BlockWireEndpoint(a,i);var to=new BlockWireEndpoint(b,i);
                    require(from.isValid(l)&&to.isValid(l),"fixture terminals not initialized");
                    var cable=IedHangingCableEntity.create(l,from,to,new ItemStack(LabRegistry.GRID_ITEMS.get("ied_copper_16_insulated").get(),2));
                    require(l.tryAddFreshEntityWithPassengers(cable),"fixture cable spawn");
                }
                phase=2;age=0;return;
            }
            if(phase==2&&age>=40){
                var source=(ProgrammableSourceEntity)l.getBlockEntity(a);
                require(source.sourceModel().solvedSamples()>0,"legacy did not solve");
                require(EmbeddedWorldBridge.preflight(l).problems()==0,"fixture preflight failed");
                frozenSamples=source.sourceModel().solvedSamples();
                NativeAuthorityRuntime.request(l,5,128);phase=3;age=0;return;
            }
            if(phase==3){
                var source=(ProgrammableSourceEntity)l.getBlockEntity(a);
                String status=NativeAuthorityRuntime.status(l);
                if(status.contains("ABORTED"))throw new IllegalStateException(status);
                if(NativeAuthorityRuntime.suppressed(l)){
                    nativeTicks++;require(source.sourceModel().solvedSamples()==frozenSamples,"legacy source advanced during native tick");
                    var grid=NativeAuthorityRuntime.active(l);require(grid!=null,"native authority unavailable");
                    var id=grid.deviceAt(a.asLong()).orElseThrow();
                    var observation=grid.observeSource(id).snapshot().orElseThrow();
                    require(observation.deliveredJoules()>0,"native source did not deliver energy");
                    if(status.contains("COMPLETE")){require(nativeTicks==5,"native tick count "+nativeTicks);phase=4;age=0;}
                }
                return;
            }
            if(phase==4){
                var source=(ProgrammableSourceEntity)l.getBlockEntity(a);
                var journal=NativeAuthorityJournal.open(l).record();
                require("COMPLETE".equals(journal.getString("Phase"))&&journal.getInt("Solved")==5,"journal not complete");
                require(!NativeAuthorityRuntime.suppressed(l),"legacy did not resume");
                require(source.sourceModel().solvedSamples()>frozenSamples,"legacy source did not resume");
                require(journal.contains("Initial",10)&&journal.contains("Result",10)&&!journal.getCompound("Initial").equals(journal.getCompound("Result")),"missing native evidence");
                LogUtils.getLogger().info("IED_AUTHORITY_SMOKE_PASS: 5 native ticks; zero legacy advances while fenced; legacy resumed; checkpoint evidence retained");
                phase=5;l.getServer().halt(false);
            }
        }catch(RuntimeException|LinkageError ex){
            phase=5;LogUtils.getLogger().error("IED_AUTHORITY_SMOKE_FAIL",ex);l.getServer().halt(false);
        }
    }
}
