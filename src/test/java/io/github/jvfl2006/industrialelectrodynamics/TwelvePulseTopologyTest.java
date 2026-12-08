package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.nbt.CompoundTag;import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TwelvePulseTopologyTest {
 @Test void actualTwoBridgesAndEightExternalTerminals(){for(var k:ConverterKind.values())if(k.twelvePulse()){
     assertEquals(8,k.terminals());assertEquals(k.acRating/2,k.secondaryRating());var circuit=EmbeddedCircuitAccess.isolated(k.terminals());new EmbeddedAdvancedConverter(k,new CompoundTag()).build(circuit);
     assertEquals(12,circuit.wires().stream().filter(w->w instanceof EmbeddedPowerDiodeWire).count());assertEquals(2,circuit.internal().size());
 }}
}
