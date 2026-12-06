package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class NativeGeneratorTopologyTest{
    static EmbeddedPermanentGrid.Device d(String type,int x,int y,int z,String k1,String v1,String k2,String v2){
        var n=new CompoundTag();n.putString(k1,v1);n.putString(k2,v2);var t=new CompoundTag();t.put("IEDGenerator",n);return new EmbeddedPermanentGrid.Device(UUID.randomUUID(),new BlockPos(x,y,z).asLong(),type,t);
    }
    @Test void connectsStraightAndCornerWithoutWorld(){
        var a=d(EmbeddedGeneratorDevices.WINDING,0,0,0,"seriesAxis","x","magneticAxis","y");
        var b=d(EmbeddedGeneratorDevices.HOUSING,1,0,0,"side0","west","side1","up");
        var c=d(EmbeddedGeneratorDevices.WINDING,1,1,0,"seriesAxis","y","magneticAxis","z");
        var contacts=NativeGeneratorTopology.contacts(List.of(a,b,c));
        assertEquals(2,contacts.size());assertTrue(contacts.stream().anyMatch(x->x.a().device().equals(b.id())||x.b().device().equals(b.id())));
        assertEquals(0,NativeGeneratorTopology.contacts(List.of(a,c)).size());
    }
}
