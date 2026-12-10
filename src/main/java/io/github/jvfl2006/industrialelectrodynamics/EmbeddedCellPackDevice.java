package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.battery.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** Persistent native solver adapter. Intended for new manufactured-cell block family;
 * no independent ticking block entity and no automatic ground reference. */
final class EmbeddedCellPackDevice extends EmbeddedPersistentGridDevice {
    private final BatteryChemistry chemistry;
    private final LeadAcidDesign.Case box;
    private CellPackDesign design,draft;
    private CellPackDesign.Compiled compiled;
    private CellPackThermal thermal;
    private CellPackPhysics.State state;
    private Port wire;
    private boolean numericalFault,measured;
    private CellPackPhysics.Step lastMeasuredStep;
    private double solved,voltage,current,dt,ambient=25;
    private String fault="";
    private int[] stock=new int[4];
    private boolean bmsInstalled;
    private CellPackBms.Settings bms=new CellPackBms.Settings(false,true,.05);
    private String bmsTrip="";
    EmbeddedCellPackDevice(BatteryChemistry chemistry,LeadAcidDesign.Case box,CompoundTag payload){
        super(payload);this.chemistry=chemistry;this.box=box;
        var t=payload.getCompound("IEDCellPack");
        ambient=t.contains("ambient",99)?CellPackNbt.number(t,"ambient"):25;
        if(ambient< -100||ambient>100)throw new IllegalArgumentException("Invalid saved ambient");
        numericalFault=t.getBoolean("numericalFault");fault=t.getString("fault");if(t.contains("stock",11))stock=checkedStock(t.getIntArray("stock"));
        if(t.contains("bms",10)){
            var m=t.getCompound("bms");bmsInstalled=m.getBoolean("installed");
            bms=new CellPackBms.Settings(bmsInstalled&&m.getBoolean("enabled"),m.getBoolean("balance"),CellPackNbt.number(m,"conductance"));bmsTrip=m.getString("trip");
        }
        if(t.contains("draft",10)){draft=validated(CellPackNbt.design(t.getCompound("draft")));}
        if(t.contains("design",10)){
            design=validated(CellPackNbt.design(t.getCompound("design")));compiled=design.compile();thermal=new CellPackThermal(design,compiled);
            state=CellPackNbt.state(t.getCompound("state"),design);
        }else if(t.contains("state"))throw new IllegalArgumentException("Cell state without design");
        if(t.contains("solved",99))solved=Math.max(0,Math.min(.05,CellPackNbt.number(t,"solved")));
    }
    private CellPackDesign validated(CellPackDesign d){
        if(d.chemistry()!=chemistry||d.enclosure()!=box)throw new IllegalArgumentException("Cell pack chemistry or enclosure mismatch");
        d.compile();return d;
    }
    synchronized void setAmbient(double value){
        if(!Double.isFinite(value)||value< -100||value>100)throw new IllegalArgumentException("Invalid ambient temperature");ambient=value;
    }
    synchronized void setDesign(CellPackDesign d,boolean saveDraft,boolean materialsPaid){
        if(design!=null)throw new IllegalArgumentException("Assembly locked");
        if(wire!=null&&wire.pending!=null)throw new IllegalArgumentException("Electrical solve in progress");
        d=validated(d);
        if(saveDraft){draft=d;return;}
        if(!materialsPaid)throw new IllegalArgumentException("Assembly material payment required");
        var next=d.compile();var initial=CellPackPhysics.fresh(d,0);var nextThermal=new CellPackThermal(d,next);
        design=d;compiled=next;thermal=nextThermal;state=initial;draft=null;fault="";numericalFault=false;measured=false;solved=0;
    }
    private static int[] checkedStock(int[] a){
        if(a.length!=4)throw new IllegalArgumentException("Invalid cell material inventory");int[] copy=a.clone();
        for(int n:copy)if(n<0||n>1_000_000)throw new IllegalArgumentException("Invalid material stock");return copy;
    }
    synchronized void stock(int[] a,boolean depositing){if(depositing&&design!=null)throw new IllegalArgumentException("Pack assembled");stock=checkedStock(a);}
    synchronized void configure(CompoundTag t,boolean creative,boolean operator,boolean wired){
        if(wire!=null&&wire.pending!=null)throw new IllegalArgumentException("Electrical solve in progress");
        if(t.getBoolean("installBms")){
            if(wired||design==null||bmsInstalled)throw new IllegalArgumentException("Assembled disconnected pack without BMS required");
            bmsInstalled=true;bms=new CellPackBms.Settings(true,true,.05);bmsTrip="";return;
        }
        if(t.getBoolean("configureBms")){
            if(!bmsInstalled||wired)throw new IllegalArgumentException("Installed BMS and disconnected pack required");
            bms=new CellPackBms.Settings(t.getBoolean("enabled"),t.getBoolean("balance"),CellPackNbt.number(t,"conductance"));return;
        }
        if(t.getBoolean("resetBms")){
            if(!bmsInstalled||wired||state==null)throw new IllegalArgumentException("Disconnect before BMS reset");
            var remaining=CellPackBms.trip(compiled,state,0);
            if(!remaining.isEmpty())throw new IllegalArgumentException("BMS condition persists: "+remaining);
            bmsTrip="";return;
        }
        if(t.getBoolean("resetNumericalFault")){
            if(!operator||wired||state==null||!numericalFault||java.util.Arrays.stream(state.groups()).anyMatch(BatteryPhysics.State::failed))throw new IllegalArgumentException("Disconnected recoverable pack and creative operator required");
            numericalFault=false;fault="";measured=false;return;
        }
        if(t.contains("creativeSoc",99)){
            if(!operator||wired||state==null||numericalFault||java.util.Arrays.stream(state.groups()).anyMatch(BatteryPhysics.State::failed))throw new IllegalArgumentException("Disconnected healthy pack and creative operator required");
            double soc=CellPackNbt.number(t,"creativeSoc");if(soc<0||soc>1)throw new IllegalArgumentException("SOC 0..100%");
            var groups=state.groups();for(int i=0;i<groups.length;i++){var g=groups[i];groups[i]=BatteryPhysics.restore(soc,g.soh(),0,g.celsius(),g.cycles(),g.damage(),g.heatJ(),g.terminalJ(),false);}
            state=new CellPackPhysics.State(groups,state.busbarHeatJ(),state.terminalJ(),state.balanceHeatJ());measured=false;return;
        }
        var d=validated(CellPackNbt.design(t));
        if(t.getBoolean("saveDraft")){setDesign(d,true,false);return;}
        var materials=CellPackMaterials.requirements(d);
        var old=new CellPackMaterials(stock[0],stock[1],stock[2],stock[3]);
        var next=creative?old:old.consume(materials);
        setDesign(d,false,true);stock=new int[]{next.cells(),next.copperBundles(),next.insulationBundles(),next.supportBundles()};
    }
    @Override synchronized void bind(ElectricalNetwork n,IElectricNode a,IElectricNode b){
        if(wire!=null)throw new IllegalStateException("Duplicate cell pack port");wire=new Port(a,b);n.addWire(wire);
    }
    @Override synchronized void unbind(){if(wire!=null){wire.remove();wire=null;}}
    private final class Port extends AbstractElectricWire implements ITimeAwareWire,IOuterHook,IStaticResidual {
        private CellPackPhysics.Step pending;
        private double g=1/BatteryPhysics.OPEN_R,history;
        private int orientation=1;
        Port(IElectricNode a,IElectricNode b){super(a,b);}
        @Override public boolean isSource(){return true;}
        @Override public double conductance(){return g;}
        private boolean active(){return network!=null&&(node1==null||(!network.isLeaf(node1)&&node1.getIndex()>=0))&&(node2==null||(!network.isLeaf(node2)&&node2.getIndex()>=0));}
        private int polarity(){return orientation*(design!=null&&design.reversed()?-1:1);}
        @Override public void preSolve(){
            synchronized(EmbeddedCellPackDevice.this){
                double elapsed=getDeltaTime(),old=g;pending=null;history=0;g=1/BatteryPhysics.OPEN_R;
                if(state!=null&&Double.isFinite(elapsed)&&elapsed>0){
                    pending=EmbeddedCellPackDevice.this.prepare(elapsed);g=1/pending.resistance();
                    history=-polarity()*g*pending.emf();
                }
                if(network!=null&&g!=old)network.updateConductance(this,g-old);
            }
        }
        @Override public void addStaticResidual(IResidualAdder rhs){
            if(node1!=null&&node1.getIndex()>=0)rhs.add(node1.getIndex(),-history);
            if(node2!=null&&node2.getIndex()>=0)rhs.add(node2.getIndex(),history);
        }
        @Override public double current(){return active()?super.current()+history:0;}
        @Override public void postUpperSolve(){
            synchronized(EmbeddedCellPackDevice.this){
                var step=pending;pending=null;if(step==null||!active()||!isConverged())return;
                double v=polarity()*potentialDifference(),i=-polarity()*current();
                try{state=advance(step,v,i);solved+=step.dt();dt=step.dt();voltage=v;current=i;measured=!step.isolated();lastMeasuredStep=measured?step:null;
                    if(bms.enabled()&&bmsTrip.isEmpty()&&!step.isolated())bmsTrip=CellPackBms.trip(compiled,state,i,step);
                }
                catch(IllegalArgumentException ex){
                    numericalFault=true;fault="NUMERICAL FAULT";measured=false;
                    var failure=new ArithmeticException("cell pack rejected accepted electrical substep");failure.initCause(ex);throw failure;
                }
            }
        }
        @Override public void flipNodes(){super.flipNodes();orientation=-orientation;history=-history;}
    }
    private CellPackPhysics.State advance(CellPackPhysics.Step step,double v,double i){
        var next=CellPackPhysics.advance(compiled,step,v,i,ambient);
        double supplemental=Math.max(0,next.busbarHeatJ()-state.busbarHeatJ()+next.balanceHeatJ()-state.balanceHeatJ());
        return thermal.exchange(next,step.dt(),supplemental,compiled.group().failureC);
    }
    private CellPackPhysics.Step prepare(double elapsed){
        boolean tripped=bmsInstalled&&!bmsTrip.isEmpty();
        return CellPackPhysics.prepare(compiled,state,elapsed,numericalFault||tripped,CellPackBms.shunts(bms,tripped,state));
    }
    @Override synchronized void endTick(long tick){
        if(state==null||wire!=null&&wire.pending!=null)return;
        if(solved<=0)measured=false;double elapsed=Math.max(0,.05-solved);
        if(elapsed>0){var step=prepare(elapsed);state=advance(step,step.terminalV(0),0);}
        solved=0;
    }
    @Override synchronized CompoundTag snapshot(){
        var t=new CompoundTag();t.putInt("schema",CellPackNbt.SCHEMA);t.putDouble("ambient",ambient);t.putDouble("solved",solved);
        t.putBoolean("numericalFault",numericalFault);t.putString("fault",fault);t.putIntArray("stock",stock);
        var b=new CompoundTag();b.putBoolean("installed",bmsInstalled);b.putBoolean("enabled",bms.enabled());b.putBoolean("balance",bms.balance());b.putDouble("conductance",bms.conductance());b.putString("trip",bmsTrip);t.put("bms",b);
        if(draft!=null)t.put("draft",CellPackNbt.design(draft));if(design!=null){t.put("design",CellPackNbt.design(design));t.put("state",CellPackNbt.state(state));}
        saved.put("IEDCellPack",t);return saved.copy();
    }
    @Override synchronized CompoundTag apiPanel(){var t=livePanel(false);t.remove("wired");return t;}
    @Override synchronized CompoundTag livePanel(boolean wired){
        var t=new CompoundTag();t.putString("kind","cell_pack");t.putString("chemistry",chemistry.name());t.putString("case",box.name());
        t.putIntArray("stock",stock);t.putString("reference",chemistry.reference);t.putBoolean("configured",design!=null);t.putBoolean("wired",wired);t.putString("fault",fault);
        var d=design!=null?design:draft!=null?draft:CellPackDesign.auto(chemistry,box,4,1,5,50,false);
        var p=design!=null?compiled:d.compile();t.put("design",CellPackNbt.design(d));t.putDouble("nominalV",p.nominalV());t.putDouble("nominalAh",p.ah());
        t.putDouble("massKg",p.massKg());t.putDouble("occupied",p.occupiedFraction());t.putDouble("busbarR",p.busbarR());t.putDouble("copperKg",p.copperKg());
        var m=CellPackMaterials.requirements(d);t.putIntArray("materials",new int[]{m.cells(),m.copperBundles(),m.insulationBundles(),m.supportBundles()});
        t.putInt("series",d.series());t.putInt("parallel",d.parallel());t.putInt("busbar",d.busbarMm2());
        t.putDouble("chargeV",p.group().chargeV*d.series());t.putDouble("cutV",p.group().cutV*d.series());t.putDouble("maxCharge",p.chargeA());t.putDouble("continuous",p.continuousA());
        t.putDouble("ambient",ambient);t.putBoolean("bmsInstalled",bmsInstalled);t.putBoolean("bmsEnabled",bms.enabled());t.putBoolean("bmsBalance",bms.balance());t.putDouble("bmsConductance",bms.conductance());t.putString("bmsTrip",bmsTrip);t.putBoolean("measured",measured);t.putBoolean("isolated",numericalFault||bmsInstalled&&!bmsTrip.isEmpty());
        if(state!=null){
            double soc=CellPackPhysics.minSOC(state),soh=CellPackPhysics.minSOH(state),ocv=0,r0=p.busbarR(),rc=0,chemical=0,cycles=0,damage=0,polarization=0;
            boolean failed=false;double remaining=Double.POSITIVE_INFINITY;
            var groups=new ListTag();int groupIndex=0;for(var g:state.groups()){
                var sample=CellPackNbt.group(g);
                double groupOcv=p.group().voltage(g.soc()),groupR=p.group().resistance(g.soc(),g.celsius(),g.soh());
                sample.putDouble("ocv",groupOcv);sample.putDouble("resistance",groupR);
                sample.putDouble("capacity",p.group().ah*g.soh());
                sample.putDouble("chemicalJ",BatteryPhysics.chemicalJ(p.group(),g));
                if(measured&&lastMeasuredStep!=null){
                    sample.putDouble("terminalV",CellPackPhysics.groupVoltage(lastMeasuredStep,groupIndex,current));
                    sample.putDouble("current",CellPackPhysics.groupCurrent(lastMeasuredStep,groupIndex,current));
                }
                groupIndex++;groups.add(sample);ocv+=groupOcv;r0+=p.group().resistance(g.soc(),g.celsius(),g.soh());
                rc+=BatteryPhysics.polarizationJ(p.group(),g);chemical+=BatteryPhysics.chemicalJ(p.group(),g);
                cycles=Math.max(cycles,g.cycles());damage=Math.max(damage,g.damage());polarization+=g.polarization();
                remaining=Math.min(remaining,p.group().ah*g.soh()*g.soc());failed|=g.failed();
            }
            t.put("groups",groups);t.putDouble("soc",soc);t.putDouble("maxSOC",CellPackPhysics.maxSOC(state));t.putDouble("soh",soh);
            t.putDouble("capacity",p.ah()*soh);t.putDouble("remainingAh",remaining);t.putDouble("ocv",ocv);t.putDouble("resistance",r0);
            t.putDouble("polarization",polarization);t.putDouble("chemicalJ",chemical);t.putDouble("rcJ",rc);t.putDouble("heatJ",CellPackPhysics.heatJ(state));
            t.putInt("thermalLinks",thermal.connections());t.putDouble("balanceHeatJ",state.balanceHeatJ());t.putDouble("terminalJ",state.terminalJ());t.putDouble("temperature",CellPackPhysics.maxTemperature(state));t.putDouble("cycles",cycles);t.putDouble("damage",damage);t.putBoolean("failed",failed);
            if(measured){t.putDouble("voltage",voltage);t.putDouble("current",current);t.putDouble("power",voltage*current);t.putDouble("dt",dt);}
            t.putString("state",failed?"FAILED":numericalFault?"NUM FAULT":bmsInstalled&&!bmsTrip.isEmpty()?"BMS TRIP":!measured||Math.abs(current)<.001?"IDLE":current>0?"DISCHARGE":"CHARGE");
        }else t.putString("state",draft!=null?"DRAFT":"EMPTY");
        return t;
    }
}
