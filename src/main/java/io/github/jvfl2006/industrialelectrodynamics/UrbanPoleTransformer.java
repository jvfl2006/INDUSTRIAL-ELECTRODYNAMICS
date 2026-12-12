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
 static final class BlockView extends IedHorizontalDeviceBlock implements IedEntityBlock<IedDeviceBlockEntity>{
 final Rating rating;
 BlockView(Properties p,Rating r){super(p);rating=r;}
 void initialize(){
  var terms=new IedTerminalBox[rating.ports()];int n=rating.phases==1?2:4;
  var shape=Shapes.or(Block.box(2,2,2,14,11,14),Block.box(1,1,0,15,2,15),Block.box(1,11,1,15,12,15),Block.box(.5,3,3,2,10.5,13),Block.box(14,3,3,15.5,10.5,13),Block.box(5,4,0,11,8,2));
  for(int side=0;side<2;side++)for(int i=0;i<n;i++){
   int x=n==2?4+i*8:2+i*4,z=side==0?4:12;
   String label=rating.phases==1?(side==0?"P":"S")+(i+1):(side==0?"P":"S")+(i==3?"N":String.valueOf((char)('A'+i)));
   terms[side*n+i]=new IedTerminalBox(Component.literal(label),x-1,12,z-1,x+1,16,z+1).withColor(side==0?0xb87343:0x79b8e0);
   shape=Shapes.or(shape,Block.box(x-1,12,z-1,x+1,16,z+1));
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
 final Rating rating;final EmbeddedTransformerCircuitModel[] windings;
 boolean tripped;double oilC=20,stress,lossJ;double thermalSeconds,stepPrimaryLoss;
 private static final double OIL_CAPACITY=120000,THERMAL_RISE=55;
 private static double valid(double v,double min,double max){if(!Double.isFinite(v)||v<min||v>max)throw new IllegalArgumentException("invalid pole transformer state");return v;}
 Model(Rating r,CompoundTag state){super(state);rating=r;windings=new EmbeddedTransformerCircuitModel[r.phases];var n=saved.getCompound("IEDUrbanTransformer");
  tripped=n.getBoolean("tripped");oilC=n.contains("oilC",99)?valid(n.getDouble("oilC"),20,1e6):20;stress=valid(n.getDouble("stress"),0,1e12);lossJ=valid(n.getDouble("lossJ"),0,1e18);
  for(int i=0;i<windings.length;i++){windings[i]=new EmbeddedTransformerCircuitModel();windings[i].read(n.getCompound("phase"+i));}}
 @Override void build(EmbeddedCircuitAccess b){
  b.setTerminalCount(rating.ports());
  for(int i=0;i<windings.length;i++){
   int[] ports=rating.phases==1?new int[]{0,1,2,3}:new int[]{i,3,i+4,7};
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
   },rating.design(),true);
  }
 }
 final class ProtectionPort extends EmbeddedMonitoredResistance implements IOuterHook{
  final IElectricNode terminal,neutral;final boolean primary;final int phase;boolean closed;
  ProtectionPort(IElectricNode a,IElectricNode b,IElectricNode neutral,boolean primary,int phase){super(GridProtection.OPEN_R,a,b);this.terminal=a;this.neutral=neutral;this.primary=primary;this.phase=phase;}
  @Override public void preSolve(){closed=!tripped;setResistance(closed?.0005:GridProtection.OPEN_R);}
  @Override public void postUpperSolve(){if(getNetwork()==null||!isConverged()||!closed)return;double dt=getNetwork().getDeltaTime(),amps=Math.abs(current()),volts=Math.abs(terminal.getVoltage()-neutral.getVoltage());if(!Double.isFinite(dt)||dt<=0||!Double.isFinite(amps)||!Double.isFinite(volts))return;
   double nominalA=primary?rating.primaryA():rating.secondaryA(),nominalV=primary?rating.primaryV():rating.secondaryV();
   if(amps>nominalA*9||volts>nominalV*Math.sqrt(2)*1.8)tripped=true;
   double loss=amps*amps*((primary?rating.design().primaryR():rating.design().secondaryR())+.0005)*dt;
   if(Double.isFinite(loss)){lossJ=Math.min(1e18,lossJ+loss);oilC=Math.min(1e6,oilC+loss/OIL_CAPACITY);}
   if(!primary){stress=Math.max(0,stress+(Math.pow(amps/nominalA,2)-1)*dt/rating.phases);if(stress>8)tripped=true;if(phase==rating.phases-1){cool(dt);thermalSeconds+=dt;}}
   if(oilC>=120)tripped=true;
  }
 }
 private void cool(double dt){oilC=20+(oilC-20)*Math.exp(-dt*rating.va*.015/(THERMAL_RISE*OIL_CAPACITY));}
 @Override void endTick(long tick){cool(Math.max(0,.05-thermalSeconds));thermalSeconds=0;}
 @Override void configurePanel(CompoundTag t){if(!t.getBoolean("reset"))throw new IllegalArgumentException("Reset only");if(oilC>80)throw new IllegalArgumentException("Transformer oil too hot");tripped=false;stress=0;}
 @Override CompoundTag apiPanel(){
  var t=new CompoundTag();t.putString("kind","urban_transformer");t.putString("rating",rating.id);t.putInt("phases",rating.phases);t.putInt("ratedVA",rating.va);t.putDouble("ratio",rating.design().ratio());
  double p=0,s=0,va=0;boolean measured=false;
  for(int i=0;i<windings.length;i++){
   var w=windings[i];var a=DeviceObservationMapper.transformerValues(rating.design(),false,w.magEnergy,w.primaryReading,w.secondaryReading);
   t.put("phase"+i,a);p+=a.getDouble("pp");s+=a.getDouble("sp");va+=a.getDouble("ss");measured|=a.getBoolean("pmeasured")&&a.getBoolean("smeasured");
  }
  t.putDouble("inputW",p);t.putDouble("outputW",s);t.putDouble("outputVA",va);t.putBoolean("measured",measured&&!tripped);t.putBoolean("tripped",tripped);t.putDouble("oilC",oilC);t.putDouble("lossJ",lossJ);return t;
 }
 @Override CompoundTag snapshot(){var n=new CompoundTag();n.putBoolean("tripped",tripped);n.putDouble("oilC",oilC);n.putDouble("stress",stress);n.putDouble("lossJ",lossJ);for(int i=0;i<windings.length;i++)n.put("phase"+i,windings[i].state());saved.put("IEDUrbanTransformer",n);return saved.copy();}
 }
}
