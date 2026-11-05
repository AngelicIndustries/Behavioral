package industries.angelic.behavioral.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import industries.angelic.behavioral.core.decide.Consideration;
import industries.angelic.behavioral.core.decide.Curve;
import industries.angelic.behavioral.core.decide.Hysteresis;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Persistence;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.trace.Trace;

public class ConsiderationTest {

    private static final float EPSILON = 1e-4f;

    @Test
    public void linearCurvesRiseOrFallAndClamp() {
        Curve rising = Curve.linear(2, 6);
        assertEquals(0f, rising.apply(0), EPSILON);
        assertEquals(0.5f, rising.apply(4), EPSILON);
        assertEquals(1f, rising.apply(10), EPSILON);
        Curve falling = Curve.linear(12, 4);
        assertEquals(1f, falling.apply(2), EPSILON);
        assertEquals(0.25f, falling.apply(10), EPSILON);
    }

    @Test
    public void logisticAndStepCurves() {
        assertEquals(
            0.5f,
            Curve.logistic(8, 1)
                .apply(8),
            EPSILON);
        assertTrue(
            Curve.logistic(8, 1)
                .apply(12) > 0.95f);
        assertTrue(
            Curve.logistic(8, -1)
                .apply(12) < 0.05f);
        assertEquals(
            1f,
            Curve.step(3)
                .apply(3),
            EPSILON);
        assertEquals(
            0f,
            Curve.step(3)
                .apply(2.9),
            EPSILON);
    }

    @Test
    public void productCompensatesForTheNumberOfFactors() {
        Agent<TestBody> agent = new Agent<>(new TestBody(), Nodes.condition("idle", a -> true), 1L, Trace.NONE);
        Consideration<TestBody> half = Consideration.constant(0.5f);
        // Plain multiplication would give 0.25; the compensated product of two halves is 0.625^2.
        assertEquals(
            0.390625f,
            Consideration.product(half, half)
                .score(agent),
            EPSILON);
        assertEquals(
            0.5f,
            Consideration.product(half)
                .score(agent),
            EPSILON);
        assertEquals(
            0f,
            Consideration.product(half, Consideration.<TestBody>constant(0f))
                .score(agent),
            EPSILON);
    }

    @Test
    public void memoryConsiderations() {
        Key<Float> hunger = Key.of("hunger", Float.class, Persistence.PERSIST);
        Agent<TestBody> agent = new Agent<>(new TestBody(), Nodes.condition("idle", a -> true), 1L, Trace.NONE);
        agent.tick();
        assertEquals(
            0f,
            Consideration.<TestBody>memory(hunger, Curve.linear(0, 1))
                .score(agent),
            EPSILON);
        agent.memory()
            .set(hunger, 0.8f);
        assertEquals(
            0.8f,
            Consideration.<TestBody>memory(hunger, Curve.linear(0, 1))
                .score(agent),
            EPSILON);
        assertEquals(
            1f,
            Consideration.<TestBody>has(hunger)
                .score(agent),
            EPSILON);
    }

    @Test
    public void recentMeansWrittenWithinTheWindow() {
        Key<String> hit = Key.of("hit", String.class, Persistence.TRANSIENT);
        Agent<TestBody> agent = new Agent<>(new TestBody(), Nodes.condition("idle", a -> true), 1L, Trace.NONE);
        Consideration<TestBody> recent = Consideration.recent(hit, 3);
        agent.tick();
        assertEquals(0f, recent.score(agent), EPSILON);
        agent.memory()
            .set(hit, "player");
        agent.tick();
        agent.tick();
        assertEquals(1f, recent.score(agent), EPSILON);
        agent.tick();
        assertEquals(0f, recent.score(agent), EPSILON);
    }

    @Test
    public void hysteresisHoldsUntilTheOtherThreshold() {
        // A threat noticed within 7 blocks stays noticed until it is beyond 12.
        boolean on = Hysteresis.below(false, 9, 7, 12);
        assertFalse(on);
        on = Hysteresis.below(on, 6, 7, 12);
        assertTrue(on);
        on = Hysteresis.below(on, 11, 7, 12);
        assertTrue(on);
        on = Hysteresis.below(on, 13, 7, 12);
        assertFalse(on);

        assertTrue(Hysteresis.above(true, 0.6, 0.8, 0.5));
        assertFalse(Hysteresis.above(true, 0.4, 0.8, 0.5));
        assertFalse(Hysteresis.above(false, 0.7, 0.8, 0.5));
    }
}
