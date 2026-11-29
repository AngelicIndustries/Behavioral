package industries.angelic.behavioral.core.steer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Random;

import org.junit.Test;

import industries.angelic.behavioral.core.motion.Angles;

public class SteeringTest {

    @Test
    public void contextMapsSteerAroundDangerInsteadOfAveragingIntoIt() {
        ContextMap map = new ContextMap(16);
        map.addInterest(10f, 1f, 90f);
        assertEquals(10f, map.resolve(0.05f), 6f);
        // A wall straight ahead: the most interesting safe heading is beside it, not through it.
        map.addDanger(10f, 1f, 30f);
        float chosen = map.resolve(0.05f);
        assertTrue("went around the wall: " + chosen, Math.abs(Angles.difference(10f, chosen)) >= 22.5f);
        assertTrue("stayed close to the goal: " + chosen, Math.abs(Angles.difference(10f, chosen)) <= 70f);
    }

    @Test
    public void contextMapsWithNothingInterestingResolveToNothing() {
        ContextMap map = new ContextMap(8);
        map.addDanger(0f, 1f, 180f);
        assertTrue(Float.isNaN(map.resolve(0.1f)));
    }

    /** A Couzin-style simulation in the plane; returns the group's polarisation at the end, 0 to 1. */
    private static double polarisation(double orientationWidth, long seed) {
        int n = 30;
        Random random = new Random(seed);
        double[][] p = new double[n][2];
        double[][] h = new double[n][2];
        for (int i = 0; i < n; i++) {
            p[i][0] = random.nextDouble() * 6;
            p[i][1] = random.nextDouble() * 6;
            double a = random.nextDouble() * Math.PI * 2;
            h[i][0] = Math.cos(a);
            h[i][1] = Math.sin(a);
        }
        Flocking flocking = new Flocking(1, 1 + orientationWidth, 14, 270);
        double turnLimit = Math.toRadians(40);
        double[] desired = new double[3];
        for (int step = 0; step < 600; step++) {
            double[][] next = new double[n][2];
            for (int i = 0; i < n; i++) {
                final int self = i;
                Flocking.Neighbours others = new Flocking.Neighbours() {

                    @Override
                    public int count() {
                        return n;
                    }

                    @Override
                    public double x(int j) {
                        return j == self ? p[self][0] : p[j][0];
                    }

                    @Override
                    public double y(int j) {
                        return 0;
                    }

                    @Override
                    public double z(int j) {
                        return p[j][1];
                    }

                    @Override
                    public double hx(int j) {
                        return h[j][0];
                    }

                    @Override
                    public double hy(int j) {
                        return 0;
                    }

                    @Override
                    public double hz(int j) {
                        return h[j][1];
                    }
                };
                double current = Math.atan2(h[i][1], h[i][0]);
                double target = current;
                if (flocking.desired(p[i][0], 0, p[i][1], h[i][0], 0, h[i][1], others, desired)) {
                    target = Math.atan2(desired[2], desired[0]);
                }
                double turn = Math.atan2(Math.sin(target - current), Math.cos(target - current));
                turn = Math.max(-turnLimit, Math.min(turnLimit, turn)) + random.nextGaussian() * 0.05;
                next[i][0] = Math.cos(current + turn);
                next[i][1] = Math.sin(current + turn);
            }
            for (int i = 0; i < n; i++) {
                h[i] = next[i];
                p[i][0] += h[i][0] * 0.3;
                p[i][1] += h[i][1] * 0.3;
            }
        }
        double sx = 0;
        double sz = 0;
        for (int i = 0; i < n; i++) {
            sx += h[i][0];
            sz += h[i][1];
        }
        return Math.sqrt(sx * sx + sz * sz) / n;
    }

    @Test
    public void theOrientationZoneSwitchesASwarmToParallelTravel() {
        // Couzin et al. 2002: with no zone of orientation the group swarms; a wide one makes it travel in parallel.
        double swarm = 0;
        double parallel = 0;
        for (long seed = 1; seed <= 3; seed++) {
            swarm += polarisation(0, seed) / 3;
            parallel += polarisation(10, seed) / 3;
        }
        assertTrue("swarm polarisation " + swarm, swarm < 0.5);
        assertTrue("parallel polarisation " + parallel, parallel > 0.85);
    }

