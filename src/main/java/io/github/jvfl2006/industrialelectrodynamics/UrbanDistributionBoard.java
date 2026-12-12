package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import io.github.jvfl2006.industrialelectrodynamics.base.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
/** Four actual MNA branch circuits. Explicitly commissioned hidden cable edges,
 * not energy broadcast, not a duplicate load or additional power source. */
final class UrbanDistributionBoard {
 static final String TYPE="urban_board";
 static final int CIRCUITS=4,PORTS=10,RADIUS=16,MAX_LAMPS=64;
 static final double LINK_R=.012;
 private UrbanDistributionBoard(){}
 static boolean lamp(String type){try{return LabKind.valueOf(type).luminaire();}catch(IllegalArgumentException e){return false;}}
 static UUID linkId(UUID board,UUID lamp,int terminal){return UUID.nameUUIDFromBytes(("ied:building:"+board+":"+lamp+":"+terminal).getBytes(java.nio.charset.StandardCharsets.UTF_8));}
 static boolean validLink(EmbeddedPermanentGrid g,EmbeddedPermanentGrid.Cable edge){
  var b=g.deviceSpec(edge.a().device()).orElse(null);var l=g.deviceSpec(edge.b().device()).orElse(null);
  return b!=null&&l!=null&&TYPE.equals(b.type())&&lamp(l.type())&&edge.a().index()>=2&&edge.a().index()<PORTS&&edge.b().index()==(edge.a().index()-2)%2&&edge.id().equals(linkId(b.id(),l.id(),edge.b().index()))&&edge.resistance()==LINK_R;
 }
 static boolean virtualLink(EmbeddedPermanentGrid g,EmbeddedPermanentGrid.Cable edge){return g.physicalCable(edge.id()).isEmpty()&&validLink(g,edge);}
 static void linkCounts(EmbeddedPermanentGrid g,UUID id,CompoundTag panel){
  int[] counts=new int[CIRCUITS];for(var c:g.incidentCables(id))if(virtualLink(g,c)&&c.a().device().equals(id)&&c.b().index()==0)counts[(c.a().index()-2)/2]++;
  panel.putIntArray("linked",counts);
 }
 static void linkArea(ServerLevel level,NativeAuthoritySavedData data,EmbeddedPermanentGrid.Device board,CompoundTag config,ServerPlayer actor){
  int branch=config.getInt("circuit"),action=config.getInt("linkAction");if(branch<0||branch>=CIRCUITS||action<0||action>1)throw new IllegalArgumentException("Invalid circuit");
  var grid=data.grid();var remove=new ArrayList<UUID>();var add=new ArrayList<EmbeddedPermanentGrid.Cable>();var origin=BlockPos.of(board.position());
  var counts=new CompoundTag();linkCounts(grid,board.id(),counts);
  if(action==0){
   for(var c:grid.incidentCables(board.id()))if(virtualLink(grid,c)&&(c.a().index()-2)/2==branch){
    var target=grid.deviceSpec(c.b().device()).orElseThrow();var p=BlockPos.of(target.position());
    if(!level.hasChunkAt(p)||!level.mayInteract(actor,p))throw new IllegalArgumentException("Load the circuit area and check permissions before unlinking");
    remove.add(c.id());
   }
  }else{
   int available=MAX_LAMPS-counts.getIntArray("linked")[branch];
   var candidates=grid.deviceSpecs().stream().filter(s->lamp(s.type())).sorted(Comparator.comparingDouble(s->BlockPos.of(s.position()).distSqr(origin))).toList();
   for(var s:candidates){
    if(available<=0)break;var p=BlockPos.of(s.position());if(p.distSqr(origin)>RADIUS*RADIUS||!level.hasChunkAt(p)||!level.mayInteract(actor,p)||!grid.incidentCables(s.id()).isEmpty())continue;
    // Both conductors are commissioned together. Never join a second source or an existing manual circuit.
    for(int i=0;i<2;i++)add.add(new EmbeddedPermanentGrid.Cable(linkId(board.id(),s.id(),i),new EmbeddedPermanentGrid.Terminal(board.id(),2+2*branch+i),new EmbeddedPermanentGrid.Terminal(s.id(),i),LINK_R));
    available--;
   }
  }
  if(!remove.isEmpty()||!add.isEmpty())data.editUrbanLinks(remove,add);
 }
 static final class BlockView extends IedHorizontalDeviceBlock implements IedEntityBlock<IedDeviceBlockEntity>{
  BlockView(Properties p){super(p);}
  void initialize(){
   var terms=new IedTerminalBox[PORTS];var shape=Block.box(1,1,3,15,15,12);
   for(int i=0;i<PORTS;i++){int x=2+(i%5)*3,z=i<5?5:10;
    terms[i]=new IedTerminalBox(Component.literal(i<2?(i==0?"L IN":"N IN"):"C"+((i-2)/2+1)+((i%2==0)?" L":" N")),x-1,15,z-1,x+1,16,z+1).withColor(i%2==0?0xb87343:0x5577dd);
    shape=Shapes.or(shape,Block.box(x-1,15,z-1,x+1,16,z+1));
   }
   setTerminalCollection(horizontalNorthTerminals(this,terms,shape));
  }
  @Override public Class<IedDeviceBlockEntity> getBlockEntityClass(){return IedDeviceBlockEntity.class;}
  @Override public BlockEntityType<? extends IedDeviceBlockEntity> getBlockEntityType(){return LabRegistry.URBAN_BOARD_ENTITY.get();}
  @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand h,BlockHitResult hit){if(!player.getItemInHand(h).isEmpty())return InteractionResult.PASS;if(!l.isClientSide&&player instanceof ServerPlayer sp)LabNetwork.open(sp,p);return InteractionResult.sidedSuccess(l.isClientSide);}
 }
 static final class EntityView extends IedDeviceBlockEntity{
  private UUID token;private CompoundTag seed=new CompoundTag();
  EntityView(BlockPos p,BlockState s){super(LabRegistry.URBAN_BOARD_ENTITY.get(),p,s);}
  @Override public void addBehaviours(List<IedEntityBehaviour> b){}
  @Override String nativeDeviceType(){return TYPE;}
  @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
  @Override void writeNativeInitialState(CompoundTag t){t.put("IEDUrbanBoard",seed.copy());}
  @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");seed=t.getCompound("IEDUrbanBoard").copy();}
  @Override protected void write(CompoundTag t,boolean client){super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(t,"IEDUrbanBoard"))writeNativeInitialState(t);}
 }
 static final class Model extends EmbeddedPersistentGridDevice.Built{
  final boolean[] enabled=new boolean[CIRCUITS],tripped=new boolean[CIRCUITS];final double[] limit=new double[CIRCUITS],joules=new double[CIRCUITS],stress=new double[CIRCUITS];
  final SignalSampler.Snapshot[] readings=new SignalSampler.Snapshot[CIRCUITS];
  Model(CompoundTag state){super(state);var n=saved.getCompound("IEDUrbanBoard");for(int i=0;i<CIRCUITS;i++){var t=n.getCompound("c"+i);enabled[i]=t.getBoolean("enabled");tripped[i]=t.getBoolean("tripped");limit[i]=t.contains("limit",99)?t.getDouble("limit"):16;joules[i]=t.getDouble("joules");stress[i]=t.getDouble("stress");if(!Double.isFinite(limit[i])||limit[i]<1||limit[i]>32||!Double.isFinite(joules[i])||joules[i]<0||!Double.isFinite(stress[i])||stress[i]<0)throw new IllegalArgumentException("Invalid building circuit state");}}
  @Override void build(EmbeddedCircuitAccess b){b.setTerminalCount(PORTS);Arrays.fill(readings,null);for(int j=0;j<CIRCUITS;j++){
   b.connect(.003,b.terminalNode(1),b.terminalNode(3+j*2));b.addWire(new Branch(j,b.terminalNode(0),b.terminalNode(2+j*2),b.terminalNode(3+j*2)));}}
  final class Branch extends EmbeddedMonitoredResistance implements IOuterHook{
   final int i;final IElectricNode output,neutral;final SignalSampler sampler=new SignalSampler();
   Branch(int i,IElectricNode in,IElectricNode output,IElectricNode neutral){super(GridProtection.OPEN_R,in,output);this.i=i;this.output=output;this.neutral=neutral;}
   @Override public void preSolve(){setResistance(enabled[i]&&!tripped[i]?.005:GridProtection.OPEN_R);}
   @Override public void postUpperSolve(){
    if(getNetwork()==null||!isConverged()){sampler.reset();readings[i]=null;return;}
    double dt=getNetwork().getDeltaTime(),amp=(getNode2()==output?current():-current()),v=output.getVoltage()-neutral.getVoltage();
    if(!Double.isFinite(dt)||dt<=0||!Double.isFinite(amp)||!Double.isFinite(v))return;
    if(enabled[i]&&!tripped[i]){
     double relative=Math.abs(amp)/(limit[i]*Math.sqrt(2));stress[i]=Math.max(0,stress[i]+(relative*relative-1)*dt);
     if(relative>6||stress[i]>=3){tripped[i]=true;enabled[i]=false;}
     double e=Math.max(0,v*amp*dt);if(Double.isFinite(e)&&Double.isFinite(joules[i]+e))joules[i]+=e;
    }
    var read=sampler.add(v,amp,dt);if(read!=null)readings[i]=read;
   }
  }
  @Override void configurePanel(CompoundTag c){int i=c.getInt("circuit");if(i<0||i>=CIRCUITS||!c.contains("enabled",1)||!c.contains("reset",1)||!c.contains("limit",99))throw new IllegalArgumentException("Incomplete branch settings");double a=c.getDouble("limit");if(!Double.isFinite(a)||a<1||a>32)throw new IllegalArgumentException("1–32 A");limit[i]=a;if(c.getBoolean("reset")){tripped[i]=false;stress[i]=0;enabled[i]=false;}else enabled[i]=c.getBoolean("enabled")&&!tripped[i];}
  @Override CompoundTag apiPanel(){var t=new CompoundTag();t.putString("kind",TYPE);for(int i=0;i<CIRCUITS;i++){var c=branchTag(i);DeviceObservationMapper.signal(c,readings[i]);t.put("c"+i,c);}return t;}
  private CompoundTag branchTag(int i){var c=new CompoundTag();c.putBoolean("enabled",enabled[i]);c.putBoolean("tripped",tripped[i]);c.putDouble("limit",limit[i]);c.putDouble("joules",joules[i]);c.putDouble("stress",stress[i]);return c;}
  @Override CompoundTag snapshot(){var n=new CompoundTag();for(int i=0;i<CIRCUITS;i++)n.put("c"+i,branchTag(i));saved.put("IEDUrbanBoard",n);return saved.copy();}
 }
}
