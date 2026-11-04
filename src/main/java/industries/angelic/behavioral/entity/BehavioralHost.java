package industries.angelic.behavioral.entity;

/** An entity driven by a {@link Brain}. */
public interface BehavioralHost {

    /** The entity's brain, or null on the client. */
    Brain<?> behavioralBrain();
}
