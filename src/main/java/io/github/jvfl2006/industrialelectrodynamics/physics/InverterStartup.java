package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Cautious, finite DC-link precharge and load-following controller.
 * The reserve is internal energy, not a second ideal voltage source.
 * Only actual converged DC input is credited by the converter ledger.
 */
public final class InverterStartup {
    public static final double PRECHARGE_AMPS=5, SETTLE_SECONDS=.025, SOLVER_TIMEOUT=.15;
    private double stableSeconds, failedSeconds, demandA, lastOutputW, softStart;
    private boolean running;
    public record Command(double peak,double chargeA,String status){}
    public double[] state(){return new double[]{stableSeconds,failedSeconds,demandA,lastOutputW,softStart,running?1:0};}
    public void restore(double[] s){if(s.length!=6)return;for(double v:s)if(!Double.isFinite(v)||v<0)return;stableSeconds=Math.min(1,s[0]);failedSeconds=s[1];demandA=s[2];lastOutputW=s[3];softStart=Math.min(1,s[4]);running=s[5]==1;}
    public void reset(){stableSeconds=failedSeconds=demandA=lastOutputW=softStart=0;running=false;}
    public Command command(double bus,double stored,double capacity,double requestedRms,
                           boolean three,double rating,double efficiency,double dt){
        double target=running?capacity*.25:capacity*.10, start=capacity*.05;
        double peak=AveragedInverterPort.peak(bus,requestedRms,three);
        if(bus<5||peak<.01){running=false;softStart=0;demandA=0;return new Command(0,0,"WAITING FOR DC INPUT");}
        if(stored<start*.15){running=false;softStart=0;}
        if(!running&&stored>=start&&stableSeconds>=SETTLE_SECONDS)running=true;
        double replenishS=running?.05:.25;
        double desiredW=Math.max(0,lastOutputW/efficiency+Math.max(0,target-stored)/replenishS);
        double cap=running?rating:Math.min(rating,PRECHARGE_AMPS);
        double desired=Math.min(cap,Math.min(Math.max(0,capacity-stored)/dt,desiredW)/bus);
        // Slow upward ramp during precharge, fast load-following when running; immediate reduction.
        double rampRate=running?600:200;
        demandA=Math.min(desired,demandA+rampRate*dt);
        if(!running)return new Command(0,demandA,stableSeconds<SETTLE_SECONDS?"DC LINK SETTLING":"DC LINK PRECHARGE");
        softStart=Math.min(1,softStart+dt/.10);
        return new Command(peak*softStart,demandA,softStart<1?"AC SOFT START":
             peak+1e-6<requestedRms*Math.sqrt(2)?"DC VOLTAGE LIMIT":"RUNNING");
    }
    public void solved(double dt,double deliveredW){stableSeconds=Math.min(1,stableSeconds+dt);failedSeconds=0;
        lastOutputW+=(Math.max(0,deliveredW)-lastOutputW)*Math.min(1,dt/.025);}
    public boolean failed(double dt){stableSeconds=0;running=false;softStart=0;demandA=0;lastOutputW=0;failedSeconds+=dt;return failedSeconds>=SOLVER_TIMEOUT;}
    public double failedSeconds(){return failedSeconds;}
}
