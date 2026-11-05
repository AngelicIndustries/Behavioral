package industries.angelic.behavioral.core.trace;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import industries.angelic.behavioral.core.channel.Channel;
import industries.angelic.behavioral.core.channel.Request;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.node.Status;

/** Keeps the most recent records in memory. */
public final class TraceRecorder implements Trace {

    private final int capacity;
    private final Deque<TraceRecord> records = new ArrayDeque<>();
    private TraceRecord current;
    private long lastTick;

    public TraceRecorder(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        this.capacity = capacity;
    }

    /** Oldest first. */
    public List<TraceRecord> records() {
        return new ArrayList<>(records);
    }

    /** The most recent finished record, or null. */
    public TraceRecord last() {
        return records.peekLast();
    }

    @Override
    public boolean enabled() {
        return true;
    }

    @Override
    public void beginTick(long tick) {
        end();
        lastTick = tick;
        current = new TraceRecord(tick, null);
    }

    @Override
    public void beginHalt(long tick, String reason) {
        end();
        lastTick = tick;
        current = new TraceRecord(tick, reason);
    }

    @Override
    public void nodeTicked(String path, Status status) {
        add(TraceEvent.Kind.NODE_TICKED, path, status.name());
    }

    @Override
    public void nodeHalted(String path) {
        add(TraceEvent.Kind.NODE_HALTED, path, "");
    }

    @Override
    public void requestSubmitted(Request<?> request) {
        add(TraceEvent.Kind.REQUEST_SUBMITTED, request.source(), describe(request));
    }

    @Override
    public void requestsDiscarded(List<? extends Request<?>> requests, String reason) {
        for (Request<?> request : requests) {
            add(TraceEvent.Kind.REQUEST_DISCARDED, request.source(), describe(request) + " (" + reason + ")");
        }
    }

    @Override
    public void channelCommitted(Channel<?> channel, Request<?> winner, List<? extends Request<?>> candidates) {
        StringBuilder detail = new StringBuilder();
        if (winner == null) {
            detail.append(candidates.isEmpty() ? "nothing requested" : "arbiter chose nothing");
        } else {
            detail.append(winner.source())
                .append(" = ")
                .append(winner.value())
                .append(" @")
                .append(winner.priority());
        }
        boolean first = true;
        for (Request<?> candidate : candidates) {
            if (candidate == winner) {
                continue;
            }
            detail.append(first ? "; overruled " : ", ")
                .append(candidate.source())
                .append(" @")
                .append(candidate.priority());
            first = false;
        }
        add(TraceEvent.Kind.CHANNEL_COMMITTED, channel.name(), detail.toString());
    }

    @Override
    public void memoryWritten(Key<?> key, Object value) {
        add(TraceEvent.Kind.MEMORY_WRITTEN, key.name(), value == null ? "removed" : String.valueOf(value));
    }

    @Override
    public void memoryForgotten(Key<?> key, long age) {
        add(TraceEvent.Kind.MEMORY_WRITTEN, key.name(), "forgotten after " + age + " ticks");
    }

    @Override
    public void decision(String path, String detail) {
        add(TraceEvent.Kind.DECISION, path, detail);
    }

    @Override
    public void foreignWrite(String field, String detail) {
        add(TraceEvent.Kind.FOREIGN_WRITE, field, detail);
    }

    @Override
    public void end() {
        if (current == null) {
            return;
        }
        records.addLast(current);
        while (records.size() > capacity) {
            records.removeFirst();
        }
        current = null;
    }

    private void add(TraceEvent.Kind kind, String subject, String detail) {
        if (current == null) {
            // Something happened outside a tick or halt, e.g. a memory write while loading.
            current = new TraceRecord(lastTick, "outside tick");
        }
        current.add(new TraceEvent(kind, subject, detail));
    }

    private static String describe(Request<?> request) {
        return request.channel()
            .name() + " = "
            + request.value()
            + " @"
            + request.priority();
    }
}
