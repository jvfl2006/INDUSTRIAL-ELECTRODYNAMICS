package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.nbt.CompoundTag;
import io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidDesign;
import io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidLayout;
final class LeadAcidNbt {
 static final String[] KEYS={"series","parallel","positivePlates","widthCm","heightCm","thicknessMm","separatorMm","fillPercent"};
 static CompoundTag write(LeadAcidDesign d){var t=new CompoundTag();int[] v={d.series(),d.parallel(),d.positivePlates(),d.widthCm(),d.heightCm(),d.thicknessMm(),d.separatorMm(),d.fillPercent()};for(int j=0;j<KEYS.length;j++)t.putInt(KEYS[j],v[j]);t.putBoolean("reversed",d.reversed());return t;}
 static LeadAcidDesign read(CompoundTag t){for(String k:KEYS)if(!t.contains(k,3))throw new IllegalArgumentException("Missing "+k);return new LeadAcidDesign(t.getInt(KEYS[0]),t.getInt(KEYS[1]),t.getInt(KEYS[2]),t.getInt(KEYS[3]),t.getInt(KEYS[4]),t.getInt(KEYS[5]),t.getInt(KEYS[6]),t.getInt(KEYS[7]),t.getBoolean("reversed"));}
 static CompoundTag write(LeadAcidLayout layout){var t=write(layout.design());t.putInt("busbar",layout.busbarMm2());t.putIntArray("slots",layout.slots());return t;}
 static LeadAcidLayout readLayout(CompoundTag t,LeadAcidDesign.Case c){
  var d=read(t);
  if(!t.contains("slots"))return LeadAcidLayout.auto(d,c,50);
  if(!t.contains("busbar",3)||!t.contains("slots",11))throw new IllegalArgumentException("Invalid layout fields");
  return new LeadAcidLayout(d,t.getInt("busbar"),t.getIntArray("slots"));
 }
}
