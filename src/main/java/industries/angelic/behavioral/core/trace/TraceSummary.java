package industries.angelic.behavioral.core.trace;

import java.util.ArrayList;
import java.util.List;

/** Condenses a record into a few lines for the debug overlay and reports. */
public final class TraceSummary {

    /** Long values, such as a remembered entity's description, are cut to keep the overlay readable. */
    public static final int MAX_LINE_LENGTH = 120;

    private TraceSummary() {}

    public static List<String> lines(TraceRecord record) {
        List<String> lines = new ArrayList<>();
        lines.add(
            record.haltReason() == null ? "tick " + record.tick()
                : "halt after tick " + record.tick() + " (" + record.haltReason() + ")");

        List<String> running = new ArrayList<>();
        for (TraceEvent event : record.events(TraceEvent.Kind.NODE_TICKED)) {
            if ("RUNNING".equals(event.detail())) {
                running.add(event.subject());
            }
        }
        List<String> runningLeaves = leaves(running);
        if (!runningLeaves.isEmpty()) {
            lines.add("running " + String.join(", ", runningLeaves));
        }

        List<String> halted = new ArrayList<>();
        for (TraceEvent event : record.events(TraceEvent.Kind.NODE_HALTED)) {
            halted.add(event.subject());
        }
        List<String> haltedLeaves = leaves(halted);
        if (!haltedLeaves.isEmpty()) {
            lines.add("halted " + String.join(", ", haltedLeaves));
        }

        for (TraceEvent event : record.events()) {
            switch (event.kind()) {
                case DECISION:
                    lines.add(event.subject() + ": " + event.detail());
                    break;
                case CHANNEL_COMMITTED:
                    lines.add(event.subject() + ": " + event.detail());
                    break;
                case REQUEST_DISCARDED:
                    lines.add("discarded " + event.subject() + ": " + event.detail());
                    break;
                case FOREIGN_WRITE:
                    lines.add("FOREIGN " + event.subject() + ": " + event.detail());
                    break;
                case MEMORY_WRITTEN:
                    lines.add("memory " + event.subject() + " = " + event.detail());
                    break;
                default:
                    break;
            }
        }
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.length() > MAX_LINE_LENGTH) {
                lines.set(i, line.substring(0, MAX_LINE_LENGTH - 3) + "...");
            }
        }
        return lines;
    }

    /** The paths that aren't an ancestor of another path in the list, in order. */
    static List<String> leaves(List<String> paths) {
        List<String> leaves = new ArrayList<>();
        for (String path : paths) {
            boolean ancestor = false;
            for (String other : paths) {
                if (other.startsWith(path + "/")) {
                    ancestor = true;
                    break;
                }
            }
            if (!ancestor && !leaves.contains(path)) {
                leaves.add(path);
            }
        }
        return leaves;
    }
}
