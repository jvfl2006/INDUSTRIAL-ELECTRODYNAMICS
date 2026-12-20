package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.ReliabilityBaselineTest.*;

class Renewed2RecoveredDimensionTest {
    @Test void damagedOwnerRecoversAndOtherOwnerKeepsAdvancing(){
        try(var a=owner();var independent=owner()){
            double b=energy(independent);var s=a.save(new CompoundTag());
            var ds=s.getCompound("Grid").getList("Devices",10);
            var bad=ds.stream().map(e->(CompoundTag)e).filter(e->e.getUUID("Id").equals(id(2))).findFirst().orElseThrow();
            bad.putString("Type","UNKNOWN");
            var original=s.copy();double aEnergy=energy(a);
            try(var recovered=NativeAuthoritySavedData.load(s)){
                assertEquals(original,s);assertTrue(recovered.healthy(),recovered.failure());
                assertTrue(recovered.recoveryBlocked(id(2)));assertTrue(recovered.grid().deviceSpec(id(2)).isEmpty());
                assertTrue(recovered.retiredCable(id(11)));assertTrue(recovered.retiredCable(id(12)));
                assertFalse(recovered.save(new CompoundTag()).getList("RecoveryEvidence",10).isEmpty());
                assertTrue(advance(recovered,2));assertTrue(energy(recovered)>aEnergy);
                assertTrue(advance(independent,2));assertTrue(energy(independent)>b);
            }
        }
    }
}
