package io.github.jvfl2006.industrialelectrodynamics.visual;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CableVisualColorTest {
 @Test void defaultAndDyedInsulatedTintsRemainVisible(){
   for(int rgb:new int[]{0x413c31,0x000000,0xff0000,0x123456,0xffffff,-1}){
     assertEquals(255,CableVisual.opaqueColor(rgb)>>>24);
     assertEquals(rgb&0xffffff,CableVisual.opaqueColor(rgb)&0xffffff);
   }
 }
}
