package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.ReliabilityExpandedAuditTest.*;

/** Same five profiles and two phases as invalid-other-save in the historical
 * 1250 matrix. Require selective recovery rather than global quarantine. */
class Renewed4RecoveredDimensionProfilesTest {
    @ParameterizedTest @ValueSource(ints={0,1,2,3,4,5,6,7,8,9})
    void corruptedRecordRecoversWithoutInterruptingEitherHealthyControl(int scenario){
        int profile=scenario/2,phase=scenario%2;
        try(var damaged=RenewedChaos1250Test.owner(profile);var other=RenewedChaos1250Test.owner((profile+1)%5)){
            if(phase==1){assertTrue(advance(damaged,2));assertTrue(advance(other,2));}
            long tick=phase+2;double beforeA=energy(damaged),beforeB=energy(other);
            var save=damaged.save(new CompoundTag());
            var record=RenewedChaos1250Test.device(save.getCompound("Grid"),2);record.putString("Type","UNKNOWN");
            var original=save.copy();
            try(var recovered=NativeAuthoritySavedData.load(save)){
                assertEquals(original,save,"input evidence must remain intact");
                assertTrue(recovered.healthy(),recovered.failure());assertTrue(recovered.recoveryBlocked(id(2)));
                assertTrue(recovered.grid().deviceSpec(id(2)).isEmpty());assertTrue(recovered.retiredCable(id(11)));assertTrue(recovered.retiredCable(id(12)));
                assertFalse(recovered.save(new CompoundTag()).getList("RecoveryEvidence",10).isEmpty());
                assertTrue(advance(recovered,tick));assertTrue(energy(recovered)>beforeA);
                assertTrue(advance(other,tick));assertTrue(energy(other)>beforeB);
                try(var restarted=NativeAuthoritySavedData.load(recovered.save(new CompoundTag()))){
                    assertTrue(restarted.healthy());assertTrue(restarted.recoveryBlocked(id(2)));
                    double before=energy(restarted);assertTrue(advance(restarted,tick+1));assertTrue(energy(restarted)>before);
                }
            }
        }
    }
}
