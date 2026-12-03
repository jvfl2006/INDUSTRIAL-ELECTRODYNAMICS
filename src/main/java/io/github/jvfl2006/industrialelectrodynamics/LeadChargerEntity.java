package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.ConverterEnergy;
import io.github.jvfl2006.industrialelectrodynamics.physics.LeadChargerControl;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.solver.IOuterHook;

/** Four-terminal powered DC-DC charger. Only measured input energy funds output. */
public final class LeadChargerEntity extends ElectricBlockEntity {
    private volatile LeadChargerControl.Settings settings=new LeadChargerControl.Settings(14.4,13.6,20,false);
    private volatile double storedJ,lossJ,unresolvedJ;
    private volatile String fault="",status="OFF";
    private volatile Reading reading;
    private IElectricNode inP,inN,outP,outN;
    private ChargerOutputWire output;
    private int ticks;
    private record Reading(double inV,double inA,double outV,double outA,double target,double limit){}
    public LeadChargerEntity(BlockPos p,BlockState s){super(LabRegistry.LEAD_CHARGER_ENTITY.get(),p,s);}
    @Override public boolean isNoisy(){return false;}
    @Override public void buildCircuit(CircuitBuilder b){
        b.setTerminalCount(4);inP=b.terminalNode(0);inN=b.terminalNode(1);outP=b.terminalNode(2);outN=b.terminalNode(3);
        output=new ChargerOutputWire(outP,outN);b.add(output);
        // Numerical reference only, not a protective earth or galvanic isolation specification.
        b.connect(1e8f,inN,outN);b.add(new Input(inP,inN));
    }
    public void configure(CompoundTag t){
        if(t.getBoolean("reset")){fault="";var s=settings;settings=new LeadChargerControl.Settings(s.absorptionV(),s.floatV(),s.amps(),false);setChanged();return;}
        settings=new LeadChargerControl.Settings(t.getDouble("volts"),t.getDouble("floatV"),t.getDouble("amps"),t.getBoolean("enabled")&&fault.isEmpty());
        setChanged();
    }
    private final class Input extends InverterPortWire implements IOuterHook {
        private final LeadChargerControl.Stage stage=new LeadChargerControl.Stage();
        private LeadChargerControl.Settings last;
        private double bus,lastOut,budget,planned,target,limit;
        private boolean live;
        Input(IElectricNode p,IElectricNode n){super(p,n);}
        @Override public void preSolve(){
            if(getNetwork()==null)return;
            double dt=getNetwork().getDeltaTime();
            var s=settings;if(last!=s){last=s;stage.reset();lastOut=0;}
            budget=storedJ;planned=0;target=limit=0;live=false;
            if(!Double.isFinite(dt)||dt<=0){output.configure(0,0);configure(0,1e9,0);return;}
            live=s.enabled()&&fault.isEmpty()&&LeadChargerControl.validInput(bus);
            if(live){
                target=stage.floating()?s.floatV():s.absorptionV();
                limit=LeadChargerControl.outputLimit(budget,target,dt,s.amps());
                planned=target*limit*dt;
            }
            output.configure(target,limit);
            double a=live?LeadChargerControl.inputAmps(bus,budget,lastOut):0;
            configure(0,a>0?Math.max(.05,bus/a):1e9,a);
            status=!fault.isEmpty()?"FAULT":!s.enabled()?"OFF":!live?"WAITING FOR DC INPUT":limit<.01?"BUFFER RECOVERY":stage.floating()?"FLOAT":"CC / CV";
        }
        @Override public void postUpperSolve(){
            if(getNetwork()==null)return;double dt=getNetwork().getDeltaTime();
            if(!Double.isFinite(dt)||dt<=0)return;
            if(!isConverged()){
                storedJ=ConverterEnergy.afterUnresolvedExport(budget,planned,LeadChargerControl.EFFICIENCY);
                unresolvedJ+=Math.max(0,budget-storedJ);lastOut=0;reading=null;status="SOLVER RECOVERY";return;
            }
            double v=inP.getVoltage()-inN.getVoltage(),i=orientedCurrent();
            double ov=outP.getVoltage()-outN.getVoltage(),oi=output.orientedCurrent();
            if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(ov)||!Double.isFinite(oi)){
                storedJ=ConverterEnergy.afterUnresolvedExport(budget,planned,LeadChargerControl.EFFICIENCY);unresolvedJ+=Math.max(0,budget-storedJ);
                fault="INVALID SOLVER SAMPLE";reading=null;lastOut=0;return;
            }
            bus=v;
            double drawn=Math.max(0,v*i)*dt;
            double input=live&&LeadChargerControl.validInput(v)?drawn:0;
            double delivered=Math.max(0,-ov*oi)*dt, absorbed=Math.max(0,ov*oi)*dt;
            var step=ConverterEnergy.step(budget,LeadChargerControl.CAPACITY_J,input,delivered,LeadChargerControl.EFFICIENCY);
            storedJ=step.storedJ();lossJ+=step.dissipatedJ()+absorbed+Math.max(0,drawn-input);
            if(delivered>step.deliveredJ()+1e-5){fault="ENERGY DEFICIT";lossJ+=storedJ;storedJ=0;}
            if(last.enabled()&&v<-1)fault="REVERSED INPUT";
            if(last.enabled()&&v>LeadChargerControl.MAX_INPUT_V)fault="INPUT OVERVOLTAGE";
            if(last.enabled()&&ov<-.5)fault="REVERSED BATTERY";
            if(last.enabled()&&ov>last.absorptionV()+1)fault="OUTPUT OVERVOLTAGE";
            double chargeA=Math.max(0,-oi);
            if(live&&fault.isEmpty()&&limit>=last.amps()*.99){
                stage.sample(last,ov,chargeA,dt);
                status=stage.floating()?"FLOAT":chargeA>=limit*.98?"CONSTANT CURRENT":"CONSTANT VOLTAGE";
            }
            if(!fault.isEmpty())status="FAULT";
            lastOut=delivered/dt;reading=new Reading(v,i,ov,chargeA,target,limit);
        }
    }
    @Override public void electricalTick(){if(++ticks%20==0)setChanged();}
    @Override protected void read(CompoundTag t,boolean client){
        super.read(t,client);var n=t.getCompound("IEDLeadCharger");
        try{settings=new LeadChargerControl.Settings(n.getDouble("volts"),n.getDouble("floatV"),n.getDouble("amps"),n.getBoolean("enabled"));}
        catch(IllegalArgumentException e){settings=new LeadChargerControl.Settings(14.4,13.6,20,false);}
        double j=n.getDouble("storedJ"),l=n.getDouble("lossJ");
        storedJ=Double.isFinite(j)?Math.max(0,Math.min(LeadChargerControl.CAPACITY_J,j)):0;
        lossJ=Double.isFinite(l)?Math.max(0,l):0;double u=n.getDouble("unresolvedJ");unresolvedJ=Double.isFinite(u)?Math.max(0,u):0;fault=n.getString("fault");
    }
    @Override protected void write(CompoundTag t,boolean client){
        super.write(t,client);var n=new CompoundTag();var s=settings;n.putDouble("volts",s.absorptionV());n.putDouble("floatV",s.floatV());n.putDouble("amps",s.amps());n.putBoolean("enabled",s.enabled());n.putDouble("storedJ",storedJ);n.putDouble("lossJ",lossJ);n.putDouble("unresolvedJ",unresolvedJ);n.putString("fault",fault);t.put("IEDLeadCharger",n);
    }
    CompoundTag panelData(){
        var t=new CompoundTag();var s=settings;t.putString("kind","lead_charger");t.putDouble("volts",s.absorptionV());t.putDouble("floatV",s.floatV());t.putDouble("amps",s.amps());
        t.putBoolean("enabled",s.enabled()&&fault.isEmpty());t.putString("status",status);t.putString("fault",fault);t.putDouble("storedJ",storedJ);t.putDouble("lossJ",lossJ);t.putDouble("unresolvedJ",unresolvedJ);
        var r=reading;t.putBoolean("measured",r!=null);if(r!=null){t.putDouble("inV",r.inV());t.putDouble("inA",r.inA());t.putDouble("outV",r.outV());t.putDouble("outA",r.outA());t.putDouble("target",r.target());t.putDouble("limit",r.limit());}
        return t;
    }
}
