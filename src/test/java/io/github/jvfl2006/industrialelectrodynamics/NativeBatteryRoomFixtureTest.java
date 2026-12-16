package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Full native game model regression with real battery, LV controller, three
 * modular supervisors, MV bridge, variable resistor and checkpoint. The
 * values are a synthetic block-game fixture, not the player's original save. */
class NativeBatteryRoomFixtureTest {
    static UUID id(long n){return new UUID(0,n);}
    static EmbeddedPermanentGrid.Device device(int n,String type,CompoundTag state){
        return new EmbeddedPermanentGrid.Device(id(n),new BlockPos(n,64,0).asLong(),type,state);
    }
    static CompoundTag wrap(String name,CompoundTag value){var t=new CompoundTag();t.put(name,value);return t;}
    static EmbeddedPermanentGrid.Cable cable(int n,int a,int ap,int b,int bp){
        return new EmbeddedPermanentGrid.Cable(id(n),new EmbeddedPermanentGrid.Terminal(id(a),ap),new EmbeddedPermanentGrid.Terminal(id(b),bp),.025);
    }
    static CompoundTag transformer(int j){
        var tx=new CompoundTag();tx.putBoolean("formed",true);tx.putString("assemblyClass","STANDARD");
        tx.putInt("segments",18);tx.putInt("p",100);tx.putInt("s",300);
        var coils=new ListTag();
        for(int k=0;k<2;k++){
            var c=new CompoundTag();c.putBoolean("secondary",k==1);c.putInt("sign",1);
            c.putLong("pos",new BlockPos(j*3+k,64,5).asLong());c.putInt("sections",1);coils.add(c);
        }
        tx.put("coils",coils);return wrap("IEDSupervisor",tx);
    }
    static EmbeddedPermanentGrid create(){
        var battery=new CompoundTag();battery.putString("chemistry","LEAD_AGM");battery.putDouble("soc",.7);
        battery.putDouble("soh",1);battery.putDouble("temperature",25);
        for(var key:List.of("polarization","cycles","damage","heatJ","terminalJ"))battery.putDouble(key,0);
        var resistor=new CompoundTag();resistor.putDouble("temperature",20);resistor.putDouble("dissipated",0);
        resistor.putDouble("damage",0);resistor.putDouble("resistance",100);
        var ds=new ArrayList<EmbeddedPermanentGrid.Device>();
        ds.add(device(1,"BATTERY_TEST",wrap("IEDBattery",battery.copy())));
        for(int j=8;j<=10;j++)ds.add(device(j,"BATTERY_TEST",wrap("IEDBattery",battery.copy())));
        ds.add(device(2,"converter:INVERTER_THREE",new CompoundTag()));
        for(int j=0;j<3;j++)ds.add(device(3+j,"supervisor",transformer(j)));
        ds.add(device(6,"converter:MV_RECTIFIER_3K3",new CompoundTag()));
        ds.add(device(7,"RESISTOR_BANK",wrap("IEDDevice",resistor)));
        var cs=new ArrayList<EmbeddedPermanentGrid.Cable>();
        cs.add(cable(100,1,0,2,4));cs.add(cable(101,10,1,2,5));
        cs.add(cable(102,1,1,8,0));cs.add(cable(103,8,1,9,0));cs.add(cable(104,9,1,10,0));
        for(int j=0;j<3;j++){
            cs.add(cable(110+3*j,2,j,3+j,0));
            cs.add(cable(111+3*j,2,3,3+j,1));
            cs.add(cable(112+3*j,3+j,2,6,j));
            if(j>0)cs.add(cable(130+j,3,3,3+j,3));
        }
        cs.add(cable(140,6,3,7,0));cs.add(cable(141,6,4,7,1));
        var g=new EmbeddedPermanentGrid();
        try{
            g.importAll(ds,cs);
            var inv=new CompoundTag();inv.putDouble("volts",10);inv.putDouble("hz",60);inv.putBoolean("enabled",true);
            g.configureFamily(id(2),inv);
            var rect=new CompoundTag();rect.putDouble("volts",30);rect.putDouble("hz",60);rect.putBoolean("enabled",true);
            g.configureFamily(id(6),rect);
            return g;
        }catch(RuntimeException|Error e){g.close();throw e;}
    }
    @Test void loadedChainAcceptsAllTicksAndSurvivesReload(){
        try(var g=create()){
            int warm=160,measured=80;
            long[] samples=new long[measured];
            for(int tick=0;tick<warm+measured;tick++){
                if(tick==warm)g.configureResistor(id(7),200);
                long started=System.nanoTime();g.tick(tick,128);
                if(tick>=warm)samples[tick-warm]=System.nanoTime()-started;
                assertFalse(g.suspended(id(2)),g::diagnosticReport);
            }
            var bridge=g.livePanel(id(6));var inverter=g.livePanel(id(2));
            assertFalse(inverter.getBoolean("fault"),inverter::toString);
            assertEquals("",bridge.getString("faultCode"),bridge::toString);
            double energy=g.deviceState(id(7)).getCompound("IEDDevice").getDouble("dissipated");
            Arrays.sort(samples);
            System.out.printf(Locale.ROOT,"Native battery room smoke: p50=%d ns p95=%d ns max=%d ns loadJ=%.12g%n",samples[measured/2],samples[(int)(measured*.95)],samples[measured-1],energy);
            assertTrue(energy>.1,()->"No load energy: "+bridge+" / "+inverter);
            assertTrue(g.livePanel(id(1)).getDouble("soc")<.7);
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                assertEquals(energy,restored.deviceState(id(7)).getCompound("IEDDevice").getDouble("dissipated"),0);
                restored.tick(warm+measured,128);
                assertFalse(restored.suspended(id(2)),restored::diagnosticReport);
            }
        }
    }
}
