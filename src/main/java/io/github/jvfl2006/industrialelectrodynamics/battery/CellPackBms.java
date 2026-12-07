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
        for(var g:state.groups())if(g.failed())return "GROUP FAILURE";
        if(current<-.001){
            if(-current>compiled.chargeA())return "CHARGE CURRENT";
            var p=compiled.group();
            for(var g:state.groups()){
                if(g.celsius()<p.chargeMinC||g.celsius()>p.chargeMaxC)return "CHARGE TEMPERATURE";
                double v=p.voltage(g.soc())-current*p.resistance(g.soc(),g.celsius(),g.soh())-g.polarization();
                if(g.soc()>=1||v>=p.chargeV)return "GROUP OVERVOLTAGE / FULL";
            }
        }
        if(current>.001){
            if(current>compiled.continuousA())return "DISCHARGE CURRENT";
            var p=compiled.group();
            for(var g:state.groups()){
                if(g.celsius()<p.dischargeMinC||g.celsius()>p.dischargeMaxC)return "DISCHARGE TEMPERATURE";
                double v=p.voltage(g.soc())-current*p.resistance(g.soc(),g.celsius(),g.soh())-g.polarization();
                if(g.soc()<=0||v<=p.cutV)return "GROUP UNDERVOLTAGE / EMPTY";
            }
        }
        return "";
    }
}
