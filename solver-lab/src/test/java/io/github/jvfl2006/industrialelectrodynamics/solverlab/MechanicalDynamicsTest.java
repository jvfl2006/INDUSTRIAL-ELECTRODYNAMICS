package io.github.jvfl2006.industrialelectrodynamics.solverlab;

import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class MechanicalDynamicsTest {
    @Test void siIntegrationAndWork() {
        var s=RotationalDynamics.step(0,2,20,.05);
        assertEquals(.5,s.omega(),1e-12);
        assertEquals(4.7746482928,RotationalDynamics.rpm(s.omega()),1e-9);
        assertEquals(RotationalDynamics.kineticEnergy(2,s.omega()),s.workJ(),1e-12);
    }
    @Test void brakeAndClutchDoNotOvershootOrCreateTorqueAtZeroInput() {
        double brake=RotationalDynamics.brakeTorque(1,2,1000,.05);
        assertEquals(0,RotationalDynamics.step(1,2,brake,.05).omega(),1e-12);
        assertEquals(0,RotationalDynamics.driveTorque(0,10,2,100,.05),1e-12);
        assertEquals(0,RotationalDynamics.driveTorque(10,11,2,100,.05),1e-12);
        assertEquals(-100,RotationalDynamics.driveTorque(-10,0,2,100,.05),1e-12);
        assertEquals(20,RotationalDynamics.driveTorque(10,9.5,2,100,.05),1e-12);
    }
    @Test void createCalibrationAndCapacity() {
        double stress=CreateStressCalibration.stressForTorque(312,256);
        assertEquals(312*256*Math.PI/30,stress*CreateStressCalibration.wattsPerStressUnit(),1e-8);
        assertEquals(0,CreateStressCalibration.stressForTorque(0,256));
        assertEquals(Math.PI/2*10,CreateStressCalibration.availableTorque(6000,5000,5,200),1e-9);
        assertEquals(0,CreateStressCalibration.availableTorque(1000,2000,0,200),1e-9);
        assertEquals(0,CreateStressCalibration.availableTorque(1000,0,0,0),1e-9);
    }
    @Test void signedGearRatioAndReflectedLoad() {
        var train=new RigidShaftTrain();
        train.add("input",new RigidShaftTrain.Shaft(2,0,1000));
        train.add("middle",new RigidShaftTrain.Shaft(.5,0,5000));
        train.add("output",new RigidShaftTrain.Shaft(.1,0,3000));
        train.connect("input","middle",-4);train.connect("middle","output",-2);
        var run=train.step("input",RotationalDynamics.radiansPerSecond(256),Map.of(),.05);
        assertEquals(2048,run.rpm().get("output"),1e-8);
        assertEquals(-1024,run.rpm().get("middle"),1e-8);
        assertEquals(16.4,run.reflectedInertia(),1e-10);
        var accelerating=train.step("input",run.referenceOmega(),Map.of("input",80.0,"output",-10.0),.05);
        assertEquals(run.referenceOmega(),accelerating.referenceOmega(),1e-10);
        train.connect("input","output",7);
        assertThrows(IllegalStateException.class,()->train.ratios("input"));
    }
    @Test void gearEnergyAndOverspeed() {
        var train=new RigidShaftTrain();
        train.add("input",new RigidShaftTrain.Shaft(1,.5,1000));
        train.add("output",new RigidShaftTrain.Shaft(.1,.1,2000));
        train.connect("input","output",16);
        double start=RotationalDynamics.radiansPerSecond(256);
        var r=train.step("input",start,Map.of("input",40.0,"output",-2.0),.05);
        assertTrue(r.overspeed().contains("output"));
        assertTrue(r.dragLossJ()>0);
        double delta=RotationalDynamics.kineticEnergy(r.reflectedInertia(),r.referenceOmega())
            -RotationalDynamics.kineticEnergy(r.reflectedInertia(),start);
        assertEquals(delta,r.externalWorkJ()-r.dragLossJ(),1e-8);
    }
}
