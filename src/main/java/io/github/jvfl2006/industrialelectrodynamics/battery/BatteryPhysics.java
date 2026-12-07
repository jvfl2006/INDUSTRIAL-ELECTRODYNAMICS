package io.github.jvfl2006.industrialelectrodynamics.battery;

/** Independent, SI-unit, bidirectional first-order equivalent circuit.
 * Positive current and terminal work mean DISCHARGE. No BMS or operational current clamp.
 * A latched physical failure changes the equivalent to a passive near-open branch.
 */
public final class BatteryPhysics {
    public static final double AMBIENT=25, OPEN_R=1e9;
    private BatteryPhysics(){}
    // Preserve the original reference-pack API for existing tests and equipment.
    public static double capacityC(BatteryChemistry p,State s){return capacityC(BatteryProfile.reference(p),s);}
    public static double chemicalJ(BatteryChemistry p,State s){return chemicalJ(BatteryProfile.reference(p),s);}
    public static double polarizationJ(BatteryChemistry p,State s){return polarizationJ(BatteryProfile.reference(p),s);}
    public static double storedJ(BatteryChemistry p,State s){return storedJ(BatteryProfile.reference(p),s);}
    public static Step prepare(BatteryChemistry p,State s,double dt){return prepare(BatteryProfile.reference(p),s,dt);}
    public static State advance(BatteryChemistry p,Step s,double v,double i,double ambient){return advance(BatteryProfile.reference(p),s,v,i,ambient);}
    public static State idle(BatteryChemistry p,State s,double dt,double ambient){return idle(BatteryProfile.reference(p),s,dt,ambient);}

