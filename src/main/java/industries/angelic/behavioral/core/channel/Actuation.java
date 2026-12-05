package industries.angelic.behavioral.core.channel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import industries.angelic.behavioral.core.trace.Trace;

/**
 * An agent's channels for one body. Each channel has exactly one sink. Requests are only accepted while the agent
 * ticks; at the end of the tick every bound channel commits exactly once, in binding order.
 */
public final class Actuation {

    private enum Phase {
        CLOSED,
        OPEN
    }

    private final Map<Channel<?>, ChannelSink<?>> sinks = new LinkedHashMap<>();
    private final List<Request<?>> requests = new ArrayList<>();
    private final Map<Channel<?>, Object> lastCommitted = new java.util.HashMap<>();
    private final Trace trace;
    private Phase phase = Phase.CLOSED;

    public Actuation(Trace trace) {
        this.trace = trace;
    }

    public <R> void bind(Channel<R> channel, ChannelSink<R> sink) {
        Objects.requireNonNull(channel, "channel");
        Objects.requireNonNull(sink, "sink");
        if (sinks.containsKey(channel)) {
            throw new IllegalStateException("Channel " + channel + " already has a writer");
        }
        sinks.put(channel, sink);
    }

    public boolean isBound(Channel<?> channel) {
        return sinks.containsKey(channel);
    }

    /** Called by the agent at the start of each tick. */
    public void open() {
        requests.clear();
        phase = Phase.OPEN;
    }

    public <R> void submit(Channel<R> channel, String source, int priority, R value) {
        if (phase != Phase.OPEN) {
            throw new IllegalStateException("Requests are only accepted while the agent ticks (from " + source + ")");
        }
        if (!sinks.containsKey(channel)) {
            throw new IllegalStateException("Nothing writes channel " + channel + " (requested by " + source + ")");
        }
        Objects.requireNonNull(value, "value");
        if (!channel.type()
            .isInstance(value)) {
            throw new IllegalArgumentException(
                "Channel " + channel
                    + " takes "
                    + channel.type()
                        .getName()
                    + ", not "
                    + value.getClass()
                        .getName());
        }
        Request<R> request = new Request<>(channel, source, priority, value);
        requests.add(request);
        trace.requestSubmitted(request);
    }

    /** A position to {@link #rollback} to. */
    public int mark() {
        return requests.size();
    }

    /** The channels requested since {@code mark}, in submission order, with repeats. */
    public List<Channel<?>> channelsSince(int mark) {
        List<Channel<?>> channels = new ArrayList<>();
        for (int i = mark; i < requests.size(); i++) {
            channels.add(
                requests.get(i)
                    .channel());
        }
        return channels;
    }

    /** Discards every request submitted since {@code mark}, e.g. those of a branch that failed. */
    public void rollback(int mark, String reason) {
        if (mark < 0 || mark > requests.size()) {
            throw new IllegalArgumentException("Invalid mark " + mark);
        }
        if (mark == requests.size()) {
            return;
        }
        List<Request<?>> tail = requests.subList(mark, requests.size());
        List<Request<?>> discarded = new ArrayList<>(tail);
        tail.clear();
        trace.requestsDiscarded(discarded, reason);
    }

    /** Called by the agent at the end of each tick. */
    public void commit() {
        if (phase != Phase.OPEN) {
            throw new IllegalStateException("Commit without an open tick");
        }
        phase = Phase.CLOSED;
        for (Map.Entry<Channel<?>, ChannelSink<?>> entry : sinks.entrySet()) {
            commit(entry.getKey(), entry.getValue());
        }
        requests.clear();
    }

    @SuppressWarnings("unchecked")
    private <R> void commit(Channel<R> channel, ChannelSink<?> sink) {
        List<Request<R>> candidates = new ArrayList<>();
        for (Request<?> request : requests) {
            if (request.channel() == channel) {
                candidates.add((Request<R>) request);
            }
        }
        Request<R> winner = null;
        if (!candidates.isEmpty()) {
            winner = channel.arbiter()
                .select(candidates);
            if (winner != null && !containsSame(candidates, winner)) {
                throw new IllegalStateException("The arbiter of " + channel + " chose a request it wasn't given");
            }
        }
        trace.channelCommitted(channel, winner, candidates);
        lastCommitted.put(channel, winner == null ? null : winner.value());
        ((ChannelSink<R>) sink).commit(winner == null ? null : winner.value());
    }

    /**
     * Hands a channel's sink what it last committed again, adjusted, outside a tick: a body keeps steering as its
     * agent last decided between thoughts it skips. {@code adjust} may return null to send nothing.
     */
    @SuppressWarnings("unchecked")
    public <R> void recommit(Channel<R> channel, java.util.function.UnaryOperator<R> adjust) {
        if (phase != Phase.CLOSED) {
            throw new IllegalStateException("Recommit inside a tick");
        }
        ChannelSink<R> sink = (ChannelSink<R>) sinks.get(channel);
        if (sink == null) {
            return;
        }
        R last = (R) lastCommitted.get(channel);
        sink.commit(last == null ? null : adjust.apply(last));
    }

    private static boolean containsSame(List<?> list, Object element) {
        for (Object candidate : list) {
            if (candidate == element) {
                return true;
            }
        }
        return false;
    }
}
