package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeLightningIntegrationTest {
    private static UUID id(long n){return new UUID(0,n);}
    private static EmbeddedPermanentGrid.Terminal port(long n,int t){return new EmbeddedPermanentGrid.Terminal(id(n),t);}
    private static EmbeddedPermanentGrid.Device device(long n,String type,CompoundTag state){return new EmbeddedPermanentGrid.Device(id(n),new BlockPos((int)n,64,0).asLong(),type,state);}
    private static EmbeddedPermanentGrid.Cable cable(long n,long a,int at,long b,int bt){return new EmbeddedPermanentGrid.Cable(id(n),port(a,at),port(b,bt),.02);}
    private static CompoundTag ground(){
        var root=new CompoundTag();var n=new CompoundTag();
        for(String k:List.of("heat","stress","fuseHeat","loss","insulationWear"))n.putDouble(k,0);
        n.putDouble("limit",500);new GroundElectrodeState(1,true).write(n);root.put("IEDGrid",n);return root;
    }
    private static CompoundTag load(){
        var root=new CompoundTag();var n=new CompoundTag();n.putDouble("temperature",20);n.putDouble("dissipated",0);n.putDouble("damage",0);n.putDouble("resistance",100);root.put("IEDDevice",n);return root;
    }
    private static double strike(boolean clamp){
        var ds=new ArrayList<EmbeddedPermanentGrid.Device>();var cs=new ArrayList<EmbeddedPermanentGrid.Cable>();
        ds.add(device(1,"grid:GROUND",ground()));ds.add(device(2,"RESISTOR_BANK",load()));
        cs.add(cable(11,1,0,2,1));
        if(clamp){var t=new CompoundTag();new EmbeddedProtectionModel(ProtectionKind.SURGE).writeState(t);ds.add(device(3,"protection:SURGE",t));cs.add(cable(12,2,0,3,0));cs.add(cable(13,2,1,3,1));}
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(ds,cs);g.tick(0,128);
            assertTrue(g.lightningEarthPath().resistance(port(2,1)).isPresent());
            assertTrue(g.lightningEarthPath().resistance(port(2,0)).isEmpty());
            assertTrue(g.lightning(port(2,0),null,false));g.tick(1,128);
            var panel=g.livePanel(id(2));double energy=panel.getDouble("energy");assertTrue(energy>0);
            if(clamp)assertTrue(g.livePanel(id(3)).getDouble("surgeEnergy")>0);
            // The source is transient; no additional electrical input after strike.
            g.tick(2,128);assertEquals(energy,g.livePanel(id(2)).getDouble("energy"),.01);
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){assertEquals(g.deviceState(id(2)),restored.deviceState(id(2)));if(clamp)assertEquals(g.deviceState(id(3)),restored.deviceState(id(3)));}
            return energy;
        }
    }
    @Test void surgeClampReducesEnergyDeliveredToTheLoad(){assertTrue(strike(true)<strike(false));}
    @Test void floatingNetworkRejectsSyntheticEarthButAcceptsDifferentialPulse(){
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(device(2,"RESISTOR_BANK",load())),List.of());
            assertFalse(g.lightning(port(2,0),null,true));
            assertTrue(g.lightning(port(2,0),port(2,1),false));g.tick(0,128);
            assertTrue(g.livePanel(id(2)).getDouble("energy")>0);
        }
    }
}
