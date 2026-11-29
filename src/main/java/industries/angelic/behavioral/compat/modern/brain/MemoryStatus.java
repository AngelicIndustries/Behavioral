package industries.angelic.behavioral.compat.modern.brain;

/** A modern brain task's entry condition on one memory. */
public enum MemoryStatus {
    VALUE_PRESENT,
    VALUE_ABSENT,
    /** The task reads or writes the memory but doesn't care whether it is set. */
    REGISTERED
}
