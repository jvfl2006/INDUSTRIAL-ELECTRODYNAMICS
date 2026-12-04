package io.github.jvfl2006.industrialelectrodynamics.persistence;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ComponentCatalogSavedDataTest {
    @Test void preservesInvalidPayloadWithoutActivatingCatalog() {
        var broken = new CompoundTag(); broken.putString("unknown","preserve me");
        var data = ComponentCatalogSavedData.load("minecraft:overworld",broken);
        assertTrue(data.quarantined());
        assertThrows(IllegalStateException.class,data::snapshot);
        assertEquals(broken,data.save(new CompoundTag()));
    }
    @Test void dirtyTrackingAndRoundTrip() {
        var original = new ComponentCatalog("minecraft:overworld");
        var data = ComponentCatalogSavedData.load("minecraft:overworld",ComponentCatalogNbt.write(original.snapshot()));
        assertFalse(data.quarantined());
        var e = data.place(42,"source",2,new byte[]{1});
        assertTrue(data.isDirty());
        data.setDirty(false);
        var lease = data.attach(e.id(),"source",2);
        assertTrue(data.detach(lease)); assertFalse(data.isDirty());
        data.update(e.id(),new byte[]{2}); assertTrue(data.isDirty());
        var restored = ComponentCatalogSavedData.load("minecraft:overworld",data.save(new CompoundTag()));
        assertArrayEquals(new byte[]{2},restored.snapshot().entries().get(0).state());
    }
}