    public record State(double soc,double soh,double polarization,double celsius,double cycles,
                        double damage,double heatJ,double terminalJ,boolean failed){}
    public record Step(State initial,double dt,double emf,double resistance,double decay,boolean isolated){
        public Step(State initial,double dt,double emf,double resistance,double decay){this(initial,dt,emf,resistance,decay,initial.failed());}
    }
    public static State fresh(double soc){return restore(soc,1,0,AMBIENT,0,0,0,0,false);}
    private static double finite(double v,double fallback){return Double.isFinite(v)?v:fallback;}
    private static double clamp(double v,double lo,double hi){return Math.max(lo,Math.min(hi,v));}
    public static State restore(double soc,double soh,double vp,double temp,double cycles,double damage,double heat,double terminal,boolean failed){
        double d=clamp(finite(damage,1),0,1);
        boolean f=failed||d>=1;
        return new State(clamp(finite(soc,0),0,1),clamp(finite(soh,.05),.05,1),clamp(finite(vp,0),-1e6,1e6),
            clamp(finite(temp,AMBIENT),-100,1e6),Math.max(0,finite(cycles,0)),f?1:d,Math.max(0,finite(heat,0)),finite(terminal,0),f);
    }
    public static double capacityC(BatteryProfile p,State s){return 3600*p.ah*s.soh;}
    public static double chemicalJ(BatteryProfile p,State s){return capacityC(p,s)*p.integral(s.soc);}
    public static double polarizationJ(BatteryProfile p,State s){return .5*(p.tau/p.r1)*s.polarization*s.polarization;}
    public static double storedJ(BatteryProfile p,State s){return chemicalJ(p,s)+polarizationJ(p,s);}
    /** Average RC voltage for a constant-current step, stamped before MNA solve.
     * A tiny positive numerical resistance bounds frozen-OCV work even across SOC endpoints.
     * This is conservative, not a physical extra resistor; its energy is explicitly accounted.
     */
    public static Step prepare(BatteryProfile p,State s,double dt){return prepare(p,s,dt,false);}
    /** Numerical isolation is separate from irreversible physical damage. */
    public static Step prepare(BatteryProfile p,State s,double dt,boolean isolated){
        if(!Double.isFinite(dt)||dt<=0)throw new IllegalArgumentException("Invalid battery step");
        double x=dt/p.tau,one=-Math.expm1(-x),average=x==0?1:one/x;
        double guard=.5*p.maxSlope()*dt/capacityC(p,s);
        return s.failed||isolated?new Step(s,dt,0,OPEN_R,1-one,true):
            new Step(s,dt,p.voltage(s.soc)-average*s.polarization,
                p.resistance(s.soc,s.celsius,s.soh)+p.r1*Math.max(0,1-average)+guard,1-one);
    }
    public static double terminalV(Step step,double dischargeA){return step.emf-step.resistance*dischargeA;}
    public static State advance(BatteryProfile p,Step step,double terminalV,double dischargeA,double ambient){
        if(!Double.isFinite(terminalV)||!Double.isFinite(dischargeA)||!Double.isFinite(ambient))throw new IllegalArgumentException("Invalid battery measurement");
        State s=step.initial;double dt=step.dt, i=dischargeA, q=capacityC(p,s);
        // Do not accept a solved point inconsistent with the stamped electrical port.
        // Zero-current idle has no terminal work and may be evaluated without a network.
        double expected=terminalV(step,i);
        double voltageTolerance=1e-7+1e-8*Math.max(Math.abs(step.emf),Math.abs(i*step.resistance));
        if(i!=0&&(!Double.isFinite(expected)||Math.abs(terminalV-expected)>voltageTolerance))
            throw new IllegalArgumentException("Inconsistent battery terminal solution");
        double work=terminalV*i*dt;
        if(!Double.isFinite(work))throw new IllegalArgumentException("Invalid battery work");
        double one=-Math.expm1(-dt/p.tau);
        boolean isolated=step.isolated||s.failed;
        double chemicalI=isolated?0:i;
        double vp=s.polarization+(isolated?-s.polarization:chemicalI*p.r1-s.polarization)*one;
        double soc=s.soc,soh=s.soh,cycles=s.cycles,damage=s.damage;
        if(!s.failed){
            double dq=-chemicalI*dt*(chemicalI<0?p.efficiency:1);
            soc=clamp(soc+dq/q,0,1);
            double agingTemp=Math.exp(clamp((s.celsius-25)*Math.log(2.4)/20,-3,5));
            double selfRate=-Math.log1p(-p.monthlyLoss)/(30*86400);
            soc*=Math.exp(-selfRate*agingTemp*dt);
            double equivalent=Math.abs(chemicalI)*dt/(2*p.ah*3600);
            cycles+=equivalent;
            soh=clamp(soh-.2*equivalent*agingTemp/p.cycleLife,.05,1);
            // Low-charge calendar sulfation in constructed flooded packs. Estimated game
            // calibration: 20% capacity loss in 90 days at zero SOC and 25 C.
            if(p.constructedLead&&soc<.5)
                soh=clamp(soh-.2*dt/(90*86400)*Math.pow((.5-soc)/.5,2)*agingTemp,.05,1);
            // Constructed flooded lead packs have no current trip or calibrated pulse-to-failure
            // curve. Their continuous/pulse ratings are advisory: a discharge short must
            // dissipate actual energy and discharge the reservoir, not trigger an arbitrary
            // quadratic damage latch while the pack remains near ambient temperature.
            // Retain the provisional abuse law for the other reference chemistry fixtures,
            // and retain charge abuse, reversal, exhaustion and thermal failure for lead.
            boolean leadDischarge=p.chemistry==BatteryChemistry.LEAD_AGM&&chemicalI>0;
            double overCurrent=leadDischarge?0:Math.max(0,Math.abs(chemicalI)/(chemicalI<0?p.maxCharge:p.continuous)-1);
            double overPulse=chemicalI>0&&!leadDischarge?Math.max(0,chemicalI/p.pulse-1):0;
            double overVoltage=chemicalI<0?Math.max(0,terminalV/p.chargeV-1):0;
            double reverse=isolated?0:Math.max(0,-terminalV/p.nominalV);
            double temperatureExcess=chemicalI<0?Math.max(0,Math.max(p.chargeMinC-s.celsius,s.celsius-p.chargeMaxC)):
                Math.max(0,Math.max(p.dischargeMinC-s.celsius,s.celsius-p.dischargeMaxC));
            double overflow=chemicalI<0?Math.max(0,s.soc+dq/q-1):0;
            double underflow=chemicalI>0?Math.max(0,-(s.soc+dq/q)):0;
            double chemicalStress=switch(p.chemistry){
                case NICD -> .15;case LEAD_AGM -> .5;case NIMH -> .35;case LTO -> .45;case SODIUM_ION -> .8;default -> 1;
            };
            // Provisional calendar aging response of manufactured cells; not a lifetime prediction.
            double calendar=switch(p.chemistry){
                case LI_ION,NMC -> .025;case LFP -> .012;case LTO -> .006;case SODIUM_ION -> .018;case NIMH -> .009;default -> 0;
            };
            double highSoc=soc>.7?Math.pow((soc-.7)/.3,2):0;
            if(calendar>0)soh=clamp(soh-calendar*dt/(365*86400)*agingTemp*(.25+.75*highSoc),.05,1);
            damage=clamp(damage+dt*(overCurrent*overCurrent/7200+overPulse*overPulse/30+
                chemicalStress*overVoltage*overVoltage/30+reverse*reverse/20+
                Math.abs(chemicalI)/p.ah*temperatureExcess/360000)
                +chemicalStress*(overflow+underflow)*.5,0,1);
            // Depth-of-discharge abuse also ages lead, not the recoverable charge reservoir.
            if(p.chemistry==BatteryChemistry.LEAD_AGM&&chemicalI>0&&soc<.2)
                soh=clamp(soh-.001*equivalent*(.2-soc)/.2,.05,1);
        }
        // Phenomenological exothermic decomposition for lithium packs. The rate is
        // a game calibration, NOT a cell safety prediction. Heat comes exclusively
        // from consumed chemical energy; it can persist after electrical failure.
        if(p.chemistry==BatteryChemistry.LI_ION||p.chemistry==BatteryChemistry.LFP||p.chemistry==BatteryChemistry.NMC||p.chemistry==BatteryChemistry.LTO||p.chemistry==BatteryChemistry.SODIUM_ION){
            double onset=p.failureC-20;
            if(s.celsius>onset){
                double factor=switch(p.chemistry){case LFP,LTO->.2;case SODIUM_ION->.5;default->1;};
                double rate=Math.min(1,.0005*factor*Math.expm1(Math.min(8,(s.celsius-onset)/10)));
                soc*=Math.exp(-rate*dt);
            }
        }
        State next=new State(soc,soh,vp,s.celsius,cycles,damage,s.heatJ,s.terminalJ,s.failed);
        // Closed energy ledger: all electrical work, chemical energy and RC storage.
        // Loss includes ohmic, polarization, side-reaction, self-discharge, aging and
        // the conservative integration dissipation. Ambient cooling is accounted separately.
        double heat=storedJ(p,s)-storedJ(p,next)-work;
        double tolerance=1e-7+1e-12*Math.max(storedJ(p,s),storedJ(p,next));
        if(!Double.isFinite(heat)||heat < -tolerance)throw new IllegalArgumentException("Battery energy balance violated");
        heat=Math.max(0,heat);
        double a=-Math.expm1(-p.cooling*dt/p.heatCapacity);
        double t=ambient+(s.celsius-ambient)*(1-a)+(heat/dt)/p.cooling*a;
        boolean failed=s.failed||damage>=1||t>=p.failureC||soh<=.05;
        return restore(soc,soh,vp,t,cycles,damage,s.heatJ+heat,s.terminalJ+work,failed);
    }
    public static State idle(BatteryProfile p,State s,double dt,double ambient){
        return dt<=0?s:advance(p,prepare(p,s,dt),0,0,ambient);
    }
}
