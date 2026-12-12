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
 record Coil(int turns,int sign,boolean secondary,int sections,long position,double copperLength,boolean thermalCopper,int capacity,double conductorMm2){
  Coil {if(turns<10||turns>capacity||(sign!=1&&sign!=-1)||sections<1||sections>CoreMagnetics.MAX_SEGMENTS)throw new IllegalArgumentException("invalid winding");}
 }
 private double copperLossJ,magnetizingLossJ,laminationLossJ;
 private final double heatCapacity;
 private final boolean metricGeometry;
 private final SupervisorHeatLedger thermal;
 final List<Coil> coils;final int segments;private final CoreMagnetics core;
 private final CompoundTag settings;
 private final double insulationLimit;
 private final ElectricalClass[] windingClasses;
 private final double[] windingLimits;
 private int tripWinding=-1;
 private final boolean insulationTripped;
 private boolean insulationTripPending;
 private double insulationPeak,tickPeak;
 private final List<CoreMagnetics> cores;
 private final int[] pathByCoil,referenceByPath;
 private final double[][] coupledCoefficients;
 private final List<EmbeddedSaturableCoreWire> magnetizing=new ArrayList<>();
 private final List<WindingPort> ports=new ArrayList<>();
 private final SignalSampler.Snapshot[] readings=new SignalSampler.Snapshot[MAX_COILS];
 EmbeddedSupervisorDevice(CompoundTag state){
  super(state);settings=saved.getCompound("IEDSupervisor");
  int scale=settings.getInt("geometryScale");
  if(settings.contains("geometryScale")&&(!settings.contains("geometryScale",3)||scale!=1))throw new IllegalArgumentException("invalid supervisor geometry scale");
  metricGeometry=scale==1;
  var family=SupervisorAssemblyClass.saved(saved,settings);
  double legacyLimit=family==null?0:family.gameInsulationPeak();
  
  insulationPeak=settings.getDouble("insulationPeak");
  if(!Double.isFinite(insulationPeak)||insulationPeak<0)
   throw new IllegalArgumentException("invalid virtual insulation state");
  SupervisorSettings.validate(settings);
  SupervisorVolumeMetadata.validate(settings);
  copperLossJ=settings.contains("copperLossJ")?number(settings,"copperLossJ"):0;
  magnetizingLossJ=settings.contains("magnetizingLossJ")?number(settings,"magnetizingLossJ"):0;
  laminationLossJ=settings.contains("laminationLossJ")?number(settings,"laminationLossJ"):0;
  if(laminationLossJ<0||laminationLossJ>magnetizingLossJ+1e-6)throw new IllegalArgumentException("invalid core loss breakdown");
  if(copperLossJ<0||magnetizingLossJ<0)throw new IllegalArgumentException("invalid supervisor losses");
  thermal=SupervisorHeatLedger.restoreForSupervisor(settings.getCompound("thermalLedger"));
   insulationTripped=settings.getBoolean("insulationTripped")||thermal.faulted();
  int p=settings.getInt("p"),s=settings.getInt("s");if(p<10||p>WindingGeometry.MAX_TURNS||s<10||s>WindingGeometry.MAX_TURNS)throw new IllegalArgumentException("invalid supervisor turns");
  segments=settings.getInt("segments");var parsed=new ArrayList<Coil>();var tags=settings.getList("coils",10);
  if(tags.size()>MAX_COILS)throw new IllegalArgumentException("too many windings");
  var positions=new HashSet<Long>();int sections=0;
  for(int i=0;i<tags.size();i++){
   var n=tags.getCompound(i);
   int turns=NativeWindingTopology.configuredTurns(settings,n),windingSections=n.getInt("sections");
   var lanes=n.getIntArray("windingLanes");
   if(n.contains("windingLanes")&&lanes.length!=windingSections)throw new IllegalArgumentException("invalid winding geometry payload");
   int capacity=NativeWindingTopology.capacity(n);
   double length=WindingGeometry.volumeCopperLength(turns,windingSections,lanes,n.getIntArray("windingCells"),metricGeometry);
   double area=WindingGeometry.windingAreaMm2(n.contains("conductorMm2",99)?number(n,"conductorMm2"):6,length,capacity/WindingGeometry.CAPACITY_PER_SECTION,metricGeometry);
   var c=new Coil(turns,n.getInt("sign"),n.getBoolean("secondary"),windingSections,n.getLong("pos"),length,lanes.length!=0,capacity,area);
   if(!positions.add(c.position()))throw new IllegalArgumentException("duplicate winding");
   sections+=c.sections();parsed.add(c);
  }
  coils=List.copyOf(parsed);
  windingClasses=new ElectricalClass[coils.size()];windingLimits=new double[coils.size()];
  double largest=coils.isEmpty()?legacyLimit:0;
  for(int j=0;j<coils.size();j++){
   var winding=tags.getCompound(j);
   if(winding.contains("insulationClass")&&!winding.contains("insulationClass",8))throw new IllegalArgumentException("invalid winding insulation class");
   var c=winding.contains("insulationClass",8)?ElectricalClass.valueOf(winding.getString("insulationClass")):family==null?null:family.defaultInsulation();
   windingClasses[j]=c;windingLimits[j]=c==null?0:c.withstandPeak;largest=Math.max(largest,windingLimits[j]);
  }
  insulationLimit=largest;
  if(insulationTripped&&insulationLimit<=0)throw new IllegalArgumentException("invalid latched insulation state");
  if(settings.contains("insulationTripWinding",3))tripWinding=settings.getInt("insulationTripWinding");
  if(settings.contains("history")&&!settings.contains("history",10))throw new IllegalArgumentException("invalid virtual winding history");
  var h=settings.getCompound("history");
  for(String key:List.of("flux","voltage"))validateHistory(h,key);
  for(int j=0;j<coils.size();j++){validateHistory(h,"v"+j);validateHistory(h,"i"+j);}
  if(!coils.isEmpty()&&(segments<8||segments>CoreMagnetics.MAX_SEGMENTS||sections>segments||coils.stream().allMatch(Coil::secondary)||coils.stream().noneMatch(Coil::secondary)))throw new IllegalArgumentException("invalid supervisor core");
  if(settings.getBoolean("formed")!=!coils.isEmpty())throw new IllegalArgumentException("inconsistent supervisor formation");
  pathByCoil=new int[coils.size()];
  if(settings.contains("coupledModes")){
   if(coils.isEmpty()||settings.contains("independentPaths")||settings.contains("magneticCycles")||!settings.contains("coupledModes",9))
    throw new IllegalArgumentException("invalid coupled game modes");
   var modes=settings.getList("coupledModes",10);
   if(modes.size()<2||modes.size()>coils.size())throw new IllegalArgumentException("invalid coupled game mode count");
   coupledCoefficients=new double[modes.size()][coils.size()];
   referenceByPath=new int[modes.size()];Arrays.fill(pathByCoil,-1);
   var models=new ArrayList<CoreMagnetics>();
   for(int j=0;j<modes.size();j++){
    var mode=modes.getCompound(j);var coefficients=mode.getList("coefficients",6);
    if(coefficients.size()!=coils.size()||!mode.contains("reluctance",6)||!mode.contains("area",6))
     throw new IllegalArgumentException("invalid coupled game mode metadata");
    int ref=-1;
    for(int k=0;k<coils.size();k++){
     double c=coefficients.getDouble(k);
     if(!Double.isFinite(c)||Math.abs(c)>1||c!=0&&Math.abs(c)<1e-8)throw new IllegalArgumentException("invalid game mode coefficient");
     coupledCoefficients[j][k]=c;
     if(c!=0){
      if(pathByCoil[k]<0)pathByCoil[k]=j;
      if(ref<0||Math.abs(c)>Math.abs(coupledCoefficients[j][ref]))ref=k;
     }
    }
    if(ref<0)throw new IllegalArgumentException("empty game magnetic mode");
    referenceByPath[j]=ref;
    models.add(CoreMagnetics.forEquivalentPath(coils.get(ref).turns(),mode.getDouble("reluctance"),mode.getDouble("area"),metricGeometry));
   }
   if(Arrays.stream(pathByCoil).anyMatch(i->i<0))throw new IllegalArgumentException("unassigned game winding");
   cores=List.copyOf(models);core=cores.get(0);
  }else if(settings.contains("independentPaths")){
   coupledCoefficients=null;
   if(coils.isEmpty()||settings.contains("magneticCycles")||!settings.contains("independentPaths",9))throw new IllegalArgumentException("invalid independent game paths");
   var paths=settings.getList("independentPaths",10);
   if(paths.size()<2||paths.size()>coils.size()/2)throw new IllegalArgumentException("invalid independent path count");
   referenceByPath=new int[paths.size()];Arrays.fill(pathByCoil,-1);
   var models=new ArrayList<CoreMagnetics>();
   for(int j=0;j<paths.size();j++){
    var path=paths.getCompound(j);var slots=path.getIntArray("slots");
    if(slots.length<2||!path.contains("slots",11)||!path.contains("reluctance",6)||!path.contains("area",6))
     throw new IllegalArgumentException("invalid game path metadata");
    int ref=slots[0];boolean primary=false,secondary=false;int previous=-1;
    for(int slot:slots){
     if(slot<=previous||slot>=coils.size()||pathByCoil[slot]!=-1)throw new IllegalArgumentException("duplicate or invalid game winding path");
     pathByCoil[slot]=j;previous=slot;primary|=!coils.get(slot).secondary();secondary|=coils.get(slot).secondary();
    }
    if(!primary||!secondary||j>0&&ref<=referenceByPath[j-1])throw new IllegalArgumentException("invalid game path winding groups");
    referenceByPath[j]=ref;
    models.add(CoreMagnetics.forEquivalentPath(coils.get(ref).turns(),path.getDouble("reluctance"),path.getDouble("area"),metricGeometry));
   }
   if(Arrays.stream(pathByCoil).anyMatch(i->i<0))throw new IllegalArgumentException("unassigned game winding");
   cores=List.copyOf(models);core=cores.get(0);
  }else{
   coupledCoefficients=null;
   referenceByPath=coils.isEmpty()?new int[0]:new int[]{0};
   if(coils.isEmpty())core=null;
   else if(settings.contains("magneticCycles"))core=CoreMagnetics.forEquivalentPath(coils.get(0).turns(),
       settings.getDouble("branchedReluctance"),settings.getDouble("fluxAreaLanes"),metricGeometry);
   else core=CoreMagnetics.forCore(coils.get(0).turns(),segments,
       settings.contains("effectiveSegments")?settings.getDouble("effectiveSegments"):segments,
       settings.contains("minimumLanes")?settings.getInt("minimumLanes"):1,metricGeometry);
   cores=core==null?List.of():List.of(core);
  }
  for(int j=1;j<cores.size();j++){validateHistory(h,historyKey("flux",j));validateHistory(h,historyKey("voltage",j));}
  heatCapacity=core==null?0:CoreMagnetics.thermalCapacity(segments+settings.getInt("reinforcementCount"),metricGeometry,settings.getInt("solidCoreCells"))
      +coils.stream().mapToDouble(c->WindingGeometry.supervisorThermalCapacity(c.copperLength(),c.conductorMm2())).sum();
 }
 private static void validateHistory(CompoundTag h,String key){
  if(h.contains(key)&&(!h.contains(key,99)||!Double.isFinite(h.getDouble(key))))
   throw new IllegalArgumentException("invalid virtual winding history "+key);
 }
 private static String historyKey(String key,int path){return path==0?key:key+path;}
 private double modeRatio(int mode,int slot){
  return coupledCoefficients[mode][slot]*(double)coils.get(slot).turns()/coils.get(referenceByPath[mode]).turns();
 }
 private double leakage(int slot){
  if(coupledCoefficients!=null){
   double sum=0;for(int j=0;j<cores.size();j++){double ratio=modeRatio(j,slot);sum+=ratio*ratio*cores.get(j).inductance();}
   return Math.max(1e-6,sum*.005);
  }
  int path=pathByCoil[slot];var c=coils.get(slot);var ref=coils.get(referenceByPath[path]);
  return Math.max(1e-6,cores.get(path).inductance()*.005*Math.pow((double)c.turns()/ref.turns(),2));
 }
 private double temperature(){return ResistorPhysics.AMBIENT+thermal.retained()/heatCapacity;}
 private double copperResistance(Coil coil){
  double cold=WindingGeometry.supervisorResistance(coil.copperLength(),coil.conductorMm2());
  return coil.thermalCopper()?cold*CableProfile.Material.COPPER.resistanceFactor(temperature()):cold;
 }
 private final class WindingPort extends EmbeddedTrapezoidalReactiveWire{
  private final Coil coil;
  private final IElectricNode terminal,returnTerminal;
  private final int slot;
  private final SignalSampler sampler=new SignalSampler();
  WindingPort(Coil coil,int slot,IElectricNode terminal,IElectricNode internal,IElectricNode returnTerminal,ReactiveCompanion.State initial){
   super(ReactiveCompanion.Kind.INDUCTOR,leakage(slot),copperResistance(coil),initial,terminal,internal,true);
   this.coil=coil;this.slot=slot;this.terminal=terminal;this.returnTerminal=returnTerminal;
  }
  void refreshCopper(){if(coil.thermalCopper())updateSeriesResistance(copperResistance(coil));}
  @Override protected void onSolved(double v,double i,double dt,ReactiveCompanion.State state){
   double heat=i*(seriesResistance()*i*dt);
   if(!Double.isFinite(copperLossJ+heat))throw new ArithmeticException("invalid winding loss ledger");
   thermal.accept(heat);copperLossJ+=heat;
   double portVoltage=terminal.getVoltage()-returnTerminal.getVoltage();
   if(!Double.isFinite(portVoltage))throw new ArithmeticException("invalid virtual winding voltage");
   tickPeak=Math.max(tickPeak,Math.abs(portVoltage));
   if(windingLimits[slot]>0&&Math.abs(portVoltage)>windingLimits[slot]){
    if(!insulationTripPending)tripWinding=slot;
    insulationTripPending=true;
   }
   var sample=sampler.add(portVoltage,getNode1()==terminal?i:-i,dt);
   if(sample!=null)readings[slot]=sample;
  }
  @Override protected void onInvalid(){sampler.reset();readings[slot]=null;}
 }
 @Override void build(EmbeddedCircuitAccess b){
  b.setTerminalCount(MAX_COILS*2);if(core==null)return;
  if(insulationTripped){
   // The tripped game transformer has no magnetic coupling or winding
   // branches. Reference each otherwise disconnected return to a common
   // floating numerical reference, as for the existing unused slots.
   // This is not a conductive short or an earth connection.
   var reference=b.terminalNode(1);
   for(int j=1;j<coils.size();j++)b.connect(1e8,b.terminalNode(2*j+1),reference);
   for(int j=coils.size()*2;j<MAX_COILS*2;j++)b.connect(1e8,b.terminalNode(j),reference);
   return;
  }
  ports.clear();magnetizing.clear();Arrays.fill(readings,null);var history=settings.getCompound("history");
  var commonA=new IElectricNode[cores.size()];var commonB=new IElectricNode[cores.size()];
  for(int j=0;j<cores.size();j++){
   commonA[j]=b.addInternalNode();commonB[j]=b.terminalNode(2*referenceByPath[j]+1);
  }
  // The controller reserves 32 logical slots, but unused slots are never physical
  // ports. Anchor those unused rows to the common return through a finite
  // numerical resistance. With no external connection their branch current is zero.
  // This adds no earth connection and does not alter any active winding branch.
  for(int j=coils.size()*2;j<MAX_COILS*2;j++)b.connect(1e8f,b.terminalNode(j),commonB[0]);
  for(int j=0;j<cores.size();j++){
   var wire=new EmbeddedSaturableCoreWire(cores.get(j),commonA[j],commonB[j]){
    @Override protected void onDissipated(double joules){
     if(!Double.isFinite(magnetizingLossJ+joules))throw new ArithmeticException("invalid magnetizing loss ledger");
     thermal.accept(joules);magnetizingLossJ+=joules;
    }
   };
   wire.restore(history.getDouble(historyKey("flux",j)),history.getDouble(historyKey("voltage",j)));
   magnetizing.add(wire);b.addWire(wire);
   if(metricGeometry){
    double mass=CoreMagnetics.thermalCapacity(segments+settings.getInt("reinforcementCount"),true,settings.getInt("solidCoreCells"))/450/cores.size();
    var loss=new LaminatedCoreLoss(mass,cores.get(j).knee()/CoreMagnetics.SATURATION_TESLA);
    b.addWire(new EmbeddedLaminatedCoreLossWire(loss,wire,commonA[j],commonB[j],heat->{
     if(!Double.isFinite(magnetizingLossJ+heat)||!Double.isFinite(laminationLossJ+heat))throw new ArithmeticException("invalid lamination loss ledger");
     thermal.accept(heat);magnetizingLossJ+=heat;laminationLossJ+=heat;
    }));
   }
  }
  for(int j=0;j<coils.size();j++){
   int path=pathByCoil[j],reference=referenceByPath[path];var ref=coils.get(reference);
   var c=coils.get(j);var a=b.terminalNode(2*j);var z=b.terminalNode(2*j+1);var inner=coupledCoefficients==null&&j==reference?commonA[path]:b.addInternalNode();
   var branch=new WindingPort(c,j,a,inner,z,new ReactiveCompanion.State(history.getDouble("v"+j),history.getDouble("i"+j)));
   ports.add(branch);b.addWire(branch);
   if(coupledCoefficients!=null){
    int remaining=0;for(int k=0;k<cores.size();k++)if(coupledCoefficients[k][j]!=0)remaining++;
    var from=inner;
    for(int k=0;k<cores.size();k++)if(coupledCoefficients[k][j]!=0){
     var to=--remaining==0?z:b.addInternalNode();
     b.couple(modeRatio(k,j),.001,commonA[k],commonB[k],from,to);from=to;
    }
   }else if(j!=reference)b.couple((double)c.turns()/ref.turns()*c.sign()*ref.sign(),.001,commonA[path],commonB[path],inner,z);
  }
 }

 String timelineSample(){
  var s=new StringBuilder("energy_J=").append(energy()).append(" copper_loss_J=").append(copperLossJ)
    .append(" core_loss_J=").append(magnetizingLossJ).append(" lamination_loss_J=").append(laminationLossJ).append(" temperature_C=").append(temperature())
    .append(" insulation_tripped=").append(insulationTripped).append(" trip_pending=").append(insulationTripPending);
  for(int j=0;j<ports.size();j++){
   var w=ports.get(j);var c=coils.get(j);
   s.append(" winding").append(j).append("_turns=").append(c.turns()).append(" winding").append(j).append("_secondary=").append(c.secondary())
    .append(" winding").append(j).append("_V=").append(w.terminal.getVoltage()-w.returnTerminal.getVoltage())
    .append(" winding").append(j).append("_A=").append(w.getNode1()==w.terminal?w.current():-w.current())
    .append(" winding").append(j).append("_integration_error_J=").append(w.stepEnergyResidual())
    .append(" winding").append(j).append("_numerical_loss_J=").append(w.stepNumericalLoss())
    .append(" winding").append(j).append("_backward_euler=").append(w.usesBackwardEuler());
  }
  for(int j=0;j<magnetizing.size();j++){
   double linkage=magnetizing.get(j).fluxLinkage();
   s.append(" core").append(j).append("_flux_Wb=").append(linkage/coils.get(referenceByPath[j]).turns())
    .append(" core").append(j).append("_saturated=").append(Math.abs(linkage)>=cores.get(j).knee())
    .append(" core").append(j).append("_integration_error_J=").append(magnetizing.get(j).stepEnergyResidual())
    .append(" core").append(j).append("_numerical_loss_J=").append(magnetizing.get(j).stepNumericalLoss())
    .append(" core").append(j).append("_backward_euler=").append(magnetizing.get(j).usesBackwardEuler());
  }return s.toString();
 }
 double energy(){
  if(core==null||insulationTripped)return 0;var history=settings.getCompound("history");double e=0;
  for(int j=0;j<cores.size();j++)e+=magnetizing.size()>j?magnetizing.get(j).energy():cores.get(j).energy(history.getDouble(historyKey("flux",j)));
  for(int j=0;j<coils.size();j++){double i=ports.size()>j?ports.get(j).history().current():history.getDouble("i"+j);e+=.5*leakage(j)*i*i;}return e;
 }
 void sampleServices(int units){thermal.setServiceUnits(units);}
 @Override void endTick(long tick){
  if(!insulationTripped){insulationPeak=tickPeak;tickPeak=0;}
  thermal.advance(core!=null);for(var port:ports)port.refreshCopper();
 }
 boolean insulationTripPending(){return insulationTripPending&&!insulationTripped&&core!=null;}
 CompoundTag tripInsulation(){
  if(!insulationTripPending())throw new IllegalStateException("no virtual insulation trip");
  var root=snapshot();var n=root.getCompound("IEDSupervisor");
  double loss=n.getDouble("structureLossJ")+energy();
  if(!Double.isFinite(loss))throw new ArithmeticException("invalid virtual trip energy");
  n.putDouble("structureLossJ",loss);n.remove("history");n.putBoolean("insulationTripped",true);n.putInt("insulationTripWinding",tripWinding);
  return root;
 }
 @Override CompoundTag snapshot(){
  var n=settings.copy();n.putDouble("insulationPeak",insulationPeak);n.putDouble("copperLossJ",copperLossJ);n.putDouble("magnetizingLossJ",magnetizingLossJ);n.putDouble("laminationLossJ",laminationLossJ);n.put("thermalLedger",thermal.save());var h=n.getCompound("history");
  for(int j=0;j<magnetizing.size();j++){var wire=magnetizing.get(j);h.putDouble(historyKey("flux",j),wire.fluxLinkage());h.putDouble(historyKey("voltage",j),wire.previousVoltage());}
  for(int j=0;j<ports.size();j++){var state=ports.get(j).history();h.putDouble("v"+j,state.voltage());h.putDouble("i"+j,state.current());}
  n.put("history",h);saved.put("IEDSupervisor",n);return saved.copy();
 }
 @Override CompoundTag apiPanel(){return livePanel(false);}
 @Override CompoundTag livePanel(boolean wired){
  var n=new CompoundTag();n.putString("kind","supervisor");n.putBoolean("formed",core!=null);n.putBoolean("wired",wired);n.putInt("p",settings.getInt("p"));n.putInt("s",settings.getInt("s"));n.putInt("segments",segments);n.putString("diagnosis",thermal.faulted()?"Thermal ledger fault - supervisor isolated":core==null?"No validated magnetic loop":"FORMED");n.putBoolean("thermalLedgerFault",thermal.faulted());n.putDouble("structureLossJ",settings.getDouble("structureLossJ"));if(settings.contains("root",4))n.putLong("root",settings.getLong("root"));if(settings.contains("selected",4))n.putLong("selected",settings.getLong("selected"));n.put("path",settings.getList("path",10).copy());n.put("reinforcements",settings.getList("reinforcements",10).copy());n.put("windingExtensions",settings.getList("windingExtensions",10).copy());
  n.putDouble("insulationLimit",insulationLimit);n.putDouble("insulationPeak",insulationPeak);n.putBoolean("insulationTripped",insulationTripped);n.putInt("insulationTripWinding",tripWinding);
  n.putDouble("copperLossJ",copperLossJ);n.putDouble("magnetizingLossJ",magnetizingLossJ);n.putDouble("laminationLossJ",laminationLossJ);
  n.putDouble("retainedHeatJ",thermal.retained());n.putDouble("releasedHeatJ",thermal.released());n.putDouble("trackedHeatJ",thermal.accepted());n.putInt("thermalServices",core==null?0:thermal.serviceUnits());
  if(core!=null){
   n.putInt("geometryScale",metricGeometry?1:0);
   n.putInt("solidCoreCells",settings.getInt("solidCoreCells"));
   n.putDouble("heatCapacity",heatCapacity);
   n.putDouble("temperature",temperature());
   n.putInt("volumeCells",settings.contains("volumeCells",99)?settings.getInt("volumeCells"):segments+settings.getInt("reinforcementCount"));
   n.putInt("supportCells",settings.getInt("supportCells"));n.putInt("activeOuterCells",settings.getInt("activeOuterCells"));
   if(cores.size()==1){n.putDouble("inductance",core.inductance());n.putDouble("knee",core.knee());}
   n.putInt("minimumLanes",settings.contains("minimumLanes")?settings.getInt("minimumLanes"):1);
   if(settings.contains("reinforcementCount",99))n.putInt("reinforcementCount",settings.getInt("reinforcementCount"));
   if(settings.contains("magneticCycles")){
    n.putInt("magneticCycles",settings.getInt("magneticCycles"));
    n.putDouble("branchedReluctance",settings.getDouble("branchedReluctance"));
    n.putDouble("fluxAreaLanes",settings.getDouble("fluxAreaLanes"));
   }
  }
  boolean saturated=false;var magneticPaths=new ListTag();
  for(int j=0;j<cores.size();j++){
   var model=cores.get(j);
   double linkage=magnetizing.size()>j?magnetizing.get(j).fluxLinkage():settings.getCompound("history").getDouble(historyKey("flux",j));
   var path=new CompoundTag();path.putDouble("flux",linkage/coils.get(referenceByPath[j]).turns());
   path.putDouble("energy",model.energy(linkage));path.putDouble("inductance",model.inductance());path.putDouble("knee",model.knee());
   path.putBoolean("saturated",Math.abs(linkage)>=model.knee());saturated|=path.getBoolean("saturated");magneticPaths.add(path);
  }
  n.putInt("magneticPathCount",cores.size());n.putBoolean("coupledModes",coupledCoefficients!=null);
  if(cores.size()>1)n.put("magneticPaths",magneticPaths);
  else n.putDouble("flux",core==null?0:magneticPaths.getCompound(0).getDouble("flux"));
  n.putDouble("energy",energy());n.putBoolean("saturated",saturated);
  var list=new ListTag();
  var savedCoils=settings.getList("coils",10);
  for(int j=0;j<coils.size();j++){
   var c=coils.get(j);var t=new CompoundTag();
   t.putInt("turns",c.turns());t.putInt("sign",c.sign());t.putBoolean("secondary",c.secondary());t.putInt("magneticPath",pathByCoil[j]);
   if(coupledCoefficients!=null){
    int count=0;for(var mode:coupledCoefficients)if(mode[j]!=0)count++;
    t.putInt("magneticModeCount",count);
   }
   t.putInt("sections",c.sections());t.putInt("capacity",c.capacity());t.putInt("windingCells",c.capacity()/WindingGeometry.CAPACITY_PER_SECTION);
   t.putDouble("conductorMm2",c.conductorMm2());t.putDouble("maxConductorMm2",WindingGeometry.maxCopperAreaMm2(c.copperLength(),c.capacity()/WindingGeometry.CAPACITY_PER_SECTION,metricGeometry));
   t.putDouble("copperResistance",copperResistance(c));
   t.putDouble("coldCopperResistance",WindingGeometry.supervisorResistance(c.copperLength(),c.conductorMm2()));
   t.putString("pos",net.minecraft.core.BlockPos.of(c.position()).toShortString());t.putLong("windingPos",c.position());
   t.putBoolean("customTurns",savedCoils.getCompound(j).contains("turnsOverride",99));
   if(windingClasses[j]!=null)t.putString("insulationClass",windingClasses[j].name());t.putDouble("insulationLimit",windingLimits[j]);
   if(readings[j]!=null){PanelData.putReading(t,readings[j].reading());t.putDouble("hz",readings[j].frequency());}
   list.add(t);
  }
  n.put("coils",list);return n;
 }
}
