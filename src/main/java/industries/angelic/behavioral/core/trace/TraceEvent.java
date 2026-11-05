package industries.angelic.behavioral.core.trace;

public final class TraceEvent {

    public enum Kind {
        NODE_TICKED,
        NODE_HALTED,
        REQUEST_SUBMITTED,
        REQUEST_DISCARDED,
        CHANNEL_COMMITTED,
        MEMORY_WRITTEN,
        FOREIGN_WRITE,
        DECISION
    }

    private final Kind kind;
    private final String subject;
    private final String detail;

    public TraceEvent(Kind kind, String subject, String detail) {
        this.kind = kind;
        this.subject = subject;
        this.detail = detail;
    }

    public Kind kind() {
        return kind;
    }

    /** The node path, channel or memory key the event is about. */
    public String subject() {
        return subject;
    }

    public String detail() {
        return detail;
    }

    @Override
    public String toString() {
        return kind + " " + subject + (detail.isEmpty() ? "" : ": " + detail);
    }
}
