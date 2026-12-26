package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import io.github.jvfl2006.industrialelectrodynamics.mechanics.MechanicalEndpoint;
import io.github.jvfl2006.industrialelectrodynamics.mechanics.NativeMechanicalTransmission;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.Objects;

/** Server-owned game operation; no electrical generation is performed here.
 * Nominal IF97 pressure assignments and component limits are virtual profile choices.
 * Native HBM pipe behavior and Create networks still require in-game validation. */
public final class LeviathanWorldOperation {
 public static final int INLET_CAPACITY=20_000_000,EXHAUST_CAPACITY=100_000_000;
 public static final double INERTIA=2_000_000,MAX_RPM=1800,MAX_TORQUE=8_000_000;
 private static final double DT=.05,MAX_MASS_UNITS_TICK=10_000_000;
 private static final SteamProfile PROFILE=loadProfile();
 private static SteamProfile loadProfile(){
  try(var in=LeviathanWorldOperation.class.getResourceAsStream("/assets/industrialelectrodynamics/leviathan/steam-profile.csv")){
   return in==null?null:SteamProfileReader.read(in);
  }catch(Exception e){return null;}
 }
 public static boolean hbmAvailable(){
  if(PROFILE==null||!ModList.get().isLoaded("hbm_m"))return false;
  for(var grade:SteamGrade.values())if(!ForgeRegistries.FLUIDS.containsKey(new ResourceLocation(grade.fluidId())))return false;
  return true;
 }
 private final LeviathanSteamCircuit circuit=new LeviathanSteamCircuit(INLET_CAPACITY,EXHAUST_CAPACITY);
 private final LeviathanSimulation simulation=new LeviathanSimulation(circuit,PROFILE,new LeviathanSimulation.Limits(INERTIA,MAX_RPM,MAX_MASS_UNITS_TICK));
 private final LeviathanFluidPort inlet=new LeviathanFluidPort(circuit,LeviathanFluidPort.Side.INLET,INLET_CAPACITY,this::acceptGrade,this::returningInlet),exhaust=new LeviathanFluidPort(circuit,LeviathanFluidPort.Side.EXHAUST,EXHAUST_CAPACITY);
 private final LeviathanTelemetry history=new LeviathanTelemetry(600,2);
 private LeviathanGovernor.Settings settings=new LeviathanGovernor.Settings(LeviathanGovernor.Mode.STOP,1500,.5,1,.15,.1);
 private SteamGrade target=SteamGrade.SPENT;
 private double lastDeliveredJ,previousTotal,offerRpm,offerTorque,phase,lastSteamMassUnits;
 private long lastTick=Long.MIN_VALUE,lastDrawTick=Long.MIN_VALUE,offerTick=Long.MIN_VALUE;
 private boolean pushing,maintenance,returnInlet,shaftBrake;
 /** A complete relief cycle lasts exactly four seconds at 20 TPS. */
 public static final int VENT_TICKS=80;
 private int ventRemaining,inletVentRemaining;
  /** Disjoint provider quotas replace SIMULATE-based winner election. */
  private final LeviathanExhaustBudget exhaustBudget=new LeviathanExhaustBudget();
 private long operatingTicks,ventedExhaustMb,ventedExhaustMassUnits,ventedInletMb,ventedInletMassUnits;
 private double bearingK=293.15,wear;
 private String fault="";
 private CompoundTag rawFault;
 private LeviathanSimulation.Status status=LeviathanSimulation.Status.STOPPED;
 public boolean available(){return fault.isEmpty()&&hbmAvailable();}
 private boolean returningInlet(){return returnInlet;}
 private boolean acceptGrade(SteamGrade grade){return !inletVenting()&&grade.ordinal()<target.ordinal();}
 public LeviathanFluidPort inlet(){return inlet;}
 public LeviathanFluidPort exhaust(){return exhaust;}
 /** Each HBM provider advertises a stable share of this ONE physical tank. */
 public int exhaustAvailable(long tick,int index,int connectedMask){
  return exhaustBudget.available(tick,index,connectedMask,circuit.snapshot().exhaustMb());
 }
 public void exhaustDrained(long tick,int index,int amount){
  exhaustBudget.consumed(tick,index,amount);
 }
 public double rpm(){return simulation.rpm();}
 /** Server-side instantaneous shaft output, sampled from the existing solver ledger. */
 public double deliveredPowerW(){return lastDeliveredJ/DT;}
 public double opening(){return simulation.persist().control().opening();}
 /** Existing server governor target; published as observation, never recalculated. */
 public double targetRpm(){return settings.targetRpm();}
 public double phase(){return phase;}
 public double visualFlow(){return available()&&!maintenance?Math.min(1,Math.sqrt(Math.max(0,lastSteamMassUnits)/MAX_MASS_UNITS_TICK)):0;}
 public double visualLoad(){return available()&&!maintenance?Math.min(1,Math.max(0,lastDeliveredJ/DT)/(MAX_TORQUE*1500*Math.PI/30)):0;}
 public boolean pushing(){return pushing;}
 public boolean tripped(){return simulation.persist().tripped();}
 public boolean maintenance(){return maintenance;}
 public boolean shaftBrake(){return shaftBrake;}
 /** Open the relief valve even if the governor is tripped or the output is blocked.
  * The source can never magically refill the engine during a manual purge. */
 public boolean requestVent(){
  if(ventRemaining>0)return false;
  if(circuit.snapshot().exhaustMb()<=0)return false;
  simulation.closeAdmission();
  settings=new LeviathanGovernor.Settings(LeviathanGovernor.Mode.STOP,
    settings.targetRpm(),settings.manualOpening(),settings.kp(),settings.ki(),settings.rampPerSecond());
  ventRemaining=VENT_TICKS;
  return true;
 }
 public boolean venting(){return ventRemaining>0;}
 public int ventTicksRemaining(){return ventRemaining;}
 public double ventOpening(){
  if(ventRemaining<=0)return 0;
  return Math.min(1,Math.max(0,Math.min(VENT_TICKS-ventRemaining,ventRemaining)/6.0));
 }
 /** Drain actual inventory incrementally and account every lost mass unit. */
 public int ventStep(){
  if(ventRemaining<=0)return 0;
  var state=circuit.snapshot();
  if(state.exhaustGrade()==null||state.exhaustMb()<=0){ventRemaining=0;return 0;}
  int limit=Math.max(1,(int)Math.ceil(state.exhaustMb()/(double)ventRemaining));
  int mb=circuit.drain(state.exhaustGrade(),limit,false);
  ventedExhaustMb=Math.addExact(ventedExhaustMb,mb);
  ventedExhaustMassUnits=Math.addExact(ventedExhaustMassUnits,state.exhaustGrade().massUnits(mb));
  if(--ventRemaining<=0||circuit.snapshot().exhaustMb()==0)ventRemaining=0;
  return mb;
 }
 /** Independent inlet-side relief, including fault and trip states.
  * Incoming fluid is blocked while the valve is open, avoiding infinite purge. */
 public boolean requestInletVent(){
  if(inletVentRemaining>0||circuit.snapshot().inletMb()<=0)return false;
  simulation.closeAdmission();
  settings=new LeviathanGovernor.Settings(LeviathanGovernor.Mode.STOP,
    settings.targetRpm(),settings.manualOpening(),settings.kp(),settings.ki(),settings.rampPerSecond());
  inletVentRemaining=VENT_TICKS;
  return true;
 }
 public boolean inletVenting(){return inletVentRemaining>0;}
 public int inletVentTicksRemaining(){return inletVentRemaining;}
 public double inletVentOpening(){
  if(inletVentRemaining<=0)return 0;
  return Math.min(1,Math.max(0,Math.min(VENT_TICKS-inletVentRemaining,inletVentRemaining)/6.0));
 }
 /** Each discharge tick consumes existing inlet fluid of its original grade. */
 public int inletVentStep(){
  if(inletVentRemaining<=0)return 0;
  var state=circuit.snapshot();
  if(state.inletGrade()==null||state.inletMb()<=0){inletVentRemaining=0;return 0;}
  int limit=Math.max(1,(int)Math.ceil(state.inletMb()/(double)inletVentRemaining));
  int mb=circuit.returnInlet(state.inletGrade(),limit,false);
  ventedInletMb=Math.addExact(ventedInletMb,mb);
  ventedInletMassUnits=Math.addExact(ventedInletMassUnits,state.inletGrade().massUnits(mb));
  if(--inletVentRemaining<=0||circuit.snapshot().inletMb()==0)inletVentRemaining=0;
  return mb;
 }
 /** Brake is latched independently of trip/maintenance and closes steam admission. */
 public void toggleShaftBrake(){
  if(maintenance)throw new IllegalArgumentException("release maintenance first");
  shaftBrake=!shaftBrake;
  if(shaftBrake){simulation.closeAdmission();settings=new LeviathanGovernor.Settings(LeviathanGovernor.Mode.STOP,settings.targetRpm(),settings.manualOpening(),settings.kp(),settings.ki(),settings.rampPerSecond());}
 }
 public void toggleReturnInlet(){if(maintenance||opening()!=0||settings.mode()!=LeviathanGovernor.Mode.STOP&&settings.mode()!=LeviathanGovernor.Mode.TRIP)throw new IllegalArgumentException("close admission first");returnInlet=!returnInlet;}
 public boolean canMaintain(){return rpm()<=1&&opening()==0&&circuit.snapshot().inletMb()==0&&circuit.snapshot().exhaustMb()==0;}
 public void toggleMaintenance(){if(maintenance){maintenance=false;return;}if(!canMaintain())throw new IllegalArgumentException("stop rotor and empty both tanks first");emergencyStop();maintenance=true;}
 public void service(){if(!maintenance||!canMaintain())throw new IllegalArgumentException("maintenance interlock");wear=0;bearingK=293.15;}
 public void configure(CompoundTag tag){
  if(!available()||maintenance)throw new IllegalArgumentException("Leviathan unavailable");
  if((venting()||inletVenting())&&!tag.getString("mode").equals("STOP")&&!tag.getString("mode").equals("TRIP"))throw new IllegalArgumentException("close relief valve before starting steam admission");
  if(returnInlet&&!tag.getString("mode").equals("STOP")&&!tag.getString("mode").equals("TRIP"))throw new IllegalArgumentException("disable inlet return before opening admission");
  var mode=LeviathanGovernor.Mode.valueOf(tag.getString("mode"));
  if(shaftBrake&&mode!=LeviathanGovernor.Mode.STOP&&mode!=LeviathanGovernor.Mode.TRIP)
   throw new IllegalArgumentException("release shaft brake before admitting steam");
  double rpm=tag.getDouble("targetRpm"),manual=tag.getDouble("manualOpening"),kp=tag.getDouble("kp"),ki=tag.getDouble("ki"),ramp=tag.getDouble("ramp");
  if(!Double.isFinite(rpm)||rpm<0||rpm>1600||kp>20||ki>20||ramp>10||ramp<.001)throw new IllegalArgumentException("game control outside limits");
  var next=new LeviathanGovernor.Settings(mode,rpm,manual,kp,ki,ramp);
  var out=SteamGrade.valueOf(tag.getString("targetGrade"));
  if(out==SteamGrade.ULTRA)throw new IllegalArgumentException("invalid exhaust grade");
  var fluid=circuit.snapshot();if(fluid.exhaustMb()>0&&fluid.exhaustGrade()!=out)throw new IllegalArgumentException("drain current exhaust first");
  if(fluid.inletGrade()!=null&&fluid.inletGrade().ordinal()>=out.ordinal())throw new IllegalArgumentException("exhaust grade must be below inlet");
  if(tag.getBoolean("resetTrip")&&!simulation.resetTrip())throw new IllegalArgumentException("rotor must stop before reset");
  settings=next;target=out;if(mode==LeviathanGovernor.Mode.TRIP)simulation.trip();
 }
 public void resetLocalFault(){
  if(rawFault!=null)throw new IllegalArgumentException("cannot reset invalid saved turbine state");
  if(simulation.rpm()>1)throw new IllegalArgumentException("apply shaft brake until rotor is below 1 RPM before reset");
  if(!simulation.resetTrip())throw new IllegalArgumentException("rotor must stop for rearm");
  // The previous TRIP governor setting otherwise reasserted trip on every
  // subsequent tick, making reset appear to do nothing.
  settings=new LeviathanGovernor.Settings(LeviathanGovernor.Mode.STOP,settings.targetRpm(),settings.manualOpening(),settings.kp(),settings.ki(),settings.rampPerSecond());
  fault="";status=LeviathanSimulation.Status.STOPPED;
 }
 /** Idempotent, opt-in ROR actuator, with original governor retained. */
 public void stopForRadio(){
  simulation.closeAdmission();
  settings=new LeviathanGovernor.Settings(LeviathanGovernor.Mode.STOP,settings.targetRpm(),settings.manualOpening(),settings.kp(),settings.ki(),settings.rampPerSecond());
 }
 public void brakeForRadio(boolean desired){
  if(shaftBrake!=desired)toggleShaftBrake();
 }
 public void setOpeningForRadio(double pct){
  if(!available()||maintenance)throw new IllegalArgumentException("Leviathan unavailable");
  double clamped=Math.max(0.0,Math.min(100.0,pct));
  if(clamped>0&&(venting()||inletVenting()||returnInlet||shaftBrake))
   throw new IllegalArgumentException("release brake and close vents before admitting steam");
  settings=new LeviathanGovernor.Settings(LeviathanGovernor.Mode.MANUAL,settings.targetRpm(),clamped/100.0,settings.kp(),settings.ki(),settings.rampPerSecond());
 }
 public void setTargetRpmForRadio(double rpm){
  if(!available()||maintenance)throw new IllegalArgumentException("Leviathan unavailable");
  double clamped=Math.max(0.0,Math.min(1600.0,rpm));
  if(clamped>0&&(venting()||inletVenting()||returnInlet||shaftBrake))
   throw new IllegalArgumentException("release brake and close vents before starting");
  settings=new LeviathanGovernor.Settings(LeviathanGovernor.Mode.SPEED,clamped,settings.manualOpening(),settings.kp(),settings.ki(),settings.rampPerSecond());
 }
 public void emergencyStop(){simulation.trip();settings=new LeviathanGovernor.Settings(LeviathanGovernor.Mode.TRIP,settings.targetRpm(),settings.manualOpening(),settings.kp(),settings.ki(),settings.rampPerSecond());}
 public void structureLost(){
  emergencyStop();pushing=false;lastSteamMassUnits=0;lastDeliveredJ=0;
  if(rawFault==null){
   try{simulation.tick(settings,0,simulation.kineticJ(),false);}
   catch(RuntimeException e){fail(e);}
  }
 }
 public void fail(RuntimeException e){fault=e.getClass().getSimpleName();emergencyStop();pushing=false;status=LeviathanSimulation.Status.TRIPPED;}
 public void tick(long tick){
  if(!available()||maintenance||lastTick==tick)return;
  lastTick=tick;pushing=false;
  if(simulation.rpm()>1650)emergencyStop();
  var snapshot=circuit.snapshot();var grade=snapshot.inletGrade();
  // Conservative gameplay backpressure approximation from free receiver capacity.
  double free=1-snapshot.exhaustMb()/(double)EXHAUST_CAPACITY;
  double limit=grade==null?0:MAX_MASS_UNITS_TICK/grade.massUnitsPerMb*Math.sqrt(Math.max(0,free));
  double omega=simulation.rpm()*Math.PI/30;
  double normalDrag=(1000+5*omega)*omega*DT;
  double brakeWork=shaftBrake?MAX_TORQUE*omega*DT:0;
  double drag=Math.min(simulation.kineticJ(),normalDrag+brakeWork);
  var r=simulation.tick(settings,0,drag,true,target,limit,MAX_TORQUE);
  lastSteamMassUnits=grade==null?0:grade.massUnits(Math.max(0,snapshot.inletMb()-r.fluids().inletMb()));
  status=r.status();if(r.rpm()>1){operatingTicks++;wear=Math.min(1,wear+DT*Math.pow(r.rpm()/MAX_RPM,2)/360000.0);}
  // The shaft brake heats its own dissipative friction element, not the
  // journal bearings. Charging its megawatt-scale heat to bearingK caused
  // repeated thermal trips immediately after the operator applied the brake.
  double bearingDrag=Math.min(simulation.kineticJ(),normalDrag);
  bearingK=Math.max(293.15,Math.min(650,bearingK+(bearingDrag/DT-(bearingK-293.15)*2400)*DT/2e6));if(bearingK>390||wear>=1)emergencyStop();double total=r.energy().deliveredJ();lastDeliveredJ=Math.max(0,total-previousTotal);previousTotal=total;
  history.record(tick,new LeviathanSimulation.Reading(r.status(),r.rpm(),r.opening(),lastDeliveredJ,r.fluids(),r.energy()));
  phase=history.phaseTurns();
 }
 /** Snapshot for opt-in diagnostics; avoids NBT and GUI history allocation each tick. */
 public String diagnosticSummary(){
  var fluid=circuit.snapshot();
  return "status="+status+" target="+target+" mode="+settings.mode()+" shaft_brake="+shaftBrake+" rpm="+rpm()
   +" opening="+opening()+" available_torque_Nm="+simulation.availableTorque(MAX_TORQUE,DT)
   +" power_W="+(lastDeliveredJ/DT)+" kinetic_J="+simulation.kineticJ()
   +" last_admitted_mass_units="+lastSteamMassUnits+" pushing="+pushing
   +" maintenance="+maintenance+" bearing_K="+bearingK+" wear="+wear
   +" vent_remaining_ticks="+ventRemaining+" vent_opening="+ventOpening()+" exhaust_vented_mb_total="+ventedExhaustMb+" exhaust_vented_mass_units_total="+ventedExhaustMassUnits
   +" tripped="+tripped()+" fault="+(fault.isEmpty()?"NONE":fault)
   +" inlet_grade="+fluid.inletGrade()+" inlet_mb="+fluid.inletMb()
   +" exhaust_grade="+fluid.exhaustGrade()+" exhaust_mb="+fluid.exhaustMb();
 }
 /** Native finite-inertia shaft shared by a connected electrical generator. */
 public double shaftInertia(long tick){return !available()||maintenance||pushing||lastDrawTick==tick?0:INERTIA;}
 public double coupledRpm(){return rpm();}
 public void couple(long tick,double generatorTorque,double sourceRpm,double dt){
  if(!available()||maintenance||pushing||lastDrawTick==tick||!Double.isFinite(generatorTorque)
      ||!Double.isFinite(sourceRpm)||!Double.isFinite(dt)||dt<=0||Math.abs(generatorTorque)>MAX_TORQUE*1.000001)
   return;
  if(Math.abs(sourceRpm-rpm())>Math.max(.05,rpm()*.001))return;
  if(generatorTorque==0)return;
  simulation.shaftTorque(generatorTorque,dt);
  lastDrawTick=tick;
 }
 public MechanicalEndpoint.Drive offer(long tick){
  if(!available()||maintenance||pushing||lastDrawTick==tick)return MechanicalEndpoint.Drive.OFF;
  double rpm=simulation.rpm(),torque=simulation.availableTorque(MAX_TORQUE,DT)*.95;
  offerTick=tick;offerRpm=rpm;offerTorque=torque;
  return rpm>1e-6?new MechanicalEndpoint.Drive(rpm,torque):MechanicalEndpoint.Drive.OFF;
 }
 public void draw(long tick,double torque,double sourceRpm){
  if(!available()||maintenance||pushing||lastDrawTick==tick||offerTick!=tick)return;
  if(!Double.isFinite(torque)||!Double.isFinite(sourceRpm)||torque<0||Math.abs(sourceRpm-offerRpm)>Math.max(.01,offerRpm*1e-5)||torque>offerTorque*(1+1e-5)){
   fail(new IllegalArgumentException("shaft offer exceeded"));return;
  }
  lastDrawTick=tick;double requested=Math.min(torque,offerTorque)*sourceRpm*Math.PI/30*DT;
  double actual=simulation.drawWork(requested);
  if(actual+Math.max(.01,requested*1e-8)<requested)fail(new IllegalStateException("shaft energy deficit"));
 }
 public void push(long tick,NativeMechanicalTransmission.Link link){
  Objects.requireNonNull(link);pushing=true;
  if(!available()||maintenance||lastDrawTick==tick){link.load(0,0);return;}
  double rpm=simulation.rpm(),cap=simulation.availableTorque(MAX_TORQUE,DT)*.95;
  double request=link.load(rpm,cap);
  if(!Double.isFinite(request)||request<0){link.load(0,0);fail(new IllegalArgumentException("invalid mechanical load"));return;}
  double torque=Math.min(cap,request);
  if(rpm<=1e-6||torque<=0)return;
  lastDrawTick=tick;double actual=simulation.drawWork(torque*rpm*Math.PI/30*DT);
  link.delivered(actual/(rpm*Math.PI/30*DT),rpm);
 }
 public void panel(CompoundTag tag){
  var p=simulation.persist();var f=p.fluids();var e=p.energy();
  tag.putBoolean("returnInlet",returnInlet);tag.putBoolean("inletVenting",inletVenting());tag.putInt("inletVentRemaining",inletVentRemaining);tag.putDouble("inletVentOpening",inletVentOpening());tag.putLong("ventedInletMb",ventedInletMb);tag.putLong("ventedInletMassUnits",ventedInletMassUnits);tag.putBoolean("venting",venting());tag.putInt("ventRemaining",ventRemaining);tag.putDouble("ventOpening",ventOpening());tag.putLong("ventedExhaustMb",ventedExhaustMb);tag.putLong("ventedExhaustMassUnits",ventedExhaustMassUnits);tag.putBoolean("maintenance",maintenance);tag.putBoolean("shaftBrake",shaftBrake);tag.putBoolean("canMaintain",canMaintain());tag.putDouble("bearingK",bearingK);tag.putDouble("wear",wear);tag.putLong("operatingTicks",operatingTicks);
  tag.putBoolean("available",available());tag.putString("fault",fault);tag.putString("status",status.name());tag.putBoolean("pushing",pushing);
  tag.putDouble("rpm",rpm());tag.putDouble("opening",opening());tag.putDouble("outputW",lastDeliveredJ/DT);tag.putDouble("kineticJ",simulation.kineticJ());
  tag.putDouble("deliveredJ",e.deliveredJ());tag.putDouble("rejectedJ",e.rejectedJ());tag.putDouble("exhaustJ",e.exhaustJ());
  tag.putDouble("inertia",INERTIA);tag.putDouble("shaftInputJ",e.shaftInputJ());tag.putDouble("availableTorque",simulation.availableTorque(MAX_TORQUE,DT));tag.putBoolean("tripped",p.tripped());
  tag.putInt("inletMb",f.inletMb());tag.putInt("exhaustMb",f.exhaustMb());tag.putInt("inletCapacity",INLET_CAPACITY);tag.putInt("exhaustCapacity",EXHAUST_CAPACITY);
  tag.putString("inletGrade",f.inletGrade()==null?"":f.inletGrade().name());tag.putString("exhaustGrade",f.exhaustGrade()==null?"":f.exhaustGrade().name());
  if(PROFILE!=null&&f.inletGrade()!=null){var a=PROFILE.stage(f.inletGrade()).inlet();tag.putDouble("inletPa",a.absolutePressurePa());tag.putDouble("inletK",a.kelvin());tag.putDouble("inletH",a.enthalpyJkg());}
  if(PROFILE!=null&&target!=SteamGrade.ULTRA){var a=PROFILE.stage(SteamGrade.values()[target.ordinal()-1]).outlet();tag.putDouble("exhaustPa",a.absolutePressurePa());tag.putDouble("exhaustK",a.kelvin());tag.putDouble("exhaustH",a.enthalpyJkg());}
  tag.putString("mode",settings.mode().name());tag.putString("targetGrade",target.name());
  tag.putDouble("targetRpm",settings.targetRpm());tag.putDouble("manualOpening",settings.manualOpening());tag.putDouble("kp",settings.kp());tag.putDouble("ki",settings.ki());tag.putDouble("ramp",settings.rampPerSecond());
  var recent=history.history();int start=Math.max(0,recent.size()-60);var rpmHistory=new net.minecraft.nbt.ListTag();
  for(int i=start;i<recent.size();i++){var s=recent.get(i);var n=new CompoundTag();n.putDouble("rpm",s.rpm());n.putDouble("w",s.outputW());rpmHistory.add(n);}
  tag.put("history",rpmHistory);
 }
 public CompoundTag save(){
  if(rawFault!=null)return rawFault.copy();
  var tag=LeviathanStateCodec.write(simulation.persist());
  tag.putBoolean("ReturnInlet",returnInlet);tag.putInt("InletVentRemaining",inletVentRemaining);tag.putLong("VentedInletMb",ventedInletMb);tag.putLong("VentedInletMassUnits",ventedInletMassUnits);tag.putInt("VentRemaining",ventRemaining);tag.putLong("VentedExhaustMb",ventedExhaustMb);tag.putLong("VentedExhaustMassUnits",ventedExhaustMassUnits);tag.putBoolean("Maintenance",maintenance);tag.putBoolean("ShaftBrake",shaftBrake);tag.putLong("OperatingTicks",operatingTicks);tag.putDouble("BearingK",bearingK);tag.putDouble("Wear",wear);
  tag.putString("Mode",settings.mode().name());tag.putString("TargetGrade",target.name());tag.putDouble("TargetRpm",settings.targetRpm());tag.putDouble("Manual",settings.manualOpening());
  tag.putDouble("Kp",settings.kp());tag.putDouble("Ki",settings.ki());tag.putDouble("Ramp",settings.rampPerSecond());tag.putString("Fault",fault);
  return tag;
 }
 public void load(CompoundTag tag){
  try{
   var saved=LeviathanStateCodec.read(tag);
   var mode=LeviathanGovernor.Mode.valueOf(tag.getString("Mode"));
   var next=new LeviathanGovernor.Settings(mode,tag.getDouble("TargetRpm"),tag.getDouble("Manual"),tag.getDouble("Kp"),tag.getDouble("Ki"),tag.getDouble("Ramp"));
   if(next.targetRpm()>1600||next.kp()>20||next.ki()>20||next.rampPerSecond()<.001||next.rampPerSecond()>10)throw new IllegalArgumentException("invalid saved control");
   var grade=SteamGrade.valueOf(tag.getString("TargetGrade"));if(grade==SteamGrade.ULTRA)throw new IllegalArgumentException("invalid exhaust");
   simulation.restore(saved);settings=next;shaftBrake=tag.getBoolean("ShaftBrake");if(shaftBrake&&settings.mode()!=LeviathanGovernor.Mode.STOP&&settings.mode()!=LeviathanGovernor.Mode.TRIP)settings=new LeviathanGovernor.Settings(LeviathanGovernor.Mode.STOP,settings.targetRpm(),settings.manualOpening(),settings.kp(),settings.ki(),settings.rampPerSecond());target=grade;fault=tag.getString("Fault");previousTotal=saved.energy().deliveredJ();rawFault=null;maintenance=tag.getBoolean("Maintenance")&&canMaintain();returnInlet=tag.getBoolean("ReturnInlet")&&opening()==0&&(settings.mode()==LeviathanGovernor.Mode.STOP||settings.mode()==LeviathanGovernor.Mode.TRIP);operatingTicks=Math.max(0,tag.getLong("OperatingTicks"));inletVentRemaining=Math.max(0,Math.min(VENT_TICKS,tag.getInt("InletVentRemaining")));ventedInletMb=Math.max(0,tag.getLong("VentedInletMb"));ventedInletMassUnits=Math.max(0,tag.getLong("VentedInletMassUnits"));ventRemaining=Math.max(0,Math.min(VENT_TICKS,tag.getInt("VentRemaining")));ventedExhaustMb=Math.max(0,tag.getLong("VentedExhaustMb"));ventedExhaustMassUnits=Math.max(0,tag.getLong("VentedExhaustMassUnits"));double k=tag.getDouble("BearingK"),w=tag.getDouble("Wear");bearingK=Double.isFinite(k)&&k>=293.15&&k<=650?k:293.15;wear=Double.isFinite(w)?Math.max(0,Math.min(1,w)):0;
  }catch(RuntimeException e){rawFault=tag.copy();fault="Invalid saved state";status=LeviathanSimulation.Status.TRIPPED;}
 }
}
