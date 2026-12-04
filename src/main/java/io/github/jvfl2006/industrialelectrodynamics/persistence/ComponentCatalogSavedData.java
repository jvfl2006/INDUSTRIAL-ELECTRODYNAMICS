package io.github.jvfl2006.industrialelectrodynamics.persistence;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Per-dimension Minecraft 1.20.1 storage adapter. Not yet invoked by gameplay.
 * Parseable but incompatible/corrupt payloads are quarantined, not silently migrated.
 * The caller must verify disk I/O and graph reconciliation before enabling detached devices.
 */
public final class ComponentCatalogSavedData extends SavedData {
    private static final String KEY = "ied_persistent_components";
    private final ComponentCatalog catalog;
    private final CompoundTag quarantined;
    private ComponentCatalogSavedData(ComponentCatalog catalog, CompoundTag quarantined) {
        this.catalog = catalog; this.quarantined = quarantined;
    }
    public static ComponentCatalogSavedData open(ServerLevel level) {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("server thread required");
        String dimension = level.dimension().location().toString();
        return level.getDataStorage().computeIfAbsent(tag -> load(dimension, tag),
                () -> new ComponentCatalogSavedData(new ComponentCatalog(dimension), null), KEY);
    }
    static ComponentCatalogSavedData load(String dimension, CompoundTag tag) {
        try { return new ComponentCatalogSavedData(ComponentCatalogNbt.read(dimension, tag), null); }
        catch (IllegalArgumentException ex) { return new ComponentCatalogSavedData(null, tag.copy()); }
    }
    public boolean quarantined() { return quarantined != null; }
    private ComponentCatalog catalog() {
        if (quarantined()) throw new IllegalStateException("persistent grid catalogue quarantined");
        return catalog;
    }
    public ComponentCatalog.Snapshot snapshot() { return catalog().snapshot(); }
    public ComponentCatalog.Entry place(long position, String type, int terminals, byte[] state) {
        var entry = catalog().place(position, type, terminals, state); setDirty(); return entry;
    }
    public ComponentCatalog.Lease attach(ComponentCatalog.Id id, String type, int terminals) {
        return catalog().attach(id, type, terminals);
    }
    public boolean detach(ComponentCatalog.Lease lease) { return catalog().detach(lease); }
    public void update(ComponentCatalog.Id id, byte[] state) { catalog().update(id, state); setDirty(); }
    public boolean remove(ComponentCatalog.Lease lease) {
        boolean removed = catalog().remove(lease); if (removed) setDirty(); return removed;
    }
    public boolean removeDetached(ComponentCatalog.Id id) {
        boolean removed = catalog().removeDetached(id); if (removed) setDirty(); return removed;
    }
    @Override public CompoundTag save(CompoundTag tag) {
        return quarantined() ? quarantined.copy() : ComponentCatalogNbt.write(catalog().snapshot());
    }
}
