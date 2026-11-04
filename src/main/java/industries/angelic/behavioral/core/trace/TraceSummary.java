package industries.angelic.behavioral.core.trace;

import java.util.ArrayList;
import java.util.List;

/** Condenses a record into a few lines for the debug overlay and reports. */
public final class TraceSummary {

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
