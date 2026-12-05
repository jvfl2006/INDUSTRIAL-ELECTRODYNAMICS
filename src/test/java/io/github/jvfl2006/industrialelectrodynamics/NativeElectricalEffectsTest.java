package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeElectricalEffectsTest {
    private static UUID id(long n){return new UUID(0,n);}
    private static EmbeddedPermanentGrid.Terminal port(int index){return new EmbeddedPermanentGrid.Terminal(id(1),index);}
    private static final ExposureProfile.Gear BARE=new ExposureProfile.Gear(0,0,0,0,false);
    private static EmbeddedPermanentGrid grid(double dc,double rms,double hz,boolean earth){
        var s=new CompoundTag();s.putBoolean("Enabled",true);s.putBoolean("EarthReference",earth);
        s.putDouble("EarthQuality",earth?1:0);s.putDouble("DC",dc);s.putDouble("RMS",rms);s.putDouble("Hz",hz);
        s.putDouble("Phase",0);s.putDouble("Resistance",.25);s.putDouble("TripAmps",1000);
        var tag=new CompoundTag();tag.put("IEDSource",s);
        var grid=new EmbeddedPermanentGrid();grid.putDevice(new EmbeddedPermanentGrid.Device(id(1),0,"source",tag));return grid;
    }
    private static EmbeddedTransientEffects.ContactSpec contact(List<EmbeddedPermanentGrid.Terminal> ports,ContactPhysics.Path path,ExposureProfile.Gear gear,double soil,double coupling,boolean suit){
        return new EmbeddedTransientEffects.ContactSpec(id(2),ports,path,gear,soil,coupling,suit);
    }
    private static double measuredContact(EmbeddedPermanentGrid g,EmbeddedTransientEffects.ContactSpec spec){
        double sum=0;
        for(int t=1;t<=20;t++){
            g.contactEffect(spec);g.tick(t,16);var frame=g.drainEffects();assertEquals(1,frame.contacts().size());
            var c=frame.contacts().get(0);assertTrue(c.joules()>=c.bodyJ()&&c.bodyJ()>=0);sum+=c.bodyJ();
            assertTrue(g.drainEffects().contacts().isEmpty());
        }
        return sum;
    }
    @Test void floatingSinglePoleCannotCreateGroundButTwoPolesDeliverEnergy(){
        try(var g=grid(100,0,0,false)){
            g.tick(0,16);assertTrue(g.effectPeak(port(0),null).isEmpty());
            assertThrows(IllegalArgumentException.class,()->g.contactEffect(contact(List.of(port(0)),ContactPhysics.Path.HAND_GROUND,BARE,1,1,false)));
            assertThrows(IllegalArgumentException.class,()->contact(List.of(port(0)),ContactPhysics.Path.HAND_GROUND,BARE,0,1,false));
            double j=measuredContact(g,contact(List.of(port(0),port(1),port(0)),ContactPhysics.Path.HAND_HAND,BARE,0,1,false));assertTrue(j>0);
            g.removeContactEffect(id(2));g.tick(21,16);assertTrue(g.drainEffects().contacts().isEmpty());
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){restored.tick(22,16);assertTrue(restored.drainEffects().contacts().isEmpty());}
        }
    }
    @Test void staleContactExpiresAndDoesNotReappearAfterCheckpoint(){
        try(var g=grid(100,0,0,true)){
            g.tick(0,16);g.contactEffect(contact(List.of(port(0)),ContactPhysics.Path.HAND_GROUND,BARE,1,1,false));
            g.tick(1,16);assertTrue(g.drainEffects().contacts().get(0).joules()>0);
            var state=g.save();g.tick(2,16);assertTrue(g.drainEffects().contacts().isEmpty());
            try(var restored=EmbeddedPermanentGrid.restore(state)){restored.tick(2,16);assertTrue(restored.drainEffects().contacts().isEmpty());}
        }
    }
    @Test void groundedContactRespectsPpeAndStepCoupling(){
        double bare,protectedBody,step;
        try(var g=grid(100,0,0,true)){
            g.tick(0,16);bare=measuredContact(g,contact(List.of(port(0)),ContactPhysics.Path.HAND_GROUND,BARE,1,1,false));
        }
        try(var g=grid(100,0,0,true)){
            g.tick(0,16);protectedBody=measuredContact(g,contact(List.of(port(0)),ContactPhysics.Path.HAND_GROUND,new ExposureProfile.Gear(.95,.95,.9,.9,false),1,1,true));
        }
        try(var g=grid(100,0,0,true)){
            g.tick(0,16);double coupling=GroundField.stepCoupling(.3,1,1,false);
            step=measuredContact(g,contact(List.of(port(0)),ContactPhysics.Path.STEP,BARE,1,coupling,true));
        }
        assertTrue(bare>0);assertTrue(protectedBody<bare);assertTrue(step>0&&step<bare);
    }
    @Test void arcNeedsStrikeVoltageAndDoesNotDuplicateReversePath(){
        try(var g=grid(100000,0,0,true)){
            g.monitorEffectTerminals(List.of(port(0),port(1)));g.tick(0,64);
            var gap=new ArcPhysics.Gap(1,.1,false,false,1);
            assertThrows(IllegalArgumentException.class,()->g.arcEffect(new EmbeddedTransientEffects.ArcSpec(id(3),port(0),port(1),new ArcPhysics.Gap(1,6,false,false,1),0)));
            var spec=new EmbeddedTransientEffects.ArcSpec(id(3),port(0),port(1),gap,100);
            double sum=0;
            for(int t=1;t<10;t++){
                g.arcEffect(spec);g.tick(t,64);for(var a:g.drainEffects().arcs()){sum+=a.channelJ()+a.returnJ();assertTrue(a.channelJ()>=0&&a.returnJ()>=0);}
                assertTrue(g.drainEffects().arcs().isEmpty());
            }
            assertTrue(sum>0);
            if(g.effectPeak(port(0),port(1)).isPresent())assertThrows(IllegalArgumentException.class,()->g.arcEffect(new EmbeddedTransientEffects.ArcSpec(id(4),port(1),port(0),gap,100)));
            // No new target validation: stale lease disappears before next solve.
            g.tick(10,64);assertTrue(g.drainEffects().arcs().isEmpty());
        }
    }
    @Test void alternatingVoltageHistoryUsesConvergedPeakNotFinalInstant(){
        try(var g=grid(0,100,60,true)){
            g.monitorEffectTerminals(List.of(port(0),port(1)));g.tick(0,128);
            var peak=g.effectPeak(port(0),port(1)).orElseThrow();
            assertTrue(Math.abs(peak)>130);
            assertTrue(Math.abs(peak)>=Math.abs(g.voltage(port(0),port(1)).orElseThrow()));
        }
    }
    @Test void channelEnergyPartitionDoesNotExceedSolvedInput(){
        var model=new ArcChannelModel(new ArcPhysics.Gap(1,.1,false,false,1));model.returnResistance(20);
        double input=0,sum=0;
        for(int i=0;i<100;i++){
            double r=model.prepare(100000),amps=100000/r,dt=.001;
            input+=GridProtection.dissipated(100000,amps,dt);model.sample(100000,amps,dt);
            var e=model.drain();sum+=e.channelJ()+e.returnJ();assertTrue(sum<=input+1e-6);
        }
        assertTrue(sum>0);assertEquals(new ArcChannelModel.Energy(0,0),model.drain());
    }
}
