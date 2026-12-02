package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.nbt.CompoundTag;
import io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidDesign;
final class LeadAcidNbt {
 static final String[] KEYS={"series","parallel","positivePlates","widthCm","heightCm","thicknessMm","separatorMm","fillPercent"};
 static CompoundTag write(LeadAcidDesign d){var t=new CompoundTag();int[] v={d.series(),d.parallel(),d.positivePlates(),d.widthCm(),d.heightCm(),d.thicknessMm(),d.separatorMm(),d.fillPercent()};for(int j=0;j<KEYS.length;j++)t.putInt(KEYS[j],v[j]);t.putBoolean("reversed",d.reversed());return t;}
 static LeadAcidDesign read(CompoundTag t){for(String k:KEYS)if(!t.contains(k,3))throw new IllegalArgumentException("Missing "+k);return new LeadAcidDesign(t.getInt(KEYS[0]),t.getInt(KEYS[1]),t.getInt(KEYS[2]),t.getInt(KEYS[3]),t.getInt(KEYS[4]),t.getInt(KEYS[5]),t.getInt(KEYS[6]),t.getInt(KEYS[7]),t.getBoolean("reversed"));}
}