    @Test
    public void repulsionComesFirst() {
        Flocking flocking = new Flocking(1, 3, 10, 270);
        double[] out = new double[3];
        Flocking.Neighbours two = neighbours(new double[][] { { 0.5, 0, 0, 0, 0, 1 }, { 5, 0, 0, 0, 0, 1 } });
        assertTrue(flocking.desired(0, 0, 0, 0, 0, 1, two, out));
        assertEquals(-1, out[0], 1e-9);
    }

    @Test
    public void neighboursInTheBlindSpotAreIgnored() {
        Flocking flocking = new Flocking(1, 3, 10, 270);
        double[] out = new double[3];
        // Straight behind an animal heading +z.
        assertTrue(!flocking.desired(0, 0, 0, 0, 0, 1, neighbours(new double[][] { { 0, 0, -5, 1, 0, 0 } }), out));
        assertTrue(flocking.desired(0, 0, 0, 0, 0, 1, neighbours(new double[][] { { 0, 0, 5, 1, 0, 0 } }), out));
    }

    private static Flocking.Neighbours neighbours(double[][] rows) {
        return new Flocking.Neighbours() {

            @Override
            public int count() {
                return rows.length;
            }

            @Override
            public double x(int i) {
                return rows[i][0];
            }

            @Override
            public double y(int i) {
                return rows[i][1];
            }

            @Override
            public double z(int i) {
                return rows[i][2];
            }

            @Override
            public double hx(int i) {
                return rows[i][3];
            }

            @Override
            public double hy(int i) {
                return rows[i][4];
            }

            @Override
            public double hz(int i) {
                return rows[i][5];
            }
        };
    }

    @Test
    public void fasterMoreDirectThreatsAreFledEarlierAndFeedingAnimalsHoldOn() {
        Escape escape = Escape.grazer();
        double standing = escape.flightDistance(0, 0, 0);
        double walking = escape.flightDistance(0.1, 1, 0);
        double sprinting = escape.flightDistance(0.28, 1, 0);
        double sprintingPast = escape.flightDistance(0.28, 0, 0);
        double feeding = escape.flightDistance(0.1, 1, 1);
        assertEquals(8, standing, 1e-9);
        assertTrue(sprinting > walking && walking > standing);
        assertTrue(sprintingPast < sprinting);
        assertTrue(feeding < walking);
    }

    @Test
    public void fleeingStopsOnlyWellPastTheFlightDistance() {
        Escape escape = Escape.grazer();
        assertTrue(escape.shouldFlee(false, 7, 8));
        assertTrue(!escape.shouldFlee(false, 9, 8));
        assertTrue("keeps going at 9", escape.shouldFlee(true, 9, 8));
        assertTrue(!escape.shouldFlee(true, 13, 8));
    }

    @Test
    public void escapeHeadingsSpreadOverTheSectorOnBothSides() {
        Escape escape = Escape.grazer();
        Random random = new Random(7);
        int left = 0;
        int right = 0;
        for (int i = 0; i < 1000; i++) {
            float off = Angles.difference(0f, escape.heading(0f, random));
            assertTrue("in the sector: " + off, Math.abs(off) >= 119.9f);
            if (off > 0) {
                left++;
            } else {
                right++;
            }
        }
        assertTrue(left > 400 && right > 400);
    }

    /** Ticks for a pursuer to come within a block of a target crossing its path, or -1. */
    private static int interceptTicks(Guidance guidance) {
        double px = 0;
        double pz = 0;
        float heading = 0f;
        double tx = -10;
        double tz = 20;
        for (int tick = 0; tick < 600; tick++) {
            float wanted = guidance.steer(px, pz, heading, tx, tz);
            heading = Angles.approach(heading, wanted, 12f);
            double yaw = Math.toRadians(heading);
            px += -Math.sin(yaw) * 0.35;
            pz += Math.cos(yaw) * 0.35;
            tx += 0.25;
            double dx = tx - px;
            double dz = tz - pz;
            if (dx * dx + dz * dz < 1) {
                return tick;
            }
        }
        return -1;
    }

    @Test
    public void proportionalNavigationLeadsACrossingTarget() {
        int pn = interceptTicks(Guidance.proportional());
        int pursuit = interceptTicks(Guidance.pursuit());
        int mixed = interceptTicks(Guidance.mixed());
        assertTrue("PN intercepts", pn > 0);
        assertTrue("mixed intercepts", mixed > 0);
        assertTrue("PN " + pn + " beats pursuit " + pursuit, pursuit < 0 || pn < pursuit);
    }
}
