package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class EngineeringDisplayTest {
    @Test void displaysMagnitudeWithoutLosingSignOrRmsSemantics(){
        assertEquals("3.680 MV RMS",EngineeringDisplay.quantity(3680000,"V RMS"));
        assertEquals("-1.200 MW signed",EngineeringDisplay.quantity(-1200000,"W signed"));
        assertEquals("12.000 mA RMS",EngineeringDisplay.quantity(.012,"A RMS"));
        assertEquals("0.950",EngineeringDisplay.quantity(.95,""));
        assertEquals("-- V RMS",EngineeringDisplay.quantity(Double.NaN,"V RMS"));
    }
}
