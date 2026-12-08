package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import java.util.List;
import java.util.UUID;

/** Disposable Minecraft CI fixture. Uses the existing ordinary game test
 * source and actual registered blocks. Never injects generator mechanical
 * samples or simulates Create speeds; the game's native bridge owns them. */
final class NativeCreateGameChainFixture {
    private final BlockPos clutch,rotor,pickup,winding,source,converter,transformer,terminal,load,meter;
    private final List<BlockPos> placed,devices;
    private final int priorDevices,priorCables;
    private long started;
    private int phase;
    NativeCreateGameChainFixture(BlockPos base,EmbeddedPermanentGrid grid){
        clutch=base;rotor=base.west();pickup=base.west(2);winding=rotor.above();
        source=base.offset(-1,2,3);converter=base.offset(-6,0,1);
        transformer=base.offset(-7,0,4);terminal=base.offset(-6,0,5);
        load=base.offset(-4,0,5);meter=base.offset(-3,0,5);
        placed=List.of(clutch,rotor,pickup,winding,source,converter,transformer,terminal,load,meter);
        devices=List.of(pickup,winding,source,converter,transformer,terminal,load,meter);
        priorDevices=grid.status().devices();priorCables=grid.status().cables();
    }
    private static void require(boolean ok,String msg){if(!ok)throw new IllegalStateException("Create game chain: "+msg);}
    private static void put(ServerLevel level,BlockPos p,BlockState s){
        require(NativeLoadedWorld.loaded(level,p)&&level.isEmptyBlock(p)&&level.setBlock(p,s,3),"placement "+p);
    }
    private static UUID id(EmbeddedPermanentGrid g,BlockPos p){return g.deviceAt(p.asLong()).orElseThrow();}
    private static void wire(ServerLevel l,BlockPos a,int ap,BlockPos b,int bp){
        var material=NativeCableMaterial.of(CableProfile.IED_COPPER_16_INSULATED);
        var first=NativeCablePlacement.select(l,new CableSavedState.Endpoint(a,ap));
        var second=NativeCablePlacement.select(l,new CableSavedState.Endpoint(b,bp));
        require(NativeAuthorityRuntime.installNativeCable(l,NativeCablePlacement.prepare(l,first,second,material,-1)),"native cable "+a+" to "+b);
    }
    void place(ServerLevel l,long tick){
        var axis=Direction.Axis.X;
        put(l,clutch,GeneratorRegistry.CLUTCH.get().defaultBlockState().setValue(BlockStateProperties.FACING,Direction.EAST));
        put(l,rotor,GeneratorRegistry.ROTOR.get().defaultBlockState().setValue(BlockStateProperties.AXIS,axis));
        put(l,pickup,GeneratorRegistry.COMMUTATOR.get().defaultBlockState().setValue(BlockStateProperties.AXIS,axis));
        put(l,winding,GeneratorRegistry.WINDING.get().defaultBlockState().setValue(BlockStateProperties.AXIS,Direction.Axis.Y));
        put(l,source,LabRegistry.SOURCE.get().defaultBlockState());
        var block=LabRegistry.CONVERTERS.get(ConverterKind.LAB_EXTENDED_INVERTER_SINGLE).get();
        var state=block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH).setValue(CabinetAssembly.LARGE,true);
        var layout=CabinetLayout.of(ConverterKind.LAB_EXTENDED_INVERTER_SINGLE);
        for(int i=0;i<layout.cells();i++){
            var p=CabinetAssembly.cell(converter,Direction.NORTH,layout,i);
            require(NativeLoadedWorld.loaded(l,p)&&l.isEmptyBlock(p),"cabinet footprint unavailable");
        }
        put(l,converter,state);block.setPlacedBy(l,converter,state,null,new ItemStack(block));
        require(CabinetAssembly.complete(l,converter,state),"cabinet incomplete");
        put(l,transformer,LabRegistry.TRANSFORMER.get().defaultBlockState());
        put(l,terminal,LabRegistry.GRID.get(GridKind.LAB_EXTENDED_TERMINAL).get().defaultBlockState());
        put(l,load,LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState());
        put(l,meter,LabRegistry.DEVICES.get(LabKind.QUALITY_RECORDER).get().defaultBlockState());
        started=tick;phase=1;
    }
    boolean step(ServerLevel l,NativeAuthoritySavedData owner){
        var g=owner.grid();long now=owner.totalTicks();
        if(phase==1){
            if(devices.stream().anyMatch(p->g.deviceAt(p.asLong()).isEmpty())){
                require(now-started<40,"native device registration timeout");return false;
            }
            // This fixed gameplay scene drives the commutator in the negative direction.
            // Connect its observed positive terminal to the inverter positive input.
            for(int i=0;i<2;i++){wire(l,source,i,winding,i);wire(l,pickup,1-i,converter,i);wire(l,converter,i+2,transformer,i);}
            wire(l,transformer,2,terminal,0);wire(l,terminal,1,load,0);
            wire(l,load,1,transformer,3);wire(l,load,0,meter,0);wire(l,load,1,meter,1);
            ((NativeProgrammableSourceEntity)l.getBlockEntity(source)).configure(new SourceSettings(true,15,0,0,0,.1,1000));
            var loadView=(IedDeviceBlockEntity)l.getBlockEntity(load);
            require(NativeAuthorityRuntime.configureResistor(l,loadView,100),"fixture load settings");
            started=now;phase=2;return false;
        }
        if(phase==2){
            var generator=g.livePanel(id(g,pickup));
            if(Math.abs(generator.getDouble("rpm"))<.1||Math.abs(generator.getDouble("field"))<.1||Math.abs(generator.getDouble("emf"))<1){
                require(now-started<200,"actual rotor/excitation did not produce ordinary game output: "+generator);return false;
            }
            double bus=g.livePanel(id(g,converter)).getDouble("bus");
            require(Double.isFinite(bus)&&bus>1,"unexpected DC input polarity in ordinary game fixture: "+bus);
            var view=(IedDeviceBlockEntity)l.getBlockEntity(converter);
            var cfg=NativePanelDispatch.read(l,view);cfg.putDouble("volts",12);cfg.putDouble("hz",50);cfg.putBoolean("enabled",true);
            NativePanelDispatch.apply(l,view,cfg);
            started=now;phase=3;return false;
        }
        if(phase==3){
            var cv=g.livePanel(id(g,converter));var qr=g.livePanel(id(g,meter));
            var generated=g.livePanel(id(g,pickup));
            var resistor=g.deviceState(id(g,load)).getCompound("IEDDevice");
            boolean delivered=cv.getBoolean("live")&&cv.getDouble("inputJ")>.01&&cv.getDouble("outputJ")>.001&&qr.getBoolean("measured")
                &&qr.getDouble("vrms")>.01&&resistor.getDouble("dissipated")>.001&&Math.abs(generated.getDouble("reactionTorque"))>1e-5;
            if(!delivered){
                require(now-started<240,"actual Create game chain did not deliver measured energy: "+cv+" / recorder RMS="+qr.getDouble("vrms")+" J="+qr.getDouble("joules")+" / "+generated);return false;
            }
            require(cv.getBoolean("enabled")&&!cv.getBoolean("fault"),"converter fault");
            require(cv.getDouble("outputJ")<=cv.getDouble("inputJ")+1e-5,"converter energy ledger");
            require(qr.getCompound("qualityHistory").getList("windows",10).size()>0,"missing measured history");
            var stop=new net.minecraft.nbt.CompoundTag();stop.putBoolean("stop",true);
            require(NativeAuthorityRuntime.configureFamily(l,(IedDeviceBlockEntity)l.getBlockEntity(converter),stop),"converter stop");
            ((NativeProgrammableSourceEntity)l.getBlockEntity(source)).setEnabled(false);
            require(!g.livePanel(id(g,converter)).getBoolean("enabled"),"converter retained enabled state");
            for(int i=placed.size()-1;i>=0;i--)require(l.removeBlock(placed.get(i),false),"fixture cleanup "+placed.get(i));
            require(g.status().devices()==priorDevices&&g.status().cables()==priorCables,"fixture changed durable graph");
            com.mojang.logging.LogUtils.getLogger().info("IED_NATIVE_CREATE_GAME_CHAIN_PASS: actual Create rotation, native generator, converter, compact transformer, distribution, load, quality recorder, energy ledger and cleanup");
            phase=4;return true;
        }
        return phase==4;
    }
}
