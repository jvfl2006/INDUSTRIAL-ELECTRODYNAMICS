package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
/** Native 16-winding circuit, not a set of independently powered transformers.
 * Port order and dot signs follow the validated magnetic structure. World discovery
 * and physical coil aliases are deliberately separate from this model. */
final class EmbeddedSupervisorDevice extends EmbeddedPersistentGridDevice.Built {
 static final int MAX_COILS=16;
 record Coil(int turns,int sign,boolean secondary,int sections,long position,double copperLength,boolean thermalCopper){
  Coil {if(turns<10||turns>WindingGeometry.capacity(sections)||(sign!=1&&sign!=-1)||sections<1||sections>CoreMagnetics.MAX_SEGMENTS)throw new IllegalArgumentException("invalid winding");}
 }
 private double copperLossJ,magnetizingLossJ;
 private final double heatCapacity;
 private final SupervisorHeatLedger thermal;
 final List<Coil> coils;final int segments;private final CoreMagnetics core;
 private final CompoundTag settings;private EmbeddedSaturableCoreWire magnetizing;
 private final List<WindingPort> ports=new ArrayList<>();
 private final SignalSampler.Snapshot[] readings=new SignalSampler.Snapshot[MAX_COILS];
 EmbeddedSupervisorDevice(CompoundTag state){
  super(state);settings=saved.getCompound("IEDSupervisor");
  SupervisorSettings.validate(settings);
  SupervisorVolumeMetadata.validate(settings);
  copperLossJ=settings.contains("copperLossJ")?number(settings,"copperLossJ"):0;
  magnetizingLossJ=settings.contains("magnetizingLossJ")?number(settings,"magnetizingLossJ"):0;
  if(copperLossJ<0||magnetizingLossJ<0)throw new IllegalArgumentException("invalid supervisor losses");
  thermal=new SupervisorHeatLedger(settings.getCompound("thermalLedger"));
  int p=settings.getInt("p"),s=settings.getInt("s");if(p<10||p>WindingGeometry.MAX_TURNS||s<10||s>WindingGeometry.MAX_TURNS)throw new IllegalArgumentException("invalid supervisor turns");
  segments=settings.getInt("segments");var parsed=new ArrayList<Coil>();var tags=settings.getList("coils",10);
  if(tags.size()>MAX_COILS)throw new IllegalArgumentException("too many windings");
  var positions=new HashSet<Long>();int sections=0;
  for(int i=0;i<tags.size();i++){
   var n=tags.getCompound(i);
   int turns=NativeWindingTopology.configuredTurns(settings,n),windingSections=n.getInt("sections");
   var lanes=n.getIntArray("windingLanes");
   if(n.contains("windingLanes")&&lanes.length!=windingSections)throw new IllegalArgumentException("invalid winding geometry payload");
   double length=WindingGeometry.supervisorCopperLength(turns,windingSections,lanes);
   var c=new Coil(turns,n.getInt("sign"),n.getBoolean("secondary"),windingSections,n.getLong("pos"),length,lanes.length!=0);
   if(!positions.add(c.position()))throw new IllegalArgumentException("duplicate winding");
   sections+=c.sections();parsed.add(c);
  }
  coils=List.copyOf(parsed);
  if(settings.contains("history")&&!settings.contains("history",10))throw new IllegalArgumentException("invalid virtual winding history");
  var h=settings.getCompound("history");
  for(String key:List.of("flux","voltage"))validateHistory(h,key);
  for(int j=0;j<coils.size();j++){validateHistory(h,"v"+j);validateHistory(h,"i"+j);}
  if(!coils.isEmpty()&&(segments<8||segments>CoreMagnetics.MAX_SEGMENTS||sections>segments||coils.stream().allMatch(Coil::secondary)||coils.stream().noneMatch(Coil::secondary)))throw new IllegalArgumentException("invalid supervisor core");
  if(settings.getBoolean("formed")!=!coils.isEmpty())throw new IllegalArgumentException("inconsistent supervisor formation");
  if(coils.isEmpty())core=null;
  else if(settings.contains("magneticCycles"))core=CoreMagnetics.forEquivalentPath(coils.get(0).turns(),
      settings.getDouble("branchedReluctance"),settings.getDouble("fluxAreaLanes"));
  else core=CoreMagnetics.forCore(coils.get(0).turns(),segments,
      settings.contains("effectiveSegments")?settings.getDouble("effectiveSegments"):segments,
      settings.contains("minimumLanes")?settings.getInt("minimumLanes"):1);
  heatCapacity=core==null?0:CoreMagnetics.thermalCapacity(segments+settings.getInt("reinforcementCount"))
      +coils.stream().mapToDouble(c->WindingGeometry.supervisorThermalCapacity(c.copperLength())).sum();
 }
 private static void validateHistory(CompoundTag h,String key){
  if(h.contains(key)&&(!h.contains(key,99)||!Double.isFinite(h.getDouble(key))))
   throw new IllegalArgumentException("invalid virtual winding history "+key);
 }
 private double leakage(Coil c){return Math.max(1e-6,core.inductance()*.005*Math.pow((double)c.turns()/coils.get(0).turns(),2));}
 private double temperature(){return ResistorPhysics.AMBIENT+thermal.retained()/heatCapacity;}
 private double copperResistance(Coil coil){
  double cold=WindingGeometry.supervisorResistance(coil.copperLength());
  return coil.thermalCopper()?cold*CableProfile.Material.COPPER.resistanceFactor(temperature()):cold;
 }
 private final class WindingPort extends EmbeddedTrapezoidalReactiveWire{
  private final Coil coil;
  private final IElectricNode terminal,returnTerminal;
  private final int slot;
  private final SignalSampler sampler=new SignalSampler();
  WindingPort(Coil coil,int slot,IElectricNode terminal,IElectricNode internal,IElectricNode returnTerminal,ReactiveCompanion.State initial){
   super(ReactiveCompanion.Kind.INDUCTOR,leakage(coil),copperResistance(coil),initial,terminal,internal,true);
   this.coil=coil;this.slot=slot;this.terminal=terminal;this.returnTerminal=returnTerminal;
  }
  void refreshCopper(){if(coil.thermalCopper())updateSeriesResistance(copperResistance(coil));}
  @Override protected void onSolved(double v,double i,double dt,ReactiveCompanion.State state){
   double heat=i*(seriesResistance()*i*dt);
   if(!Double.isFinite(copperLossJ+heat))throw new ArithmeticException("invalid winding loss ledger");
   thermal.accept(heat);copperLossJ+=heat;
   var sample=sampler.add(terminal.getVoltage()-returnTerminal.getVoltage(),getNode1()==terminal?i:-i,dt);
   if(sample!=null)readings[slot]=sample;
  }
  @Override protected void onInvalid(){sampler.reset();readings[slot]=null;}
 }
 @Override void build(EmbeddedCircuitAccess b){
  b.setTerminalCount(MAX_COILS*2);if(core==null)return;
  ports.clear();Arrays.fill(readings,null);var history=settings.getCompound("history");var ref=coils.get(0);
  var commonA=b.addInternalNode();var commonB=b.terminalNode(1);
  // The controller reserves 32 logical slots, but unused slots are never physical
  // ports. Anchor those unused rows to the common return through a finite
  // numerical resistance. With no external connection their branch current is zero.
  // This adds no earth connection and does not alter any active winding branch.
  for(int j=coils.size()*2;j<MAX_COILS*2;j++)b.connect(1e8f,b.terminalNode(j),commonB);
  magnetizing=new EmbeddedSaturableCoreWire(core,commonA,commonB){
   @Override protected void onDissipated(double joules){
    if(!Double.isFinite(magnetizingLossJ+joules))throw new ArithmeticException("invalid magnetizing loss ledger");
    thermal.accept(joules);magnetizingLossJ+=joules;
   }
  };
  magnetizing.restore(history.getDouble("flux"),history.getDouble("voltage"));b.addWire(magnetizing);
  for(int j=0;j<coils.size();j++){
   var c=coils.get(j);var a=b.terminalNode(2*j);var z=b.terminalNode(2*j+1);var inner=j==0?commonA:b.addInternalNode();
   var branch=new WindingPort(c,j,a,inner,z,new ReactiveCompanion.State(history.getDouble("v"+j),history.getDouble("i"+j)));
   ports.add(branch);b.addWire(branch);
   if(j!=0)b.couple((double)c.turns()/ref.turns()*c.sign()*ref.sign(),.001,commonA,commonB,inner,z);
  }
 }
 double energy(){
  if(core==null)return 0;var history=settings.getCompound("history");double e=magnetizing==null?core.energy(history.getDouble("flux")):magnetizing.energy();
  for(int j=0;j<coils.size();j++){double i=ports.size()>j?ports.get(j).history().current():history.getDouble("i"+j);e+=.5*leakage(coils.get(j))*i*i;}return e;
 }
 void sampleServices(int units){thermal.setServiceUnits(units);}
 @Override void endTick(long tick){thermal.advance(core!=null);for(var port:ports)port.refreshCopper();}
 @Override CompoundTag snapshot(){
  var n=settings.copy();n.putDouble("copperLossJ",copperLossJ);n.putDouble("magnetizingLossJ",magnetizingLossJ);n.put("thermalLedger",thermal.save());var h=n.getCompound("history");
  if(magnetizing!=null){h.putDouble("flux",magnetizing.fluxLinkage());h.putDouble("voltage",magnetizing.previousVoltage());}
  for(int j=0;j<ports.size();j++){var state=ports.get(j).history();h.putDouble("v"+j,state.voltage());h.putDouble("i"+j,state.current());}
  n.put("history",h);saved.put("IEDSupervisor",n);return saved.copy();
 }
 @Override CompoundTag apiPanel(){return livePanel(false);}
 @Override CompoundTag livePanel(boolean wired){
  var n=new CompoundTag();n.putString("kind","supervisor");n.putBoolean("formed",core!=null);n.putBoolean("wired",wired);n.putInt("p",settings.getInt("p"));n.putInt("s",settings.getInt("s"));n.putInt("segments",segments);n.putString("diagnosis",core==null?"No validated magnetic loop":"FORMED");n.putDouble("structureLossJ",settings.getDouble("structureLossJ"));if(settings.contains("root",4))n.putLong("root",settings.getLong("root"));if(settings.contains("selected",4))n.putLong("selected",settings.getLong("selected"));n.put("path",settings.getList("path",10).copy());n.put("reinforcements",settings.getList("reinforcements",10).copy());
  n.putDouble("copperLossJ",copperLossJ);n.putDouble("magnetizingLossJ",magnetizingLossJ);
  n.putDouble("retainedHeatJ",thermal.retained());n.putDouble("releasedHeatJ",thermal.released());n.putDouble("trackedHeatJ",thermal.accepted());n.putInt("thermalServices",core==null?0:thermal.serviceUnits());
  if(core!=null){
   n.putDouble("heatCapacity",heatCapacity);
   n.putDouble("temperature",temperature());
   n.putInt("volumeCells",settings.contains("volumeCells",99)?settings.getInt("volumeCells"):segments+settings.getInt("reinforcementCount"));
   n.putInt("supportCells",settings.getInt("supportCells"));
   n.putDouble("inductance",core.inductance());
   n.putDouble("knee",core.knee());
   n.putInt("minimumLanes",settings.contains("minimumLanes")?settings.getInt("minimumLanes"):1);
   if(settings.contains("reinforcementCount",99))n.putInt("reinforcementCount",settings.getInt("reinforcementCount"));
   if(settings.contains("magneticCycles")){
    n.putInt("magneticCycles",settings.getInt("magneticCycles"));
    n.putDouble("branchedReluctance",settings.getDouble("branchedReluctance"));
    n.putDouble("fluxAreaLanes",settings.getDouble("fluxAreaLanes"));
   }
  }
  double linkage=magnetizing==null?settings.getCompound("history").getDouble("flux"):magnetizing.fluxLinkage();
  n.putDouble("flux",core==null?0:linkage/coils.get(0).turns());n.putDouble("energy",energy());n.putBoolean("saturated",core!=null&&Math.abs(linkage)>=core.knee());
  var list=new ListTag();
  var savedCoils=settings.getList("coils",10);
  for(int j=0;j<coils.size();j++){
   var c=coils.get(j);var t=new CompoundTag();
   t.putInt("turns",c.turns());t.putInt("sign",c.sign());t.putBoolean("secondary",c.secondary());
   t.putInt("sections",c.sections());t.putInt("capacity",WindingGeometry.capacity(c.sections()));
   t.putDouble("copperResistance",copperResistance(c));
   t.putDouble("coldCopperResistance",WindingGeometry.supervisorResistance(c.copperLength()));
   t.putString("pos",net.minecraft.core.BlockPos.of(c.position()).toShortString());t.putLong("windingPos",c.position());
   t.putBoolean("customTurns",savedCoils.getCompound(j).contains("turnsOverride",99));
   if(readings[j]!=null){PanelData.putReading(t,readings[j].reading());t.putDouble("hz",readings[j].frequency());}
   list.add(t);
  }
  n.put("coils",list);return n;
 }
}
