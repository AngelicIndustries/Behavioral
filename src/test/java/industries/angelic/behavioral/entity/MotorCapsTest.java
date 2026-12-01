package industries.angelic.behavioral.entity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import industries.angelic.behavioral.core.motion.Angles;

/**
 * The caps Mob Rewind's own move helpers were tested for (turn rates, climb braking, bounded pushes), now on the
 * motors that replaced them.
 */
public class MotorCapsTest {

    private static final float EPSILON = 1.0E-3F;

    /** From any heading, turning toward one at {@code rate} never steps further than it and gets there. */
    private static void assertTurnsBounded(float rate) {
        for (int degrees = -720; degrees <= 720; degrees += 3) {
            float yaw = degrees;
            for (int tick = 0; tick < 200; tick++) {
                float next = Angles.approach(yaw, -90f, rate);
                assertTrue(Math.abs(next - yaw) <= rate + EPSILON);
                yaw = next;
            }
            assertEquals(0f, Angles.wrap(yaw + 90f), EPSILON);
        }
    }

    @Test
    public void dolphinSwimmersTurnAtMostTenDegreesAndPitchFive() {
        DolphinMotor.Profile dolphin = DolphinMotor.Profile.dolphin();
        for (float width : new float[] { 0.5f, 1.2f, 4f, 9f }) {
            assertTrue(DolphinMotor.turnRate(dolphin, width) <= 10f);
        }
        assertEquals(5f, DolphinMotor.pitchRate(dolphin), 0f);
        assertTurnsBounded(DolphinMotor.turnRate(dolphin, 1.2f));
        assertTurnsBounded(DolphinMotor.pitchRate(dolphin));
    }

    @Test
    public void bigSwimmersTurnSlowerThanTheProfileAllows() {
        DolphinMotor.Profile dolphin = DolphinMotor.Profile.dolphin();
        assertTrue(DolphinMotor.turnRate(dolphin, 9f) < DolphinMotor.turnRate(dolphin, 1f));
    }

    @Test
    public void swimmingPushIsBoundedAndContinuous() {
        for (double inputs = 0; inputs <= 4; inputs += 0.01) {
            double push = DolphinMotor.push(inputs);
            assertTrue(push <= 0.02D * inputs + 1.0E-12D);
            // Under the water's 0.9 drag the speed settles at nine pushes and never above.
            double speed = 0;
            for (int tick = 0; tick < 300; tick++) {
                speed = (speed + push) * 0.9D;
                assertTrue(speed <= 9 * push + 1.0E-9D);
            }
            assertEquals(9 * push, speed, 1.0E-6D);
        }
        assertEquals(DolphinMotor.push(0.999999D), DolphinMotor.push(1.0D), 1.0E-6D);
    }

    @Test
    public void flyersTurnAtTheRateTheyAreGiven() {
        FlightMotor.Profile tenDegrees = FlightMotor.Profile.thrust(1f)
            .withTurnRate(10f);
        assertEquals(10f, FlightMotor.turnRate(tenDegrees, 3f), 0f);
        assertTurnsBounded(FlightMotor.turnRate(tenDegrees, 3f));
        assertTurnsBounded(FlightMotor.turnRate(FlightMotor.Profile.thrust(1f), 0.6f));
    }

    @Test
    public void thrustIsATwentiethOfTheFlyingSpeedAndSettles() {
        FlightMotor.Profile profile = FlightMotor.Profile.thrust(1.5f);
        double push = FlightMotor.thrust(1.0D, profile);
        assertEquals(0.075D, push, 1.0E-9D);
        double speed = 0;
        for (int tick = 0; tick < 400; tick++) {
            speed = (speed + push) * 0.91D;
            assertTrue(speed <= push * 0.91D / 0.09D + 1.0E-9D);
        }
    }

    @Test
    public void brakedClimbsNeverOvershootAndSettle() {
        for (double most : new double[] { 0.5D, 1.0D, 2.0D }) {
            for (double start : new double[] { 14, 74, 184, 194, 220 }) {
                for (double target : new double[] { 14, 74, 180, 198, 200 }) {
                    double y = start, motion = 0, lowest = y, highest = y;
                    for (int tick = 0; tick < 1400; tick++) {
                        double next = FlightMotor.brakedClimb(motion, target - y, most);
                        assertTrue(Math.abs(next - motion) <= 0.05D * most + 1.0E-9D);
                        motion = next;
                        y += motion;
                        motion *= 0.98D;
                        assertTrue(Math.abs(motion) <= 0.65D * most + 1.0E-9D);
                        lowest = Math.min(lowest, y);
                        highest = Math.max(highest, y);
                    }
                    assertEquals(target, y, 0.001D);
                    assertTrue(lowest >= Math.min(start, target) - 0.5D);
                    assertTrue(highest <= Math.max(start, target) + 0.5D);
                }
            }
        }
    }
}
