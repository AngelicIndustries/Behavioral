package industries.angelic.behavioral.core.channel;

import java.util.List;

/** Chooses which request a channel commits. Arbiters pick one request; they never blend several. */
@FunctionalInterface
public interface Arbiter<R> {

    /**
     * @param requests this tick's requests for the channel, in submission order, never empty
     * @return one of {@code requests}, or null to commit nothing
     */
    Request<R> select(List<Request<R>> requests);

    static <R> Arbiter<R> highestPriority() {
        return requests -> {
            Request<R> best = null;
            for (Request<R> request : requests) {
                if (best == null || request.priority() > best.priority()) {
                    best = request;
                }
            }
            return best;
        };
    }
}
