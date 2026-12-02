package io.github.jvfl2006.industrialelectrodynamics.battery;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LeadAcidMaterialTest {
 @Test void billOfMaterialsAndAtomicConsumption(){
  var c=LeadAcidDesign.Case.COMPACT;var l=LeadAcidLayout.auto(LeadAcidDesign.defaults(),c,50);int[] n=LeadAcidMaterial.requirements(l,c);
  for(int v:n)assertTrue(v>0);int[] s=n.clone();s[0]--;assertThrows(IllegalArgumentException.class,()->LeadAcidMaterial.consume(s,n));assertEquals(n[0]-1,s[0]);
  int[] remainder=LeadAcidMaterial.consume(n,n);for(int v:remainder)assertEquals(0,v);
 }
 @Test void largerConstructionConsumesMoreLeadAndAcid(){
  var c=LeadAcidDesign.Case.CENTRAL;var a=LeadAcidLayout.auto(LeadAcidDesign.defaults(),c,50);var b=LeadAcidLayout.auto(new LeadAcidDesign(12,2,5,12,15,3,2,80,false),c,50);
  int[] x=LeadAcidMaterial.requirements(a,c),y=LeadAcidMaterial.requirements(b,c);
  assertTrue(y[0]>x[0]);assertTrue(y[1]>x[1]);assertTrue(y[3]>x[3]);
 }
 @Test void corruptStockRejected(){assertThrows(IllegalArgumentException.class,()->LeadAcidMaterial.restore(new int[1]));int[] s=new int[LeadAcidMaterial.values().length];s[0]=-1;assertThrows(IllegalArgumentException.class,()->LeadAcidMaterial.restore(s));}
}
