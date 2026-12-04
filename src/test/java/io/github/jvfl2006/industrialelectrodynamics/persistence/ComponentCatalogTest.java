package io.github.jvfl2006.industrialelectrodynamics.persistence;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ComponentCatalogTest {
    @Test void lifecycleAndSnapshot() { CatalogSmoke.main(new String[0]); }
    @Test void nbtRoundTrip() {
        var c = new ComponentCatalog("minecraft:overworld");
        var e = c.place(123, "resistor", 2, new byte[]{3, 4});
        c.attach(e.id(), "resistor", 2);
        var tag = ComponentCatalogNbt.write(c.snapshot());
        var restored = ComponentCatalogNbt.read("minecraft:overworld", tag);
        assertFalse(restored.attached(e.id()));
        assertArrayEquals(new byte[]{3, 4}, restored.find(e.id()).orElseThrow().state());
        assertTrue(restored.valid(new ComponentCatalog.Terminal(e.id(), 1)));
        assertThrows(IllegalArgumentException.class, () -> ComponentCatalogNbt.read("minecraft:the_nether", tag));
        var broken = tag.copy(); broken.remove("NextGeneration");
        assertThrows(IllegalArgumentException.class, () -> ComponentCatalogNbt.read("minecraft:overworld", broken));
        assertThrows(IllegalArgumentException.class, () -> ComponentCatalogNbt.read("minecraft:overworld", new CompoundTag()));
    }
}
