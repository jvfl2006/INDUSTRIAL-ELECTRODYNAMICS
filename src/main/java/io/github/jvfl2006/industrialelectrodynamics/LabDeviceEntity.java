package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.SignalSampler;
import io.github.jvfl2006.industrialelectrodynamics.battery.BatteryChemistry;
import io.github.jvfl2006.industrialelectrodynamics.battery.BatteryPhysics;
import io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidDesign;
import io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidLayout;
import io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidMaterial;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import io.github.jvfl2006.industrialelectrodynamics.physics.ResistorPhysics;
import io.github.jvfl2006.industrialelectrodynamics.physics.PersistentResistorModel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.particles.ParticleTypes;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.State;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.solver.IOuterHook;

public final class LabDeviceEntity extends IedElectricBlockEntity implements BatteryPortWire.Host {
    private record Settings(double value,double resistance){}
    private java.util.UUID gridToken;
    java.util.UUID persistentGridToken(){if(gridToken==null)gridToken=java.util.UUID.randomUUID();return gridToken;}
    @Override String nativeDeviceType(){return deviceKind().name();}
    @Override java.util.UUID nativeDeviceToken(){return persistentGridToken();}
    @Override void writeNativeInitialState(CompoundTag t){writeDeviceState(t);}

    private volatile Settings config;
    private volatile SignalSampler.Snapshot snapshot;
    private volatile long lastSampleTick=Long.MIN_VALUE;
    // No field initializer: ElectricBehaviour builds the circuit during super construction.
    private volatile State history;
    private Reactive reactiveWire;
    private State savedHistory(){return ReactiveCompanion.initialState(history);}
    private volatile boolean dirty;
    // No initializer: the electric superclass may construct the branch before subclass fields initialize.
    private PersistentResistorModel resistorModel;
    synchronized PersistentResistorModel resistorModel() {
        if (resistorModel==null) resistorModel=new PersistentResistorModel(kind().resistor);
        return resistorModel;
    }
    // Atomic pair: chemistry and saved state always belong to the same pack.
    record BatteryReading(double voltage,double discharge,double dt){}
    private volatile BatteryPortWire.Pack batteryPack;
    private BatteryPortWire.Pack pendingBatteryStep;
    private volatile BatteryReading batteryReading;
    private volatile String batteryFault;
    private int batteryTicks;
    private LeadAcidLayout leadLayout,leadDraft;
    private boolean invalidLeadSave;
    private int[] leadStock;
    private int[] stock(){if(leadStock==null)leadStock=new int[LeadAcidMaterial.values().length];return leadStock;}
    private void deposit(ServerPlayer player){
        if(leadLayout!=null||invalidLeadSave)throw new IllegalArgumentException("Case already assembled or damaged");
        int[] stock=stock();
        for(var m:LeadAcidMaterial.values())for(var stack:player.getInventory().items){
            if(!stack.is(LabRegistry.LEAD_MATERIALS.get(m).get()))continue;
            int n=Math.min(stack.getCount(),LeadAcidMaterial.STOCK_LIMIT-stock[m.ordinal()]);
            if(n>0){stack.shrink(n);stock[m.ordinal()]+=n;}
        }
        player.getInventory().setChanged();setChanged();
    }
    private void withdraw(ServerPlayer player){
        int[] stock=stock();
        for(var m:LeadAcidMaterial.values())for(int pass=0;pass<37&&stock[m.ordinal()]>0;pass++){
            int n=Math.min(64,stock[m.ordinal()]);var item=new ItemStack(LabRegistry.LEAD_MATERIALS.get(m).get(),n);
            player.getInventory().add(item);int moved=n-item.getCount();stock[m.ordinal()]-=moved;
            if(moved<n)break;
        }
        player.getInventory().setChanged();setChanged();
    }
    private static BatteryPhysics.State emptyBattery(){return BatteryPhysics.restore(0,1,0,25,0,1,0,0,true);}
    synchronized BatteryPortWire.Pack battery(){
        if(batteryPack==null)batteryPack=new BatteryPortWire.Pack(BatteryChemistry.LEAD_AGM,kind().leadBattery()?emptyBattery():BatteryPhysics.fresh(.5));
        return batteryPack;
    }
    @Override public synchronized BatteryPortWire.Pack beginBatteryStep(){
        pendingBatteryStep=battery();return pendingBatteryStep;
    }
    @Override public synchronized void cancelBatteryStep(BatteryPortWire.Pack expected){
        if(pendingBatteryStep==expected)pendingBatteryStep=null;
    }
    private boolean batteryWired(){return getElectricBehaviour()!=null&&getElectricBehaviour().getConnections().values().stream().anyMatch(v->!v.isEmpty());}
    public synchronized void configureBattery(CompoundTag t,ServerPlayer actor){
        if(level instanceof ServerLevel server&&NativeAuthorityRuntime.configureBattery(server,this,t,actor))return;
        if(kind().leadBattery()){
            if(t.getBoolean("resetNumericalFault")){
                if(!actor.isCreative()||!actor.hasPermissions(2))throw new IllegalArgumentException("Creative operator only");
                var b=battery();
                if(!b.isolated()||b.state().failed()||leadLayout==null||invalidLeadSave)throw new IllegalArgumentException("No recoverable numerical isolation");
                if(pendingBatteryStep!=null||batteryWired())throw new IllegalArgumentException("Disconnect all battery cables before reset");
                batteryPack=b.withIsolation(false);batteryFault=null;batteryReading=null;solvedSeconds=0;setChanged();return;
            }
            if(t.contains("creativeSoc",99)){
                if(!actor.isCreative()||!actor.hasPermissions(2))throw new IllegalArgumentException("Creative operator only");
                if(leadLayout==null||invalidLeadSave||battery().state().failed()||battery().isolated())throw new IllegalArgumentException("Assembled healthy battery required");
                if(pendingBatteryStep!=null||batteryWired())throw new IllegalArgumentException("Disconnect all battery cables before setting test SOC");
                double soc=t.getDouble("creativeSoc");if(!Double.isFinite(soc)||soc<0||soc>1)throw new IllegalArgumentException("SOC must be 0 to 100%");
                var b=battery();var old=b.state();
                batteryPack=b.withState(BatteryPhysics.restore(soc,old.soh(),0,old.celsius(),old.cycles(),old.damage(),old.heatJ(),old.terminalJ(),false));
                batteryReading=null;solvedSeconds=0;setChanged();return;
            }
            if(t.getBoolean("withdraw")){withdraw(actor);return;}
            if(t.getBoolean("deposit")){deposit(actor);return;}
            if(leadLayout!=null||invalidLeadSave)throw new IllegalArgumentException("Case already assembled or damaged");
            if(pendingBatteryStep!=null)throw new IllegalArgumentException("Electrical solve in progress");
            var k=LargeEquipmentAssembly.layout(getBlockState());
            if(k==null||level==null)throw new IllegalArgumentException("Place complete enclosure first");
            var facing=LargeEquipmentAssembly.facing(getBlockState());
            for(int j=1;j<k.cells();j++){var q=k.cell(worldPosition,facing,j);if(!level.hasChunkAt(q)||!LargeEquipmentAssembly.owns(level.getBlockState(q),k,facing,j))throw new IllegalArgumentException("Incomplete enclosure");}
            var c=LeadAcidDesign.Case.byId(kind().id);var d=LeadAcidNbt.readLayout(t,c);var r=d.compile(c);
            if(t.getBoolean("saveDraft")){leadDraft=d;setChanged();syncBatteryVisual();return;}
            if(!actor.isCreative())leadStock=LeadAcidMaterial.consume(stock(),LeadAcidMaterial.requirements(d,c));
            leadLayout=d;leadDraft=null;batteryPack=new BatteryPortWire.Pack(r.profile(),BatteryPhysics.fresh(0),d.design().reversed());
            batteryReading=null;batteryFault=null;solvedSeconds=0;setChanged();syncBatteryVisual();return;
        }
        if(kind()!=LabKind.BATTERY_TEST||!t.getBoolean("commission")||!t.contains("soc")||!t.contains("chemistry"))
            throw new IllegalArgumentException("Battery commissioning requires explicit chemistry and SOC");
        if(pendingBatteryStep!=null)throw new IllegalArgumentException("Electrical solve in progress; retry test commissioning");
        var p=BatteryChemistry.valueOf(t.getString("chemistry"));double soc=t.getDouble("soc");
        if(!Double.isFinite(soc)||soc<0||soc>1)throw new IllegalArgumentException("SOC must be 0 to 100%");
        batteryPack=new BatteryPortWire.Pack(p,BatteryPhysics.fresh(soc));pendingBatteryStep=null;batteryReading=null;batteryFault=null;solvedSeconds=0;
        setChanged();
    }
    @Override public synchronized boolean acceptBatteryStep(BatteryPortWire.Pack expected,BatteryPhysics.Step step,double v,double i){
        if(pendingBatteryStep!=expected||battery()!=expected)return false;
        pendingBatteryStep=null;
        try{
            batteryPack=expected.withState(BatteryPhysics.advance(expected.profile(),step,v,i,BatteryPhysics.AMBIENT));
            batteryReading=expected.isolated()?null:new BatteryReading(v,i,step.dt());solvedSeconds+=step.dt();return true;
        }catch(IllegalArgumentException ex){
            batteryPack=expected.withIsolation(true);
            batteryReading=null;batteryFault="NUMERICAL FAULT";dirty=true;return false;
        }
    }
    private synchronized void syncBatteryVisual(){
        if(!(level instanceof ServerLevel server)||!kind().leadBattery())return;
        boolean sealed=leadLayout!=null||invalidLeadSave;
        boolean reversed=leadLayout!=null?leadLayout.design().reversed():leadDraft!=null&&leadDraft.design().reversed();
        applyBatteryVisual(server,sealed,reversed);
    }
    private void applyBatteryVisual(ServerLevel server,boolean sealed,boolean reversed){
        var s=server.getBlockState(worldPosition);if(!(s.getBlock() instanceof BatteryCaseBlock))return;
        var next=s.setValue(BatteryCaseBlock.SEALED,sealed).setValue(BatteryCaseBlock.REVERSED,reversed);
        if(next!=s)server.setBlock(worldPosition,next,2);
        var k=LargeEquipmentAssembly.layout(next);if(k==null)return;
        var f=LargeEquipmentAssembly.facing(next);
        for(int i=1;i<k.cells();i++){var p=k.cell(worldPosition,f,i);if(!server.hasChunkAt(p))continue;var part=server.getBlockState(p);
            if(!LargeEquipmentAssembly.owns(part,k,f,i)||!part.hasProperty(BatteryCaseBlock.SEALED))continue;
            var v=part.setValue(BatteryCaseBlock.SEALED,sealed).setValue(BatteryCaseBlock.REVERSED,reversed);if(v!=part)server.setBlock(p,v,2);
        }
    }
    private void batteryTick(ServerLevel server){
        if(kind().leadBattery()&&(batteryTicks==0||batteryTicks%100==0))syncBatteryVisual();
        BatteryPortWire.Pack pack;boolean idle;
        synchronized(this){
            if(pendingBatteryStep!=null)return; // do not advance the state between RHS stamp and converged commit
            var b=battery();double elapsed=solvedSeconds;solvedSeconds=0;idle=elapsed<=0;
            batteryPack=b.withState(BatteryPhysics.idle(b.profile(),b.state(),Math.max(0,.05-elapsed),BatteryPhysics.AMBIENT));pack=batteryPack;
        }
        if(idle){if(++idleTicks>=5)batteryReading=null;}else idleTicks=0;
        ++batteryTicks;setChanged(); // latest accepted state must be persisted even before the next second
        if(batteryTicks%10==0&&pack.state().celsius()>pack.profile().dischargeMaxC){
            var c=worldPosition.getCenter();server.sendParticles(ParticleTypes.SMOKE,c.x,c.y+.5,c.z,2,.15,.1,.15,.01);
        }
    }
    private double solvedSeconds;
    private int idleTicks,resistorTicks;
    private ResistorPhysics.State heat(){return resistorModel().heat();}
    LabKind deviceKind(){return kind();}
    public LabDeviceEntity(BlockPos pos,BlockState state){super(LabRegistry.DEVICE_ENTITY.get(),pos,state);}
    private LabKind kind(){return ((LabDeviceBlock)getBlockState().getBlock()).kind;}
    private Settings settings(){if(kind().resistive())return new Settings(0,resistorModel().baseOhms());var s=config;return s!=null?s:new Settings(kind().defaultValue,kind().defaultResistance);}
    public void configure(double value,double resistance){
        if(level instanceof net.minecraft.server.level.ServerLevel l&&NativeAuthorityRuntime.suppressed(l)){
            if(kind().resistive()&&NativeAuthorityRuntime.configureResistor(l,this,resistance))return;
            if(kind().passive()&&NativeAuthorityRuntime.configureReactive(l,this,value,resistance))return;
            throw new IllegalStateException("native control unavailable");
        }
        if(kind().resistive()){
            resistorModel().configure(resistance);snapshot=null;setChanged();return;
        }
        if(!kind().passive()||!Double.isFinite(value)||!Double.isFinite(resistance)
                ||value<1e-6||value>10||resistance<0.001||resistance>1000)throw new IllegalArgumentException("Invalid component settings");
        // Changing component parameters is a laboratory setup action, not an energy-conserving switch.
        config=new Settings(value,resistance);snapshot=null;setChanged();
    }
    @Override public void buildCircuit(CircuitBuilder nativeBuilder){
        var b=new PowerGridCircuitAccess(nativeBuilder);
        b.setTerminalCount(2);var a=b.terminalNode(0);var z=b.terminalNode(1);var s=settings();
        if(kind().battery()){b.addWire(new BatteryPortWire(this,a,z));return;}
        if(kind().resistive()){b.addWire(new PersistentResistorBranch(resistorModel(),a,z));return;}
        switch(kind()){
            case CAPACITOR -> {reactiveWire=new Reactive(Kind.CAPACITOR,s,a,z);b.addWire(reactiveWire);}
            case REACTOR -> {reactiveWire=new Reactive(Kind.INDUCTOR,s,a,z);b.addWire(reactiveWire);}
            default -> b.addWire(new Meter(s.resistance(),a,z));
        }
    }
    @Override public boolean isNoisy(){return false;}
    @Override public void electricalTick(){if(dirty){dirty=false;setChanged();}}
    @Override public void tick(){
        if(NativeAuthorityRuntime.suppressed(level))return;
        super.tick();
        if(level instanceof ServerLevel&&lastSampleTick!=Long.MIN_VALUE&&level.getGameTime()-lastSampleTick>5)snapshot=null;
        if(kind().battery()){if(level instanceof ServerLevel server){batteryTick(server);PersistentGridRuntime.checkpointLoaded(this);}return;}
        if(!kind().resistive()||!(level instanceof ServerLevel server)){PersistentGridRuntime.checkpointLoaded(this);return;}
        var model=resistorModel();model.endTick(server.getGameTime());
        var state=model.heat();
        applyResistorVisual(server,state.celsius(),state.failed());
        PersistentGridRuntime.checkpointLoaded(this);
    }
    @Override void nativeVisualTick(ServerLevel server,CompoundTag state){
        super.nativeVisualTick(server,state);
        if(kind().resistive()){
            var n=state.getCompound("IEDDevice");applyResistorVisual(server,n.getDouble("temperature"),n.getBoolean("failed"));
        }else if(kind().leadBattery()){
            var n=state.getCompound("IEDBattery");var design=n.contains("design",10)?n.getCompound("design"):n.getCompound("draft");applyBatteryVisual(server,n.contains("design",10)||n.getBoolean("invalidLeadSave"),design.getBoolean("reversed"));
        }
    }
    private void applyResistorVisual(ServerLevel server,double temperature,boolean failed){
        var bs=getBlockState();boolean hot=temperature>=525;
        if(bs.getValue(ResistorBlock.HOT)!=hot||bs.getValue(ResistorBlock.FAILED)!=failed){
            server.setBlock(worldPosition,bs.setValue(ResistorBlock.HOT,hot).setValue(ResistorBlock.FAILED,failed),3);setChanged();
        }
        if(++resistorTicks%10==0&&temperature>kind().resistor.failureC()*.8){
            var layout=LargeEquipmentAssembly.layout(bs);var c=layout==null?worldPosition.getCenter():layout.world(worldPosition,bs.getValue(ResistorBlock.HORIZONTAL_FACING),new net.minecraft.world.phys.Vec3(layout.width*8,layout.height*16-2,layout.depth*8));
            server.sendParticles(ParticleTypes.SMOKE,c.x,c.y,c.z,3,.15,.15,.15,.015);
        }
        if(resistorTicks%20==0)setChanged();
    }
    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(){
        var bs=getBlockState();var l=LargeEquipmentAssembly.layout(bs);
        if(l==null)return super.getRenderBoundingBox();
        return new net.minecraft.world.phys.AABB(worldPosition).minmax(new net.minecraft.world.phys.AABB(l.cell(worldPosition,bs.getValue(ResistorBlock.HORIZONTAL_FACING),l.cells()-1))).inflate(1);
    }
    @Override protected void read(CompoundTag t,boolean clientPacket){
        super.read(t,clientPacket);
        if(!clientPacket&&t.hasUUID("IEDGridToken"))gridToken=t.getUUID("IEDGridToken");
        readDeviceState(t,clientPacket);
    }
    void readDeviceState(CompoundTag t,boolean clientPacket){
        if(kind().battery()&&t.contains("IEDBattery")){
            var n=t.getCompound("IEDBattery");
            double elapsed=n.getDouble("solvedSeconds");solvedSeconds=Double.isFinite(elapsed)?Math.max(0,Math.min(.05,elapsed)):0;
            try{
                if(kind().leadBattery())leadStock=n.contains("stock")?LeadAcidMaterial.restore(n.getIntArray("stock")):new int[LeadAcidMaterial.values().length];
                if(kind().leadBattery()&&!n.contains("design",10)){
                    leadDraft=null;
                    if(n.contains("draft",10))try{var c=LeadAcidDesign.Case.byId(kind().id);var draft=LeadAcidNbt.readLayout(n.getCompound("draft"),c);draft.compile(c);leadDraft=draft;}catch(IllegalArgumentException ignored){}
                    synchronized(this){leadLayout=null;invalidLeadSave=n.getBoolean("invalidLeadSave");pendingBatteryStep=null;batteryPack=new BatteryPortWire.Pack(BatteryChemistry.LEAD_AGM,emptyBattery());batteryReading=null;batteryFault=invalidLeadSave?"INVALID SAVE":null;}
                    return;
                }
                for(String key:new String[]{"soc","soh","polarization","temperature","cycles","damage","heatJ","terminalJ"})
                    if(!n.contains(key,99)||!Double.isFinite(n.getDouble(key)))throw new IllegalArgumentException("Invalid battery save field: "+key);
                var p=BatteryChemistry.valueOf(n.getString("chemistry"));
                var s=BatteryPhysics.restore(n.getDouble("soc"),n.getDouble("soh"),n.getDouble("polarization"),n.getDouble("temperature"),
                    n.getDouble("cycles"),n.getDouble("damage"),n.getDouble("heatJ"),n.getDouble("terminalJ"),n.getBoolean("failed"));
                synchronized(this){
                    if(kind().leadBattery()){
                        var c=LeadAcidDesign.Case.byId(kind().id);var d=LeadAcidNbt.readLayout(n.getCompound("design"),c);var r=d.compile(c);
                        leadLayout=d;leadDraft=null;invalidLeadSave=false;batteryPack=new BatteryPortWire.Pack(r.profile(),s,d.design().reversed(),n.getBoolean("isolated"));
                    }else batteryPack=new BatteryPortWire.Pack(p,s).withIsolation(n.getBoolean("isolated"));
                    pendingBatteryStep=null;batteryReading=null;batteryFault=n.getString("fault");
                }
            }catch(IllegalArgumentException e){
                synchronized(this){pendingBatteryStep=null;batteryPack=new BatteryPortWire.Pack(BatteryChemistry.LEAD_AGM,BatteryPhysics.restore(0,1,0,25,0,1,0,0,true));batteryFault="INVALID SAVE";if(kind().leadBattery()){leadLayout=null;leadDraft=null;invalidLeadSave=true;leadStock=new int[LeadAcidMaterial.values().length];}}
            }
        }
        if(t.contains("IEDDevice")){
            var n=t.getCompound("IEDDevice");double v=n.getDouble("value"),r=n.getDouble("resistance");
            if(kind().resistive()){
                var p=kind().resistor; var model=resistorModel();
                double base=p.valid(r)?r:p.defaultOhms();
                var state=n.contains("temperature")?ResistorPhysics.restore(n.getDouble("temperature"),n.getDouble("dissipated"),n.getDouble("damage"),n.getBoolean("failed"),p):ResistorPhysics.State.COLD;
                double elapsed=n.getDouble("resistorSolvedSeconds");if(!Double.isFinite(elapsed)||elapsed<0||elapsed>.1)elapsed=0;
                model.restore(new PersistentResistorModel.Snapshot(base,state,elapsed));
            }
            if(kind().passive()&&Double.isFinite(v)&&v>=1e-6&&v<=10&&Double.isFinite(r)&&r>=0.001&&r<=1000)config=new Settings(v,r);
            double e=n.getDouble("stored");e=Double.isFinite(e)?e:0;
            // Migrate alpha 0.2.0's single stored value without inventing derivative history.
            if(n.contains("reactiveVoltage")&&n.contains("reactiveCurrent")){
                var restored=new State(n.getDouble("reactiveVoltage"),n.getDouble("reactiveCurrent"));
                history=restored.finite()?restored:State.ZERO;
            }else history=kind()==LabKind.REACTOR?new State(0,e):new State(e,0);
            if(!clientPacket&&reactiveWire!=null)reactiveWire.requestRestore(savedHistory());
        }
    }
    @Override protected synchronized void write(CompoundTag t,boolean clientPacket){
        super.write(t,clientPacket);
        if(!clientPacket)t.putUUID("IEDGridToken",persistentGridToken());
        if(!writeNativeProjection(t,kind().battery()?"IEDBattery":"IEDDevice"))writeDeviceState(t);
    }
    synchronized void writeDeviceState(CompoundTag t){
        if(kind().battery()){
            var b=battery();var s=b.state();var n=new CompoundTag();
            n.putInt("schema",1);n.putDouble("solvedSeconds",solvedSeconds);n.putString("chemistry",b.chemistry().name());n.putDouble("soc",s.soc());n.putDouble("soh",s.soh());
            n.putDouble("polarization",s.polarization());n.putDouble("temperature",s.celsius());n.putDouble("cycles",s.cycles());
            n.putDouble("damage",s.damage());n.putDouble("heatJ",s.heatJ());n.putDouble("terminalJ",s.terminalJ());n.putBoolean("failed",s.failed());n.putBoolean("isolated",b.isolated());
            n.putString("fault",batteryFault==null?"":batteryFault);if(kind().leadBattery()){if(leadLayout!=null)n.put("design",LeadAcidNbt.write(leadLayout));else if(leadDraft!=null)n.put("draft",LeadAcidNbt.write(leadDraft));n.putBoolean("invalidLeadSave",invalidLeadSave);n.putIntArray("stock",stock().clone());}t.put("IEDBattery",n);return;
        }
        var s=settings();var n=new CompoundTag();
        var h=savedHistory();
        n.putDouble("value",s.value());n.putDouble("resistance",s.resistance());
        if(kind().resistive()){var saved=resistorModel().snapshot();var state=saved.heat();n.putDouble("resistance",saved.baseOhms());n.putDouble("temperature",state.celsius());n.putDouble("dissipated",state.energy());n.putDouble("damage",state.damage());n.putBoolean("failed",state.failed());n.putDouble("resistorSolvedSeconds",saved.solvedSeconds());}
        n.putDouble("stored",kind()==LabKind.REACTOR?h.current():h.voltage());
        n.putDouble("reactiveVoltage",h.voltage());n.putDouble("reactiveCurrent",h.current());t.put("IEDDevice",n);
    }
    /** API probe: avoid lazy model/stock allocation in the existing GUI path. */
    synchronized CompoundTag apiPanel(){
        if(kind().battery()){
            if(batteryPack==null)return null;
            var t=DeviceObservationMapper.battery(batteryPack,batteryFault);
            boolean configured=!kind().leadBattery()||leadLayout!=null;t.putBoolean("configured",configured);
            var m=batteryReading;if(configured&&m!=null){t.putBoolean("measured",true);t.putDouble("voltage",m.voltage());t.putDouble("current",m.discharge());t.putDouble("dt",m.dt());}
            return t;
        }
        if(kind().resistive()&&resistorModel==null)return null;
        return panelData();
    }
    public CompoundTag panelData(){
        if(level instanceof net.minecraft.server.level.ServerLevel l&&NativeAuthorityRuntime.suppressed(l)){
            var nativePanel=NativeAuthorityRuntime.livePanel(l,this);
            if(nativePanel!=null)return nativePanel;
        }
        if(kind().battery())return batteryPanel();
        if(kind().resistive())return PanelData.resistor(kind(),resistorModel());
        var t=new CompoundTag();var s=settings();var k=kind();
        t.putString("kind",k.id);t.putDouble("value",s.value());t.putDouble("resistance",s.resistance());
        var h=savedHistory();
        t.putDouble("stored",k==LabKind.REACTOR?h.current():h.voltage());
        if(k.passive())t.putDouble("energy",ReactiveCompanion.energy(k==LabKind.REACTOR?Kind.INDUCTOR:Kind.CAPACITOR,s.value(),h));
        var m=snapshot;
        t.putString("state",m==null?"PENDING":"ON");
        if(m!=null){
            PanelData.putReading(t,m.reading());t.putDouble("dt",m.dt());
            t.putDouble("frequency",m.frequency());t.putDouble("instantV",m.instantaneousV());t.putDouble("instantI",m.instantaneousI());
            if(k==LabKind.OSCILLOSCOPE){double[] trace=m.trace();int[] q=new int[trace.length];
                for(int j=0;j<q.length;j++)q[j]=Float.floatToIntBits((float)trace[j]);t.putIntArray("trace",q);}
        }
        return t;
    }
    private synchronized CompoundTag batteryPanel(){
        var b=battery();var p=b.profile();var s=b.state();var m=batteryReading;var t=new CompoundTag();
        t.putString("kind","battery_core_test");t.putString("chemistry",p.chemistry.name());t.putString("reference",p.reference);
        t.putDouble("soc",s.soc());t.putDouble("soh",s.soh());t.putDouble("ocv",p.voltage(s.soc()));t.putDouble("polarization",s.polarization());
        t.putDouble("capacity",p.ah*s.soh());t.putDouble("remainingAh",p.ah*s.soh()*s.soc());t.putDouble("nominalV",p.nominalV);
        t.putDouble("resistance",s.failed()||b.isolated()?BatteryPhysics.OPEN_R:p.resistance(s.soc(),s.celsius(),s.soh()));t.putDouble("chemicalJ",BatteryPhysics.chemicalJ(p,s));
        t.putDouble("rcJ",BatteryPhysics.polarizationJ(p,s));t.putDouble("heatJ",s.heatJ());t.putDouble("terminalJ",s.terminalJ());
        t.putDouble("temperature",s.celsius());t.putDouble("cycles",s.cycles());t.putDouble("damage",s.damage());
        t.putDouble("chargeV",p.chargeV);t.putDouble("cutV",p.cutV);t.putDouble("maxCharge",p.maxCharge);t.putDouble("continuous",p.continuous);
        t.putBoolean("failed",s.failed());t.putBoolean("isolated",b.isolated());t.putString("fault",batteryFault==null?"":batteryFault);t.putBoolean("measured",m!=null);
        if(m!=null){t.putDouble("voltage",m.voltage());t.putDouble("current",m.discharge());t.putDouble("power",m.voltage()*m.discharge());t.putDouble("dt",m.dt());}
        t.putString("state",s.failed()?"FAILED":b.isolated()?"NUM FAULT":m==null||Math.abs(m.discharge())<.001?"IDLE":m.discharge()>0?"DISCHARGE":"CHARGE");
        if(kind().leadBattery()){
            t.putString("kind","lead_battery");t.putString("case",kind().id);
            t.putBoolean("wired",batteryWired());t.putBoolean("configured",leadLayout!=null);t.putBoolean("invalidLeadSave",invalidLeadSave);t.putIntArray("stock",stock().clone());
            t.put("design",LeadAcidNbt.write(leadLayout!=null?leadLayout:leadDraft!=null?leadDraft:LeadAcidLayout.auto(LeadAcidDesign.defaults(),LeadAcidDesign.Case.byId(kind().id),50)));
            if(leadLayout==null){t.putString("state",invalidLeadSave?"INVALID SAVE":leadDraft!=null?"DRAFT":"EMPTY");t.putBoolean("measured",false);}
        }
        return t;
    }
    private void sample(SignalSampler sampler,double v,double i,double dt){
        if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(dt)||dt<=0){sampler.reset();snapshot=null;return;}
        if(level!=null){long now=level.getGameTime();if(lastSampleTick!=Long.MIN_VALUE&&now-lastSampleTick>5)sampler.reset();lastSampleTick=now;}
        var result=sampler.add(v,i,dt);if(result!=null)snapshot=result;
    }
    private final class Meter extends ElectricWire implements IOuterHook {
        final SignalSampler sampler=new SignalSampler();
        Meter(double r,IElectricNode a,IElectricNode b){super(r,a,b);}
        @Override public void postUpperSolve(){
            if(getNetwork()!=null&&isConverged())sample(sampler,potentialDifference(),current(),getNetwork().getDeltaTime());else{sampler.reset();snapshot=null;}
        }
    }
    private final class Reactive extends TrapezoidalReactiveWire {
        Settings last; SignalSampler sampler=new SignalSampler();
        private volatile State pendingRestore;
        void requestRestore(State state){pendingRestore=state;}
        Reactive(Kind kind,Settings s,IElectricNode a,IElectricNode b){
            super(kind,s.value(),s.resistance(),LabDeviceEntity.this.savedHistory(),a,b,kind==Kind.INDUCTOR);last=s;
        }
        @Override public void preSolve(){
            var s=settings();if(!last.equals(s)){
                configureBranch(s.value(),s.resistance());last=s;sampler=new SignalSampler();snapshot=null;
            }
            State restore=pendingRestore;
            if(restore!=null){pendingRestore=null;restoreHistory(restore);sampler=new SignalSampler();snapshot=null;}
            // Apply adaptive backward Euler only after updating the branch and saved state.
            super.preSolve();
        }
        @Override protected void onSolved(double v,double i,double dt,State state){
            history=state;dirty=true;sample(sampler,v,i,dt);
        }
        @Override protected void onInvalid(){snapshot=null;sampler=new SignalSampler();}
    }
}
