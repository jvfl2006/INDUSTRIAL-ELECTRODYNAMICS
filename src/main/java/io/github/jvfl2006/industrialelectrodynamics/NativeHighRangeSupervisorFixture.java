package io.github.jvfl2006.industrialelectrodynamics;

import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.id;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.put;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.wire;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import com.mojang.logging.LogUtils;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;

/** Disposable Minecraft-only high-range game fixture, not an engineering
 * design. Uses the existing game source, protection and cable simulation. */
final class NativeHighRangeSupervisorFixture {
    private final BlockPos master,source,load,primaryStart,primaryEnd,secondary;
    private final List<BlockPos> parts=new ArrayList<>();
    private final int originalDevices,originalCables;
    private long started;
    private int phase;
    private UUID supervisor;
    private static final double GAME_TEST_INPUT=46_000;

    NativeHighRangeSupervisorFixture(ServerLevel level,BlockPos pos,EmbeddedPermanentGrid grid,long tick){
        master=pos;source=pos.offset(-9,0,5);load=pos.offset(7,2,3);
        primaryStart=pos.offset(1,1,0);primaryEnd=pos.offset(1,4,0);secondary=pos.offset(5,2,0);
        originalDevices=grid.status().devices();originalCables=grid.status().cables();started=tick;
        put(level,master,LabRegistry.SUPERVISOR.get().defaultBlockState());
        for(int x=1;x<=5;x++)for(int y=0;y<=5;y++){
            if(x!=1&&x!=5&&y!=0&&y!=5)continue;
            var q=pos.offset(x,y,0);
            var block=x==1&&y>=1&&y<=4?LabRegistry.LINKED_PRIMARY.get():
                q.equals(secondary)?LabRegistry.LINKED_SECONDARY.get():LabRegistry.PARTS.get("module_core_straight").get();
            var state=block.defaultBlockState();
            if(x==1&&y>=1&&y<=4)state=state.setValue(CoilGeometry.START,y==1).setValue(CoilGeometry.END,y==4);
            put(level,q,state);parts.add(q);
        }
        var pack=pos.offset(3,0,-1);
        put(level,pack,LabRegistry.PARTS.get("uhv_core_pack").get().defaultBlockState().setValue(UhvCorePackBlock.FACING,Direction.SOUTH));parts.add(pack);
        for(int y=1;y<=4;y++)for(int z=1;z<=6;z++)for(int x=0;x<4;x++){
            var q=pos.offset(1-x,y,-z);
            put(level,q,LabRegistry.PARTS.get("uhv_winding_extension").get().defaultBlockState()
                .setValue(UhvCorePackBlock.FACING,x==0?Direction.SOUTH:Direction.EAST));parts.add(q);
        }
        NativeUhvDividerFixture.placeAssembly(level,source,LabRegistry.WIDE_SOURCE.get(),LargeEquipmentLayout.WIDE_SOURCE);
        put(level,load,LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState());
    }
    private static void require(boolean ok,String reason){if(!ok)throw new IllegalStateException("High-range game supervisor: "+reason);}
    private CompoundTag primary(CompoundTag panel){
        for(var entry:panel.getList("coils",10)){
            var coil=(CompoundTag)entry;
            if(coil.getLong("windingPos")==primaryStart.asLong())return coil;
        }
        throw new IllegalStateException("Missing high-range game winding");
    }
    boolean step(ServerLevel level,NativeAuthoritySavedData owner){
        var grid=owner.grid();long tick=owner.totalTicks();
        if(phase==0){
            var token=grid.deviceAt(master.asLong());
            if(token.isEmpty()||!grid.livePanel(token.get()).getBoolean("formed")||
                grid.deviceAt(source.asLong()).isEmpty()||grid.deviceAt(load.asLong()).isEmpty()){
                require(tick-started<100,"formation timeout");return false;
            }
            var panel=grid.livePanel(token.get());
            var winding=primary(panel);
            require(winding.getInt("capacity")==40000&&winding.getInt("sections")==4&&winding.getInt("windingCells")==100,"STANDARD physical winding volume");
            require(panel.getList("windingExtensions",10).size()==96,"STANDARD extension projection");
            require(panel.getInt("volumeCells")==115,"STANDARD total structure volume");
            require(level.removeBlock(master,false),"standard controller cleanup");
            put(level,master,LabRegistry.HV_INDUSTRIAL_SUPERVISOR.get().defaultBlockState());
            started=tick;phase=1;return false;
        }
        if(phase==1){
            var token=grid.deviceAt(master.asLong());
            if(token.isEmpty()||!grid.livePanel(token.get()).getBoolean("formed")){
                require(tick-started<100,"industrial formation timeout after STANDARD");return false;
            }
            supervisor=token.get();var panel=grid.livePanel(supervisor);
            var winding=primary(panel);
            require(winding.getInt("capacity")==40000&&winding.getInt("sections")==4,"physical game winding volume");
            int slot=-1;for(int j=0;j<panel.getList("coils",10).size();j++)
                if(panel.getList("coils",10).getCompound(j).getLong("windingPos")==primaryStart.asLong())slot=j;
            require(slot>=0,"game winding slot");
            var config=new CompoundTag();config.putInt("windingIndex",slot);config.putLong("windingPos",primaryStart.asLong());config.putInt("windingSections",4);config.putInt("windingTurns",winding.getInt("capacity"));
            require(NativeAuthorityRuntime.configureFamily(level,(IedDeviceBlockEntity)level.getBlockEntity(master),config),"winding configuration");
            wire(level,source,0,primaryStart,0);wire(level,source,1,primaryEnd,1);
            for(int j=0;j<2;j++)wire(level,secondary,j,load,j);
            require(NativeAuthorityRuntime.configureResistor(level,(IedDeviceBlockEntity)level.getBlockEntity(load),1000),"game load");
            var view=(NativeProgrammableSourceEntity)level.getBlockEntity(source);
            view.earthReference(false);view.configure(new SourceSettings(true,0,GAME_TEST_INPUT,60,0,.25,100));
            started=tick;phase=2;return false;
        }
        if(tick-started<40)return false;
        var panel=grid.livePanel(supervisor);
        var supply=grid.observeSource(id(grid,source)).snapshot().orElseThrow();
        var winding=primary(panel);
        double delivered=grid.deviceState(id(grid,load)).getCompound("IEDDevice").getDouble("dissipated");
        require(!grid.suspended(supervisor)&&!supply.tripped()&&!panel.getBoolean("insulationTripped"),"game protection or numerical fault "+panel);
        if(!winding.getBoolean("measured")||winding.getDouble("vrms")<GAME_TEST_INPUT*.9||delivered<=.001){
            require(tick-started<100,"high-range game delivery: "+winding+" / "+delivered);return false;
        }
        require(Double.isFinite(delivered)&&Double.isFinite(panel.getDouble("energy"))&&panel.getDouble("energy")>=0,"game energy");
        ((NativeProgrammableSourceEntity)level.getBlockEntity(source)).setEnabled(false);
        require(level.removeBlock(load,false)&&level.removeBlock(source,false),"game load/source cleanup");
        require(level.removeBlock(master,false),"game controller cleanup");
        for(var q:parts)require(level.removeBlock(q,false),"game part cleanup");
        require(grid.status().devices()==originalDevices&&grid.status().cables()==originalCables,"orphan game topology");
        LogUtils.getLogger().info("IED_NATIVE_HIGH_RANGE_SUPERVISOR_PASS: installed volumetric game winding, measured high-range input, load energy and clean removal");
        return true;
    }
}
