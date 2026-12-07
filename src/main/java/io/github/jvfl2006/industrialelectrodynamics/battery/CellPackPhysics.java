package io.github.jvfl2006.industrialelectrodynamics.battery;

import java.util.Arrays;

/** Independently aged series groups. Parallel members are symmetric equivalents.
 * Uses the existing passive RC model and includes actual busbar dissipation. */
public final class CellPackPhysics {
    private CellPackPhysics(){}
    public record State(BatteryPhysics.State[] groups,double busbarHeatJ,double terminalJ,double balanceHeatJ) {
        public State(BatteryPhysics.State[] groups,double busbarHeatJ,double terminalJ){this(groups,busbarHeatJ,terminalJ,0);}
        public State {
            if(groups==null||groups.length<1||groups.length>256||!Double.isFinite(busbarHeatJ)||busbarHeatJ<0||!Double.isFinite(terminalJ)||!Double.isFinite(balanceHeatJ)||balanceHeatJ<0)
                throw new IllegalArgumentException("Invalid pack state");
            groups=groups.clone();for(var g:groups)if(g==null)throw new IllegalArgumentException("Missing group");
        }
        @Override public BatteryPhysics.State[] groups(){return groups.clone();}
    }
    public record Step(State initial,BatteryPhysics.Step[] groups,double dt,double emf,double resistance,boolean isolated,double[] shunts) {
        public Step {groups=groups.clone();shunts=shunts.clone();}
        @Override public BatteryPhysics.Step[] groups(){return groups.clone();}
        @Override public double[] shunts(){return shunts.clone();}
        public double terminalV(double current){return emf-resistance*current;}
    }
    public static State fresh(CellPackDesign design,double soc){
        design.compile();var g=new BatteryPhysics.State[design.series()];Arrays.fill(g,BatteryPhysics.fresh(soc));return new State(g,0,0);
    }
    public static Step prepare(CellPackDesign.Compiled c,State state,double dt,boolean disconnect){
        return prepare(c,state,dt,disconnect,new double[state.groups.length]);
    }
    public static Step prepare(CellPackDesign.Compiled c,State state,double dt,boolean disconnect,double[] requestedShunts){
        if(!Double.isFinite(dt)||dt<=0||requestedShunts.length!=state.groups.length)throw new IllegalArgumentException("Invalid timestep or shunts");
        var g=state.groups;boolean isolated=disconnect;var shunts=requestedShunts.clone();
        for(var s:g)isolated|=s.failed();
        var steps=new BatteryPhysics.Step[g.length];double emf=0,r=c.busbarR();
        for(int i=0;i<g.length;i++){
            if(!Double.isFinite(shunts[i])||shunts[i]<0||shunts[i]>1)throw new IllegalArgumentException("Invalid balancing conductance");
            if(isolated)shunts[i]=0;
            steps[i]=BatteryPhysics.prepare(c.group(),g[i],dt,isolated);
            double divisor=1+shunts[i]*steps[i].resistance();
            emf+=steps[i].emf()/divisor;r+=steps[i].resistance()/divisor;
        }
        return new Step(state,steps,dt,isolated?0:emf,isolated?BatteryPhysics.OPEN_R:r,isolated,shunts);
    }
    public static double groupCurrent(Step step,int index,double packAmps){
        if(index<0||index>=step.groups.length||!Double.isFinite(packAmps))throw new IllegalArgumentException("Invalid group sample");
        if(step.isolated)return 0;
        var g=step.groups[index];double shunt=step.shunts[index];
        return (packAmps+shunt*g.emf())/(1+shunt*g.resistance());
    }
    public static double groupVoltage(Step step,int index,double packAmps){
        return BatteryPhysics.terminalV(step.groups[index],groupCurrent(step,index,packAmps));
    }
    public static State advance(CellPackDesign.Compiled c,Step step,double voltage,double amps,double ambient){
        if(!Double.isFinite(voltage)||!Double.isFinite(amps)||!Double.isFinite(ambient))throw new IllegalArgumentException("Nonfinite pack input");
        double expected=step.terminalV(amps);
        if(Math.abs(voltage-expected)>1e-7+1e-8*Math.max(Math.abs(step.emf),Math.abs(amps*step.resistance)))throw new IllegalArgumentException("Inconsistent pack solve");
        var next=new BatteryPhysics.State[step.groups.length];double loss,balance=0;
        if(step.isolated){
            for(int j=0;j<next.length;j++)next[j]=BatteryPhysics.advance(c.group(),step.groups[j],0,0,ambient);
            loss=Math.max(0,-voltage*amps*step.dt);
        }else{
            for(int j=0;j<next.length;j++){
                var g=step.groups[j];double shunt=step.shunts[j],cellI=groupCurrent(step,j,amps);
                double cellV=groupVoltage(step,j,amps);next[j]=BatteryPhysics.advance(c.group(),g,cellV,cellI,ambient);
                balance+=cellV*cellV*shunt*step.dt;
            }
            loss=amps*amps*c.busbarR()*step.dt;
        }
        return new State(next,step.initial.busbarHeatJ+loss,step.initial.terminalJ+voltage*amps*step.dt,step.initial.balanceHeatJ+balance);
    }
    public static double storedJ(CellPackDesign.Compiled c,State state){double total=0;for(var s:state.groups)total+=BatteryPhysics.storedJ(c.group(),s);return total;}
    public static double heatJ(State s){double total=s.busbarHeatJ+s.balanceHeatJ;for(var g:s.groups)total+=g.heatJ();return total;}
    public static double minSOC(State s){double v=1;for(var g:s.groups)v=Math.min(v,g.soc());return v;}
    public static double maxSOC(State s){double v=0;for(var g:s.groups)v=Math.max(v,g.soc());return v;}
    public static double maxTemperature(State s){double v=-100;for(var g:s.groups)v=Math.max(v,g.celsius());return v;}
    public static double minSOH(State s){double v=1;for(var g:s.groups)v=Math.min(v,g.soh());return v;}
    /** Optional external protection policy. No hidden disconnect in the bare battery.
     * A controller must latch and actuate the returned direction before a later solve. */
    public record Protection(boolean chargeBlocked,boolean dischargeBlocked,String reason){}
    public static Protection protection(CellPackDesign.Compiled c,State s,double current){
        var p=c.group();boolean charge=false,discharge=false;String reason="";
        for(var g:s.groups){
            double v=p.voltage(g.soc())-current*p.resistance(g.soc(),g.celsius(),g.soh())-g.polarization();
            if(g.failed()){charge=discharge=true;reason="GROUP_FAILURE";}
            if(g.celsius()<p.chargeMinC||g.celsius()>p.chargeMaxC||v>=p.chargeV||g.soc()>=1){charge=true;if(reason.isEmpty())reason="CHARGE_ENVELOPE";}
            if(g.celsius()<p.dischargeMinC||g.celsius()>p.dischargeMaxC||v<=p.cutV||g.soc()<=0){discharge=true;if(reason.isEmpty())reason="DISCHARGE_ENVELOPE";}
        }
        if(current>c.continuousA()){discharge=true;reason="DISCHARGE_CURRENT";}
        if(-current>c.chargeA()){charge=true;reason="CHARGE_CURRENT";}
        return new Protection(charge,discharge,reason);
    }
}
