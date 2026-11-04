package industries.angelic.behavioral.core.memory;

/** What happens to a memory entry when its entity is saved, reloaded or reset. */
public enum Persistence {
    /** Saved with the entity and restored on load. */
    PERSIST,
    /** Not saved. A sensor owns the key and recomputes it after a load or reset. */
    REDERIVE,
    /** Not saved and forgotten on reset. For scratch state such as an attack sequence in progress. */
    TRANSIENT
}
