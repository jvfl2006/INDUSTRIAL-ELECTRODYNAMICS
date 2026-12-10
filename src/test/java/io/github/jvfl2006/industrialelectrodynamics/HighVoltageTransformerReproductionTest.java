package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.AlternatorPhysics;

/** Reproduction against unmodified build 136 production code.
 * Synthetic native graph includes the same linked-winding contacts and generator
 * model as the game; shaft input is sampled rather than a live Create assembly.
 * Frequency, cable resistance and core cross-section are swept because the
 * player's exact construction parameters have not yet been supplied.
 */
class HighVoltageTransformerReproductionTest {
    private static UUID id(long n){return new UUID(0,n);}
    private static long pos(int x,int y,int z){return new BlockPos(x,y,z).asLong();}
    private static CompoundTag state(String key,CompoundTag value){var n=new CompoundTag();n.put(key,value);return n;}
    private static EmbeddedPermanentGrid.Cable cable(long id,long a,int at,long b,int bt,double r){
        return new EmbeddedPermanentGrid.Cable(id(id),new EmbeddedPermanentGrid.Terminal(id(a),at),new EmbeddedPermanentGrid.Terminal(id(b),bt),r);
    }
    @ParameterizedTest(name="{0}, {1} Hz, lanes={2}, cable={3}, substeps={4}, load={5}, class={6}")
    @CsvSource({
        "source,60,1,0.01,128,false,MONUMENTAL",
        "source,60,4,0.01,128,false,MONUMENTAL",
        "source,8.533333333,1,0.01,128,false,MONUMENTAL",
        "source,8.533333333,4,0.01,128,false,MONUMENTAL",
        "generator,60,1,0.01,128,false,MONUMENTAL",
        "generator,60,4,0.01,128,false,MONUMENTAL",
        "generator,8.533333333,1,0.01,128,false,MONUMENTAL",
        "generator,8.533333333,4,0.01,128,false,MONUMENTAL",
        "generator,60,4,0.0001,128,false,MONUMENTAL",
        "generator,8.533333333,4,0.0001,32,false,MONUMENTAL",
        "generator,60,4,0.01,128,true,MONUMENTAL",
        "generator,60,4,0.01,128,false,STANDARD",
        "generator,60,4,0.01,128,false,INDUSTRIAL"
    })
    void stepUp40kV(String driver,double hz,int lanes,double cableR,int substeps,boolean load,String family){
        var devices=new ArrayList<EmbeddedPermanentGrid.Device>();
        var cables=new ArrayList<EmbeddedPermanentGrid.Cable>();
        var input=new CompoundTag();
        boolean generator=driver.equals("generator");
        if(generator){
            input.putInt("poles",4);input.putBoolean("enabled",true);
            input.putDouble("voltageLimit",100_000);input.putDouble("currentLimit",800);
            devices.add(new EmbeddedPermanentGrid.Device(id(1),pos(0,64,0),EmbeddedGeneratorDevices.AC_SINGLE,state("IEDGenerator",input)));
        }else{
            input.putBoolean("Enabled",true);input.putBoolean("EarthReference",false);
            input.putDouble("DC",0);input.putDouble("RMS",40_000);input.putDouble("Hz",hz);
            input.putDouble("Phase",0);input.putDouble("Resistance",.5);input.putDouble("TripAmps",800);
            devices.add(new EmbeddedPermanentGrid.Device(id(1),pos(0,64,0),"source",state("IEDSource",input)));
        }
        var supervisor=new CompoundTag();
        supervisor.putBoolean("formed",true);supervisor.putBoolean("bound",true);
        supervisor.putString("assemblyClass",family);supervisor.putInt("geometryScale",1);
        supervisor.putInt("p",1000);supervisor.putInt("s",6000);supervisor.putInt("segments",20);
        supervisor.putInt("minimumLanes",lanes);supervisor.putDouble("effectiveSegments",20.0/lanes);
        var coils=new ListTag();
        for(int j=0;j<2;j++){
            var c=new CompoundTag();c.putInt("sign",1);c.putBoolean("secondary",j==1);
            c.putInt("sections",2);c.putIntArray("windingLanes",new int[]{lanes,lanes});
            c.putIntArray("windingCells",j==0?new int[]{2,2}:new int[]{8,8});
            var members=new ListTag();
            for(int k=0;k<2;k++){
                long memberId=10+j*2+k, memberPos=pos(3+j*4,64+k,5);
                var m=new CompoundTag();m.putUUID("id",id(memberId));m.putLong("pos",memberPos);
                members.add(m);if(k==0)c.putLong("pos",memberPos);
                devices.add(new EmbeddedPermanentGrid.Device(id(memberId),memberPos,j==0?"coil:primary":"coil:secondary",new CompoundTag()));
            }
            c.put("members",members);coils.add(c);
        }
        supervisor.put("coils",coils);
        devices.add(new EmbeddedPermanentGrid.Device(id(2),pos(2,64,5),"supervisor",state("IEDSupervisor",supervisor)));
        cables.add(cable(100,1,0,10,0,cableR));cables.add(cable(101,1,1,11,1,cableR));
        if(load){
            devices.add(new EmbeddedPermanentGrid.Device(id(3),pos(9,64,5),"EXPERIMENTAL_RECORDER",new CompoundTag()));
            cables.add(cable(102,12,0,3,0,cableR));cables.add(cable(103,13,1,3,1,cableR));
        }
        try(var grid=new EmbeddedPermanentGrid()){
            grid.importAll(devices,cables);
            double rpm=hz*120/4,field=40_000/AlternatorPhysics.omega(rpm);
            for(int tick=0;tick<60;tick++){
                if(generator)grid.generatorDrive(id(1),rpm,1e8,field,.5);
                grid.tick(tick,substeps);
                assertFalse(grid.suspended(id(2)),()->"BASELINE suspension: "+grid.numericalDiagnostic(id(2))+
                    " supervisor="+grid.livePanel(id(2))+" driver="+grid.livePanel(id(1)));
            }
            var panel=grid.livePanel(id(2));
            var p=panel.getList("coils",10).getCompound(0);var s=panel.getList("coils",10).getCompound(1);
            System.out.println("IED BASELINE 40kV "+driver+" hz="+hz+" lanes="+lanes+" R="+cableR+
                " substeps="+substeps+" load="+load+" class="+family+" panel="+panel+" driver="+grid.livePanel(id(1)));
            if(family.equals("MONUMENTAL")&&lanes==4&&hz==60&&!load){
                assertFalse(panel.getBoolean("insulationTripped"),panel.toString());
                assertTrue(p.getBoolean("measured")&&s.getBoolean("measured"),panel.toString());
                assertTrue(p.getDouble("vrms")>30_000,panel.toString());
                assertEquals(6,s.getDouble("vrms")/p.getDouble("vrms"),.6,panel.toString());
            }
        }
    }
}
