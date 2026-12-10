package io.github.jvfl2006.industrialelectrodynamics.battery;

/** Optional installed supervisory controller. It physically opens a two-terminal
 * contactor at the next solver step after a trip; no implicit battery current clamp.
 * Balance is passive shunting of selected series groups and consumes stored energy. */
public final class CellPackBms {
    private CellPackBms(){}
    public record Settings(boolean enabled,boolean balance,double conductance) {
        public Settings {if(!Double.isFinite(conductance)||conductance<0||conductance>1)throw new IllegalArgumentException("Balance conductance 0..1 S");}
    }
    public static double[] shunts(Settings settings,boolean latched,CellPackPhysics.State pack){
        var groups=pack.groups();double[] out=new double[groups.length];
        if(!settings.enabled||!settings.balance||latched)return out;
        double min=CellPackPhysics.minSOC(pack);
        for(int j=0;j<groups.length;j++){
            var g=groups[j];
            if(!g.failed()&&g.soc()>.2&&g.soc()-min>.015&&g.celsius()<45)out[j]=settings.conductance;
        }
        return out;
    }
    public static String trip(CellPackDesign.Compiled compiled,CellPackPhysics.State state,double current){
        return trip(compiled,state,current,null);
    }
    /** The native adapter supplies the accepted circuit step. Protection uses the
     * actual solved group terminal voltage, including the balancing branch. */
    public static String trip(CellPackDesign.Compiled compiled,CellPackPhysics.State state,double current,CellPackPhysics.Step step){
        var groups=state.groups();var p=compiled.group();
        for(var g:groups)if(g.failed())return "GROUP FAILURE";
        if(current<-.001&&-current>compiled.chargeA())return "CHARGE CURRENT";
        if(current>.001&&current>compiled.continuousA())return "DISCHARGE CURRENT";
        for(int j=0;j<groups.length;j++){
            var g=groups[j];double i=step==null?current:CellPackPhysics.groupCurrent(step,j,current);
            double v=step==null?p.voltage(g.soc())-i*p.resistance(g.soc(),g.celsius(),g.soh())-g.polarization():CellPackPhysics.groupVoltage(step,j,current);
            if(Math.abs(i)<=.001&&v>p.chargeV+1e-6)return "GROUP OVERVOLTAGE / REST";
            if(i<-.001){
                if(-i>p.maxCharge)return "GROUP CHARGE CURRENT";
                if(g.celsius()<p.chargeMinC||g.celsius()>p.chargeMaxC)return "CHARGE TEMPERATURE";
                if(g.soc()>=1||v>=p.chargeV)return "GROUP OVERVOLTAGE / FULL";
            }else if(i>.001){
                if(i>p.continuous)return "GROUP DISCHARGE CURRENT";
                if(g.celsius()<p.dischargeMinC||g.celsius()>p.dischargeMaxC)return "DISCHARGE TEMPERATURE";
                if(g.soc()<=0||v<=p.cutV)return "GROUP UNDERVOLTAGE / EMPTY";
            }
        }
        return "";
    }
}
