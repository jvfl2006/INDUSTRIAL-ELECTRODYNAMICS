package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import net.minecraft.nbt.CompoundTag;
import static org.junit.jupiter.api.Assertions.*;
class UrbanPoleTransformerTest{
 @Test void nativePassiveDesign(){
  for(var r:UrbanPoleTransformer.Rating.values()){
   var d=r.design();assertEquals(r.phases==1?220:380,13800*d.ratio(),1);
   assertTrue(d.primaryR()>0&&d.secondaryR()>0);
   assertTrue(Double.isFinite(d.magnetizing())&&d.magnetizing()>0);
   assertEquals(r.phases==1?4:8,EmbeddedPersistentGridDevice.terminals("urban_transformer:"+r.name()));
  }
 }
 @Test void settingsChangeActualDesignAndPersist(){
  var r=UrbanPoleTransformer.Rating.THREE;var m=new UrbanPoleTransformer.Model(r,new CompoundTag());
  var cmd=new CompoundTag();cmd.putBoolean("configure",true);
  var next=new UrbanPoleTransformer.Settings(13800,220,112500,"Dy",2,true);next.write(cmd);
  var restored=new UrbanPoleTransformer.Model(r,m.reconfigured(cmd));
  assertEquals(next,restored.settings);assertNotEquals(m.design.ratio(),restored.design.ratio());
  assertEquals(220/Math.sqrt(3)/13800/1.05,restored.design.ratio(),.0004);
  assertArrayEquals(new int[]{0,1,4,7},restored.settings.ports(0,3));
  assertArrayEquals(new int[]{2,0,6,7},restored.settings.ports(2,3));
  assertEquals(112500/(Math.sqrt(3)*220),restored.settings.windingA(false,3),1e-6);
  assertEquals(next,new UrbanPoleTransformer.Model(r,restored.snapshot()).settings);
  cmd.putDouble("primaryV",Double.NaN);assertThrows(IllegalArgumentException.class,()->m.reconfigured(cmd));
 }
}
