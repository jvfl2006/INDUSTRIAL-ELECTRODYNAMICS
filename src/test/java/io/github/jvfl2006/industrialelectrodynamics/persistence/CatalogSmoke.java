package io.github.jvfl2006.industrialelectrodynamics.persistence;

import java.util.List;

final class CatalogSmoke {
    private static void check(boolean valid) { if (!valid) throw new AssertionError(); }
    private static void reject(Runnable action) {
        try { action.run(); } catch (IllegalArgumentException | IllegalStateException expected) { return; }
        throw new AssertionError("expected rejection");
    }
    public static void main(String[] args) {
        var catalog = new ComponentCatalog("minecraft:overworld");
        var state = new byte[]{1};
        var entry = catalog.place(7, "source", 2, state); var id = entry.id();
        state[0] = 9; check(entry.state()[0] == 1); entry.state()[0] = 8; check(entry.state()[0] == 1);
        reject(() -> catalog.place(7, "load", 2, state));
        reject(() -> catalog.attach(id, "load", 2)); reject(() -> catalog.attach(id, "source", 3));
        var lease = catalog.attach(id, "source", 2);
        reject(() -> catalog.attach(id, "source", 2));
        check(catalog.valid(new ComponentCatalog.Terminal(id, 1))); check(!catalog.valid(new ComponentCatalog.Terminal(id, 2)));
        check(!catalog.removeDetached(id)); check(catalog.detach(lease));
        for (int i=0; i<1000; i++) {
            var view = catalog.attach(id, "source", 2); check(!catalog.detach(lease)); check(!catalog.remove(lease));
            check(catalog.detach(view)); catalog.update(id, new byte[]{42});
        }
        var restored = ComponentCatalog.restore("minecraft:overworld", catalog.snapshot());
        check(!restored.attached(id)); check(restored.find(id).orElseThrow().state()[0] == 42);
        reject(() -> ComponentCatalog.restore("minecraft:the_nether", catalog.snapshot()));
        reject(() -> ComponentCatalog.restore("minecraft:overworld", new ComponentCatalog.Snapshot(99, "minecraft:overworld", 2, List.of(entry))));
        reject(() -> ComponentCatalog.restore("minecraft:overworld", new ComponentCatalog.Snapshot(1, "minecraft:overworld", 2, List.of(entry,entry))));
        check(restored.removeDetached(id));
        var replacement = restored.place(7, "source", 2, new byte[]{0}); check(!replacement.id().equals(id));
        reject(() -> restored.attach(id, "source", 2)); reject(() -> restored.update(id, state));
        var newView = restored.attach(replacement.id(), "source", 2); check(restored.remove(newView));
        check(restored.at(7).isEmpty()); check(!restored.remove(newView));
        var empty = ComponentCatalog.restore("minecraft:overworld", restored.snapshot());
        check(empty.place(7, "load", 2, state).id().generation() > replacement.id().generation());
        System.out.println("ComponentCatalog smoke: OK (1000 detach/reload cycles)");
    }
}
