package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import java.util.Objects;
/** World adapter: RF remains a finite, averaged energy envelope, not a
 * fictitious low-frequency MNA voltage source. */
final class TeslaEntity extends IedElectricBlockEntity {
 private TeslaController controller;
 private TeslaInputWire input;
 private TeslaInputModel inputModel;
 private java.util.UUID gridToken;
 private TeslaStructure.Layout layout;
 private TeslaDesign design;
 private int primaryTurns=50,secondaryTurns=200,ticks;
 private double trim=1,power=.25;
 private boolean requested,ready;
 private String diagnosis="BUILD STRUCTURE";
 private DischargeTargetResolver.Target target;
 private final RFDischarge discharge=new RFDischarge();
 private record TargetKey(DischargeTargetResolver.Kind kind,BlockPos block,int terminal,int entity){}
 private static TargetKey key(DischargeTargetResolver.Target t){return t==null?null:new TargetKey(t.kind(),t.entityId()>=0?null:t.block(),t.terminal(),t.entityId());}
 private Vec3 freeEnd;private double emittedSum,emittedW;private int emittedTicks;private String arcMode="IDLE";
 private double lastDischarge;
 TeslaEntity(BlockPos p,BlockState s){super(LabRegistry.TESLA_ENTITY.get(),p,s);}
 private static TeslaController.Config defaultConfig(){return TeslaGridModel.defaults();}
 private TeslaInputModel inputModel(){if(inputModel==null)inputModel=new TeslaInputModel(control());return inputModel;}
 java.util.UUID persistentGridToken(){if(gridToken==null)gridToken=java.util.UUID.randomUUID();return gridToken;}
    @Override String nativeDeviceType(){return "tesla";}
    @Override java.util.UUID nativeDeviceToken(){return persistentGridToken();}
    @Override void writeNativeInitialState(CompoundTag t){writeTeslaState(t);}
    @Override PersistentGridFootprint nativeDynamicFootprint(){
            var layout=persistentLayout();if(layout==null)return null;var cells=new java.util.ArrayList<PersistentGridFootprint.Cell>();
            cells.add(PersistentGridFootprint.Cell.expected(getBlockPos(),getBlockState().getBlock(),getBlockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING),-1,-1));
            cells.add(PersistentGridFootprint.Cell.expected(layout.center(),LabRegistry.TESLA_MODULES.get(TeslaModuleBlock.Role.BASE).get(),null,-1,-1));
            for(var pos:layout.primary())cells.add(PersistentGridFootprint.Cell.expected(pos,LabRegistry.TESLA_MODULES.get(TeslaModuleBlock.Role.PRIMARY).get(),null,-1,-1));
            for(int i=1;i<=layout.secondary();i++)cells.add(PersistentGridFootprint.Cell.expected(layout.center().above(i),LabRegistry.TESLA_MODULES.get(TeslaModuleBlock.Role.SECONDARY).get(),null,-1,-1));
            cells.add(PersistentGridFootprint.Cell.expected(layout.top(),LabRegistry.TESLA_MODULES.get(TeslaModuleBlock.Role.TOP).get(),null,-1,-1));
            return new PersistentGridFootprint(cells);
    }

 TeslaStructure.Layout persistentLayout(){return ready&&design!=null?layout:null;}
 private TeslaController control(){if(controller==null)controller=new TeslaController(defaultConfig());return controller;}
 @Override public void buildCircuit(CircuitBuilder nativeBuilder){
        var b=new PowerGridCircuitAccess(nativeBuilder);
  b.setTerminalCount(2);input=new TeslaInputWire(b.terminalNode(0),b.terminalNode(1),inputModel());b.addWire(input);
 }
 @Override public boolean isNoisy(){return false;}
 private boolean validTurns(TeslaStructure.Layout l,int p,int s,double t){try{new TeslaDesign(l.radius(),l.secondary(),p,s,t);return true;}catch(IllegalArgumentException e){return false;}}
 void configure(CompoundTag t){
  if(level instanceof ServerLevel server&&NativeAuthorityRuntime.configureFamily(server,this,t))return;
  var c=control();
  if(t.getBoolean("reset")){requested=false;c.enable(false);if(!c.reset())throw new IllegalArgumentException("TESLA: cool down before resetting");setChanged();return;}
  double p=t.getDouble("p"),s=t.getDouble("s"),tr=t.getDouble("trim"),pw=t.getDouble("power");
  if(!Double.isFinite(p)||!Double.isFinite(s)||p!=(int)p||s!=(int)s||p<10||s<10||p>800||s>800||!Double.isFinite(tr)||tr<.5||tr>1.5||!Double.isFinite(pw)||pw<.05||pw>1)throw new IllegalArgumentException("TESLA: turns 10-800, trim 0.5-1.5, power 5-100%");
  boolean changed=primaryTurns!=(int)p||secondaryTurns!=(int)s||trim!=tr||power!=pw;
  if(changed&&(requested||c.enabled()||c.snapshot().storedJ()>1e-3))throw new IllegalArgumentException("Switch off and discharge before changing winding or power settings");
  if(layout!=null&&!validTurns(layout,(int)p,(int)s,tr))throw new IllegalArgumentException("Winding capacity exceeded; add secondary sections or reduce turns");
  if(changed){primaryTurns=(int)p;secondaryTurns=(int)s;trim=tr;power=pw;design=null;ready=false;}
  requested=t.getBoolean("enabled")&&c.fault()==TeslaController.Fault.NONE;
  if(!requested)c.enable(false);setChanged();
 }
 @Override public void remove(){if(level instanceof ServerLevel l&&layout!=null){var owner=TeslaStructure.owner(l,layout.center());if(owner==null||owner.equals(worldPosition))TeslaStructure.clearVisuals(l,layout);}super.remove();}
 @Override public void paused(){requested=false;control().enable(false);if(input!=null)input.demandW(0);inputModel().rejectPending();}
 @Override public void electricalTick(){
  if(!(level instanceof ServerLevel l))return;
  var c=control();ticks++;
  if(input==null||!input.takeSampled())c.sample(0,0,.05,0);
  // Disable before emitting any pending discharge if a part was removed.
  if(layout!=null&&!TeslaStructure.valid(l,layout)){
   TeslaStructure.clearVisuals(l,layout);layout=null;design=null;ready=false;requested=false;target=null;c.enable(false);if(input!=null)input.demandW(0);diagnosis="STRUCTURE BROKEN";setChanged();
  }
  if(input!=null){double j=input.drainDischargeJ();lastDischarge=0;
   boolean hadTarget=target!=null;if(layout!=null&&target!=null)target=LegacyDischargeTargetResolver.refresh(l,origin(layout.top()),target);
   if(j>0){Vec3 end=layout==null?null:target!=null&&validTarget(l,layout.top(),target)?target.point():!hadTarget&&target==null&&freeEnd!=null&&clear(l,origin(layout.top()),freeEnd,null)?freeEnd:null;
    if(end!=null){if(discharge.mode()==RFDischarge.Mode.CORONA)ArcEffects.corona(l,end,j,ticks);else {double retained=HighVoltageWorld.absorb(l,target,j);ArcEffects.emit(l,worldPosition,origin(layout.top()),end,j-retained,ticks,true,target!=null&&target.kind()==DischargeTargetResolver.Kind.ENTITY?target.entityId():-1,true);}lastDischarge=j;}else c.rejectDischarge(j);}
  }
  discharge.observe(lastDischarge,.05);
  emittedSum+=lastDischarge;if(++emittedTicks>=20){emittedW=emittedSum;emittedSum=0;emittedTicks=0;}
  if(ticks%10==1){
   var scan=TeslaStructure.scan(l,worldPosition,getBlockState().getValue(HorizontalElectricBlock.HORIZONTAL_FACING));
   if(!Objects.equals(layout,scan.layout())){if(layout!=null){var owner=TeslaStructure.owner(l,layout.center());if(owner==null||owner.equals(worldPosition))TeslaStructure.clearVisuals(l,layout);}layout=scan.layout();design=null;ready=false;requested=false;c.enable(false);target=null;setChanged();}
   diagnosis=scan.reason();
  }
  if(layout!=null&&design==null){
   if(!validTurns(layout,primaryTurns,secondaryTurns,trim)){diagnosis="WINDING CAPACITY EXCEEDED";}
   else {
    var next=new TeslaDesign(layout.radius(),layout.secondary(),primaryTurns,secondaryTurns,trim);
    if(c.config().equals(next.config(power))||c.reconfigure(next.config(power))){design=next;ready=true;TeslaStructure.syncVisuals(l,layout,design);}
    else diagnosis="DISCHARGING BEFORE RECONFIGURATION";
   }
  }
  if(ready&&design!=null&&ticks%10==1)TeslaStructure.syncVisuals(l,layout,design);
  if(!ready||c.fault()!=TeslaController.Fault.NONE){c.enable(false);if(c.fault()!=TeslaController.Fault.NONE)requested=false;}
  else c.enable(requested);
  if(input!=null){
   if(!ready||!requested||!c.enabled()){target=null;freeEnd=null;arcMode="IDLE";discharge.select(RFDischarge.Mode.IDLE,null);input.demandW(0);}
   else {
    var state=c.snapshot();double field=RFDischarge.field(state.storedJ());Vec3 a=origin(layout.top());boolean wet=l.isRainingAt(layout.top().above());
    // Existing channel gets hysteresis only if the same path remains valid.
    if(target!=null&&(!validTarget(l,layout.top(),target)||!discharge.canHold(field,a.distanceTo(target.point()),wet,key(target))))target=null;
    if(target!=null&&target.kind()==DischargeTargetResolver.Kind.METAL&&ticks%5==1){var t=target;target=new DischargeTargetResolver.Target(t.block(),t.terminal(),t.point(),t.kind(),new ConductiveStructure.Search(l).classify(t.block()),t.entityId());}
    if(ticks%5==1){
     var candidate=LegacyDischargeTargetResolver.find(l,layout.top(),a,RFDischarge.reach(field,wet),t->discharge.canStart(field,a.distanceTo(t.point()),wet));
     if(candidate!=null&&discharge.canStart(field,a.distanceTo(candidate.point()),wet)){
      double score=DischargeRanking.score(a.distanceTo(candidate.point()),DischargeTargetResolver.coupling(l,candidate),DischargeTargetResolver.returnQuality(candidate));
      double old=target==null?Double.POSITIVE_INFINITY:DischargeRanking.score(a.distanceTo(target.point()),DischargeTargetResolver.coupling(l,target),DischargeTargetResolver.returnQuality(target));
      if(target==null||score<old*.7)target=candidate;
     }
    }
    if(target!=null){
     freeEnd=null;arcMode=target.kind().name();discharge.select(RFDischarge.Mode.ARC,key(target));
     double coupling=DischargeTargetResolver.coupling(l,target)*DischargeTargetResolver.returnQuality(target);
     input.demandW(discharge.demandW(c.config().inputLimitW(),field,a.distanceTo(target.point()),wet,coupling));
    }else{
     var mode=RFDischarge.freeMode(field);double length=RFDischarge.freeLength(field,mode);
     // Refresh free path on mode change or bounded cadence; never spend without a valid endpoint.
     if(length<=0)freeEnd=null;
     else if(freeEnd==null||mode!=discharge.mode()||ticks%4==1||!clear(l,a,freeEnd,null))freeEnd=freeStreamer(l,layout.top(),length);
     if(freeEnd==null&&length>0){arcMode="NO CLEAR PATH";discharge.select(RFDischarge.Mode.CHARGING,null);input.demandW(0);}
     else{discharge.select(mode,null);arcMode=mode.name();input.demandW(discharge.demandW(c.config().inputLimitW(),field,length,wet,1));}
    }
    if(ticks%4==1)LabNetwork.hum(l,worldPosition,a,(float)state.amplitude());
   }
  }
  if(ticks%20==0)setChanged();PersistentGridRuntime.checkpointLoaded(this);
 }
 private static Vec3 origin(BlockPos top){return Vec3.atCenterOf(top).add(0,.51,0);}
 private static boolean clear(ServerLevel l,Vec3 a,Vec3 b,BlockPos allowed){return DischargeTargetResolver.clear(l,a,b,allowed);}
 private static boolean validTarget(ServerLevel l,BlockPos top,DischargeTargetResolver.Target t){return LegacyDischargeTargetResolver.valid(l,origin(top),t);}
 private static Vec3 freeStreamer(ServerLevel l,BlockPos top,double length){
  Vec3 a=origin(top);double phase=l.getGameTime()*.47+top.asLong()%29;
  for(int j=0;j<4;j++){double angle=phase+j*Math.PI*.5;Vec3 b=a.add(Math.cos(angle)*length,length*.24,Math.sin(angle)*length);
   if(clear(l,a,b,null))return b;
  }return null;
 }
 @Override protected void read(CompoundTag t,boolean client){
  super.read(t,client);if(client)return;if(t.hasUUID("IEDGridToken"))gridToken=t.getUUID("IEDGridToken");readTeslaState(t);
 }
 void readTeslaState(CompoundTag t){
  if(!t.contains("IEDTesla"))return;var n=t.getCompound("IEDTesla");requested=false;ready=false;layout=null;design=null;
  int p=n.getInt("p"),s=n.getInt("s");double tr=n.getDouble("trim"),pw=n.getDouble("power");
  if(p>=10&&p<=800)primaryTurns=p;if(s>=10&&s<=800)secondaryTurns=s;if(Double.isFinite(tr)&&tr>=.5&&tr<=1.5)trim=tr;if(Double.isFinite(pw)&&pw>=.05&&pw<=1)power=pw;
  TeslaGridModel.restore(control(),inputModel(),n);inputModel().rejectPending();
 }
 @Override protected void write(CompoundTag t,boolean client){
  super.write(t,client);if(!client)t.putUUID("IEDGridToken",persistentGridToken());if(!writeNativeProjection(t,"IEDTesla"))writeTeslaState(t);
 }
 void writeTeslaState(CompoundTag t){
  var c=control();var n=new CompoundTag();n.putInt("p",primaryTurns);n.putInt("s",secondaryTurns);n.putDouble("trim",trim);n.putDouble("power",power);
  if(design!=null){n.putInt("radius",design.radius());n.putInt("sections",design.secondarySections());}
  n.putBoolean("formed",ready&&design!=null);n.putBoolean("enabled",requested&&c.enabled());
  TeslaGridModel.writeElectrical(n,c,inputModel());t.put("IEDTesla",n);
 }
 /** Existing RF envelope only; no terrain scan, discharge or controller creation. */
 CompoundTag apiPanel(){
  var c=controller;if(c==null)return null;var s=c.snapshot();var n=new CompoundTag();
  n.putString("kind","tesla");n.putBoolean("formed",ready);n.putBoolean("enabled",requested);
  n.putString("diagnosis",diagnosis);n.putString("fault",s.fault().name());
  n.putInt("p",primaryTurns);n.putInt("s",secondaryTurns);n.putDouble("stored",s.storedJ());
  n.putDouble("heat",s.heatJ());n.putDouble("input",s.inputW());n.putDouble("loss",s.lossJ());
  n.putDouble("emittedW",emittedW);n.putDouble("discharge",lastDischarge);n.putString("arcMode",arcMode);
  return n;
 }
 CompoundTag panelData(){
  var c=control();var s=c.snapshot();var n=new CompoundTag();n.putString("kind","tesla");n.putString("diagnosis",diagnosis);n.putBoolean("formed",ready);n.putBoolean("enabled",requested);n.putString("fault",s.fault().name());n.putInt("p",primaryTurns);n.putInt("s",secondaryTurns);n.putDouble("trim",trim);n.putDouble("power",power);n.putDouble("stored",s.storedJ());n.putDouble("heat",s.heatJ());n.putDouble("input",s.inputW());n.putDouble("loss",s.lossJ());n.putDouble("discharge",lastDischarge);n.putDouble("amplitude",s.amplitude());n.putDouble("heatLimit",c.config().heatLimitJ());n.putDouble("internalAvg",c.internalW());n.putDouble("externalAvg",c.externalW());n.putDouble("commandW",c.commandW());n.putString("arcMode",arcMode);n.putDouble("field",RFDischarge.field(s.storedJ()));n.putDouble("reach",RFDischarge.reach(RFDischarge.field(s.storedJ()),level instanceof ServerLevel l&&layout!=null&&l.isRainingAt(layout.top().above())));n.putDouble("ion",discharge.ionization());n.putString("channelMode",discharge.mode().name());n.putDouble("distance",target==null||layout==null?0:origin(layout.top()).distanceTo(target.point()));n.putDouble("emittedW",emittedW);n.putString("targetReturn",target==null?"--":target.returnPath().name());
  var m=c.reading();if(m!=null){n.putBoolean("meter",true);n.putDouble("inputAvg",m.inputW());n.putDouble("arcAvg",m.arcW());n.putDouble("lossAvg",m.lossW());n.putDouble("reserveAvg",m.reserveW());n.putDouble("residual",m.residualW());}
  if(layout!=null){n.putInt("radius",layout.radius());n.putInt("sections",layout.secondary());}
  if(design!=null){n.putDouble("rating",design.ratingW());n.putDouble("capacity",design.capacityJ());n.putDouble("ratio",design.ratio());n.putDouble("tuning",design.tuning());}
  return n;
 }
}
