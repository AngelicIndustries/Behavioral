package industries.angelic.behavioral.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.motion.WalkProfile;

public class MotionTest {

    private static final float EPSILON = 1e-4f;

    @Test
    public void wrapKeepsAnglesInOneTurn() {
        assertEquals(0f, Angles.wrap(360f), EPSILON);
        assertEquals(-170f, Angles.wrap(190f), EPSILON);
        assertEquals(170f, Angles.wrap(-190f), EPSILON);
        assertEquals(-180f, Angles.wrap(180f), EPSILON);
        assertEquals(10f, Angles.wrap(730f), EPSILON);
    }

    @Test
    public void approachTurnsTheShortWayAndStopsOnTarget() {
        // From 170 to -170 is a 20 degree turn through 180, not 340 the other way.
        assertEquals(180f, Angles.approach(170f, -170f, 10f), EPSILON);
        assertEquals(-170f, Angles.wrap(Angles.approach(175f, -170f, 30f)), EPSILON);
        assertEquals(5f, Angles.approach(0f, 5f, 30f), EPSILON);
    }

    @Test
    public void yawAndPitchFollowMinecraftConventions() {
        // Yaw 0 faces +Z, 90 faces -X, -90 faces +X, 180 faces -Z.
        assertEquals(0f, Angles.wrap(Angles.yawToward(0, 1)), EPSILON);
        assertEquals(90f, Angles.wrap(Angles.yawToward(-1, 0)), EPSILON);
        assertEquals(-90f, Angles.wrap(Angles.yawToward(1, 0)), EPSILON);
        assertEquals(-180f, Angles.wrap(Angles.yawToward(0, -1)), EPSILON);
        // Looking up is negative pitch.
        assertEquals(-45f, Angles.pitchToward(1, 1, 0), EPSILON);
        assertEquals(90f, Angles.pitchToward(0, -1, 0), EPSILON);
    }

    @Test
    public void moveTowardAPointRecomputesItsHeadingFromTheBody() {
        Move move = Move.toward(10, 64, 0, 1f);
        assertEquals(-90f, Angles.wrap(move.yawFrom(0, 0)), EPSILON);
        assertEquals(90f, Angles.wrap(move.yawFrom(20, 0)), EPSILON);
    }

    @Test
    public void forwardSpeedDropsWhileTheBodyIsStillTurning() {
        WalkProfile profile = WalkProfile.DEFAULT.withAlignment(30f, 90f);
        assertEquals(1f, profile.forwardFactor(0f), EPSILON);
        assertEquals(1f, profile.forwardFactor(-30f), EPSILON);
        assertEquals(0.5f, profile.forwardFactor(60f), EPSILON);
        assertEquals(0f, profile.forwardFactor(90f), EPSILON);
        assertEquals(0f, profile.forwardFactor(180f), EPSILON);
        // 350 degrees off is really 10 degrees off.
        assertEquals(1f, profile.forwardFactor(350f), EPSILON);
    }

    @Test(expected = IllegalArgumentException.class)
    public void negativeSpeedIsRejected() {
        Move.heading(0f, -1f);
    }
}
