package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PersistentGridFootprintTest {
    private static PersistentGridFootprint.Cell owned(long pos){
        return new PersistentGridFootprint.Cell(pos,"minecraft:stone","",-1,-1);
    }
    @Test void observationCellsNeverClaimIndependentEquipment(){
        var boundary=PersistentGridFootprint.Cell.supervisorBoundary(BlockPos.of(2));
        var supervisor=new PersistentGridFootprint(List.of(owned(1),boundary));
        var independent=new PersistentGridFootprint(List.of(owned(2)));
        assertFalse(supervisor.contains(2));
        assertFalse(supervisor.overlaps(independent));
        assertFalse(independent.overlaps(supervisor));
        assertTrue(supervisor.overlaps(new PersistentGridFootprint(List.of(owned(1)))));
        var tag=new CompoundTag();tag.put("IEDFootprint",supervisor.write());
        var restored=PersistentGridFootprint.read(tag);
        assertEquals(supervisor,restored);
        assertFalse(restored.overlaps(independent));
        assertThrows(IllegalArgumentException.class,()->new PersistentGridFootprint(List.of(boundary)));
    }
}
