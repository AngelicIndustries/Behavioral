package industries.angelic.behavioral.core.channel;

/** A behaviour's request for a channel during one tick. */
public final class Request<R> {

    private final Channel<R> channel;
    private final String source;
    private final int priority;
    private final R value;

    Request(Channel<R> channel, String source, int priority, R value) {
        this.channel = channel;
        this.source = source;
        this.priority = priority;
        this.value = value;
    }

    public Channel<R> channel() {
        return channel;
    }

    /** Who asked, normally the path of the requesting node. */
    public String source() {
        return source;
    }

    public int priority() {
        return priority;
    }

    public R value() {
        return value;
    }

    @Override
    public String toString() {
        return source + " -> " + channel + " = " + value + " @" + priority;
    }
}
