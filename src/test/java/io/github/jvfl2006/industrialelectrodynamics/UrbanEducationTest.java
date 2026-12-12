package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class UrbanEducationTest{
 @Test void everyUrbanItemHasRuntimeGuideAndCategory(){
  Map<String,String> expected=Map.ofEntries(Map.entry("urban_street_led","urban_lamp"),Map.entry("urban_street_sodium","urban_lamp"),Map.entry("urban_floodlight","urban_lamp"),Map.entry("urban_high_bay","urban_lamp"),Map.entry("urban_ceiling_led","urban_lamp"),Map.entry("urban_tube_light","urban_lamp"),Map.entry("urban_concrete_pole","urban_structure"),Map.entry("urban_wood_pole","urban_structure"),Map.entry("urban_crossarm","urban_structure"),Map.entry("urban_street_bracket","urban_structure"),Map.entry("urban_transformer_bracket","urban_structure"),Map.entry("urban_pole_transformer_single","urban_transformer"),Map.entry("urban_pole_transformer_three","urban_transformer"),Map.entry("urban_distribution_board","urban_board"),Map.entry("urban_energy_bridge","urban_fe"));
  int count=0;
  for(var section:CreativeCatalog.Section.values())for(String id:CreativeCatalog.items(section))if(id.startsWith("urban_")){
   count++;assertEquals("ied.education.guide."+expected.get(id)+".",EducationGuide.key(id),id);
   assertSame(id.startsWith("urban_pole_transformer_")?CreativeCatalog.Section.TRANSFORMERS:id.equals("urban_energy_bridge")?CreativeCatalog.Section.CONVERSION:CreativeCatalog.Section.INFRASTRUCTURE,section,id);
  }
  assertEquals(expected.size(),count);
  assertEquals(ElectricalClass.MV,EducationGuide.acClass("urban_pole_transformer_three"));
  assertEquals(ElectricalClass.LV,EducationGuide.acClass("urban_distribution_board"));
 }
}
