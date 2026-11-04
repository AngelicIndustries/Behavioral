package industries.angelic.behavioral.core.channel;

import java.util.Objects;

/**
 * One part of the body that behaviours compete for, such as body yaw, head look or locomotion. Behaviours only
 * submit requests; each tick the channel's arbiter picks one, and the single sink bound to the channel writes it.
 * Channels compare by identity.
 */
public final class Channel<R> {

    private final String name;
    private final Class<R> type;
    private final Arbiter<R> arbiter;

    private Channel(String name, Class<R> type, Arbiter<R> arbiter) {
        this.name = name;
        this.type = type;
        this.arbiter = arbiter;
    }

    public static <R> Channel<R> of(String name, Class<R> type, Arbiter<R> arbiter) {
        return new Channel<>(
            Objects.requireNonNull(name, "name"),
            Objects.requireNonNull(type, "type"),
            Objects.requireNonNull(arbiter, "arbiter"));
    }

    /** A winner-take-all channel: the highest priority wins, ties go to the earliest request. */
    public static <R> Channel<R> highestPriority(String name, Class<R> type) {
        return of(name, type, Arbiter.highestPriority());
    }

    public String name() {
        return name;
    }

    public Class<R> type() {
        return type;
    }

    public Arbiter<R> arbiter() {
        return arbiter;
    }

    @Override
    public String toString() {
        return name;
    }
}
