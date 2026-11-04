package industries.angelic.behavioral.core.trace;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Everything recorded during one tick, or during one halt between ticks. */
public final class TraceRecord {

    private final long tick;
    private final String haltReason;
    private final List<TraceEvent> events = new ArrayList<>();

    TraceRecord(long tick, String haltReason) {
        this.tick = tick;
        this.haltReason = haltReason;
    }

    public long tick() {
        return tick;
    }

    /** The halt reason, or null for an ordinary tick. */
    public String haltReason() {
        return haltReason;
    }

    public List<TraceEvent> events() {
        return Collections.unmodifiableList(events);
    }

    public List<TraceEvent> events(TraceEvent.Kind kind) {
        List<TraceEvent> matching = new ArrayList<>();
        for (TraceEvent event : events) {
            if (event.kind() == kind) {
                matching.add(event);
            }
        }
        return matching;
    }

    /** The first event of this kind about {@code subject}, or null. */
    public TraceEvent find(TraceEvent.Kind kind, String subject) {
        for (TraceEvent event : events) {
            if (event.kind() == kind && event.subject()
                .equals(subject)) {
                return event;
            }
        }
        return null;
    }

    void add(TraceEvent event) {
        events.add(event);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(
            haltReason == null ? "tick " + tick : "halt after tick " + tick + " (" + haltReason + ")");
        for (TraceEvent event : events) {
            sb.append("\n  ")
                .append(event);
        }
        return sb.toString();
    }
}
