package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

/** Energy-based rotor step for game simulation. Work available from steam is
 * supplied by the caller; the rotor cannot create work or go below zero energy. */
public final class LeviathanRotorDynamics {
    private LeviathanRotorDynamics(){}
    public record State(double kineticJ){
        public State{finiteNonnegative(kineticJ);}
    }
    public record Step(State next,double rpm,double admittedWorkJ,double deliveredWorkJ,double frictionJ,double unusedSteamWorkJ,double brakingJ){}
    private static void finiteNonnegative(double v){if(!Double.isFinite(v)||v<0)throw new IllegalArgumentException("invalid rotor quantity");}
    public static Step step(State old,double inertia,double steamWorkJ,double demandWorkJ,double frictionWorkJ,double maximumRpm){
        finiteNonnegative(inertia);finiteNonnegative(steamWorkJ);finiteNonnegative(demandWorkJ);
        finiteNonnegative(frictionWorkJ);finiteNonnegative(maximumRpm);
        if(inertia==0||maximumRpm==0)throw new IllegalArgumentException("zero rotor bound");
        double maxOmega=maximumRpm*Math.PI/30;
        double capacity=.5*inertia*maxOmega*maxOmega;
        if(!Double.isFinite(capacity))throw new IllegalArgumentException("unbounded rotor");
        // First remove any excess stored energy explicitly as braking heat.
        double brake=Math.max(0,old.kineticJ()-capacity),stored=old.kineticJ()-brake;
        double room=capacity-stored;
        // Concurrent demand/loss can accept new work without overfilling storage.
        double sink=demandWorkJ+frictionWorkJ;
        double admitted=Math.min(steamWorkJ,room+sink);
        double available=stored+admitted;
        if(!Double.isFinite(available))throw new IllegalArgumentException("unbounded rotor energy");
        double friction=Math.min(frictionWorkJ,available);
        double delivered=Math.min(demandWorkJ,available-friction);
        double next=Math.max(0,available-friction-delivered);
        // Roundoff at the cap is accounted as braking, never silently erased.
        double overflow=Math.max(0,next-capacity);
        next-=overflow;brake+=overflow;
        double rpm=Math.sqrt((next/inertia)*2)*30/Math.PI;
        if(!Double.isFinite(rpm)||!Double.isFinite(brake))throw new IllegalArgumentException("unbounded rotor result");
        return new Step(new State(next),rpm,admitted,delivered,friction,steamWorkJ-admitted,brake);
    }
}
