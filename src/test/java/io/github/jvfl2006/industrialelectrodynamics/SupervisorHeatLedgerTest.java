package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SupervisorHeatLedgerTest {
    @Test void heatIsTransferredNotDuplicatedAndSurvivesReload(){
        var h=new SupervisorHeatLedger(new CompoundTag());h.accept(100);
        h.advance();assertTrue(h.retained()<100);assertTrue(h.released()>0);
        var copy=new SupervisorHeatLedger(h.save());
        assertEquals(h.retained(),copy.retained());assertEquals(h.released(),copy.released());
        for(int i=0;i<2000;i++)copy.advance();
        assertEquals(100,copy.accepted());assertEquals(100,copy.retained()+copy.released(),1e-8);
        assertTrue(copy.retained()<h.retained());
        assertThrows(IllegalArgumentException.class,()->copy.accept(Double.NaN));
        var bad=copy.save();bad.putDouble("released",200);
        assertThrows(IllegalArgumentException.class,()->new SupervisorHeatLedger(bad));
    }
}
