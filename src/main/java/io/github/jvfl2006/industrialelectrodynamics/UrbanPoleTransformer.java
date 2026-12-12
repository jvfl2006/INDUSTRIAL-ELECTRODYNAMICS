package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.base.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.api.CircuitConstruction;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
/** Dedicated native passive distribution transformer. Wye-wye uses explicit neutrals.
 * Game-scale ratings; same MNA coupled winding model as the existing transformer. */
final class UrbanPoleTransformer {
 enum Rating{
 SINGLE("urban_pole_transformer_single",1,25000),THREE("urban_pole_transformer_three",3,75000);
 final String id;final int phases,va;
 Rating(String id,int phases,int va){this.id=id;this.phases=phases;this.va=va;}
 int ports(){return phases==1?4:8;}
  double primaryV(){return phases==1?13800:13800/Math.sqrt(3);}
  double secondaryV(){return phases==1?220:380/Math.sqrt(3);}
  double primaryA(){return va/(phases*primaryV());}
  double secondaryA(){return va/(phases*secondaryV());}
 TransformerDesign design(){return new TransformerDesign(1380,phases==1?22:38,.075,1.4,.6,8e-5);}
 }
 record Settings(double primary,double secondary,int va,String connection,int tap,boolean overload){
  Settings{if(!Double.isFinite(primary)||primary<4000||primary>34500||!Double.isFinite(secondary)||secondary<110||secondary>1000||va<10000||va>300000||!List.of("Yy","Dy","Yd","Dd","1ph").contains(connection)||tap<-2||tap>2)throw new IllegalArgumentException("Invalid distribution transformer settings");}
  static Settings defaults(Rating r){return new Settings(13800,r.phases==1?220:380,r.va,r.phases==1?"1ph":"Yy",0,true);}
  static Settings read(Rating r,CompoundTag n){
   if(!n.contains("settings",10))return defaults(r);return parse(r,n.getCompound("settings"));
  }
  static Settings parse(Rating r,CompoundTag t){
   if(!t.contains("primaryV",99)||!t.contains("secondaryV",99)||!t.contains("ratedVA",3)||!t.contains("connection",8)||!t.contains("tap",3)||!t.contains("overload",1))throw new IllegalArgumentException("Incomplete transformer configuration");
   var s=new Settings(t.getDouble("primaryV"),t.getDouble("secondaryV"),t.getInt("ratedVA"),t.getString("connection"),t.getInt("tap"),t.getBoolean("overload"));
   if(r.phases==1?(!s.connection.equals("1ph")||s.va>150000):s.connection.equals("1ph"))throw new IllegalArgumentException("Invalid transformer family rating");
   return s;
  }
  void write(CompoundTag t){t.putDouble("primaryV",primary);t.putDouble("secondaryV",secondary);t.putInt("ratedVA",va);t.putString("connection",connection);t.putInt("tap",tap);t.putBoolean("overload",overload);}
  boolean delta(boolean p){return !connection.equals("1ph")&&Character.toUpperCase(connection.charAt(p?0:1))=='D';}
  double windingV(boolean p){return (p?primary:secondary)/(connection.equals("1ph")||delta(p)?1:Math.sqrt(3));}
  double windingA(boolean p,int phases){return va/(phases*windingV(p));}
  int[] ports(int i,int phases){return phases==1?new int[]{0,1,2,3}:new int[]{i,delta(true)?(i+1)%3:3,i+4,delta(false)?4+(i+1)%3:7};}
  TransformerDesign design(Rating r){
   double scale=Math.sqrt((double)va/r.va);
   int nominal=Math.max(100,Math.min(6000,(int)Math.round(1380*windingV(true)/r.primaryV())));
   int p=(int)Math.round(nominal*(1+tap*.025));
   int s=Math.max(1,(int)Math.round(nominal*windingV(false)/windingV(true)));
   return new TransformerDesign(p,s,.075*scale,1.4*Math.sqrt(scale),.6*Math.sqrt(scale),8e-5*scale);
  }
 }
 static final class BlockView extends IedHorizontalDeviceBlock implements IedEntityBlock<IedDeviceBlockEntity>{
 final Rating rating;
 BlockView(Properties p,Rating r){super(p);rating=r;}
 void initialize(){
  var terms=new IedTerminalBox[rating.ports()];int n=rating.phases==1?2:4;
  var shape=rating.phases==1?Shapes.or(Block.box(3,1,0,13,10,16),
   Block.box(1,1,2,15,10,14),
   Block.box(0,1,4,16,10,12),
   Block.box(2,0,2,14,1,14),
   Block.box(1,10,1,15,11,15),
   Block.box(5,1,-1,11,4,1),
   Block.box(3.3,11,3.3,4.7,15,4.7),
   Block.box(2.65,11.3,2.65,5.35,11.7,5.35),
   Block.box(2.65,12.3,2.65,5.35,12.7,5.35),
   Block.box(2.65,13.3,2.65,5.35,13.7,5.35),
   Block.box(2.65,14.3,2.65,5.35,14.7,5.35),
   Block.box(3.4,15,3.4,4.6,16,4.6),
   Block.box(11.3,11,3.3,12.7,15,4.7),
   Block.box(10.65,11.3,2.65,13.35,11.7,5.35),
   Block.box(10.65,12.3,2.65,13.35,12.7,5.35),
   Block.box(10.65,13.3,2.65,13.35,13.7,5.35),
   Block.box(10.65,14.3,2.65,13.35,14.7,5.35),
   Block.box(11.4,15,3.4,12.6,16,4.6),
   Block.box(3.3,11,11.3,4.7,13,12.7),
   Block.box(3.05,11.3,11.05,4.95,11.7,12.95),
   Block.box(3.05,12.3,11.05,4.95,12.7,12.95),
   Block.box(3.4,13,11.4,4.6,14,12.6),
   Block.box(11.3,11,11.3,12.7,13,12.7),
   Block.box(11.05,11.3,11.05,12.95,11.7,12.95),
   Block.box(11.05,12.3,11.05,12.95,12.7,12.95),
   Block.box(11.4,13,11.4,12.6,14,12.6)):Shapes.or(Block.box(-4,1,1,20,9,15),
   Block.box(-5,0,0,21,1,16),
   Block.box(-5,9,0,21,10,16),
   Block.box(-6,2,2,-4,8,2.75),
   Block.box(20,2,2,22,8,2.75),
   Block.box(-6,2,4,-4,8,4.75),
   Block.box(20,2,4,22,8,4.75),
   Block.box(-6,2,6,-4,8,6.75),
   Block.box(20,2,6,22,8,6.75),
   Block.box(-6,2,8,-4,8,8.75),
   Block.box(20,2,8,22,8,8.75),
   Block.box(-6,2,10,-4,8,10.75),
   Block.box(20,2,10,22,8,10.75),
   Block.box(-6,2,12,-4,8,12.75),
   Block.box(20,2,12,22,8,12.75),
   Block.box(-6,2,14,-4,8,14.75),
   Block.box(20,2,14,22,8,14.75),
   Block.box(3,3,0,13,7,1),
   Block.box(-3,1,-1,0,4,1),
   Block.box(16,1,-1,19,4,1),
   Block.box(1.3,10,3.3,2.7,15,4.7),
   Block.box(0.65,10.3,2.65,3.35,10.7,5.35),
   Block.box(0.65,11.3,2.65,3.35,11.7,5.35),
   Block.box(0.65,12.3,2.65,3.35,12.7,5.35),
   Block.box(0.65,13.3,2.65,3.35,13.7,5.35),
   Block.box(0.65,14.3,2.65,3.35,14.7,5.35),
   Block.box(1.4,15,3.4,2.6,16,4.6),
   Block.box(5.3,10,3.3,6.7,15,4.7),
   Block.box(4.65,10.3,2.65,7.35,10.7,5.35),
   Block.box(4.65,11.3,2.65,7.35,11.7,5.35),
   Block.box(4.65,12.3,2.65,7.35,12.7,5.35),
   Block.box(4.65,13.3,2.65,7.35,13.7,5.35),
   Block.box(4.65,14.3,2.65,7.35,14.7,5.35),
   Block.box(5.4,15,3.4,6.6,16,4.6),
   Block.box(9.3,10,3.3,10.7,15,4.7),
   Block.box(8.65,10.3,2.65,11.35,10.7,5.35),
   Block.box(8.65,11.3,2.65,11.35,11.7,5.35),
   Block.box(8.65,12.3,2.65,11.35,12.7,5.35),
   Block.box(8.65,13.3,2.65,11.35,13.7,5.35),
   Block.box(8.65,14.3,2.65,11.35,14.7,5.35),
   Block.box(9.4,15,3.4,10.6,16,4.6),
   Block.box(13.3,10,3.3,14.7,15,4.7),
   Block.box(12.65,10.3,2.65,15.35,10.7,5.35),
   Block.box(12.65,11.3,2.65,15.35,11.7,5.35),
   Block.box(12.65,12.3,2.65,15.35,12.7,5.35),
   Block.box(12.65,13.3,2.65,15.35,13.7,5.35),
   Block.box(12.65,14.3,2.65,15.35,14.7,5.35),
   Block.box(13.4,15,3.4,14.6,16,4.6),
   Block.box(1.3,10,11.3,2.7,13,12.7),
   Block.box(1.05,10.3,11.05,2.95,10.7,12.95),
   Block.box(1.05,11.3,11.05,2.95,11.7,12.95),
   Block.box(1.05,12.3,11.05,2.95,12.7,12.95),
   Block.box(1.4,13,11.4,2.6,14,12.6),
   Block.box(5.3,10,11.3,6.7,13,12.7),
   Block.box(5.05,10.3,11.05,6.95,10.7,12.95),
   Block.box(5.05,11.3,11.05,6.95,11.7,12.95),
   Block.box(5.05,12.3,11.05,6.95,12.7,12.95),
   Block.box(5.4,13,11.4,6.6,14,12.6),
   Block.box(9.3,10,11.3,10.7,13,12.7),
   Block.box(9.05,10.3,11.05,10.95,10.7,12.95),
   Block.box(9.05,11.3,11.05,10.95,11.7,12.95),
   Block.box(9.05,12.3,11.05,10.95,12.7,12.95),
   Block.box(9.4,13,11.4,10.6,14,12.6),
   Block.box(13.3,10,11.3,14.7,13,12.7),
   Block.box(13.05,10.3,11.05,14.95,10.7,12.95),
   Block.box(13.05,11.3,11.05,14.95,11.7,12.95),
   Block.box(13.05,12.3,11.05,14.95,12.7,12.95),
   Block.box(13.4,13,11.4,14.6,14,12.6));
  for(int side=0;side<2;side++)for(int i=0;i<n;i++){
   int x=n==2?4+i*8:2+i*4,z=side==0?4:12;
   String label=rating.phases==1?(side==0?"P":"S")+(i+1):(side==0?"P":"S")+(i==3?"N":String.valueOf((char)('A'+i)));
   int hi=side==0?16:14;double r=side==0?1.35:.95;int top=rating.phases==1?11:10;
   terms[side*n+i]=new IedTerminalBox(Component.literal(label),x-r,top,z-r,x+r,hi,z+r).withOrigin(x,hi-.5,z).withColor(side==0?0xb87343:0x79b8e0);
  }
  setTerminalCollection(horizontalNorthTerminals(this,terms,shape));
 }
 @Override public Class<IedDeviceBlockEntity> getBlockEntityClass(){return IedDeviceBlockEntity.class;}
 @Override public BlockEntityType<? extends IedDeviceBlockEntity> getBlockEntityType(){return LabRegistry.URBAN_TRANSFORMER_ENTITY.get();}
 @Override public InteractionResult use(BlockState state,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
  if(!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
  if(!l.isClientSide&&player instanceof ServerPlayer sp)LabNetwork.open(sp,p);
  return InteractionResult.sidedSuccess(l.isClientSide);
 }
 }
 static final class EntityView extends IedDeviceBlockEntity{
 private UUID token;private CompoundTag seed=new CompoundTag();
 EntityView(BlockPos p,BlockState s){super(LabRegistry.URBAN_TRANSFORMER_ENTITY.get(),p,s);}
 Rating rating(){return ((BlockView)getBlockState().getBlock()).rating;}
 @Override public void addBehaviours(List<IedEntityBehaviour> b){}
 @Override String nativeDeviceType(){return "urban_transformer:"+rating().name();}
 @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
 @Override void writeNativeInitialState(CompoundTag t){t.put("IEDUrbanTransformer",seed.copy());}
 @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");seed=t.getCompound("IEDUrbanTransformer").copy();}
 @Override protected void write(CompoundTag t,boolean client){super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(t,"IEDUrbanTransformer"))writeNativeInitialState(t);}
 }
 static final class Model extends EmbeddedPersistentGridDevice.Built{
 final Rating rating;final Settings settings;final TransformerDesign design;final EmbeddedTransformerCircuitModel[] windings;
 boolean tripped;double oilC=20,stress,lossJ;double thermalSeconds,stepPrimaryLoss;
 private static final double OIL_CAPACITY=120000,THERMAL_RISE=55;
 private static double valid(double v,double min,double max){if(!Double.isFinite(v)||v<min||v>max)throw new IllegalArgumentException("invalid pole transformer state");return v;}
 Model(Rating r,CompoundTag state){super(state);rating=r;windings=new EmbeddedTransformerCircuitModel[r.phases];var n=saved.getCompound("IEDUrbanTransformer");settings=Settings.read(r,n);design=settings.design(r);
  tripped=n.getBoolean("tripped");oilC=n.contains("oilC",99)?valid(n.getDouble("oilC"),20,1e6):20;stress=valid(n.getDouble("stress"),0,1e12);lossJ=valid(n.getDouble("lossJ"),0,1e18);
  for(int i=0;i<windings.length;i++){windings[i]=new EmbeddedTransformerCircuitModel();windings[i].read(n.getCompound("phase"+i));}}
 @Override void build(EmbeddedCircuitAccess b){
  b.setTerminalCount(rating.ports());
  for(int i=0;i<windings.length;i++){
   int[] ports=settings.ports(i,rating.phases);
   var primary=b.addInternalNode();var secondary=b.addInternalNode();
   b.addWire(new ProtectionPort(b.terminalNode(ports[0]),primary,b.terminalNode(ports[1]),true,i));
   b.addWire(new ProtectionPort(b.terminalNode(ports[2]),secondary,b.terminalNode(ports[3]),false,i));
   windings[i].build(new CircuitConstruction<IElectricNode,AbstractElectricWire,INode>(){
    public void setTerminalCount(int n){if(n!=4)throw new IllegalArgumentException("winding terminal count");}
    public IElectricNode terminalNode(int j){return j==0?primary:j==2?secondary:b.terminalNode(ports[j]);}
    public IElectricNode addInternalNode(){return b.addInternalNode();}
    public void addWire(AbstractElectricWire w){b.addWire(w);}
    public void addComponent(INode n){b.addComponent(n);}
    public void connect(double r,IElectricNode a,IElectricNode z){b.connect(r,a,z);}
    public void couple(double r,double loss,IElectricNode p1,IElectricNode p2,IElectricNode s1,IElectricNode s2){b.couple(r,loss,p1,p2,s1,s2);}
   },design,true);
  }
 }
 final class ProtectionPort extends EmbeddedMonitoredResistance implements IOuterHook{
  final IElectricNode terminal,neutral;final boolean primary;final int phase;boolean closed;
  ProtectionPort(IElectricNode a,IElectricNode b,IElectricNode neutral,boolean primary,int phase){super(GridProtection.OPEN_R,a,b);this.terminal=a;this.neutral=neutral;this.primary=primary;this.phase=phase;}
  @Override public void preSolve(){closed=!tripped;setResistance(closed?.0005:GridProtection.OPEN_R);}
  @Override public void postUpperSolve(){if(getNetwork()==null||!isConverged()||!closed)return;double dt=getNetwork().getDeltaTime(),amps=Math.abs(current()),volts=Math.abs(terminal.getVoltage()-neutral.getVoltage());if(!Double.isFinite(dt)||dt<=0||!Double.isFinite(amps)||!Double.isFinite(volts))return;
   double nominalA=settings.windingA(primary,rating.phases),nominalV=settings.windingV(primary);
   if(amps>nominalA*9||volts>nominalV*Math.sqrt(2)*1.8)tripped=true;
   double loss=amps*amps*((primary?design.primaryR():design.secondaryR())+.0005)*dt;
   if(Double.isFinite(loss)){lossJ=Math.min(1e18,lossJ+loss);oilC=Math.min(1e6,oilC+loss/oilCapacity());}
   if(!primary){stress=Math.max(0,stress+(Math.pow(amps/nominalA,2)-1)*dt/rating.phases);if(settings.overload&&stress>8)tripped=true;if(phase==rating.phases-1){cool(dt);thermalSeconds+=dt;}}
   if(oilC>=120)tripped=true;
  }
 }
 private double oilCapacity(){return OIL_CAPACITY*Math.sqrt((double)settings.va/rating.va);}
 double storedEnergy(){double e=0;for(var w:windings){var n=w.state();e+=.5*(design.primaryLeakage()*Math.pow(n.getDouble("pI"),2)+design.secondaryLeakage()*Math.pow(n.getDouble("sI"),2)+design.magnetizing()*Math.pow(n.getDouble("mI"),2));}return e;}
 CompoundTag reconfigured(CompoundTag command){if(!command.getBoolean("configure"))throw new IllegalArgumentException("Unknown transformer command");var next=Settings.parse(rating,command);double e=storedEnergy();if(!Double.isFinite(e)||e>1e-4)throw new IllegalArgumentException("Discharge transformer before configuration");var root=snapshot();var n=root.getCompound("IEDUrbanTransformer");var config=new CompoundTag();next.write(config);n.put("settings",config);n.putDouble("lossJ",Math.min(1e18,lossJ+e));for(int i=0;i<windings.length;i++)n.remove("phase"+i);return root;}
 private void cool(double dt){oilC=20+(oilC-20)*Math.exp(-dt*settings.va*.015/(THERMAL_RISE*oilCapacity()));}
 @Override void endTick(long tick){cool(Math.max(0,.05-thermalSeconds));thermalSeconds=0;}
 @Override void configurePanel(CompoundTag t){if(!t.getBoolean("reset"))throw new IllegalArgumentException("Reset only");if(oilC>80)throw new IllegalArgumentException("Transformer oil too hot");tripped=false;stress=0;}
 @Override CompoundTag apiPanel(){
  var t=new CompoundTag();t.putString("kind","urban_transformer");t.putString("rating",rating.id);t.putInt("phases",rating.phases);settings.write(t);t.putDouble("ratio",design.ratio());t.putDouble("energy",storedEnergy());
  double p=0,s=0,va=0;boolean measured=false;
  for(int i=0;i<windings.length;i++){
   var w=windings[i];var a=DeviceObservationMapper.transformerValues(design,false,w.magEnergy,w.primaryReading,w.secondaryReading);
   t.put("phase"+i,a);p+=a.getDouble("pp");s+=a.getDouble("sp");va+=a.getDouble("ss");measured|=a.getBoolean("pmeasured")&&a.getBoolean("smeasured");
  }
  t.putDouble("inputW",p);t.putDouble("outputW",s);t.putDouble("outputVA",va);t.putBoolean("measured",measured&&!tripped);t.putBoolean("tripped",tripped);t.putDouble("oilC",oilC);t.putDouble("lossJ",lossJ);return t;
 }
 @Override CompoundTag snapshot(){var n=new CompoundTag();var config=new CompoundTag();settings.write(config);n.put("settings",config);n.putBoolean("tripped",tripped);n.putDouble("oilC",oilC);n.putDouble("stress",stress);n.putDouble("lossJ",lossJ);for(int i=0;i<windings.length;i++)n.put("phase"+i,windings[i].state());saved.put("IEDUrbanTransformer",n);return saved.copy();}
 }
}
