package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import static org.junit.jupiter.api.Assertions.*;
class UrbanDistributionBoardTest{
 @Test void stableIdentityAndIndependentCircuits(){
  var b=UUID.randomUUID();var l=UUID.randomUUID();assertNotEquals(UrbanDistributionBoard.linkId(b,l,0),UrbanDistributionBoard.linkId(b,l,1));
  assertEquals(10,EmbeddedPersistentGridDevice.terminals(UrbanDistributionBoard.TYPE));
  var m=new UrbanDistributionBoard.Model(new CompoundTag());var t=new CompoundTag();t.putInt("circuit",2);t.putBoolean("enabled",true);t.putBoolean("reset",false);t.putDouble("limit",16);m.configurePanel(t);
  var restored=new UrbanDistributionBoard.Model(m.snapshot());assertTrue(restored.enabled[2]);assertFalse(restored.enabled[0]);assertEquals(16,restored.limit[2]);
  t.putDouble("limit",Double.NaN);assertThrows(IllegalArgumentException.class,()->m.configurePanel(t));
 }
}
