package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class NativeGeneratorTopologyTest {
    static EmbeddedPermanentGrid.Device d(int id,String type,int x,int y,int z,String k1,String v1,String k2,String v2){
        var n=new CompoundTag();n.putString(k1,v1);n.putString(k2,v2);var t=new CompoundTag();t.put("IEDGenerator",n);return new EmbeddedPermanentGrid.Device(new UUID(0,id),new BlockPos(x,y,z).asLong(),type,t);
    }
    static EmbeddedPermanentGrid.Device coil(int id,int x,int y,int z,String axis,String magnetic){return d(id,EmbeddedGeneratorDevices.WINDING,x,y,z,"seriesAxis",axis,"magneticAxis",magnetic);}
    static EmbeddedPermanentGrid.Device connector(int id,int x,int y,int z,EmbeddedPermanentGrid.Device target,int port){
        var n=new CompoundTag();n.putLong("target",target.position());n.putInt("port",port);var t=new CompoundTag();t.put("IEDGenerator",n);return new EmbeddedPermanentGrid.Device(new UUID(0,id),new BlockPos(x,y,z).asLong(),EmbeddedGeneratorDevices.CONNECTOR,t);
    }
    @Test void existingTwoKilovoltExcitationRestartsWithoutChangingColdResistance(){
        var id=new UUID(0,1);var sid=new UUID(0,2);
        var winding=new CompoundTag();winding.putDouble("resistance",7.5);var wn=new CompoundTag();wn.put("IEDGenerator",winding);
        var source=new CompoundTag();source.putBoolean("Enabled",true);source.putBoolean("EarthReference",false);
        source.putDouble("DC",2000);source.putDouble("RMS",0);source.putDouble("Hz",0);source.putDouble("Phase",0);source.putDouble("Resistance",.25);source.putDouble("TripAmps",1000);
        var sn=new CompoundTag();sn.put("IEDSource",source);
        try(var grid=new EmbeddedPermanentGrid()){
            grid.importAll(List.of(new EmbeddedPermanentGrid.Device(id,new BlockPos(0,64,0).asLong(),EmbeddedGeneratorDevices.WINDING,wn),
                new EmbeddedPermanentGrid.Device(sid,new BlockPos(4,64,0).asLong(),"source",sn)),
                List.of(new EmbeddedPermanentGrid.Cable(new UUID(1,1),new EmbeddedPermanentGrid.Terminal(sid,0),new EmbeddedPermanentGrid.Terminal(id,0),.25),
                    new EmbeddedPermanentGrid.Cable(new UUID(1,2),new EmbeddedPermanentGrid.Terminal(sid,1),new EmbeddedPermanentGrid.Terminal(id,1),.25)));
            for(int tick=0;tick<15;tick++){grid.tick(tick,128);assertFalse(grid.suspended(id));}
            var before=grid.livePanel(id);
            assertEquals(7.5,before.getDouble("resistance"));assertEquals(.075,before.getDouble("inductance"),1e-12);
            assertTrue(before.getDouble("temperature")>20);assertTrue(Math.abs(before.getDouble("field"))<=12.501);
            try(var restored=EmbeddedPermanentGrid.restore(grid.save())){
                for(int tick=15;tick<25;tick++){restored.tick(tick,128);assertFalse(restored.suspended(id));}
                assertEquals(7.5,restored.livePanel(id).getDouble("resistance"));
                assertTrue(restored.livePanel(id).getDouble("heatJ")>before.getDouble("heatJ"));
            }
        }
    }
    @Test void rowsCornersAndConnectorsSelectWholeGroup(){
        var a=coil(1,0,0,0,"z","y");var b=coil(2,0,0,1,"z","y");var c=coil(3,1,0,0,"z","y");
        var h=d(4,EmbeddedGeneratorDevices.HOUSING,2,0,0,"side0","west","side1","up");
        var f=coil(5,2,1,0,"z","x");var isolated=coil(6,10,0,0,"z","y");
        var ca=connector(7,0,1,0,a,0);var cb=connector(8,0,1,1,b,1);
        var devices=List.of(a,b,c,h,f,isolated,ca,cb);
        var groups=NativeGeneratorTopology.groups(devices);var group=groups.get(a.id());
        assertEquals(4,group.windings().size());assertSame(group,groups.get(f.id()));assertEquals(1,groups.get(isolated.id()).windings().size());
        var links=NativeGeneratorTopology.contacts(devices);
        assertEquals(5,links.size());assertTrue(links.contains(new NativeEarthTopology.Contact(new EmbeddedPermanentGrid.Terminal(ca.id(),1),group.end(0))));
        assertTrue(links.contains(new NativeEarthTopology.Contact(new EmbeddedPermanentGrid.Terminal(cb.id(),1),group.end(1))));
        var rev=new ArrayList<>(devices);Collections.reverse(rev);assertEquals(links,NativeGeneratorTopology.contacts(rev));
        assertEquals(3,NativeGeneratorTopology.groups(List.of(a,b,c,f)).get(a.id()).windings().size());
    }
    @Test void fullSeriesCircuitEnergizesEverySectionAndPersists(){
        var a=coil(1,0,0,0,"z","y");var b=coil(2,0,0,1,"z","y");var c=coil(3,1,0,0,"z","y");
        var h=d(4,EmbeddedGeneratorDevices.HOUSING,2,0,0,"side0","west","side1","up");
        var f=coil(5,2,1,0,"z","x");var ca=connector(7,0,1,0,a,0);var cb=connector(8,0,1,1,b,1);
        var src=new CompoundTag();src.putBoolean("Enabled",true);src.putBoolean("EarthReference",false);src.putDouble("DC",30);src.putDouble("RMS",0);src.putDouble("Hz",0);src.putDouble("Phase",0);src.putDouble("Resistance",.01);src.putDouble("TripAmps",1000);
        var env=new CompoundTag();env.put("IEDSource",src);var source=new EmbeddedPermanentGrid.Device(new UUID(0,9),new BlockPos(8,0,0).asLong(),"source",env);
        var wires=List.of(new EmbeddedPermanentGrid.Cable(new UUID(1,1),new EmbeddedPermanentGrid.Terminal(source.id(),0),new EmbeddedPermanentGrid.Terminal(ca.id(),0),.01),new EmbeddedPermanentGrid.Cable(new UUID(1,2),new EmbeddedPermanentGrid.Terminal(source.id(),1),new EmbeddedPermanentGrid.Terminal(cb.id(),0),.01));
        try(var grid=new EmbeddedPermanentGrid()){
            grid.importAll(List.of(a,b,c,h,f,ca,cb,source),wires);
            for(int tick=0;tick<40;tick++)grid.tick(tick,32);
            for(var coil:List.of(a,b,c,f)){assertEquals(1,Math.abs(grid.livePanel(coil.id()).getDouble("current")),.025);assertTrue(Math.abs(grid.generatorField(coil.id()))>5);}
            assertEquals(4,grid.generatorGroupSize(a.id()));assertEquals(4,grid.generatorConnectorGroupSize(cb.id()));
            try(var restored=EmbeddedPermanentGrid.restore(grid.save())){
                for(int tick=40;tick<60;tick++)restored.tick(tick,32);
                for(var coil:List.of(a,b,c,f))assertEquals(1,Math.abs(restored.livePanel(coil.id()).getDouble("current")),.025);
                restored.removeDevice(h.id());
                for(int tick=60;tick<80;tick++)restored.tick(tick,32);
                assertEquals(0,restored.livePanel(f.id()).getDouble("current"),.001);
                assertEquals(3,restored.generatorGroupSize(a.id()));
            }
        }
    }
}
