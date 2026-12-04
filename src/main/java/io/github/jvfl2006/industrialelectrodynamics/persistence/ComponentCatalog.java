package io.github.jvfl2006.industrialelectrodynamics.persistence;

import java.util.*;

/** Per-dimension identity/state catalogue. Server-thread confined; no world objects.
 * The electrical graph must own the model; a lease is only a loaded view's identity.
 */
public final class ComponentCatalog {
    public static final int VERSION = 1;
    public static final int MAX_STATE_BYTES = 1_048_576;
    public record Id(long position, long generation) {
        public Id { if (generation <= 0) throw new IllegalArgumentException("generation"); }
    }
    public record Terminal(Id component, int index) {
        public Terminal { Objects.requireNonNull(component); if (index < 0) throw new IllegalArgumentException("terminal"); }
    }
    public record Entry(Id id, String type, int terminals, byte[] state) {
        public Entry {
            Objects.requireNonNull(id); Objects.requireNonNull(type); Objects.requireNonNull(state);
            if (type.isBlank() || type.length() > 256 || terminals < 1 || terminals > 65536 || state.length > MAX_STATE_BYTES)
                throw new IllegalArgumentException("invalid component metadata");
            state = state.clone();
        }
        @Override public byte[] state() { return state.clone(); }
    }
    public record Snapshot(int version, String dimension, long nextGeneration, List<Entry> entries) {
        public Snapshot { Objects.requireNonNull(dimension); entries = List.copyOf(entries); }
    }
    /** Intentionally identity-based; stale callbacks cannot impersonate a new view. */
    public static final class Lease {
        private final Id id;
        private Lease(Id id) { this.id = id; }
        public Id id() { return id; }
    }
    private final String dimension;
    private final Map<Long, Entry> entries = new HashMap<>();
    private final Map<Long, Lease> views = new HashMap<>();
    private long nextGeneration = 1;
    public ComponentCatalog(String dimension) {
        if (dimension == null || dimension.isBlank()) throw new IllegalArgumentException("dimension");
        this.dimension = dimension;
    }
    /** Only call on verified placement or explicit legacy migration, never ordinary reload. */
    public Entry place(long position, String type, int terminals, byte[] state) {
        if (entries.containsKey(position)) throw new IllegalStateException("position already registered");
        if (nextGeneration == Long.MAX_VALUE) throw new IllegalStateException("generation exhausted");
        var entry = new Entry(new Id(position, nextGeneration), type, terminals, state);
        nextGeneration++;
        entries.put(position, entry);
        return entry;
    }
    public Optional<Entry> at(long position) { return Optional.ofNullable(entries.get(position)); }
    public Optional<Entry> find(Id id) { return at(id.position()).filter(e -> e.id().equals(id)); }
    public boolean valid(Terminal terminal) { return find(terminal.component()).map(e -> terminal.index() < e.terminals()).orElse(false); }
    public Lease attach(Id id, String type, int terminals) {
        var entry = require(id);
        if (!entry.type().equals(type) || entry.terminals() != terminals) throw new IllegalStateException("layout mismatch");
        if (views.containsKey(id.position())) throw new IllegalStateException("duplicate loaded view");
        var lease = new Lease(id); views.put(id.position(), lease); return lease;
    }
    public boolean attached(Id id) { var l = views.get(id.position()); return l != null && l.id().equals(id); }
    public boolean detach(Lease lease) { return lease != null && views.remove(lease.id().position(), lease); }
    public boolean current(Lease lease) { return lease != null && views.get(lease.id().position()) == lease; }
    /** Called only by the authoritative simulation, including while the view is absent. */
    public void update(Id id, byte[] state) {
        var entry = require(id);
        entries.put(id.position(), new Entry(id, entry.type(), entry.terminals(), state));
    }
    /** Loaded destruction requires the current lease; never call on chunk unload. */
    public boolean remove(Lease lease) {
        if (!current(lease)) return false;
        views.remove(lease.id().position()); entries.remove(lease.id().position()); return true;
    }
    /** For externally verified destruction while detached, not merely missing terrain. */
    public boolean removeDetached(Id id) {
        if (attached(id) || find(id).isEmpty()) return false;
        entries.remove(id.position()); return true;
    }
    public Snapshot snapshot() {
        return new Snapshot(VERSION, dimension, nextGeneration, entries.values().stream()
                .sorted(Comparator.comparingLong(e -> e.id().position())).toList());
    }
    public static ComponentCatalog restore(String dimension, Snapshot snapshot) {
        if (snapshot.version() != VERSION || !dimension.equals(snapshot.dimension()) || snapshot.nextGeneration() < 1)
            throw new IllegalArgumentException("unsupported or mismatched catalogue");
        var catalog = new ComponentCatalog(dimension);
        var generations = new HashSet<Long>();
        for (var entry : snapshot.entries()) {
            if (entry.id().generation() >= snapshot.nextGeneration() || !generations.add(entry.id().generation()) ||
                    catalog.entries.putIfAbsent(entry.id().position(), entry) != null)
                throw new IllegalArgumentException("duplicate or invalid component identity");
        }
        catalog.nextGeneration = snapshot.nextGeneration();
        return catalog;
    }
    private Entry require(Id id) { return find(id).orElseThrow(() -> new IllegalStateException("stale or absent component")); }
}
