package industries.angelic.behavioral.core.memory;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

import industries.angelic.behavioral.core.trace.Trace;

/** An agent's blackboard. Every entry remembers the tick it was written, so behaviours can reason about age. */
public final class Memory {

    private final Map<Key<?>, Entry> entries = new LinkedHashMap<>();
    private final Trace trace;
    private long now;
    /** No entry runs out before this tick. */
    private long nextExpiry = Long.MAX_VALUE;

    public Memory(Trace trace) {
        this.trace = trace;
    }

    /** Called by the agent at the start of each tick. Forgets entries whose lifetime or expiry ran out. */
    public void advance(long tick) {
        now = tick;
        if (now < nextExpiry) {
            return;
        }
        nextExpiry = Long.MAX_VALUE;
        Iterator<Map.Entry<Key<?>, Entry>> it = entries.entrySet()
            .iterator();
        while (it.hasNext()) {
            Map.Entry<Key<?>, Entry> e = it.next();
            int lifetime = e.getKey()
                .lifetime();
            long expiresAt = e.getValue().expiresAt;
            if (lifetime > 0 && now - e.getValue().writtenAt >= lifetime || expiresAt >= 0 && now >= expiresAt) {
                it.remove();
                trace.memoryForgotten(e.getKey(), now - e.getValue().writtenAt);
            } else {
                expect(e.getKey(), e.getValue());
            }
        }
    }

    private void expect(Key<?> key, Entry entry) {
        if (key.lifetime() > 0) {
            nextExpiry = Math.min(nextExpiry, entry.writtenAt + key.lifetime());
        }
        if (entry.expiresAt >= 0) {
            nextExpiry = Math.min(nextExpiry, entry.expiresAt);
        }
    }

    public <T> T get(Key<T> key) {
        Entry entry = entries.get(key);
        return entry == null ? null
            : key.type()
                .cast(entry.value);
    }

    public <T> T get(Key<T> key, T fallback) {
        T value = get(key);
        return value == null ? fallback : value;
    }

    public boolean has(Key<?> key) {
        return entries.containsKey(key);
    }

    /** Stores a value, or removes the entry when the value is null. */
    public <T> void set(Key<T> key, T value) {
        if (value == null) {
            remove(key);
            return;
        }
        if (!key.type()
            .isInstance(value)) {
            throw new IllegalArgumentException(
                "Key " + key
                    + " holds "
                    + key.type()
                        .getName()
                    + ", not "
                    + value.getClass()
                        .getName());
        }
        Entry entry = entries.get(key);
        if (entry == null) {
            if (key.persistence() == Persistence.PERSIST) {
                requireUniquePersistedName(key);
            }
            entry = new Entry(value, now);
            entries.put(key, entry);
        } else {
            entry.value = value;
            entry.writtenAt = now;
            entry.expiresAt = -1;
        }
        expect(key, entry);
        trace.memoryWritten(key, value);
    }

    /**
     * Stores a value that is forgotten {@code ticks} ticks from now, like a modern brain's {@code setWithExpiry}:
     * how long a rabbit stays scared, or an attack cools down. A later {@link #set} keeps it for good.
     */
    public <T> void setFor(Key<T> key, T value, long ticks) {
        set(key, value);
        if (value != null) {
            Entry entry = entries.get(key);
            entry.expiresAt = now + Math.max(1, ticks);
            expect(key, entry);
        }
    }

    /** Ticks until the entry expires, or {@link Long#MAX_VALUE} if it has no expiry or there is none. */
    public long expiresIn(Key<?> key) {
        Entry entry = entries.get(key);
        return entry == null || entry.expiresAt < 0 ? Long.MAX_VALUE : entry.expiresAt - now;
    }

    public void remove(Key<?> key) {
        if (entries.remove(key) != null) {
            trace.memoryWritten(key, null);
        }
    }

    /** The tick the entry was last written, or -1 when there is no entry. */
    public long writtenAt(Key<?> key) {
        Entry entry = entries.get(key);
        return entry == null ? -1 : entry.writtenAt;
    }

    /** Ticks since the entry was last written, or {@link Long#MAX_VALUE} when there is no entry. */
    public long age(Key<?> key) {
        Entry entry = entries.get(key);
        return entry == null ? Long.MAX_VALUE : now - entry.writtenAt;
    }

    /** Drops the entries whose values match. */
    public void removeIf(Predicate<Object> gone) {
        Iterator<Map.Entry<Key<?>, Entry>> it = entries.entrySet()
            .iterator();
        while (it.hasNext()) {
            Map.Entry<Key<?>, Entry> e = it.next();
            if (gone.test(e.getValue().value)) {
                it.remove();
                trace.memoryWritten(e.getKey(), null);
            }
        }
    }

    /** Drops every entry that isn't persisted, as after a reload. */
    public void forgetUnpersisted() {
        Iterator<Map.Entry<Key<?>, Entry>> it = entries.entrySet()
            .iterator();
        while (it.hasNext()) {
            Key<?> key = it.next()
                .getKey();
            if (key.persistence() != Persistence.PERSIST) {
                it.remove();
                trace.memoryWritten(key, null);
            }
        }
    }

    /** Every entry, in the order the keys were first written. */
    public void forEach(BiConsumer<Key<?>, Object> action) {
        for (Map.Entry<Key<?>, Entry> e : entries.entrySet()) {
            action.accept(e.getKey(), e.getValue().value);
        }
    }

    public void forEachPersisted(BiConsumer<Key<?>, Object> action) {
        for (Map.Entry<Key<?>, Entry> e : entries.entrySet()) {
            if (e.getKey()
                .persistence() == Persistence.PERSIST) {
                action.accept(e.getKey(), e.getValue().value);
            }
        }
    }

    /** The first key with an entry under {@code name}, or null. Names aren't unique; prefer holding keys. */
    public Key<?> findKey(String name) {
        for (Key<?> key : entries.keySet()) {
            if (key.name()
                .equals(name)) {
                return key;
            }
        }
        return null;
    }

    public int size() {
        return entries.size();
    }

    private void requireUniquePersistedName(Key<?> key) {
        for (Key<?> other : entries.keySet()) {
            if (other.persistence() == Persistence.PERSIST && other.name()
                .equals(key.name())) {
                throw new IllegalStateException("Two persisted keys are both named " + key.name());
            }
        }
    }

    private static final class Entry {

        Object value;
        long writtenAt;
        long expiresAt = -1;

        Entry(Object value, long writtenAt) {
            this.value = value;
            this.writtenAt = writtenAt;
        }
    }
}
