package industries.angelic.behavioral.network;

/** The latest inspector state from the server. Written from the network thread. */
public final class InspectView {

    private static volatile InspectStateMessage state;

    private InspectView() {}

    static void update(InspectStateMessage message) {
        state = message;
    }

    /** The state for {@code entityId}, or null if none has arrived yet. */
    public static InspectStateMessage get(int entityId) {
        InspectStateMessage current = state;
        return current != null && current.entityId == entityId ? current : null;
    }

    public static void clear() {
        state = null;
    }
}
