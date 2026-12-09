package io.github.jvfl2006.industrialelectrodynamics;

import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.id;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.put;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.wire;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import com.mojang.logging.LogUtils;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;

/** Disposable Minecraft fixture for the separately modeled game core groups. */
final class NativeIndependentCoreFixture {
    private final BlockPos master,bridge;
    private final BlockPos[] primaries=new BlockPos[2],secondaries=new BlockPos[2],sources=new BlockPos[2],loads=new BlockPos[2];
    private final List<BlockPos> coreCells=new ArrayList<>();
    private final int originalDevices,originalCables;
    private final long placedAt;
    private long started;
    private int phase;
    private UUID supervisor;
    private double firstEnergy,baseHeat;
    private final List<BlockPos> activeCore=new ArrayList<>();
    private final List<BlockPos> extensions=new ArrayList<>();

    NativeIndependentCoreFixture(ServerLevel level,BlockPos base,EmbeddedPermanentGrid grid,long tick){
        master=base;bridge=base.offset(2,6,0);placedAt=tick;
        originalDevices=grid.status().devices();originalCables=grid.status().cables();
        put(level,master,LabRegistry.EXPERIMENTAL_SUPERVISOR.get().defaultBlockState());
        for(int group=0;group<2;group++){
            int bottom=-1+8*group,top=bottom+6;
            for(int x=1;x<=3;x++)for(int y=bottom;y<=top;y++){
                if(x==2&&y!=bottom&&y!=top)continue;
                var pos=base.offset(x,y,0);
                var block=x!=2&&y==bottom+1?(x==1?LabRegistry.LINKED_PRIMARY.get():LabRegistry.LINKED_SECONDARY.get()):LabRegistry.PARTS.get("module_core_straight").get();
                put(level,pos,block.defaultBlockState());coreCells.add(pos);
                if(y==bottom+1){if(x==1)primaries[group]=pos;else if(x==3)secondaries[group]=pos;}
            }
            sources[group]=base.offset(-2,8*group,2);loads[group]=base.offset(6,8*group,2);
            put(level,sources[group],LabRegistry.SOURCE.get().defaultBlockState());
            put(level,loads[group],LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState());
        }
        put(level,bridge,LabRegistry.PARTS.get("module_core_straight").get().defaultBlockState());
    }
    private static void require(boolean condition,String reason){if(!condition)throw new IllegalStateException("Independent game core fixture: "+reason);}
    private double loadEnergy(EmbeddedPermanentGrid grid,int index){return grid.deviceState(id(grid,loads[index])).getCompound("IEDDevice").getDouble("dissipated");}
    private void enable(ServerLevel level,int group,boolean enabled){
        ((NativeProgrammableSourceEntity)level.getBlockEntity(sources[group])).configure(new SourceSettings(enabled,0,24,60,0,.25,100));
    }
    private net.minecraft.nbt.CompoundTag firstSecondary(EmbeddedPermanentGrid grid){
        for(var tag:grid.livePanel(supervisor).getList("coils",10)){
            var c=(net.minecraft.nbt.CompoundTag)tag;
            if(c.getLong("windingPos")==secondaries[0].asLong())return c;
        }
        throw new IllegalStateException("Missing volume winding");
    }
    private void extend(ServerLevel level,BlockPos pos,net.minecraft.core.Direction parent){
        put(level,pos,LabRegistry.PARTS.get("uhv_winding_extension").get().defaultBlockState().setValue(UhvCorePackBlock.FACING,parent));
        extensions.add(pos);
    }
    boolean step(ServerLevel level,NativeAuthoritySavedData owner){
        var grid=owner.grid();long tick=owner.totalTicks();
        if(phase==0){
            var token=grid.deviceAt(master.asLong());
            if(token.isEmpty()||!grid.livePanel(token.get()).getBoolean("formed")){
                require(tick-placedAt<80,"physical formation timeout");return false;
            }
            supervisor=token.get();var panel=grid.livePanel(supervisor);
            require(panel.getInt("segments")==33&&panel.getInt("magneticPathCount")==2&&panel.getList("coils",10).size()==4,"formation counts "+panel);
            require(PersistentGridFootprint.read(grid.deviceState(supervisor)).verify(level)==PersistentGridFootprint.Status.COMPLETE,"physical footprint");
            require(firstSecondary(grid).getInt("capacity")==400,"original winding capacity");
            var anchor=secondaries[0];
            extend(level,anchor.east(),net.minecraft.core.Direction.WEST);
            extend(level,anchor.east(2),net.minecraft.core.Direction.WEST);
            extend(level,anchor.east().south(),net.minecraft.core.Direction.NORTH);
            started=tick;phase=10;return false;
        }
        if(phase==10){
            var panel=grid.livePanel(supervisor);
            if(!panel.getBoolean("formed")||panel.getList("windingExtensions",10).size()!=3){
                require(tick-started<80,"volume reformation timeout");return false;
            }
            var secondary=firstSecondary(grid);
            require(secondary.getInt("capacity")==1600&&secondary.getInt("windingCells")==4,"occupied-cell capacity");
            var view=(IedDeviceBlockEntity)level.getBlockEntity(master);
            int slot=-1;
            for(int i=0;i<panel.getList("coils",10).size();i++)
                if(panel.getList("coils",10).getCompound(i).getLong("windingPos")==secondaries[0].asLong())slot=i;
            require(slot>=0,"volume winding slot");
            var config=new net.minecraft.nbt.CompoundTag();config.putInt("windingIndex",slot);
            config.putLong("windingPos",secondary.getLong("windingPos"));config.putInt("windingSections",1);config.putInt("windingTurns",1200);
            require(NativeAuthorityRuntime.configureFamily(level,view,config),"expanded winding setting");
            require(firstSecondary(grid).getInt("turns")==1200,"expanded turn count");
            config.putInt("windingTurns",100);
            require(NativeAuthorityRuntime.configureFamily(level,view,config),"restore ordinary fixture turns");
            var outer=extensions.remove(extensions.size()-1);
            require(level.removeBlock(outer,false),"remove outer winding layer");
            started=tick;phase=11;return false;
        }
        if(phase==11){
            var panel=grid.livePanel(supervisor);
            if(!panel.getBoolean("formed")||panel.getList("windingExtensions",10).size()!=2){
                require(tick-started<80,"volume contraction timeout");return false;
            }
            require(firstSecondary(grid).getInt("capacity")==1200,"contracted capacity");
            require(PersistentGridFootprint.read(grid.deviceState(supervisor)).verify(level)==PersistentGridFootprint.Status.COMPLETE,"volume footprint");
            LogUtils.getLogger().info("IED_NATIVE_VOLUMETRIC_WINDING_PASS: mounted layers increase capacity, accept expanded turns and contract on removal");
            baseHeat=panel.getDouble("heatCapacity");
            var anchor=master.offset(1,3,0);
            for(int i=1;i<=6;i++){
                var pos=anchor.north(i);put(level,pos,LabRegistry.PARTS.get("uhv_magnetic_volume").get().defaultBlockState().setValue(UhvCorePackBlock.FACING,net.minecraft.core.Direction.SOUTH));
                activeCore.add(pos);
            }
            started=tick;phase=12;return false;
        }
        if(phase==12){
            var panel=grid.livePanel(supervisor);
            if(!panel.getBoolean("formed")||panel.getInt("activeOuterCells")!=5){
                require(tick-started<80,"active core formation timeout");return false;
            }
            require(panel.getInt("reinforcementCount")==6&&panel.getDouble("heatCapacity")>baseHeat,"active outer layers not counted");
            require(PersistentGridFootprint.read(grid.deviceState(supervisor)).verify(level)==PersistentGridFootprint.Status.COMPLETE,"active core footprint");
            LogUtils.getLogger().info("IED_NATIVE_ACTIVE_CORE_VOLUME_PASS: six attached magnetic cells including five active outer layers");
            var groups=panel.getList("coils",10);
            for(int j=0;j<2;j++){
                int primary=-1,secondary=-1;
                for(int k=0;k<groups.size();k++){
                    var coil=groups.getCompound(k);
                    if(coil.getLong("windingPos")==primaries[j].asLong())primary=coil.getInt("magneticPath");
                    if(coil.getLong("windingPos")==secondaries[j].asLong())secondary=coil.getInt("magneticPath");
                }
                require(primary>=0&&primary==secondary&&primary==j,"physical winding group identity");
                for(int terminal=0;terminal<2;terminal++){
                    wire(level,sources[j],terminal,primaries[j],terminal);
                    wire(level,secondaries[j],terminal,loads[j],terminal);
                }
                require(NativeAuthorityRuntime.configureResistor(level,(IedDeviceBlockEntity)level.getBlockEntity(loads[j]),100),"load setting");
                enable(level,j,j==0);
            }
            started=tick;phase=1;return false;
        }
        if(phase==1){
            if(tick-started<40)return false;
            firstEnergy=loadEnergy(grid,0);
            require(firstEnergy>.001&&Math.abs(loadEnergy(grid,1))<1e-8,"idle group received energy");
            require(!grid.suspended(supervisor),"first group suspended");
            enable(level,1,true);started=tick;phase=2;return false;
        }
        if(phase==2){
            if(tick-started<40)return false;
            require(loadEnergy(grid,0)>firstEnergy&&loadEnergy(grid,1)>.001&&!grid.suspended(supervisor),"both groups must deliver game energy");
            for(int j=0;j<2;j++){enable(level,j,false);require(level.removeBlock(loads[j],false)&&level.removeBlock(sources[j],false),"circuit cleanup");}
            require(level.removeBlock(bridge,false),"bridge removal");
            started=tick;phase=3;return false;
        }
        if(tick<=started)return false;
        require(!grid.livePanel(supervisor).getBoolean("formed"),"split structure retained its stale circuit");
        require(!grid.deviceState(supervisor).getCompound("IEDSupervisor").contains("independentPaths"),"stale independent path metadata");
        require(level.removeBlock(master,false),"controller removal");
        for(var cell:activeCore)require(level.removeBlock(cell,false),"active core removal "+cell);
        for(var cell:extensions)require(level.removeBlock(cell,false),"extension removal "+cell);
        for(var cell:coreCells)require(level.removeBlock(cell,false),"core removal "+cell);
        require(grid.status().devices()==originalDevices&&grid.status().cables()==originalCables,"orphan game topology");
        LogUtils.getLogger().info("IED_NATIVE_INDEPENDENT_CORE_PASS: two physically placed independent game core groups, idle isolation, both loaded, bridge removal and clean topology");
        return true;
    }
}
