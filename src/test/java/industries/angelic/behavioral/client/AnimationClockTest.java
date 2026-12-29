package industries.angelic.behavioral.client;

import static industries.angelic.behavioral.client.AnimationClock.sample;
import static org.junit.Assert.*;

import org.junit.Test;

public class AnimationClockTest {

    private final Object bird = new Object();

    @Test
    public void followsNormalTicksAndRepeatedPasses() {
        for (int tick = 0; tick < 70; tick++) {
            for (int pass = 0; pass < 4; pass++) {
                float partial = pass / 4F;
                assertEquals(tick + partial, sample(bird, "die", tick, 20000000 + tick, partial), .0001F);
                assertEquals(tick + partial, sample(bird, "die", tick, 20000000 + tick, partial), .0001F);
            }
        }
    }

    @Test
    public void delayedAndBatchedFramesDoNotReverseOrJump() {
        // A late server frame in the middle of the Umvuthana spin.
        float before = sample(bird, "die", 24, 42, .91F);
        float after = sample(bird, "die", 24, 43, .07F);
        assertTrue(after > before && after < before + .21F);
        assertEquals(after, sample(bird, "die", 24, 43, 0), 0);
        float prev = after;
        for (int i = 1; i < 120; i++) {
            int age = 43 + i / 5;
            int frame = age < 45 ? 24 : age - 18;
            float time = sample(bird, "die", frame, age, .07F + (i % 5) * .2F);
            assertTrue(time >= prev && time - prev <= .261F);
            prev = time;
        }
        assertEquals(48.87F, prev, .01F);
    }

    @Test
    public void capsPredictionAndRecovers() {
        for (int tick = 0; tick < 40; tick++) {
            float time = sample(bird, "attack", 7, tick, .5F);
            assertTrue(time >= 7.5F && time <= 9.5F);
        }
        assertEquals(9.5F, sample(bird, "attack", 7, 40, .5F), 0);
        assertEquals(9.5F, sample(bird, "attack", 7, 55, .5F), 0);
        assertTrue(sample(bird, "attack", 8, 56, .5F) > 9.5F);
    }

    @Test
    public void independentEntitiesRestartsAndTracking() {
        Object other = new Object();
        sample(bird, "hurt", 3, 20, .9F);
        assertEquals(3.1F, sample(other, "hurt", 3, 21, .1F), .001F);
        assertTrue(sample(bird, "hurt", 3, 21, .1F) > 3.9F);
        assertEquals(25.5F, sample(bird, "die", 25, 21, .5F), 0);
        assertEquals(.6F, sample(bird, "die", 0, 21, .6F), .001F);
        assertEquals(0, sample(bird, "die", -1, 21, .7F), 0);
        assertEquals(7.25F, sample(bird, "die", 7, 22, .25F), 0);
        assertEquals(36.25F, sample(bird, "die", 36, 60, .25F), 0);
    }
}
