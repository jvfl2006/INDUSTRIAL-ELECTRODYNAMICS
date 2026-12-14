package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Proof that each external bushing reaches exactly its own native generator node. */
class IndustrialCollectorRemoteTopologyTest {
    static EmbeddedPermanentGrid.Device master(int id,BlockPos pos,Direction.Axis axis,boolean industrial){
        var info=new CompoundTag();
        info.putBoolean("industrial",industrial);
        info.putString("industrialAxis",axis.getName());
        var state=new CompoundTag();
        state.put("IEDGenerator",info);
        return new EmbeddedPermanentGrid.Device(new UUID(0,id),pos.asLong(),EmbeddedGeneratorDevices.AC_STAR,state);
    }
    static EmbeddedPermanentGrid.Device outlet(int id,BlockPos pos,EmbeddedPermanentGrid.Device master,int port,boolean remote){
        var info=new CompoundTag();
        info.putLong("target",master.position());
        info.putInt("port",port);
        info.putBoolean("industrialRemote",remote);
        var state=new CompoundTag();
        state.put("IEDGenerator",info);
        return new EmbeddedPermanentGrid.Device(new UUID(0,id),pos.asLong(),EmbeddedGeneratorDevices.CONNECTOR,state);
    }
    @Test void fourOutletsContactExactlyMatchingGeneratorPhasesOnAllAxes(){
        for(var axis:Direction.Axis.values()){
            var origin=new BlockPos(15,64,22);
            var core=master(1,origin,axis,true);
            var devices=new ArrayList<EmbeddedPermanentGrid.Device>();devices.add(core);
            for(int port=0;port<4;port++)
                devices.add(outlet(10+port,GeneratorElectricalBlock.IndustrialTerminal.position(origin,axis,port),core,port,true));
            var contacts=NativeGeneratorTopology.contacts(devices);
            assertEquals(4,contacts.size(),"must be exactly four phase/neutral paths for "+axis);
            for(int port=0;port<4;port++)
                assertTrue(contacts.contains(new NativeEarthTopology.Contact(
                    new EmbeddedPermanentGrid.Terminal(devices.get(port+1).id(),1),
                    new EmbeddedPermanentGrid.Terminal(core.id(),port))),"outlet "+port+" on "+axis);
            Collections.reverse(devices);
            assertEquals(new HashSet<>(contacts),new HashSet<>(NativeGeneratorTopology.contacts(devices)));
        }
    }
    @Test void mispositionedOrSpoofedOrLegacyContactsCannotJoinRemotely(){
        var origin=new BlockPos(15,64,22);
        var core=master(1,origin,Direction.Axis.Z,true);
        var good=GeneratorElectricalBlock.IndustrialTerminal.position(origin,Direction.Axis.Z,0);
        assertEquals(1,NativeGeneratorTopology.contacts(List.of(core,outlet(2,good,core,0,true))).size());
        assertTrue(NativeGeneratorTopology.contacts(List.of(core,outlet(2,good.above(),core,0,true))).isEmpty());
        assertTrue(NativeGeneratorTopology.contacts(List.of(core,outlet(2,good,core,1,true))).isEmpty());
        assertTrue(NativeGeneratorTopology.contacts(List.of(core,outlet(2,good,core,0,false))).isEmpty());
        var old=master(3,origin,Direction.Axis.Z,false);
        assertTrue(NativeGeneratorTopology.contacts(List.of(old,outlet(2,good,old,0,true))).isEmpty());
        var incompatible=master(4,origin,Direction.Axis.X,true);
        assertTrue(NativeGeneratorTopology.contacts(List.of(incompatible,outlet(2,good,incompatible,0,true))).isEmpty());
    }
}
