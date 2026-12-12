package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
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
}
