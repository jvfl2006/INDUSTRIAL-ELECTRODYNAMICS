package io.github.jvfl2006.industrialelectrodynamics.physics;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.*;

class ReactiveCompanionTest {
    @Test void missingOrInvalidInitialStateIsSafe(){
        assertEquals(State.ZERO,initialState(null));
        assertEquals(State.ZERO,initialState(new State(Double.NaN,1)));
        State saved=new State(24,0.5);
        assertSame(saved,initialState(saved));
        for(Kind k:Kind.values())assertEquals(0,historyCurrent(k,.1,.05,.05/64,initialState(null)),1e-12);
    }
    private static State step(Kind k,double x,double r,double externalR,double dt,State old,double emf){
        double g=conductance(k,x,r,dt),h=historyCurrent(k,x,r,dt,old);
        double i=(g*emf+h)/(1+g*externalR);
        return advance(emf-externalR*i,i,r);
    }
    @Test void discreteEnergyBalanceWithPhysicalResistance(){
        for(Kind k:Kind.values()){
            double x=k==Kind.INDUCTOR?0.1:0.0001,r=.05,dt=.05/64;
            State old=State.ZERO;
            for(int n=0;n<4000;n++){
                State s=step(k,x,r,.01,dt,old,24*Math.sqrt(2)*Math.sin(2*Math.PI*60*n*dt));
                double iMid=(old.current()+s.current())/2;
                double vMid=(old.voltage()+s.voltage())/2+r*iMid;
                double dE=energy(k,x,s)-energy(k,x,old);
                assertEquals(vMid*iMid*dt-r*iMid*iMid*dt,dE,1e-11);
                old=s;
            }
        }
    }
    @Test void isolatedIdealLCConservesEnergy(){
        double l=.1,c=.0001,dt=.05/64;
        // Both branches share the initial terminal voltage in an already-closed LC loop.
        State sl=new State(24,0),sc=new State(24,0);
        double expected=energy(Kind.CAPACITOR,c,sc);
        for(int n=0;n<10000;n++){
            double gl=conductance(Kind.INDUCTOR,l,0,dt),gc=conductance(Kind.CAPACITOR,c,0,dt);
            double hl=historyCurrent(Kind.INDUCTOR,l,0,dt,sl),hc=historyCurrent(Kind.CAPACITOR,c,0,dt,sc);
            double v=-(hl+hc)/(gl+gc);
            sl=advance(v,gl*v+hl,0);sc=advance(v,gc*v+hc,0);
            assertEquals(expected,energy(Kind.INDUCTOR,l,sl)+energy(Kind.CAPACITOR,c,sc),1e-10);
        }
    }
    @Test void steadyStateMatchesBilinearFrequencyResponse(){
        for(int mt:new int[]{64,128})for(Kind k:Kind.values()){
            double x=k==Kind.INDUCTOR?.1:.0001,r=.05,externalR=.01,dt=.05/mt,f=60;
            double omegaD=2*Math.tan(Math.PI*f*dt)/dt;
            double reactance=k==Kind.INDUCTOR?omegaD*x:1/(omegaD*x);
            double expectedI=24/Math.hypot(r+externalR,reactance);
            State s=State.ZERO;
            double i2=0,p=0;
            int steps=20*mt;
            // Low winding resistance gives an L/R time constant of 1.67 seconds.
            for(int n=0;n<steps*31;n++){
                double e=24*Math.sqrt(2)*Math.sin(2*Math.PI*f*n*dt);
                s=step(k,x,r,externalR,dt,s,e);
                if(n>=steps*30){i2+=s.current()*s.current()/steps;p+=(e-externalR*s.current())*s.current()/steps;}
            }
            assertEquals(expectedI,Math.sqrt(i2),1e-6);
            assertEquals(r*expectedI*expectedI,p,1e-6);
            double physicalI=24/Math.hypot(r+externalR,k==Kind.INDUCTOR?2*Math.PI*f*x:1/(2*Math.PI*f*x));
            assertEquals(physicalI,Math.sqrt(i2),physicalI*.01);
        }
    }
    @Test void changingTimeStepDoesNotCreateEnergyInIdealLC(){
        // Both branches share the initial terminal voltage in an already-closed LC loop.
        State sl=new State(24,0),sc=new State(24,0);
        double l=.1,c=.0001,expected=.5*c*24*24;
        for(int n=0;n<3000;n++){
            double dt=.05/(n%2==0?64:128);
            double gl=conductance(Kind.INDUCTOR,l,0,dt),gc=conductance(Kind.CAPACITOR,c,0,dt);
            double hl=historyCurrent(Kind.INDUCTOR,l,0,dt,sl),hc=historyCurrent(Kind.CAPACITOR,c,0,dt,sc);
            double v=-(hl+hc)/(gl+gc);
            sl=advance(v,gl*v+hl,0);sc=advance(v,gc*v+hc,0);
            assertEquals(expected,energy(Kind.INDUCTOR,l,sl)+energy(Kind.CAPACITOR,c,sc),1e-10);
        }
    }
}
