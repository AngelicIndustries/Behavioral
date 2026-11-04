package industries.angelic.behavioral.core.channel;

/**
 * The only code allowed to write a channel's part of the body. It is called exactly once per agent tick, even
 * when nothing was requested, so it can also keep the body's state up to date (for example decelerate when no
 * movement was requested).
 */
@FunctionalInterface
public interface ChannelSink<R> {

    /** @param value the committed request's value, or null when nothing was committed */
    void commit(R value);
}
