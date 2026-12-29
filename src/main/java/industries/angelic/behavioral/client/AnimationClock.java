package industries.angelic.behavioral.client;

import java.util.Map;

import net.minecraft.entity.Entity;

import com.google.common.collect.MapMaker;

/** Client playback for one server-timed action per entity. Gameplay always uses the original server counter. */
public final class AnimationClock {

    // Weak identity keys keep renderer passes in sync without retaining entities or confusing reused network IDs.
    private static final Map<Object, AnimationClock> CLOCKS = new MapMaker().weakKeys()
        .makeMap();
    private static final double MAX_LEAD = 2.5;

    private String action;
    private int frame;
    private double lastTime;
    private double shown;

    private AnimationClock() {}

    /**
     * Pass the unwrapped, increasing server tick within the action. A negative tick clears the clock and returns
     * zero. Apply loops, subclips and pose-dependent visual effects to the result, after sampling.
     */
    public static float sample(Entity entity, String action, int frame, float partial) {
        return sample(entity, action, frame, entity.ticksExisted, partial);
    }

    public static void reset(Entity entity) {
        CLOCKS.remove(entity);
    }

    static float sample(Object owner, String action, int frame, int age, float partial) {
        if (frame < 0) {
            CLOCKS.remove(owner);
            return 0;
        }
        AnimationClock clock = CLOCKS.computeIfAbsent(owner, ignored -> new AnimationClock());
        return clock.advance(action, frame, age + (double) partial, frame + (double) partial);
    }

    private float advance(String action, int frame, double now, double target) {
        double elapsed = now - lastTime;
        if (!action.equals(this.action) || frame < this.frame || elapsed <= -1) {
            // First sight, action restart, or a reset of the local tick counter.
            shown = target;
        } else if (elapsed >= 5) {
            // Resume after culling without playing catch-up or rewinding during a server stall.
            shown = Math.max(shown, target);
        } else if (elapsed > 0) {
            // The render partial wraps even when the next watched frame hasn't arrived. Correct speed gently
            // instead of replaying the previous tick, and stop predicting if the server stalls completely.
            double error = target - (shown + elapsed);
            double speed = Math.max(.55, Math.min(1.30, 1 + .35 * error));
            shown = Math.min(frame + MAX_LEAD, shown + elapsed * speed);
        } else {
            // Auxiliary passes can sample an earlier partial in the same client tick.
            return (float) shown;
        }
        this.action = action;
        this.frame = frame;
        lastTime = now;
        return (float) shown;
    }
}
