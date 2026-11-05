package industries.angelic.behavioral.core.decide;

import java.util.ArrayList;
import java.util.List;

import industries.angelic.behavioral.core.node.Node;

/**
 * Puts reflexes above a behaviour (FRAMEWORK_BRIEF R7). Reflexes are activities triggered by the body's state, such
 * as getting out of water. When one scores above zero it pre-empts the whole behaviour at once; when it no longer
 * applies, the behaviour resumes what it was doing.
 */
public final class Reflexes {

    /** The activity that runs the behaviour itself, below every reflex. */
    public static final String BEHAVE = "behave";
    /** The selector at the root of a wrapped tree. */
    public static final String ROOT = "body";

    private Reflexes() {}

    /** Returns {@code behaviour} unchanged when there are no reflexes. Reflexes must have a rank of at least 1. */
    public static <H> Node<H> wrap(Node<H> behaviour, List<Activity<H>> reflexes) {
        if (reflexes.isEmpty()) {
            return behaviour;
        }
        List<Activity<H>> activities = new ArrayList<>();
        for (Activity<H> reflex : reflexes) {
            if (reflex.rank() < 1) {
                throw new IllegalArgumentException("Reflex " + reflex + " needs a rank of at least 1");
            }
            activities.add(reflex);
        }
        activities.add(
            Activity.<H>named(BEHAVE)
                .rank(0)
                .score(Consideration.constant(1f))
                .minTicks(0)
                .inertia(0f)
                // A behaviour that finishes simply starts again next tick.
                .retryAfter(0)
                .run(behaviour));
        @SuppressWarnings("unchecked")
        Activity<H>[] array = activities.toArray(new Activity[0]);
        return ActivitySelector.of(ROOT, array)
            .choosing(ActivitySelector.Choice.BEST);
    }
}
