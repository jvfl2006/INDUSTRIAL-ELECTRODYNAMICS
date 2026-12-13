package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import net.minecraft.nbt.CompoundTag;
/** Versioned NBT codec. The caller retains the raw tag on invalid state; never
 * silently resets a non-empty turbine to zero energy or fluid. */
public final class LeviathanStateCodec {
 private LeviathanStateCodec(){}
 public static CompoundTag write(LeviathanSimulation.Persistent s){
  var t=new CompoundTag();t.putInt("Version",1);
  var f=s.fluids();var e=s.energy();var g=s.control();
  t.putString("Inlet",f.inletGrade()==null?"":f.inletGrade().name());t.putInt("InletMb",f.inletMb());
  t.putString("Exhaust",f.exhaustGrade()==null?"":f.exhaustGrade().name());t.putInt("ExhaustMb",f.exhaustMb());t.putLong("Revision",f.revision());
  t.putDouble("Delivered",e.deliveredJ());t.putDouble("DeliveredCorrection",e.deliveredCorrection());
  t.putDouble("Rejected",e.rejectedJ());t.putDouble("RejectedCorrection",e.rejectedCorrection());
  t.putDouble("ExhaustEnergy",e.exhaustJ());t.putDouble("ExhaustCorrection",e.exhaustCorrection());t.putDouble("Kinetic",e.kineticJ());
  t.putDouble("ShaftInput",e.shaftInputJ());t.putDouble("ShaftInputCorrection",e.shaftInputCorrection());
  t.putDouble("Opening",g.opening());t.putDouble("Integral",g.integral());t.putBoolean("Tripped",s.tripped());return t;
 }
 private static SteamGrade grade(String s){return s.isEmpty()?null:SteamGrade.valueOf(s);}
 public static LeviathanSimulation.Persistent read(CompoundTag t){
  if(!t.contains("Version",3)||t.getInt("Version")!=1)throw new IllegalArgumentException("unknown Leviathan state version");
  for(String key:new String[]{"Inlet","Exhaust"})if(!t.contains(key,8))throw new IllegalArgumentException("missing "+key);
  for(String key:new String[]{"InletMb","ExhaustMb"})if(!t.contains(key,3))throw new IllegalArgumentException("missing "+key);
  if(!t.contains("Revision",4)||!t.contains("Tripped",1))throw new IllegalArgumentException("missing revision/trip");
  for(String key:new String[]{"Delivered","DeliveredCorrection","Rejected","RejectedCorrection","ExhaustEnergy","ExhaustCorrection","Kinetic","Opening","Integral"})if(!t.contains(key,6))throw new IllegalArgumentException("missing "+key);
  var f=new LeviathanSteamCircuit.Snapshot(grade(t.getString("Inlet")),t.getInt("InletMb"),grade(t.getString("Exhaust")),t.getInt("ExhaustMb"),t.getLong("Revision"));
  var e=new LeviathanWorkLedger.Persistent(t.getDouble("Delivered"),t.getDouble("DeliveredCorrection"),t.getDouble("Rejected"),t.getDouble("RejectedCorrection"),t.getDouble("ExhaustEnergy"),t.getDouble("ExhaustCorrection"),t.getDouble("Kinetic"),t.getDouble("ShaftInput"),t.getDouble("ShaftInputCorrection"));
  var g=new LeviathanGovernor.State(t.getDouble("Opening"),t.getDouble("Integral"));
  return new LeviathanSimulation.Persistent(f,e,g,t.getBoolean("Tripped"));
 }
}
