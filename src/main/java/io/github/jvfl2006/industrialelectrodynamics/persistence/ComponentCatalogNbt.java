package io.github.jvfl2006.industrialelectrodynamics.persistence;

import java.util.ArrayList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Versioned NBT codec. Deliberately not registered with the world lifecycle yet.
 * The eventual SavedData owner must fail closed on corrupt or unsupported records,
 * never silently replace them with an empty energized catalogue.
 */
public final class ComponentCatalogNbt {
    private ComponentCatalogNbt() {}
    public static CompoundTag write(ComponentCatalog.Snapshot snapshot) {
        var root = new CompoundTag();
        root.putInt("Version", snapshot.version());
        root.putString("Dimension", snapshot.dimension());
        root.putLong("NextGeneration", snapshot.nextGeneration());
        var entries = new ListTag();
        for (var entry : snapshot.entries()) {
            var tag = new CompoundTag();
            tag.putLong("Position", entry.id().position());
            tag.putLong("Generation", entry.id().generation());
            tag.putString("Type", entry.type());
            tag.putInt("Terminals", entry.terminals());
            tag.putByteArray("State", entry.state());
            entries.add(tag);
        }
        root.put("Entries", entries);
        return root;
    }
    public static ComponentCatalog read(String dimension, CompoundTag root) {
        require(root, "Version", Tag.TAG_INT);
        require(root, "Dimension", Tag.TAG_STRING);
        require(root, "NextGeneration", Tag.TAG_LONG);
        require(root, "Entries", Tag.TAG_LIST);
        var list = (ListTag)root.get("Entries");
        if (!list.isEmpty() && list.getElementType() != Tag.TAG_COMPOUND)
            throw new IllegalArgumentException("invalid component list type");
        var entries = new ArrayList<ComponentCatalog.Entry>();
        for (var element : list) {
            var tag = (CompoundTag)element;
            require(tag, "Position", Tag.TAG_LONG);
            require(tag, "Generation", Tag.TAG_LONG);
            require(tag, "Type", Tag.TAG_STRING);
            require(tag, "Terminals", Tag.TAG_INT);
            require(tag, "State", Tag.TAG_BYTE_ARRAY);
            entries.add(new ComponentCatalog.Entry(
                new ComponentCatalog.Id(tag.getLong("Position"), tag.getLong("Generation")),
                tag.getString("Type"), tag.getInt("Terminals"), tag.getByteArray("State")));
        }
        return ComponentCatalog.restore(dimension, new ComponentCatalog.Snapshot(root.getInt("Version"),
                root.getString("Dimension"), root.getLong("NextGeneration"), entries));
    }
    private static void require(CompoundTag tag, String key, int type) {
        if (!tag.contains(key, type)) throw new IllegalArgumentException("missing or invalid " + key);
    }
}
