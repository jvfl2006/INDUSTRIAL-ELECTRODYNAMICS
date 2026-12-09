package io.github.jvfl2006.industrialelectrodynamics;

import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.id;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.put;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.wire;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import com.mojang.logging.LogUtils;

/** Ordinary game circuit exercising shared-path topology and actual load energy. */
final class NativeCoupledCoreFixture {
    private final BlockPos master,source,load,primary,secondary,shared;
    private final List<BlockPos> cells=new ArrayList<>();
    private final int originalDevices,originalCables;
    private long start;
    private int phase;
    private UUID supervisor;

    NativeCoupledCoreFixture(ServerLevel level,BlockPos pos,EmbeddedPermanentGrid grid,long tick){
        master=pos;start=tick;originalDevices=grid.status().devices();originalCables=grid.status().cables();
        source=pos.offset(-2,0,2);load=pos.offset(7,0,2);
        primary=pos.offset(1,0,0);secondary=pos.offset(5,2,0);shared=pos.offset(3,5,0);
        put(level,master,LabRegistry.EXPERIMENTAL_SUPERVISOR.get().defaultBlockState());
        for(int x=1;x<=5;x++)for(int y=-1;y<=9;y++){
            if(x%2==0&&y!=-1&&y!=9)continue;
            var q=pos.offset(x,y,0);
            var block=(x==1||x==5)&&y==0?LabRegistry.LINKED_PRIMARY.get():
                (x==1||x==5)&&y==2?LabRegistry.LINKED_SECONDARY.get():LabRegistry.PARTS.get("module_core_straight").get();
            put(level,q,block.defaultBlockState());cells.add(q);
        }
        put(level,source,LabRegistry.SOURCE.get().defaultBlockState());
        put(level,load,LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState());
    }
    private static void require(boolean ok,String why){if(!ok)throw new IllegalStateException("Coupled game fixture: "+why);}
    boolean step(ServerLevel level,NativeAuthoritySavedData owner){
        var grid=owner.grid();long tick=owner.totalTicks();
        if(phase==0){
            var token=grid.deviceAt(master.asLong());
            if(token.isEmpty()||!grid.livePanel(token.get()).getBoolean("formed")){
                require(tick-start<80,"shared structure formation timeout");return false;
            }
            supervisor=token.get();var panel=grid.livePanel(supervisor);
            require(panel.getBoolean("coupledModes")&&panel.getInt("magneticPathCount")==2,"shared mode count");
            require(panel.getList("coils",10).size()==4&&panel.getList("coils",10).stream().anyMatch(t->((net.minecraft.nbt.CompoundTag)t).getInt("magneticModeCount")>1),"shared winding modes");
            for(int i=0;i<2;i++){wire(level,source,i,primary,i);wire(level,secondary,i,load,i);}
            require(NativeAuthorityRuntime.configureResistor(level,(IedDeviceBlockEntity)level.getBlockEntity(load),100),"load");
            ((NativeProgrammableSourceEntity)level.getBlockEntity(source)).configure(new SourceSettings(true,0,24,60,0,.25,100));
            start=tick;phase=1;return false;
        }
        if(phase==1){
            if(tick-start<60)return false;
            var panel=grid.livePanel(supervisor);
            double delivered=grid.deviceState(id(grid,load)).getCompound("IEDDevice").getDouble("dissipated");
            require(!grid.suspended(supervisor)&&Double.isFinite(delivered)&&delivered>.001,"shared load received no energy");
            require(Double.isFinite(panel.getDouble("energy"))&&panel.getDouble("energy")>=0,"shared state energy");
            var history=grid.deviceState(supervisor).getCompound("IEDSupervisor").getCompound("history");
            require(history.contains("flux",6)&&history.contains("flux1",6),"mode histories");
            ((NativeProgrammableSourceEntity)level.getBlockEntity(source)).setEnabled(false);
            require(level.removeBlock(load,false)&&level.removeBlock(source,false),"load cleanup");
            require(level.removeBlock(shared,false),"shared limb removal");cells.remove(shared);
            start=tick;phase=2;return false;
        }
        if(tick<=start)return false;
        require(!grid.livePanel(supervisor).getBoolean("formed")||!grid.livePanel(supervisor).getBoolean("coupledModes"),"stale shared mode");
        require(level.removeBlock(master,false),"controller cleanup");
        for(var q:cells)require(level.removeBlock(q,false),"core cleanup");
        require(grid.status().devices()==originalDevices&&grid.status().cables()==originalCables,"orphan topology");
        LogUtils.getLogger().info("IED_NATIVE_COUPLED_CORE_PASS: formed shared game modes, cross-path load delivery, mode history and structural invalidation");
        return true;
    }
}
