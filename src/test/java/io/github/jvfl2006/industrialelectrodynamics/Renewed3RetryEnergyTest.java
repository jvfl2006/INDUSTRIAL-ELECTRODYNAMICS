package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.ReliabilityExpandedAuditTest.*;

/** Numerical retry must integrate exactly one interval from the pre-fault
 * checkpoint, not keep partially integrated magnetic/energy history. */
class Renewed3RetryEnergyTest {
    private static double delivered(EmbeddedPermanentGrid g,long id){
        return g.deviceState(id(id)).getCompound("IEDSource").getDouble("DeliveredJ");
    }
    private static void relative(double expected,double actual){
        assertEquals(expected,actual,Math.max(1e-7,Math.abs(expected)*.005));
    }
    private static AtomicBoolean inject(EmbeddedPermanentGrid g,boolean exception){
        var fired=new AtomicBoolean();var net=(ElectricalNetwork)field(island(g),"network");int stamp=net.getStamp();
        net.innerHooks.add(new ISolverHook(){
            public Collection<IElectricNode> coupledNodes(){return List.of();}
            public void addResidual(IResidualAdder r){
                if(net.getStamp()>=stamp+2){fired.set(true);if(exception)throw new ArithmeticException("injected retry history fault");r.add(0,Double.NaN);}
            }
        });return fired;
    }
    @ParameterizedTest @ValueSource(booleans={false,true})
    void recoveredMicrostepDoesNotDuplicateEnergy(boolean exception){
        try(var g=new EmbeddedPermanentGrid(4)){
            populate(g,false);for(int t=0;t<5;t++)g.tick(t,32);
            double before1=delivered(g,1),before3=delivered(g,3);
            try(var clean32=EmbeddedPermanentGrid.restore(g.save());var clean64=EmbeddedPermanentGrid.restore(g.save())){
                var fired=inject(g,exception);g.tick(5,32);clean32.tick(5,32);clean64.tick(5,64);assertTrue(fired.get());
                assertTrue(g.allIslandsConvergedLastTick());assertFalse(g.suspended(id(1)));
                relative(delivered(clean32,3)-before3,delivered(g,3)-before3);
                relative(delivered(clean64,1)-before1,delivered(g,1)-before1);
                assertTrue(delivered(g,1)>before1);
            }
        }
    }
    @ParameterizedTest @ValueSource(booleans={false,true})
    void magneticRetryMatchesCleanFinerIntervalAndHeatLedger(boolean constructed){
        var n=new CompoundTag();n.putInt("p",100);n.putInt("s",200);n.putInt("segments",12);n.putBoolean("formed",true);
        var coils=new ListTag();for(int j=0;j<2;j++){var c=new CompoundTag();c.putInt("sign",1);c.putBoolean("secondary",j==1);
            c.putInt("sections",1);c.putLong("pos",new BlockPos(j,64,5).asLong());if(constructed)c.putIntArray("windingLanes",new int[]{1});coils.add(c);}
        n.put("coils",coils);var state=new CompoundTag();state.put("IEDSupervisor",n);
        var src=source(1,0);var sourceState=src.state();var cfg=sourceState.getCompound("IEDSource");cfg.putDouble("DC",0);cfg.putDouble("RMS",24);cfg.putDouble("Hz",60);
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(new EmbeddedPermanentGrid.Device(src.id(),src.position(),src.type(),sourceState),
                new EmbeddedPermanentGrid.Device(id(2),new BlockPos(0,64,5).asLong(),"supervisor",state),resistor(3,6)),
                List.of(cable(11,1,0,2,0,.01),cable(12,1,1,2,1,.01),cable(13,2,2,3,0,.01),cable(14,2,3,3,1,.01)));
            for(int t=0;t<60;t++)g.tick(t,128);
            double before=delivered(g,1);var old=g.livePanel(id(2));
            try(var clean=EmbeddedPermanentGrid.restore(g.save())){
                var fired=inject(g,true);g.tick(60,128);clean.tick(60,256);assertTrue(fired.get());
                assertTrue(g.allIslandsConvergedLastTick());assertFalse(g.suspended(id(2)));
                var panel=g.livePanel(id(2));var expected=clean.livePanel(id(2));assertTrue(panel.getBoolean("formed"));
                relative(delivered(clean,1)-before,delivered(g,1)-before);
                for(var key:List.of("copperLossJ","magnetizingLossJ"))
                    relative(expected.getDouble(key)-old.getDouble(key),panel.getDouble(key)-old.getDouble(key));
                assertEquals(panel.getDouble("copperLossJ")+panel.getDouble("magnetizingLossJ"),panel.getDouble("trackedHeatJ"),1e-8);
                assertEquals(panel.getDouble("trackedHeatJ"),panel.getDouble("retainedHeatJ")+panel.getDouble("releasedHeatJ"),1e-8);
            }
        }
    }
}
