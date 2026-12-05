package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TeslaNativeModelTest {
    static CompoundTag formed(boolean enabled,int radius,int sections,double trim){
        var root=new CompoundTag();var t=new CompoundTag();
        t.putInt("p",50);t.putInt("s",200);t.putInt("radius",radius);t.putInt("sections",sections);
        t.putDouble("trim",trim);t.putDouble("power",.25);t.putBoolean("formed",true);t.putBoolean("enabled",enabled);
        var c=new TeslaController(new TeslaDesign(radius,sections,50,200,trim).config(.25));
        TeslaGridModel.writeElectrical(t,c,new TeslaInputModel(c));root.put("IEDTesla",t);return root;
    }
    @Test void budgetDrainsOnceAndUnclaimedEnergyBecomesLoss(){
        var m=new TeslaGridModel(formed(true,1,1,1),true);
        m.input.demandW(50);
        double input=0,emitted=0;
        for(int i=0;i<2000;i++){
            double dt=.001,r=m.input.prepare(dt),v=100,amps=v/r;
            input+=v*amps*dt;m.input.sample(v,amps,dt);
            emitted+=m.input.drain();assertEquals(0,m.input.drain());
        }
        var s=m.controller.snapshot();assertTrue(emitted>0);
        assertEquals(input,s.storedJ()+s.lossJ()+emitted,1e-7);
        m.input.sample(100,1,.01);var before=m.controller.snapshot();
        var snapshot=m.snapshot(new CompoundTag());
        var restored=new TeslaGridModel(snapshot,true);
        assertEquals(snapshot,restored.snapshot(new CompoundTag()));
        double pending=restored.input.save().getDouble("PendingJ");
        assertTrue(pending>0);
        restored.input.rejectPending();assertEquals(0,restored.input.drain());
        assertEquals(before.lossJ()+pending,restored.controller.snapshot().lossJ(),1e-8);
        restored.input.rejectPending();assertEquals(before.lossJ()+pending,restored.controller.snapshot().lossJ(),1e-8);
    }
    @Test void unformedInvalidatedAndDetachedLegacyNeverEnableAutomatically(){
        var state=formed(true,1,2,1);
        var legacy=new TeslaGridModel(state,false);assertFalse(legacy.controller.enabled());
        state.putBoolean("IEDStructureInvalidated",true);
        var invalid=new TeslaGridModel(state,true);assertFalse(invalid.formed);
        assertThrows(IllegalArgumentException.class,()->invalid.command(true));
        var unformed=new TeslaGridModel(new CompoundTag(),true);
        assertFalse(unformed.controller.enabled());assertThrows(IllegalArgumentException.class,()->unformed.command(true));
    }
    @Test void savedDesignAndInputFeedbackAreValidated(){
        var state=formed(true,2,3,.9);
        var a=new TeslaGridModel(state,true);
        a.input.sample(100,1,.01);a.input.prepare(.01);
        var snap=a.snapshot(new CompoundTag());var b=new TeslaGridModel(snap,true);
        assertEquals(a.controller.config(),b.controller.config());
        assertEquals(a.input.prepare(.01),b.input.prepare(.01),1e-12);
        snap.getCompound("IEDTesla").getCompound("Input").putDouble("Conductance",Double.NaN);
        assertThrows(IllegalArgumentException.class,()->new TeslaGridModel(snap,true));
        var mismatch=formed(true,2,3,1);mismatch.getCompound("IEDTesla").putInt("radius",1);
        assertThrows(IllegalArgumentException.class,()->new TeslaGridModel(mismatch,true));
    }
    @Test void rfTargetLeaseIsSingleUseAndInvalidTargetOrExpiryDebitsLoss(){
        var m=new TeslaGridModel(formed(true,2,3,1),true);
        for(int i=0;i<200;i++){m.input.prepare(.01);m.input.sample(100,10,.01);}
        m.input.drain();
        m.armRF(25);m.beginTick();m.input.sample(100,10,.05);m.endTick();
        double emitted=m.settleRF(true);assertTrue(emitted>0);assertEquals(0,m.settleRF(true));
        m.armRF(25);m.beginTick();m.input.sample(100,10,.05);m.endTick();
        double pending=m.input.save().getDouble("PendingJ"),loss=m.controller.snapshot().lossJ();
        assertTrue(pending>0);assertEquals(0,m.settleRF(false));assertEquals(loss+pending,m.controller.snapshot().lossJ(),1e-8);
        m.armRF(25);m.beginTick();m.input.sample(100,10,.05);m.endTick();
        pending=m.input.save().getDouble("PendingJ");loss=m.controller.snapshot().lossJ();
        m.beginTick();assertEquals(0,m.settleRF(true));assertEquals(loss+pending,m.controller.snapshot().lossJ(),1e-8);
    }
}
