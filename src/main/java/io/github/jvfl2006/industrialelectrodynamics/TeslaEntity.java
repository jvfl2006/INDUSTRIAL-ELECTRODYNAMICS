package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import java.util.Objects;
/** World adapter: RF remains a finite, averaged energy envelope, not a
 * fictitious low-frequency MNA voltage source. */
final class TeslaEntity extends ElectricBlockEntity {
 private TeslaController controller;
 private TeslaInputWire input;
 private TeslaStructure.Layout layout;
 private TeslaDesign design;
 private int primaryTurns=50,secondaryTurns=200,ticks;
 private double trim=1,power=.25;
 private boolean requested,ready;
 private String diagnosis="BUILD STRUCTURE";
 private record Target(BlockPos block,int terminal,Vec3 point){}
 private Target target;
 private Vec3 freeEnd;private double emittedSum,emittedW;private int emittedTicks;private String arcMode="IDLE";
 private double lastDischarge;
 TeslaEntity(BlockPos p,BlockState s){super(LabRegistry.TESLA_ENTITY.get(),p,s);}
 private static TeslaController.Config defaultConfig(){return new TeslaDesign(1,1,50,200,1).config(.25);}
 private TeslaController control(){if(controller==null)controller=new TeslaController(defaultConfig());return controller;}
 @Override public void buildCircuit(CircuitBuilder b){
  b.setTerminalCount(2);input=new TeslaInputWire(b.terminalNode(0),b.terminalNode(1),control());b.add(input);
 }
 @Override public boolean isNoisy(){return false;}
 private boolean validTurns(TeslaStructure.Layout l,int p,int s,double t){try{new TeslaDesign(l.radius(),l.secondary(),p,s,t);return true;}catch(IllegalArgumentException e){return false;}}
 void configure(CompoundTag t){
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
 @Override public void paused(){requested=false;control().enable(false);if(input!=null)input.demandW(0);}
 @Override public void electricalTick(){
  if(!(level instanceof ServerLevel l))return;
  var c=control();ticks++;
  if(input==null||!input.takeSampled())c.sample(0,0,.05,0);
  // Disable before emitting any pending discharge if a part was removed.
  if(layout!=null&&!TeslaStructure.valid(l,layout)){
   TeslaStructure.clearVisuals(l,layout);layout=null;design=null;ready=false;requested=false;target=null;c.enable(false);if(input!=null)input.demandW(0);diagnosis="STRUCTURE BROKEN";setChanged();
  }
  if(input!=null){double j=input.drainDischargeJ();lastDischarge=0;
   if(j>0){Vec3 end=layout==null?null:target!=null&&validTarget(l,layout.top(),target)?target.point():target==null&&freeEnd!=null&&clear(l,origin(layout.top()),freeEnd,null)?freeEnd:null;
    if(end!=null){ArcEffects.emit(l,worldPosition,origin(layout.top()),end,j,ticks,true);lastDischarge=j;}else c.rejectDischarge(j);}
  }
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
   if(!ready||!requested||!c.enabled()){target=null;freeEnd=null;arcMode="IDLE";input.demandW(0);}
   else {
    double amplitude=c.snapshot().amplitude();if(ticks%5==1||target!=null&&!validTarget(l,layout.top(),target))target=findTarget(l,layout.top(),amplitude);
    if(target!=null){freeEnd=null;arcMode="TARGET";input.demandW(design.ratingW()*power*.65);}
    else if(amplitude>.20){
      if(freeEnd==null||ticks%4==1||!clear(l,origin(layout.top()),freeEnd,null))freeEnd=freeStreamer(l,layout.top(),amplitude);
      arcMode=freeEnd==null?"NO CLEAR PATH":"FREE AIR";
      input.demandW(freeEnd==null?0:design.ratingW()*power*.035);
    }else{freeEnd=null;arcMode="CHARGING";input.demandW(0);}
    if(ticks%4==1)LabNetwork.hum(l,worldPosition,origin(layout.top()),(float)amplitude);
   }
  }
  if(ticks%20==0)setChanged();
 }
 private static Vec3 origin(BlockPos top){return Vec3.atCenterOf(top).add(0,.51,0);}
 private static boolean clear(ServerLevel l,Vec3 a,Vec3 b,BlockPos allowed){
  if(!l.hasChunkAt(BlockPos.containing(b)))return false;
  var hit=l.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,null));
  return hit.getType()==HitResult.Type.MISS||allowed!=null&&hit.getBlockPos().equals(allowed);
 }
 private static boolean eligible(GridEntity g){return g.gridKind().exposed()||g.gridKind()==GridKind.GROUND||g.gridKind()==GridKind.MESH;}
 private static boolean validTarget(ServerLevel l,BlockPos top,Target t){
  if(!l.hasChunkAt(t.block())||origin(top).distanceToSqr(t.point())>36||!(l.getBlockEntity(t.block()) instanceof GridEntity g)||!eligible(g)||t.terminal()>=g.gridKind().terminals)return false;
  Vec3 now=IElectric.getTerminalPos(l,t.block(),t.terminal());
  return now.distanceToSqr(t.point())<.001&&clear(l,origin(top),now,t.block());
 }
 private static Target findTarget(ServerLevel l,BlockPos top,double amplitude){
  if(amplitude<.15)return null;int range=Math.max(1,Math.min(6,(int)Math.ceil(6*amplitude)));double best=range*range;Target chosen=null;
  for(BlockPos p:BlockPos.betweenClosed(top.offset(-range,-range,-range),top.offset(range,range,range))){
   if(!l.hasChunkAt(p)||!(l.getBlockEntity(p) instanceof GridEntity g)||!eligible(g))continue;
   for(int j=0;j<g.gridKind().terminals;j++){
    Vec3 v=IElectric.getTerminalPos(l,p,j);double d=origin(top).distanceToSqr(v);if(d>best||!clear(l,origin(top),v,p))continue;best=d;chosen=new Target(p.immutable(),j,v);
   }
  }return chosen;
 }
 private static Vec3 freeStreamer(ServerLevel l,BlockPos top,double amplitude){
  Vec3 a=origin(top);double length=.22+1.3*amplitude;double phase=l.getGameTime()*.47+top.asLong()%29;
  for(int j=0;j<4;j++){double angle=phase+j*Math.PI*.5;Vec3 b=a.add(Math.cos(angle)*length,.15+length*.24,Math.sin(angle)*length);
   if(clear(l,a,b,null))return b;
  }return null;
 }
 @Override protected void read(CompoundTag t,boolean client){
  super.read(t,client);if(client||!t.contains("IEDTesla"))return;var n=t.getCompound("IEDTesla");requested=false;ready=false;layout=null;design=null;
  int p=n.getInt("p"),s=n.getInt("s");double tr=n.getDouble("trim"),pw=n.getDouble("power");
  if(p>=10&&p<=800)primaryTurns=p;if(s>=10&&s<=800)secondaryTurns=s;if(Double.isFinite(tr)&&tr>=.5&&tr<=1.5)trim=tr;if(Double.isFinite(pw)&&pw>=.05&&pw<=1)power=pw;
  var c=control();try{var d=new TeslaDesign(n.getInt("radius"),n.getInt("sections"),primaryTurns,secondaryTurns,trim);c.reconfigure(d.config(power));}catch(IllegalArgumentException ignored){}
  TeslaController.Fault fault;try{fault=TeslaController.Fault.valueOf(n.getString("fault"));}catch(IllegalArgumentException e){fault=TeslaController.Fault.NONE;}
  c.restore(n.getDouble("stored"),n.getDouble("heat"),n.getDouble("loss"),fault);
 }
 @Override protected void write(CompoundTag t,boolean client){
  super.write(t,client);var c=control();var s=c.snapshot();var n=new CompoundTag();n.putInt("p",primaryTurns);n.putInt("s",secondaryTurns);n.putDouble("trim",trim);n.putDouble("power",power);
  if(design!=null){n.putInt("radius",design.radius());n.putInt("sections",design.secondarySections());}
  n.putDouble("stored",s.storedJ());n.putDouble("heat",s.heatJ());n.putDouble("loss",s.lossJ());n.putString("fault",s.fault().name());t.put("IEDTesla",n);
 }
 CompoundTag panelData(){
  var c=control();var s=c.snapshot();var n=new CompoundTag();n.putString("kind","tesla");n.putString("diagnosis",diagnosis);n.putBoolean("formed",ready);n.putBoolean("enabled",requested);n.putString("fault",s.fault().name());n.putInt("p",primaryTurns);n.putInt("s",secondaryTurns);n.putDouble("trim",trim);n.putDouble("power",power);n.putDouble("stored",s.storedJ());n.putDouble("heat",s.heatJ());n.putDouble("input",s.inputW());n.putDouble("loss",s.lossJ());n.putDouble("discharge",lastDischarge);n.putDouble("amplitude",s.amplitude());n.putDouble("heatLimit",c.config().heatLimitJ());n.putString("arcMode",arcMode);n.putDouble("reach",Math.ceil(6*s.amplitude()));n.putDouble("distance",target==null||layout==null?0:origin(layout.top()).distanceTo(target.point()));n.putDouble("emittedW",emittedW);
  var m=c.reading();if(m!=null){n.putBoolean("meter",true);n.putDouble("inputAvg",m.inputW());n.putDouble("arcAvg",m.arcW());n.putDouble("lossAvg",m.lossW());n.putDouble("reserveAvg",m.reserveW());n.putDouble("residual",m.residualW());}
  if(layout!=null){n.putInt("radius",layout.radius());n.putInt("sections",layout.secondary());}
  if(design!=null){n.putDouble("rating",design.ratingW());n.putDouble("capacity",design.capacityJ());n.putDouble("ratio",design.ratio());n.putDouble("tuning",design.tuning());}
  return n;
 }
}
