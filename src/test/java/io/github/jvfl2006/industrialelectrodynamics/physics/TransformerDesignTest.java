package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TransformerDesignTest{
 @Test void ratioAndFlux(){var d=TransformerDesign.compact(200,100);assertEquals(.5,d.ratio(),1e-12);assertEquals(24/(4.44*60*200*.0015),d.peakFluxDensity(24,60),1e-12);assertTrue(d.primaryR()>0);assertTrue(d.secondaryLeakage()>0);}
 @Test void turnsAndPath(){var a=TransformerDesign.modular(100,100,12);var b=TransformerDesign.modular(200,100,12);var c=TransformerDesign.modular(100,100,24);assertEquals(4*a.magnetizing(),b.magnetizing(),1e-12);assertEquals(a.magnetizing()/2,c.magnetizing(),1e-12);assertEquals(2*a.primaryR(),b.primaryR(),1e-12);}
}
