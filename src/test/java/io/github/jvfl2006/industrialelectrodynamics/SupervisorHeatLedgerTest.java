package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SupervisorHeatLedgerTest {
    @Test void virtualServiceOnlyTransfersAlreadyRecordedHeat(){
        var passive=new SupervisorHeatLedger(new CompoundTag());passive.accept(100);
        var serviced=new SupervisorHeatLedger(passive.save());serviced.setServiceUnits(2);
        var unformed=new SupervisorHeatLedger(serviced.save());
        passive.advance();serviced.advance();unformed.advance(false);
        assertTrue(serviced.retained()<passive.retained());
        assertEquals(passive.retained(),unformed.retained());
        assertEquals(100,serviced.retained()+serviced.released(),1e-8);
        assertEquals(2,new SupervisorHeatLedger(serviced.save()).serviceUnits());
        assertThrows(IllegalArgumentException.class,()->serviced.setServiceUnits(5));
    }
    @Test void heatIsTransferredNotDuplicatedAndSurvivesReload(){
        var h=new SupervisorHeatLedger(new CompoundTag());h.accept(100);
        h.advance();assertTrue(h.retained()<100);assertTrue(h.released()>0);
        var copy=new SupervisorHeatLedger(h.save());
        assertEquals(h.retained(),copy.retained());assertEquals(h.released(),copy.released());
        for(int i=0;i<2000;i++)copy.advance();
        assertEquals(100,copy.accepted(),1e-10);assertEquals(100,copy.retained()+copy.released(),1e-8);
        assertTrue(copy.retained()<h.retained());
        assertThrows(ArithmeticException.class,()->copy.accept(Double.NaN));
        var bad=copy.save();bad.putDouble("released",200);
        assertThrows(IllegalArgumentException.class,()->new SupervisorHeatLedger(bad));
    }

    @Test void oldIndustrialDriftIsMigratedWithoutDiscardingEitherReservoir(){
        var legacy=new CompoundTag();
        legacy.putDouble("accepted",1e12);
        legacy.putDouble("retained",.24949999999996558);
        legacy.putDouble("released",1000000000099.751);
        legacy.putInt("serviceUnits",2);
        var fixed=new SupervisorHeatLedger(legacy);
        assertEquals(legacy.getDouble("retained"),fixed.retained());
        assertEquals(legacy.getDouble("released"),fixed.released());
        assertEquals(fixed.retained()+fixed.released(),fixed.accepted());
        assertEquals(2,fixed.serviceUnits());
        assertEquals(fixed.save(),new SupervisorHeatLedger(fixed.save()).save());
    }
    @Test void millionsOfSmallIncrementsSurviveRepeatedRestarts(){
        var initial=new CompoundTag();
        initial.putDouble("accepted",1e12);initial.putDouble("released",1e12);
        var h=new SupervisorHeatLedger(initial);
        for(int tick=0;tick<300000;tick++){
            for(int step=0;step<10;step++)h.accept(.00005);
            h.advance();
            if(tick%997==0)h=new SupervisorHeatLedger(h.save());
        }
        assertEquals(1e12+150,h.accepted(),.001);
        assertEquals(.2495,h.retained(),1e-8);
        assertEquals(h.save(),new SupervisorHeatLedger(h.save()).save());
    }
    @Test void unrecoverableLedgerIsLocallyIsolatedAndRawEvidenceSurvives(){
        var bad=new CompoundTag();bad.putDouble("accepted",100);bad.putDouble("released",200);
        assertThrows(IllegalArgumentException.class,()->new SupervisorHeatLedger(bad));
        var isolated=SupervisorHeatLedger.restoreForSupervisor(bad);
        assertTrue(isolated.faulted());assertEquals(bad,isolated.save());
        isolated.advance();assertEquals(bad,isolated.save());
        assertThrows(IllegalStateException.class,()->isolated.accept(1));
        assertTrue(SupervisorHeatLedger.restoreForSupervisor(isolated.save()).faulted());
        var healthy=SupervisorHeatLedger.restoreForSupervisor(new CompoundTag());
        healthy.accept(42);healthy.advance();assertFalse(healthy.faulted());assertEquals(42,healthy.accepted(),1e-10);
    }
}
