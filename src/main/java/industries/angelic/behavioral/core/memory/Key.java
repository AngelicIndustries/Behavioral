package industries.angelic.behavioral.core.memory;

import java.util.Objects;

/**
 * A typed memory slot. Keys compare by identity, so two keys with the same name are different slots: a subtree
 * can keep a private key without another subtree overwriting it. Persisted keys are saved by name and must have
 * unique names within one agent.
 */
public final class Key<T> {

    private final String name;
    private final Class<T> type;
    private final Persistence persistence;

    private Key(String name, Class<T> type, Persistence persistence) {
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Memory keys need a name");
        }
        this.name = name;
        this.type = type;
        this.persistence = persistence;
    }

    public static <T> Key<T> of(String name, Class<T> type, Persistence persistence) {
        return new Key<>(
            Objects.requireNonNull(name, "name"),
            Objects.requireNonNull(type, "type"),
            Objects.requireNonNull(persistence, "persistence"));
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

    @Override
    public String toString() {
        return name;
    }
}
