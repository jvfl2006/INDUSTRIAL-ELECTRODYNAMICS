package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.base.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;

/** Native DC bridge. One joule per FE is a game calibration. No external mod classes.
 * Exactly one authoritative buffer; capability transfers share the persisted tick budget.
 * IED input is a passive current-limited sink; IED output is a budget-limited source. */
final class UrbanEnergyBridge {
 static final String TYPE="urban_energy_bridge";
 static final int CAPACITY=100000,MAX_FE_TICK=10000;
 static final double EFF=.95,VOLTS=220,MAX_AMPS=500;
 static EmbeddedPermanentGrid.EnergyView view(CompoundTag n){
  return new EmbeddedPermanentGrid.EnergyView(n.getBoolean("enabled"),n.getBoolean("import"),n.getBoolean("fault"),
   n.getDouble("stored"),n.contains("tick",99)?n.getLong("tick"):Long.MIN_VALUE,n.getInt("used"));
 }
 static CompoundTag reservedLedger(CompoundTag previous,int amount,boolean receive,long tick){
  var v=view(previous);
  if(amount<=0||v.preview(amount,receive,tick)!=amount)throw new IllegalArgumentException("invalid FE reservation");
  var n=previous.copy();
  n.putLong("tick",tick);n.putInt("used",(v.exchangeTick()==tick?v.used():0)+amount);
  if(receive){n.putDouble("stored",v.stored()+amount*EFF);n.putDouble("input",n.getDouble("input")+amount);n.putDouble("loss",n.getDouble("loss")+amount*(1-EFF));}
  else{n.putDouble("stored",v.stored()-amount);n.putDouble("output",n.getDouble("output")+amount);}
  return n;
 }
 // The frozen window has already been returned to the buffer by the owner.
 // Late transfers consume only its unused escrow, even if this solve faulted.
 static CompoundTag lateLedger(CompoundTag previous,int amount,EmbeddedPermanentGrid.EnergyView receipt){
  var v=view(previous);
  if(amount<=0||amount>MAX_FE_TICK||v.importMode()!=receipt.importMode()||receipt.used()<0||receipt.used()>MAX_FE_TICK)
   throw new IllegalArgumentException("invalid late FE receipt");
  var n=previous.copy();
  double stored=v.stored()+(v.importMode()?amount*EFF:-amount);
  if(!Double.isFinite(stored)||stored< -1e-7||stored>CAPACITY+1e-7)throw new IllegalStateException("late FE escrow overflow");
  n.putDouble("stored",Math.max(0,Math.min(CAPACITY,stored)));
  if(v.importMode()){n.putDouble("input",n.getDouble("input")+amount);n.putDouble("loss",n.getDouble("loss")+amount*(1-EFF));}
  else n.putDouble("output",n.getDouble("output")+amount);
  n.putLong("tick",receipt.exchangeTick());n.putInt("used",receipt.used());return n;
 }
 private UrbanEnergyBridge(){}
 static final class BlockView extends IedHorizontalDeviceBlock implements IedEntityBlock<IedDeviceBlockEntity>{
  BlockView(Properties p){super(p);}
  void initialize(){var a=new IedTerminalBox(Component.literal("DC +"),3,12,4,6,16,7).withColor(0xb87343);var b=new IedTerminalBox(Component.literal("DC -"),10,12,4,13,16,7).withColor(0x5577dd);
   setTerminalCollection(horizontalNorthTerminals(this,new IedTerminalBox[]{a,b},Shapes.or(Block.box(1,1,1,15,12,15),Block.box(3,12,4,6,16,7),Block.box(10,12,4,13,16,7))));}
  @Override public Class<IedDeviceBlockEntity> getBlockEntityClass(){return IedDeviceBlockEntity.class;}
  @Override public BlockEntityType<? extends IedDeviceBlockEntity> getBlockEntityType(){return LabRegistry.URBAN_FE_ENTITY.get();}
  @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand h,BlockHitResult hit){if(!player.getItemInHand(h).isEmpty())return InteractionResult.PASS;if(!l.isClientSide&&player instanceof ServerPlayer sp)LabNetwork.open(sp,p);return InteractionResult.sidedSuccess(l.isClientSide);}
 }
 static final class EntityView extends IedDeviceBlockEntity{
  private UUID token;private CompoundTag seed=new CompoundTag();private LazyOptional<IEnergyStorage> capability=LazyOptional.of(()->new Port(this));
  EntityView(BlockPos p,BlockState s){super(LabRegistry.URBAN_FE_ENTITY.get(),p,s);}
  @Override public void addBehaviours(List<IedEntityBehaviour> b){}
  @Override String nativeDeviceType(){return TYPE;}
  @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
  @Override void writeNativeInitialState(CompoundTag t){t.put("IEDUrbanFE",seed.copy());}
  @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");seed=t.getCompound("IEDUrbanFE").copy();}
  @Override protected void write(CompoundTag t,boolean client){super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(t,"IEDUrbanFE"))writeNativeInitialState(t);}
  Direction face(){return getBlockState().getValue(IedHorizontalDeviceBlock.HORIZONTAL_FACING).getOpposite();}
  NativeAuthoritySavedData owner(){if(!(level instanceof ServerLevel l)||!l.getServer().isSameThread()||isRemoved()||!l.hasChunkAt(worldPosition)||l.getBlockEntity(worldPosition)!=this)return null;var a=NativeAuthorityRuntime.durable(l);
   return a!=null&&a.healthy()&&a.acceptedForgeDevice(worldPosition.asLong(),nativeDeviceToken())?a:null;}
  @Override public <T> LazyOptional<T> getCapability(Capability<T> cap,Direction side){return cap==ForgeCapabilities.ENERGY&&(side==null||side==face())?capability.cast():super.getCapability(cap,side);}
  @Override public void invalidateCaps(){super.invalidateCaps();capability.invalidate();}
  @Override public void reviveCaps(){super.reviveCaps();capability=LazyOptional.of(()->new Port(this));}
 }
 static final class Port implements IEnergyStorage{
  final EntityView view;Port(EntityView v){view=v;}
  EmbeddedPermanentGrid.EnergyView model(){var a=view.owner();return a==null?null:a.forgeEnergyView(view.nativeDeviceToken());}
  int exchange(int n,boolean receive,boolean simulate){var a=view.owner();return a==null?0:a.exchangeForgeEnergy(view.nativeDeviceToken(),n,receive,simulate,view.getLevel().getGameTime());}
  public int receiveEnergy(int n,boolean simulate){return exchange(n,true,simulate);}
  public int extractEnergy(int n,boolean simulate){return exchange(n,false,simulate);}
  public int getEnergyStored(){var m=model();return m==null?0:(int)Math.floor(m.stored());}
  public int getMaxEnergyStored(){return CAPACITY;}
  public boolean canExtract(){var m=model();return m!=null&&m.enabled()&&!m.importMode()&&!m.fault();}
  public boolean canReceive(){var m=model();return m!=null&&m.enabled()&&m.importMode()&&!m.fault();}
 }
 /** Push only from already-debited storage; a dishonest/refusing receiver can lose
  * the reservation but cannot duplicate it. Never call an unloaded neighbor. */
 static void pushResident(ServerLevel level,NativeAuthoritySavedData data){
  for(var binding:data.deviceViews().residentViews()){
   if(!data.healthy())return;
   if(!(binding.identity() instanceof EntityView v)||v.owner()!=data)continue;
   var port=new Port(v);if(!port.canExtract())continue;
   var p=v.getBlockPos().relative(v.face());if(!level.hasChunkAt(p))continue;
   var e=level.getBlockEntity(p);if(e==null||e==v)continue;
   try{var receiver=e.getCapability(ForgeCapabilities.ENERGY,v.face().getOpposite()).orElse(null);
    if(receiver==null||!receiver.canReceive())continue;
    int offer=port.extractEnergy(MAX_FE_TICK,true);if(offer<=0)continue;
    int request=Math.max(0,Math.min(offer,receiver.receiveEnergy(offer,true)));
    int reserved=port.extractEnergy(request,false);
    if(reserved>0)receiver.receiveEnergy(reserved,false);
   }catch(RuntimeException ex){com.mojang.logging.LogUtils.getLogger().warn("IED FE neighbor rejected transfer",ex);}
  }
 }
 static final class Model extends EmbeddedPersistentGridDevice.Built{
  boolean enabled,importMode,fault;double stored,loss,inJ,outJ;long exchangeTick=Long.MIN_VALUE;int used;
  SignalSampler.Snapshot reading;
  private int externalWindow;
  private double capacityLimit(){return CAPACITY-externalWindow*(importMode?EFF:1);}
  void openWindow(int size,EmbeddedPermanentGrid.EnergyView expected){
   if(externalWindow!=0||size<=0||size>MAX_FE_TICK||!view(ledger()).equals(expected))throw new IllegalStateException("invalid FE window");
   externalWindow=size;if(!importMode)stored-=size;
   if(stored<0||stored>capacityLimit()+1e-7)throw new IllegalStateException("unfunded FE window");
  }
  void closeWindow(int size,int traded,EmbeddedPermanentGrid.EnergyView after){
   if(externalWindow!=size||traded<0||traded>size||after.importMode()!=importMode)throw new IllegalStateException("FE window settlement mismatch");
   if(importMode){stored+=traded*EFF;inJ+=traded;loss+=traded*(1-EFF);}
   else{stored+=size-traded;outJ+=traded;}
   externalWindow=0;if(traded>0){exchangeTick=after.exchangeTick();used=after.used();}
   if(stored<0||stored>CAPACITY+1e-7)throw new IllegalStateException("FE window overflow");
   stored=Math.min(CAPACITY,stored);
  }
  void applyLateReceipt(int amount,EmbeddedPermanentGrid.EnergyView receipt){
   if(externalWindow!=0)throw new IllegalStateException("FE window still open");
   var n=lateLedger(ledger(),amount,receipt);
   stored=n.getDouble("stored");inJ=n.getDouble("input");outJ=n.getDouble("output");loss=n.getDouble("loss");exchangeTick=n.getLong("tick");used=n.getInt("used");
  }
  Model(CompoundTag state){super(state);var n=saved.getCompound("IEDUrbanFE");enabled=n.getBoolean("enabled");importMode=n.getBoolean("import");fault=n.getBoolean("fault");stored=n.getDouble("stored");loss=n.getDouble("loss");inJ=n.getDouble("input");outJ=n.getDouble("output");exchangeTick=n.contains("tick",99)?n.getLong("tick"):Long.MIN_VALUE;used=n.getInt("used");externalWindow=n.getInt("externalWindow");
   if(externalWindow<0||externalWindow>MAX_FE_TICK||!Double.isFinite(stored)||stored<0||stored>capacityLimit()+1e-7||!Double.isFinite(loss)||loss<0||!Double.isFinite(inJ)||inJ<0||!Double.isFinite(outJ)||outJ<0||used<0||used>MAX_FE_TICK)throw new IllegalArgumentException("Invalid FE ledger");
  }
  int exchange(int request,boolean receive,boolean simulate,long tick){
   if(externalWindow!=0||!enabled||fault||receive!=importMode||request<=0)return 0;
   int budget=MAX_FE_TICK-(exchangeTick==tick?used:0);
   int available=receive?(int)Math.floor(Math.max(0,CAPACITY-stored)/EFF):(int)Math.floor(Math.max(0,stored));
   int n=Math.max(0,Math.min(request,Math.min(budget,available)));
   if(!simulate&&n>0){if(exchangeTick!=tick){exchangeTick=tick;used=0;}used+=n;if(receive){stored+=n*EFF;inJ+=n;loss+=n*(1-EFF);}else{stored-=n;outJ+=n;}}
   return n;
  }
  @Override void build(EmbeddedCircuitAccess b){b.setTerminalCount(2);b.addWire(new ElectricalPort(b.terminalNode(0),b.terminalNode(1)));reading=null;}
  final class ElectricalPort extends EmbeddedInverterPortWire implements IOuterHook{
   final IElectricNode positive,negative;final SignalSampler sampler=new SignalSampler();double reserved,dt;boolean active,export;
   ElectricalPort(IElectricNode p,IElectricNode n){super(p,n);positive=p;negative=n;}
   @Override public void preSolve(){
    dt=getNetwork()==null?0:getNetwork().getDeltaTime();active=enabled&&!fault&&Double.isFinite(dt)&&dt>0;export=active&&importMode;reserved=0;
    if(!active){configure(0,1e9,0);return;}
    if(export){double amps=AveragedInverterPort.limit(stored,EFF,dt,1,VOLTS,MAX_AMPS);reserved=VOLTS*amps*dt/EFF;configure(VOLTS,.05,amps);}
    else{double amps=Math.min(MAX_AMPS,Math.max(0,(capacityLimit()-stored)/(EFF*VOLTS*dt)));configure(0,.44,amps);}
   }
   @Override public void postUpperSolve(){
    if(!isConverged()||getNetwork()==null){if(export){double forfeited=Math.min(stored,reserved);stored-=forfeited;loss+=forfeited;}sampler.reset();reading=null;return;}
    double v=positive.getVoltage()-negative.getVoltage(),i=orientedCurrent(),j=v*i*dt;
    if(!Double.isFinite(j)||!Double.isFinite(v)||!Double.isFinite(i)){if(export){double forfeited=Math.min(stored,reserved);stored-=forfeited;loss+=forfeited;}fault=true;enabled=false;sampler.reset();reading=null;return;}
    if(active){
     if(export&&j<0){double delivered=-j, debit=delivered/EFF;
      if(debit>stored+1e-6){fault=true;enabled=false;loss+=stored;stored=0;}else{debit=Math.min(stored,debit);stored-=debit;outJ+=delivered;loss+=Math.max(0,debit-delivered);}}
     else if(!export&&j>0){double credit=Math.min(Math.max(0,capacityLimit()-stored),j*EFF);stored+=credit;inJ+=j;loss+=j-credit;}
     else if(j>0){inJ+=j;loss+=j;}
     if(Math.abs(v)>1000){fault=true;enabled=false;}
    }else if(j>0){inJ+=j;loss+=j;}
    var s=sampler.add(v,i,dt);if(s!=null)reading=s;
   }
  }
  @Override void configurePanel(CompoundTag c){if(!c.contains("enabled",1)||!c.contains("import",1)||!c.contains("reset",1))throw new IllegalArgumentException("Incomplete FE bridge settings");if(c.getBoolean("reset")){fault=false;enabled=false;return;}boolean next=c.getBoolean("import");if(next!=importMode&&(stored>=1||enabled))throw new IllegalArgumentException("Empty buffer before reversing");if(next!=importMode){loss+=stored;stored=0;}importMode=next;enabled=c.getBoolean("enabled")&&!fault;}
  private CompoundTag ledger(){var t=new CompoundTag();t.putBoolean("enabled",enabled);t.putBoolean("import",importMode);t.putBoolean("fault",fault);t.putDouble("stored",stored);t.putDouble("loss",loss);t.putDouble("input",inJ);t.putDouble("output",outJ);t.putLong("tick",exchangeTick);t.putInt("used",used);if(externalWindow!=0)t.putInt("externalWindow",externalWindow);return t;}
  @Override CompoundTag apiPanel(){var t=ledger();t.putString("kind",TYPE);t.putInt("capacity",CAPACITY);t.putInt("rate",MAX_FE_TICK);DeviceObservationMapper.signal(t,reading);return t;}
  @Override CompoundTag snapshot(){saved.put("IEDUrbanFE",ledger());return saved.copy();}
 }
}

