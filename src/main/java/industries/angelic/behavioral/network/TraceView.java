package industries.angelic.behavioral.network;

import java.util.Collections;
import java.util.List;

/** The latest trace lines received for the watched entity. Written from the network thread. */
public final class TraceView {

    private static final long STALE_AFTER_MILLIS = 2000;

    private static volatile List<String> lines = Collections.emptyList();
    private static volatile long receivedAt;

    private TraceView() {}

    static void update(int entityId, List<String> newLines) {
        lines = Collections.unmodifiableList(newLines);
        receivedAt = System.currentTimeMillis();
    }

    /** Empty when nothing is watched or the server stopped sending. */
    public static List<String> current() {
        if (System.currentTimeMillis() - receivedAt > STALE_AFTER_MILLIS) {
            return Collections.emptyList();
        }
        return lines;
    }
}
