package io.github.jvfl2006.industrialelectrodynamics;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class IndustrialAudiovisualRegressionTest {
    @Test void externalStopRecoversWithoutStartupStorm(){
        assertFalse(AudioLoopRecovery.restart(false,false,0));
        assertFalse(AudioLoopRecovery.restart(false,false,19));
        assertTrue(AudioLoopRecovery.restart(false,false,20));
        assertFalse(AudioLoopRecovery.restart(false,true,1000));
        assertTrue(AudioLoopRecovery.restart(true,false,1));
    }
    @Test void extinctArcStillHasOneCommittedEffect(){
        assertTrue(new EmbeddedTransientEffects.ArcSample(UUID.randomUUID(),534,0,false).emits());
        assertTrue(new EmbeddedTransientEffects.ArcSample(UUID.randomUUID(),1,0,true).emits());
        assertFalse(new EmbeddedTransientEffects.ArcSample(UUID.randomUUID(),0,0,true).emits());
        assertFalse(new EmbeddedTransientEffects.ArcSample(UUID.randomUUID(),Double.NaN,0,false).emits());
    }
    @Test void temporaryMissingFrequencyCanUseLastValidAcFrequencyButNotDc(){
        var panel=new net.minecraft.nbt.CompoundTag();panel.putBoolean("formed",true);panel.putString("kind","supervisor");panel.putInt("geometryScale",1);
        var coils=new net.minecraft.nbt.ListTag();var coil=new net.minecraft.nbt.CompoundTag();
        coil.putBoolean("measured",true);coil.putDouble("hz",Double.NaN);coil.putDouble("vrms",347000);coil.putInt("turns",6000);coils.add(coil);panel.put("coils",coils);
        assertTrue(TransformerAcoustics.snapshot(panel,net.minecraft.core.BlockPos.ZERO).isEmpty());
        assertFalse(TransformerAcoustics.snapshot(panel,net.minecraft.core.BlockPos.ZERO,56).isEmpty());
        coil.putDouble("vdc",347000);assertTrue(TransformerAcoustics.snapshot(panel,net.minecraft.core.BlockPos.ZERO,56).isEmpty());
        coil.putDouble("vdc",0);panel.putBoolean("insulationTripped",true);
        assertTrue(TransformerAcoustics.snapshot(panel,net.minecraft.core.BlockPos.ZERO,56).isEmpty());
    }
}
