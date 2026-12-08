package io.github.jvfl2006.industrialelectrodynamics;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TwelvePulseTopologyTest {
 @Test void actualTwoBridgesAndEightExternalTerminals(){for(var k:ConverterKind.values())if(k.twelvePulse()){
     assertEquals(8,k.terminals());assertEquals(k.acRating/2,k.secondaryRating());var circuit=EmbeddedCircuitAccess.isolated(k.terminals());new EmbeddedAdvancedConverter(k,new CompoundTag()).build(circuit);
     assertEquals(12,circuit.wires().stream().filter(w->w instanceof EmbeddedPowerDiodeWire).count());assertEquals(2,circuit.internal().size());
 }}

 @Test void phaseDisplacedNativeSourcesSupplyBothBridgesAndKeepTheirPhaseAcrossReload(){
     var converter=ConverterKind.MV_RECTIFIER_12_3K3;
     var cables=new ArrayList<EmbeddedPermanentGrid.Cable>();
     for(int secondary=0;secondary<2;secondary++)for(int phase=0;phase<3;phase++){
         int port=3*secondary+phase;
         cables.add(cable(10+port,1+secondary,phase,3,port));
     }
     cables.add(cable(16,3,6,4,0));cables.add(cable(17,3,7,4,1));
     try(var grid=new EmbeddedPermanentGrid()){
         grid.importAll(List.of(device(1,"phase:SOURCE"),device(2,"phase:SOURCE"),
             device(3,"converter:"+converter.name()),load()),cables);
         var converterConfig=new CompoundTag();
         converterConfig.putDouble("volts",400);converterConfig.putDouble("hz",60);
         converterConfig.putBoolean("enabled",true);
         grid.configureFamily(id(3),converterConfig);
         grid.configureResistor(id(4),1000);
         var first=source(0);var displaced=source(30);
         grid.configureFamily(id(1),first);grid.configureFamily(id(2),displaced);
         var invalid=source(181);
         assertThrows(IllegalArgumentException.class,()->grid.configureFamily(id(2),invalid));
         grid.tick(0,128);
         assertFalse(grid.livePanel(id(1)).getBoolean("live"));assertFalse(grid.livePanel(id(2)).getBoolean("live"));
         grid.samplePhaseRedstone(id(1),true);grid.samplePhaseRedstone(id(2),true);
         for(int tick=1;tick<30;tick++)grid.tick(tick,128);
         var panel=grid.livePanel(id(3));
         assertFalse(grid.suspended(id(3)),panel.toString());
         assertFalse(panel.getBoolean("fault"),panel.toString());
         assertTrue(panel.getBoolean("measured"),panel.toString());
         assertTrue(panel.getBoolean("sameSequence"),panel.toString());
         assertEquals(30,Math.abs(panel.getDouble("phaseShift")),2);
         assertTrue(panel.getDouble("phaseShiftError")<2);
         assertTrue(panel.getDouble("secondaryFrequencyDifference")<.5);
         double input=panel.getDouble("inputJ"),output=panel.getDouble("outputJ"),loss=panel.getDouble("lossJ");
         assertTrue(output>1&&loss>0,panel.toString());
         assertEquals(input,output+loss,.005*input);
         try(var restored=EmbeddedPermanentGrid.restore(grid.save())){
             assertEquals(30,restored.livePanel(id(2)).getDouble("phase"));
             assertFalse(restored.livePanel(id(3)).contains("phaseShift"));
             restored.tick(30,128);
             assertFalse(restored.livePanel(id(2)).getBoolean("live"));
             restored.samplePhaseRedstone(id(1),true);restored.samplePhaseRedstone(id(2),true);
             for(int tick=31;tick<56;tick++)restored.tick(tick,128);
             assertEquals(30,Math.abs(restored.livePanel(id(3)).getDouble("phaseShift")),2);
             assertTrue(restored.livePanel(id(3)).getDouble("outputJ")>output);
         }
     }
 }

 private static CompoundTag source(double phase){
     var config=new CompoundTag();
     config.putDouble("volts",120);config.putDouble("hz",60);config.putDouble("phase",phase);
     config.putDouble("resistance",.05);config.putDouble("trip",100);config.putBoolean("enabled",true);config.putBoolean("redstoneStart",true);
     return config;
 }

 private static UUID id(int id){return new UUID(0,id);}
 private static EmbeddedPermanentGrid.Device device(int id,String type){
     return new EmbeddedPermanentGrid.Device(id(id),id,type,new CompoundTag());
 }
 private static EmbeddedPermanentGrid.Device load(){
     var resistor=new CompoundTag();resistor.putDouble("resistance",1000);resistor.putDouble("temperature",20);
     resistor.putDouble("damage",0);resistor.putDouble("dissipated",0);
     var state=new CompoundTag();state.put("IEDDevice",resistor);
     return new EmbeddedPermanentGrid.Device(id(4),4,"RESISTOR_BENCH",state);
 }
 private static EmbeddedPermanentGrid.Cable cable(int id,int a,int terminalA,int b,int terminalB){
     return new EmbeddedPermanentGrid.Cable(id(id),new EmbeddedPermanentGrid.Terminal(id(a),terminalA),
         new EmbeddedPermanentGrid.Terminal(id(b),terminalB),.01);
 }
}
