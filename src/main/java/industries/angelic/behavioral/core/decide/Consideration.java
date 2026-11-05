package industries.angelic.behavioral.core.decide;

import java.util.Objects;
import java.util.function.ToDoubleFunction;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.memory.Key;

/** One reason to want an activity, scored from 0 (not at all) to 1. Considerations must be stateless. */
@FunctionalInterface
public interface Consideration<H> {

    float score(Agent<H> agent);

    static <H> Consideration<H> constant(float score) {
        return agent -> score;
    }

    /** Runs an input through a curve, e.g. the distance to a threat through a falling linear curve. */
    static <H> Consideration<H> of(ToDoubleFunction<Agent<H>> input, Curve curve) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(curve, "curve");
        return agent -> curve.apply(input.applyAsDouble(agent));
    }

    /** 1 while memory has an entry for {@code key}, 0 otherwise. */
    static <H> Consideration<H> has(Key<?> key) {
        return agent -> agent.memory()
            .has(key) ? 1f : 0f;
    }

    /** A remembered number through a curve; 0 when nothing is remembered. */
    static <H> Consideration<H> memory(Key<? extends Number> key, Curve curve) {
        return agent -> {
            Number value = agent.memory()
                .get(key);
            return value == null ? 0f : curve.apply(value.doubleValue());
        };
    }

    /** 1 while {@code key} was written within the last {@code ticks} ticks, 0 otherwise. */
    static <H> Consideration<H> recent(Key<?> key, int ticks) {
        return agent -> agent.memory()
            .age(key) < ticks ? 1f : 0f;
    }

    /** Ticks since {@code key} was written, through a curve; an absent entry counts as infinitely old. */
    static <H> Consideration<H> age(Key<?> key, Curve curve) {
        return agent -> curve.apply(
            agent.memory()
                .age(key));
    }

    /**
     * Multiplies several considerations, compensating for their number so that adding factors doesn't drag every
     * score toward zero (the compensation of Mark's Infinite Axis Utility System).
     */
    @SafeVarargs
    static <H> Consideration<H> product(Consideration<H>... factors) {
        if (factors.length == 0) {
            throw new IllegalArgumentException("A product needs at least one factor");
        }
        float modification = 1f - 1f / factors.length;
        return agent -> {
            float total = 1f;
            for (Consideration<H> factor : factors) {
                float score = factor.score(agent);
                float makeUp = (1f - score) * modification;
                total *= score + makeUp * score;
                if (total == 0f) {
                    break;
                }
            }
            return total;
        };
    }
}
