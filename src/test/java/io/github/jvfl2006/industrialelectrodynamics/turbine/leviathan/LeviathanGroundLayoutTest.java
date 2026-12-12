package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
class LeviathanGroundLayoutTest{
 @Test void groundCabinetNeverConflictsWithStructureAndLegacyRemainsStable(){
  for(int q=0;q<4;q++){
   var origin=LeviathanBlueprint.origin(q,true);
   assertEquals(0,origin.y());
   var required=LeviathanBlueprint.required(q,true);var proxies=LeviathanBlueprint.proxies(q,true);
   var unique=new HashSet<LeviathanBlueprint.Cell>();
   for(var r:required){assertTrue(unique.add(r.cell()));if(r.part()==LeviathanBlueprint.Part.SUPERVISOR)assertEquals(origin,r.cell());}
   for(var p:proxies)assertTrue(unique.add(p));
   assertTrue(unique.contains(LeviathanBlueprint.origin(q,false)));
   assertEquals(LeviathanBlueprint.required(q).size(),required.size());
   assertTrue(LeviathanBlueprint.required(q).stream().anyMatch(r->r.part()==LeviathanBlueprint.Part.SUPERVISOR&&r.cell().y()==1));
  }
 }
}
