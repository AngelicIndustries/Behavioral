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
 *
 * <p>
 * A persisted key whose saved form changes gets a higher {@link #version}: entries saved under another version or
 * type go through its {@link Upgrade}, or are dropped with a warning, instead of being misread.
 */
public final class Key<T> {

    /** Turns an entry saved under an older version or another type into this key's value. */
    @FunctionalInterface
    public interface Upgrade<T> {

        /**
         * @param version the version it was saved under, 0 for entries saved before keys had versions
         * @param value   the saved value: a Byte (booleans too), Short, Integer, Long, Float, Double or String
         * @return the value now, or null to drop it
         */
        T from(int version, Object value);
    }

    private final String name;
    private final Class<T> type;
    private final Persistence persistence;
    private final int lifetime;
    private final int version;
    private final Upgrade<T> upgrade;

    private Key(String name, Class<T> type, Persistence persistence, int lifetime, int version, Upgrade<T> upgrade) {
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Memory keys need a name");
        }
        this.name = name;
        this.type = type;
        this.persistence = persistence;
        this.lifetime = lifetime;
        this.version = version;
        this.upgrade = upgrade;
    }

    public static <T> Key<T> of(String name, Class<T> type, Persistence persistence) {
        return new Key<>(
            Objects.requireNonNull(name, "name"),
            Objects.requireNonNull(type, "type"),
            Objects.requireNonNull(persistence, "persistence"),
            0,
            0,
            null);
    }

    /**
     * A key whose entry is forgotten {@code ticks} ticks after it was last written. Returns a new key; use the
     * returned one. After a reload the lifetime counts from the load.
     */
    public Key<T> forgetAfter(int ticks) {
        if (ticks <= 0) {
            throw new IllegalArgumentException("A lifetime must be positive");
        }
        return new Key<>(name, type, persistence, ticks, version, upgrade);
    }

    /**
     * A key whose saved form changed: entries saved under any other version, or as another type, go through
     * {@code upgrade}. Returns a new key; use the returned one.
     */
    public Key<T> version(int version, Upgrade<T> upgrade) {
        if (version <= 0) {
            throw new IllegalArgumentException("Versions start at 1; unversioned entries are version 0");
        }
        return new Key<>(name, type, persistence, lifetime, version, Objects.requireNonNull(upgrade, "upgrade"));
    }

    /** The version entries are saved under, 0 unless {@link #version(int, Upgrade)} set one. */
    public int version() {
        return version;
    }

    /** How entries saved in another form become this key's value, or null to drop them. */
    public Upgrade<T> upgrade() {
        return upgrade;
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
