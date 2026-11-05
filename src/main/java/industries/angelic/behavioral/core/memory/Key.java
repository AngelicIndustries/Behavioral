package industries.angelic.behavioral.core.memory;

import java.util.Objects;

/**
 * A typed memory slot. Keys compare by identity, so two keys with the same name are different slots: a subtree
 * can keep a private key without another subtree overwriting it. Persisted keys are saved by name and must have
 * unique names within one agent.
 *
 * <p>
 * A key can have a lifetime ({@link #forgetAfter}): its entry is forgotten once it hasn't been written for that
 * many ticks, e.g. how long a mob remembers who hurt it.
 */
public final class Key<T> {

    private final String name;
    private final Class<T> type;
    private final Persistence persistence;
    private final int lifetime;

    private Key(String name, Class<T> type, Persistence persistence, int lifetime) {
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Memory keys need a name");
        }
        this.name = name;
        this.type = type;
        this.persistence = persistence;
        this.lifetime = lifetime;
    }

    public static <T> Key<T> of(String name, Class<T> type, Persistence persistence) {
        return new Key<>(
            Objects.requireNonNull(name, "name"),
            Objects.requireNonNull(type, "type"),
            Objects.requireNonNull(persistence, "persistence"),
            0);
    }

    /**
     * A key whose entry is forgotten {@code ticks} ticks after it was last written. Returns a new key; use the
     * returned one. After a reload the lifetime counts from the load.
     */
    public Key<T> forgetAfter(int ticks) {
        if (ticks <= 0) {
            throw new IllegalArgumentException("A lifetime must be positive");
        }
        return new Key<>(name, type, persistence, ticks);
    }

    public String name() {
        return name;
    }

    public Class<T> type() {
        return type;
    }

    public Persistence persistence() {
        return persistence;
    }

    /** Ticks after the last write until the entry is forgotten, or 0 for never. */
    public int lifetime() {
        return lifetime;
    }

    @Override
    public String toString() {
        return name;
    }
}
